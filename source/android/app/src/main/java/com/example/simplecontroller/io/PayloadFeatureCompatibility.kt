package com.example.simplecontroller.io

import com.example.simplecontroller.model.ButtonPlusSettings
import com.example.simplecontroller.model.PayloadModifiers
import com.example.simplecontroller.model.TouchAimClickLockSettings
import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

private val actionFields = setOf(
    "payload", "alternatePayload", "buttonAimAlternatePayload", "thresholdPayload", "superThresholdPayload",
    "touchLowPayload", "touchMediumPayload", "touchHighPayload", "touchAimAimPayload", "touchAimShootPayload",
    "upCommand", "downCommand", "leftCommand", "rightCommand", "upBoostCommand", "downBoostCommand",
    "leftBoostCommand", "rightBoostCommand", "upSuperBoostCommand", "downSuperBoostCommand",
    "leftSuperBoostCommand", "rightSuperBoostCommand", "firstPayload", "secondPayload", "lowPayload",
    "mediumPayload", "highPayload", "aimPayload", "shootPayload", "adsPayload", "firePayload",
    "up", "down", "left", "right",
    "upPayload", "upRightPayload", "rightPayload", "downRightPayload",
    "downPayload", "downLeftPayload", "leftPayload", "upLeftPayload"
)
private val stageSensitivityFields = setOf(
    "touchAimAimOnlySensitivity", "touchLowSensitivity", "touchMediumSensitivity", "touchHighSensitivity",
    "aimOnlySensitivity", "lowSensitivity", "mediumSensitivity", "highSensitivity"
)
private val stageConfirmationFields = setOf(
    "touchAimAimOnlyEnterConfirmationMs", "touchLowEnterConfirmationMs", "touchMediumEnterConfirmationMs",
    "touchHighEnterConfirmationMs", "aimOnlyEnterConfirmationMs", "lowEnterConfirmationMs",
    "mediumEnterConfirmationMs", "highEnterConfirmationMs"
)

/** Inspect raw JSON first: typed decode may otherwise discard an unsupported future setting. */
internal fun JsonElement.hasPayloadModifierConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasPayloadModifierConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in actionFields && (value as? JsonPrimitive)?.contentOrNull?.let(PayloadModifiers::hasModifiers) == true) ||
            value.hasPayloadModifierConfiguration()
    }
    else -> false
}

internal fun JsonElement.hasRepeatPayloadConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasRepeatPayloadConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in actionFields && (value as? JsonPrimitive)?.contentOrNull?.let(PayloadModifiers::hasRepeatModifiers) == true) ||
            value.hasRepeatPayloadConfiguration()
    }
    else -> false
}

internal fun JsonElement.hasDelayPayloadConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasDelayPayloadConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in actionFields && (value as? JsonPrimitive)?.contentOrNull?.let(PayloadModifiers::hasDelayModifiers) == true) ||
            value.hasDelayPayloadConfiguration()
    }
    else -> false
}

internal fun JsonElement.hasReleasePayloadConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasReleasePayloadConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in actionFields && (value as? JsonPrimitive)?.contentOrNull?.let(PayloadModifiers::hasReleaseModifiers) == true) ||
            value.hasReleasePayloadConfiguration()
    }
    else -> false
}

internal fun JsonElement.hasButtonMacroConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasButtonMacroConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key == "macroModeEnabled" && (value as? JsonPrimitive)?.booleanOrNull == true) ||
            value.hasButtonMacroConfiguration()
    }
    else -> false
}

internal fun JsonElement.hasStageTouchAimConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasStageTouchAimConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in stageSensitivityFields && value != JsonNull) ||
            (key in stageConfirmationFields && (value as? JsonPrimitive)?.longOrNull != 0L) ||
            value.hasStageTouchAimConfiguration()
    }
    else -> false
}

private val contactOptionJson = Json { ignoreUnknownKeys = true }
private val contactSmoothingFields = setOf("touchScoreEaseOffSmoothing", "easeOffSmoothing")
private val contactGrowthFields = setOf("touchGrowth", "growth")
private val contactStageFields = setOf(
    "touchLowOptions", "touchMediumOptions", "touchHighOptions", "lowOptions", "mediumOptions", "highOptions"
)
private val contactClickLockFields = setOf("touchAimClickLock", "clickLock")

private fun <T> JsonElement.differsFrom(serializer: KSerializer<T>, default: T): Boolean =
    this != JsonNull && runCatching { contactOptionJson.decodeFromJsonElement(serializer, this) != default }
        .getOrDefault(true)

/** Raw check for the format 19 TouchAim contact options, including inactive settings. */
internal fun JsonElement.hasTouchAimContactOptionConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasTouchAimContactOptionConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key in contactSmoothingFields && value != JsonNull) ||
            (key in contactGrowthFields &&
                value.differsFrom(TouchAimGrowthSettings.serializer(), TouchAimGrowthSettings())) ||
            (key in contactStageFields &&
                value.differsFrom(TouchAimStageOptions.serializer(), TouchAimStageOptions())) ||
            (key in contactClickLockFields &&
                value.differsFrom(TouchAimClickLockSettings.serializer(), TouchAimClickLockSettings())) ||
            value.hasTouchAimContactOptionConfiguration()
    }
    else -> false
}

/** Raw check for the format 20 Button+ settings, including ones that are turned off. */
internal fun JsonElement.hasButtonPlusConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasButtonPlusConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key == "buttonPlus" && value.differsFrom(ButtonPlusSettings.serializer(), ButtonPlusSettings())) ||
            value.hasButtonPlusConfiguration()
    }
    else -> false
}

/** Raw check for the format 21 Camera Follow Game Mouse choice; anything but a plain false counts. */
internal fun JsonElement.hasCameraFollowGameMouseConfiguration(): Boolean = when (this) {
    is JsonArray -> any { it.hasCameraFollowGameMouseConfiguration() }
    is JsonObject -> any { (key, value) ->
        (key == "cameraFollowGameMouse" &&
            !(value is JsonPrimitive && !value.isString && value.content == "false")) ||
            value.hasCameraFollowGameMouseConfiguration()
    }
    else -> false
}

internal fun requirePayloadFeatureSchema(
    value: JsonObject,
    label: String,
    maxVersion: Int,
    featureVersion: Int,
    legacyVersion: Int = 1,
    stageTuning: Boolean = false,
    repeatVersion: Int? = null,
    delayVersion: Int? = null,
    releaseVersion: Int? = null,
    contactOptionsVersion: Int? = null,
    unsupportedVersions: Set<Int> = emptySet()
) {
    val version = (value["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: legacyVersion
    require(version in 1..maxVersion) { "$label version $version is newer than supported version $maxVersion or invalid." }
    require(version !in unsupportedVersions) {
        "$label version $version comes from a different test build and isn't supported here."
    }
    require(contactOptionsVersion == null || version >= contactOptionsVersion ||
        !value.hasTouchAimContactOptionConfiguration()) {
        "The saved TouchAim click lock, latch, growth or smoothing options require $label version $contactOptionsVersion."
    }
    require(releaseVersion == null || version >= releaseVersion || !value.hasReleasePayloadConfiguration()) {
        "The saved release payload modifier requires $label version $releaseVersion."
    }
    require(delayVersion == null || version >= delayVersion || !value.hasDelayPayloadConfiguration()) {
        "The saved delay payload modifier requires $label version $delayVersion."
    }
    require(repeatVersion == null || version >= repeatVersion || !value.hasRepeatPayloadConfiguration()) {
        "The saved repeat payload modifier requires $label version $repeatVersion."
    }
    require(version >= featureVersion ||
        (!value.hasPayloadModifierConfiguration() && (!stageTuning || !value.hasStageTouchAimConfiguration()))) {
        "The saved payload modifiers or stage tuning require $label version $featureVersion."
    }
}
