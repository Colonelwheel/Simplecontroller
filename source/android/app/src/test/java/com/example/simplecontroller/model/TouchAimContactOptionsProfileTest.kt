package com.example.simplecontroller.model

import com.example.simplecontroller.io.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class TouchAimContactOptionsProfileTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private val optionControls = listOf(
        touchAim().copy(touchScoreEaseOffSmoothing = 0.1f),
        touchAim().copy(touchGrowth = TouchAimGrowthSettings(enabled = true)),
        touchAim().copy(touchGrowth = TouchAimGrowthSettings(settleMs = 90L)),
        touchAim().copy(touchLowOptions = TouchAimStageOptions(latchUntilLift = true)),
        touchAim().copy(touchMediumOptions = TouchAimStageOptions(latchUntilClickLockOff = true)),
        touchAim().copy(touchHighOptions = TouchAimStageOptions(quickRiseAmount = 1f)),
        touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(enabled = true)),
        // Inactive settings still count, so a portable profile never silently loses them.
        touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(payload = "LT:1.0")),
        touchAim().copy(touchAimMode = TouchAimMode.MANUAL_TWO_STATE,
            touchMediumOptions = TouchAimStageOptions(latchUntilLift = true))
    )

    @Test fun defaults_keepEarlierFormats_andAnyOptionSelectsFormatNineteen() {
        assertEquals(5, profile(touchAim()).requiredFormatVersion())
        assertEquals(14, profile(touchAim().copy(touchMediumPayload = "LT:1.0(HRD150)")).requiredFormatVersion())
        optionControls.forEach { assertEquals(19, profile(it).requiredFormatVersion()) }
        // The click lock command counts as an action payload for modifier versions too.
        assertEquals(19, profile(touchAim().copy(
            touchAimClickLock = TouchAimClickLockSettings(payload = "RT:1.0(U100)"))).requiredFormatVersion())
    }

    @Test fun options_roundTripThroughSaveTransferBackupAndDuplicate() {
        val control = touchAim().copy(
            touchScoreEaseOffSmoothing = 0.08f,
            touchGrowth = TouchAimGrowthSettings(true, 75L, 0.4f, 1.1f, 1.6f),
            touchMediumOptions = TouchAimStageOptions(true, true, 1.2f, 140L),
            touchHighOptions = TouchAimStageOptions(latchUntilLift = true),
            touchHighEnterConfirmationMs = 1000L,
            touchAimClickLock = TouchAimClickLockSettings(true, "RT:1.0,X360A(HRD150)", false, 200L, 25f, 150L, 400L)
        )
        val source = profile(control)
        val saved = decodeControllerProfile(encodeControllerProfile(source), "Lock").profile
        assertEquals(19, saved.formatVersion)
        assertEquals(source.pages, saved.pages)
        assertEquals(source.pages, decodeControllerProfileTransfer(
            encodeControllerProfileTransfer("Lock", source), "Fallback").result.profile.pages)
        val duplicate = deepCopyControls(listOf(control), regenerateIds = true).single()
        assertEquals(control.copy(id = duplicate.id), duplicate)
        val backup = ControllerProfilesBackup(activeControllerProfileName = "Lock",
            controllerProfiles = listOf(NamedControllerProfile("Lock", source)))
        val restored = decodeControllerProfilesBackup(encodeControllerProfilesBackup(backup)).backup
        assertEquals(source.pages, restored.controllerProfiles.single().profile.pages)
    }

    @Test fun olderFormatsWithOptions_areRejectedBeforeDecoding_butDefaultsStillLoad() {
        optionControls.forEach { control ->
            val raw = JsonObject(json.parseToJsonElement(encodeControllerProfile(profile(control))).jsonObject +
                ("formatVersion" to JsonPrimitive(17)))
            assertTrue(runCatching { decodeControllerProfile(raw.toString(), "Old") }
                .exceptionOrNull()!!.message.orEmpty().contains("format 19"))
        }
        // A format-17 file that only carries the default option objects (encodeDefaults) still loads.
        val defaults = JsonObject(json.parseToJsonElement(encodeControllerProfile(profile(touchAim()))).jsonObject +
            ("formatVersion" to JsonPrimitive(17)))
        assertEquals(profile(touchAim()).pages, decodeControllerProfile(defaults.toString(), "Old").profile.pages)
        val legacyArray = """[{"type":"TOUCH_AIM","touchAimClickLock":{"enabled":true}}]"""
        assertTrue(runCatching { decodeControllerProfile(legacyArray, "Array") }.isFailure)
    }

    @Test fun toggleAcrossTouches_selectsFormatNineteen_roundTrips_andIsRejectedByOlderFormats() {
        // The default "Keep holding between touches" (on) alone doesn't change the format.
        assertEquals(5, profile(touchAim().copy(touchHighOptions = TouchAimStageOptions(toggleHoldBetweenTouches = true)))
            .requiredFormatVersion())
        val toggles = listOf(
            touchAim().copy(touchHighOptions = TouchAimStageOptions(toggleAcrossTouches = true)),
            // Stored but inactive (toggle off) still counts, like other inactive settings.
            touchAim().copy(touchLowOptions = TouchAimStageOptions(toggleHoldBetweenTouches = false))
        )
        toggles.forEach { control ->
            assertEquals(19, profile(control).requiredFormatVersion())
            val raw = JsonObject(json.parseToJsonElement(encodeControllerProfile(profile(control))).jsonObject +
                ("formatVersion" to JsonPrimitive(17)))
            assertTrue(runCatching { decodeControllerProfile(raw.toString(), "Old") }
                .exceptionOrNull()!!.message.orEmpty().contains("format 19"))
        }
        val control = touchAim().copy(
            touchMediumOptions = TouchAimStageOptions(toggleAcrossTouches = true, toggleHoldBetweenTouches = false),
            touchHighOptions = TouchAimStageOptions(latchUntilLift = true, toggleAcrossTouches = true)
        )
        val source = profile(control)
        val saved = decodeControllerProfile(encodeControllerProfile(source), "Toggle").profile
        assertEquals(19, saved.formatVersion)
        assertEquals(source.pages, saved.pages)
        assertEquals(source.pages, decodeControllerProfileTransfer(
            encodeControllerProfileTransfer("Toggle", source), "Fallback").result.profile.pages)
        val duplicate = deepCopyControls(listOf(control), regenerateIds = true).single()
        assertEquals(control.copy(id = duplicate.id), duplicate)
        val manual = control.captureManualTouchAimProfile(ID, "Toggle", 1)!!
        assertEquals(7, manual.schemaVersion)
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchMediumOptions, target.touchMediumOptions)
        assertEquals(control.touchHighOptions, target.touchHighOptions)
    }

    @Test fun toggleTouchStartAndIdleOff_selectFormatNineteen_roundTrip_andAreValidated() {
        // Each new setting alone counts, even while the toggle itself is off.
        listOf(
            TouchAimStageOptions(toggleOffOnlyAtTouchStart = true),
            TouchAimStageOptions(toggleOffWindowMs = 450L),
            TouchAimStageOptions(toggleOffAfterIdleMs = 8_000L)
        ).forEach { assertEquals(19, profile(touchAim().copy(touchLowOptions = it)).requiredFormatVersion()) }
        val control = touchAim().copy(touchHighOptions = TouchAimStageOptions(
            toggleAcrossTouches = true, toggleHoldBetweenTouches = false,
            toggleOffOnlyAtTouchStart = true, toggleOffWindowMs = 450L, toggleOffAfterIdleMs = 8_000L
        ))
        val source = profile(control)
        val saved = decodeControllerProfile(encodeControllerProfile(source), "Toggle").profile
        assertEquals(19, saved.formatVersion)
        assertEquals(source.pages, saved.pages)
        assertEquals(source.pages, decodeControllerProfileTransfer(
            encodeControllerProfileTransfer("Toggle", source), "Fallback").result.profile.pages)
        val duplicate = deepCopyControls(listOf(control), regenerateIds = true).single()
        assertEquals(control.copy(id = duplicate.id), duplicate)
        val manual = control.captureManualTouchAimProfile(ID, "Toggle", 1)!!
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchHighOptions, target.touchHighOptions)
        // Ranges: window 1-5000 ms; idle blank or 0.1-600 s.
        assertNull(TouchAimStageOptions().validationError("High"))
        assertNull(TouchAimStageOptions(toggleOffWindowMs = 5_000L, toggleOffAfterIdleMs = 600_000L).validationError("High"))
        assertNull(TouchAimStageOptions(toggleOffWindowMs = 1L, toggleOffAfterIdleMs = 100L).validationError("High"))
        listOf(
            TouchAimStageOptions(toggleOffWindowMs = 0L),
            TouchAimStageOptions(toggleOffWindowMs = 5_001L),
            TouchAimStageOptions(toggleOffAfterIdleMs = 99L),
            TouchAimStageOptions(toggleOffAfterIdleMs = 600_001L)
        ).forEach { assertNotNull(it.toString(), it.validationError("High")) }
        // An out-of-range value is refused when saving and when loading.
        val bad = profile(touchAim().copy(touchHighOptions = TouchAimStageOptions(toggleOffAfterIdleMs = 50L)))
        assertTrue(runCatching { encodeControllerProfile(bad) }.isFailure)
        val text = encodeControllerProfile(source)
        val stored = Regex("\"toggleOffAfterIdleMs\"\\s*:\\s*8000")
        assertEquals(1, stored.findAll(text).count())
        val badText = text.replace(stored, "\"toggleOffAfterIdleMs\": 50")
        assertTrue(runCatching { decodeControllerProfile(badText, "Bad") }.isFailure)
    }

    @Test fun toggleRelatch_selectsFormatNineteen_roundTrips_andIsValidated() {
        // Alone it counts, even while the toggle itself is off.
        assertEquals(19, profile(touchAim().copy(touchLowOptions = TouchAimStageOptions(toggleRelatchHoldMs = 400L)))
            .requiredFormatVersion())
        val control = touchAim().copy(touchHighOptions = TouchAimStageOptions(
            toggleAcrossTouches = true, toggleHoldBetweenTouches = false, toggleOffOnlyAtTouchStart = true,
            toggleOffAfterIdleMs = 5_000L, toggleRelatchHoldMs = 400L
        ))
        val source = profile(control)
        val saved = decodeControllerProfile(encodeControllerProfile(source), "Relatch").profile
        assertEquals(19, saved.formatVersion)
        assertEquals(source.pages, saved.pages)
        assertEquals(source.pages, decodeControllerProfileTransfer(
            encodeControllerProfileTransfer("Relatch", source), "Fallback").result.profile.pages)
        val duplicate = deepCopyControls(listOf(control), regenerateIds = true).single()
        assertEquals(control.copy(id = duplicate.id), duplicate)
        val manual = control.captureManualTouchAimProfile(ID, "Relatch", 1)!!
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchHighOptions, target.touchHighOptions)
        // Range: blank or 1-5000 ms.
        assertNull(TouchAimStageOptions(toggleRelatchHoldMs = 1L).validationError("High"))
        assertNull(TouchAimStageOptions(toggleRelatchHoldMs = 5_000L).validationError("High"))
        listOf(0L, -1L, 5_001L).forEach {
            assertNotNull("$it", TouchAimStageOptions(toggleRelatchHoldMs = it).validationError("High"))
        }
        // An out-of-range value is refused when saving and when loading.
        val bad = profile(touchAim().copy(touchHighOptions = TouchAimStageOptions(toggleRelatchHoldMs = 6_000L)))
        assertTrue(runCatching { encodeControllerProfile(bad) }.isFailure)
        val text = encodeControllerProfile(source)
        val stored = Regex("\"toggleRelatchHoldMs\"\\s*:\\s*400")
        assertEquals(1, stored.findAll(text).count())
        val badText = text.replace(stored, "\"toggleRelatchHoldMs\": 6000")
        assertTrue(runCatching { decodeControllerProfile(badText, "Bad") }.isFailure)
    }

    @Test fun wizardFormatEighteen_isStillRejected() {
        val raw = JsonObject(json.parseToJsonElement(encodeControllerProfile(profile(touchAim()))).jsonObject +
            ("formatVersion" to JsonPrimitive(18)))
        assertTrue(runCatching { decodeControllerProfile(raw.toString(), "Wizard") }
            .exceptionOrNull()!!.message.orEmpty().contains("Wizard"))
        val future = """{"formatVersion":${MAX_SUPPORTED_CONTROLLER_PROFILE_FORMAT_VERSION + 1},"pages":[]}"""
        assertTrue(runCatching { decodeControllerProfile(future, "Future") }.isFailure)
    }

    @Test fun invalidOptionValues_blockSaving() {
        listOf(
            touchAim().copy(touchScoreEaseOffSmoothing = 0f),
            touchAim().copy(touchGrowth = TouchAimGrowthSettings(lowGrowth = 1f, mediumGrowth = 0.5f)),
            touchAim().copy(touchMediumOptions = TouchAimStageOptions(quickRiseWindowMs = 0L)),
            touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(tapMaxMs = 5L)),
            touchAim().copy(touchAimClickLock = TouchAimClickLockSettings(payload = "RT:1.0(Dbad)"))
        ).forEach { control ->
            assertTrue(runCatching { encodeControllerProfile(profile(control)) }.isFailure)
        }
    }

    @Test fun manualProfiles_useSchemaSeven_rejectSchemaSix_andApplyTheOptions() {
        val control = touchAim().copy(
            touchGrowth = TouchAimGrowthSettings(enabled = true),
            touchMediumOptions = TouchAimStageOptions(latchUntilLift = true, quickRiseAmount = 1f),
            touchAimClickLock = TouchAimClickLockSettings(enabled = true, payload = "RT:1.0")
        )
        val manual = control.captureManualTouchAimProfile(ID, "Lock", 1)!!
        assertEquals(7, manual.schemaVersion)
        assertEquals(1, touchAim().captureManualTouchAimProfile(ID, "Plain", 1)!!.schemaVersion)
        assertEquals(5, touchAim().copy(touchMediumPayload = "LT:1.0(U100)")
            .captureManualTouchAimProfile(ID, "Release", 1)!!.schemaVersion)
        assertNotNull(manual.copy(schemaVersion = 6).validationError())
        assertNotNull(manual.copy(schemaVersion = 5).validationError())
        val target = touchAim()
        assertTrue(manual.applyTo(target))
        assertEquals(control.touchGrowth, target.touchGrowth)
        assertEquals(control.touchMediumOptions, target.touchMediumOptions)
        assertEquals(control.touchAimClickLock, target.touchAimClickLock)

        val stored = json.encodeToString(TouchAimManualProfile.serializer(), manual)
        for (version in listOf(5, 6)) {
            val raw = JsonObject(json.parseToJsonElement(stored).jsonObject + ("schemaVersion" to JsonPrimitive(version)))
            assertTrue(runCatching {
                requirePayloadFeatureSchema(raw, "manual TouchAim profile", TouchAimManualProfile.CURRENT_SCHEMA_VERSION,
                    TouchAimManualProfile.PAYLOAD_MODIFIERS_SCHEMA_VERSION, stageTuning = true,
                    contactOptionsVersion = TouchAimManualProfile.CONTACT_OPTIONS_SCHEMA_VERSION,
                    unsupportedVersions = setOf(TouchAimManualProfile.RESERVED_WIZARD_SCHEMA_VERSION))
            }.isFailure)
        }
    }

    private fun profile(control: Control? = null) = ControllerProfile(homePageId = "base",
        pages = listOf(ControllerPage("base", "Base", listOfNotNull(control))))
    private fun touchAim() = Control("control", ControlType.TOUCH_AIM, 0f, 0f, 200f, 200f, "TOUCH_AIM")
    private companion object { const val ID = "00000000-0000-0000-0000-000000000001" }
}
