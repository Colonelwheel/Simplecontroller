package com.example.simplecontroller.io

import com.example.simplecontroller.model.ButtonPlusSettings
import com.example.simplecontroller.model.Control
import com.example.simplecontroller.model.ControlType
import com.example.simplecontroller.model.ControllerPage
import com.example.simplecontroller.model.ControllerProfile
import com.example.simplecontroller.model.PageAction
import com.example.simplecontroller.model.capturePageGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UnsavedProfileDraftsTest {
    @Test
    fun saveBox_startsWithTheOpenProfileName() {
        assertEquals("bf6", suggestedProfileSaveName("bf6"))
        assertEquals("Fortnite", suggestedProfileSaveName("  Fortnite "))
    }

    @Test
    fun saveBox_startsEmptyForANewOrNamelessProfile() {
        assertEquals("", suggestedProfileSaveName(null))
        assertEquals("", suggestedProfileSaveName("   "))
        assertEquals("", suggestedProfileSaveName("untitled"))
        assertEquals("", suggestedProfileSaveName("Untitled"))
    }

    @Test
    fun savingOverTheOpenProfile_isTheOrdinarySave() {
        val saved = listOf("bf6", "fortnite")
        assertFalse(profileSaveReplacesAnotherProfile("bf6", "bf6", saved))
        assertFalse(profileSaveReplacesAnotherProfile("BF6 ", "bf6", saved))
    }

    @Test
    fun saveAsANewName_replacesNothing() {
        assertFalse(profileSaveReplacesAnotherProfile("fortnite", "bf6", listOf("bf6")))
        assertFalse(profileSaveReplacesAnotherProfile("", "bf6", listOf("bf6")))
    }

    @Test
    fun saveAsAnotherExistingName_asksFirst() {
        val saved = listOf("bf6", "fortnite")
        assertTrue(profileSaveReplacesAnotherProfile("fortnite", "bf6", saved))
        assertTrue(profileSaveReplacesAnotherProfile("Fortnite", "bf6", saved))
        // An unreadable open profile is passed as no active name, so even its own name asks first.
        assertTrue(profileSaveReplacesAnotherProfile("bf6", null, saved))
    }

    @Test
    fun startup_restoresUnsavedChangesAndComparesThemWithTheSavedFile() {
        val saved = profile("saved")
        val draft = profile("draft")
        val choice = chooseStartupProfile(loaded(saved), loadResult(draft))

        assertSame(draft, choice.profile)
        assertTrue(choice.restoredDraft)
        assertSame(saved, choice.savedProfile)
        assertFalse(choice.blockDraftWrites)
    }

    @Test
    fun startup_withoutADraftOpensTheSavedFile() {
        val saved = profile("saved")
        val choice = chooseStartupProfile(loaded(saved), null)

        assertSame(saved, choice.profile)
        assertFalse(choice.restoredDraft)
        assertSame(saved, choice.savedProfile)
        assertFalse(choice.blockDraftWrites)
    }

    @Test
    fun startup_forAMissingProfileBuildsTheFallbackAndMayStillKeepDrafts() {
        val choice = chooseStartupProfile(StoredControllerProfileResult.NotFound, null)

        assertNull(choice.profile)
        assertFalse(choice.restoredDraft)
        assertNull(choice.savedProfile)
        assertFalse(choice.blockDraftWrites)
    }

    @Test
    fun startup_forAnUnreadableProfileWritesNoDraftOfTheBlankFallback() {
        val error = StoredControllerProfileResult.Error("unreadable", IllegalArgumentException())
        val choice = chooseStartupProfile(error, null)

        assertNull(choice.profile)
        assertNull(choice.savedProfile)
        assertTrue(choice.blockDraftWrites)
    }

    @Test
    fun startup_withAnUnreadableProfileStillRestoresItsDraft() {
        val draft = profile("draft")
        val error = StoredControllerProfileResult.Error("unreadable", IllegalArgumentException())
        val choice = chooseStartupProfile(error, loadResult(draft))

        assertSame(draft, choice.profile)
        assertTrue(choice.restoredDraft)
        assertNull(choice.savedProfile)
        assertFalse(choice.blockDraftWrites)
    }

    /**
     * The unsaved-changes check compares encodings. A profile read back from its saved file must
     * encode exactly as it did when saved, or every load would look like an unsaved change.
     */
    @Test
    fun savedEncoding_isStableThroughAFileRoundTrip() {
        val original = richProfile()
        val encoded = encodeControllerProfile(original)
        val reloaded = decodeControllerProfile(encoded, "round-trip").profile

        // Saving stamps the required format number (20 here, for Button+); everything else matches.
        assertEquals(original.homePageId, reloaded.homePageId)
        assertEquals(original.pages, reloaded.pages)
        assertEquals(encoded, encodeControllerProfile(reloaded))
        assertEquals(encoded, encodeControllerProfile(decodeControllerProfile(encoded, "again").profile))
    }

    @Test
    fun anyEdit_changesTheEncoding() {
        val original = richProfile()
        val baseline = encodeControllerProfile(original)
        val moved = original.copy(pages = original.pages.map { page ->
            if (page.id != "base") page else page.copy(controls = page.controls.map {
                if (it.id == "shoot") it.copy(x = it.x + 1f) else it
            })
        })
        val retargeted = original.copy(pages = original.pages.map { page ->
            page.copy(controls = page.controls.map {
                if (it.id == "shoot") it.copy(payload = "LT:1.0") else it
            })
        })

        assertNotEquals(baseline, encodeControllerProfile(moved))
        assertNotEquals(baseline, encodeControllerProfile(retargeted))
        assertEquals(baseline, encodeControllerProfile(original.copy()))
    }

    private fun profile(id: String): ControllerProfile = ControllerProfile(
        homePageId = id,
        pages = listOf(ControllerPage(id, "Base", listOf(Control(id, ControlType.BUTTON, 0f, 0f, 100f, 100f, "A"))))
    )

    private fun loaded(profile: ControllerProfile) =
        StoredControllerProfileResult.Loaded(loadResult(profile))

    private fun loadResult(profile: ControllerProfile) =
        ControllerProfileLoadResult(profile, warnings = emptyList(), migratedFromSinglePage = false)

    private fun richProfile(): ControllerProfile {
        val shoot = Control("shoot", ControlType.BUTTON, 120f, 340f, 465f, 271f, "RT:1.0").copy(
            name = "Shoot",
            buttonPlus = ButtonPlusSettings(
                enabled = true,
                upPayload = "LS:U60",
                rightPayload = "LS:R60",
                downPayload = "LS:D60",
                leftPayload = "LS:L60",
                doubleTapRunLatch = true
            )
        )
        val stick = Control("move", ControlType.STICK, 40f, 900f, 300f, 300f, "STICK_L").copy(
            sensitivity = 0.75f,
            autoCenter = false
        )
        val toAlt = Control("to-alt", ControlType.BUTTON, 800f, 60f, 120f, 120f, "unused").copy(
            pageAction = PageAction.GO_TO,
            pageTargetId = "alt"
        )
        val baseControls = listOf(shoot, stick, toAlt)
        val base = ControllerPage("base", "Base", baseControls).copy(
            portraitGeometry = capturePageGeometry(baseControls, 1080f, 2200f),
            landscapeGeometry = capturePageGeometry(
                baseControls.map { it.copy(x = it.y, y = it.x) },
                2200f,
                1080f
            )
        )
        val back = Control("to-base", ControlType.BUTTON, 10f, 10f, 120f, 120f, "unused").copy(
            pageAction = PageAction.HOME
        )
        val alt = ControllerPage("alt", "Alternate", listOf(back))
        return ControllerProfile(homePageId = base.id, pages = listOf(base, alt))
    }
}
