package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchStageAction
import com.example.simplecontroller.ui.TouchContactLevel.AIM_ONLY
import com.example.simplecontroller.ui.TouchContactLevel.HIGH
import com.example.simplecontroller.ui.TouchContactLevel.LOW
import com.example.simplecontroller.ui.TouchContactLevel.MEDIUM
import org.junit.Assert.*
import org.junit.Test

/** "Stay on across touches": each fresh squeeze into the stage flips it, and it lasts across lifts. */
class TouchAimStageToggleTest {
    private val high = setOf(HIGH)

    private fun tracker(confirmMs: Long = 0L) = TouchAimStageToggleTracker { confirmMs }

    private fun TouchAimStageToggleTracker.target(
        level: TouchContactLevel,
        timeMs: Long,
        toggleable: Set<TouchContactLevel> = high,
        heldOff: Boolean = false,
        allowed: (TouchContactLevel) -> Boolean = { true }
    ) = onTarget(level, timeMs, toggleable, allowed, heldOff)

    @Test fun squeeze_turnsOn_staysOnThroughRelaxAndLift_andTheNextTouchsSqueezeTurnsItOff() {
        val t = tracker()
        t.startTouch()
        t.target(MEDIUM, 0L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 10L))
        assertEquals(high, t.on)
        t.target(MEDIUM, 20L) // relax
        t.endTouch()
        assertEquals(high, t.on) // still on with the finger up
        t.startTouch()
        t.target(AIM_ONLY, 100L)
        t.target(MEDIUM, 110L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 120L))
        assertTrue(t.on.isEmpty())
    }

    @Test fun holdingTheSqueeze_neverFlickers() {
        val t = tracker()
        t.startTouch()
        assertEquals(1, t.target(HIGH, 0L).size)
        for (time in 10L..500L step 10L) assertTrue(t.target(HIGH, time).isEmpty())
        assertTrue(t.onTime(1_000L, heldOff = false).isEmpty())
        assertEquals(high, t.on)
    }

    @Test fun relaxThenSqueezeAgain_inTheSameTouch_flipsItBack() {
        val t = tracker()
        t.startTouch()
        t.target(HIGH, 0L)
        assertEquals(high, t.on)
        t.target(MEDIUM, 50L) // below High (the target already includes hysteresis)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 60L))
        t.target(LOW, 70L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 80L))
        assertEquals(high, t.on)
    }

    @Test fun flipWaitsForTheStagesConfirmation_andADipRestartsIt() {
        val t = tracker(confirmMs = 100L)
        t.startTouch()
        assertTrue(t.target(HIGH, 0L).isEmpty())
        assertEquals(100L, t.nextDeadlineMs())
        t.target(MEDIUM, 50L) // dipped before 100 ms: no flip, timer dropped
        assertNull(t.nextDeadlineMs())
        t.target(HIGH, 60L)
        assertTrue(t.onTime(159L, heldOff = false).isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(160L, heldOff = false))
        assertNull(t.nextDeadlineMs())
    }

    @Test fun aLandingThatAlreadyReachesTheStage_countsAsASqueeze() {
        val t = tracker()
        t.startTouch()
        t.target(HIGH, 0L)
        t.endTouch()
        t.startTouch()
        // Every stage is armed at touch-down, so a big landing flips it off (confirmation, quick
        // rise, growth or the movement gate are what prevent that).
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 100L))
    }

    @Test fun aSqueezeStillWaitingAtLift_doesNotCount() {
        val t = tracker(confirmMs = 100L)
        t.startTouch()
        t.target(HIGH, 0L)
        t.endTouch()
        assertNull(t.nextDeadlineMs())
        assertTrue(t.onTime(500L, heldOff = false).isEmpty())
        assertTrue(t.on.isEmpty())
    }

    @Test fun tapGuard_holdsFlipsOff_thenASqueezeStillHeldCountsFromWhenItEnds() {
        val t = tracker(confirmMs = 50L)
        t.startTouch()
        assertTrue(t.target(HIGH, 0L, heldOff = true).isEmpty())
        assertNull(t.nextDeadlineMs())
        assertTrue(t.onTime(180L, heldOff = false).isEmpty()) // guard ended at 180 ms: timer starts
        assertEquals(230L, t.nextDeadlineMs())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(230L, heldOff = false))
    }

    @Test fun clickLockEngaging_discardsAPendingSqueeze() {
        val t = tracker(confirmMs = 100L)
        t.startTouch()
        t.target(HIGH, 0L)
        t.discardPending()
        assertNull(t.nextDeadlineMs())
        // The squeeze is still held, so the next check starts a fresh timer from then.
        assertTrue(t.onTime(200L, heldOff = false).isEmpty())
        assertEquals(300L, t.nextDeadlineMs())
        assertTrue(t.onTime(299L, heldOff = false).isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(300L, heldOff = false))
    }

    @Test fun onlyToggleStagesThatAreAllowed_flip() {
        val t = tracker()
        t.startTouch()
        assertTrue(t.target(HIGH, 0L, toggleable = emptySet()).isEmpty())
        assertTrue(t.target(HIGH, 10L, allowed = { it != HIGH }).isEmpty()) // e.g. quick rise not seen
        assertTrue(t.on.isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 20L))
    }

    @Test fun squeezingToHigh_passesThroughAndFlipsAMediumToggleToo() {
        val t = tracker()
        t.startTouch()
        val flips = t.target(HIGH, 0L, toggleable = setOf(MEDIUM, HIGH))
        assertEquals(setOf(TouchAimStageToggleFlip(MEDIUM, true), TouchAimStageToggleFlip(HIGH, true)), flips.toSet())
        // Relax only below High: High re-arms, Medium (still reached) doesn't.
        t.target(MEDIUM, 10L, toggleable = setOf(MEDIUM, HIGH))
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 20L, toggleable = setOf(MEDIUM, HIGH)))
        assertEquals(setOf(MEDIUM), t.on)
    }

    @Test fun clear_turnsEverythingOff() {
        val t = tracker()
        t.startTouch()
        t.target(HIGH, 0L, toggleable = setOf(LOW, HIGH))
        assertEquals(setOf(LOW, HIGH), t.on)
        t.clear()
        assertTrue(t.on.isEmpty())
        assertNull(t.nextDeadlineMs())
    }

    @Test fun appliedContact_capsAToggleStageThatIsOff_andLetsOneThatIsOnStayActive() {
        // Turned off while still squeezed: High can't be the active level, Medium takes over.
        assertEquals(TouchAimAppliedContact(MEDIUM, emptySet()),
            touchAimAppliedContact(HIGH, emptySet(), heldOff = false, carried = emptySet(), toggledOff = high))
        // A Medium toggle that is also off steps down past it.
        assertEquals(LOW, touchAimAppliedContact(HIGH, emptySet(), false, emptySet(), setOf(MEDIUM, HIGH)).level)
        // A toggle that is on (passed as latched) keeps the level up after the finger relaxes.
        assertEquals(TouchAimAppliedContact(HIGH, high),
            touchAimAppliedContact(AIM_ONLY, high, heldOff = false, carried = emptySet()))
        // During the click-lock tap guard, a toggle from an earlier touch (carried) still applies.
        assertEquals(TouchAimAppliedContact(HIGH, high),
            touchAimAppliedContact(MEDIUM, high, heldOff = true, carried = high))
        // With no toggles the result is exactly the earlier one.
        assertEquals(touchAimAppliedContact(MEDIUM, setOf(LOW), false, emptySet()),
            touchAimAppliedContact(MEDIUM, setOf(LOW), false, emptySet(), emptySet()))
    }

    @Test fun keepHoldingBetweenTouches_keepsTheTriggerUp_thenTheNextTouchsSqueezeReleasesIt() {
        val f = Fixture()
        val stages = listOf(stage(MEDIUM, "LT:1.0"), stage(HIGH, "RT:1.0"))
        // Squeeze: High turns on (Keep lower holds also holds Medium).
        f.controller.transition(stages, HIGH, true, emptySet(), high)
        assertEquals(listOf("LT:1.0", "RT:1.0"), f.events)
        // Relaxing keeps the level at High (the toggle is on), so both stay while touching...
        f.controller.transition(stages, HIGH, true, emptySet(), high)
        assertEquals(listOf("LT:1.0", "RT:1.0"), f.events)
        // ...and lifting keeps only the toggled stage's RT.
        f.controller.finish(cancelled = false, keepLevels = high)
        assertEquals(listOf("LT:1.0", "RT:1.0", "LT:0.0"), f.events)
        // Retouch: still on, so Medium comes back under it without a new RT edge.
        f.controller.transition(stages, HIGH, true, emptySet(), high)
        assertEquals(listOf("LT:1.0", "RT:1.0", "LT:0.0", "LT:1.0"), f.events)
        // Squeeze again: High is off and capped to Medium, so RT releases while LT stays.
        val off = touchAimAppliedContact(HIGH, emptySet(), false, emptySet(), toggledOff = high)
        f.controller.transition(stages, off.level, true, emptySet(), off.latched)
        assertEquals(listOf("LT:1.0", "RT:1.0", "LT:0.0", "LT:1.0", "RT:0.0"), f.events)
    }

    @Test fun withoutKeepHolding_theStageReleasesAtLift_andComesBackAtTheNextTouch() {
        val f = Fixture()
        val stages = listOf(stage(HIGH, "RT:1.0"))
        f.controller.transition(stages, HIGH, false, emptySet(), high)
        f.controller.finish(cancelled = false) // not kept
        assertEquals(listOf("RT:1.0", "RT:0.0"), f.events)
        f.controller.transition(stages, HIGH, false, emptySet(), high) // touch-down, toggle still on
        assertEquals(listOf("RT:1.0", "RT:0.0", "RT:1.0"), f.events)
    }

    @Test fun hardRelease_dropsAKeptToggleStage() {
        val f = Fixture()
        val stages = listOf(stage(HIGH, "RT:1.0"))
        f.controller.transition(stages, HIGH, false, emptySet(), high)
        f.controller.finish(cancelled = false, keepLevels = high)
        f.controller.finish(cancelled = true)
        assertEquals(listOf("RT:1.0", "RT:0.0"), f.events)
    }

    private fun stage(level: TouchContactLevel, payload: String) =
        TouchAimPayloadStage(level, payload, TouchStageAction.HOLD)

    private class Fixture {
        val events = mutableListOf<String>()
        val executor = ButtonAimPayloadExecutor(object : ButtonAimPayloadTransport {
            override fun sendCommand(command: String) { events += command }
            override fun sendKey(key: String, pressed: Boolean) { events += "$key:$pressed" }
            override fun sendStickMacro(stickName: String, x: Float, y: Float) { events += "$stickName:$x,$y" }
            override fun onCameraFollow(command: String) = error("Unexpected edge action")
            override fun onScrollToggle() = error("Unexpected edge action")
            override fun onReleaseAll() = error("Unexpected edge action")
        }, ButtonAimPayloadScheduler { _, _ -> ButtonAimScheduledTask { } })
        val controller = TouchAimStagePayloadController(executor) { error(it) }
    }
}
