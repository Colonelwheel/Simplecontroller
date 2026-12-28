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

    // "Turn off only at the start of a touch" (600 ms window) and "turn off after not touching".

    private fun startOnlyTracker(confirmMs: Long = 0L, windowMs: Long = 600L) =
        TouchAimStageToggleTracker { confirmMs }.apply { offWindowMs = { if (it == HIGH) windowMs else null } }

    @Test fun touchStartOnly_relaxingAndBigTurnsInTheSameTouch_cantTurnItOff() {
        val t = startOnlyTracker()
        t.startTouch(0L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 300L))
        t.target(MEDIUM, 400L) // relax to fine-tune
        assertTrue(t.target(HIGH, 500L).isEmpty()) // a big turn grows the finger back to High
        t.target(LOW, 900L)
        assertTrue(t.target(HIGH, 1_500L).isEmpty())
        assertEquals(high, t.on)
    }

    @Test fun touchStartOnly_aSqueezeRightAfterTouchingTurnsItOff_andItCantComeBackInThatTouch() {
        val t = startOnlyTracker()
        t.startTouch(0L)
        t.target(HIGH, 100L) // on
        t.endTouch(1_000L)
        t.startTouch(2_000L)
        t.target(AIM_ONLY, 2_000L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 2_300L))
        t.target(MEDIUM, 2_400L)
        assertTrue(t.target(HIGH, 2_500L).isEmpty()) // one change per touch: stays off
        assertTrue(t.on.isEmpty())
        // Turning on isn't limited to the start of a touch.
        t.endTouch(3_000L)
        t.startTouch(4_000L)
        t.target(MEDIUM, 4_000L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 9_000L))
    }

    @Test fun touchStartOnly_aSqueezeAfterTheWindowNeverTurnsItOff() {
        val t = startOnlyTracker()
        t.startTouch(0L)
        t.target(HIGH, 0L) // on
        t.endTouch(100L)
        t.startTouch(1_000L)
        t.target(MEDIUM, 1_000L)
        assertTrue(t.target(HIGH, 1_601L).isEmpty()) // 601 ms after touching down
        t.target(MEDIUM, 1_700L)
        assertTrue(t.target(HIGH, 1_800L).isEmpty())
        assertEquals(high, t.on)
    }

    @Test fun touchStartOnly_theWindowCountsUntilTheChangeRegisters_includingTapGuardAndConfirmation() {
        // Like the phone: tap guard until 180 ms, then High's 100 ms confirmation.
        val t = startOnlyTracker(confirmMs = 100L)
        t.startTouch(0L)
        t.target(HIGH, 0L)
        t.onTime(100L, heldOff = false) // on
        t.endTouch(200L)
        t.startTouch(1_000L)
        assertTrue(t.target(HIGH, 1_050L, heldOff = true).isEmpty())
        assertTrue(t.onTime(1_180L, heldOff = false).isEmpty()) // guard ends, confirmation starts
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.onTime(1_280L, heldOff = false))
        // A squeeze whose confirmation would finish after the window doesn't count.
        t.endTouch(1_300L)
        t.startTouch(2_000L)
        t.target(HIGH, 2_000L)
        t.onTime(2_100L, heldOff = false) // on again (turning on has no window)
        t.endTouch(2_200L)
        t.startTouch(3_000L)
        t.target(MEDIUM, 3_000L)
        assertTrue(t.target(HIGH, 3_550L).isEmpty())
        assertTrue(t.onTime(3_650L, heldOff = false).isEmpty()) // 650 ms > 600 ms
        assertEquals(high, t.on)
    }

    @Test fun idleOff_turnsItOffAfterTheTimeWithoutTouching() {
        val t = TouchAimStageToggleTracker { 0L }.apply { offAfterIdleMs = { if (it == HIGH) 5_000L else null } }
        t.startTouch(0L)
        t.target(HIGH, 0L)
        t.endTouch(1_000L)
        assertEquals(6_000L, t.idleDeadlineMs())
        assertTrue(t.expireIdle(5_999L).isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.expireIdle(6_000L))
        assertTrue(t.on.isEmpty())
        assertNull(t.idleDeadlineMs())
    }

    @Test fun idleOff_touchingAgainStopsTheCountdown_andTheNextLiftRestartsIt() {
        val t = TouchAimStageToggleTracker { 0L }.apply { offAfterIdleMs = { 5_000L } }
        t.startTouch(0L)
        t.target(HIGH, 0L)
        t.endTouch(1_000L)
        t.startTouch(5_500L)
        assertNull(t.idleDeadlineMs())
        assertTrue(t.expireIdle(20_000L).isEmpty()) // touching: never expires
        assertEquals(high, t.on)
        t.endTouch(21_000L)
        assertEquals(26_000L, t.idleDeadlineMs())
    }

    @Test fun idleOff_eachStageUsesItsOwnTime_andBlankNeverExpires() {
        val times = mapOf(MEDIUM to 2_000L, HIGH to 5_000L)
        val t = TouchAimStageToggleTracker { 0L }.apply { offAfterIdleMs = { times[it] } }
        t.startTouch(0L)
        t.target(HIGH, 0L, toggleable = setOf(LOW, MEDIUM, HIGH))
        assertEquals(setOf(LOW, MEDIUM, HIGH), t.on)
        t.endTouch(0L)
        assertEquals(2_000L, t.idleDeadlineMs())
        assertEquals(listOf(TouchAimStageToggleFlip(MEDIUM, false)), t.expireIdle(2_000L))
        assertEquals(5_000L, t.idleDeadlineMs())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.expireIdle(5_000L))
        assertNull(t.idleDeadlineMs())
        assertEquals(setOf(LOW), t.on)
    }

    @Test fun idleOff_releasesAStageStillHeldBetweenTouches() {
        val f = Fixture()
        val stages = listOf(stage(HIGH, "RT:1.0"))
        f.controller.transition(stages, HIGH, false, emptySet(), high)
        f.controller.finish(cancelled = false, keepLevels = high) // Keep holding: RT stays up
        assertEquals(listOf("RT:1.0"), f.events)
        f.controller.releaseKept(high)
        assertEquals(listOf("RT:1.0", "RT:0.0"), f.events)
        f.controller.releaseKept(high) // nothing left to release
        f.controller.finish(cancelled = true)
        assertEquals(listOf("RT:1.0", "RT:0.0"), f.events)
    }

    // "Turn back on if I keep squeezing": a squeeze that turns it off brings it back if held.

    /** Like Fortnite 2's High: 100 ms confirmation, turn off only within 600 ms, back on after 400 ms. */
    private fun relatchTracker(confirmMs: Long = 100L, windowMs: Long? = 600L, holdMs: Long? = 400L) =
        TouchAimStageToggleTracker { confirmMs }.apply {
            offWindowMs = { if (it == HIGH) windowMs else null }
            relatchHoldMs = { if (it == HIGH) holdMs else null }
        }

    /** Turns High on in one touch, lifts, and touches again at [touchMs] without squeezing yet. */
    private fun TouchAimStageToggleTracker.onThenRetouch(touchMs: Long = 2_000L) {
        startTouch(0L)
        target(HIGH, 0L)
        onTime(100L, heldOff = false)
        assertEquals(high, on)
        endTouch(500L)
        startTouch(touchMs)
        target(AIM_ONLY, touchMs)
    }

    @Test fun relatch_anAccidentalSqueezeTurnsItOff_butKeepSqueezingAndItComesBackOn() {
        val t = relatchTracker()
        t.onThenRetouch()
        t.target(HIGH, 2_050L) // the retouch grows straight to High
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.onTime(2_150L, heldOff = false))
        assertTrue(t.on.isEmpty())
        assertEquals(2_550L, t.nextDeadlineMs()) // 400 ms after the turn-off registered
        assertTrue(t.target(HIGH, 2_300L).isEmpty())
        assertTrue(t.onTime(2_549L, heldOff = false).isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(2_550L, heldOff = false))
        assertEquals(high, t.on)
        assertNull(t.nextDeadlineMs())
        // Back on, relaxing and big turns in this touch can't turn it off again.
        t.target(MEDIUM, 2_700L)
        assertTrue(t.target(HIGH, 2_800L).isEmpty())
        assertTrue(t.onTime(3_000L, heldOff = false).isEmpty())
        t.target(LOW, 3_100L)
        assertTrue(t.target(HIGH, 3_200L).isEmpty())
        assertEquals(high, t.on)
        // ...and it stays on across the lift like any other time it's on.
        t.endTouch(3_500L)
        assertEquals(high, t.on)
    }

    @Test fun relatch_relaxingBelowTheStageBeforeTheTime_keepsItOff() {
        val t = relatchTracker()
        t.onThenRetouch()
        t.target(HIGH, 2_000L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.onTime(2_100L, heldOff = false))
        t.target(MEDIUM, 2_499L) // relaxed 1 ms before it would come back
        assertNull(t.nextDeadlineMs())
        assertTrue(t.target(HIGH, 2_600L).isEmpty()) // squeezing again doesn't bring it back
        assertTrue(t.onTime(5_000L, heldOff = false).isEmpty())
        assertTrue(t.on.isEmpty())
    }

    @Test fun relatch_liftingBeforeTheTime_keepsItOff() {
        val t = relatchTracker()
        t.onThenRetouch()
        t.target(HIGH, 2_000L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.onTime(2_100L, heldOff = false))
        t.endTouch(2_300L)
        assertNull(t.nextDeadlineMs())
        assertTrue(t.onTime(3_000L, heldOff = false).isEmpty())
        assertTrue(t.on.isEmpty())
        t.startTouch(4_000L)
        t.target(MEDIUM, 4_000L)
        assertTrue(t.on.isEmpty())
    }

    @Test fun relatch_turningOnIsStillImmediate_andWithoutTheSettingItNeverComesBack() {
        val t = relatchTracker(confirmMs = 0L)
        t.startTouch(0L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.target(HIGH, 10L)) // no wait to turn on
        assertNull(t.nextDeadlineMs())
        val plain = relatchTracker(confirmMs = 0L, holdMs = null)
        plain.startTouch(0L)
        plain.target(HIGH, 0L)
        plain.endTouch(100L)
        plain.startTouch(1_000L)
        plain.target(AIM_ONLY, 1_000L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), plain.target(HIGH, 1_100L))
        assertNull(plain.nextDeadlineMs())
        assertTrue(plain.target(HIGH, 9_000L).isEmpty())
        assertTrue(plain.onTime(9_000L, heldOff = false).isEmpty())
        assertTrue(plain.on.isEmpty())
    }

    @Test fun relatch_withoutTouchStartOnly_itCanStillBeTurnedOffAgainAfterRelaxing() {
        val t = relatchTracker(confirmMs = 0L, windowMs = null)
        t.startTouch(0L)
        t.target(HIGH, 0L) // on
        t.target(MEDIUM, 100L)
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 200L))
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(600L, heldOff = false)) // held 400 ms
        t.target(MEDIUM, 700L) // relaxing makes the next squeeze fresh again
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 800L))
        t.target(MEDIUM, 900L) // quick squeeze and relax: it stays off
        assertTrue(t.onTime(2_000L, heldOff = false).isEmpty())
        assertTrue(t.on.isEmpty())
    }

    @Test fun relatch_waitsOutTheTapGuard_andClickLockEngagingCancelsIt() {
        val t = relatchTracker(confirmMs = 0L)
        t.onThenRetouch()
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), t.target(HIGH, 2_100L))
        assertTrue(t.target(HIGH, 2_300L, heldOff = true).isEmpty())
        assertNull(t.nextDeadlineMs()) // nothing comes back while held off
        assertTrue(t.onTime(2_600L, heldOff = true).isEmpty())
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(2_700L, heldOff = false))

        val locked = relatchTracker(confirmMs = 0L)
        locked.onThenRetouch()
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, false)), locked.target(HIGH, 2_100L))
        locked.discardPending() // click lock engaged with that press
        assertNull(locked.nextDeadlineMs())
        assertTrue(locked.onTime(3_000L, heldOff = false).isEmpty())
        assertTrue(locked.on.isEmpty())
    }

    @Test fun relatch_eachStageUsesItsOwnTime() {
        val t = TouchAimStageToggleTracker { 0L }.apply { relatchHoldMs = { if (it == HIGH) 400L else null } }
        val both = setOf(MEDIUM, HIGH)
        t.startTouch(0L)
        t.target(HIGH, 0L, toggleable = both)
        assertEquals(both, t.on)
        t.target(LOW, 50L, toggleable = both)
        assertEquals(2, t.target(HIGH, 100L, toggleable = both).size) // both turn off
        assertEquals(listOf(TouchAimStageToggleFlip(HIGH, true)), t.onTime(500L, heldOff = false))
        assertEquals(setOf(HIGH), t.on) // Medium has no turn-back-on time
        assertTrue(t.onTime(5_000L, heldOff = false).isEmpty())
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
