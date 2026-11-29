package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimClickLockSettings
import org.junit.Assert.*
import org.junit.Test

class TouchAimClickLockDetectorTest {
    private var settings = TouchAimClickLockSettings(enabled = true)
    private val detector = TouchAimClickLockDetector { settings }

    private fun tap(downMs: Long, upMs: Long, x: Float = 0f): TouchAimClickLockEvent? {
        assertNull(detector.onDown(downMs, x, 0f))
        return detector.onUp(upMs, x, 0f)
    }

    /** Tap, then a second touch held still: the UR-style touchpad gesture with its default timings. */
    private fun lockWithDefaults(): Long {
        tap(0L, 100L)
        assertNull(detector.onDown(200L, 0f, 0f))
        assertEquals(580L, detector.lockDeadlineMs())
        assertNull(detector.onTime(579L))
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onTime(580L))
        assertTrue(detector.isLocked)
        assertNull(detector.lockDeadlineMs())
        return 580L
    }

    @Test fun tapThenStillHold_locks_andTheLockingTouchsLiftDoesNotUnlock() {
        lockWithDefaults()
        assertNull(detector.onUp(900L, 3f, 3f))
        assertTrue(detector.isLocked)
    }

    @Test fun cleanTap_unlocks_butLongOrMovingTouchesKeepTheLock() {
        lockWithDefaults()
        detector.onUp(900L, 0f, 0f)
        // A retouch to adjust aim (moves beyond 20 px) keeps the lock.
        detector.onDown(1000L, 0f, 0f)
        detector.onMove(25f, 0f)
        assertNull(detector.onUp(1100L, 25f, 0f))
        assertTrue(detector.isLocked)
        // A long still touch keeps the lock.
        assertNull(tap(1200L, 1500L))
        assertTrue(detector.isLocked)
        // A touch that wanders and returns to its start is not a clean tap.
        detector.onDown(1600L, 0f, 0f)
        detector.onMove(0f, 30f)
        assertNull(detector.onUp(1650L, 0f, 0f))
        assertTrue(detector.isLocked)
        // A short, still tap unlocks.
        assertEquals(TouchAimClickLockEvent.UNLOCKED, tap(1700L, 1780L))
        assertFalse(detector.isLocked)
    }

    @Test fun unlockTap_doesNotPrimeANewLock_andCooldownBlocksAnImmediateRelock() {
        lockWithDefaults()
        detector.onUp(900L, 0f, 0f)
        assertEquals(TouchAimClickLockEvent.UNLOCKED, tap(1000L, 1050L))
        // The unlock tap is not the first half of a new double tap.
        assertNull(detector.onDown(1100L, 0f, 0f))
        assertNull(detector.lockDeadlineMs())
        detector.onUp(1600L, 0f, 0f)
        // A fresh tap + hold locks again.
        tap(1700L, 1750L)
        detector.onDown(1800L, 0f, 0f)
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onTime(2180L))
    }

    @Test fun cooldownAfterUnlock_blocksLockingWithinOneHundredTwentyMs() {
        settings = settings.copy(holdToLockMs = 0L, tapMaxMs = 1000L)
        tap(0L, 50L)
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onDown(100L, 0f, 0f))
        detector.onUp(150L, 0f, 0f)
        assertEquals(TouchAimClickLockEvent.UNLOCKED, tap(200L, 220L))
        // Even a primed tap can't relock until the 120 ms cooldown after the unlock has passed.
        assertNull(tap(240L, 250L))
        assertNull(detector.onDown(300L, 0f, 0f))
        assertFalse(detector.isLocked)
    }

    @Test fun secondTouchTooLate_orFirstTouchNotClean_doesNotArm() {
        tap(0L, 100L)
        assertNull(detector.onDown(221L, 0f, 0f))
        assertNull(detector.lockDeadlineMs())
        detector.onUp(700L, 0f, 0f)
        // A first touch longer than the tap time cannot prime.
        tap(1000L, 1181L)
        assertNull(detector.onDown(1200L, 0f, 0f))
        assertNull(detector.lockDeadlineMs())
    }

    @Test fun movingDuringTheHold_cancelsTheLockAttempt() {
        tap(0L, 100L)
        detector.onDown(200L, 0f, 0f)
        detector.onMove(0f, 21f)
        assertNull(detector.lockDeadlineMs())
        assertNull(detector.onTime(600L))
        assertFalse(detector.isLocked)
    }

    @Test fun zeroHoldTime_locksOnTheSecondTouchDown_withoutUnlockingOnItsShortLift() {
        settings = settings.copy(holdToLockMs = 0L)
        tap(0L, 100L)
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onDown(150L, 0f, 0f))
        assertNull(detector.onUp(200L, 0f, 0f))
        assertTrue(detector.isLocked)
    }

    @Test fun customTimings_areUsed() {
        settings = settings.copy(tapMaxMs = 300L, tapMaxMovementPx = 50f, secondTapGapMs = 400L, holdToLockMs = 100L)
        tap(0L, 290L, x = 0f)
        detector.onDown(680L, 0f, 0f)
        detector.onMove(45f, 0f)
        assertEquals(TouchAimClickLockEvent.LOCKED, detector.onTime(780L))
    }

    @Test fun resetAndCancel_forgetLockAndPrimedTap() {
        lockWithDefaults()
        detector.reset()
        assertFalse(detector.isLocked)
        tap(1000L, 1050L)
        detector.onCancel()
        assertNull(detector.onDown(1100L, 0f, 0f))
        assertNull(detector.lockDeadlineMs())
    }
}
