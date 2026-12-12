package com.example.simplecontroller.io

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.example.simplecontroller.model.ControllerProfile
import java.io.File
import java.io.FileNotFoundException
import java.nio.charset.StandardCharsets
import java.util.Locale

/*
 * Unsaved changes live in their own file, never in the saved profile.
 *
 * Leaving the app writes the open profile's working state to unsaved_layout_<name>.json so nothing
 * is lost if Android closes the app. The saved layout_<name>.json changes only through an explicit
 * Save (or Rename, Import and the other named profile operations). The draft prefix never matches
 * listLayouts or any reusable-library store, so drafts are not listed, exported or bulk-deleted.
 */

private const val TAG = "UnsavedProfileDrafts"
private const val DRAFT_PREFIX = "unsaved_layout_"
private const val DRAFT_EXT = ".json"

/** The name a new blank profile has until it is saved; it is never offered as a save name. */
const val UNTITLED_PROFILE_NAME = "untitled"

private fun draftFileFor(ctx: Context, name: String): File =
    ctx.getFileStreamPath("$DRAFT_PREFIX${name.lowercase(Locale.ROOT)}$DRAFT_EXT")

/** Write the open profile's unsaved working state. [encodedProfile] is encodeControllerProfile output. */
fun saveUnsavedProfileDraft(ctx: Context, name: String, encodedProfile: String): Result<Unit> =
    runCatching {
        val atomic = AtomicFile(draftFileFor(ctx, name))
        val stream = atomic.startWrite()
        try {
            stream.write(encodedProfile.toByteArray(StandardCharsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Throwable) {
            atomic.failWrite(stream)
            throw error
        }
        Unit
    }.onFailure { Log.e(TAG, "saving unsaved changes for $name failed", it) }

/** Return the draft for [name], or null when there is none or it cannot be decoded. */
fun readUnsavedProfileDraft(ctx: Context, name: String): ControllerProfileLoadResult? = try {
    val text = AtomicFile(draftFileFor(ctx, name)).openRead()
        .bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    decodeControllerProfile(text, name)
} catch (_: FileNotFoundException) {
    null
} catch (error: Throwable) {
    Log.w(TAG, "unsaved changes for $name could not be read", error)
    null
}

/** Remove the draft for [name]. Returns true when no draft file remains. */
fun deleteUnsavedProfileDraft(ctx: Context, name: String): Boolean = runCatching {
    val base = draftFileFor(ctx, name)
    AtomicFile(base).delete()
    listOf(base, File(base.path + ".bak"), File(base.path + ".new")).none(File::exists)
}.onFailure { Log.e(TAG, "deleting unsaved changes for $name failed", it) }.getOrDefault(false)

/** The Save box starts with the open profile's name, except for a never-saved blank profile. */
fun suggestedProfileSaveName(activeName: String?): String =
    activeName?.trim()?.takeUnless { it.isEmpty() || it.equals(UNTITLED_PROFILE_NAME, ignoreCase = true) }
        .orEmpty()

/**
 * True when writing [targetName] would replace a different saved profile. Saving over the open
 * profile's own name is the ordinary Save and needs no extra question.
 */
fun profileSaveReplacesAnotherProfile(
    targetName: String,
    activeName: String?,
    savedNames: Collection<String>
): Boolean {
    val target = targetName.trim()
    if (target.isEmpty() || target.equals(activeName?.trim(), ignoreCase = true)) return false
    return savedNames.any { it.equals(target, ignoreCase = true) }
}

/** What the app opens at startup, and what counts as already saved. */
data class StartupProfileChoice(
    /** The profile to show; null means build the blank fallback page. */
    val profile: ControllerProfile?,
    /** True when [profile] is restored unsaved work rather than the saved file. */
    val restoredDraft: Boolean,
    /**
     * The saved version to compare against when a draft was restored (null if the profile has
     * never been saved). Without a draft the shown profile itself is the saved state.
     */
    val savedProfile: ControllerProfile?,
    /** True when the saved file is unreadable and there is no draft: write nothing on pause. */
    val blockDraftWrites: Boolean
)

fun chooseStartupProfile(
    stored: StoredControllerProfileResult,
    draft: ControllerProfileLoadResult?
): StartupProfileChoice {
    val saved = (stored as? StoredControllerProfileResult.Loaded)?.result?.profile
    return if (draft != null) {
        StartupProfileChoice(draft.profile, restoredDraft = true, savedProfile = saved, blockDraftWrites = false)
    } else {
        StartupProfileChoice(
            saved,
            restoredDraft = false,
            savedProfile = saved,
            blockDraftWrites = stored is StoredControllerProfileResult.Error
        )
    }
}
