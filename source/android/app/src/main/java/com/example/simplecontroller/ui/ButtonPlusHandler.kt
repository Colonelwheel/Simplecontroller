package com.example.simplecontroller.ui

import com.example.simplecontroller.model.ButtonPlusMode
import com.example.simplecontroller.model.ButtonPlusSection
import com.example.simplecontroller.model.ButtonPlusSettings
import com.example.simplecontroller.model.TouchAimClickLockSettings
import com.example.simplecontroller.model.buttonPlusStickNames
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Output slot shared by a Button's section payload, stick position and run latch. */
internal const val BUTTON_PLUS_SLOT = "button-plus"

/** Where one touch landed: a section (null in the middle area) and the matching stick position. */
internal data class ButtonPlusLanding(
    val section: ButtonPlusSection?,
    val stickX: Float,
    val stickY: Float
)

/**
 * Both axes are measured against the button's own half-size, so a wide, short button still gives
 * every direction an equal share and its dividers run through the corners in four-way mode.
 */
internal fun buttonPlusLanding(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    settings: ButtonPlusSettings
): ButtonPlusLanding {
    val nx = if (width > 0f) ((x - width / 2f) / (width / 2f)).coerceIn(-1f, 1f) else 0f
    val ny = if (height > 0f) ((y - height / 2f) / (height / 2f)).coerceIn(-1f, 1f) else 0f
    val distance = hypot(nx, ny)
    if (settings.middlePercent > 0f && distance <= settings.middlePercent / 100f) {
        return ButtonPlusLanding(null, 0f, 0f)
    }
    val sectionCount = if (settings.mode == ButtonPlusMode.EIGHT_WAY) 8 else 4
    // Zero degrees is right and angles grow clockwise because view Y grows downward.
    val turns = (atan2(ny, nx) / (2 * PI) * sectionCount).roundToInt().mod(sectionCount)
    val eighths = turns * (8 / sectionCount)
    val section = ButtonPlusSection.entries[(ButtonPlusSection.RIGHT.ordinal + eighths) % 8]
    val scale = settings.stickMaxPercent / 100f / distance.coerceAtLeast(1f)
    return ButtonPlusLanding(section, nx * scale, ny * scale)
}

/** Section borders as unit directions from the center, in the same half-size units as landings. */
internal fun buttonPlusDividers(settings: ButtonPlusSettings): List<Pair<Float, Float>> = when (settings.mode) {
    // Stick mode has no sections; only the double-tap area needs showing.
    ButtonPlusMode.STICK -> if (settings.doubleTapRunLatch) listOf(225.0, 315.0) else emptyList()
    ButtonPlusMode.FOUR_WAY -> List(4) { 45.0 + it * 90.0 }
    ButtonPlusMode.EIGHT_WAY -> List(8) { 22.5 + it * 45.0 }
}.map { degrees ->
    val radians = degrees * PI / 180.0
    cos(radians).toFloat() to sin(radians).toFloat()
}

/** Two quick, still taps on the top section, with the same default timing as TouchAim click lock. */
internal class ButtonPlusDoubleTapTracker(
    private val timing: TouchAimClickLockSettings = TouchAimClickLockSettings()
) {
    private var tapPossible = false
    private var secondTap = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var firstTapEnd: Long? = null

    fun down(x: Float, y: Float, time: Long, onTop: Boolean) {
        val previous = firstTapEnd
        secondTap = onTop && previous != null && time - previous <= timing.secondTapGapMs
        firstTapEnd = null
        tapPossible = onTop
        downX = x
        downY = y
        downTime = time
    }

    fun move(x: Float, y: Float) {
        if (hypot(x - downX, y - downY) > timing.tapMaxMovementPx) tapPossible = false
    }

    /** Returns true when this lift completes the double tap. */
    fun up(time: Long): Boolean {
        val tapped = tapPossible && time - downTime <= timing.tapMaxMs
        val completed = tapped && secondTap
        tapPossible = false
        secondTap = false
        firstTapEnd = time.takeIf { tapped && !completed }
        return completed
    }

    fun reset() {
        tapPossible = false
        secondTap = false
        firstTapEnd = null
    }
}

/**
 * Holds a Button's landing-point output beside its unchanged base payload and aim. ControlView
 * calls [onDown] for every touch, then [startDirection] once the touch counts as a real press
 * rather than only unlatching the base. Finger movement never changes the chosen output.
 */
internal class ButtonPlusHandler(
    private val settings: () -> ButtonPlusSettings,
    private val executor: ButtonAimPayloadExecutor,
    /** Ends a stick position another control left held, so lifting here leaves the stick still. */
    private val takeOverStick: (String) -> Unit,
    private val onPayloadError: (String) -> Unit,
    private val onRunLatched: () -> Unit,
    private val taps: ButtonPlusDoubleTapTracker = ButtonPlusDoubleTapTracker()
) {
    private var landing: ButtonPlusLanding? = null
    private var directionActive = false
    private var directionLease: ButtonAimPayloadLease? = null
    private var directionSticks: Set<String> = emptySet()
    private var runLease: ButtonAimPayloadLease? = null

    val isRunLatched: Boolean get() = runLease != null

    /** Output still held after the finger lifted: a run latch or a latched button's direction. */
    val isRetained: Boolean get() = !directionActive && (runLease != null || directionLease != null)

    fun hasRuntimeState(): Boolean = directionActive || directionLease != null || runLease != null ||
        executor.activeLeaseCount() > 0

    fun onDown(x: Float, y: Float, width: Float, height: Float, time: Long) {
        val current = settings()
        landing = buttonPlusLanding(x, y, width, height, current).also {
            taps.down(x, y, time, onTop = current.doubleTapRunLatch && it.section == ButtonPlusSection.UP)
        }
    }

    fun onMove(x: Float, y: Float) = taps.move(x, y)

    /** Locks this touch's output. Any run latch or earlier direction ends in the same step. */
    fun startDirection() {
        val current = landing ?: return
        val previousRun = runLease
        val previousDirection = directionLease
        runLease = null
        directionLease = null
        directionSticks = emptySet()
        directionActive = true
        // The new output goes first, so a stick changes direction without passing through center.
        acquireDirection(current)
        executor.release(previousRun)
        executor.releaseNormally(previousDirection)
    }

    /** The base press didn't start, so this touch adds nothing. */
    fun stopDirection() {
        directionActive = false
        releaseDirection(natural = false)
    }

    fun onUp(time: Long, baseLatched: Boolean) {
        val startRun = taps.up(time) && settings().doubleTapRunLatch && !baseLatched
        if (startRun) latchRun()
        landing = null
        directionActive = false
        if (!baseLatched) releaseDirection(natural = true)
        if (startRun && runLease != null) onRunLatched()
    }

    fun onCancel(baseLatched: Boolean) {
        taps.reset()
        landing = null
        directionActive = false
        if (!baseLatched) releaseDirection(natural = false)
    }

    /** A latched button's direction ends with its latch, whatever turned the latch off. */
    fun onBaseUnlatched() {
        if (!directionActive) releaseDirection(natural = true)
    }

    /** Another control or Recenter wants [stickName] ("LS"/"RS"); null means any held output. */
    fun releaseRetained(stickName: String? = null): Boolean {
        if (directionActive) return false
        val endRun = runLease != null && (stickName == null || stickName == "LS")
        val endDirection = directionLease != null && (stickName == null || stickName in directionSticks)
        if (endRun) {
            executor.release(runLease)
            runLease = null
        }
        if (endDirection) releaseDirection(natural = false)
        return endRun || endDirection
    }

    /** Safety cleanup: drops every held, pending and delayed output immediately. */
    fun releaseAll() {
        taps.reset()
        landing = null
        directionActive = false
        directionLease = null
        directionSticks = emptySet()
        runLease = null
        executor.releaseAllLeases()
    }

    private fun acquireDirection(current: ButtonPlusLanding) {
        val section = current.section ?: return
        val config = settings()
        if (config.mode == ButtonPlusMode.STICK) {
            if (current.stickX == 0f && current.stickY == 0f) return
            val stick = config.stick.payloadName
            takeOverStick(stick)
            directionSticks = setOf(stick)
            directionLease = executor.activateStickPosition(
                ButtonAimPayloadOwner.BUTTON_PLUS, stick, current.stickX, current.stickY
            )
            return
        }
        val payload = config.payload(section)
        if (payload.isBlank()) return
        executor.statePayloadValidationError(payload)?.let {
            onPayloadError(it)
            return
        }
        val sticks = buttonPlusStickNames(payload)
        sticks.forEach(takeOverStick)
        directionLease = activate(payload)
        if (directionLease != null) directionSticks = sticks
    }

    private fun latchRun() {
        takeOverStick("LS")
        runLease = activate(RUN_PAYLOAD)
    }

    private fun activate(payload: String): ButtonAimPayloadLease? =
        when (val result = executor.activate(ButtonAimPayloadOwner.BUTTON_PLUS, payload)) {
            is ButtonAimPayloadActivationResult.Activated -> result.lease
            is ButtonAimPayloadActivationResult.Invalid -> {
                onPayloadError(result.reason)
                null
            }
            ButtonAimPayloadActivationResult.ReleaseAll -> null
        }

    private fun releaseDirection(natural: Boolean) {
        val lease = directionLease
        directionLease = null
        directionSticks = emptySet()
        if (natural) executor.releaseNormally(lease) else executor.release(lease)
    }

    companion object {
        /** Forward is already held when the click lands, then the click lets go like a normal tap. */
        internal const val RUN_PAYLOAD = "LS:U100,X360LS(D50)(U90)"
    }
}
