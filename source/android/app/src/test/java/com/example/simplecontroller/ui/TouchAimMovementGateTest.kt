package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions
import com.example.simplecontroller.ui.TouchContactLevel.AIM_ONLY
import com.example.simplecontroller.ui.TouchContactLevel.HIGH
import com.example.simplecontroller.ui.TouchContactLevel.LOW
import com.example.simplecontroller.ui.TouchContactLevel.MEDIUM
import org.junit.Assert.*
import org.junit.Test

/** "Can't start while moving" per stage, and growth-mode quick rise ignoring the landing. */
class TouchAimMovementGateTest {
    private val fixed = TouchAimContactConfig(
        riseSmoothing = 1f, easeOffSmoothing = null,
        lowThreshold = 2f, mediumThreshold = 4f, highThreshold = 6f, hysteresis = 0.05f,
        growth = TouchAimGrowthSettings(),
        lowOptions = TouchAimStageOptions(),
        mediumOptions = TouchAimStageOptions(),
        highOptions = TouchAimStageOptions()
    )

    @Test fun movement_isTheDistanceFromAnyPositionInTheWindow_andEndsWhenTheFarOnesLeaveIt() {
        val movement = TouchAimMovementTracker()
        movement.start(0L, 100f, 100f)
        movement.onMove(8L, 105f, 100f, 100L)
        assertFalse(movement.isMoving(40f, 100L, 8L))
        movement.onMove(16L, 150f, 100f, 100L) // 50 px from where the finger landed
        assertTrue(movement.isMoving(40f, 100L, 16L))
        // Held still from here: the 105 px position (45 px away) stood until 16 ms, so it counts until 116.
        assertEquals(116L, movement.stillAtMs(40f, 100L))
        assertTrue(movement.isMoving(40f, 100L, 115L))
        assertFalse(movement.isMoving(40f, 100L, 116L))
        assertFalse(movement.isMoving(60f, 100L, 16L)) // a bigger distance setting isn't reached
    }

    @Test fun firstMoveAfterALongStill_countsFromWhereTheFingerRested() {
        val movement = TouchAimMovementTracker()
        movement.start(0L, 0f, 0f)
        movement.onMove(500L, 50f, 0f, 100L) // no MOVE for 500 ms, then a jump
        assertTrue(movement.isMoving(40f, 100L, 500L))
        assertEquals(600L, movement.stillAtMs(40f, 100L))
    }

    @Test fun slowTracking_underTheDistance_isNotMoving() {
        val movement = TouchAimMovementTracker()
        movement.start(0L, 0f, 0f)
        for (t in 10L..300L step 10L) movement.onMove(t, t * 0.3f, 0f, 100L) // 300 px/s
        assertFalse(movement.isMoving(40f, 100L, 300L)) // 30 px in the last 100 ms
        assertTrue(movement.isMoving(25f, 100L, 300L))
    }

    @Test fun helpers_useEachStagesOwnDistanceAndTime() {
        val options = mapOf(
            LOW to TouchAimStageOptions(),
            MEDIUM to TouchAimStageOptions(noStartWhileMovingPx = 40f, noStartWhileMovingMs = 100L),
            HIGH to TouchAimStageOptions(noStartWhileMovingPx = 80f, noStartWhileMovingMs = 200L)
        )
        val lookup = { level: TouchContactLevel -> options.getValue(level) }
        assertEquals(200L, touchAimMovementKeepMs(lookup))
        assertEquals(0L, touchAimMovementKeepMs { TouchAimStageOptions() })

        val movement = TouchAimMovementTracker()
        movement.start(0L, 0f, 0f)
        movement.onMove(10L, 60f, 0f, 200L) // past Medium's 40 px, not High's 80 px
        assertEquals(setOf(MEDIUM), touchAimMovementBlockedStarts(movement, lookup, 10L))
        assertEquals(110L, touchAimMovementStillDeadlineMs(movement, lookup, 10L))
        assertEquals(emptySet<TouchContactLevel>(), touchAimMovementBlockedStarts(movement, lookup, 110L))
        assertNull(touchAimMovementStillDeadlineMs(movement, lookup, 110L))

        movement.onMove(20L, 100f, 0f, 200L) // now 100 px from the landing
        assertEquals(setOf(MEDIUM, HIGH), touchAimMovementBlockedStarts(movement, lookup, 20L))
        assertEquals(110L, touchAimMovementStillDeadlineMs(movement, lookup, 20L))
        assertEquals(210L, touchAimMovementStillDeadlineMs(movement, lookup, 150L))
    }

    @Test fun blockedStage_cantStartWhileMoving_butOneAlreadyOnStaysOn() {
        val tracker = TouchAimContactTracker { fixed }
        tracker.start(0L)
        assertEquals(LOW, tracker.onSample(4.5f, 10L, AIM_ONLY, setOf(MEDIUM)))
        assertEquals(MEDIUM, tracker.onSample(4.5f, 20L, LOW)) // stopped moving
        assertEquals(MEDIUM, tracker.onSample(4.5f, 30L, MEDIUM, setOf(MEDIUM))) // on already: stays
        // High can't start while moving either; Medium stays on.
        assertEquals(MEDIUM, tracker.onSample(6.5f, 40L, MEDIUM, setOf(MEDIUM, HIGH)))
        // Dropping while moving still works.
        assertEquals(LOW, tracker.onSample(3f, 50L, MEDIUM, setOf(MEDIUM, HIGH)))
    }

    @Test fun reevaluate_startsABlockedStageWhenTheFingerStops_withoutANewSample() {
        val tracker = TouchAimContactTracker { fixed }
        assertNull(tracker.reevaluate(0L, AIM_ONLY, emptySet())) // no sample yet
        tracker.start(0L)
        assertEquals(LOW, tracker.onSample(4.5f, 10L, AIM_ONLY, setOf(MEDIUM)))
        assertEquals(LOW, tracker.reevaluate(50L, LOW, setOf(MEDIUM)))
        assertEquals(MEDIUM, tracker.reevaluate(110L, LOW, emptySet()))
    }

    @Test fun quickRiseWhileMoving_doesNotCount_butOneStillInsideTheWindowCountsAfterStopping() {
        val config = fixed.copy(mediumOptions = TouchAimStageOptions(quickRiseAmount = 1f, quickRiseWindowMs = 150L))
        // The finger flattens fast as the swipe starts and stays flat.
        val swipe = TouchAimContactTracker { config }
        swipe.start(0L)
        swipe.onSample(3f, 0L, AIM_ONLY, setOf(MEDIUM))
        assertEquals(LOW, swipe.onSample(4.5f, 40L, LOW, setOf(MEDIUM)))
        assertFalse(swipe.isAllowed(MEDIUM)) // the fast rise happened while moving
        swipe.onSample(4.5f, 300L, LOW, setOf(MEDIUM))
        // Stopped: the rise was long before the last 150 ms, so no ADS when the swipe ends.
        assertEquals(LOW, swipe.onSample(4.5f, 400L, LOW))
        assertEquals(LOW, swipe.reevaluate(450L, LOW, emptySet()))

        // A squeeze while slowing down still counts once stopped, if it's inside the window.
        val flick = TouchAimContactTracker { config }
        flick.start(0L)
        flick.onSample(3f, 0L, AIM_ONLY, setOf(MEDIUM))
        flick.onSample(3f, 100L, LOW, setOf(MEDIUM))
        assertEquals(LOW, flick.onSample(4.5f, 150L, LOW, setOf(MEDIUM)))
        assertEquals(MEDIUM, flick.reevaluate(200L, LOW, emptySet()))
    }

    @Test fun growthMode_quickRiseCountsFromTheFirstMeasuredSample_notTheLanding() {
        val config = fixed.copy(
            growth = TouchAimGrowthSettings(enabled = true, settleMs = 60L,
                lowGrowth = 0.1f, mediumGrowth = 0.4f, highGrowth = 1.2f),
            mediumOptions = TouchAimStageOptions(quickRiseAmount = 0.4f, quickRiseWindowMs = 650L)
        )
        val tracker = TouchAimContactTracker { config }
        tracker.start(0L)
        tracker.onSample(2.0f, 10L, AIM_ONLY) // landing
        tracker.onSample(3.0f, 45L, AIM_ONLY) // settle tail
        assertEquals(LOW, tracker.onSample(3.2f, 60L, AIM_ONLY)) // starting size 3.0; first measured 3.2
        assertEquals(3.0f, tracker.baseline!!, 0.0001f)
        // Past Medium growth (3.4) and 1.45 above the landing, but only 0.25 above the first measured sample.
        assertEquals(LOW, tracker.onSample(3.45f, 100L, LOW))
        assertFalse(tracker.isAllowed(MEDIUM))
        assertEquals(MEDIUM, tracker.onSample(3.7f, 200L, LOW)) // a real 0.5 squeeze still counts
    }

    @Test fun fixedThresholds_stillCountTheLandingAsBefore() {
        val config = fixed.copy(mediumOptions = TouchAimStageOptions(quickRiseAmount = 1f, quickRiseWindowMs = 150L))
        val tracker = TouchAimContactTracker { config }
        tracker.start(0L)
        tracker.onSample(2f, 0L, AIM_ONLY)
        assertEquals(MEDIUM, tracker.onSample(4.5f, 50L, LOW)) // fast landing into Medium
    }
}
