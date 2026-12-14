package com.example.simplecontroller.model

import com.example.simplecontroller.io.decodeControllerProfile
import com.example.simplecontroller.io.encodeControllerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraFollowGameMouseProfileTest {
    @Test
    fun rightStickFollow_keepsTheOlderFormat() {
        // 155% strength alone needs the Camera Follow format; Game Mouse turning is what needs 21.
        assertEquals(CAMERA_FOLLOW_CONTROLLER_PROFILE_FORMAT_VERSION, profile(cam()).requiredFormatVersion())
        val plus = cam().copy(buttonPlus = ButtonPlusSettings(enabled = true, upPayload = "LS:U60"))
        assertEquals(BUTTON_PLUS_CONTROLLER_PROFILE_FORMAT_VERSION, profile(plus).requiredFormatVersion())
    }

    @Test
    fun gameMouseFollow_roundTripsInFormat21() {
        val encoded = encodeControllerProfile(profile(cam().copy(cameraFollowGameMouse = true)))
        assertTrue(Regex("\"formatVersion\"\\s*:\\s*21").containsMatchIn(encoded))
        val loaded = decodeControllerProfile(encoded, "test")
        assertTrue(loaded.profile.pages.single().controls.single().cameraFollowGameMouse)
        assertTrue(loaded.warnings.isEmpty())
    }

    @Test
    fun gameMouseFollow_winsOverButtonPlusFormat() {
        val both = cam().copy(cameraFollowGameMouse = true,
            buttonPlus = ButtonPlusSettings(enabled = true, upPayload = "LS:U60"))
        assertEquals(CAMERA_FOLLOW_GAME_MOUSE_CONTROLLER_PROFILE_FORMAT_VERSION, profile(both).requiredFormatVersion())
    }

    @Test
    fun gameMouseFollowInAnOlderFormatTheWizardFormatOrALegacyFile_isRejected() {
        val encoded = encodeControllerProfile(profile(cam().copy(cameraFollowGameMouse = true)))
        listOf(17, 18, 19, 20, MAX_SUPPORTED_CONTROLLER_PROFILE_FORMAT_VERSION + 1).forEach { version ->
            val changed = encoded.replace(Regex("(\"formatVersion\"\\s*:\\s*)21"), "$1$version")
            assertThrows(IllegalArgumentException::class.java) { decodeControllerProfile(changed, "test") }
        }
        val legacy = """[{"id":"cam","type":"BUTTON","payload":"CAMERA_FOLLOW","cameraFollowGameMouse":true}]"""
        assertThrows(IllegalArgumentException::class.java) { decodeControllerProfile(legacy, "test") }
    }

    @Test
    fun anExplicitFalse_isFineInAnOlderFormat() {
        val older = encodeControllerProfile(profile(cam()))
        assertTrue(Regex("\"cameraFollowGameMouse\"\\s*:\\s*false").containsMatchIn(older))
        val loaded = decodeControllerProfile(older, "test").profile.pages.single().controls.single()
        assertFalse(loaded.cameraFollowGameMouse)
    }

    private fun cam() = Control("cam", ControlType.BUTTON, 0f, 0f, 200f, 200f, "CAMERA_FOLLOW",
        cameraFollowStrengthPercent = 155f)

    private fun profile(control: Control) = ControllerProfile(
        homePageId = "home", pages = listOf(ControllerPage("home", "Base", listOf(control)))
    )
}
