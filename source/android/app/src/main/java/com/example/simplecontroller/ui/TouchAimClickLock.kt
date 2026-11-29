package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimClickLockSettings
import kotlin.math.abs
import kotlin.math.max

internal enum class TouchAimClickLockEvent { LOCKED, UNLOCKED }

/**
 * Pure UR-style click lock gesture detector, ported from the touchpad's double-tap click lock:
 * a clean tap, then a second touch within the gap that is held still, locks; a clean tap unlocks.
 * Movement is the largest per-axis distance from touch-down during the whole touch, so a touch
 * that wanders and returns is not a clean tap. The caller owns timers and outputs.
 */
internal class TouchAimClickLockDetector(private val settings: () -> TouchAimClickLockSettings) {
    var isLocked: Boolean = false
        private set

    private var fingerDown = false
    private var downMs = 0L
    private var downX = 0f
    private var downY = 0f
    private var maxDx = 0f
    private var maxDy = 0f
    private var armed = false
    private var lockedDuringTouch = false
    private var lastCleanTapUpMs: Long? = null
    private var lastUnlockMs: Long? = null

    fun onDown(timeMs: Long, x: Float, y: Float): TouchAimClickLockEvent? {
        val config = settings()
        fingerDown = true
        downMs = timeMs
        downX = x
        downY = y
        maxDx = 0f
        maxDy = 0f
        lockedDuringTouch = false
        val primed = lastCleanTapUpMs?.let { timeMs - it in 0L..config.secondTapGapMs } == true
        val inCooldown = lastUnlockMs?.let { timeMs - it < POST_UNLOCK_COOLDOWN_MS } == true
        // A previous tap can prime only the touch that immediately follows it.
        lastCleanTapUpMs = null
        armed = !isLocked && primed && !inCooldown
        return if (armed && config.holdToLockMs <= 0L) lock() else null
    }

    fun onMove(x: Float, y: Float) {
        if (!fingerDown) return
        maxDx = max(maxDx, abs(x - downX))
        maxDy = max(maxDy, abs(y - downY))
        if (armed && movedTooMuch(settings())) armed = false
    }

    /** When a still, armed second touch should lock; null when nothing is pending. */
    fun lockDeadlineMs(): Long? =
        if (armed && fingerDown && !isLocked) downMs + settings().holdToLockMs.coerceAtLeast(0L) else null

    /**
     * True while the finger is down and this touch could still end as a clean tap, or is an armed
     * second touch waiting to lock. The touch that engaged the lock is never a tap.
     */
    fun couldBeTapOrLock(timeMs: Long): Boolean {
        if (!fingerDown || lockedDuringTouch) return false
        val config = settings()
        if (movedTooMuch(config)) return false
        return armed || timeMs - downMs <= config.tapMaxMs
    }

    /** When [couldBeTapOrLock] ends by time alone (tap time passed, or the lock engages). */
    fun tapOrLockDeadlineMs(timeMs: Long): Long? {
        if (!couldBeTapOrLock(timeMs)) return null
        return lockDeadlineMs() ?: (downMs + settings().tapMaxMs + 1)
    }

    fun onTime(timeMs: Long): TouchAimClickLockEvent? {
        val deadline = lockDeadlineMs() ?: return null
        if (timeMs < deadline || movedTooMuch(settings())) return null
        return lock()
    }

    fun onUp(timeMs: Long, x: Float, y: Float): TouchAimClickLockEvent? {
        onMove(x, y)
        val config = settings()
        fingerDown = false
        armed = false
        val cleanTap = timeMs - downMs in 0L..config.tapMaxMs && !movedTooMuch(config)
        if (lockedDuringTouch) {
            lockedDuringTouch = false
            return null
        }
        if (isLocked) {
            if (!cleanTap) return null
            isLocked = false
            lastUnlockMs = timeMs
            // Unlocking must not prime a new lock.
            lastCleanTapUpMs = null
            return TouchAimClickLockEvent.UNLOCKED
        }
        lastCleanTapUpMs = if (cleanTap) timeMs else null
        return null
    }

    /** A cancelled touch neither taps nor locks. */
    fun onCancel() {
        fingerDown = false
        armed = false
        lockedDuringTouch = false
        lastCleanTapUpMs = null
    }

    /** Hard release: forget the lock and any pending tap. */
    fun reset() {
        onCancel()
        isLocked = false
        lastUnlockMs = null
    }

    private fun lock(): TouchAimClickLockEvent {
        isLocked = true
        armed = false
        lockedDuringTouch = true
        return TouchAimClickLockEvent.LOCKED
    }

    private fun movedTooMuch(config: TouchAimClickLockSettings): Boolean =
        maxDx > config.tapMaxMovementPx || maxDy > config.tapMaxMovementPx

    companion object {
        /** Same short buffer as the touchpad lock, so an unlock tap can't start a new lock. */
        const val POST_UNLOCK_COOLDOWN_MS = 120L
    }
}
