package com.example.simplecontroller.model

import kotlinx.serialization.Serializable

/** How a Button+ touch turns its landing point into an extra output. */
@Serializable
enum class ButtonPlusMode { STICK, FOUR_WAY, EIGHT_WAY }

@Serializable
enum class ButtonPlusStick(val payloadName: String) { LEFT("LS"), RIGHT("RS") }

/** Clockwise from the top. Four-way mode uses only the straight directions. */
enum class ButtonPlusSection(val label: String, val diagonal: Boolean) {
    UP("Top", false),
    UP_RIGHT("Top right", true),
    RIGHT("Right", false),
    DOWN_RIGHT("Bottom right", true),
    DOWN("Bottom", false),
    DOWN_LEFT("Bottom left", true),
    LEFT("Left", false),
    UP_LEFT("Top left", true)
}

/**
 * Extra output chosen once, from where the finger first lands on a Button, and locked for that
 * touch. Added with controller format 20; every default keeps the earlier Button behavior.
 */
@Serializable
data class ButtonPlusSettings(
    val enabled: Boolean = false,
    val mode: ButtonPlusMode = ButtonPlusMode.FOUR_WAY,
    /** Landing within this share of the button's half-width and half-height adds nothing. */
    val middlePercent: Float = 20f,
    val stick: ButtonPlusStick = ButtonPlusStick.LEFT,
    /** Stick tilt for a landing at the button's edge. */
    val stickMaxPercent: Float = 100f,
    val upPayload: String = "",
    val upRightPayload: String = "",
    val rightPayload: String = "",
    val downRightPayload: String = "",
    val downPayload: String = "",
    val downLeftPayload: String = "",
    val leftPayload: String = "",
    val upLeftPayload: String = "",
    /** A quick double tap on the top section holds the left stick forward and taps its click. */
    val doubleTapRunLatch: Boolean = false
) {
    fun payload(section: ButtonPlusSection): String = when (section) {
        ButtonPlusSection.UP -> upPayload
        ButtonPlusSection.UP_RIGHT -> upRightPayload
        ButtonPlusSection.RIGHT -> rightPayload
        ButtonPlusSection.DOWN_RIGHT -> downRightPayload
        ButtonPlusSection.DOWN -> downPayload
        ButtonPlusSection.DOWN_LEFT -> downLeftPayload
        ButtonPlusSection.LEFT -> leftPayload
        ButtonPlusSection.UP_LEFT -> upLeftPayload
    }

    /** Sections whose payloads the selected mode can send. */
    fun payloadSections(): List<ButtonPlusSection> = when (mode) {
        ButtonPlusMode.STICK -> emptyList()
        ButtonPlusMode.FOUR_WAY -> ButtonPlusSection.entries.filterNot { it.diagonal }
        ButtonPlusMode.EIGHT_WAY -> ButtonPlusSection.entries
    }

    /** "LS" and/or "RS" for every stick the selected mode can move. */
    fun drivenSticks(): Set<String> = buildSet {
        if (mode == ButtonPlusMode.STICK) add(stick.payloadName)
        payloadSections().forEach { addAll(buttonPlusStickNames(payload(it))) }
        if (doubleTapRunLatch) add(ButtonPlusStick.LEFT.payloadName)
    }

    fun validationError(): String? {
        if (!middlePercent.isFinite() || middlePercent !in 0f..MAX_MIDDLE_PERCENT) {
            return "the middle area must be 0 to ${MAX_MIDDLE_PERCENT.toInt()} percent"
        }
        if (!stickMaxPercent.isFinite() || stickMaxPercent !in 1f..100f) {
            return "the strongest tilt must be 1 to 100 percent"
        }
        return payloadSections().firstNotNullOfOrNull { section ->
            ButtonAimPayloadPolicy.stateValidationError(payload(section))?.let { "${section.label}: $it" }
        }
    }

    companion object {
        const val MAX_MIDDLE_PERCENT = 90f
    }
}

/** Sticks moved by fixed-direction commands such as LS:R60, ignoring any timing modifiers. */
fun buttonPlusStickNames(payload: String): Set<String> = PayloadModifiers.parse(payload).commands
    .mapNotNullTo(linkedSetOf()) { token ->
        ButtonPlusStick.entries.firstOrNull { token.command.startsWith("${it.payloadName}:", ignoreCase = true) }
            ?.payloadName
    }

/** Includes turned-off settings so a portable profile never silently loses them. */
fun Control.hasButtonPlusConfiguration(): Boolean = buttonPlus != ButtonPlusSettings()

/** Why an enabled Button+ can't run on this control, or null. Local actions are checked separately. */
fun Control.buttonPlusError(): String? {
    if (type != ControlType.BUTTON) return "only buttons can use Button+"
    if (macroModeEnabled) return "Macro Mode is on"
    if (autoTapEnabled) return "toggle auto-tap is on"
    if (buttonDirectional.enabled) return "\"Add inputs as finger moves\" is on"
    buttonPlus.validationError()?.let { return it }
    if (!buttonAimEnabled) return null
    val aimOutputs = listOfNotNull(
        buttonAimOutput,
        buttonAimAlternateOutput.takeIf { buttonAimOneShotAlternateEnabled }
    )
    val driven = buttonPlus.drivenSticks()
    return when {
        ButtonAimOutput.LEFT_STICK in aimOutputs && "LS" in driven ->
            "aiming and Button+ both use the left stick"
        ButtonAimOutput.RIGHT_STICK in aimOutputs && "RS" in driven ->
            "aiming and Button+ both use the right stick"
        else -> null
    }
}
