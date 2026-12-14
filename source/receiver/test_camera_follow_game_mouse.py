"""Camera Follow turning with Game Mouse movement, with fake Windows input only."""
import unittest
from unittest.mock import patch

from camera_follow import (CameraFollowSettings, CameraFollowState,
                           GAME_MOUSE_OUTPUT, RIGHT_STICK_OUTPUT)
from test_receiver_release_all import receiver


RATE = 2000.0


def following(output=GAME_MOUSE_OUTPUT, x=1.0):
    """A state whose follow has finished activating and ramping in by t=0.5."""
    state = CameraFollowState(CameraFollowSettings(), now=0)
    state.set_output(output, now=0)
    state.set_enabled(True, now=0)
    state.set_left_stick(x, -0.5, now=0)
    state.step(now=0.2)
    state.step(now=0.5)
    return state


class CameraFollowGameMouseStateTests(unittest.TestCase):
    def test_right_stick_stays_the_default_and_keeps_its_behavior(self):
        state = following(RIGHT_STICK_OUTPUT)
        self.assertEqual(RIGHT_STICK_OUTPUT, CameraFollowState().output)
        self.assertEqual((0.45, 0.0, "camera_follow"), state.step(now=0.6))
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.6))
        state.note_manual_mouse(now=0.6)
        self.assertEqual((0.45, 0.0, "camera_follow"), state.step(now=0.7))

    def test_game_mouse_turns_the_mouse_and_leaves_the_stick_neutral(self):
        state = following()
        self.assertEqual((0.0, 0.0, "neutral"), state.step(now=0.6))
        self.assertAlmostEqual(0.45, state.generated_x)
        self.assertEqual(9, state.take_mouse_counts(0.01, RATE, now=0.6))
        left = following(x=-1.0)
        left.step(now=0.6)
        self.assertEqual(-9, left.take_mouse_counts(0.01, RATE, now=0.6))

    def test_fractions_carry_over_so_slow_follow_still_turns_evenly(self):
        state = following(x=0.4)
        state.step(now=0.6)
        self.assertAlmostEqual(0.22, state.generated_x)
        ticks = [state.take_mouse_counts(0.01, RATE, now=0.6) for _ in range(10)]
        self.assertEqual(44, sum(ticks))
        self.assertTrue(set(ticks) <= {4, 5})

    def test_manual_mouse_stops_follow_at_once_then_it_resumes(self):
        state = following()
        state.note_manual_mouse(now=0.6)
        state.step(now=0.61)
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.61))
        state.step(now=1.0)
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=1.0))
        self.assertEqual(0.0, state.generated_x)
        state.step(now=1.36)
        state.step(now=1.6)
        self.assertEqual(9, state.take_mouse_counts(0.01, RATE, now=1.6))

    def test_manual_and_macro_right_stick_still_win_and_stop_mouse_follow(self):
        state = following()
        state.set_manual_right_stick(0.6, -0.2, now=0.6)
        self.assertEqual((0.6, -0.2, "manual"), state.step(now=0.6))
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.6))
        state = following()
        state.set_macro_right_stick(-0.8, 0.3)
        self.assertEqual((-0.8, 0.3, "macro"), state.step(now=0.6))
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.6))

    def test_switching_output_starts_from_rest_and_rejects_unknown_outputs(self):
        state = following(RIGHT_STICK_OUTPUT)
        self.assertTrue(state.set_output(GAME_MOUSE_OUTPUT, now=0.6))
        self.assertFalse(state.set_output(GAME_MOUSE_OUTPUT, now=0.6))
        self.assertEqual(0.0, state.generated_x)
        self.assertEqual((0.0, 0.0, "neutral"), state.step(now=0.6))
        for value in ("mouse", "", None, 1):
            with self.subTest(value=value), self.assertRaises(ValueError):
                state.set_output(value)
        self.assertEqual(GAME_MOUSE_OUTPUT, state.output)

    def test_disabled_or_cleared_follow_sends_nothing_and_keeps_the_output(self):
        state = following()
        state.step(now=0.6)
        state.set_enabled(False, now=0.6)
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.6))
        state = following()
        state.clear_inputs(now=0.6)
        state.step(now=0.6)
        self.assertEqual(0, state.take_mouse_counts(0.01, RATE, now=0.6))
        self.assertEqual(GAME_MOUSE_OUTPUT, state.output)


class CameraFollowGameMouseReceiverTests(unittest.TestCase):
    address = ("127.0.0.1", 31032)

    def setUp(self):
        # Record mouse moves instead of calling Windows SendInput, so tests never move the mouse.
        self.moves = []
        recorder = patch.object(receiver, "send_relative_mouse",
                                side_effect=lambda dx, dy: self.moves.append((dx, dy)))
        self.send_mouse = recorder.start()
        self.addCleanup(recorder.stop)
        self.reset()
        for state in receiver.camera_follow_states.values():
            state.set_enabled(True, now=0)
            state.set_strength_percent(100, now=0)
            state.clear_inputs(now=0)

    def tearDown(self):
        self.reset()
        for state in receiver.camera_follow_states.values():
            state.set_strength_percent(100)
            state.set_enabled(False)

    def reset(self):
        receiver.face_input_state.disconnect()
        receiver.release_outputs(tuple(receiver.gamepads), "follow mouse test isolation")
        receiver.release_barriers.clear()
        receiver.latest_stick_packets.clear()
        receiver.latest_camera_follow_strength_packets.clear()
        receiver.latest_camera_follow_output_packets.clear()
        receiver.active_connections.clear()
        for player_id, state in receiver.camera_follow_states.items():
            state.set_output(RIGHT_STICK_OUTPUT)
            receiver.camera_follow_mouse_last_at[player_id] = None
            receiver.camera_follow_mouse_failed[player_id] = False
        if hasattr(self, "moves"):
            self.moves.clear()

    def command(self, text, now=0):
        with patch.object(receiver.time, "monotonic", return_value=now):
            return receiver.process_command(text, self.address)

    def tick(self, player, now):
        with patch.object(receiver.time, "monotonic", return_value=now):
            receiver.apply_camera_follow_output(player, now=now, emit_mouse=True)

    def mouse_moves(self):
        return list(self.moves)

    def test_game_mouse_follow_moves_the_mouse_and_not_the_right_stick(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        self.command("player1:STICK_L:phone:2:1,0")
        self.tick("player1", 0.2)
        self.tick("player1", 0.5)
        self.tick("player1", 0.51)
        self.assertEqual([(45, 0), (9, 0)], self.mouse_moves())
        self.assertEqual((0, 0), receiver.gamepads["player1"].right_stick)

    def test_phone_mouse_aim_pauses_follow_and_player2_keeps_the_stick(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        for player in ("player1", "player2"):
            self.command(player + ":STICK_L:phone:2:1,0")
            self.tick(player, 0.2)
            self.tick(player, 0.5)
        self.assertEqual(0.45, receiver.gamepads["player2"].right_stick[0])
        self.moves.clear()
        self.command("player1:GAME_DELTA:0.5,0", now=0.5)
        self.assertEqual([(20, 0)], self.mouse_moves())
        self.tick("player1", 0.51)
        self.tick("player1", 1.0)
        self.assertEqual([(20, 0)], self.mouse_moves())

    def test_zero_size_or_bad_mouse_packets_do_not_pause_follow(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        self.command("player1:STICK_L:phone:2:1,0")
        self.tick("player1", 0.2)
        self.tick("player1", 0.5)
        self.moves.clear()
        self.command("player1:GAME_DELTA:0.01,-0.02", now=0.5)
        self.command("player1:DELTA:0,0", now=0.5)
        with self.assertLogs(receiver.logger, "WARNING"):
            self.command("player1:GAME_DELTA:nan,0", now=0.5)
        self.tick("player1", 0.51)
        self.assertEqual([(0, 0), (9, 0)], self.mouse_moves())

    def test_switching_back_to_right_stick_restores_stick_follow(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        self.command("player1:STICK_L:phone:2:1,0")
        self.tick("player1", 0.2)
        self.tick("player1", 0.5)
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:3:RIGHT_STICK", now=0.5)
        self.tick("player1", 0.6)
        self.tick("player1", 0.9)
        self.assertEqual(0.45, receiver.gamepads["player1"].right_stick[0])
        self.assertEqual([(45, 0)], self.mouse_moves())

    def test_invalid_output_packets_change_nothing(self):
        for tail in ("phone:1:MOUSE", "phone:1:game_mouse", "phone:-1:GAME_MOUSE", ":1:GAME_MOUSE",
                     "phone:1", "phone:1:GAME_MOUSE:extra", "phone:x:GAME_MOUSE"):
            with self.subTest(tail=tail), self.assertLogs(receiver.logger, "WARNING"):
                self.command("player1:CAMERA_FOLLOW_OUTPUT:" + tail)
        self.assertEqual({}, receiver.latest_camera_follow_output_packets)
        self.assertEqual(RIGHT_STICK_OUTPUT, receiver.camera_follow_states["player1"].output)

    def test_stale_and_pre_release_output_packets_are_rejected(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:10:GAME_MOUSE")
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:9:RIGHT_STICK")
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:10:RIGHT_STICK")
        self.assertEqual(GAME_MOUSE_OUTPUT, receiver.camera_follow_states["player1"].output)
        self.command("player1:RELEASE_ALL:phone:20")
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:19:RIGHT_STICK")
        self.assertEqual(GAME_MOUSE_OUTPUT, receiver.camera_follow_states["player1"].output)

    def test_release_all_stops_mouse_follow_and_keeps_the_setting(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        self.command("player1:STICK_L:phone:2:1,0")
        self.tick("player1", 0.2)
        self.tick("player1", 0.5)
        self.command("player1:RELEASE_ALL:phone:10", now=0.5)
        self.moves.clear()
        self.tick("player1", 0.51)
        self.tick("player1", 0.9)
        self.assertEqual([], self.mouse_moves())
        self.assertEqual(GAME_MOUSE_OUTPUT, receiver.camera_follow_states["player1"].output)

    def test_failed_mouse_output_is_logged_once_per_failure_run(self):
        self.command("player1:CAMERA_FOLLOW_OUTPUT:phone:1:GAME_MOUSE")
        self.command("player1:STICK_L:phone:2:1,0")
        self.tick("player1", 0.2)
        self.send_mouse.side_effect = OSError(5, "SendInput accepted 0/1 events")
        with self.assertLogs(receiver.logger, "ERROR") as logs:
            self.tick("player1", 0.5)
            self.tick("player1", 0.51)
            self.tick("player1", 0.52)
        self.send_mouse.side_effect = lambda dx, dy: self.moves.append((dx, dy))
        self.assertEqual(1, sum("Camera Follow mouse movement failed" in line for line in logs.output))
        self.tick("player1", 0.53)
        self.assertEqual([(9, 0)], self.mouse_moves())


if __name__ == "__main__":
    unittest.main()
