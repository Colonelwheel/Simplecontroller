package com.example.simplecontroller.ui

import com.example.simplecontroller.model.Control
import com.example.simplecontroller.model.ControlType
import com.example.simplecontroller.model.TouchAimClickLockSettings
import com.example.simplecontroller.ui.TouchContactLevel.AIM_ONLY
import com.example.simplecontroller.ui.TouchContactLevel.HIGH
import com.example.simplecontroller.ui.TouchContactLevel.LOW
import com.example.simplecontroller.ui.TouchContactLevel.MEDIUM
import org.junit.Assert.assertEquals
import org.junit.Test

/** Aim sensitivity while click lock is on replaces every stage's sensitivity, and only then. */
class TouchAimClickLockSensitivityTest {
    private fun control(lockedSensitivity: Float?) =
        Control("control", ControlType.TOUCH_AIM, 0f, 0f, 200f, 200f, "TOUCH_AIM").apply {
            sensitivity = 0.03f
            touchAimAimOnlySensitivity = 0.02f
            touchMediumSensitivity = 0.01f
            // Low and High are blank, so they use the main sensitivity.
            touchAimClickLock = TouchAimClickLockSettings(enabled = true, lockedSensitivity = lockedSensitivity)
        }

    @Test fun unlocked_usesTheNormalStageSensitivities() {
        val control = control(lockedSensitivity = 0.017f)
        assertEquals(0.02f, control.touchAimActiveSensitivity(AIM_ONLY, clickLocked = false))
        assertEquals(0.03f, control.touchAimActiveSensitivity(LOW, clickLocked = false))
        assertEquals(0.01f, control.touchAimActiveSensitivity(MEDIUM, clickLocked = false))
        assertEquals(0.03f, control.touchAimActiveSensitivity(HIGH, clickLocked = false))
    }

    @Test fun locked_usesTheLockedSensitivityAtEveryStage() {
        val control = control(lockedSensitivity = 0.017f)
        TouchContactLevel.entries.forEach { level ->
            assertEquals(0.017f, control.touchAimActiveSensitivity(level, clickLocked = true))
        }
    }

    @Test fun blankLockedSensitivity_keepsTheNormalOnesWhileLocked() {
        val control = control(lockedSensitivity = null)
        assertEquals(0.02f, control.touchAimActiveSensitivity(AIM_ONLY, clickLocked = true))
        assertEquals(0.03f, control.touchAimActiveSensitivity(LOW, clickLocked = true))
        assertEquals(0.01f, control.touchAimActiveSensitivity(MEDIUM, clickLocked = true))
        assertEquals(0.03f, control.touchAimActiveSensitivity(HIGH, clickLocked = true))
    }

    @Test fun zeroIsAValidLockedSensitivity() {
        assertEquals(0f, control(lockedSensitivity = 0f).touchAimActiveSensitivity(MEDIUM, clickLocked = true))
    }
}
