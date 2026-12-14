package com.example.simplecontroller.model

import com.example.simplecontroller.io.decodeControllerProfile
import com.example.simplecontroller.io.encodeControllerProfile
import com.example.simplecontroller.io.validateControllerProfileForSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonPlusProfileTest {
    private val plus = ButtonPlusSettings(
        enabled = true, mode = ButtonPlusMode.EIGHT_WAY, middlePercent = 15f,
        upPayload = "LS:U60", rightPayload = "LS:R60(D100)", downLeftPayload = "LS:BL60",
        doubleTapRunLatch = true
    )

    @Test
    fun profilesWithoutButtonPlus_keepTheirOlderFormat() {
        assertEquals(CONTROLLER_PROFILE_FORMAT_VERSION, profile(button()).requiredFormatVersion())
        val contact = button().copy(touchAimClickLock = TouchAimClickLockSettings(enabled = true))
        assertEquals(19, profile(contact).requiredFormatVersion())
    }

    @Test
    fun buttonPlus_roundTripsInFormat20EvenWhenTurnedOff() {
        listOf(plus, plus.copy(enabled = false)).forEach { settings ->
            val encoded = encodeControllerProfile(profile(button().copy(buttonPlus = settings)))
            assertTrue(Regex("\"formatVersion\"\\s*:\\s*20").containsMatchIn(encoded))
            val decoded = decodeControllerProfile(encoded, "test")
            assertEquals(settings, decoded.profile.pages.single().controls.single().buttonPlus)
            assertTrue(decoded.warnings.isEmpty())
        }
    }

    @Test
    fun buttonPlusInAnOlderFormatAndTheWizardFormat_areRejected() {
        val encoded = encodeControllerProfile(profile(button().copy(buttonPlus = plus)))
        listOf(17, 18, 19, MAX_SUPPORTED_CONTROLLER_PROFILE_FORMAT_VERSION + 1).forEach { version ->
            val changed = encoded.replace(Regex("(\"formatVersion\"\\s*:\\s*)20"), "$1$version")
            assertThrows(IllegalArgumentException::class.java) { decodeControllerProfile(changed, "test") }
        }
    }

    @Test
    fun conflicts_areExplained() {
        val good = button().copy(buttonPlus = plus)
        assertNull(good.buttonPlusError())
        assertNull(good.copy(buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.GAME_MOUSE).buttonPlusError())
        assertNull(good.copy(buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.RIGHT_STICK).buttonPlusError())
        assertNull(good.copy(holdToggle = true).buttonPlusError())

        assertNotNull(good.copy(macroModeEnabled = true).buttonPlusError())
        assertNotNull(good.copy(autoTapEnabled = true).buttonPlusError())
        assertNotNull(good.copy(buttonDirectional = ButtonDirectionalSettings(enabled = true)).buttonPlusError())
        assertNotNull(good.copy(buttonPlus = plus.copy(rightPayload = "RELEASE_ALL")).buttonPlusError())
        assertNotNull(good.copy(buttonPlus = plus.copy(middlePercent = 95f)).buttonPlusError())
        assertNotNull(good.copy(buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.LEFT_STICK).buttonPlusError())
        // The run latch alone uses the left stick, even when every section is something else.
        val runOnly = good.copy(buttonPlus = ButtonPlusSettings(enabled = true, doubleTapRunLatch = true),
            buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.LEFT_STICK)
        assertNotNull(runOnly.buttonPlusError())
        // An unused diagonal doesn't count in 4-way mode.
        assertNull(good.copy(buttonPlus = ButtonPlusSettings(enabled = true, upLeftPayload = "LS:UL60"),
            buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.LEFT_STICK).buttonPlusError())
    }

    @Test
    fun conflictingImport_turnsButtonPlusOffAndKeepsItsValues() {
        val conflicting = button().copy(buttonPlus = plus, autoTapEnabled = true)
        assertNotNull(validateControllerProfileForSave(profile(conflicting)))
        val decoded = decodeControllerProfile(encodeUnchecked(conflicting), "test")
        val loaded = decoded.profile.pages.single().controls.single()
        assertFalse(loaded.buttonPlus.enabled)
        assertEquals(plus.copy(enabled = false), loaded.buttonPlus)
        assertTrue(decoded.warnings.any { "Button+" in it })
    }

    @Test
    fun pageAction_cannotKeepButtonPlus() {
        val paged = button().copy(buttonPlus = plus, pageAction = PageAction.HOME)
        assertNotNull(validateControllerProfileForSave(profile(paged)))
        val loaded = decodeControllerProfile(encodeUnchecked(paged), "test").profile.pages.single().controls.single()
        assertFalse(loaded.buttonPlus.enabled)
        assertEquals(PageAction.HOME, loaded.pageAction)
    }

    private fun encodeUnchecked(control: Control): String = kotlinx.serialization.json.Json { encodeDefaults = true }
        .encodeToString(ControllerProfile.serializer(), profile(control).copy(formatVersion = 20))

    private fun button() = Control("shoot", ControlType.BUTTON, 0f, 0f, 465f, 271f, "RT:1.0")

    private fun profile(control: Control) = ControllerProfile(
        homePageId = "home", pages = listOf(ControllerPage("home", "Base", listOf(control)))
    )
}
