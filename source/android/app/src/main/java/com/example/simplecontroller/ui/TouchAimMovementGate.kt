package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimStageOptions
import kotlin.math.hypot

/**
 * Recent finger positions for the per-stage "can't start while moving" option. Each position
 * stands until the next sample replaces it, so a still finger that sends no MOVE stays where it
 * was last reported.
 */
internal class TouchAimMovementTracker {
    private class Point(val timeMs: Long, val x: Float, val y: Float)

    private val points = ArrayDeque<Point>()

    fun start(timeMs: Long, x: Float, y: Float) {
        points.clear()
        points.addLast(Point(timeMs, x, y))
    }

    /** [keepMs] is the longest time window in use; positions that can no longer count are dropped. */
    fun onMove(timeMs: Long, x: Float, y: Float, keepMs: Long) {
        points.addLast(Point(timeMs, x, y))
        // The oldest position still counts until the one after it is older than the window.
        while (points.size > 1 && points[1].timeMs <= timeMs - keepMs) points.removeFirst()
    }

    /**
     * When the finger counts as still again for [maxPx] within [windowMs] if it doesn't move any
     * further: the moment the last position farther than [maxPx] from the current one leaves the
     * window. Null when no remembered position is that far away.
     */
    fun stillAtMs(maxPx: Float, windowMs: Long): Long? {
        val current = points.lastOrNull() ?: return null
        var stillAt: Long? = null
        for (i in 0 until points.size - 1) {
            val point = points[i]
            if (hypot(point.x - current.x, point.y - current.y) > maxPx) {
                stillAt = points[i + 1].timeMs + windowMs
            }
        }
        return stillAt
    }

    /** True while the finger is more than [maxPx] from where it was at any moment in the last [windowMs]. */
    fun isMoving(maxPx: Float, windowMs: Long, timeMs: Long): Boolean =
        stillAtMs(maxPx, windowMs)?.let { timeMs < it } == true
}

private val GATED_STAGES = listOf(TouchContactLevel.LOW, TouchContactLevel.MEDIUM, TouchContactLevel.HIGH)

/** Stages whose start is blocked at [timeMs] because the finger is moving. */
internal fun touchAimMovementBlockedStarts(
    movement: TouchAimMovementTracker,
    options: (TouchContactLevel) -> TouchAimStageOptions,
    timeMs: Long
): Set<TouchContactLevel> = GATED_STAGES.filterTo(linkedSetOf()) { level ->
    val stage = options(level)
    stage.blocksStartWhileMoving &&
        movement.isMoving(checkNotNull(stage.noStartWhileMovingPx), stage.noStartWhileMovingMs, timeMs)
}

/** The next moment a moving-blocked stage may be allowed again, or null when none is pending. */
internal fun touchAimMovementStillDeadlineMs(
    movement: TouchAimMovementTracker,
    options: (TouchContactLevel) -> TouchAimStageOptions,
    timeMs: Long
): Long? = GATED_STAGES.mapNotNull { level ->
    val stage = options(level)
    if (!stage.blocksStartWhileMoving) return@mapNotNull null
    movement.stillAtMs(checkNotNull(stage.noStartWhileMovingPx), stage.noStartWhileMovingMs)
        ?.takeIf { it > timeMs }
}.minOrNull()

/** How long positions must be kept for the stages that use the option. */
internal fun touchAimMovementKeepMs(options: (TouchContactLevel) -> TouchAimStageOptions): Long =
    GATED_STAGES.map(options).filter { it.blocksStartWhileMoving }.maxOfOrNull { it.noStartWhileMovingMs } ?: 0L
