package com.example.simplecontroller.io

import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.children
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import com.example.simplecontroller.model.Control
import com.example.simplecontroller.model.ControllerProfile
import com.example.simplecontroller.model.ControlType
import com.example.simplecontroller.ui.ControlView

/**
 * Manages control layouts including saving, loading, and creation.
 *
 * This class encapsulates all layout-related functionality that was previously
 * in MainActivity, including:
 * - Saving/loading layouts to/from storage
 * - Creating default layouts
 * - Managing layout dialogs
 * - Creating controls from models
 */
class LayoutManager(
    private val context: Context,
    private val canvas: FrameLayout,
    private val controls: MutableList<Control>,
    private val controlCreator: (Control) -> ControlView
) {
    // Interface for layout operations callbacks
    interface LayoutCallback {
        fun onLayoutLoaded(layoutName: String)
        fun onLayoutSaved(layoutName: String)
        fun clearControlViews()
        fun activeLayoutName(): String? = null
        fun controllerProfileForSave(): ControllerProfile? = null
        fun onControllerProfileLoaded(
            layoutName: String,
            result: ControllerProfileLoadResult
        ): Boolean = false
        fun onNewControllerProfileRequested(): Boolean = false
        /** True when the open profile differs from its saved version. */
        fun hasUnsavedChanges(): Boolean = false
        /** Ask Save / Discard / Cancel first when the open profile has unsaved changes. */
        fun runAfterUnsavedChangesHandled(action: () -> Unit) = action()
        /** The open profile's saved file was renamed; its unsaved changes stay unsaved. */
        fun onActiveProfileRenamed(newName: String) = onLayoutSaved(newName)
        /** True while a blank fallback stands in for a saved profile this app version can't read. */
        fun openProfileIsUnreadable(): Boolean = false
        fun onExternalProfileImportRequested(): Boolean = false
        fun onExternalProfileExportRequested(
            profileName: String,
            profile: ControllerProfile
        ): Boolean = false
        fun onAllProfilesExportRequested(): Boolean = false
    }

    // Callback handler
    private var callback: LayoutCallback? = null

    /**
     * Set the callback for layout operations
     */
    fun setCallback(callback: LayoutCallback) {
        this.callback = callback
    }

    /**
     * Creates and returns a control view for the given control model
     */
    fun createControlView(control: Control): ControlView {
        return controlCreator(control).apply { tag = "control" }
    }

    /**
     * Create control views for all controls in the list
     */
    fun spawnControlViews(include: (Control) -> Boolean = { true }) {
        controls.filter(include).forEach { control ->
            canvas.addView(controlCreator(control).apply { tag = "control" })
        }
    }


    /**
     * Update the controls list
     */
    fun updateControls(newControls: MutableList<Control>) {
        controls.clear()
        controls.addAll(newControls)
    }


    /**
     * Create a new control of the specified type
     */
    fun createControl(type: ControlType, touchAimGameMouse: Boolean = false) {
        val w = when (type) {
            ControlType.BUTTON -> 140f
            ControlType.TOUCH_AIM -> 500f
            else -> 220f
        }
        val h = if (type == ControlType.TOUCH_AIM) 320f else w
        val id = "${type.name.lowercase()}_${System.currentTimeMillis()}"

        // Calculate center position
        val cw = (canvas.width.takeIf { it > 0 } ?: canvas.measuredWidth).coerceAtLeast(1)
        val ch = (canvas.height.takeIf { it > 0 } ?: canvas.measuredHeight).coerceAtLeast(1)
        val x0 = ((cw - w) / 2f).coerceAtLeast(80f)
        val y0 = ((ch - h) / 2f).coerceAtLeast(80f)

        // Create control model with default payload
        val payload = when(type) {
            ControlType.BUTTON -> "X360"
            ControlType.STICK -> "STICK"
            ControlType.CURVED_STICK -> "STICK"
            ControlType.RADIAL_CURVED_STICK -> "STICK"
            ControlType.TOUCHPAD -> "TOUCHPAD"
            ControlType.TOUCH_AIM -> "TOUCH_AIM"
            ControlType.RECENTER -> "RECENTER"
        }

        // Create control model
        val c = Control(
            id = id, type = type,
            x = x0, y = y0, w = w, h = h,
            payload = payload,
            touchAimGameMouse = type == ControlType.TOUCH_AIM && touchAimGameMouse,
            name = if (type == ControlType.TOUCH_AIM && touchAimGameMouse) {
                "Touch Aim (Game Mouse)"
            } else ""
        )
        controls.add(c)

        // Create and add view
        val view = createControlView(c)   // already sets tag = "control"
        canvas.addView(view)

        // Show properties dialog
        view.post { view.showProps() }
    }

    /**
     * Show the save layout dialog
     */
    fun showSaveDialog() {
        // An unreadable saved profile (for example one from a newer app version) is never offered
        // as the save name, and writing over it asks first like any other existing profile.
        val activeName = callback?.activeLayoutName()
            ?.takeUnless { callback?.openProfileIsUnreadable() == true }
        val suggested = suggestedProfileSaveName(activeName)
        val input = EditText(context).apply {
            hint = "profile name"
            setSingleLine()
            setText(suggested)
            selectAll()
        }
        AlertDialog.Builder(context)
            .setTitle("Save profile")
            .setMessage(
                if (suggested.isEmpty()) {
                    "Name this profile."
                } else {
                    "Tap Save to save over \"$suggested\". To keep \"$suggested\" as it is, " +
                        "type a new name: your changes are saved as a new profile instead."
                }
            )
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                if (profileSaveReplacesAnotherProfile(name, activeName, listLayouts(context))) {
                    confirmReplaceProfile(name) { saveWorkingProfileAs(name) }
                } else {
                    saveWorkingProfileAs(name)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun saveWorkingProfileAs(name: String) {
        val result = callback?.controllerProfileForSave()?.let {
            saveControllerProfile(context, name, it)
        } ?: saveControls(context, name, controls)
        if (result.isSuccess) {
            toast("Saved as \"$name\"")
            callback?.onLayoutSaved(name)
        } else {
            toast("Failed to save \"$name\"")
        }
    }

    /**
     * Rename and Duplicate never write over the open profile's saved file from another profile;
     * like Delete, that needs another profile loaded first.
     */
    private fun replacesOpenProfile(targetName: String, sourceName: String): Boolean {
        val active = callback?.activeLayoutName() ?: return false
        return targetName.equals(active, ignoreCase = true) &&
            !sourceName.equals(active, ignoreCase = true)
    }

    /** Writing to an existing name other than the open profile replaces that profile: ask first. */
    private fun confirmReplaceProfile(name: String, onReplace: () -> Unit) {
        AlertDialog.Builder(context)
            .setTitle("Replace \"$name\"?")
            .setMessage(
                "A saved profile named \"$name\" already exists. Replacing it can't be undone."
            )
            .setPositiveButton("Replace") { _, _ -> onReplace() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Show the load layout dialog
     */
    fun showLoadDialog() {
        val savedNames = listLayouts(context)
        
        // Keep destructive profile management reachable with one tap instead of a long press.
        val displayNames = mutableListOf("New Layout", "Delete multiple profiles…")
        displayNames.addAll(savedNames)

        val dialog = AlertDialog.Builder(context)
            .setTitle("Load layout")
            .setItems(displayNames.toTypedArray()) { _, i ->
                if (i == 0) {
                    // "New Layout" option - create blank layout
                    callback?.runAfterUnsavedChangesHandled {
                        if (callback?.onNewControllerProfileRequested() != true) createNewLayout()
                    } ?: createNewLayout()
                } else if (i == 1) {
                    showBulkDeleteDialog {
                        showLoadDialog()
                    }
                } else {
                    // Regular saved layout. Leaving unsaved changes asks Save / Discard / Cancel.
                    val sel = savedNames[i - 2]
                    callback?.runAfterUnsavedChangesHandled { loadSavedLayout(sel) } ?: loadSavedLayout(sel)
                }
            }
            .setNeutralButton("Import profile file") { _, _ ->
                if (callback?.onExternalProfileImportRequested() != true) {
                    toast("Profile-file import is unavailable")
                }
            }
            .setPositiveButton("Export all profiles") { _, _ ->
                if (callback?.onAllProfilesExportRequested() != true) {
                    toast("All-profile export is unavailable")
                }
            }
            .create()

        // Keep the existing single-profile context menu for saved profiles only.
        dialog.setOnShowListener {
            val listView = dialog.listView
            listView?.setOnItemLongClickListener { _, _, position, _ ->
                if (position > 1) {
                    val layoutName = savedNames[position - 2]
                    showLayoutContextMenu(layoutName) {
                        // Refresh the dialog with updated names
                        dialog.dismiss()
                        showLoadDialog()
                    }
                    true
                } else {
                    false // Don't handle long press on "New Layout"
                }
            }
        }

        dialog.show()
    }

    private fun loadSavedLayout(sel: String) {
        when (val stored = readControllerProfile(context, sel)) {
            is StoredControllerProfileResult.Loaded -> {
                val result = stored.result
                if (callback?.onControllerProfileLoaded(sel, result) == true) {
                    toast("Loaded \"$sel\"")
                } else {
                    val profile = result.profile
                    val loadedControls = profile.pages
                        .firstOrNull { it.id == profile.homePageId }?.controls
                        ?: profile.pages.firstOrNull()?.controls.orEmpty()
                    callback?.clearControlViews()
                    controls.clear()
                    controls.addAll(loadedControls)
                    spawnControlViews()
                    callback?.onLayoutLoaded(sel)
                    toast("Loaded \"$sel\"")
                }
            }
            StoredControllerProfileResult.NotFound -> toast("\"$sel\" no longer exists")
            is StoredControllerProfileResult.Error ->
                toast("Failed to load \"$sel\"; its file was not changed")
        }
    }

    private fun showBulkDeleteDialog(onComplete: () -> Unit) {
        val activeName = callback?.activeLayoutName()
        val candidates = controllerProfileDeleteCandidates(listLayouts(context), activeName)
        if (candidates.isEmpty()) {
            toast(
                if (activeName.isNullOrBlank()) {
                    "There are no saved profiles to delete"
                } else {
                    "There are no profiles to delete; the active profile is protected"
                }
            )
            onComplete()
            return
        }

        val selected = BooleanArray(candidates.size)
        lateinit var selectionDialog: AlertDialog
        selectionDialog = AlertDialog.Builder(context)
            .setTitle(
                if (activeName.isNullOrBlank()) {
                    "Select profiles to delete"
                } else {
                    "Select profiles to delete\nActive profile is protected"
                }
            )
            .setMultiChoiceItems(candidates.toTypedArray(), selected) { _, which, checked ->
                selected[which] = checked
                selectionDialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.text =
                    if (selected.all { it }) "Clear all" else "Select all"
            }
            .setPositiveButton("Delete selected", null)
            .setNeutralButton("Select all", null)
            .setNegativeButton("Cancel") { _, _ -> onComplete() }
            .create()

        selectionDialog.setOnCancelListener { onComplete() }

        selectionDialog.setOnShowListener {
            selectionDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val checkAll = selected.any { !it }
                selected.indices.forEach { index ->
                    selected[index] = checkAll
                    selectionDialog.listView.setItemChecked(index, checkAll)
                }
                selectionDialog.getButton(AlertDialog.BUTTON_NEUTRAL).text =
                    if (checkAll) "Clear all" else "Select all"
            }
            selectionDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val selectedNames = candidates.filterIndexed { index, _ -> selected[index] }
                if (selectedNames.isEmpty()) {
                    toast("Select at least one profile")
                } else {
                    confirmBulkDelete(selectionDialog, selectedNames, onComplete)
                }
            }
        }
        selectionDialog.show()
    }

    private fun confirmBulkDelete(
        selectionDialog: AlertDialog,
        selectedNames: List<String>,
        onComplete: () -> Unit
    ) {
        val profileWord = if (selectedNames.size == 1) "profile" else "profiles"
        AlertDialog.Builder(context)
            .setTitle("Delete ${selectedNames.size} $profileWord?")
            .setMessage(
                "Only these profiles will be permanently deleted:\n\n" +
                    selectedNames.joinToString("\n")
            )
            .setPositiveButton("Delete ${selectedNames.size}") { _, _ ->
                val result = deleteSelectedControllerProfiles(
                    selectedNames = selectedNames,
                    activeName = callback?.activeLayoutName(),
                    deleteOne = { deleteControllerProfile(context, it) }
                )
                selectionDialog.dismiss()
                val message = when {
                    result.failedNames.isEmpty() && result.protectedNames.isEmpty() ->
                        "Deleted ${result.deletedNames.size} " +
                            if (result.deletedNames.size == 1) "profile" else "profiles"
                    result.deletedNames.isEmpty() ->
                        "No profiles were deleted; ${result.failedNames.size} failed and " +
                            "${result.protectedNames.size} were protected"
                    else ->
                        "Deleted ${result.deletedNames.size}; ${result.failedNames.size} failed and " +
                            "${result.protectedNames.size} were protected"
                }
                toast(message)
                onComplete()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Create a default layout if none exists
     */
    fun defaultLayout(): List<Control> = listOf(
        Control(
            id = "btnA", type = ControlType.BUTTON,
            x = 300f, y = 900f, w = 140f, h = 140f,
            payload = "BUTTON_A_PRESSED"
        ),
        Control(
            id = "stickL", type = ControlType.STICK,
            x = 80f, y = 600f, w = 220f, h = 220f,
            payload = "STICK_L"
        )
    )

    /**
     * Add a new control from an existing model
     * Used when duplicating controls
     */
    fun createControlFrom(src: Control) {
        controls.add(src)
        canvas.addView(controlCreator(src).apply { tag = "control" })
    }

    /**
     * Remove a control
     */
    fun removeControl(c: Control) {
        controls.remove(c)
    }

    /**
     * Create a new blank layout
     */
    private fun createNewLayout() {
        // Clear existing controls and views
        callback?.clearControlViews()
        controls.clear()
        
        // Notify callback with a generic new layout name
        callback?.onLayoutLoaded("untitled")
        toast("New blank layout created")
    }

    /**
     * Show context menu for layout management
     */
    private fun showLayoutContextMenu(layoutName: String, onComplete: () -> Unit) {
        val options = arrayOf("Rename", "Duplicate", "Export to file", "Delete")
        
        AlertDialog.Builder(context)
            .setTitle("Manage \"$layoutName\"")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> renameLayout(layoutName, onComplete)
                    1 -> duplicateLayout(layoutName, onComplete)
                    2 -> exportLayout(layoutName)
                    3 -> deleteLayout(layoutName, onComplete)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Export, Duplicate and Rename copy the saved file, never the open profile's unsaved changes. */
    private fun savedProfile(layoutName: String): ControllerProfile? =
        (readControllerProfile(context, layoutName) as? StoredControllerProfileResult.Loaded)
            ?.result?.profile

    private fun noteSavedVersionUsed(layoutName: String, action: String) {
        val isActive = callback?.activeLayoutName()?.equals(layoutName, ignoreCase = true) == true
        if (isActive && callback?.hasUnsavedChanges() == true) {
            Toast.makeText(
                context,
                "$action the saved version of \"$layoutName\". Your unsaved changes aren't included; Save first to include them.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun exportLayout(layoutName: String) {
        val profile = savedProfile(layoutName)
        if (profile == null) {
            toast("Could not read \"$layoutName\"; its file was not changed")
            return
        }
        noteSavedVersionUsed(layoutName, "Exporting")
        if (callback?.onExternalProfileExportRequested(layoutName, profile) != true) {
            toast("Profile-file export is unavailable")
        }
    }

    /**
     * Rename a layout
     */
    private fun renameLayout(oldName: String, onComplete: () -> Unit) {
        val input = EditText(context).apply { 
            setText(oldName)
            hint = "new layout name" 
        }
        
        AlertDialog.Builder(context)
            .setTitle("Rename layout")
            .setView(input)
            .setPositiveButton("Rename") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty() && !newName.equals(oldName, ignoreCase = true)) {
                    val rename = {
                        val isActive = callback?.activeLayoutName()
                            ?.equals(oldName, ignoreCase = true) == true
                        // The saved file moves to the new name. The open profile's unsaved
                        // changes stay unsaved and follow it under the new name.
                        savedProfile(oldName)?.let {
                            if (saveControllerProfile(context, newName, it).isSuccess) {
                                // Delete old file only after the replacement is safely written.
                                if (deleteControllerProfile(context, oldName)) {
                                    if (isActive) callback?.onActiveProfileRenamed(newName)
                                    toast("Renamed \"$oldName\" to \"$newName\"")
                                    onComplete()
                                } else toast("Saved \"$newName\", but could not delete \"$oldName\"")
                            } else toast("Failed to rename layout")
                        } ?: toast("Failed to rename layout")
                    }
                    if (replacesOpenProfile(newName, oldName)) {
                        toast("\"$newName\" is open. Load another profile before replacing it.")
                    } else if (profileSaveReplacesAnotherProfile(newName, oldName, listLayouts(context))) {
                        confirmReplaceProfile(newName) { rename() }
                    } else {
                        rename()
                    }
                } else if (newName.equals(oldName, ignoreCase = true)) {
                    onComplete() // No change needed
                } else {
                    toast("Invalid name")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Duplicate a layout
     */
    private fun duplicateLayout(layoutName: String, onComplete: () -> Unit) {
        val input = EditText(context).apply { 
            setText("${layoutName}_copy")
            hint = "duplicate name" 
        }
        
        AlertDialog.Builder(context)
            .setTitle("Duplicate layout")
            .setView(input)
            .setPositiveButton("Duplicate") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    val duplicate = {
                        savedProfile(layoutName)?.let {
                            if (saveControllerProfile(context, newName, it).isSuccess) {
                                noteSavedVersionUsed(layoutName, "Duplicated")
                                toast("Duplicated \"$layoutName\" as \"$newName\"")
                                onComplete()
                            } else toast("Failed to duplicate layout")
                        } ?: toast("Failed to duplicate layout")
                    }
                    if (replacesOpenProfile(newName, layoutName)) {
                        toast("\"$newName\" is open. Load another profile before replacing it.")
                    } else if (profileSaveReplacesAnotherProfile(newName, layoutName, listLayouts(context))) {
                        confirmReplaceProfile(newName) { duplicate() }
                    } else {
                        duplicate()
                    }
                } else {
                    toast("Invalid name")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Delete a layout
     */
    private fun deleteLayout(layoutName: String, onComplete: () -> Unit) {
        if (callback?.activeLayoutName()?.equals(layoutName, ignoreCase = true) == true) {
            toast("Load or save another profile before deleting the active one")
            return
        }
        AlertDialog.Builder(context)
            .setTitle("Delete layout")
            .setMessage("Are you sure you want to delete \"$layoutName\"? This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                if (deleteControllerProfile(context, layoutName)) {
                    toast("Deleted \"$layoutName\"")
                    onComplete()
                } else {
                    toast("Failed to delete layout")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Show a toast message
     */
    private fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
}
