package com.example.simplecontroller.model

import com.example.simplecontroller.io.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

class TouchAimMovementGateProfileTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun defaultsStayOff_withoutForcingANewerFormat() {
        val defaults = TouchAimStageOptions()
        assertNull(defaults.noStartWhileMovingPx)
        assertEquals(100L, defaults.noStartWhileMovingMs)
        assertFalse(defaults.blocksStartWhileMoving)
        assertFalse(TouchAimStageOptions(noStartWhileMovingPx = 0f).blocksStartWhileMoving)
        assertTrue(TouchAimStageOptions(noStartWhileMovingPx = 40f).blocksStartWhileMoving)
        assertEquals(5, profile(touchAim()).requiredFormatVersion())
        assertEquals(19, profile(touchAim().copy(
            touchMediumOptions = TouchAimStageOptions(noStartWhileMovingPx = 40f))).requiredFormatVersion())
        assertEquals(19, profile(touchAim().copy(
            touchHighOptions = TouchAimStageOptions(noStartWhileMovingMs = 250L))).requiredFormatVersion())
    }

    @Test fun newSettings_roundTripThroughSaveAndManualProfiles() {
        val control = touchAim().copy(
            touchMediumOptions = TouchAimStageOptions(
                quickRiseAmount = 0.25f, quickRiseWindowMs = 200L,
                noStartWhileMovingPx = 40f, noStartWhileMovingMs = 120L
            ),
            touchHighOptions = TouchAimStageOptions(noStartWhileMovingPx = 60f)
        )
        val source = profile(control)
        assertEquals(source.pages, decodeControllerProfile(encodeControllerProfile(source), "Move").profile.pages)
        val manual = control.captureManualTouchAimProfile(ID, "Move", 1)!!
        assertEquals(7, manual.schemaVersion)
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchMediumOptions, target.touchMediumOptions)
        assertEquals(control.touchHighOptions, target.touchHighOptions)
    }

    @Test fun formatNineteenFilesFromBeforeTheseSettings_loadWithTheGateOff() {
        val control = touchAim().copy(touchMediumOptions = TouchAimStageOptions(quickRiseAmount = 0.4f))
        val encoded = json.parseToJsonElement(encodeControllerProfile(profile(control)))
        val older = encoded.without("noStartWhileMovingPx", "noStartWhileMovingMs").toString()
        assertFalse(older.contains("noStartWhileMoving"))
        val loaded = decodeControllerProfile(older, "Older").profile
        assertEquals(19, loaded.formatVersion)
        val medium = loaded.pages.single().controls.single().touchMediumOptions
        assertEquals(0.4f, medium.quickRiseAmount!!, 0.0001f)
        assertFalse(medium.blocksStartWhileMoving)
        assertEquals(100L, medium.noStartWhileMovingMs)
    }

    @Test fun invalidMovementSettings_blockSaving() {
        listOf(
            TouchAimStageOptions(noStartWhileMovingPx = -1f),
            TouchAimStageOptions(noStartWhileMovingPx = Float.NaN),
            TouchAimStageOptions(noStartWhileMovingPx = 2000.5f),
            TouchAimStageOptions(noStartWhileMovingMs = 0L),
            TouchAimStageOptions(noStartWhileMovingMs = 2001L)
        ).forEach { options ->
            val control = touchAim().copy(touchLowOptions = options)
            assertTrue(options.toString(), runCatching { encodeControllerProfile(profile(control)) }.isFailure)
        }
        listOf(
            TouchAimStageOptions(noStartWhileMovingPx = 0f),
            TouchAimStageOptions(noStartWhileMovingPx = 2000f, noStartWhileMovingMs = 2000L),
            TouchAimStageOptions(noStartWhileMovingMs = 1L)
        ).forEach { options ->
            val control = touchAim().copy(touchLowOptions = options)
            assertTrue(options.toString(), runCatching { encodeControllerProfile(profile(control)) }.isSuccess)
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
