package com.example.simplecontroller.ui

import com.example.simplecontroller.model.ButtonPlusMode
import com.example.simplecontroller.model.ButtonPlusSection
import com.example.simplecontroller.model.ButtonPlusSettings
import com.example.simplecontroller.model.ButtonPlusStick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sizes match a wide, short Shoot button: 465 x 271 px, center (232.5, 135.5). */
class ButtonPlusHandlerTest {
    private val walk = ButtonPlusSettings(
        enabled = true, upPayload = "LS:U60", rightPayload = "LS:R60",
        downPayload = "LS:D60", leftPayload = "LS:L60", doubleTapRunLatch = true
    )

    // ── Landing point ──

    @Test
    fun fourWay_splitsAWideButtonThroughItsCorners() {
        assertEquals(ButtonPlusSection.UP, section(walk, 232f, 10f))
        assertEquals(ButtonPlusSection.RIGHT, section(walk, 455f, 135f))
        assertEquals(ButtonPlusSection.DOWN, section(walk, 232f, 260f))
        assertEquals(ButtonPlusSection.LEFT, section(walk, 10f, 135f))
        // Near the top-right corner, just either side of the corner-to-corner divider.
        assertEquals(ButtonPlusSection.UP, section(walk, 430f, 10f))
        assertEquals(ButtonPlusSection.RIGHT, section(walk, 455f, 25f))
    }

    @Test
    fun eightWay_addsTheCorners() {
        val eight = walk.copy(mode = ButtonPlusMode.EIGHT_WAY)
        assertEquals(ButtonPlusSection.UP_RIGHT, section(eight, 440f, 15f))
        assertEquals(ButtonPlusSection.DOWN_RIGHT, section(eight, 440f, 255f))
        assertEquals(ButtonPlusSection.DOWN_LEFT, section(eight, 25f, 255f))
        assertEquals(ButtonPlusSection.UP_LEFT, section(eight, 25f, 15f))
        assertEquals(ButtonPlusSection.UP, section(eight, 232f, 10f))
        assertEquals(ButtonPlusSection.RIGHT, section(eight, 455f, 135f))
    }

    @Test
    fun middleArea_addsNothingUnlessTurnedOff() {
        assertNull(section(walk, 250f, 140f))
        assertEquals(ButtonPlusSection.RIGHT, section(walk.copy(middlePercent = 0f), 250f, 136f))
    }

    @Test
    fun stickMode_usesPositionAndStrengthLimit() {
        val stick = walk.copy(mode = ButtonPlusMode.STICK, stickMaxPercent = 60f)
        val edge = landing(stick, 465f, 135.5f)
        assertEquals(0.6f, edge.stickX, 0.001f)
        assertEquals(0f, edge.stickY, 0.001f)
        val halfway = landing(stick, 232.5f, 135.5f / 2f)
        assertEquals(0f, halfway.stickX, 0.001f)
        assertEquals(-0.3f, halfway.stickY, 0.001f)
        // A corner is outside the stick's circle, so it stays at the limit instead of exceeding it.
        val corner = landing(stick, 465f, 271f)
        assertEquals(0.6f, kotlin.math.hypot(corner.stickX, corner.stickY), 0.001f)
    }

    @Test
    fun dividers_matchTheSectionEdges() {
        assertEquals(4, buttonPlusDividers(walk).size)
        assertEquals(8, buttonPlusDividers(walk.copy(mode = ButtonPlusMode.EIGHT_WAY)).size)
        assertEquals(2, buttonPlusDividers(walk.copy(mode = ButtonPlusMode.STICK)).size)
        assertTrue(buttonPlusDividers(walk.copy(mode = ButtonPlusMode.STICK, doubleTapRunLatch = false)).isEmpty())
        assertTrue(buttonPlusDividers(walk.copy(mode = ButtonPlusMode.STICK)).all { it.second < 0f })
    }

    // ── Locked direction ──

    @Test
    fun landingRightThenSwipingFarLeft_keepsWalkingRightUntilLift() {
        val f = Fixture(walk)
        f.down(RIGHT, 0)
        f.handler.onMove(5f, 135f)
        f.handler.onMove(-300f, 20f)
        assertEquals(listOf("LS 0.6,0.0"), f.events)

        f.up(900)
        assertEquals(listOf("LS 0.6,0.0", "LS 0.0,0.0"), f.events)
        assertFalse(f.handler.hasRuntimeState())
    }

    @Test
    fun stickMode_holdsTheExactLandingPositionUntilLift() {
        val f = Fixture(walk.copy(mode = ButtonPlusMode.STICK, stick = ButtonPlusStick.RIGHT))
        f.down(465f to 0f, 0)
        f.handler.onMove(0f, 271f)
        assertEquals(1, f.events.size)
        val (x, y) = f.events.single().removePrefix("RS ").split(',').map(String::toFloat)
        assertEquals(0.707f, x, 0.001f)
        assertEquals(-0.707f, y, 0.001f)
        f.up(500)
        assertEquals("RS 0.0,0.0", f.events.last())
    }

    @Test
    fun middleAndBlankSections_sendNothingAndLeaveAnotherStickAlone() {
        val f = Fixture(walk.copy(leftPayload = ""))
        f.down(MIDDLE, 0); f.up(500)
        f.down(LEFT, 1000); f.up(1500)
        assertTrue(f.events.isEmpty())
        assertTrue(f.takenOver.isEmpty())
    }

    @Test
    fun stickDirection_takesOverAHeldStickButAKeyDoesNot() {
        val f = Fixture(walk.copy(leftPayload = "A", rightPayload = "LS:R60(D20),X360B"))
        f.down(RIGHT, 0); f.up(500)
        assertEquals(listOf("LS"), f.takenOver)
        f.down(LEFT, 1000); f.up(1500)
        assertEquals(listOf("LS"), f.takenOver)
        assertEquals(listOf("KEY A down", "KEY A up"), f.events.takeLast(2))
    }

    @Test
    fun invalidSection_reportsAndSendsNothing() {
        val f = Fixture(walk.copy(rightPayload = "RELEASE_ALL"))
        f.down(RIGHT, 0)
        assertEquals(1, f.errors.size)
        assertTrue(f.events.isEmpty())
    }

    // ── Base latch ──

    @Test
    fun latchedBase_keepsItsDirectionUntilTheLatchEnds() {
        val f = Fixture(walk)
        f.down(RIGHT, 0)
        f.up(600, baseLatched = true)
        assertEquals(listOf("LS 0.6,0.0"), f.events)
        assertTrue(f.handler.isRetained)

        // The unlatching touch never starts a direction, even on another section.
        f.handler.onDown(LEFT.first, LEFT.second, W, H, 2000)
        f.handler.onBaseUnlatched()
        f.handler.stopDirection()
        f.up(2100)
        assertEquals(listOf("LS 0.6,0.0", "LS 0.0,0.0"), f.events)
        assertFalse(f.handler.hasRuntimeState())
    }

    @Test
    fun cancel_dropsTheDirectionWithoutSendOnReleaseCommands() {
        val f = Fixture(walk.copy(rightPayload = "LS:R60,X360A(SOR)"))
        f.down(RIGHT, 0)
        f.handler.onCancel(baseLatched = false)
        f.scheduler.runUntil(5000)
        assertEquals(listOf("LS 0.6,0.0", "LS 0.0,0.0"), f.events)
    }

    // ── Double-tap run ──

    @Test
    fun doubleTapTop_holdsFullForwardAndClicksOnce() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        assertTrue(f.handler.isRunLatched)
        assertEquals(1, f.runLatches)
        f.scheduler.runUntil(5000)
        assertEquals(
            listOf(
                "LS 0.0,-0.6", "LS 0.0,0.0",   // first tap walks forward at the section's amount
                "LS 0.0,-0.6", "LS 0.0,-1.0",  // second tap goes straight to full forward
                "X360LS_HOLD", "X360LS_RELEASE"
            ),
            f.events
        )
        assertTrue(f.handler.isRunLatched)
    }

    @Test
    fun touchingRightWhileRunning_switchesStraightToRight() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.scheduler.runUntil(1000)
        f.events.clear()

        f.down(RIGHT, 2000)
        assertEquals(listOf("LS 0.6,0.0"), f.events)
        assertFalse(f.handler.isRunLatched)
        f.up(2600)
        assertEquals(listOf("LS 0.6,0.0", "LS 0.0,0.0"), f.events)
    }

    @Test
    fun touchingTopWhileRunning_goesBackToTheSectionAmount() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.scheduler.runUntil(1000)
        f.events.clear()

        f.down(TOP, 2000)
        assertEquals(listOf("LS 0.0,-0.6"), f.events)
        assertFalse(f.handler.isRunLatched)
        f.up(2900)
        assertEquals(listOf("LS 0.0,-0.6", "LS 0.0,0.0"), f.events)
        assertFalse(f.handler.hasRuntimeState())
    }

    @Test
    fun touchingTheMiddleWhileRunning_justStops() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.scheduler.runUntil(1000)
        f.events.clear()
        f.down(MIDDLE, 2000)
        assertEquals(listOf("LS 0.0,0.0"), f.events)
    }

    @Test
    fun touchingBeforeTheClickLands_cancelsTheClick() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.down(RIGHT, f.lastUp + 10)
        f.scheduler.runUntil(5000)
        assertTrue(f.events.none { it.startsWith("X360LS") })
    }

    @Test
    fun touchingDuringTheClick_letsGoOfItImmediately() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.scheduler.runUntil(f.lastUp + 60)
        assertEquals("X360LS_HOLD", f.events.last())
        f.down(RIGHT, f.lastUp + 70)
        assertTrue("X360LS_RELEASE" in f.events)
        assertEquals(1, f.events.count { it == "X360LS_HOLD" })
    }

    @Test
    fun slowMovedOrMisplacedTaps_neverLatchTheRun() {
        fun latched(action: Fixture.() -> Unit) = Fixture(walk).apply(action).handler.isRunLatched
        assertFalse("gap too long", latched { down(TOP, 0); up(80); down(TOP, 280); up(360) })
        assertFalse("second held", latched { down(TOP, 0); up(80); down(TOP, 160); up(600) })
        assertFalse("first held", latched { down(TOP, 0); up(400); down(TOP, 460); up(520) })
        assertFalse("second on right", latched { down(TOP, 0); up(80); down(RIGHT, 160); up(240) })
        assertFalse("second aimed", latched {
            down(TOP, 0); up(80); down(TOP, 160); handler.onMove(TOP.first + 60f, TOP.second); up(240)
        })
        assertFalse("double tap on right", latched { down(RIGHT, 0); up(80); down(RIGHT, 160); up(240) })
        assertTrue("control case", latched { down(TOP, 0); up(80); down(TOP, 160); up(240) })
    }

    @Test
    fun runLatch_isOffByDefaultAndNeverStartsOnALatchedBase() {
        assertFalse(ButtonPlusSettings().doubleTapRunLatch)
        Fixture(walk.copy(doubleTapRunLatch = false)).apply {
            doubleTapTop(0)
            assertFalse(handler.isRunLatched)
            assertFalse(handler.hasRuntimeState())
        }
        Fixture(walk).apply {
            down(TOP, 0); up(80); down(TOP, 160); up(240, baseLatched = true)
            assertFalse(handler.isRunLatched)
        }
    }

    @Test
    fun otherStickInputAndRecenter_endOnlyAMatchingHeldStick() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.scheduler.runUntil(1000)
        assertFalse(f.handler.releaseRetained("RS"))
        assertTrue(f.handler.isRunLatched)
        assertTrue(f.handler.releaseRetained("LS"))
        assertEquals("LS 0.0,0.0", f.events.last())
        assertFalse(f.handler.hasRuntimeState())

        // A finger still on the button keeps its direction.
        f.down(RIGHT, 2000)
        assertFalse(f.handler.releaseRetained("LS"))
        assertEquals("LS 0.6,0.0", f.events.last())
    }

    @Test
    fun releaseAll_stopsTheRunAndEveryPendingClick() {
        val f = Fixture(walk)
        f.doubleTapTop(0)
        f.handler.releaseAll()
        f.scheduler.runUntil(5000)
        assertEquals("LS 0.0,0.0", f.events.last())
        assertTrue(f.events.none { it.startsWith("X360LS") })
        assertFalse(f.handler.hasRuntimeState())
    }

    private fun landing(settings: ButtonPlusSettings, x: Float, y: Float) = buttonPlusLanding(x, y, W, H, settings)
    private fun section(settings: ButtonPlusSettings, x: Float, y: Float) = landing(settings, x, y).section

    private class Fixture(settings: ButtonPlusSettings) {
        val events = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val takenOver = mutableListOf<String>()
        val scheduler = FakeScheduler()
        var runLatches = 0
        var lastUp = 0L
        private val transport = object : ButtonAimPayloadTransport {
            override fun sendCommand(command: String) { events += command }
            override fun sendKey(key: String, pressed: Boolean) { events += "KEY $key ${if (pressed) "down" else "up"}" }
            // Adding zero turns the parser's -0.0 into 0.0 for readable comparisons.
            override fun sendStickMacro(stickName: String, x: Float, y: Float) { events += "$stickName ${x + 0f},${y + 0f}" }
            override fun onCameraFollow(command: String) = Unit
            override fun onScrollToggle() = Unit
            override fun onReleaseAll() = Unit
        }
        val handler = ButtonPlusHandler(
            settings = { settings },
            executor = ButtonAimPayloadExecutor(transport, scheduler),
            takeOverStick = { takenOver += it },
            onPayloadError = { errors += it },
            onRunLatched = { runLatches++ }
        )

        fun down(point: Pair<Float, Float>, time: Long) {
            scheduler.runUntil(time)
            handler.onDown(point.first, point.second, W, H, time)
            handler.startDirection()
        }

        fun up(time: Long, baseLatched: Boolean = false) {
            scheduler.runUntil(time)
            handler.onUp(time, baseLatched)
            lastUp = time
        }

        fun doubleTapTop(start: Long) {
            down(TOP, start); up(start + 80); down(TOP, start + 160); up(start + 240)
        }
    }

    private class FakeScheduler : ButtonAimPayloadScheduler {
        private class Task(val due: Long, val run: () -> Unit) { var canceled = false }
        private val tasks = mutableListOf<Task>()
        private var now = 0L
        override fun schedule(delayMs: Long, task: () -> Unit): ButtonAimScheduledTask {
            val entry = Task(now + delayMs, task).also(tasks::add)
            return ButtonAimScheduledTask { entry.canceled = true }
        }
        fun runUntil(time: Long) {
            while (true) {
                val next = tasks.filter { !it.canceled && it.due <= time }.minByOrNull { it.due } ?: break
                tasks.remove(next)
                now = next.due
                next.run()
            }
            now = maxOf(now, time)
        }
    }

    private companion object {
        const val W = 465f
        const val H = 271f
        val TOP = 232f to 15f
        val RIGHT = 445f to 135f
        val LEFT = 20f to 135f
        val MIDDLE = 235f to 138f
    }
}
