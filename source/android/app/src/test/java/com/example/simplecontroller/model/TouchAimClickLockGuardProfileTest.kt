package com.example.simplecontroller.model

import com.example.simplecontroller.io.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

class TouchAimClickLockGuardProfileTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun guardDefaultsOn_withoutForcingANewerFormat() {
        val defaults = TouchAimClickLockSettings()
        assertTrue(defaults.holdOffStagesDuringTaps)
        assertNull(defaults.lockedMediumGrowth)
        assertEquals(5, profile(touchAim()).requiredFormatVersion())
        assertEquals(19, profile(touchAim().copy(touchAimClickLock =
            TouchAimClickLockSettings(holdOffStagesDuringTaps = false))).requiredFormatVersion())
        assertEquals(19, profile(touchAim().copy(touchAimClickLock =
            TouchAimClickLockSettings(lockedMediumGrowth = 0.8f))).requiredFormatVersion())
        assertNull(defaults.lockedSensitivity)
        assertEquals(19, profile(touchAim().copy(touchAimClickLock =
            TouchAimClickLockSettings(lockedSensitivity = 0.017f))).requiredFormatVersion())
    }

    @Test fun lockedSensitivity_keepsSmallValuesExactlyThroughSaveAndManualProfiles() {
        val control = touchAim().copy(
            touchAimClickLock = TouchAimClickLockSettings(enabled = true, lockedSensitivity = 0.017f)
        )
        val loaded = decodeControllerProfile(encodeControllerProfile(profile(control)), "Lock").profile
        assertEquals(0.017f, loaded.pages.single().controls.single().touchAimClickLock.lockedSensitivity)
        val manual = control.captureManualTouchAimProfile(ID, "Lock", 1)!!
        assertEquals(7, manual.schemaVersion)
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(0.017f, target.touchAimClickLock.lockedSensitivity)
    }

    @Test fun newSettings_roundTripThroughSaveAndManualProfiles() {
        val control = touchAim().copy(
            touchGrowth = TouchAimGrowthSettings(enabled = true),
            touchAimClickLock = TouchAimClickLockSettings(
                enabled = true, holdToLockMs = 250L, holdOffStagesDuringTaps = false, lockedMediumGrowth = 0.8f
            )
        )
        val source = profile(control)
        assertEquals(source.pages, decodeControllerProfile(encodeControllerProfile(source), "Lock").profile.pages)
        val manual = control.captureManualTouchAimProfile(ID, "Lock", 1)!!
        assertEquals(7, manual.schemaVersion)
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchAimClickLock, target.touchAimClickLock)
    }

    @Test fun formatNineteenFilesFromBeforeTheseSettings_loadWithTheGuardOn() {
        val control = touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(enabled = true))
        val encoded = json.parseToJsonElement(encodeControllerProfile(profile(control)))
        val older = encoded.without("holdOffStagesDuringTaps", "lockedMediumGrowth", "lockedSensitivity").toString()
        assertFalse(older.contains("holdOffStagesDuringTaps"))
        assertFalse(older.contains("lockedSensitivity"))
        val loaded = decodeControllerProfile(older, "Older").profile
        assertEquals(19, loaded.formatVersion)
        val lock = loaded.pages.single().controls.single().touchAimClickLock
        assertTrue(lock.holdOffStagesDuringTaps)
        assertNull(lock.lockedMediumGrowth)
        assertNull(lock.lockedSensitivity)
    }

    @Test fun invalidLockedSensitivity_blocksSaving() {
        listOf(-0.001f, Float.NaN, Float.POSITIVE_INFINITY, 5.01f).forEach { value ->
            val control = touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(lockedSensitivity = value))
            assertTrue(runCatching { encodeControllerProfile(profile(control)) }.isFailure)
        }
        listOf(0f, 0.017f, 5f).forEach { value ->
            val control = touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(lockedSensitivity = value))
            assertTrue(runCatching { encodeControllerProfile(profile(control)) }.isSuccess)
        }
    }

    @Test fun invalidLockedGrowth_blocksSaving() {
        listOf(-0.1f, Float.NaN, 100.5f).forEach { value ->
            val control = touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(lockedMediumGrowth = value))
            assertTrue(runCatching { encodeControllerProfile(profile(control)) }.isFailure)
        }
        listOf(0f, 100f).forEach { value ->
            val control = touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(lockedMediumGrowth = value))
            assertTrue(runCatching { encodeControllerProfile(profile(control)) }.isSuccess)
        }
    }

    private fun JsonElement.without(vararg keys: String): JsonElement = when (this) {
        is JsonObject -> JsonObject(filterKeys { it !in keys }.mapValues { it.value.without(*keys) })
        is JsonArray -> JsonArray(map { it.without(*keys) })
        else -> this
    }

    private fun profile(control: Control? = null) = ControllerProfile(homePageId = "base",
        pages = listOf(ControllerPage("base", "Base", listOfNotNull(control))))
    private fun touchAim() = Control("control", ControlType.TOUCH_AIM, 0f, 0f, 200f, 200f, "TOUCH_AIM")
    private companion object { const val ID = "00000000-0000-0000-0000-000000000001" }
}
