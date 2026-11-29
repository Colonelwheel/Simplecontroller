package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions
import org.junit.Assert.*
import org.junit.Test

class TouchAimContactTrackerTest {
    private var config = TouchAimContactConfig(
        riseSmoothing = 0.35f, easeOffSmoothing = null,
        lowThreshold = 2f, mediumThreshold = 4f, highThreshold = 5.2f, hysteresis = 0.25f,
        growth = TouchAimGrowthSettings(),
        lowOptions = TouchAimStageOptions(), mediumOptions = TouchAimStageOptions(),
        highOptions = TouchAimStageOptions()
    )
    private val tracker = TouchAimContactTracker { config }

    @Test fun defaults_reproduceLegacySmoothingAndThresholdsExactly() {
        val samples = listOf(1f, 3f, 4.5f, 6f, 6f, 5.1f, 4.9f, 3.8f, 2.2f, 1.9f, 1.5f)
        tracker.start(0L)
        var legacyScore = 0f
        var legacyLevel = TouchContactLevel.AIM_ONLY
        var level = TouchContactLevel.AIM_ONLY
        samples.forEachIndexed { index, raw ->
            legacyScore = if (index == 0) raw else legacyScore + 0.35f * (raw - legacyScore)
            legacyLevel = legacyTouchAimLevelForScore(legacyScore, legacyLevel, 2f, 4f, 5.2f, 0.25f)
            level = tracker.onSample(raw, index * 8L, level)
            assertEquals(legacyScore, tracker.score, 0f)
            assertEquals(legacyLevel, level)
        }
    }

    @Test fun easeOffSmoothing_appliesOnlyWhileTheScoreFalls() {
        config = config.copy(riseSmoothing = 1f, easeOffSmoothing = 0.1f)
        tracker.start(0L)
        tracker.onSample(2f, 0L, TouchContactLevel.AIM_ONLY)
        tracker.onSample(6f, 8L, TouchContactLevel.AIM_ONLY)
        assertEquals(6f, tracker.score, 0.0001f) // rises at full speed
        tracker.onSample(2f, 16L, TouchContactLevel.HIGH)
        assertEquals(5.6f, tracker.score, 0.0001f) // falls by only 10% of the gap
    }

    @Test fun growth_blocksLevelsDuringSettle_thenMeasuresFromTheAveragedLanding() {
        config = config.copy(riseSmoothing = 1f,
            growth = TouchAimGrowthSettings(enabled = true, settleMs = 60L,
                lowGrowth = 0.5f, mediumGrowth = 1f, highGrowth = 1.5f))
        tracker.start(1000L)
        // Landing ramp: large values during settle never start a level.
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(2f, 1000L, TouchContactLevel.AIM_ONLY))
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(9f, 1030L, TouchContactLevel.AIM_ONLY))
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(3f, 1045L, TouchContactLevel.AIM_ONLY))
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(3.2f, 1055L, TouchContactLevel.AIM_ONLY))
        assertNull(tracker.baseline)
        // The last third of the settle time (>= 1040 ms) averages 3.0 and 3.2.
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(3.1f, 1060L, TouchContactLevel.AIM_ONLY))
        assertEquals(3.1f, tracker.baseline!!, 0.0001f)
        // Thresholds are now 3.6 / 4.1 / 4.6.
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(3.5f, 1065L, TouchContactLevel.AIM_ONLY))
        assertEquals(TouchContactLevel.LOW, tracker.onSample(3.7f, 1070L, TouchContactLevel.AIM_ONLY))
        assertEquals(TouchContactLevel.MEDIUM, tracker.onSample(4.2f, 1080L, TouchContactLevel.LOW))
        assertEquals(TouchContactLevel.HIGH, tracker.onSample(4.7f, 1090L, TouchContactLevel.MEDIUM))
        // A new touch measures a new landing; the same 4.6 is no longer growth from 4.5.
        tracker.start(2000L)
        tracker.onSample(4.5f, 2060L, TouchContactLevel.AIM_ONLY)
        assertEquals(TouchContactLevel.AIM_ONLY, tracker.onSample(4.6f, 2070L, TouchContactLevel.AIM_ONLY))
    }

    @Test fun quickRise_ignoresASlowCreepButAcceptsAFastSqueeze() {
        config = config.copy(riseSmoothing = 1f,
            mediumOptions = TouchAimStageOptions(quickRiseAmount = 1f, quickRiseWindowMs = 100L))
        tracker.start(0L)
        var level = TouchContactLevel.AIM_ONLY
        // Slow creep from 3.0 to 4.3 over 650 ms: Medium is skipped, Low stays.
        for (i in 0..13) level = tracker.onSample(3f + i * 0.1f, i * 50L, level)
        assertEquals(TouchContactLevel.LOW, level)
        assertFalse(tracker.isAllowed(TouchContactLevel.MEDIUM))
        // +0.8 within 100 ms is not enough.
        level = tracker.onSample(5.0f, 690L, level)
        assertEquals(TouchContactLevel.LOW, level)
        // A quick extra squeeze while already above the threshold qualifies (+1.15 within 100 ms).
        level = tracker.onSample(5.45f, 730L, level)
        assertEquals(TouchContactLevel.HIGH, level) // HIGH has no quick-rise requirement
        assertTrue(tracker.isAllowed(TouchContactLevel.MEDIUM))
    }

    @Test fun quickRise_fastEntryQualifies_andLeavingTheRangeRequiresANewQuickRise() {
        config = config.copy(riseSmoothing = 1f,
            mediumOptions = TouchAimStageOptions(quickRiseAmount = 1f, quickRiseWindowMs = 100L))
        tracker.start(0L)
        var level = tracker.onSample(3f, 0L, TouchContactLevel.AIM_ONLY)
        level = tracker.onSample(4.2f, 60L, level)
        assertEquals(TouchContactLevel.MEDIUM, level)
        // Dropping below Medium minus hysteresis clears the qualification.
        level = tracker.onSample(3.7f, 300L, level)
        assertEquals(TouchContactLevel.LOW, level)
        level = tracker.onSample(4.1f, 700L, level)
        assertEquals(TouchContactLevel.LOW, level)
    }

    @Test fun quickRise_capsTheTargetToTheHighestAllowedStage() {
        config = config.copy(riseSmoothing = 1f,
            highOptions = TouchAimStageOptions(quickRiseAmount = 2f, quickRiseWindowMs = 100L))
        tracker.start(0L)
        var level = TouchContactLevel.AIM_ONLY
        listOf(3f, 4f, 5f, 5.5f).forEachIndexed { index, raw -> level = tracker.onSample(raw, index * 200L, level) }
        assertEquals(TouchContactLevel.MEDIUM, level)
    }
}
