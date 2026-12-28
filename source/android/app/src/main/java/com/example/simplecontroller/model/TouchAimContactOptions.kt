package com.example.simplecontroller.model

import kotlinx.serialization.Serializable

/**
 * Manual three-stage TouchAim options added with controller format 19. Every default keeps the
 * earlier behavior, so a control only opts in when one of these values is changed.
 */
@Serializable
data class TouchAimStageOptions(
    /** Once this stage confirms, its commands stay held until the finger lifts (unless it toggles). */
    val latchUntilLift: Boolean = false,
    /** While click lock is on, a latched stage stays held until click lock turns off. */
    val latchUntilClickLockOff: Boolean = false,
    /** Null or zero turns quick-rise gating off. Otherwise the score must climb this much... */
    val quickRiseAmount: Float? = null,
    /** ...within this many milliseconds when it enters the stage's range. */
    val quickRiseWindowMs: Long = DEFAULT_QUICK_RISE_WINDOW_MS,
    /**
     * Null or zero turns it off. Otherwise the stage can't start while the finger is more than this
     * many px from where it was at any moment in the last [noStartWhileMovingMs]. A stage already
     * on stays on, and a quick rise seen while the start is blocked doesn't count.
     */
    val noStartWhileMovingPx: Float? = null,
    val noStartWhileMovingMs: Long = DEFAULT_NO_START_WHILE_MOVING_MS,
    /**
     * Each fresh squeeze into this stage (held for its confirmation time) turns it on or off, and
     * it stays on across lifts and touches until the next one. A squeeze is fresh after a
     * touch-down or after the reading falls below the stage, so holding it never flickers.
     * [latchUntilLift] and [latchUntilClickLockOff] do nothing on a stage with this on.
     */
    val toggleAcrossTouches: Boolean = false,
    /** While toggled on: true keeps the commands held with the finger up; false holds them only while touching. */
    val toggleHoldBetweenTouches: Boolean = true,
    /**
     * While toggled on, a squeeze turns it off only if the change happens within
     * [toggleOffWindowMs] of touching down. Also, once it changes in a touch, it can't change
     * again until the finger lifts.
     */
    val toggleOffOnlyAtTouchStart: Boolean = false,
    val toggleOffWindowMs: Long = DEFAULT_TOGGLE_OFF_WINDOW_MS,
    /** Null = never. Otherwise a stage toggled on turns off by itself after the finger has been off this long. */
    val toggleOffAfterIdleMs: Long? = null,
    /**
     * Null = never. Otherwise, when a squeeze turns this stage off, it turns back on if the
     * reading stays at or above the stage for this long after the change; relaxing below it or
     * lifting first keeps it off.
     */
    val toggleRelatchHoldMs: Long? = null
) {
    val requiresQuickRise: Boolean get() = (quickRiseAmount ?: 0f) > 0f

    val blocksStartWhileMoving: Boolean get() = (noStartWhileMovingPx ?: 0f) > 0f

    fun validationError(stageName: String): String? = when {
        quickRiseAmount != null && (!quickRiseAmount.isFinite() || quickRiseAmount < 0f) ->
            "$stageName quick-rise amount must be 0 or more."
        quickRiseWindowMs !in 1L..MAX_QUICK_RISE_WINDOW_MS ->
            "$stageName quick-rise time must be 1 to $MAX_QUICK_RISE_WINDOW_MS ms."
        noStartWhileMovingPx != null &&
            (!noStartWhileMovingPx.isFinite() || noStartWhileMovingPx !in 0f..MAX_NO_START_MOVEMENT_PX) ->
            "$stageName no-start movement must be blank or 0 to ${MAX_NO_START_MOVEMENT_PX.toInt()} px."
        noStartWhileMovingMs !in 1L..MAX_NO_START_WHILE_MOVING_MS ->
            "$stageName no-start movement time must be 1 to $MAX_NO_START_WHILE_MOVING_MS ms."
        toggleOffWindowMs !in 1L..MAX_TOGGLE_OFF_WINDOW_MS ->
            "$stageName turn-off time after touching must be 1 to $MAX_TOGGLE_OFF_WINDOW_MS ms."
        toggleOffAfterIdleMs != null && toggleOffAfterIdleMs !in MIN_TOGGLE_IDLE_MS..MAX_TOGGLE_IDLE_MS ->
            "$stageName turn-off time without touching must be blank or " +
                "${MIN_TOGGLE_IDLE_MS / 1000.0} to ${MAX_TOGGLE_IDLE_MS / 1000} seconds."
        toggleRelatchHoldMs != null && toggleRelatchHoldMs !in 1L..MAX_TOGGLE_RELATCH_MS ->
            "$stageName turn-back-on squeeze time must be blank or 1 to $MAX_TOGGLE_RELATCH_MS ms."
        else -> null
    }

    companion object {
        const val DEFAULT_QUICK_RISE_WINDOW_MS = 150L
        const val MAX_QUICK_RISE_WINDOW_MS = 2_000L
        const val DEFAULT_NO_START_WHILE_MOVING_MS = 100L
        const val MAX_NO_START_WHILE_MOVING_MS = 2_000L
        const val MAX_NO_START_MOVEMENT_PX = 2_000f
        const val DEFAULT_TOGGLE_OFF_WINDOW_MS = 600L
        const val MAX_TOGGLE_OFF_WINDOW_MS = 5_000L
        const val MIN_TOGGLE_IDLE_MS = 100L
        const val MAX_TOGGLE_IDLE_MS = 600_000L
        const val MAX_TOGGLE_RELATCH_MS = 5_000L
    }
}

/** Optional thresholds measured as growth from the contact size shortly after landing. */
@Serializable
data class TouchAimGrowthSettings(
    val enabled: Boolean = false,
    /** The starting size is measured at the end of this settle time after touch-down. */
    val settleMs: Long = 60L,
    val lowGrowth: Float = 0.5f,
    val mediumGrowth: Float = 1.0f,
    val highGrowth: Float = 1.5f
) {
    fun validationError(): String? = when {
        settleMs !in 0L..MAX_SETTLE_MS -> "Growth settle time must be 0 to $MAX_SETTLE_MS ms."
        !lowGrowth.isFinite() || lowGrowth < 0f ||
            !mediumGrowth.isFinite() || mediumGrowth < lowGrowth + MIN_GAP ||
            !highGrowth.isFinite() || highGrowth < mediumGrowth + MIN_GAP ->
            "Growth amounts must start at 0 or more and increase from Low to Medium to High."
        else -> null
    }

    companion object {
        const val MAX_SETTLE_MS = 2_000L
        const val MIN_GAP = 0.01f
    }
}

/** UR-style double-tap lock for a TouchAim command, defaulting to the touchpad's timings. */
@Serializable
data class TouchAimClickLockSettings(
    val enabled: Boolean = false,
    val payload: String = "RT:1.0",
    /** True keeps the command held while the finger is lifted; false holds it only while touching. */
    val holdBetweenTouches: Boolean = true,
    val tapMaxMs: Long = 180L,
    val tapMaxMovementPx: Float = 20f,
    val secondTapGapMs: Long = 120L,
    /** Zero locks as soon as the second touch lands. */
    val holdToLockMs: Long = 380L,
    /**
     * While a still touch could be a click-lock tap (or a second touch waiting to lock), no stage
     * starts. When the lock engages, growth and quick rise measure again from that moment.
     */
    val holdOffStagesDuringTaps: Boolean = true,
    /** Growth mode only: Medium growth while click lock is on; null keeps the normal value. */
    val lockedMediumGrowth: Float? = null,
    /** While click lock is on, every stage aims with this sensitivity; null keeps the normal ones. */
    val lockedSensitivity: Float? = null
) {
    /**
     * Structural checks only, like other stage payloads: modifier syntax is checked with every
     * action payload, and a non-releasable command is reported by the editor and at touch time.
     * A blank command is allowed (the lock can still keep stages latched until it turns off).
     */
    fun validationError(): String? = when {
        payload.length > MAX_PAYLOAD_LENGTH -> "The click lock command is too long."
        tapMaxMs !in 20L..MAX_TIMING_MS -> "Click lock tap time must be 20 to $MAX_TIMING_MS ms."
        !tapMaxMovementPx.isFinite() || tapMaxMovementPx !in 1f..MAX_MOVEMENT_PX ->
            "Click lock tap movement must be 1 to ${MAX_MOVEMENT_PX.toInt()} px."
        secondTapGapMs !in 20L..MAX_TIMING_MS -> "Click lock second-touch gap must be 20 to $MAX_TIMING_MS ms."
        holdToLockMs !in 0L..MAX_TIMING_MS -> "Click lock hold time must be 0 to $MAX_TIMING_MS ms."
        lockedMediumGrowth != null &&
            (!lockedMediumGrowth.isFinite() || lockedMediumGrowth !in 0f..MAX_LOCKED_GROWTH) ->
            "Medium growth while locked must be blank or 0 to ${MAX_LOCKED_GROWTH.toInt()}."
        lockedSensitivity != null &&
            (!lockedSensitivity.isFinite() || lockedSensitivity !in 0f..MAX_LOCKED_SENSITIVITY) ->
            "Aim sensitivity while locked must be blank or 0 to ${MAX_LOCKED_SENSITIVITY.toInt()}."
        else -> null
    }

    companion object {
        const val MAX_TIMING_MS = 2_000L
        const val MAX_MOVEMENT_PX = 500f
        const val MAX_PAYLOAD_LENGTH = 1000
        const val MAX_LOCKED_GROWTH = 100f
        /** Same 0-5 range as every other sensitivity field. */
        const val MAX_LOCKED_SENSITIVITY = 5f
    }
}

internal fun touchAimEaseOffSmoothingError(value: Float?): String? =
    if (value != null && (!value.isFinite() || value !in 0.05f..1f)) {
        "Easing-off smoothing must be blank or between 0.05 and 1."
    } else null

fun Control.touchAimStageOptions(level: Int): TouchAimStageOptions = when (level) {
    0 -> touchLowOptions
    1 -> touchMediumOptions
    else -> touchHighOptions
}

/** Includes inactive mode settings so a portable profile never silently loses them. */
fun Control.hasTouchAimContactOptions(): Boolean =
    touchScoreEaseOffSmoothing != null ||
        touchGrowth != TouchAimGrowthSettings() ||
        listOf(touchLowOptions, touchMediumOptions, touchHighOptions).any { it != TouchAimStageOptions() } ||
        touchAimClickLock != TouchAimClickLockSettings()

fun Control.touchAimContactOptionsValidationError(): String? =
    touchAimEaseOffSmoothingError(touchScoreEaseOffSmoothing)
        ?: touchGrowth.validationError()
        ?: touchLowOptions.validationError("Low")
        ?: touchMediumOptions.validationError("Medium")
        ?: touchHighOptions.validationError("High")
        ?: touchAimClickLock.validationError()
