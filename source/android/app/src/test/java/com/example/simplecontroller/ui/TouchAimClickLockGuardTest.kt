package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimClickLockSettings
import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions
import com.example.simplecontroller.ui.TouchContactLevel.AIM_ONLY
import com.example.simplecontroller.ui.TouchContactLevel.HIGH
import com.example.simplecontroller.ui.TouchContactLevel.LOW
import com.example.simplecontroller.ui.TouchContactLevel.MEDIUM
import org.junit.Assert.*
import org.junit.Test

/** Click-lock tap guard, re-measuring at lock, and Medium growth while locked. */
class TouchAimClickLockGuardTest {
    private val lockSettings = TouchAimClickLockSettings(enabled = true, holdToLockMs = 250L)
    private val detector = TouchAimClickLockDetector { lockSettings }

    // Tyler's growth setup at the time: Medium +0.4 that must rise 0.4 within 650 ms.
    private var config = TouchAimContactConfig(
        riseSmoothing = 1f, easeOffSmoothing = null,
        lowThreshold = 2f, mediumThreshold = 4f, highThreshold = 5.2f, hysteresis = 0.05f,
        growth = TouchAimGrowthSettings(enabled = true, settleMs = 60L,
            lowGrowth = 0.1f, mediumGrowth = 0.4f, highGrowth = 1.2f),
        lowOptions = TouchAimStageOptions(),
        mediumOptions = TouchAimStageOptions(quickRiseAmount = 0.4f, quickRiseWindowMs = 650L),
        highOptions = TouchAimStageOptions()
    )

    @Test fun freshStillTouch_isGuardedOnlyWhileItCouldStillBeATap() {
        detector.onDown(1000L, 0f, 0f)
        assertTrue(detector.couldBeTapOrLock(1000L))
        assertTrue(detector.couldBeTapOrLock(1180L))
        assertEquals(1181L, detector.tapOrLockDeadlineMs(1100L))
        assertFalse(detector.couldBeTapOrLock(1181L))
        assertNull(detector.tapOrLockDeadlineMs(1181L))
        detector.onUp(1300L, 0f, 0f)
        assertFalse(detector.couldBeTapOrLock(1300L)) // no finger, no guard
    }

    @Test fun movingPastTheTapMovement_endsTheGuardAtOnce() {
        detector.onDown(0L, 0f, 0f)
        detector.onMove(15f, 0f)
        assertTrue(detector.couldBeTapOrLock(50L))
        detector.onMove(21f, 0f)
        assertFalse(detector.couldBeTapOrLock(50L))
        assertNull(detector.tapOrLockDeadlineMs(50L))
    }

    @Test fun armedSecondTouch_isGuardedUntilItLocks_andARetouchWhileLockedOnlyForTheTapTime() {
        detector.onDown(0L, 0f, 0f)
        detector.onUp(100L, 0f, 0f) // clean tap
        detector.onDown(200L, 0f, 0f) // armed second touch
        assertEquals(450L, detector.tapOrLockDeadlineMs(300L))
        assertTrue(detector.couldBeTapOrLock(420L)) // past the tap time, still waiting to lock
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onTime(450L))
        assertFalse(detector.couldBeTapOrLock(450L)) // the locking touch is never a tap
        detector.onUp(900L, 0f, 0f)
        assertTrue(detector.isLocked)
        // A retouch while locked could be the unlock tap.
        detector.onDown(1000L, 0f, 0f)
        assertEquals(1181L, detector.tapOrLockDeadlineMs(1000L))
    }

    @Test fun guard_holdsOffNewStages_butKeepsLatchesCarriedFromEarlierTouches() {
        assertEquals(TouchAimAppliedContact(MEDIUM, emptySet()),
            touchAimAppliedContact(MEDIUM, emptySet(), heldOff = false, carried = emptySet()))
        assertEquals(TouchAimAppliedContact(HIGH, setOf(HIGH)),
            touchAimAppliedContact(LOW, setOf(HIGH), heldOff = false, carried = emptySet()))
        // A stage confirmed or latched during this touch waits while held off.
        assertEquals(TouchAimAppliedContact(AIM_ONLY, emptySet()),
            touchAimAppliedContact(MEDIUM, setOf(MEDIUM), heldOff = true, carried = emptySet()))
        // A "latch until click lock is off" stage kept from the previous touch stays held.
        assertEquals(TouchAimAppliedContact(MEDIUM, setOf(MEDIUM)),
            touchAimAppliedContact(HIGH, setOf(MEDIUM, HIGH), heldOff = true, carried = setOf(MEDIUM)))
    }

    @Test fun squeezeAlreadyHeldWhenTheTapTimeEnds_appliesAtOnce() {
        val confirmation = TouchAimStageConfirmation { if (it == MEDIUM) 60L else 0L }
        detector.onDown(0L, 0f, 0f)
        confirmation.onTarget(MEDIUM, 100L)
        confirmation.onTime(160L)
        assertEquals(MEDIUM, confirmation.confirmedLevel)
        assertEquals(AIM_ONLY, touchAimAppliedContact(
            confirmation.confirmedLevel, emptySet(), detector.couldBeTapOrLock(170L), emptySet()).level)
        val guardEnd = detector.tapOrLockDeadlineMs(170L)!!
        assertEquals(181L, guardEnd)
        assertEquals(MEDIUM, touchAimAppliedContact(
            confirmation.confirmedLevel, emptySet(), detector.couldBeTapOrLock(guardEnd), emptySet()).level)
    }

    @Test fun restartGrowth_measuresFromTheLockMoment_soHoldingStillToLockIsNotADS() {
        fun landAndSettle(tracker: TouchAimContactTracker) {
            tracker.start(0L)
            tracker.onSample(2.0f, 10L, AIM_ONLY) // landing
            tracker.onSample(3.0f, 45L, AIM_ONLY) // settle tail
            assertEquals(AIM_ONLY, tracker.onSample(3.0f, 60L, AIM_ONLY))
            assertEquals(3.0f, tracker.baseline!!, 0.0001f)
        }
        // Without the restart, flattening to 3.45 while holding still for the lock is ADS.
        val plain = TouchAimContactTracker { config }
        landAndSettle(plain)
        assertEquals(MEDIUM, plain.onSample(3.45f, 250L, AIM_ONLY))

        val locked = TouchAimContactTracker { config }
        landAndSettle(locked)
        locked.restartGrowth(240L)
        assertEquals(AIM_ONLY, locked.onSample(3.45f, 250L, AIM_ONLY)) // new settle
        assertEquals(AIM_ONLY, locked.onSample(3.45f, 285L, AIM_ONLY))
        assertEquals(AIM_ONLY, locked.onSample(3.45f, 300L, AIM_ONLY))
        assertEquals(3.45f, locked.baseline!!, 0.0001f)
        // A real squeeze after the lock still reaches ADS (3.45 + 0.4).
        assertEquals(MEDIUM, locked.onSample(3.9f, 400L, AIM_ONLY))
    }

    @Test fun restartGrowth_stopsTheLandingFromCountingAsAQuickRise() {
        config = config.copy(growth = TouchAimGrowthSettings()) // fixed thresholds 2 / 4 / 5.2
        fun land(tracker: TouchAimContactTracker) {
            tracker.start(0L)
            tracker.onSample(2.0f, 0L, AIM_ONLY)
            tracker.onSample(3.9f, 100L, LOW)
            tracker.onSample(3.9f, 200L, LOW)
        }
        val plain = TouchAimContactTracker { config }
        land(plain)
        assertEquals(MEDIUM, plain.onSample(4.05f, 300L, LOW)) // +2.05 since landing counts
        val locked = TouchAimContactTracker { config }
        land(locked)
        locked.restartGrowth(250L)
        assertEquals(LOW, locked.onSample(4.05f, 300L, LOW)) // only post-lock samples count
        assertFalse(locked.isAllowed(MEDIUM))
    }

    @Test fun lockedMediumGrowth_raisesMedium_andHighNeverFallsBelowIt() {
        fun settled(c: TouchAimContactConfig) = TouchAimContactTracker { c }.also {
            it.start(0L)
            it.onSample(3f, 60L, AIM_ONLY) // baseline 3.0
        }
        val plainConfig = config.copy(mediumOptions = TouchAimStageOptions())
        assertEquals(MEDIUM, settled(plainConfig).onSample(3.5f, 70L, AIM_ONLY))
        // While locked with 0.8: Medium starts at 3.8 instead of 3.4.
        val locked = settled(plainConfig.copy(mediumGrowthOverride = 0.8f))
        assertEquals(LOW, locked.onSample(3.5f, 70L, AIM_ONLY))
        assertEquals(MEDIUM, locked.onSample(3.85f, 80L, LOW))
        // Above High growth (1.2): High rises to match, so it can't bring ADS in early.
        val high = settled(plainConfig.copy(mediumGrowthOverride = 1.5f))
        assertEquals(LOW, high.onSample(4.3f, 70L, AIM_ONLY))
        assertEquals(HIGH, high.onSample(4.5f, 80L, LOW))
    }
}
