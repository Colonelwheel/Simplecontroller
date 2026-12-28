package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions

/** Manual three-stage inputs for the opt-in contact options (format 19). */
internal data class TouchAimContactConfig(
    val riseSmoothing: Float,
    val easeOffSmoothing: Float?,
    val lowThreshold: Float,
    val mediumThreshold: Float,
    val highThreshold: Float,
    val hysteresis: Float,
    val growth: TouchAimGrowthSettings,
    val lowOptions: TouchAimStageOptions,
    val mediumOptions: TouchAimStageOptions,
    val highOptions: TouchAimStageOptions,
    /** Growth mode: replaces Medium growth (e.g. while click lock is on); High never falls below it. */
    val mediumGrowthOverride: Float? = null
) {
    fun options(level: TouchContactLevel): TouchAimStageOptions? = when (level) {
        TouchContactLevel.AIM_ONLY -> null
        TouchContactLevel.LOW -> lowOptions
        TouchContactLevel.MEDIUM -> mediumOptions
        TouchContactLevel.HIGH -> highOptions
    }
}

private val STAGES = listOf(TouchContactLevel.LOW, TouchContactLevel.MEDIUM, TouchContactLevel.HIGH)

/**
 * Pure score pipeline for opted-in three-stage controls: optional easing-off smoothing, growth
 * thresholds measured from the settled landing size, per-stage quick-rise gating (in growth mode
 * the landing itself never counts as a rise), and per-stage blocking of new starts while moving.
 * With all options off it reproduces the original smoothing and threshold/hysteresis behavior exactly.
 */
internal class TouchAimContactTracker(private val config: () -> TouchAimContactConfig) {
    var score: Float = 0f
        private set
    var hasScore: Boolean = false
        private set
    /** Starting size when growth thresholds are on; null until the settle time has passed. */
    var baseline: Float? = null
        private set

    private var startMs = 0L
    private var lastRaw = 0f
    private val settleSamples = ArrayList<Pair<Long, Float>>()
    private val rawHistory = ArrayDeque<Pair<Long, Float>>()
    private val qualified = mutableSetOf<TouchContactLevel>()

    fun start(timeMs: Long) {
        startMs = timeMs
        score = 0f
        hasScore = false
        baseline = null
        settleSamples.clear()
        rawHistory.clear()
        qualified.clear()
    }

    /**
     * Click lock engaged: growth measures from a new settle starting now, and earlier samples
     * (the landing, the press used to hold still) no longer count toward a quick rise.
     * The smoothed score continues unchanged.
     */
    fun restartGrowth(timeMs: Long) {
        startMs = timeMs
        baseline = null
        settleSamples.clear()
        rawHistory.clear()
        qualified.clear()
    }

    /**
     * Returns the gated target level for one raw sample; [currentLevel] drives hysteresis. Stages in
     * [blockedStarts] (the finger is moving) can't start: one already on stays allowed, and a quick
     * rise seen while its start is blocked doesn't count.
     */
    fun onSample(
        raw: Float,
        timeMs: Long,
        currentLevel: TouchContactLevel,
        blockedStarts: Set<TouchContactLevel> = emptySet()
    ): TouchContactLevel {
        val c = config()
        score = if (hasScore) {
            val alpha = if (raw < score && c.easeOffSmoothing != null) c.easeOffSmoothing else c.riseSmoothing
            score + alpha.coerceIn(0.05f, 1f) * (raw - score)
        } else raw
        hasScore = true
        lastRaw = raw
        rememberRaw(raw, timeMs, c)

        val thresholds = thresholds(raw, timeMs, c) ?: return TouchContactLevel.AIM_ONLY
        return gatedTarget(raw, timeMs, currentLevel, blockedStarts, thresholds, c)
    }

    /**
     * Checks the last sample again without adding one, for when a still finger sends no MOVE after
     * the movement block ends. Null before the first sample or while growth is still settling.
     */
    fun reevaluate(
        timeMs: Long,
        currentLevel: TouchContactLevel,
        blockedStarts: Set<TouchContactLevel>
    ): TouchContactLevel? {
        if (!hasScore) return null
        val c = config()
        val thresholds = if (c.growth.enabled) growthThresholds(baseline ?: return null, c) else fixedThresholds(c)
        return gatedTarget(lastRaw, timeMs, currentLevel, blockedStarts, thresholds, c)
    }

    private fun gatedTarget(
        raw: Float,
        timeMs: Long,
        currentLevel: TouchContactLevel,
        blockedStarts: Set<TouchContactLevel>,
        thresholds: FloatArray,
        c: TouchAimContactConfig
    ): TouchContactLevel {
        fun startBlocked(level: TouchContactLevel) = level in blockedStarts && level.rank > currentLevel.rank
        val hysteresis = c.hysteresis.coerceAtLeast(0f)
        STAGES.forEachIndexed { index, level ->
            val options = c.options(level) ?: return@forEachIndexed
            if (!options.requiresQuickRise) return@forEachIndexed
            if (startBlocked(level)) {
                qualified.remove(level) // a quick rise while moving doesn't count
                return@forEachIndexed
            }
            val threshold = thresholds[index]
            if (maxOf(score, raw) < (threshold - hysteresis).coerceAtLeast(0f)) qualified.remove(level)
            if (level !in qualified && raw >= threshold) {
                val windowStart = timeMs - options.quickRiseWindowMs
                val lowest = rawHistory.filter { it.first >= windowStart }.minOfOrNull { it.second } ?: raw
                if (raw - lowest >= checkNotNull(options.quickRiseAmount)) qualified += level
            }
        }
        val target = legacyTouchAimLevelForScore(
            score = score,
            currentLevel = currentLevel,
            lowThreshold = thresholds[0],
            mediumThreshold = thresholds[1],
            highThreshold = thresholds[2],
            hysteresis = hysteresis
        )
        return STAGES.lastOrNull { it.rank <= target.rank && isAllowed(it) && !startBlocked(it) }
            ?: TouchContactLevel.AIM_ONLY
    }

    /** A stage that needs a quick rise is allowed only after one was seen in its range. */
    fun isAllowed(level: TouchContactLevel): Boolean {
        val options = config().options(level) ?: return true
        return !options.requiresQuickRise || level in qualified
    }

    private fun rememberRaw(raw: Float, timeMs: Long, c: TouchAimContactConfig) {
        rawHistory.addLast(timeMs to raw)
        val keepMs = listOf(c.lowOptions, c.mediumOptions, c.highOptions)
            .filter { it.requiresQuickRise }
            .maxOfOrNull { it.quickRiseWindowMs } ?: 0L
        while (rawHistory.size > 1 && rawHistory.first().first < timeMs - keepMs) rawHistory.removeFirst()
    }

    private fun fixedThresholds(c: TouchAimContactConfig): FloatArray {
        val low = c.lowThreshold.coerceAtLeast(0f)
        val medium = c.mediumThreshold.coerceAtLeast(low)
        return floatArrayOf(low, medium, c.highThreshold.coerceAtLeast(medium))
    }

    private fun growthThresholds(start: Float, c: TouchAimContactConfig): FloatArray {
        val low = start + c.growth.lowGrowth.coerceAtLeast(0f)
        val medium = (start + (c.mediumGrowthOverride ?: c.growth.mediumGrowth)).coerceAtLeast(low)
        return floatArrayOf(low, medium, (start + c.growth.highGrowth).coerceAtLeast(medium))
    }

    private fun thresholds(raw: Float, timeMs: Long, c: TouchAimContactConfig): FloatArray? {
        if (!c.growth.enabled) return fixedThresholds(c)
        val start = baseline ?: run {
            val settleMs = c.growth.settleMs.coerceAtLeast(0L)
            if (timeMs < startMs + settleMs) {
                settleSamples += timeMs to raw
                return null
            }
            // Average the last third of the settle time, after most of the landing growth.
            val tailStart = startMs + settleMs * 2 / 3
            val tail = settleSamples.filter { it.first >= tailStart }.map { it.second }
            val value = when {
                tail.isNotEmpty() -> tail.average().toFloat()
                settleSamples.isNotEmpty() -> settleSamples.last().second
                else -> raw
            }
            settleSamples.clear()
            baseline = value
            // The landing isn't a quick rise: from here, rises count only from this first measured sample.
            while (rawHistory.size > 1) rawHistory.removeFirst()
            value
        }
        return growthThresholds(start, c)
    }
}

internal data class TouchAimAppliedContact(val level: TouchContactLevel, val latched: Set<TouchContactLevel>)

/**
 * The level to apply: the confirmed stage raised to the highest latched stage. While [heldOff]
 * (click-lock tap guard) no new stage starts, so only latches [carried] in from earlier touches
 * apply; confirmation and latch timing keep running underneath. A confirmed stage in [toggledOff]
 * (a "stay on across touches" stage that is off) steps down to the next lower stage, the way a
 * quick-rise block caps the target; toggles that are on come in through [latched] and [carried].
 */
internal fun touchAimAppliedContact(
    confirmed: TouchContactLevel,
    latched: Set<TouchContactLevel>,
    heldOff: Boolean,
    carried: Set<TouchContactLevel>,
    toggledOff: Set<TouchContactLevel> = emptySet()
): TouchAimAppliedContact {
    val applied = (if (heldOff) latched.filterTo(linkedSetOf()) { it in carried } else latched.toSet()) - toggledOff
    var base = if (heldOff) TouchContactLevel.AIM_ONLY else confirmed
    while (base in toggledOff) base = touchAimLevelBelow(base)
    val latchedTop = applied.maxByOrNull { it.rank }
    val level = if (latchedTop != null && latchedTop.rank > base.rank) latchedTop else base
    return TouchAimAppliedContact(level, applied)
}

/**
 * Pure latch timing. A latchable stage latches after its own Enter Stage Confirmation time while
 * the (gated) target is at or above it, even if the target already passed into a higher stage.
 */
internal class TouchAimStageLatchTracker(private val confirmationMs: (TouchContactLevel) -> Long) {
    private val latchedLevels = linkedSetOf<TouchContactLevel>()
    private val reachSince = mutableMapOf<TouchContactLevel, Long>()
    private var lastTarget = TouchContactLevel.AIM_ONLY
    private var lastLatchable: Set<TouchContactLevel> = emptySet()
    private var lastAllowed: (TouchContactLevel) -> Boolean = { true }

    val latched: Set<TouchContactLevel> get() = latchedLevels

    fun highestLatched(): TouchContactLevel? = latchedLevels.maxByOrNull { it.rank }

    /** Returns true when a new stage latched. */
    fun onTarget(
        target: TouchContactLevel,
        timeMs: Long,
        latchable: Set<TouchContactLevel>,
        allowed: (TouchContactLevel) -> Boolean
    ): Boolean {
        lastTarget = target
        lastLatchable = latchable
        lastAllowed = allowed
        return evaluate(timeMs)
    }

    fun onTime(timeMs: Long): Boolean = evaluate(timeMs)

    fun nextDeadlineMs(): Long? = reachSince
        .filterKeys { it !in latchedLevels }
        .map { (level, since) -> since + confirmationMs(level).coerceAtLeast(0L) }
        .minOrNull()

    /** Keep only [levels] (latched until click lock off) for the next touch. */
    fun retainOnly(levels: Set<TouchContactLevel>) {
        latchedLevels.retainAll(levels)
        reachSince.clear()
        lastTarget = TouchContactLevel.AIM_ONLY
    }

    fun clear() = retainOnly(emptySet())

    private fun evaluate(timeMs: Long): Boolean {
        var changed = false
        for (level in listOf(TouchContactLevel.LOW, TouchContactLevel.MEDIUM, TouchContactLevel.HIGH)) {
            if (level in latchedLevels) continue
            if (level !in lastLatchable || lastTarget.rank < level.rank || !lastAllowed(level)) {
                reachSince.remove(level)
                continue
            }
            val since = reachSince.getOrPut(level) { timeMs }
            if (timeMs - since >= confirmationMs(level).coerceAtLeast(0L)) {
                latchedLevels += level
                reachSince.remove(level)
                changed = true
            }
        }
        return changed
    }
}

internal fun touchAimLevelBelow(level: TouchContactLevel): TouchContactLevel = when (level) {
    TouchContactLevel.HIGH -> TouchContactLevel.MEDIUM
    TouchContactLevel.MEDIUM -> TouchContactLevel.LOW
    else -> TouchContactLevel.AIM_ONLY
}

/** One "stay on across touches" stage turning on ([turnedOn]) or off. */
internal data class TouchAimStageToggleFlip(val level: TouchContactLevel, val turnedOn: Boolean)

/**
 * Pure timing for "stay on across touches". Each fresh squeeze into a toggle stage, held for that
 * stage's Enter Stage Confirmation time, flips it on or off. A squeeze is fresh when the stage is
 * armed: every stage is armed at touch-down (the finger was off) and again whenever the gated
 * target falls below it (hysteresis comes from the target). A flip disarms the stage until then,
 * so holding a squeeze never flickers it, and relaxing then squeezing again in the same touch
 * flips it back. While [onTarget]'s heldOff is true (click-lock tap guard) no flip can start.
 * The on set lasts across touches until [clear].
 *
 * A stage with an [offWindowMs] ("turn off only at the start of a touch") can turn off only if
 * the flip happens within that many ms of touching down, and after it flips it stays disarmed
 * until the next touch. A stage with an [offAfterIdleMs] turns off by itself once the finger has
 * been off that long ([expireIdle]). A stage with a [relatchHoldMs] that a squeeze turned off turns
 * back on if the target stays at or above it that long after the change; relaxing below it or
 * lifting first keeps it off. Coming back on doesn't count as a second change in the touch.
 */
internal class TouchAimStageToggleTracker(private val confirmationMs: (TouchContactLevel) -> Long) {
    /** Null for a stage = no touch-start limit. */
    var offWindowMs: (TouchContactLevel) -> Long? = { null }
    /** Null for a stage = never turns off by itself. */
    var offAfterIdleMs: (TouchContactLevel) -> Long? = { null }
    /** Null for a stage = a squeeze that turns it off never brings it back. */
    var relatchHoldMs: (TouchContactLevel) -> Long? = { null }

    private val onLevels = linkedSetOf<TouchContactLevel>()
    private val armed = mutableSetOf<TouchContactLevel>()
    private val reachSince = mutableMapOf<TouchContactLevel, Long>()
    /** Stages a squeeze just turned off, with when, waiting to see if the squeeze is held. */
    private val relatchSince = mutableMapOf<TouchContactLevel, Long>()
    /** Stages that flipped in this touch. */
    private val flippedThisTouch = mutableSetOf<TouchContactLevel>()
    private var touchDownMs = 0L
    /** When the finger lifted; null while touching or when the lift time is unknown. */
    private var liftMs: Long? = null
    private var lastTarget = TouchContactLevel.AIM_ONLY
    private var lastToggleable: Set<TouchContactLevel> = emptySet()
    private var lastAllowed: (TouchContactLevel) -> Boolean = { true }
    private var lastHeldOff = false

    val on: Set<TouchContactLevel> get() = onLevels

    /** A new touch at [timeMs]: the finger was off, so every stage can flip again. */
    fun startTouch(timeMs: Long = 0L) {
        armed.clear()
        armed += STAGES
        reachSince.clear()
        relatchSince.clear()
        flippedThisTouch.clear()
        touchDownMs = timeMs
        liftMs = null
        lastTarget = TouchContactLevel.AIM_ONLY
        lastHeldOff = false
    }

    /**
     * Lift at [timeMs]: a squeeze still waiting for its confirmation doesn't count. The on set
     * stays; the time starts the "turn off after not touching" countdown.
     */
    fun endTouch(timeMs: Long? = null) {
        reachSince.clear()
        relatchSince.clear() // lifting before the hold time is up keeps it off
        lastTarget = TouchContactLevel.AIM_ONLY
        liftMs = timeMs
    }

    /** Click lock engaged: the press used to lock doesn't count toward a flip or bring one back. */
    fun discardPending() {
        reachSince.clear()
        relatchSince.clear()
    }

    /** Hard release: everything turns off. */
    fun clear() {
        onLevels.clear()
        armed.clear()
        reachSince.clear()
        relatchSince.clear()
        flippedThisTouch.clear()
        liftMs = null
        lastTarget = TouchContactLevel.AIM_ONLY
    }

    /** When the next stage that is on turns off for not being touched, or null. */
    fun idleDeadlineMs(): Long? {
        val lift = liftMs ?: return null
        return onLevels.mapNotNull { level -> offAfterIdleMs(level)?.let { lift + it } }.minOrNull()
    }

    /** Turns off every stage whose "turn off after not touching" time has passed at [timeMs]. */
    fun expireIdle(timeMs: Long): List<TouchAimStageToggleFlip> {
        val lift = liftMs ?: return emptyList()
        val expired = onLevels.filter { level -> offAfterIdleMs(level)?.let { timeMs - lift >= it } == true }
        onLevels.removeAll(expired.toSet())
        return expired.map { TouchAimStageToggleFlip(it, turnedOn = false) }
    }

    fun onTarget(
        target: TouchContactLevel,
        timeMs: Long,
        toggleable: Set<TouchContactLevel>,
        allowed: (TouchContactLevel) -> Boolean,
        heldOff: Boolean
    ): List<TouchAimStageToggleFlip> {
        lastTarget = target
        lastToggleable = toggleable
        lastAllowed = allowed
        lastHeldOff = heldOff
        return evaluate(timeMs)
    }

    fun onTime(timeMs: Long, heldOff: Boolean): List<TouchAimStageToggleFlip> {
        lastHeldOff = heldOff
        return evaluate(timeMs)
    }

    fun nextDeadlineMs(): Long? {
        val confirmations = reachSince.map { (level, since) -> since + confirmationMs(level).coerceAtLeast(0L) }
        // While held off nothing can come back; the caller wakes up when the hold-off ends.
        val relatches = if (lastHeldOff) emptyList() else {
            relatchSince.mapNotNull { (level, offAt) -> relatchHoldMs(level)?.let { offAt + it } }
        }
        return (confirmations + relatches).minOrNull()
    }

    private fun evaluate(timeMs: Long): List<TouchAimStageToggleFlip> {
        val flips = mutableListOf<TouchAimStageToggleFlip>()
        for (level in STAGES) {
            if (level !in lastToggleable) {
                reachSince.remove(level)
                relatchSince.remove(level)
                continue
            }
            val window = offWindowMs(level)
            if (lastTarget.rank < level.rank) {
                // Relaxing before the hold time is up keeps a squeeze's turn-off.
                relatchSince.remove(level)
                // Relaxing makes the next squeeze fresh, unless this stage already changed in this
                // touch and changes only once per touch.
                if (window == null || level !in flippedThisTouch) armed += level
                reachSince.remove(level)
                continue
            }
            val offAt = relatchSince[level]
            if (offAt != null) {
                // Still squeezing since a squeeze turned it off: held long enough, it comes back on.
                // It is still disarmed from that change, so nothing else happens to it here.
                val hold = relatchHoldMs(level)
                if (hold == null) {
                    relatchSince.remove(level)
                } else if (!lastHeldOff && timeMs - offAt >= hold) {
                    relatchSince.remove(level)
                    onLevels += level
                    flips += TouchAimStageToggleFlip(level, turnedOn = true)
                }
                reachSince.remove(level)
                continue
            }
            if (level !in armed || lastHeldOff || !lastAllowed(level)) {
                reachSince.remove(level)
                continue
            }
            val since = reachSince.getOrPut(level) { timeMs }
            if (timeMs - since >= confirmationMs(level).coerceAtLeast(0L)) {
                reachSince.remove(level)
                armed -= level
                // Past the touch-start window, a squeeze can't turn it off.
                if (window != null && level in onLevels && timeMs - touchDownMs > window) continue
                val turnedOn = onLevels.add(level)
                if (!turnedOn) {
                    onLevels.remove(level)
                    if (relatchHoldMs(level) != null) relatchSince[level] = timeMs
                }
                flippedThisTouch += level
                flips += TouchAimStageToggleFlip(level, turnedOn)
            }
        }
        return flips
    }
}
