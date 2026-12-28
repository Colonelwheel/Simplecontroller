package com.example.simplecontroller.ui

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.view.setPadding
import com.example.simplecontroller.model.Control
import com.example.simplecontroller.io.detachedControlCopy
import com.example.simplecontroller.model.ControlType
import com.example.simplecontroller.model.ButtonAimMouseProfile
import com.example.simplecontroller.model.ButtonAimPayloadPolicy
import com.example.simplecontroller.model.ButtonDirectionStages
import com.example.simplecontroller.model.ButtonDirectionalSettings
import com.example.simplecontroller.model.ButtonPlusMode
import com.example.simplecontroller.model.ButtonPlusSection
import com.example.simplecontroller.model.ButtonPlusSettings
import com.example.simplecontroller.model.ButtonPlusStick
import com.example.simplecontroller.model.buttonPlusError
import com.example.simplecontroller.model.ButtonAimDpadMode
import com.example.simplecontroller.model.ButtonAimDpadOrigin
import com.example.simplecontroller.model.ButtonAimOutput
import com.example.simplecontroller.model.ButtonAimPayloadTiming
import com.example.simplecontroller.model.ButtonAimStickProfile
import com.example.simplecontroller.model.TouchAimOutput
import com.example.simplecontroller.model.TouchAimMode
import com.example.simplecontroller.model.TouchAimShootBehavior
import com.example.simplecontroller.model.TouchStageAction
import com.example.simplecontroller.model.PageAction
import com.example.simplecontroller.model.pageActionNeedsTarget
import com.example.simplecontroller.model.applyTo
import com.example.simplecontroller.model.ButtonAimProfile
import com.example.simplecontroller.model.StickDirectionalProfile
import com.example.simplecontroller.model.StickDirectionalProfileMode
import com.example.simplecontroller.model.DirectionalCommands
import com.example.simplecontroller.model.DirectionalThresholds
import com.example.simplecontroller.model.ExtendedBoostMode
import com.example.simplecontroller.model.ExtendedBoostSettings
import com.example.simplecontroller.model.TouchAimManualProfile
import com.example.simplecontroller.model.TouchAimClickLockSettings
import com.example.simplecontroller.model.TouchAimGrowthSettings
import com.example.simplecontroller.model.TouchAimStageOptions
import com.example.simplecontroller.model.captureButtonAimProfile
import com.example.simplecontroller.model.captureStickDirectionalProfile
import com.example.simplecontroller.model.captureManualTouchAimProfile
import com.example.simplecontroller.model.isApplicable
import com.example.simplecontroller.io.ButtonAimProfileStore
import com.example.simplecontroller.io.StickDirectionalProfileStore
import com.example.simplecontroller.io.TouchAimManualProfileStore
import com.example.simplecontroller.io.TouchAimCalibrationStore
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.max
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.core.widget.doAfterTextChanged
import com.example.simplecontroller.net.UdpClient
import com.example.simplecontroller.net.isCameraFollowPayload
import com.example.simplecontroller.net.cameraFollowStrengthPercent
import com.example.simplecontroller.MainActivity
import com.example.simplecontroller.R

/**
 * Builds property sheet dialogs for controls.
 *
 * This class encapsulates the dialog creation and property management for all control types.
 * It creates different UI elements based on the control type (Button, Stick, Touchpad) and
 * handles saving the updated properties back to the control model.
 */
class PropertySheetBuilder(
    private val context: Context,
    private val model: Control,
    private val onPropertiesUpdated: () -> Unit
) {
    private val sheetStyle = PropertySheetStyle(context)
    private lateinit var touchAimSections: TouchAimEditorSections

    // UI components that need to be accessible across methods
    private data class UIComponents(
        val nameField: EditText,
        val widthSeek: SeekBar,
        val heightSeek: SeekBar,
        val sensitivityField: EditText?,
        val holdToggle: CheckBox,
        val macroMode: CheckBox,
        val autoTapEnabled: CheckBox,
        val autoTapIntervalMs: EditText,
        val autoCenter: CheckBox,
        val holdDurationField: EditText,
        val swipeActivate: CheckBox,
        val holdLeftWhileTouch: CheckBox,
        val doubleTapClickLock: CheckBox,   // NEW
        val toggleLeftClick: CheckBox,
        val directionalMode: CheckBox,
        val stickPlusMode: CheckBox,
        val directionalContainer: LinearLayout,
        val payloadField: AutoCompleteTextView,
        val excludeFromCameraFollow: CheckBox,
        val cameraFollowStrength: EditText?,
        val cameraFollowGameMouse: CheckBox?,
        val touchAim: TouchAimComponents?,
        val buttonAim: ButtonAimComponents?,
        val buttonDirectional: ButtonDirectionalComponents?,
        val buttonPlus: ButtonPlusComponents?,
        val pageAction: PageActionComponents?,
        val stickProfiles: StickDirectionalProfileComponents?
    )

    private data class TouchAimComponents(
        val mode: Spinner,
        val currentCalibration: TextView,
        val calibrateButton: Button,
        val savedCalibrationsButton: Button,
        val rerunButton: Button,
        val saveManualProfileButton: Button,
        val manageManualProfilesButton: Button,
        val aimOutput: Spinner,
        val useSize: CheckBox,
        val useMajor: CheckBox,
        val useMinor: CheckBox,
        val sizeScale: EditText,
        val smoothing: EditText,
        val lowThreshold: EditText,
        val mediumThreshold: EditText,
        val highThreshold: EditText,
        val hysteresis: EditText,
        val lowPayload: EditText,
        val mediumPayload: EditText,
        val highPayload: EditText,
        val lowAction: Spinner,
        val mediumAction: Spinner,
        val highAction: Spinner,
        val keepLowerHolds: CheckBox,
        val aimOnlyTuning: TouchAimStageTuningComponents,
        val lowTuning: TouchAimStageTuningComponents,
        val mediumTuning: TouchAimStageTuningComponents,
        val highTuning: TouchAimStageTuningComponents,
        val stickFullSpeed: EditText,
        val invertY: CheckBox,
        val useResponseCurve: CheckBox,
        val stickUsesTouchPosition: CheckBox,
        val stickFullDisplacement: EditText,
        val stickDeadzone: EditText,
        val aimPayload: EditText,
        val shootPayload: EditText,
        val keepAimPayload: CheckBox,
        val shootSensitivity: EditText,
        val shootBehavior: Spinner,
        val shootOnThreshold: EditText,
        val shootOffThreshold: EditText,
        val manualShootOnThreshold: EditText,
        val manualShootOffThreshold: EditText,
        val twoStateSmoothing: EditText,
        val enterConfirmationMs: EditText,
        val returnConfirmationMs: EditText,
        val contact: TouchAimContactComponents
    )

    private data class TouchAimStageTuningComponents(
        val sensitivity: EditText,
        val enterConfirmationMs: EditText
    )

    private data class TouchAimStageOptionComponents(
        val latchUntilLift: CheckBox,
        val latchUntilClickLockOff: CheckBox,
        val quickRiseAmount: EditText,
        val quickRiseWindowMs: EditText,
        val noStartWhileMovingPx: EditText,
        val noStartWhileMovingMs: EditText,
        val toggleAcrossTouches: CheckBox,
        val toggleHoldBetweenTouches: CheckBox,
        val toggleOffOnlyAtTouchStart: CheckBox,
        val toggleOffWindowMs: EditText,
        val toggleOffAfterIdleSeconds: EditText,
        val toggleRelatchHoldMs: EditText
    )

    /** Manual three-stage options stored with controller format 19. */
    private data class TouchAimContactComponents(
        val easeOffSmoothing: EditText,
        val useGrowth: CheckBox,
        val growthSettle: EditText,
        val lowGrowth: EditText,
        val mediumGrowth: EditText,
        val highGrowth: EditText,
        val lowOptions: TouchAimStageOptionComponents,
        val mediumOptions: TouchAimStageOptionComponents,
        val highOptions: TouchAimStageOptionComponents,
        val clickLockEnabled: CheckBox,
        val clickLockPayload: EditText,
        val clickLockHoldBetween: CheckBox,
        val clickLockTapMax: EditText,
        val clickLockTapMovement: EditText,
        val clickLockGap: EditText,
        val clickLockHold: EditText,
        val clickLockHoldOffStages: CheckBox,
        val clickLockMediumGrowth: EditText,
        val clickLockSensitivity: EditText
    )

    private data class ButtonAimComponents(
        val enabled: CheckBox,
        val saveProfileButton: Button,
        val manageProfilesButton: Button,
        val aimOutput: Spinner,
        val payloadTiming: Spinner,
        val cancelOnBoundaryExit: CheckBox,
        val rearmOnBoundaryReturn: CheckBox,
        val releaseDelayMs: EditText,
        val sensitivity: EditText,
        val invertY: CheckBox,
        val stickProfile: Spinner,
        val mouseProfile: Spinner,
        val stickFullDisplacement: EditText,
        val stickDeadzone: EditText,
        val stickUsesTouchPosition: CheckBox,
        val autoCenter: CheckBox,
        val dpadMode: Spinner,
        val dpadOrigin: Spinner,
        val dpadActivationDistance: EditText,
        val haptics: CheckBox,
        val oneShotAlternateEnabled: CheckBox,
        val alternatePayload: AutoCompleteTextView,
        val alternatePayloadTiming: Spinner,
        val alternateResetHoldDurationMs: EditText,
        val alternateBaseUnlatchDelayMs: EditText,
        val alternateDisplayName: EditText,
        val alternateOutput: Spinner,
        val alternateSensitivity: EditText,
        val alternateInvertY: CheckBox,
        val alternateStickProfile: Spinner,
        val alternateMouseProfile: Spinner,
        val alternateStickFullDisplacement: EditText,
        val alternateStickDeadzone: EditText,
        val alternateStickUsesTouchPosition: CheckBox,
        val alternateAutoCenter: CheckBox,
        val alternateDpadMode: Spinner,
        val alternateDpadOrigin: Spinner,
        val alternateDpadActivationDistance: EditText,
        val alternateHaptics: CheckBox
    )

    private data class PageActionComponents(
        val action: Spinner,
        val target: Spinner,
        val targetIds: List<String>,
        val targetContainer: LinearLayout
    )

    private data class StickDirectionalProfileComponents(
        val saveProfileButton: Button,
        val manageProfilesButton: Button
    )

    /**
     * Shows the property sheet dialog with all appropriate UI elements for this control type.
     */
    fun showPropertySheet() {
        // Create scrollable dialog container
        val scrollView = createScrollView()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sheetStyle.dp(16), 0, sheetStyle.dp(16), sheetStyle.dp(12))
            setBackgroundColor(ContextCompat.getColor(context, R.color.ui_surface))
        }
        scrollView.addView(container)

        // Build all UI components
        val components = buildUIComponents(container)

        addSectionTitle(container, context.getString(R.string.property_sheet_actions))
        val floatingOptions = largeActionButton(container, "Floating and scoped control options")

        // Add a horizontal row of buttons for Delete and Duplicate
        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        // Duplicate button
        val btnDuplicate = Button(context).apply {
            text = "Duplicate"
            setTextColor(ContextCompat.getColor(context, R.color.primary_blue))
            setOnClickListener {
                val copy = detachedControlCopy(model)
                (context as? MainActivity)?.createControlFrom(copy)
            }
        }

        // Delete button
        val btnDelete = Button(context).apply {
            text = "Delete"
            setTextColor(ContextCompat.getColor(context, android.R.color.holo_red_light))
            setOnClickListener {
                (context as? MainActivity)?.removeControl(model)
            }
        }

        buttonRow.addView(btnDuplicate, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = sheetStyle.dp(8)
        })
        buttonRow.addView(btnDelete, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        container.addView(buttonRow)
        sheetStyle.styleContent(container)
        sheetStyle.button(btnDelete, destructive = true)

        // Create and show the dialog
        val alertDialog = AlertDialog.Builder(context)
            .setCustomTitle(sheetStyle.title())
            .setView(scrollView)
            .setPositiveButton(R.string.property_sheet_save) { _, _ -> saveProperties(components) }
            .setNegativeButton("Cancel", null)
            .create()

        alertDialog.show()
        sheetStyle.dialog(alertDialog)
        floatingOptions.setOnClickListener {
            saveProperties(components)
            alertDialog.dismiss()
            (context as? MainActivity)?.editFloatingControlOptions(model)
        }

        components.touchAim?.let { fields ->
            fields.calibrateButton.setOnClickListener {
                saveProperties(components)
                alertDialog.dismiss()
                (context as? MainActivity)?.startTouchAimCalibration(model.id)
            }
            fields.rerunButton.setOnClickListener {
                val profile = model.touchAimAppliedCalibrationId.takeIf { it.isNotBlank() }
                    ?.let { TouchAimCalibrationStore.get(context, it) }
                if (profile == null) {
                    Toast.makeText(
                        context,
                        "The saved calibration is unavailable; this control's copied settings are retained.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                saveProperties(components)
                alertDialog.dismiss()
                (context as? MainActivity)?.startTouchAimCalibration(model.id, profile)
            }
            fields.savedCalibrationsButton.setOnClickListener {
                saveProperties(components)
                showSavedCalibrationList(alertDialog)
            }
            fields.saveManualProfileButton.setOnClickListener {
                saveProperties(components)
                promptSaveManualTouchAimProfile()
            }
            fields.manageManualProfilesButton.setOnClickListener {
                saveProperties(components)
                showManualTouchAimProfileList(alertDialog)
            }
        }
        components.buttonAim?.let { fields ->
            fields.saveProfileButton.setOnClickListener {
                saveProperties(components)
                promptSaveButtonAimProfile()
            }
            fields.manageProfilesButton.setOnClickListener {
                saveProperties(components)
                showButtonAimProfileList(alertDialog)
            }
        }
        components.stickProfiles?.let { fields ->
            fields.saveProfileButton.setOnClickListener {
                saveProperties(components)
                promptSaveStickDirectionalProfile()
            }
            fields.manageProfilesButton.setOnClickListener {
                saveProperties(components)
                showStickDirectionalProfileList(alertDialog)
            }
        }

    }

    /**
     * Apply dark theme styling to dialog components
     */
    private fun applyThemeStylingToComponents(components: UIComponents) {
        // Apply text colors
        components.nameField.setTextColor(ThemeManager.getTextColor(context))
        components.nameField.setHintTextColor(ContextCompat.getColor(context, R.color.dark_text_secondary))

        components.payloadField.setTextColor(ThemeManager.getTextColor(context))
        components.payloadField.setHintTextColor(ContextCompat.getColor(context, R.color.dark_text_secondary))

        // Style checkboxes
        components.holdToggle.setTextColor(ThemeManager.getTextColor(context))
        components.holdToggle.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.autoCenter.setTextColor(ThemeManager.getTextColor(context))
        components.autoCenter.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.swipeActivate.setTextColor(ThemeManager.getTextColor(context))
        components.swipeActivate.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.holdLeftWhileTouch.setTextColor(ThemeManager.getTextColor(context))
        components.holdLeftWhileTouch.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.doubleTapClickLock.setTextColor(ThemeManager.getTextColor(context))
        components.doubleTapClickLock.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.toggleLeftClick.setTextColor(ThemeManager.getTextColor(context))
        components.toggleLeftClick.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        components.directionalMode.setTextColor(ThemeManager.getTextColor(context))
        components.directionalMode.buttonTintList =
            ContextCompat.getColorStateList(context, R.color.primary_blue)

        // Style duration field
        components.holdDurationField.setTextColor(ThemeManager.getTextColor(context))
        components.holdDurationField.setHintTextColor(
            ContextCompat.getColor(context, R.color.dark_text_secondary)
        )
    }

    /**
     * Creates a ScrollView for the dialog content
     */
    private fun createScrollView() = ScrollView(context).apply {
        val metrics = context.resources.displayMetrics
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (metrics.heightPixels * 0.7).toInt()
        )
    }
    
    /**
     * Helper for creating space between components
     */
    private fun createGap(height: Int = 8) = Space(context).apply { 
        minimumHeight = height 
    }
    
    /**
     * Builds all UI components for the property sheet
     */
    private fun buildUIComponents(container: LinearLayout): UIComponents {
        val isTouchAim = model.type == ControlType.TOUCH_AIM
        if (isTouchAim) {
            touchAimSections = TouchAimEditorSections(context, sheetStyle)
            touchAimSections.addExpandButton(container)
        }
        val appearance = if (isTouchAim) touchAimSections.section(container, "Appearance") else null
        val appearanceContainer = appearance?.body ?: container
        val touchAimCommonAim = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        // Basic properties
        if (!isTouchAim) addSectionTitle(container, context.getString(R.string.property_sheet_appearance))
        appearanceContainer.addView(TextView(context).apply { setText(R.string.property_sheet_label) })
        val nameField = addTextField(appearanceContainer, model.name, "Label")
        
        // Size controls
        val (widthSeek, heightSeek) = addSizeControls(appearanceContainer)

        // Keep the primary Button behavior choice near the top for one-finger access.
        val pageActionComponents = if (model.type == ControlType.BUTTON) {
            addPageActionUI(container)
        } else null
        val earlyButtonPayload = if (model.type == ControlType.BUTTON) {
            addPayloadControl(container)
        } else null
        var cameraFollowGameMouse: CheckBox? = null
        val cameraFollowStrength = earlyButtonPayload?.let { payload ->
            val strengthOptions = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            container.addView(strengthOptions)
            strengthOptions.addView(TextView(context).apply {
                text = "Camera Follow strength (%): 100 is current behavior; 125 is stronger. Range 0–200. Saving applies it immediately."
            })
            val field = addTextField(
                strengthOptions, model.cameraFollowStrengthPercent.toString(), "100",
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            )
            cameraFollowGameMouse = addCheckBox(
                strengthOptions,
                "Turn with Game Mouse instead of the right stick (for games that ignore the virtual right stick)",
                model.cameraFollowGameMouse
            )
            val updateVisibility = {
                strengthOptions.visibility = if (isCameraFollowPayload(payload.text.toString()) &&
                    model.pageAction == PageAction.NONE) View.VISIBLE else View.GONE
            }
            payload.doAfterTextChanged { updateVisibility() }
            updateVisibility()
            field
        }
        val excludeFromCameraFollow = addCheckBox(
            if (isTouchAim) touchAimCommonAim else container, "Exclude from Camera Follow (movement without camera assistance)",
            model.excludeFromCameraFollow,
            model.type == ControlType.STICK || model.type == ControlType.CURVED_STICK ||
                model.type == ControlType.RADIAL_CURVED_STICK || model.type == ControlType.TOUCH_AIM ||
                (model.type == ControlType.BUTTON && (model.buttonAimEnabled ||
                    model.buttonDirectional.enabled || model.buttonPlus.enabled || Regex("(?i)(?:^|[,\\s])LS:").containsMatchIn(model.payload)))
        )
        
        // Text entry preserves fine sensitivity values without slider quantization.
        val sensitivityField = if (
            model.type == ControlType.STICK ||
            model.type == ControlType.CURVED_STICK ||
            model.type == ControlType.RADIAL_CURVED_STICK ||
            model.type == ControlType.TOUCHPAD ||
            model.type == ControlType.TOUCH_AIM
        ) {
            addSensitivityField(
                if (isTouchAim) touchAimCommonAim else container,
                when (model.type) {
                    ControlType.CURVED_STICK -> "Curve sensitivity"
                    ControlType.RADIAL_CURVED_STICK -> "Radial curve sensitivity"
                    else -> "Sensitivity"
                },
                model.sensitivity
            )
        } else null
        
        // Button-specific controls
        if (model.type == ControlType.BUTTON) {
            addSectionTitle(container, context.getString(R.string.property_sheet_behavior))
        }
        val macroMode = addCheckBox(
            container,
            "Macro Mode",
            model.macroModeEnabled,
            model.type == ControlType.BUTTON
        )
        val macroHelp = TextView(context).apply {
            text = "Tap once to complete the timed payload after finger-up. D sets each command's time from the start; U sets its press length. Commands without a duration press for 90 ms. Extra taps while running are ignored. Global Hold and Turbo are ignored."
            visibility = if (model.type == ControlType.BUTTON && model.macroModeEnabled) View.VISIBLE else View.GONE
        }
        container.addView(macroHelp)
        val holdToggle = addCheckBox(
            container, 
            "Hold toggles", 
            model.holdToggle,
            model.type == ControlType.BUTTON
        )
        
        val holdDurationField = addTextField(
            container,
            model.holdDurationMs.toString(),
            "ms",
            InputType.TYPE_CLASS_NUMBER,
            model.type == ControlType.BUTTON
        )
        
        val swipeActivate = addCheckBox(
            container,
            "Enable swipe activation",
            model.swipeActivate,
            model.type == ControlType.BUTTON
        )

        val autoTapEnabled = addCheckBox(
            container,
            "Toggle auto-tap",
            model.autoTapEnabled,
            model.type == ControlType.BUTTON
        )
        val autoTapIntervalMs = addTextField(
            container,
            model.autoTapIntervalMs.toString(),
            "Auto-tap interval (ms, minimum 16)",
            InputType.TYPE_CLASS_NUMBER,
            model.type == ControlType.BUTTON && model.autoTapEnabled
        )

        val buttonAimComponents = if (model.type == ControlType.BUTTON) {
            addButtonAimUI(container) { checked ->
                if (checked) {
                    macroMode.isChecked = false
                    autoTapEnabled.isChecked = false
                    excludeFromCameraFollow.visibility = View.VISIBLE
                }
            }
        } else {
            null
        }
        var buttonPlusComponents: ButtonPlusComponents? = null
        val buttonDirectionalComponents = if (model.type == ControlType.BUTTON) {
            addButtonDirectionalUI(container) { checked ->
                if (checked) {
                    macroMode.isChecked = false
                    buttonPlusComponents?.enabled?.isChecked = false
                    excludeFromCameraFollow.visibility = View.VISIBLE
                    autoTapEnabled.isChecked = false
                    if (buttonAimComponents?.enabled?.isChecked != true) holdToggle.isChecked = false
                }
            }
        } else null
        if (model.type == ControlType.BUTTON) {
            buttonPlusComponents = addButtonPlusUI(container) { checked ->
                if (checked) {
                    macroMode.isChecked = false
                    autoTapEnabled.isChecked = false
                    buttonDirectionalComponents?.enabled?.isChecked = false
                    excludeFromCameraFollow.visibility = View.VISIBLE
                }
            }
        }

        if (model.type == ControlType.BUTTON) {
            macroMode.setOnCheckedChangeListener { _, checked ->
                macroHelp.visibility = if (checked) View.VISIBLE else View.GONE
                if (checked) {
                    buttonPlusComponents?.enabled?.isChecked = false
                    holdToggle.isChecked = false
                    autoTapEnabled.isChecked = false
                    buttonAimComponents?.enabled?.isChecked = false
                    buttonDirectionalComponents?.enabled?.isChecked = false
                }
            }
            autoTapEnabled.setOnCheckedChangeListener { _, checked ->
                autoTapIntervalMs.visibility = if (checked) View.VISIBLE else View.GONE
                if (checked) {
                    buttonPlusComponents?.enabled?.isChecked = false
                    macroMode.isChecked = false
                    holdToggle.isChecked = false
                    buttonAimComponents?.enabled?.isChecked = false
                    buttonDirectionalComponents?.enabled?.isChecked = false
                }
            }
            holdToggle.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    macroMode.isChecked = false
                    autoTapEnabled.isChecked = false
                    if (buttonAimComponents?.enabled?.isChecked != true) {
                        buttonDirectionalComponents?.enabled?.isChecked = false
                    }
                }
            }
            when {
                macroMode.isChecked -> {
                    holdToggle.isChecked = false
                    autoTapEnabled.isChecked = false
                    buttonAimComponents?.enabled?.isChecked = false
                    buttonDirectionalComponents?.enabled?.isChecked = false
                }
                buttonAimComponents?.enabled?.isChecked == true ->
                    autoTapEnabled.isChecked = false
                autoTapEnabled.isChecked -> holdToggle.isChecked = false
            }

            val updatePageActionCompatibility = {
                val action = PageAction.entries[pageActionComponents?.action?.selectedItemPosition ?: 0]
                val localAction = action != PageAction.NONE
                pageActionComponents?.targetContainer?.visibility =
                    if (pageActionNeedsTarget(action)) View.VISIBLE else View.GONE
                holdToggle.isEnabled = !localAction
                macroMode.isEnabled = !localAction
                autoTapEnabled.isEnabled = !localAction
                buttonAimComponents?.enabled?.isEnabled = !localAction
                buttonDirectionalComponents?.enabled?.isEnabled = !localAction
                buttonPlusComponents?.enabled?.isEnabled = !localAction
                holdDurationField.visibility = if (localAction) View.GONE else View.VISIBLE
                earlyButtonPayload?.visibility = if (localAction) View.GONE else View.VISIBLE
                autoTapIntervalMs.visibility = if (!localAction && autoTapEnabled.isChecked) {
                    View.VISIBLE
                } else View.GONE
                if (localAction) {
                    buttonPlusComponents?.enabled?.isChecked = false
                    macroMode.isChecked = false
                    holdToggle.isChecked = false
                    autoTapEnabled.isChecked = false
                    buttonAimComponents?.enabled?.isChecked = false
                    buttonDirectionalComponents?.enabled?.isChecked = false
                }
            }
            pageActionComponents?.action?.onItemSelectedListener =
                object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(
                        parent: AdapterView<*>?, view: View?, position: Int, id: Long
                    ) = updatePageActionCompatibility()
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                }
            updatePageActionCompatibility()
        }
        
        // Stick/Touchpad controls
        val autoCenter = addCheckBox(
            container,
            "Auto-center",
            model.autoCenter,
            model.type == ControlType.STICK ||
                model.type == ControlType.CURVED_STICK ||
                model.type == ControlType.RADIAL_CURVED_STICK ||
                model.type == ControlType.TOUCHPAD
        )
        
        // Touchpad-specific controls
        val isTouchpad = model.type == ControlType.TOUCHPAD
        val holdLeftWhileTouch = addCheckBox(
            container,
            "Hold left while finger is down",
            model.holdLeftWhileTouch,
            isTouchpad
        )
        
        val toggleLeftClick = addCheckBox(
            container,
            "Toggle left click mode (click-lock)",
            model.toggleLeftClick,
            isTouchpad
        )

        /* NEW: Double-tap click-lock (Unified Remote style) */
        val doubleTapClickLock = addCheckBox(
            container,
            "Double-tap click-lock (UR style)",
            model.doubleTapClickLock,
            isTouchpad
        )

// Make the three touchpad click modes mutually exclusive
        if (isTouchpad) {
            setupMutuallyExclusiveOptions(holdLeftWhileTouch, toggleLeftClick)
            setupMutuallyExclusiveOptions(holdLeftWhileTouch, doubleTapClickLock)
            setupMutuallyExclusiveOptions(toggleLeftClick, doubleTapClickLock)
        }

        val touchAimComponents = if (model.type == ControlType.TOUCH_AIM) {
            addTouchAimUI(container, touchAimCommonAim)
        } else {
            null
        }
        appearance?.let {
            it.describe = { "${nameField.text} · label and control size" }
            nameField.doAfterTextChanged { touchAimSections.refresh() }
            container.removeView(it.root)
            container.addView(it.root)
            touchAimSections.refresh()
        }
        
        // Directional mode (for sticks)
        val isStick = model.type == ControlType.STICK ||
            model.type == ControlType.CURVED_STICK ||
            model.type == ControlType.RADIAL_CURVED_STICK
        val stickProfileComponents = if (isStick) {
            addStickDirectionalProfileUI(container)
        } else null
        val directionalMode = addCheckBox(
            container,
            "Directional mode (WASD style)",
            model.directionalMode,
            isStick
        )
        
        // Stick+ mode (for sticks)
        val stickPlusMode = addCheckBox(
            container,
            "Stick+ mode (Analog + directional buttons)",
            model.stickPlusMode,
            isStick
        )
        
        // Container for directional settings
        val directionalContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (isStick && (model.directionalMode || model.stickPlusMode)) View.VISIBLE else View.GONE
            tag = "directional_container"
        }
        container.addView(directionalContainer)
        
        // Setup visibility toggle for directional container
        if (isStick) {
            val updateDirectionalVisibility = {
                val shouldShow = directionalMode.isChecked || stickPlusMode.isChecked
                directionalContainer.visibility = if (shouldShow) View.VISIBLE else View.GONE
            }
            
            // Keep mutual exclusion and live visibility in the same listeners.
            setupMutuallyExclusiveOptions(directionalMode, stickPlusMode, updateDirectionalVisibility)
            
            // Add directional command fields
            addDirectionalCommandsUI(directionalContainer)
        }
        
        // Payload field
        val payloadField = earlyButtonPayload ?: addPayloadControl(container)
        payloadField.visibility = if (
            model.type == ControlType.TOUCH_AIM ||
            (model.type == ControlType.BUTTON && model.pageAction != PageAction.NONE)
        ) View.GONE else View.VISIBLE
        
        return UIComponents(
            nameField, widthSeek, heightSeek, sensitivityField,
            holdToggle, macroMode, autoTapEnabled, autoTapIntervalMs,
            autoCenter, holdDurationField, swipeActivate,
            holdLeftWhileTouch, doubleTapClickLock, toggleLeftClick, directionalMode, stickPlusMode,
            directionalContainer, payloadField, excludeFromCameraFollow, cameraFollowStrength, cameraFollowGameMouse,
            touchAimComponents, buttonAimComponents,
            buttonDirectionalComponents,
            buttonPlusComponents,
            pageActionComponents,
            stickProfileComponents
        )
    }

    private fun addPageActionUI(container: LinearLayout): PageActionComponents {
        addSectionTitle(container, "Local page action")
        container.addView(TextView(context).apply {
            text = "Page actions run once on Android and never send the ordinary payload. Macro Mode, Hold, Turbo, Auto-Tap, Button Aim, and delayed actions are disabled."
        })
        val action = addChoice(
            container,
            "Button action",
            listOf("Ordinary payload", "Go to page", "Toggle page", "Return to previous page", "Go to Home page"),
            model.pageAction.ordinal.coerceIn(0, PageAction.entries.lastIndex)
        )

        val pageOptions = (context as? MainActivity)?.controllerPageOptions().orEmpty()
        val ids = pageOptions.map { it.id }.toMutableList()
        val names = pageOptions.map { it.name }.toMutableList()
        if (model.pageTargetId.isNotBlank() && model.pageTargetId !in ids) {
            ids += model.pageTargetId
            names += "⚠ Missing page"
        }
        if (ids.isEmpty()) {
            ids += ""
            names += "No pages available"
        }
        val targetContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply { text = "Target page" })
        }
        val target = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                R.layout.property_sheet_spinner_item,
                names
            )
            setSelection(ids.indexOf(model.pageTargetId).takeIf { it >= 0 } ?: 0)
        }
        targetContainer.addView(target)
        container.addView(targetContainer)
        return PageActionComponents(action, target, ids, targetContainer)
    }

    private fun addStickDirectionalProfileUI(
        container: LinearLayout
    ): StickDirectionalProfileComponents {
        addSectionTitle(container, "Stick directional profiles")
        return StickDirectionalProfileComponents(
            saveProfileButton = largeActionButton(
                container,
                "Save changes as new stick profile"
            ),
            manageProfilesButton = largeActionButton(
                container,
                "Save changes, then manage stick profiles"
            )
        )
    }

    private fun addButtonDirectionalUI(
        container: LinearLayout,
        onEnabledChanged: (Boolean) -> Unit
    ): ButtonDirectionalComponents {
        addSectionTitle(container, "Directional button inputs")
        val enabled = addCheckBox(
            container,
            "Add inputs as finger moves",
            model.buttonDirectional.enabled
        )
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (enabled.isChecked) View.VISIBLE else View.GONE
            container.addView(this)
        }
        details.addView(TextView(context).apply {
            text = "Distances are physical pixels from the initial touch. Base follows normal Button or Button Aim timing; " +
                "each direction adds stage 1, then stage 2. Moving back releases stages in reverse order. " +
                "Only one direction is active at a time."
        })
        val directions = ButtonDirection.entries.associateWith { direction ->
            val label = direction.name.lowercase().replaceFirstChar { it.uppercase() }
            val values = model.buttonDirectional.stages(direction)
            addSectionTitle(details, label)
            ButtonDirectionalStageFields(
                firstDistance = addDecimalField(details, "$label stage 1 distance (px)", values.firstDistancePx),
                firstPayload = addCommandField(details, "$label stage 1 added payload", values.firstPayload),
                secondDistance = addDecimalField(details, "$label stage 2 distance (px)", values.secondDistancePx),
                secondPayload = addCommandField(details, "$label stage 2 added payload", values.secondPayload)
            )
        }
        enabled.setOnCheckedChangeListener { _, checked ->
            details.visibility = if (checked) View.VISIBLE else View.GONE
            onEnabledChanged(checked)
        }
        return ButtonDirectionalComponents(enabled, directions)
    }

    private fun addButtonPlusUI(
        container: LinearLayout,
        onEnabledChanged: (Boolean) -> Unit
    ): ButtonPlusComponents {
        val saved = model.buttonPlus
        fun group(parent: LinearLayout) = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            parent.addView(this)
        }
        fun percent(value: Float) =
            if (value % 1f == 0f) value.toInt().toString() else value.toString()

        addSectionTitle(container, "Button+")
        val enabled = addCheckBox(container, "Add an input from where I first touch", saved.enabled)
        val details = group(container).apply { visibility = if (saved.enabled) View.VISIBLE else View.GONE }
        details.addView(TextView(context).apply {
            text = "The spot you first touch picks the extra input, and it stays on until you lift. " +
                "Sliding only aims. The payload, Hold and Aim while pressed work as usual."
        })
        val mode = addChoice(
            details, "Button+ mode",
            listOf("Stick (position you touch)", "4-way sections", "8-way sections"),
            saved.mode.ordinal
        )
        val middle = addDecimalField(
            details, "Middle area that adds nothing (% of button, 0 = off)", saved.middlePercent
        ).apply { setText(percent(saved.middlePercent)) }

        val stickGroup = group(details)
        val stick = addChoice(stickGroup, "Stick to move", listOf("Left stick", "Right stick"), saved.stick.ordinal)
        val stickMax = addDecimalField(
            stickGroup, "Strongest tilt, at the button's edge (%)", saved.stickMaxPercent
        ).apply { setText(percent(saved.stickMaxPercent)) }

        val sectionGroups = ButtonPlusSection.entries.associateWith { group(details) }
        val payloads = sectionGroups.mapValues { (section, sectionGroup) ->
            addCommandField(sectionGroup, "${section.label} payload", saved.payload(section)).apply {
                hint = "Example: LS:R60. Blank adds nothing"
            }
        }
        val doubleTapRun = addCheckBox(
            details,
            "Double-tap the top to run: taps left stick click once, then holds left stick forward until the next touch",
            saved.doubleTapRunLatch
        )

        fun showFieldsFor(selected: ButtonPlusMode) {
            stickGroup.visibility = if (selected == ButtonPlusMode.STICK) View.VISIBLE else View.GONE
            val shown = ButtonPlusSettings(mode = selected).payloadSections()
            sectionGroups.forEach { (section, sectionGroup) ->
                sectionGroup.visibility = if (section in shown) View.VISIBLE else View.GONE
            }
        }
        // The spinner reports its saved choice only after layout, which would flash every field.
        showFieldsFor(saved.mode)
        mode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) =
                showFieldsFor(ButtonPlusMode.entries[position])
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        enabled.setOnCheckedChangeListener { _, checked ->
            details.visibility = if (checked) View.VISIBLE else View.GONE
            onEnabledChanged(checked)
        }
        return ButtonPlusComponents(enabled, mode, middle, stick, stickMax, payloads, doubleTapRun)
    }

    private fun addButtonAimUI(
        container: LinearLayout,
        onEnabledChanged: (Boolean) -> Unit = {}
    ): ButtonAimComponents {
        addSectionTitle(container, "Button Aim Surface")
        val enabled = addCheckBox(container, "Aim while pressed", model.buttonAimEnabled)
        val saveProfileButton = largeActionButton(
            container,
            "Save changes as new Button Aim profile"
        )
        val manageProfilesButton = largeActionButton(
            container,
            "Save changes, then manage Button Aim profiles"
        )
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (model.buttonAimEnabled) View.VISIBLE else View.GONE
            container.addView(this)
        }

        val aimOutput = addChoice(
            details,
            "Aim output",
            listOf("Mouse", "Right stick", "Left stick", "D-pad", "Game Mouse"),
            when (model.buttonAimOutput) {
                ButtonAimOutput.MOUSE -> 0
                ButtonAimOutput.RIGHT_STICK -> 1
                ButtonAimOutput.LEFT_STICK -> 2
                ButtonAimOutput.DPAD -> 3
                ButtonAimOutput.GAME_MOUSE -> 4
            }
        )
        val payloadTiming = addChoice(
            details,
            "Payload timing",
            listOf("Immediate", "Send on release"),
            if (model.buttonAimPayloadTiming == ButtonAimPayloadTiming.IMMEDIATE) 0 else 1
        )
        val cancelOnBoundaryExit = addCheckBox(
            details,
            "Cancel Send on release if finger leaves button",
            model.buttonAimCancelOnBoundaryExit
        )
        val rearmOnBoundaryReturn = addCheckBox(
            details,
            "Re-arm when finger returns inside",
            model.buttonAimRearmOnBoundaryReturn
        ).apply { isEnabled = cancelOnBoundaryExit.isChecked }
        cancelOnBoundaryExit.setOnCheckedChangeListener { _, checked ->
            rearmOnBoundaryReturn.isEnabled = checked
        }
        details.addView(TextView(context).apply {
            text = "Optional: leaving the button cancels its release payload. Re-arm off: returning inside stays canceled. Re-arm on: returning inside restores it; lifting outside cancels it. Aiming continues until lift. Applies to Base and Alternate Send on release; Immediate payloads are unchanged."
        })
        details.addView(TextView(context).apply { text = "Delay after release (ms)" })
        val releaseDelayMs = addTextField(
            details,
            model.buttonAimReleaseDelayMs.toString(),
            "Delay after release (ms)",
            InputType.TYPE_CLASS_NUMBER
        )
        details.addView(TextView(context).apply { text = "Delay applies only to Send on release" })
        details.addView(createGap())
        val continuousAimOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            details.addView(this)
        }
        val sensitivity = addDecimalField(
            continuousAimOptions,
            "Aim sensitivity",
            model.buttonAimSensitivity
        )
        val invertY = addCheckBox(continuousAimOptions, "Invert Y", model.buttonAimInvertY)

        val mouseOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            continuousAimOptions.addView(this)
        }
        val mouseProfile = addChoice(
            mouseOptions,
            "Mouse movement profile",
            listOf("Linear Relative", "Smoothed / Nonlinear"),
            if (model.buttonAimMouseProfile == ButtonAimMouseProfile.LINEAR_RELATIVE) 0 else 1
        )

        val stickOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            continuousAimOptions.addView(this)
        }
        val stickProfile = addChoice(
            stickOptions,
            "Stick movement profile",
            listOf("Linear", "Response Curve", "Radial Response Curve"),
            when (model.buttonAimStickProfile) {
                ButtonAimStickProfile.LINEAR -> 0
                ButtonAimStickProfile.RESPONSE_CURVE -> 1
                ButtonAimStickProfile.RADIAL_RESPONSE_CURVE -> 2
            }
        )
        stickOptions.addView(TextView(context).apply {
            text = "Response Curve shapes X and Y separately. Radial Response Curve shapes overall distance while preserving swipe direction."
        })
        val stickFullDisplacement = addDecimalField(
            stickOptions,
            "Full stick displacement (px)",
            model.buttonAimStickFullDisplacementPx
        )
        val stickDeadzone = addDecimalField(
            stickOptions,
            "Stick dead zone (px)",
            model.buttonAimStickDeadzonePx
        )
        val stickUsesTouchPosition = addCheckBox(
            stickOptions,
            "Use touch position as stick position",
            model.buttonAimStickUsesTouchPosition
        )
        stickOptions.addView(TextView(context).apply {
            text = "When enabled, touching a corner starts the stick in that corner."
        })
        val autoCenter = addCheckBox(
            stickOptions,
            "Auto-center stick on release",
            model.buttonAimAutoCenter
        )
        stickOptions.addView(TextView(context).apply {
            text = "Turn off to retain the final stick position until Re-center, Release All, safety cleanup, or an intentional takeover. A tap without a deliberate swipe cannot replace an already retained position on the same stick."
        })

        val dpadOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            details.addView(this)
        }
        val dpadMode = addChoice(
            dpadOptions,
            "D-pad directions",
            listOf("4-way", "8-way"),
            if (model.buttonAimDpadMode == ButtonAimDpadMode.FOUR_WAY) 0 else 1
        )
        val dpadOrigin = addChoice(
            dpadOptions,
            "D-pad zero point",
            listOf("Initial touch", "Button center"),
            if (model.buttonAimDpadOrigin == ButtonAimDpadOrigin.CONTROL_CENTER) 0 else 1
        )
        dpadOptions.addView(TextView(context).apply {
            text = "Initial touch: the button center is neutral, so tapping a side immediately selects that direction.\n\nButton center: your first contact is neutral; slide from it to select a direction."
        })
        val dpadActivationDistance = addDecimalField(
            dpadOptions,
            "D-pad activation distance (px)",
            model.buttonAimDpadActivationDistancePx
        )
        val haptics = addCheckBox(details, "Button Aim haptics", model.buttonAimHaptics)

        addSectionTitle(details, "One-Shot Alternate")
        details.addView(TextView(context).apply {
            text = "Keep this surface on a configured alternate action until its reset hold is completed."
        })
        val oneShotAlternateEnabled = addCheckBox(
            details,
            "Use one-shot alternate",
            model.buttonAimOneShotAlternateEnabled
        )
        val alternateDetails = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (model.buttonAimOneShotAlternateEnabled) View.VISIBLE else View.GONE
            details.addView(this)
        }

        alternateDetails.addView(TextView(context).apply {
            text = "Alternate payload (supports the same commands and comma-separated combinations as a Button)"
        })
        val alternatePayload = addPayloadControl(
            alternateDetails,
            model.buttonAimAlternatePayload,
            "Alternate payload (comma-separated)"
        )
        alternateDetails.addView(createGap())

        alternateDetails.addView(TextView(context).apply {
            text = "Optional alternate display name (the payload is used when blank)"
        })
        val alternateDisplayName = addTextField(
            alternateDetails,
            model.buttonAimAlternateDisplayName,
            "Optional alternate display name"
        )

        val alternatePayloadTiming = addChoice(
            alternateDetails,
            "Alternate payload timing",
            listOf("Immediate", "Send on release"),
            if (model.buttonAimAlternatePayloadTiming == ButtonAimPayloadTiming.IMMEDIATE) 0 else 1
        )
        alternateDetails.addView(TextView(context).apply {
            text = "Send on release fires on intentional lift and does not inherit the base release delay."
        })
        alternateDetails.addView(createGap())

        alternateDetails.addView(TextView(context).apply {
            text = "Return-to-base hold duration (ms)"
        })
        val alternateResetHoldDurationMs = addTextField(
            alternateDetails,
            model.buttonAimAlternateResetHoldDurationMs.toString(),
            "Return-to-base hold duration (ms)",
            InputType.TYPE_CLASS_NUMBER
        )
        alternateDetails.addView(TextView(context).apply {
            text = "While in alternate mode, hold this long and release to return to the base action."
        })
        alternateDetails.addView(createGap())

        alternateDetails.addView(TextView(context).apply {
            text = "Base unlatch delay after alternate release (ms)"
        })
        val alternateBaseUnlatchDelayMs = addTextField(
            alternateDetails,
            model.buttonAimAlternateBaseUnlatchDelayMs.toString(),
            "Base unlatch delay (ms)",
            InputType.TYPE_CLASS_NUMBER
        )
        alternateDetails.addView(TextView(context).apply {
            text = "After a reset gesture releases the alternate, keep a latched Base payload held for this additional time."
        })
        alternateDetails.addView(createGap())

        addSectionTitle(alternateDetails, "Alternate Aim")
        alternateDetails.addView(TextView(context).apply {
            text = "These settings apply only while the one-shot alternate is armed or active."
        })
        val alternateOutput = addChoice(
            alternateDetails,
            "Alternate aim output",
            listOf("Mouse", "Right stick", "Left stick", "D-pad", "Game Mouse"),
            when (model.buttonAimAlternateOutput) {
                ButtonAimOutput.MOUSE -> 0
                ButtonAimOutput.RIGHT_STICK -> 1
                ButtonAimOutput.LEFT_STICK -> 2
                ButtonAimOutput.DPAD -> 3
                ButtonAimOutput.GAME_MOUSE -> 4
            }
        )
        val alternateContinuousAimOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            alternateDetails.addView(this)
        }
        val alternateSensitivity = addDecimalField(
            alternateContinuousAimOptions,
            "Alternate aim sensitivity",
            model.buttonAimAlternateSensitivity
        )
        val alternateInvertY = addCheckBox(
            alternateContinuousAimOptions,
            "Alternate invert Y",
            model.buttonAimAlternateInvertY
        )

        val alternateMouseOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            alternateContinuousAimOptions.addView(this)
        }
        val alternateMouseProfile = addChoice(
            alternateMouseOptions,
            "Alternate mouse movement profile",
            listOf("Linear Relative", "Smoothed / Nonlinear"),
            if (model.buttonAimAlternateMouseProfile == ButtonAimMouseProfile.LINEAR_RELATIVE) 0 else 1
        )

        val alternateStickOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            alternateContinuousAimOptions.addView(this)
        }
        val alternateStickProfile = addChoice(
            alternateStickOptions,
            "Alternate stick movement profile",
            listOf("Linear", "Response Curve", "Radial Response Curve"),
            when (model.buttonAimAlternateStickProfile) {
                ButtonAimStickProfile.LINEAR -> 0
                ButtonAimStickProfile.RESPONSE_CURVE -> 1
                ButtonAimStickProfile.RADIAL_RESPONSE_CURVE -> 2
            }
        )
        alternateStickOptions.addView(TextView(context).apply {
            text = "Response Curve shapes X and Y separately. Radial Response Curve shapes overall distance while preserving swipe direction."
        })
        val alternateStickFullDisplacement = addDecimalField(
            alternateStickOptions,
            "Alternate full stick displacement (px)",
            model.buttonAimAlternateStickFullDisplacementPx
        )
        val alternateStickDeadzone = addDecimalField(
            alternateStickOptions,
            "Alternate stick dead zone (px)",
            model.buttonAimAlternateStickDeadzonePx
        )
        val alternateStickUsesTouchPosition = addCheckBox(
            alternateStickOptions,
            "Use touch position as alternate stick position",
            model.buttonAimAlternateStickUsesTouchPosition
        )
        alternateStickOptions.addView(TextView(context).apply {
            text = "When enabled, touching a corner starts the alternate stick in that corner."
        })
        val alternateAutoCenter = addCheckBox(
            alternateStickOptions,
            "Auto-center stick on release",
            model.buttonAimAlternateAutoCenter
        )
        alternateStickOptions.addView(TextView(context).apply {
            text = "Turn off to retain the final alternate stick position. Tap-only gestures preserve an existing retained position on the same stick."
        })
        val alternateDpadOptions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            alternateDetails.addView(this)
        }
        val alternateDpadMode = addChoice(
            alternateDpadOptions,
            "Alternate D-pad directions",
            listOf("4-way", "8-way"),
            if (model.buttonAimAlternateDpadMode == ButtonAimDpadMode.FOUR_WAY) 0 else 1
        )
        val alternateDpadOrigin = addChoice(
            alternateDpadOptions,
            "Alternate D-pad zero point",
            listOf("Initial touch", "Button center"),
            if (model.buttonAimAlternateDpadOrigin == ButtonAimDpadOrigin.CONTROL_CENTER) 0 else 1
        )
        alternateDpadOptions.addView(TextView(context).apply {
            text = "Initial touch: the button center is neutral, so tapping a side immediately selects that direction.\n\nButton center: your first contact is neutral; slide from it to select a direction."
        })
        val alternateDpadActivationDistance = addDecimalField(
            alternateDpadOptions,
            "Alternate D-pad activation distance (px)",
            model.buttonAimAlternateDpadActivationDistancePx
        )
        val alternateHaptics = addCheckBox(
            alternateDetails,
            "Alternate haptics",
            model.buttonAimAlternateHaptics
        )

        fun updateOutputVisibility() {
            val mouseSelected = aimOutput.selectedItemPosition == 0 ||
                aimOutput.selectedItemPosition == 4
            val stickSelected = aimOutput.selectedItemPosition == 1 ||
                aimOutput.selectedItemPosition == 2
            val dpadSelected = aimOutput.selectedItemPosition == 3
            continuousAimOptions.visibility = if (dpadSelected) View.GONE else View.VISIBLE
            mouseOptions.visibility = if (mouseSelected) View.VISIBLE else View.GONE
            stickOptions.visibility = if (stickSelected) View.VISIBLE else View.GONE
            dpadOptions.visibility = if (dpadSelected) View.VISIBLE else View.GONE
        }
        aimOutput.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateOutputVisibility()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        fun updateAlternateOutputVisibility() {
            val mouseSelected = alternateOutput.selectedItemPosition == 0 ||
                alternateOutput.selectedItemPosition == 4
            val stickSelected = alternateOutput.selectedItemPosition == 1 ||
                alternateOutput.selectedItemPosition == 2
            val dpadSelected = alternateOutput.selectedItemPosition == 3
            alternateContinuousAimOptions.visibility =
                if (dpadSelected) View.GONE else View.VISIBLE
            alternateMouseOptions.visibility = if (mouseSelected) View.VISIBLE else View.GONE
            alternateStickOptions.visibility = if (stickSelected) View.VISIBLE else View.GONE
            alternateDpadOptions.visibility = if (dpadSelected) View.VISIBLE else View.GONE
        }
        alternateOutput.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateAlternateOutputVisibility()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        enabled.setOnCheckedChangeListener { _, checked ->
            details.visibility = if (checked) View.VISIBLE else View.GONE
            onEnabledChanged(checked)
        }
        oneShotAlternateEnabled.setOnCheckedChangeListener { _, checked ->
            alternateDetails.visibility = if (checked) View.VISIBLE else View.GONE
        }
        updateOutputVisibility()
        updateAlternateOutputVisibility()

        return ButtonAimComponents(
            enabled = enabled,
            saveProfileButton = saveProfileButton,
            manageProfilesButton = manageProfilesButton,
            aimOutput = aimOutput,
            payloadTiming = payloadTiming,
            cancelOnBoundaryExit = cancelOnBoundaryExit,
            rearmOnBoundaryReturn = rearmOnBoundaryReturn,
            releaseDelayMs = releaseDelayMs,
            sensitivity = sensitivity,
            invertY = invertY,
            stickProfile = stickProfile,
            mouseProfile = mouseProfile,
            stickFullDisplacement = stickFullDisplacement,
            stickDeadzone = stickDeadzone,
            stickUsesTouchPosition = stickUsesTouchPosition,
            autoCenter = autoCenter,
            dpadMode = dpadMode,
            dpadOrigin = dpadOrigin,
            dpadActivationDistance = dpadActivationDistance,
            haptics = haptics,
            oneShotAlternateEnabled = oneShotAlternateEnabled,
            alternatePayload = alternatePayload,
            alternatePayloadTiming = alternatePayloadTiming,
            alternateResetHoldDurationMs = alternateResetHoldDurationMs,
            alternateBaseUnlatchDelayMs = alternateBaseUnlatchDelayMs,
            alternateDisplayName = alternateDisplayName,
            alternateOutput = alternateOutput,
            alternateSensitivity = alternateSensitivity,
            alternateInvertY = alternateInvertY,
            alternateStickProfile = alternateStickProfile,
            alternateMouseProfile = alternateMouseProfile,
            alternateStickFullDisplacement = alternateStickFullDisplacement,
            alternateStickDeadzone = alternateStickDeadzone,
            alternateStickUsesTouchPosition = alternateStickUsesTouchPosition,
            alternateAutoCenter = alternateAutoCenter,
            alternateDpadMode = alternateDpadMode,
            alternateDpadOrigin = alternateDpadOrigin,
            alternateDpadActivationDistance = alternateDpadActivationDistance,
            alternateHaptics = alternateHaptics
        )
    }

    private fun addTouchAimUI(container: LinearLayout, commonAim: LinearLayout): TouchAimComponents {
        val sections = touchAimSections
        var clickLockIsOn: () -> Boolean = { model.touchAimClickLock.enabled }
        if (model.touchAimGameMouse) {
            container.addView(TextView(context).apply {
                text = "Touch Aim (Game Mouse): experimental relative mouse input with the matching Windows receiver. " +
                    "Stick output and ConsoleBridge keep their existing paths. Manual and calibration profiles keep this control's mouse version."
            })
        }
        addSectionTitle(container, "TouchAim setup")
        val mode = addChoice(
            container,
            "Mode",
            listOf(
                "Manual three-stage",
                "Manual two-state: Aim / Shoot",
                "Calibrated two-state: Aim / Shoot"
            ),
            when (model.touchAimMode) {
                TouchAimMode.MANUAL_THREE_STAGE -> 0
                TouchAimMode.MANUAL_TWO_STATE -> 1
                TouchAimMode.CALIBRATED_TWO_STATE -> 2
            }
        )
        val storedAppliedProfile = model.touchAimAppliedCalibrationId.takeIf { it.isNotBlank() }
            ?.let { TouchAimCalibrationStore.get(context, it) }
        val currentCalibrationLabel = when {
            model.touchAimMode == TouchAimMode.MANUAL_THREE_STAGE -> "Manual three-stage settings"
            model.touchAimMode == TouchAimMode.MANUAL_TWO_STATE -> "Manual two-state settings"
            storedAppliedProfile != null && model.matchesAppliedCalibration(storedAppliedProfile) -> storedAppliedProfile.name
            storedAppliedProfile != null -> "Older or customized snapshot of ${storedAppliedProfile.name}"
            model.touchAimAppliedCalibrationId.isNotBlank() -> "Saved profile unavailable; copied calibration retained"
            else -> "Custom two-state settings"
        }
        val currentCalibration = TextView(context).apply {
            text = "Currently applied: $currentCalibrationLabel"
            textSize = 16f
            setTextColor(ThemeManager.getTextColor(context))
            setPadding(0, 12, 0, 8)
            container.addView(this)
        }
        val savedSetups = sections.section(container, "Saved setups")
        savedSetups.describe = { "Manual profiles and calibrations; existing Save and Apply choices." }
        val calibrateButton = largeActionButton(savedSetups.body, "Calibrate TouchAim")
        val savedCalibrationsButton = largeActionButton(
            savedSetups.body,
            "Save changes, then manage calibrations"
        )
        val rerunButton = largeActionButton(savedSetups.body, "Re-run current calibration").apply {
            isEnabled = model.touchAimMode == TouchAimMode.CALIBRATED_TWO_STATE &&
                model.touchAimAppliedCalibrationId.isNotBlank()
        }
        val manualProfileContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            savedSetups.body.addView(this)
        }
        addSectionTitle(manualProfileContainer, "Manual TouchAim profiles")
        val saveManualProfileButton = largeActionButton(
            manualProfileContainer,
            "Save changes as new manual profile"
        )
        val manageManualProfilesButton = largeActionButton(
            manualProfileContainer,
            "Save changes, then manage manual profiles"
        )

        addSectionTitle(container, "Aim")
        container.addView(commonAim)
        val aimOutput = addChoice(
            container,
            "Aim output",
            listOf("Mouse", "Right stick", "Left stick"),
            when (model.touchAimOutput) {
                TouchAimOutput.MOUSE -> 0
                TouchAimOutput.RIGHT_STICK -> 1
                TouchAimOutput.LEFT_STICK -> 2
            }
        )
        val aimingDetails = sections.section(container, "Aiming details")
        val invertY = addCheckBox(aimingDetails.body, "Invert Y", model.touchInvertY)
        val stickAimContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            aimingDetails.body.addView(this)
        }
        val useResponseCurve = addCheckBox(
            stickAimContainer,
            "Stick aiming style: Response curve (off = Linear)",
            model.touchUseResponseCurve
        )
        val centerStickContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            stickAimContainer.addView(this)
        }
        val stickFullSpeed = addDecimalField(
            centerStickContainer,
            "Stick full speed (px/sec)",
            model.touchStickFullSpeed
        )
        val stickUsesTouchPosition = addCheckBox(
            stickAimContainer,
            "Use touch position as stick position",
            model.touchAimStickUsesTouchPosition
        )
        stickAimContainer.addView(TextView(context).apply {
            text = "On: the TouchAim surface center is neutral. Off: wherever your finger first lands is neutral."
            setTextColor(ThemeManager.getTextColor(context))
        })
        val relativeStickContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            stickAimContainer.addView(this)
        }
        val stickFullDisplacement = addDecimalField(
            relativeStickContainer,
            "Full displacement (px)",
            model.touchAimStickFullDisplacementPx
        )
        val stickDeadzone = addDecimalField(
            relativeStickContainer,
            "Deadzone (px)",
            model.touchAimStickDeadzonePx
        )
        relativeStickContainer.addView(TextView(context).apply {
            text = "Full displacement is the finger travel needed for 100% stick output. Deadzone is movement ignored near the initial touch."
            setTextColor(ThemeManager.getTextColor(context))
        })
        fun updateStickAimVisibility() {
            sections.refresh()
        }
        sections.relevant(stickAimContainer) { aimOutput.selectedItemPosition != 0 }
        sections.relevant(centerStickContainer) { aimOutput.selectedItemPosition != 0 && stickUsesTouchPosition.isChecked }
        sections.relevant(relativeStickContainer) { aimOutput.selectedItemPosition != 0 && !stickUsesTouchPosition.isChecked }
        aimingDetails.describe = {
            "${aimOutput.selectedItem} · ${if (invertY.isChecked) "Y inverted" else "Y normal"}" +
                if (aimOutput.selectedItemPosition == 0) "; stick tuning stored but inactive" else
                    "; ${if (stickUsesTouchPosition.isChecked) "surface center" else "initial touch"} is neutral"
        }
        aimOutput.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) = updateStickAimVisibility()

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        stickUsesTouchPosition.setOnCheckedChangeListener { _, _ -> updateStickAimVisibility() }
        updateStickAimVisibility()

        val twoStateActions = sections.section(container, "Aim / Shoot actions", expanded = true)
        val twoStateContainer = twoStateActions.body
        twoStateContainer.addView(TextView(context).apply {
            text = "Aim uses the normal Sensitivity setting above. Shoot aim sensitivity applies only after SHOOT is confirmed; lower values provide finer control. Manual two-state uses the manual sensor score; calibrated mode uses the wizard's normalized score."
            setTextColor(ThemeManager.getTextColor(context))
        })
        val aimPayload = addCommandField(twoStateContainer, "Optional Aim-state payload", model.touchAimAimPayload)
        val shootPayload = addCommandField(twoStateContainer, "Shoot-state payload", model.touchAimShootPayload)
        val keepAimPayload = addCheckBox(
            twoStateContainer,
            "Keep Aim payload active while shooting",
            model.touchAimKeepAimPayloadWhileShooting
        )
        val shootSensitivity = addDecimalField(
            twoStateContainer,
            "Shoot aim sensitivity",
            model.touchAimShootSensitivity
        )
        twoStateContainer.addView(TextView(context).apply {
            text = "Replaces normal Aim sensitivity after Shoot is confirmed, using the same scale. Lower values give finer movement; 0 adds no new aim input. Match normal Aim sensitivity to keep the same feel."
        })
        val shootBehavior = addChoice(
            twoStateContainer,
            "Shoot activation",
            listOf(
                "Hold while above threshold",
                "Press when entering Shoot",
                "Press when returning to Aim"
            ),
            when (model.touchAimShootBehavior) {
                TouchAimShootBehavior.HOLD_WHILE_ABOVE -> 0
                TouchAimShootBehavior.PRESS_ON_ENTER -> 1
                TouchAimShootBehavior.PRESS_ON_RETURN_TO_AIM -> 2
            }
        )
        val detection = sections.section(container, "Detection and sensors")
        val twoStateDetectionContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            detection.body.addView(this)
        }
        val calibratedThresholdContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            twoStateDetectionContainer.addView(this)
        }
        val shootOnThreshold = addDecimalField(
            calibratedThresholdContainer,
            "Calibrated Shoot ON threshold",
            model.touchAimShootOnThreshold
        )
        val shootOffThreshold = addDecimalField(
            calibratedThresholdContainer,
            "Calibrated Shoot OFF threshold",
            model.touchAimShootOffThreshold
        )
        val twoStateSmoothing = addDecimalField(
            twoStateDetectionContainer,
            "Contact-score smoothing (0.05-1.0)",
            model.touchAimTwoStateSmoothing
        )
        twoStateDetectionContainer.addView(TextView(context).apply {
            text = "Filters the sensor score used to detect Aim / Shoot. Lower values smooth more but respond slower; 1 follows the raw score. Does not change mouse movement smoothing."
        })
        twoStateDetectionContainer.addView(TextView(context).apply { text = "Enter Shoot confirmation (ms)" })
        val enterConfirmationMs = addTextField(
            twoStateDetectionContainer,
            model.touchAimEnterShootConfirmationMs.toString(),
            "Enter Shoot confirmation (ms)",
            InputType.TYPE_CLASS_NUMBER
        )
        twoStateDetectionContainer.addView(TextView(context).apply {
            text = "Time the score must stay at or above Shoot ON before entering Shoot (32-2000 ms). Lower values respond sooner; higher values resist brief spikes."
        })
        twoStateDetectionContainer.addView(TextView(context).apply { text = "Return to Aim confirmation (ms)" })
        val returnConfirmationMs = addTextField(
            twoStateDetectionContainer,
            model.touchAimReturnToAimConfirmationMs.toString(),
            "Return to Aim confirmation (ms)",
            InputType.TYPE_CLASS_NUMBER
        )
        twoStateDetectionContainer.addView(TextView(context).apply {
            text = "Time the score must stay at or below Shoot OFF before returning to Aim (32-2000 ms). Lower values respond sooner; higher values resist brief dips. For Press when returning to Aim, this also delays the press. Lifting cancels that press."
        })
        twoStateDetectionContainer.addView(TextView(context).apply {
            text = "Hysteresis is the gap between Shoot ON and OFF: it prevents flickering between states."
            setTextColor(ThemeManager.getTextColor(context))
        })

        val manualSensorContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            detection.body.addView(this)
        }
        addSectionTitle(manualSensorContainer, "Manual sensor score")
        manualSensorContainer.addView(TextView(context).apply {
            text = "Used by both manual modes. Size is multiplied first, then the checked sensor values are averaged. Manual two-state uses its ON/OFF values below; manual three-stage has its own smoothing and Low/Medium/High settings."
            setTextColor(ThemeManager.getTextColor(context))
        })
        val useSize = addCheckBox(manualSensorContainer, "Use Size", model.touchUseSize)
        val useMajor = addCheckBox(manualSensorContainer, "Use TouchMajor", model.touchUseMajor)
        val useMinor = addCheckBox(manualSensorContainer, "Use TouchMinor", model.touchUseMinor)
        val sizeScale = addDecimalField(manualSensorContainer, "Size multiplier", model.touchSizeScale)
        val initialManualShootOn = if (model.touchAimManualThresholdsInitialized) {
            model.touchAimManualShootOnThreshold
        } else {
            model.touchHighThreshold
        }
        val initialManualShootOff = if (model.touchAimManualThresholdsInitialized) {
            model.touchAimManualShootOffThreshold
        } else {
            (model.touchHighThreshold - model.touchHysteresis).coerceAtLeast(0f)
        }
        val manualTwoThresholdContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            manualSensorContainer.addView(this)
        }
        val manualShootOnThreshold = addDecimalField(
            manualTwoThresholdContainer,
            "Manual two-state Shoot ON threshold",
            initialManualShootOn
        )
        val manualShootOffThreshold = addDecimalField(
            manualTwoThresholdContainer,
            "Manual two-state Shoot OFF threshold",
            initialManualShootOff
        )
        val threeStageContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            container.addView(this)
        }
        val threeStageDetectionContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            detection.body.addView(this)
        }
        addSectionTitle(threeStageContainer, "Manual three-stage settings")
        val smoothing = addDecimalField(threeStageDetectionContainer, "Score smoothing (0.05-1.0)", model.touchScoreSmoothing)
        threeStageDetectionContainer.addView(TextView(context).apply {
            text = "Smoothing when easing off (optional, 0.05-1.0)"
        })
        val easeOffSmoothing = addTextField(
            threeStageDetectionContainer, model.touchScoreEaseOffSmoothing?.let { "%.3f".format(it) }.orEmpty(),
            "Blank = same as Score smoothing",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        ).apply { setSingleLine(true) }

        addSectionTitle(threeStageDetectionContainer, "Thresholds")
        val useGrowth = addCheckBox(
            threeStageDetectionContainer, "Use growth from first touch (off = fixed contact score)", model.touchGrowth.enabled
        )
        // Fixed and growth thresholds stay separate; Expand all also reveals the inactive set.
        val fixedThresholdContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            threeStageDetectionContainer.addView(this)
        }
        val lowThreshold = addDecimalField(fixedThresholdContainer, "Low ON", model.touchLowThreshold)
        val mediumThreshold = addDecimalField(fixedThresholdContainer, "Medium ON", model.touchMediumThreshold)
        val highThreshold = addDecimalField(fixedThresholdContainer, "High ON", model.touchHighThreshold)
        val growthContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            threeStageDetectionContainer.addView(this)
        }
        growthContainer.addView(TextView(context).apply {
            text = "Each level turns on when your contact grows this much past its size at the end of the settle time. No level can start during the settle time."
        })
        val growthSettle = addLongField(growthContainer, "Settle time (ms)", model.touchGrowth.settleMs)
        val lowGrowth = addDecimalField(growthContainer, "Low growth", model.touchGrowth.lowGrowth)
        val mediumGrowth = addDecimalField(growthContainer, "Medium growth", model.touchGrowth.mediumGrowth)
        val highGrowth = addDecimalField(growthContainer, "High growth", model.touchGrowth.highGrowth)
        fun updateGrowthVisibility() {
            sections.refresh()
        }
        sections.relevant(fixedThresholdContainer) { !useGrowth.isChecked }
        sections.relevant(growthContainer) { useGrowth.isChecked }
        useGrowth.setOnCheckedChangeListener { _, _ -> updateGrowthVisibility() }
        updateGrowthVisibility()
        val hysteresis = addDecimalField(threeStageDetectionContainer, "Hysteresis (gap before a level turns off)", model.touchHysteresis)
        val keepLowerHolds = addCheckBox(
            threeStageContainer,
            "Keep lower holds at higher levels",
            model.touchKeepLowerHolds
        )

        threeStageDetectionContainer.addView(TextView(context).apply {
            text = "Each stage can use its own aim sensitivity. Leave it blank to use the main Sensitivity. Enter Stage Confirmation requires that detected stage to remain steady before its actions and sensitivity apply; blank or 0 is immediate. HRD extends an active held payload after leaving its stage or lifting your finger. D delays each command's activation independently."
        })
        val aimOnlyStage = sections.section(threeStageContainer, "Aim-only stage")
        val aimOnlyTuning = addTouchAimStageTuning(
            aimOnlyStage.body, model.touchAimAimOnlySensitivity,
            model.touchAimAimOnlyEnterConfirmationMs
        )

        val lowStage = sections.section(threeStageContainer, "Low level")
        val lowPayload = addCommandField(lowStage.body, "Commands", model.touchLowPayload)
        val lowAction = addActionChoice(lowStage.body, model.touchLowAction)
        val lowTuning = addTouchAimStageTuning(
            lowStage.body, model.touchLowSensitivity, model.touchLowEnterConfirmationMs
        )
        val lowOptions = addTouchAimStageOptions(lowStage.body, model.touchLowOptions, sections) { clickLockIsOn() }

        val mediumStage = sections.section(threeStageContainer, "Medium level")
        val mediumPayload = addCommandField(mediumStage.body, "Commands", model.touchMediumPayload)
        val mediumAction = addActionChoice(mediumStage.body, model.touchMediumAction)
        val mediumTuning = addTouchAimStageTuning(
            mediumStage.body, model.touchMediumSensitivity, model.touchMediumEnterConfirmationMs
        )
        val mediumOptions = addTouchAimStageOptions(mediumStage.body, model.touchMediumOptions, sections) { clickLockIsOn() }

        val highStage = sections.section(threeStageContainer, "High level")
        val highPayload = addCommandField(highStage.body, "Commands", model.touchHighPayload)
        val highAction = addActionChoice(highStage.body, model.touchHighAction)
        val highTuning = addTouchAimStageTuning(
            highStage.body, model.touchHighSensitivity, model.touchHighEnterConfirmationMs
        )
        val highOptions = addTouchAimStageOptions(highStage.body, model.touchHighOptions, sections) { clickLockIsOn() }

        addSectionTitle(threeStageContainer, "Click lock")
        val lockSettings = model.touchAimClickLock
        val clickLockEnabled = addCheckBox(
            threeStageContainer, "Click lock (double-tap, UR style)", lockSettings.enabled
        )
        clickLockIsOn = { clickLockEnabled.isChecked }
        val clickLockSection = sections.section(threeStageContainer, "Click lock", expanded = lockSettings.enabled)
        val clickLockContainer = clickLockSection.body
        clickLockContainer.addView(TextView(context).apply {
            text = "Tap, then touch again and hold still to lock. A clean tap unlocks. The command accepts several commands and payload modifiers like a stage. Edit mode, leaving the app, page changes and Release All also unlock."
        })
        val clickLockPayload = addCommandField(clickLockContainer, "Click lock command", lockSettings.payload)
        val clickLockHoldBetween = addCheckBox(
            clickLockContainer, "Keep holding between touches (off = only while touching)",
            lockSettings.holdBetweenTouches
        )
        val clickLockSensitivity = addSensitivityField(
            clickLockContainer, "Aim sensitivity while locked (every stage; blank = normal)",
            lockSettings.lockedSensitivity
        )
        val lockGesture = sections.section(clickLockContainer, "Adjust lock gesture")
        val clickLockTapMax = addLongField(lockGesture.body, "Tap max time (ms)", lockSettings.tapMaxMs)
        val clickLockTapMovement = addDecimalField(
            lockGesture.body, "Tap max movement (px)", lockSettings.tapMaxMovementPx
        )
        val clickLockGap = addLongField(lockGesture.body, "Second-touch gap (ms)", lockSettings.secondTapGapMs)
        val clickLockHold = addLongField(
            lockGesture.body, "Hold still to lock (ms, 0 = lock on second touch)", lockSettings.holdToLockMs
        )
        val clickLockHoldOffStages = addCheckBox(
            lockGesture.body,
            "Hold off stages during click-lock taps (growth measures again when the lock engages)",
            lockSettings.holdOffStagesDuringTaps
        )
        val lockedGrowthContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clickLockContainer.addView(this)
        }
        lockedGrowthContainer.addView(TextView(context).apply {
            text = "Medium (ADS) growth while locked (growth mode, blank = normal)"
        })
        val clickLockMediumGrowth = addTextField(
            lockedGrowthContainer, lockSettings.lockedMediumGrowth?.let { "%.3f".format(it) }.orEmpty(),
            "Blank = normal", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        ).apply { setSingleLine(true) }
        fun updateClickLockVisibility() {
            sections.refresh()
        }
        sections.relevant(clickLockSection.root) { clickLockEnabled.isChecked }
        sections.relevant(lockedGrowthContainer) { clickLockEnabled.isChecked && useGrowth.isChecked }
        clickLockEnabled.setOnCheckedChangeListener { _, _ -> updateClickLockVisibility() }
        updateClickLockVisibility()
        val contact = TouchAimContactComponents(
            easeOffSmoothing = easeOffSmoothing,
            useGrowth = useGrowth,
            growthSettle = growthSettle,
            lowGrowth = lowGrowth,
            mediumGrowth = mediumGrowth,
            highGrowth = highGrowth,
            lowOptions = lowOptions,
            mediumOptions = mediumOptions,
            highOptions = highOptions,
            clickLockEnabled = clickLockEnabled,
            clickLockPayload = clickLockPayload,
            clickLockHoldBetween = clickLockHoldBetween,
            clickLockTapMax = clickLockTapMax,
            clickLockTapMovement = clickLockTapMovement,
            clickLockGap = clickLockGap,
            clickLockHold = clickLockHold,
            clickLockHoldOffStages = clickLockHoldOffStages,
            clickLockMediumGrowth = clickLockMediumGrowth,
            clickLockSensitivity = clickLockSensitivity
        )

        fun sensitivitySummary(field: EditText) = field.text.toString().takeIf { it.isNotBlank() }
            ?.let { "sensitivity $it" } ?: "uses main sensitivity"
        fun confirmationSummary(field: EditText) = field.text.toString().takeIf { it.isNotBlank() && it != "0" }
            ?.let { "confirm $it ms" } ?: "immediate entry"
        fun stageSummary(
            payload: EditText, action: Spinner, tuning: TouchAimStageTuningComponents,
            options: TouchAimStageOptionComponents, fixed: EditText, growth: EditText
        ): String = buildList {
            add(payload.text.toString().ifBlank { "No commands" })
            add(action.selectedItem.toString())
            add(if (useGrowth.isChecked) "growth ${growth.text}" else "fixed threshold ${fixed.text}")
            add(sensitivitySummary(tuning.sensitivity))
            add(confirmationSummary(tuning.enterConfirmationMs))
            val toggles = options.toggleAcrossTouches.isChecked
            if (toggles) add(
                "stays on across touches until squeezed again, " +
                    if (options.toggleHoldBetweenTouches.isChecked) "held between touches" else "held only while touching"
            )
            if (toggles && options.toggleOffOnlyAtTouchStart.isChecked)
                add("turns off only within ${options.toggleOffWindowMs.text} ms of touching")
            val idleText = options.toggleOffAfterIdleSeconds.text.toString().trim()
            if (toggles && (idleText.toFloatOrNull() ?: 0f) > 0f) add("turns off after $idleText s without touching")
            val relatchText = options.toggleRelatchHoldMs.text.toString().trim()
            if (toggles && (relatchText.toLongOrNull() ?: 0L) > 0L) add("comes back on if squeezed for $relatchText ms")
            if (options.latchUntilLift.isChecked) add(if (toggles) "lift latch stored, inactive" else "latches until lift")
            if (options.latchUntilClickLockOff.isChecked) add(
                if (clickLockEnabled.isChecked && !toggles) "latches across lifts while locked" else "lock latch stored, inactive"
            )
            if ((options.quickRiseAmount.text.toString().toFloatOrNull() ?: 0f) > 0f)
                add("quick rise ${options.quickRiseAmount.text} within ${options.quickRiseWindowMs.text} ms")
            if ((options.noStartWhileMovingPx.text.toString().toFloatOrNull() ?: 0f) > 0f)
                add("new starts need movement within ${options.noStartWhileMovingPx.text} px over ${options.noStartWhileMovingMs.text} ms")
        }.joinToString(" · ")
        aimOnlyStage.describe = {
            "${sensitivitySummary(aimOnlyTuning.sensitivity)} · ${confirmationSummary(aimOnlyTuning.enterConfirmationMs)}"
        }
        lowStage.describe = { stageSummary(lowPayload, lowAction, lowTuning, lowOptions, lowThreshold, lowGrowth) }
        mediumStage.describe = { stageSummary(mediumPayload, mediumAction, mediumTuning, mediumOptions, mediumThreshold, mediumGrowth) }
        highStage.describe = { stageSummary(highPayload, highAction, highTuning, highOptions, highThreshold, highGrowth) }
        twoStateActions.describe = {
            "Aim: ${aimPayload.text.toString().ifBlank { "No commands" }} · Shoot: ${shootPayload.text.toString().ifBlank { "No commands" }} · ${shootBehavior.selectedItem}"
        }
        detection.describe = {
            when (mode.selectedItemPosition) {
                0 -> (if (useGrowth.isChecked) "Growth from each settled touch" else "Fixed contact-score thresholds") +
                    " · smoothing ${smoothing.text}" +
                    if (useGrowth.isChecked) "; fixed thresholds stored, inactive" else "; growth thresholds stored, inactive"
                1 -> "Manual score · Shoot ON ${manualShootOnThreshold.text} / OFF ${manualShootOffThreshold.text}"
                else -> "Calibrated score · Shoot ON ${shootOnThreshold.text} / OFF ${shootOffThreshold.text}"
            }
        }
        clickLockSection.describe = {
            "${if (clickLockEnabled.isChecked) "On" else "Off; settings stored"} · ${clickLockPayload.text.toString().ifBlank { "No commands" }} · " +
                (if (clickLockHoldBetween.isChecked) "holds between touches" else "holds only while touching") +
                (if (clickLockSensitivity.text.isNotBlank()) " · locked sensitivity ${clickLockSensitivity.text}" else "") +
                if (clickLockMediumGrowth.text.isNotBlank())
                    " · locked Medium growth ${clickLockMediumGrowth.text}${if (!useGrowth.isChecked || !clickLockEnabled.isChecked) " (stored, inactive)" else ""}" else ""
        }
        lockGesture.describe = {
            "Tap ≤ ${clickLockTapMax.text} ms / ${clickLockTapMovement.text} px · gap ${clickLockGap.text} ms · hold ${clickLockHold.text} ms · tap guard ${if (clickLockHoldOffStages.isChecked) "on" else "off"}"
        }
        // Keep the everyday actions ahead of sensor tuning and library management.
        container.removeView(detection.root)
        container.addView(detection.root)
        container.removeView(savedSetups.root)
        container.addView(savedSetups.root)

        fun updateModeVisibility(position: Int) {
            twoStateActions.root.visibility = if (position == 0) View.GONE else View.VISIBLE
            twoStateDetectionContainer.visibility = if (position == 0) View.GONE else View.VISIBLE
            manualSensorContainer.visibility = if (position == 2) View.GONE else View.VISIBLE
            manualTwoThresholdContainer.visibility = if (position == 1) View.VISIBLE else View.GONE
            calibratedThresholdContainer.visibility = if (position == 2) View.VISIBLE else View.GONE
            threeStageContainer.visibility = if (position == 0) View.VISIBLE else View.GONE
            threeStageDetectionContainer.visibility = if (position == 0) View.VISIBLE else View.GONE
            manualProfileContainer.visibility = if (position == 2) View.GONE else View.VISIBLE
            sections.refresh()
        }
        mode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                updateModeVisibility(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        updateModeVisibility(mode.selectedItemPosition)
        // Observe field edits without replacing widgets or changing their text/checked state.
        fun watch(view: View) {
            when (view) {
                is EditText -> view.doAfterTextChanged { sections.refresh() }
                is CheckBox -> view.setOnCheckedChangeListener { _, _ -> sections.refresh() }
                is Spinner -> {
                    val previous = view.onItemSelectedListener
                    view.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(parent: AdapterView<*>?, child: View?, position: Int, id: Long) {
                            previous?.onItemSelected(parent, child, position, id)
                            sections.refresh()
                        }
                        override fun onNothingSelected(parent: AdapterView<*>?) {
                            previous?.onNothingSelected(parent)
                        }
                    }
                }
            }
            if (view is ViewGroup && view !is Spinner) view.children.forEach(::watch)
        }
        listOf(commonAim, aimingDetails.root, twoStateActions.root, detection.root, threeStageContainer).forEach(::watch)
        // aimOutput sits outside those groups; retain its existing visibility listener.
        sections.refresh()

        return TouchAimComponents(
            mode = mode,
            currentCalibration = currentCalibration,
            calibrateButton = calibrateButton,
            savedCalibrationsButton = savedCalibrationsButton,
            rerunButton = rerunButton,
            saveManualProfileButton = saveManualProfileButton,
            manageManualProfilesButton = manageManualProfilesButton,
            aimOutput = aimOutput,
            useSize = useSize,
            useMajor = useMajor,
            useMinor = useMinor,
            sizeScale = sizeScale,
            smoothing = smoothing,
            lowThreshold = lowThreshold,
            mediumThreshold = mediumThreshold,
            highThreshold = highThreshold,
            hysteresis = hysteresis,
            lowPayload = lowPayload,
            mediumPayload = mediumPayload,
            highPayload = highPayload,
            lowAction = lowAction,
            mediumAction = mediumAction,
            highAction = highAction,
            keepLowerHolds = keepLowerHolds,
            aimOnlyTuning = aimOnlyTuning,
            lowTuning = lowTuning,
            mediumTuning = mediumTuning,
            highTuning = highTuning,
            stickFullSpeed = stickFullSpeed,
            invertY = invertY,
            useResponseCurve = useResponseCurve,
            stickUsesTouchPosition = stickUsesTouchPosition,
            stickFullDisplacement = stickFullDisplacement,
            stickDeadzone = stickDeadzone,
            aimPayload = aimPayload,
            shootPayload = shootPayload,
            keepAimPayload = keepAimPayload,
            shootSensitivity = shootSensitivity,
            shootBehavior = shootBehavior,
            shootOnThreshold = shootOnThreshold,
            shootOffThreshold = shootOffThreshold,
            manualShootOnThreshold = manualShootOnThreshold,
            manualShootOffThreshold = manualShootOffThreshold,
            twoStateSmoothing = twoStateSmoothing,
            enterConfirmationMs = enterConfirmationMs,
            returnConfirmationMs = returnConfirmationMs,
            contact = contact
        )
    }

    private fun largeActionButton(container: LinearLayout, label: String): Button = Button(context).apply {
        text = label
        textSize = 18f
        minHeight = (58 * context.resources.displayMetrics.density).roundToInt()
        isAllCaps = false
        container.addView(
            this,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8 }
        )
    }

    private fun promptSaveStickDirectionalProfile() {
        if (model.directionalMode == model.stickPlusMode) {
            Toast.makeText(
                context,
                "Choose Directional/WASD mode or Stick+ mode before saving a stick profile.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val modeLabel = if (model.directionalMode) "WASD" else "Stick+"
        val input = EditText(context).apply {
            hint = "Profile name"
            setText(model.name.ifBlank { "$modeLabel settings" })
            selectAll()
        }
        AlertDialog.Builder(context)
            .setTitle("Save $modeLabel profile")
            .setMessage(
                "Saves Up, Down, Left, and Right commands plus every Regular Boost and Super Boost " +
                    "command and threshold. It does not save the stick's size, position, LS/RS " +
                    "payload, sensitivity, auto-center, or Linear/Response Curve type."
            )
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val profile = model.captureStickDirectionalProfile(
                    UUID.randomUUID().toString(),
                    input.text.toString(),
                    System.currentTimeMillis()
                )
                if (profile == null) {
                    Toast.makeText(context, "These stick directional settings are invalid.", Toast.LENGTH_LONG).show()
                } else {
                    val result = StickDirectionalProfileStore.save(context, profile)
                    Toast.makeText(
                        context,
                        result.error ?: "Saved \"${result.profile?.name}\"",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showStickDirectionalProfileList(propertyDialog: AlertDialog) {
        val profiles = StickDirectionalProfileStore.list(context)
        if (profiles.isEmpty()) {
            AlertDialog.Builder(context)
                .setTitle("Stick directional profiles")
                .setMessage("No Stick+ or WASD profiles have been saved yet.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val labels = profiles.map { "${it.name} — ${it.mode.displayName()}" }
        var listDialog: AlertDialog? = null
        listDialog = AlertDialog.Builder(context)
            .setTitle("Stick directional profiles")
            .setItems(labels.toTypedArray()) { _, index ->
                showStickDirectionalProfileActions(profiles[index], propertyDialog, listDialog)
            }
            .setNegativeButton("Back", null)
            .show()
    }

    private fun showStickDirectionalProfileActions(
        profile: StickDirectionalProfile,
        propertyDialog: AlertDialog,
        listDialog: AlertDialog?
    ) {
        val modeLabel = profile.mode.displayName()
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }
        var actionDialog: AlertDialog? = null
        fun finishApply() {
            onPropertiesUpdated()
            actionDialog?.dismiss()
            listDialog?.dismiss()
            propertyDialog.dismiss()
            reopenPropertySheet()
        }
        largeActionButton(actions, "Apply commands only").setOnClickListener {
            if (profile.applyCommandsTo(model)) {
                finishApply()
            } else {
                Toast.makeText(context, profile.validationError() ?: "This profile cannot be applied.", Toast.LENGTH_LONG).show()
            }
        }
        largeActionButton(actions, "Apply and switch to $modeLabel").setOnClickListener {
            if (profile.applyAndSwitchModeTo(model)) {
                finishApply()
            } else {
                Toast.makeText(context, profile.validationError() ?: "This profile cannot be applied.", Toast.LENGTH_LONG).show()
            }
        }
        largeActionButton(actions, "Rename").setOnClickListener {
            val input = EditText(context).apply { setText(profile.name); selectAll() }
            AlertDialog.Builder(context)
                .setTitle("Rename stick profile")
                .setView(input)
                .setPositiveButton("Rename") { _, _ ->
                    val result = StickDirectionalProfileStore.rename(
                        context,
                        profile,
                        input.text.toString(),
                        System.currentTimeMillis()
                    )
                    Toast.makeText(context, result.error ?: "Profile renamed", Toast.LENGTH_LONG).show()
                    if (result.succeeded) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        largeActionButton(actions, "Delete").setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Delete stick profile?")
                .setMessage("Sticks that already copied these settings will not change.")
                .setPositiveButton("Delete") { _, _ ->
                    val deleted = StickDirectionalProfileStore.delete(context, profile.id)
                    Toast.makeText(context, if (deleted) "Profile deleted" else "Could not delete profile", Toast.LENGTH_LONG).show()
                    if (deleted) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        actionDialog = AlertDialog.Builder(context)
            .setTitle(profile.name)
            .setMessage(
                "Commands only replaces all directional, Regular Boost, and Super Boost commands " +
                    "and thresholds while keeping this stick's current mode.\n\n" +
                    "Apply and switch also selects the saved $modeLabel mode. Both choices preserve " +
                    "the target stick's geometry, LS/RS payload, sensitivity, auto-center, and stick type."
            )
            .setView(ScrollView(context).apply { addView(actions) })
            .setNegativeButton("Back", null)
            .show()
    }

    private fun StickDirectionalProfileMode.displayName(): String = when (this) {
        StickDirectionalProfileMode.WASD -> "Directional/WASD"
        StickDirectionalProfileMode.STICK_PLUS -> "Stick+"
    }

    private fun promptSaveManualTouchAimProfile() {
        if (model.touchAimMode == TouchAimMode.CALIBRATED_TWO_STATE) {
            Toast.makeText(context, "Choose a manual TouchAim mode before saving a manual profile.", Toast.LENGTH_LONG).show()
            return
        }
        val input = EditText(context).apply {
            hint = "Profile name"
            setText(
                model.name.ifBlank {
                    if (model.touchAimMode == TouchAimMode.MANUAL_TWO_STATE) {
                        "Manual two-state"
                    } else {
                        "Manual three-stage"
                    }
                }
            )
            selectAll()
        }
        AlertDialog.Builder(context)
            .setTitle("Save manual TouchAim profile")
            .setMessage("Saves this manual mode's sensors, thresholds, aiming, and state actions. It does not save the control's size, position, or name.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val profile = model.captureManualTouchAimProfile(
                    UUID.randomUUID().toString(),
                    input.text.toString(),
                    System.currentTimeMillis()
                )
                if (profile == null) {
                    Toast.makeText(context, "These manual settings are incomplete or invalid.", Toast.LENGTH_LONG).show()
                } else {
                    val result = TouchAimManualProfileStore.save(context, profile)
                    Toast.makeText(
                        context,
                        result.error ?: "Saved \"${result.profile?.name}\"",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showManualTouchAimProfileList(propertyDialog: AlertDialog) {
        val profiles = TouchAimManualProfileStore.list(context)
        if (profiles.isEmpty()) {
            AlertDialog.Builder(context)
                .setTitle("Manual TouchAim profiles")
                .setMessage("No manual TouchAim profiles have been saved yet.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val labels = profiles.map { profile ->
            val mode = if (profile.mode == TouchAimMode.MANUAL_TWO_STATE) "Two-state" else "Three-stage"
            "${profile.name} — $mode"
        }
        var listDialog: AlertDialog? = null
        listDialog = AlertDialog.Builder(context)
            .setTitle("Manual TouchAim profiles")
            .setItems(labels.toTypedArray()) { _, index ->
                showManualTouchAimProfileActions(profiles[index], propertyDialog, listDialog)
            }
            .setNegativeButton("Back", null)
            .show()
    }

    private fun showManualTouchAimProfileActions(
        profile: TouchAimManualProfile,
        propertyDialog: AlertDialog,
        listDialog: AlertDialog?
    ) {
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }
        var actionDialog: AlertDialog? = null
        largeActionButton(actions, "Apply complete manual profile").setOnClickListener {
            if (profile.applyTo(model)) {
                onPropertiesUpdated()
                actionDialog?.dismiss()
                listDialog?.dismiss()
                propertyDialog.dismiss()
                reopenPropertySheet()
            } else {
                Toast.makeText(context, profile.validationError() ?: "This profile cannot be applied.", Toast.LENGTH_LONG).show()
            }
        }
        largeActionButton(actions, "Rename").setOnClickListener {
            val input = EditText(context).apply { setText(profile.name); selectAll() }
            AlertDialog.Builder(context)
                .setTitle("Rename manual profile")
                .setView(input)
                .setPositiveButton("Rename") { _, _ ->
                    val result = TouchAimManualProfileStore.rename(
                        context,
                        profile,
                        input.text.toString(),
                        System.currentTimeMillis()
                    )
                    Toast.makeText(context, result.error ?: "Profile renamed", Toast.LENGTH_LONG).show()
                    if (result.succeeded) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        largeActionButton(actions, "Delete").setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Delete manual profile?")
                .setMessage("Controls that already copied these settings will not change.")
                .setPositiveButton("Delete") { _, _ ->
                    val deleted = TouchAimManualProfileStore.delete(context, profile.id)
                    Toast.makeText(context, if (deleted) "Profile deleted" else "Could not delete profile", Toast.LENGTH_LONG).show()
                    if (deleted) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        actionDialog = AlertDialog.Builder(context)
            .setTitle(profile.name)
            .setMessage(
                "Applying switches this control to ${if (profile.mode == TouchAimMode.MANUAL_TWO_STATE) "Manual two-state" else "Manual three-stage"}. " +
                    "It replaces the aim settings, thresholds, payloads, and PRESS / HOLD / SHOOT behavior saved in this profile. " +
                    "The control's name, size, and position stay unchanged."
            )
            .setView(ScrollView(context).apply { addView(actions) })
            .setNegativeButton("Back", null)
            .show()
    }

    private fun promptSaveButtonAimProfile() {
        val input = EditText(context).apply {
            hint = "Profile name"
            setText(model.name.ifBlank { "Button Aim tuning" })
            selectAll()
        }
        AlertDialog.Builder(context)
            .setTitle("Save Button Aim profile")
            .setMessage(
                "Saves the complete Button Aim setup: Base and Alternate aiming feel, payloads, " +
                    "Hold behavior, timing, and one-shot settings. The button's name, size, position, " +
                    "and swipe setting are not included."
            )
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val profile = model.captureButtonAimProfile(
                    UUID.randomUUID().toString(),
                    input.text.toString(),
                    System.currentTimeMillis()
                )
                if (profile == null) {
                    Toast.makeText(context, "These Button Aim settings are invalid.", Toast.LENGTH_LONG).show()
                } else {
                    val result = ButtonAimProfileStore.save(context, profile)
                    Toast.makeText(
                        context,
                        result.error ?: "Saved \"${result.profile?.name}\"",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showButtonAimProfileList(propertyDialog: AlertDialog) {
        val profiles = ButtonAimProfileStore.list(context)
        if (profiles.isEmpty()) {
            AlertDialog.Builder(context)
                .setTitle("Button Aim profiles")
                .setMessage("No Button Aim profiles have been saved yet.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        var listDialog: AlertDialog? = null
        listDialog = AlertDialog.Builder(context)
            .setTitle("Button Aim profiles")
            .setItems(profiles.map(ButtonAimProfile::name).toTypedArray()) { _, index ->
                showButtonAimProfileActions(profiles[index], propertyDialog, listDialog)
            }
            .setNegativeButton("Back", null)
            .show()
    }

    private fun showButtonAimProfileActions(
        profile: ButtonAimProfile,
        propertyDialog: AlertDialog,
        listDialog: AlertDialog?
    ) {
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }
        var actionDialog: AlertDialog? = null
        val sizeDifference = max(
            kotlin.math.abs(model.w - profile.sourceControlWidthPx) / profile.sourceControlWidthPx,
            kotlin.math.abs(model.h - profile.sourceControlHeightPx) / profile.sourceControlHeightPx
        )
        largeActionButton(actions, "Apply aiming feel only").setOnClickListener {
            if (profile.applyAimTuningTo(model)) {
                turnOffConflictingButtonPlus()
                onPropertiesUpdated()
                actionDialog?.dismiss()
                listDialog?.dismiss()
                propertyDialog.dismiss()
                reopenPropertySheet()
            } else {
                Toast.makeText(context, profile.validationError() ?: "This profile cannot be applied.", Toast.LENGTH_LONG).show()
            }
        }
        largeActionButton(actions, "Apply complete profile").setOnClickListener {
            if (profile.applyCompleteTo(model)) {
                turnOffConflictingButtonPlus()
                onPropertiesUpdated()
                actionDialog?.dismiss()
                listDialog?.dismiss()
                propertyDialog.dismiss()
                reopenPropertySheet()
            } else {
                Toast.makeText(context, profile.validationError() ?: "This profile cannot be applied.", Toast.LENGTH_LONG).show()
            }
        }
        largeActionButton(actions, "Rename").setOnClickListener {
            val input = EditText(context).apply { setText(profile.name); selectAll() }
            AlertDialog.Builder(context)
                .setTitle("Rename Button Aim profile")
                .setView(input)
                .setPositiveButton("Rename") { _, _ ->
                    val result = ButtonAimProfileStore.rename(
                        context,
                        profile,
                        input.text.toString(),
                        System.currentTimeMillis()
                    )
                    Toast.makeText(context, result.error ?: "Profile renamed", Toast.LENGTH_LONG).show()
                    if (result.succeeded) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        largeActionButton(actions, "Delete").setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Delete Button Aim profile?")
                .setMessage("Buttons that already copied settings from this profile will not change.")
                .setPositiveButton("Delete") { _, _ ->
                    val deleted = ButtonAimProfileStore.delete(context, profile.id)
                    Toast.makeText(context, if (deleted) "Profile deleted" else "Could not delete profile", Toast.LENGTH_LONG).show()
                    if (deleted) {
                        actionDialog?.dismiss()
                        listDialog?.dismiss()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        val sizeWarning = if (sizeDifference > .25f) {
            "\n\nThis button is a substantially different size from the source. Touch-position stick mode may feel different."
        } else ""
        actionDialog = AlertDialog.Builder(context)
            .setTitle(profile.name)
            .setMessage(
                "Aiming feel only copies Base and Alternate output, sensitivity, curve, displacement, deadzone, origin, inversion, and haptics; this button's actions stay unchanged.\n\n" +
                    "Complete profile also replaces the Base payload, Hold behavior, payload timing, and all one-shot Alternate payload/timing settings.\n\n" +
                    "Either choice enables Button Aim and turns off Auto-Tap.$sizeWarning"
            )
            .setView(ScrollView(context).apply { addView(actions) })
            .setNegativeButton("Back", null)
            .show()
    }

    private fun showSavedCalibrationList(propertyDialog: AlertDialog) {
        val profiles = TouchAimCalibrationStore.list(context)
        if (profiles.isEmpty()) {
            AlertDialog.Builder(context)
                .setTitle("Saved TouchAim calibrations")
                .setMessage("No calibrations have been saved yet.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val labels = profiles.map { profile ->
            val current = if (model.touchAimMode == TouchAimMode.CALIBRATED_TWO_STATE &&
                profile.id == model.touchAimAppliedCalibrationId &&
                model.matchesAppliedCalibration(profile)) " — APPLIED" else ""
            "${profile.name} — ${profile.quality.name.lowercase().replaceFirstChar { it.uppercase() }}$current"
        }
        AlertDialog.Builder(context)
            .setTitle("Saved TouchAim calibrations")
            .setItems(labels.toTypedArray()) { _, index ->
                showCalibrationActions(profiles[index], propertyDialog)
            }
            .setNegativeButton("Back", null)
            .show()
    }

    private fun showCalibrationActions(
        profile: com.example.simplecontroller.model.TouchAimCalibrationProfile,
        propertyDialog: AlertDialog
    ) {
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }
        fun action(label: String, block: () -> Unit) {
            largeActionButton(actions, label).setOnClickListener { block() }
        }
        var actionDialog: AlertDialog? = null
        val applyButton = largeActionButton(actions, "Apply to this TouchAim")
        val allowUnreliableBestGuess =
            profile.quality == com.example.simplecontroller.model.TouchAimCalibrationQuality.UNRELIABLE
        applyButton.isEnabled = profile.isApplicable(allowUnreliableBestGuess)
        applyButton.setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Apply ${profile.name}?")
                .setMessage(
                    (when (profile.quality) {
                        com.example.simplecontroller.model.TouchAimCalibrationQuality.BORDERLINE ->
                            "Warning: this profile was rated Borderline. Validate it cautiously for accidental firing.\n\n"
                        com.example.simplecontroller.model.TouchAimCalibrationQuality.UNRELIABLE ->
                            "Warning: this is an experimental best guess rated Unreliable. Apply it only as a starting point, then edit the thresholds and smoothing cautiously.\n\n"
                        else -> ""
                    }) +
                        "Calibration only keeps this control's current aiming settings, sensitivities, payloads, and Shoot action. " +
                        "Apply all also replaces those settings, including stick origin, displacement, and deadzone, with the saved profile values."
                )
                .setPositiveButton("Calibration only") { _, _ ->
                    if (applyCalibrationDetectionOnly(profile)) finishCalibrationApply(actionDialog, propertyDialog)
                }
                .setNeutralButton("Apply all saved settings") { _, _ ->
                    if (profile.applyTo(model, allowUnreliableBestGuess)) {
                        finishCalibrationApply(actionDialog, propertyDialog)
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        action("Re-run this calibration") {
            actionDialog?.dismiss()
            propertyDialog.dismiss()
            (context as? MainActivity)?.startTouchAimCalibration(model.id, profile)
        }
        action("Rename") {
            val input = EditText(context).apply { setText(profile.name); selectAll() }
            AlertDialog.Builder(context)
                .setTitle("Rename calibration")
                .setView(input)
                .setPositiveButton("Rename") { _, _ ->
                    val result = TouchAimCalibrationStore.rename(
                        context,
                        profile.id,
                        input.text.toString(),
                        System.currentTimeMillis()
                    )
                    Toast.makeText(context, result.error ?: "Calibration renamed", Toast.LENGTH_LONG).show()
                    if (result.succeeded && model.touchAimAppliedCalibrationId == profile.id) {
                        model.touchAimAppliedCalibrationName = result.profile?.name.orEmpty()
                        onPropertiesUpdated()
                    }
                    actionDialog?.dismiss()
                    propertyDialog.dismiss()
                    reopenPropertySheet()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        action("Duplicate") {
            val input = EditText(context).apply {
                setText("${profile.name} copy")
                selectAll()
            }
            AlertDialog.Builder(context)
                .setTitle("Duplicate calibration")
                .setView(input)
                .setPositiveButton("Duplicate") { _, _ ->
                    val result = TouchAimCalibrationStore.duplicate(
                        context,
                        profile.id,
                        input.text.toString(),
                        System.currentTimeMillis()
                    )
                    Toast.makeText(context, result.error ?: "Calibration duplicated", Toast.LENGTH_LONG).show()
                    actionDialog?.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        action("Delete") {
            AlertDialog.Builder(context)
                .setTitle("Delete calibration?")
                .setMessage("The TouchAim control keeps its copied settings. Only the reusable saved calibration is deleted.")
                .setPositiveButton("Delete") { _, _ ->
                    val deleted = TouchAimCalibrationStore.delete(context, profile.id)
                    if (deleted && model.touchAimAppliedCalibrationId == profile.id) {
                        model.touchAimAppliedCalibrationId = ""
                        model.touchAimAppliedCalibrationName = ""
                        onPropertiesUpdated()
                    }
                    Toast.makeText(
                        context,
                        if (deleted) "Calibration deleted; control settings retained" else "Could not delete calibration",
                        Toast.LENGTH_LONG
                    ).show()
                    actionDialog?.dismiss()
                    propertyDialog.dismiss()
                    reopenPropertySheet()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        actionDialog = AlertDialog.Builder(context)
            .setTitle(profile.name)
            .setMessage(
                "${profile.quality.name.lowercase().replaceFirstChar { it.uppercase() }} — " +
                    "false activations ${(profile.estimatedFalseActivationRate * 100).roundToInt()}%, " +
                    "missed ${(profile.estimatedMissedActivationRate * 100).roundToInt()}%"
            )
            .setView(ScrollView(context).apply { addView(actions) })
            .setNegativeButton("Back", null)
            .show()
    }

    private fun finishCalibrationApply(actionDialog: AlertDialog?, propertyDialog: AlertDialog) {
        onPropertiesUpdated()
        actionDialog?.dismiss()
        propertyDialog.dismiss()
        reopenPropertySheet()
    }

    private fun applyCalibrationDetectionOnly(
        profile: com.example.simplecontroller.model.TouchAimCalibrationProfile
    ): Boolean {
        val allowUnreliableBestGuess =
            profile.quality == com.example.simplecontroller.model.TouchAimCalibrationQuality.UNRELIABLE
        if (!profile.isApplicable(allowUnreliableBestGuess)) {
            Toast.makeText(context, "This calibration is incomplete or invalid and cannot be applied.", Toast.LENGTH_LONG).show()
            return false
        }
        model.touchAimMode = TouchAimMode.CALIBRATED_TWO_STATE
        model.touchAimAppliedCalibrationId = profile.id
        model.touchAimAppliedCalibrationName = profile.name
        model.touchAimSensorTransforms = profile.sensors
        model.touchAimTwoStateSmoothing = profile.smoothing
        model.touchAimShootOnThreshold = profile.shootOnThreshold
        model.touchAimShootOffThreshold = profile.shootOffThreshold
        model.touchAimEnterShootConfirmationMs = profile.enterShootConfirmationMs
        model.touchAimReturnToAimConfirmationMs = profile.returnToAimConfirmationMs
        return true
    }

    private fun reopenPropertySheet() {
        (context as? MainActivity)
            ?.findViewById<FrameLayout>(R.id.canvas)
            ?.children
            ?.filterIsInstance<ControlView>()
            ?.firstOrNull { it.model.id == model.id }
            ?.post { reopenPropertySheetView() }
    }

    private fun reopenPropertySheetView() {
        (context as? MainActivity)
            ?.findViewById<FrameLayout>(R.id.canvas)
            ?.children
            ?.filterIsInstance<ControlView>()
            ?.firstOrNull { it.model.id == model.id }
            ?.showProps()
    }

    private fun addChoice(
        container: LinearLayout,
        label: String,
        choices: List<String>,
        selection: Int
    ): Spinner {
        container.addView(TextView(context).apply { text = label })
        return Spinner(context).apply {
            adapter = ArrayAdapter(context, R.layout.property_sheet_spinner_item, choices)
            setSelection(selection.coerceIn(choices.indices))
            container.addView(this)
            container.addView(createGap())
        }
    }

    private fun addActionChoice(container: LinearLayout, action: TouchStageAction): Spinner =
        addChoice(
            container,
            "Action",
            listOf("Press once", "Hold"),
            if (action == TouchStageAction.PRESS) 0 else 1
        )

    private fun addSensitivityField(
        container: LinearLayout,
        label: String,
        value: Float?,
        inheritMain: Boolean = false
    ): EditText {
        container.addView(TextView(context).apply { text = label })
        return EditText(context).apply {
            setText(value?.toString().orEmpty())
            hint = if (inheritMain) "Blank = main Sensitivity" else "0-5; e.g. 0.001"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true)
            doAfterTextChanged {
                val input = it.toString().trim()
                val parsed = input.toFloatOrNull()
                error = if (input.isNotEmpty() &&
                    (parsed == null || !parsed.isFinite() || parsed !in 0f..5f)) {
                    "Enter a number from 0 to 5, for example 0.001"
                } else null
            }
            container.addView(this)
            container.addView(createGap())
        }
    }

    private fun addTouchAimStageTuning(
        container: LinearLayout,
        sensitivity: Float?,
        confirmationMs: Long
    ): TouchAimStageTuningComponents {
        addSectionTitle(container, "Aiming")
        val sensitivityField = addSensitivityField(
            container, "Stage aim sensitivity (optional)", sensitivity, inheritMain = true
        )
        addSectionTitle(container, "When it can start")
        container.addView(TextView(context).apply { text = "Keep this stage detected for (ms, optional confirmation)" })
        val confirmationField = addTextField(
            container, confirmationMs.takeIf { it != 0L }?.toString().orEmpty(),
            "Blank or 0 = immediate", InputType.TYPE_CLASS_NUMBER
        ).apply {
            setSingleLine(true)
            doAfterTextChanged {
                val input = it.toString().trim()
                val parsed = input.toLongOrNull()
                error = if (input.isNotEmpty() && (parsed == null || parsed !in 0L..600_000L)) {
                    "Enter whole milliseconds from 0 to 600000"
                } else null
            }
        }
        return TouchAimStageTuningComponents(sensitivityField, confirmationField)
    }

    /** Per-stage latch and quick-rise options (Low/Medium/High only). */
    private fun addTouchAimStageOptions(
        container: LinearLayout,
        options: TouchAimStageOptions,
        sections: TouchAimEditorSections,
        clickLockEnabled: () -> Boolean
    ): TouchAimStageOptionComponents {
        container.addView(TextView(context).apply {
            text = "Require a quick squeeze: rise by at least (optional, blank = off)"
        })
        val quickRiseAmount = addTextField(
            container, options.quickRiseAmount?.let { "%.3f".format(it) }.orEmpty(),
            "Blank = off", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        ).apply { setSingleLine(true) }
        val riseTiming = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            container.addView(this)
        }
        val quickRiseWindow = addLongField(riseTiming, "...within (ms)", options.quickRiseWindowMs)
        sections.relevant(riseTiming) { (quickRiseAmount.text.toString().toFloatOrNull() ?: 0f) > 0f }
        container.addView(TextView(context).apply {
            text = "Only start when movement stays within (px, blank = off)"
        })
        val noStartPx = addTextField(
            container, options.noStartWhileMovingPx?.let { "%.1f".format(it) }.orEmpty(),
            "Blank = off", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        ).apply { setSingleLine(true) }
        val movementTiming = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            container.addView(this)
        }
        val noStartMs = addLongField(movementTiming, "...of every position in the last (ms)", options.noStartWhileMovingMs)
        movementTiming.addView(TextView(context).apply { text = "Blocks new starts only; a stage already on can stay on." })
        sections.relevant(movementTiming) { (noStartPx.text.toString().toFloatOrNull() ?: 0f) > 0f }
        addSectionTitle(container, "Holding and release")
        val latchUntilLift = addCheckBox(container, "Latch until lift", options.latchUntilLift)
        val lockLatch = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            container.addView(this)
        }
        val latchUntilClickLockOff = addCheckBox(
            lockLatch, "During click lock, latch until click lock is off", options.latchUntilClickLockOff
        )
        sections.relevant(lockLatch, clickLockEnabled)
        val toggleAcrossTouches = addCheckBox(
            container, "Stay on across touches (squeeze to this stage again to turn it off)", options.toggleAcrossTouches
        )
        val toggleDetails = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            container.addView(this)
        }
        val toggleHoldBetweenTouches = addCheckBox(
            toggleDetails, "Keep holding between touches", options.toggleHoldBetweenTouches
        )
        val toggleOffOnlyAtTouchStart = addCheckBox(
            toggleDetails, "Turn off only at the start of a touch", options.toggleOffOnlyAtTouchStart
        )
        val offWindowDetails = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            toggleDetails.addView(this)
        }
        val toggleOffWindow = addLongField(
            offWindowDetails, "...squeeze within (ms after touching down)", options.toggleOffWindowMs
        )
        sections.relevant(offWindowDetails) { toggleOffOnlyAtTouchStart.isChecked }
        toggleDetails.addView(TextView(context).apply {
            text = "Turn off by itself after not touching for (seconds, blank = never)"
        })
        val toggleOffAfterIdle = addTextField(
            toggleDetails, options.toggleOffAfterIdleMs?.let(::secondsText).orEmpty(),
            "Blank = never", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        ).apply {
            setSingleLine(true)
            doAfterTextChanged {
                val input = it.toString().trim()
                val seconds = input.toFloatOrNull()
                val minSeconds = TouchAimStageOptions.MIN_TOGGLE_IDLE_MS / 1000f
                val maxSeconds = TouchAimStageOptions.MAX_TOGGLE_IDLE_MS / 1000f
                error = if (input.isNotEmpty() &&
                    (seconds == null || !seconds.isFinite() || (seconds > 0f && seconds !in minSeconds..maxSeconds))
                ) {
                    "Enter seconds from ${secondsText(TouchAimStageOptions.MIN_TOGGLE_IDLE_MS)} to " +
                        "${maxSeconds.toInt()} (0 or blank = never)"
                } else null
            }
        }
        toggleDetails.addView(TextView(context).apply {
            text = "Turn back on if I keep squeezing for (ms, blank = never)"
        })
        val toggleRelatch = addTextField(
            toggleDetails, options.toggleRelatchHoldMs?.toString().orEmpty(),
            "Blank = never", InputType.TYPE_CLASS_NUMBER
        ).apply {
            setSingleLine(true)
            doAfterTextChanged {
                val input = it.toString().trim()
                val ms = input.toLongOrNull()
                error = if (input.isNotEmpty() &&
                    (ms == null || ms > TouchAimStageOptions.MAX_TOGGLE_RELATCH_MS)
                ) {
                    "Enter 1 to ${TouchAimStageOptions.MAX_TOGGLE_RELATCH_MS} ms (0 or blank = never)"
                } else null
            }
        }
        toggleDetails.addView(TextView(context).apply {
            text = "Each new squeeze to this stage turns it on or off. Relax below the stage before squeezing " +
                "again. Without Keep holding, it's held only while touching. With Turn off only at the start of a " +
                "touch, a squeeze turns it off only within that time after touching down, and it changes at most " +
                "once per touch, so relaxing and big turns can't turn it off. The timer starts when you lift and " +
                "stops when you touch again. With a turn-back-on time, a squeeze that turns it off brings it back " +
                "if you keep squeezing at this stage that long; relax or lift sooner to keep it off. Turning on is " +
                "always immediate. Latch until lift and the click-lock latch don't apply to this stage. " +
                "Release All, edit mode, page changes and leaving the app turn it off."
        })
        sections.relevant(toggleDetails) { toggleAcrossTouches.isChecked }
        return TouchAimStageOptionComponents(
            latchUntilLift, latchUntilClickLockOff, quickRiseAmount, quickRiseWindow, noStartPx, noStartMs,
            toggleAcrossTouches, toggleHoldBetweenTouches, toggleOffOnlyAtTouchStart, toggleOffWindow,
            toggleOffAfterIdle, toggleRelatch
        )
    }

    /** 5000 -> "5", 2500 -> "2.5". */
    private fun secondsText(ms: Long): String =
        if (ms % 1000L == 0L) (ms / 1000L).toString() else "%.1f".format(ms / 1000.0)

    private fun addLongField(container: LinearLayout, label: String, value: Long): EditText {
        container.addView(TextView(context).apply { text = label })
        return addTextField(container, value.toString(), label, InputType.TYPE_CLASS_NUMBER)
            .apply { setSingleLine(true) }
    }

    private fun saveTouchAimContactOptions(fields: TouchAimContactComponents) {
        fun EditText.longIn(fallback: Long, range: LongRange): Long =
            text.toString().trim().toLongOrNull()?.coerceIn(range) ?: fallback

        val easeOffText = fields.easeOffSmoothing.text.toString().trim()
        model.touchScoreEaseOffSmoothing = if (easeOffText.isEmpty()) null else
            easeOffText.toFloatOrNull()?.takeIf(Float::isFinite)?.coerceIn(0.05f, 1f)
                ?: model.touchScoreEaseOffSmoothing

        val previousGrowth = model.touchGrowth
        val lowGrowth = fields.lowGrowth.floatValue(previousGrowth.lowGrowth).coerceAtLeast(0f)
        val mediumGrowth = max(fields.mediumGrowth.floatValue(previousGrowth.mediumGrowth), lowGrowth + 0.01f)
        val highGrowth = max(fields.highGrowth.floatValue(previousGrowth.highGrowth), mediumGrowth + 0.01f)
        model.touchGrowth = TouchAimGrowthSettings(
            enabled = fields.useGrowth.isChecked,
            settleMs = fields.growthSettle.longIn(previousGrowth.settleMs, 0L..TouchAimGrowthSettings.MAX_SETTLE_MS),
            lowGrowth = lowGrowth,
            mediumGrowth = mediumGrowth,
            highGrowth = highGrowth
        )

        fun readStage(inputs: TouchAimStageOptionComponents, previous: TouchAimStageOptions): TouchAimStageOptions {
            val riseText = inputs.quickRiseAmount.text.toString().trim()
            val parsedRise = riseText.toFloatOrNull()?.takeIf(Float::isFinite)
            val rise = when {
                riseText.isEmpty() -> null
                parsedRise == null -> previous.quickRiseAmount // unreadable entry keeps the old value
                parsedRise > 0f -> parsedRise
                else -> null // 0 or less turns it off
            }
            val moveText = inputs.noStartWhileMovingPx.text.toString().trim()
            val parsedMove = moveText.toFloatOrNull()?.takeIf(Float::isFinite)
            val noStartPx = when {
                moveText.isEmpty() -> null
                parsedMove == null -> previous.noStartWhileMovingPx // unreadable entry keeps the old value
                parsedMove > 0f -> parsedMove.coerceAtMost(TouchAimStageOptions.MAX_NO_START_MOVEMENT_PX)
                else -> null // 0 or less turns it off
            }
            val idleText = inputs.toggleOffAfterIdleSeconds.text.toString().trim()
            val idleSeconds = idleText.toFloatOrNull()?.takeIf(Float::isFinite)
            val idleMs = when {
                idleText.isEmpty() -> null
                idleSeconds == null -> previous.toggleOffAfterIdleMs // unreadable entry keeps the old value
                idleSeconds > 0f -> (idleSeconds * 1000f).roundToInt().toLong().coerceIn(
                    TouchAimStageOptions.MIN_TOGGLE_IDLE_MS, TouchAimStageOptions.MAX_TOGGLE_IDLE_MS
                )
                else -> null // 0 or less turns it off
            }
            val relatchText = inputs.toggleRelatchHoldMs.text.toString().trim()
            val parsedRelatch = relatchText.toLongOrNull()
            val relatchMs = when {
                relatchText.isEmpty() -> null
                parsedRelatch == null -> previous.toggleRelatchHoldMs // unreadable entry keeps the old value
                parsedRelatch > 0L -> parsedRelatch.coerceAtMost(TouchAimStageOptions.MAX_TOGGLE_RELATCH_MS)
                else -> null // 0 turns it off
            }
            return TouchAimStageOptions(
                latchUntilLift = inputs.latchUntilLift.isChecked,
                latchUntilClickLockOff = inputs.latchUntilClickLockOff.isChecked,
                quickRiseAmount = rise,
                quickRiseWindowMs = inputs.quickRiseWindowMs.longIn(
                    previous.quickRiseWindowMs, 1L..TouchAimStageOptions.MAX_QUICK_RISE_WINDOW_MS
                ),
                noStartWhileMovingPx = noStartPx,
                noStartWhileMovingMs = inputs.noStartWhileMovingMs.longIn(
                    previous.noStartWhileMovingMs, 1L..TouchAimStageOptions.MAX_NO_START_WHILE_MOVING_MS
                ),
                toggleAcrossTouches = inputs.toggleAcrossTouches.isChecked,
                toggleHoldBetweenTouches = inputs.toggleHoldBetweenTouches.isChecked,
                toggleOffOnlyAtTouchStart = inputs.toggleOffOnlyAtTouchStart.isChecked,
                toggleOffWindowMs = inputs.toggleOffWindowMs.longIn(
                    previous.toggleOffWindowMs, 1L..TouchAimStageOptions.MAX_TOGGLE_OFF_WINDOW_MS
                ),
                toggleOffAfterIdleMs = idleMs,
                toggleRelatchHoldMs = relatchMs
            )
        }
        model.touchLowOptions = readStage(fields.lowOptions, model.touchLowOptions)
        model.touchMediumOptions = readStage(fields.mediumOptions, model.touchMediumOptions)
        model.touchHighOptions = readStage(fields.highOptions, model.touchHighOptions)

        val previousLock = model.touchAimClickLock
        val lockedGrowthText = fields.clickLockMediumGrowth.text.toString().trim()
        val lockedMediumGrowth = if (lockedGrowthText.isEmpty()) null else
            lockedGrowthText.toFloatOrNull()?.takeIf(Float::isFinite)
                ?.coerceIn(0f, TouchAimClickLockSettings.MAX_LOCKED_GROWTH)
                ?: previousLock.lockedMediumGrowth // unreadable entry keeps the old value
        model.touchAimClickLock = TouchAimClickLockSettings(
            enabled = fields.clickLockEnabled.isChecked,
            payload = fields.clickLockPayload.text.toString().trim()
                .take(TouchAimClickLockSettings.MAX_PAYLOAD_LENGTH),
            holdBetweenTouches = fields.clickLockHoldBetween.isChecked,
            tapMaxMs = fields.clickLockTapMax.longIn(previousLock.tapMaxMs, 20L..TouchAimClickLockSettings.MAX_TIMING_MS),
            tapMaxMovementPx = fields.clickLockTapMovement.floatValue(previousLock.tapMaxMovementPx)
                .coerceIn(1f, TouchAimClickLockSettings.MAX_MOVEMENT_PX),
            secondTapGapMs = fields.clickLockGap.longIn(previousLock.secondTapGapMs, 20L..TouchAimClickLockSettings.MAX_TIMING_MS),
            holdToLockMs = fields.clickLockHold.longIn(previousLock.holdToLockMs, 0L..TouchAimClickLockSettings.MAX_TIMING_MS),
            holdOffStagesDuringTaps = fields.clickLockHoldOffStages.isChecked,
            lockedMediumGrowth = lockedMediumGrowth,
            // Blank turns it off; an unreadable or out-of-range entry keeps the old value.
            lockedSensitivity = parseOptionalSensitivityInput(
                fields.clickLockSensitivity.text.toString(), previousLock.lockedSensitivity
            )
        )

        // Latches, toggles and click lock share outputs through the reversible stage path, so every
        // stage and the lock command must be releasable. Report it now instead of only at touch time.
        val lock = model.touchAimClickLock
        val usesSharedPath = lock.enabled ||
            listOf(model.touchLowOptions, model.touchMediumOptions, model.touchHighOptions)
                .any { it.latchUntilLift || it.latchUntilClickLockOff || it.toggleAcrossTouches }
        val problem = when {
            lock.enabled && lock.payload.isNotBlank() ->
                ButtonAimPayloadPolicy.stateValidationError(lock.payload)?.let { "Click lock command: $it" }
            else -> null
        } ?: if (usesSharedPath) {
            listOf(model.touchLowPayload, model.touchMediumPayload, model.touchHighPayload)
                .firstNotNullOfOrNull(ButtonAimPayloadPolicy::stateValidationError)
                ?.let { "Latch/toggle/click lock stage commands: $it" }
        } else null
        problem?.let { Toast.makeText(context, "TouchAim: $it", Toast.LENGTH_LONG).show() }
    }

    private fun addDecimalField(
        container: LinearLayout,
        label: String,
        value: Float
    ): EditText {
        container.addView(TextView(context).apply { text = label })
        return EditText(context).apply {
            setText("%.3f".format(value))
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            container.addView(this)
            container.addView(createGap())
        }
    }

    private fun addCommandField(
        container: LinearLayout,
        label: String,
        value: String
    ): EditText {
        container.addView(TextView(context).apply { text = label })
        return EditText(context).apply {
            setText(value)
            hint = "Comma-separated commands"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            container.addView(this)
            container.addView(createGap())
        }
    }
    
    /**
     * Add standard text field
     */
    private fun addTextField(
        container: LinearLayout,
        initialValue: String,
        hint: String,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        visible: Boolean = true
    ): EditText {
        return EditText(context).apply {
            setText(initialValue)
            this.hint = hint
            this.inputType = inputType
            visibility = if (visible) View.VISIBLE else View.GONE
            container.addView(this)
            container.addView(createGap())
        }
    }
    
    /**
     * Add standard checkbox
     */
    private fun addCheckBox(
        container: LinearLayout,
        text: String,
        isChecked: Boolean,
        visible: Boolean = true,
        tag: String? = null
    ): CheckBox {
        return CheckBox(context).apply {
            this.text = text
            this.isChecked = isChecked
            visibility = if (visible) View.VISIBLE else View.GONE
            if (tag != null) this.tag = tag
            container.addView(this)
            container.addView(createGap())
        }
    }
    
    /**
     * Setup mutually exclusive checkboxes
     */
    private fun setupMutuallyExclusiveOptions(
        option1: CheckBox,
        option2: CheckBox,
        onChanged: () -> Unit = {}
    ) {
        option1.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && option2.isChecked) {
                option2.isChecked = false
            }
            onChanged()
        }
        
        option2.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && option1.isChecked) {
                option1.isChecked = false
            }
            onChanged()
        }
    }
    
    /**
     * Add width and height sliders
     */
    private fun addSizeControls(container: LinearLayout): Pair<SeekBar, SeekBar> {
        // Determine max size based on control type - touchpads can be much larger
        val maxSize = if (
            model.type == ControlType.TOUCHPAD || model.type == ControlType.TOUCH_AIM
        ) 1200 else 600
        
        // Width control
        val widthText = TextView(context)
        val widthSeek = addSeekBarWithLabel(
            container, 
            "Width: ${model.w.roundToInt()} px",
            maxSize,
            model.w.roundToInt().coerceIn(40, maxSize),
            { "Width: $it px" },
            widthText
        )
        
        // Height control
        val heightText = TextView(context)
        val heightSeek = addSeekBarWithLabel(
            container, 
            "Height: ${model.h.roundToInt()} px",
            maxSize,
            model.h.roundToInt().coerceIn(40, maxSize),
            { "Height: $it px" },
            heightText
        )
        
        return Pair(widthSeek, heightSeek)
    }
    
    /**
     * Add a seekbar with a label that updates
     */
    private fun addSeekBarWithLabel(
        container: LinearLayout,
        initialLabelText: String,
        maxValue: Int,
        initialProgress: Int,
        labelUpdater: (Int) -> String,
        textView: TextView? = null
    ): SeekBar {
        // Create label if not provided
        val label = textView ?: TextView(context)
        container.addView(label)
        label.text = initialLabelText
        
        // Create seekbar
        val seekBar = SeekBar(context).apply {
            max = maxValue
            progress = initialProgress
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    label.text = labelUpdater(p)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        
        container.addView(seekBar)
        container.addView(createGap())
        
        return seekBar
    }
    
    /**
     * Add payload control with autocomplete
     */
    private fun addPayloadControl(
        container: LinearLayout,
        initialValue: String = model.payload,
        fieldHint: String = "payload (comma-sep)"
    ): AutoCompleteTextView {
        return AutoCompleteTextView(context).apply {
            hint = fieldHint
            setText(initialValue)
            inputType = InputType.TYPE_TEXT_FLAG_CAP_WORDS
            
            // Set up autocomplete suggestions
            val suggestions = arrayOf(
                "A_PRESSED", "B_PRESSED", "X_PRESSED", "Y_PRESSED",
                "START", "SELECT", "UP", "DOWN", "LEFT", "RIGHT",
                "X360A", "X360B", "X360X", "X360Y",
                "X360LB", "X360RB", "X360START", "X360BACK",
                "X360UP", "X360DOWN", "X360LEFT", "X360RIGHT",
                "X360LS", "X360RS",
                "CAMERA_FOLLOW", "RELEASE_ALL"
            )
            setAdapter(
                ArrayAdapter(
                    context,
                    android.R.layout.simple_dropdown_item_1line,
                    suggestions
                )
            )
            
            container.addView(this)
        }
    }
    
    /**
     * Add directional controls UI with threshold sliders and command fields
     */
    private fun addDirectionalCommandsUI(container: LinearLayout) {
        addSectionTitle(container, "Directional Commands")
        
        // Basic direction commands
        addLabeledTextField(container, "Up command:", model.upCommand, "W", "up_command")
        addLabeledTextField(container, "Down command:", model.downCommand, "S", "down_command")
        addLabeledTextField(container, "Left command:", model.leftCommand, "A", "left_command")
        addLabeledTextField(container, "Right command:", model.rightCommand, "D", "right_command")
        container.addView(createGap(16))
        
        // Thresholds and a single-action clear for boost commands only.
        addSectionTitle(container, "Boost thresholds")
        largeActionButton(container, "Clear all boost commands").setOnClickListener {
            listOf(
                "up_boost", "down_boost", "left_boost", "right_boost",
                "up_super_boost", "down_super_boost", "left_super_boost", "right_super_boost",
                "extended_outer_up_command", "extended_outer_down_command",
                "extended_outer_left_command", "extended_outer_right_command"
            ).forEach { tag -> container.findViewWithTag<EditText>(tag)?.setText("") }
        }
        container.addView(TextView(context).apply {
            text = "Clears Regular, Super and Outer boost commands. Movement commands and all threshold distances stay unchanged. Tap Save to keep the changes."
        })
        addThresholdControl(
            container, 
            "Regular Boost threshold:", 
            model.boostThreshold, 
            "boost_threshold"
        )
        
        addThresholdControl(
            container, 
            "Super Boost threshold:", 
            model.superBoostThreshold, 
            "super_boost_threshold", 
            "boost_threshold"
        )

        addExtendedBoostUI(container)
        
        // Regular boost commands
        addSectionTitle(container, "Regular Boost Commands")
        addLabeledTextField(container, "Up boost command:", model.upBoostCommand, "W,SHIFT", "up_boost")
        addLabeledTextField(container, "Down boost command:", model.downBoostCommand, "S,CTRL", "down_boost")
        addLabeledTextField(container, "Left boost command:", model.leftBoostCommand, "A,SHIFT", "left_boost")
        addLabeledTextField(container, "Right boost command:", model.rightBoostCommand, "D,SHIFT", "right_boost")
        container.addView(createGap(16))
        
        // Super boost commands
        addSectionTitle(container, "Super Boost Commands")
        addLabeledTextField(container, "Up super boost command:", model.upSuperBoostCommand, "W,SHIFT,SPACE", "up_super_boost")
        addLabeledTextField(container, "Down super boost command:", model.downSuperBoostCommand, "S,CTRL,SPACE", "down_super_boost")
        addLabeledTextField(container, "Left super boost command:", model.leftSuperBoostCommand, "A,SHIFT,SPACE", "left_super_boost")
        addLabeledTextField(container, "Right super boost command:", model.rightSuperBoostCommand, "D,SHIFT,SPACE", "right_super_boost")
    }

    private fun addExtendedBoostUI(container: LinearLayout) {
        val settings = model.extendedBoost
        val enabled = addCheckBox(
            container, "Use extended Boost thresholds", settings.enabled,
            tag = "extended_boost_enabled"
        )
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (settings.enabled) View.VISIBLE else View.GONE
        }
        container.addView(details)
        enabled.setOnCheckedChangeListener { _, checked ->
            details.visibility = if (checked) View.VISIBLE else View.GONE
        }
        details.addView(TextView(context).apply {
            text = "Distance from stick center: 1.00 is the edge; values above 1.00 require moving outside the stick. Turn Swipe off for this setup."
        })
        val mode = addChoice(
            details, "Extended Boost behavior",
            listOf("Replace Regular and Super thresholds", "Add an Outer Boost stage"),
            if (settings.mode == ExtendedBoostMode.REPLACE_THRESHOLDS) 0 else 1
        ).apply { tag = "extended_boost_mode" }

        val replacement = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        details.addView(replacement)
        addSectionTitle(replacement, "Regular Boost distance by direction")
        addDirectionalThresholdControls(replacement, "extended_regular", settings.regular)
        addSectionTitle(replacement, "Super Boost distance by direction")
        addDirectionalThresholdControls(replacement, "extended_super", settings.superBoost)

        val outer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        details.addView(outer)
        addSectionTitle(outer, "Outer Boost distance by direction")
        addDirectionalThresholdControls(outer, "extended_outer", settings.outer)
        outer.addView(TextView(context).apply {
            text = "Outer commands: leave one blank to keep that direction's Super Boost command."
        })
        addLabeledTextField(outer, "Up outer command:", settings.outerCommands.up, "", "extended_outer_up_command")
        addLabeledTextField(outer, "Down outer command:", settings.outerCommands.down, "", "extended_outer_down_command")
        addLabeledTextField(outer, "Left outer command:", settings.outerCommands.left, "", "extended_outer_left_command")
        addLabeledTextField(outer, "Right outer command:", settings.outerCommands.right, "", "extended_outer_right_command")
        val updateMode = {
            replacement.visibility = if (mode.selectedItemPosition == 0) View.VISIBLE else View.GONE
            outer.visibility = if (mode.selectedItemPosition == 1) View.VISIBLE else View.GONE
        }
        mode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateMode()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        updateMode()
    }

    private fun addDirectionalThresholdControls(
        container: LinearLayout, prefix: String, thresholds: DirectionalThresholds
    ) {
        listOf(
            Triple("Up", thresholds.up, "up"), Triple("Down", thresholds.down, "down"),
            Triple("Left", thresholds.left, "left"), Triple("Right", thresholds.right, "right")
        ).forEach { (label, value, direction) ->
            addThresholdControl(container, "$label distance:", value, "${prefix}_$direction", maxValue = 5f)
        }
    }
    
    /**
     * Add a section title
     */
    private fun addSectionTitle(container: LinearLayout, title: String) {
        sheetStyle.sectionTitle(container, title)
    }
    
    /**
     * Add a labeled text field
     */
    private fun addLabeledTextField(
        container: LinearLayout,
        labelText: String,
        value: String,
        hint: String,
        tag: String
    ) {
        container.addView(TextView(context).apply { text = labelText })
        container.addView(EditText(context).apply {
            setText(value)
            this.hint = hint
            this.tag = tag
        })
        container.addView(createGap())
    }
    
    /**
     * Add a threshold control with slider and direct input
     */
    private fun addThresholdControl(
        container: LinearLayout,
        labelText: String,
        currentValue: Float,
        tagPrefix: String,
        referenceThresholdTag: String? = null,
        maxValue: Float = 1f
    ) {
        container.addView(TextView(context).apply { text = labelText })
        
        // Row to hold the slider and input
        val thresholdRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        
        // Text showing current value
        val thresholdText = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_VERTICAL
                marginEnd = 8
            }
            tag = "${tagPrefix}_text"
        }
        
        // Direct edit field
        val thresholdEdit = EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                width = sheetStyle.dp(92)
                gravity = Gravity.CENTER_VERTICAL
            }
            
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("%.2f".format(currentValue))
            tag = "${tagPrefix}_edit"
        }
        
        // Create the slider
        val thresholdSeek = SeekBar(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,  // 0 width with weight means "take remaining space"
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { weight = 1f }
            
            max = ((maxValue - 0.1f) * 100).roundToInt()
            progress = ((currentValue - 0.1f) * 100).roundToInt().coerceIn(0, max)
            tag = tagPrefix
            
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val value = 0.1f + (p / 100f)
                    thresholdText.text = "%.2f".format(value)
                    thresholdEdit.setText("%.2f".format(value))
                    
                    // Handle relationship with reference threshold if needed
                    handleThresholdRelationship(container, tagPrefix, referenceThresholdTag, value)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        
        // Set initial text value
        thresholdText.text = "%.2f".format(0.1f + (thresholdSeek.progress / 100f))
        
        // Add update handler for direct editing
        setupThresholdDirectEdit(thresholdEdit, thresholdSeek, container, tagPrefix, referenceThresholdTag, maxValue)
        
        // Add all components to the row
        thresholdRow.addView(thresholdText)
        thresholdRow.addView(thresholdSeek)
        thresholdRow.addView(thresholdEdit)
        
        // Add the row to the container
        container.addView(thresholdRow)
        container.addView(createGap(16))
    }
    
    /**
     * Handle relationship between threshold controls
     */
    private fun handleThresholdRelationship(
        container: LinearLayout,
        tagPrefix: String,
        referenceThresholdTag: String?,
        value: Float
    ) {
        if (tagPrefix == "super_boost_threshold" && referenceThresholdTag != null) {
            val regularThreshold = container.findViewWithTag<SeekBar>(referenceThresholdTag)
            if (regularThreshold != null && value <= 0.1f + (regularThreshold.progress / 100f)) {
                regularThreshold.progress = ((value - 0.15f) * 100).toInt().coerceIn(0, 90)
            }
        }
    }
    
    /**
     * Setup direct editing for threshold controls
     */
    private fun setupThresholdDirectEdit(
        edit: EditText,
        seekBar: SeekBar,
        container: LinearLayout,
        tagPrefix: String,
        referenceThresholdTag: String?,
        maxValue: Float
    ) {
        edit.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                try {
                    val value = edit.text.toString().toFloat()
                    val validValue = value.coerceIn(0.1f, maxValue)
                    val progress = ((validValue - 0.1f) * 100).roundToInt().coerceIn(0, seekBar.max)
                    seekBar.progress = progress
                    
                    // Handle relationships between thresholds if needed
                    handleThresholdRelationship(container, tagPrefix, referenceThresholdTag, validValue)
                } catch (e: NumberFormatException) {
                    // Reset to current slider value if invalid input
                    edit.setText("%.2f".format(0.1f + (seekBar.progress) / 100f))
                }
            }
        }
    }
    
    /**
     * Save all properties from UI components to the model
     */
    private fun saveProperties(components: UIComponents) {
        model.excludeFromCameraFollow = components.excludeFromCameraFollow.isChecked
        if (model.type == ControlType.BUTTON &&
            (components.pageAction?.action?.selectedItemPosition ?: 0) == PageAction.NONE.ordinal &&
            isCameraFollowPayload(components.payloadField.text.toString())) {
            val value = components.cameraFollowStrength?.text?.toString()?.toFloatOrNull()
            val strength = value?.takeIf { it.isFinite() }?.let(::cameraFollowStrengthPercent)
                ?: model.cameraFollowStrengthPercent
            model.cameraFollowStrengthPercent = strength
            val gameMouse = components.cameraFollowGameMouse?.isChecked ?: model.cameraFollowGameMouse
            model.cameraFollowGameMouse = gameMouse
            UdpClient.setCameraFollowGameMouse(gameMouse)
            UdpClient.setCameraFollowStrength(strength)
        }
        // Save common properties
        model.name = components.nameField.text.toString()
        model.w = components.widthSeek.progress.toFloat().coerceAtLeast(40f)
        model.h = components.heightSeek.progress.toFloat().coerceAtLeast(40f)
        model.payload = components.payloadField.text.toString().trim()
        if (model.type == ControlType.BUTTON &&
            model.name.isBlank() &&
            model.payload.startsWith("CAMERA_FOLLOW", ignoreCase = true)
        ) {
            model.name = "Camera Follow"
        }
        if (model.type == ControlType.BUTTON &&
            model.name.isBlank() &&
            model.payload.equals("RELEASE_ALL", ignoreCase = true)
        ) {
            model.name = "Release All"
        }
        
        // Button-specific properties
        if (model.type == ControlType.BUTTON) {
            model.holdToggle = components.holdToggle.isChecked
            model.holdDurationMs = components.holdDurationField.text.toString().toLongOrNull() ?: 400L
            val autoTapRequested = components.autoTapEnabled.isChecked
            val autoTapBlockedByAim = components.buttonAim?.enabled?.isChecked == true ||
                components.buttonDirectional?.enabled?.isChecked == true ||
                components.buttonPlus?.enabled?.isChecked == true
            val autoTapPayloadError = autoTapUnsupportedPayloadReason(model.payload)
            model.autoTapEnabled = autoTapRequested && !autoTapBlockedByAim &&
                autoTapPayloadError == null
            model.autoTapIntervalMs = components.autoTapIntervalMs.text.toString()
                .toLongOrNull()
                ?.coerceAtLeast(ButtonAutoTapController.MIN_INTERVAL_MS)
                ?: model.autoTapIntervalMs
            if (autoTapRequested && (autoTapBlockedByAim || autoTapPayloadError != null)) {
                Toast.makeText(
                    context,
                    autoTapPayloadError
                        ?: "Toggle auto-tap is unavailable with Button Aim, Button+ or directional button inputs.",
                    Toast.LENGTH_LONG
                ).show()
            }
            model.swipeActivate = components.swipeActivate.isChecked
            components.buttonAim?.let(::saveButtonAimProperties)
            components.buttonDirectional?.let(::saveButtonDirectionalProperties)
            model.macroModeEnabled = components.macroMode.isChecked && !model.holdToggle &&
                !model.autoTapEnabled && !model.buttonAimEnabled && !model.buttonDirectional.enabled &&
                components.buttonPlus?.enabled?.isChecked != true
            if (model.macroModeEnabled) {
                ButtonMacroController.validationError(model.payload)?.let { error ->
                    Toast.makeText(context, "Macro Mode: $error", Toast.LENGTH_LONG).show()
                }
            }
            if (model.buttonDirectional.enabled && !model.buttonAimEnabled) model.holdToggle = false
            components.buttonPlus?.let(::saveButtonPlusProperties)
            components.pageAction?.let { fields ->
                val action = PageAction.entries[
                    fields.action.selectedItemPosition.coerceIn(0, PageAction.entries.lastIndex)
                ]
                model.pageAction = action
                model.pageTargetId = if (pageActionNeedsTarget(action)) {
                    fields.targetIds.getOrNull(fields.target.selectedItemPosition).orEmpty()
                } else ""
                if (action != PageAction.NONE) {
                    model.macroModeEnabled = false
                    model.holdToggle = false
                    model.autoTapEnabled = false
                    model.buttonAimEnabled = false
                    model.buttonDirectional.enabled = false
                    model.buttonPlus = model.buttonPlus.copy(enabled = false)
                    model.buttonAimOneShotAlternateEnabled = false
                    model.buttonAimPayloadTiming = ButtonAimPayloadTiming.IMMEDIATE
                }
            }
        }
        
        // Stick/Touchpad properties
        if (model.type != ControlType.BUTTON) {
            model.autoCenter = components.autoCenter.isChecked
            components.sensitivityField?.let {
                model.sensitivity = parseSensitivityInput(it.text.toString(), model.sensitivity)
            }
        }
        
        // Touchpad-specific properties
        if (model.type == ControlType.TOUCHPAD) {
            model.holdLeftWhileTouch = components.holdLeftWhileTouch.isChecked
            model.toggleLeftClick = components.toggleLeftClick.isChecked
            model.doubleTapClickLock = components.doubleTapClickLock.isChecked   // NEW
        }

        if (model.type == ControlType.TOUCH_AIM) {
            components.touchAim?.let(::saveTouchAimProperties)
        }
        
        // Stick-specific directional mode properties
        if (model.type == ControlType.STICK || model.type == ControlType.CURVED_STICK ||
            model.type == ControlType.RADIAL_CURVED_STICK) {
            model.directionalMode = components.directionalMode.isChecked
            model.stickPlusMode = components.stickPlusMode.isChecked
            
            if (model.directionalMode || model.stickPlusMode) {
                updateDirectionalModeSettings(components.directionalContainer)
            }
        }
        
        // Notify that properties have been updated
        onPropertiesUpdated()

        // Ensure both width and height are updated on the actual view
        val parentView = (context as? MainActivity)
            ?.findViewById<FrameLayout>(R.id.canvas)
            ?.children
            ?.filterIsInstance<ControlView>()
            ?.find { it.model.id == model.id }

        parentView?.let {
            val lp = it.layoutParams as ViewGroup.MarginLayoutParams
            lp.width = model.w.toInt()
            lp.height = model.h.toInt()
            it.layoutParams = lp
            it.invalidate()
        }
    }

    private fun saveTouchAimProperties(fields: TouchAimComponents) {
        val requestedMode = when (fields.mode.selectedItemPosition) {
            1 -> TouchAimMode.MANUAL_TWO_STATE
            2 -> if (model.touchAimSensorTransforms.isNotEmpty()) {
                TouchAimMode.CALIBRATED_TWO_STATE
            } else {
                TouchAimMode.MANUAL_THREE_STAGE
            }
            else -> TouchAimMode.MANUAL_THREE_STAGE
        }
        if (fields.mode.selectedItemPosition == 2 && model.touchAimSensorTransforms.isEmpty()) {
            Toast.makeText(context, "No calibration is available, so the control stayed in Manual three-stage. Choose Manual two-state explicitly if that is what you want.", Toast.LENGTH_LONG).show()
        }
        model.touchAimOutput = when (fields.aimOutput.selectedItemPosition) {
            1 -> TouchAimOutput.RIGHT_STICK
            2 -> TouchAimOutput.LEFT_STICK
            else -> TouchAimOutput.MOUSE
        }
        model.touchUseSize = fields.useSize.isChecked
        model.touchUseMajor = fields.useMajor.isChecked
        model.touchUseMinor = fields.useMinor.isChecked
        model.touchSizeScale = fields.sizeScale.floatValue(model.touchSizeScale).coerceAtLeast(0f)
        model.touchScoreSmoothing = fields.smoothing.floatValue(model.touchScoreSmoothing)
            .coerceIn(0.05f, 1f)
        val hasEffectiveManualSensor = model.touchUseMajor || model.touchUseMinor ||
            (model.touchUseSize && model.touchSizeScale > 0f)
        model.touchAimMode = if (requestedMode == TouchAimMode.MANUAL_TWO_STATE &&
            !hasEffectiveManualSensor) {
            Toast.makeText(
                context,
                "Manual two-state needs Major, Minor, or Size with a multiplier above zero. The control stayed in Manual three-stage.",
                Toast.LENGTH_LONG
            ).show()
            TouchAimMode.MANUAL_THREE_STAGE
        } else {
            requestedMode
        }

        val low = fields.lowThreshold.floatValue(model.touchLowThreshold).coerceAtLeast(0f)
        val medium = max(fields.mediumThreshold.floatValue(model.touchMediumThreshold), low + 0.01f)
        val high = max(fields.highThreshold.floatValue(model.touchHighThreshold), medium + 0.01f)
        model.touchLowThreshold = low
        model.touchMediumThreshold = medium
        model.touchHighThreshold = high
        model.touchHysteresis = fields.hysteresis.floatValue(model.touchHysteresis).coerceAtLeast(0f)

        model.touchLowPayload = fields.lowPayload.text.toString().trim()
        model.touchMediumPayload = fields.mediumPayload.text.toString().trim()
        model.touchHighPayload = fields.highPayload.text.toString().trim()
        model.touchLowAction = fields.lowAction.selectedAction()
        model.touchMediumAction = fields.mediumAction.selectedAction()
        model.touchHighAction = fields.highAction.selectedAction()
        model.touchKeepLowerHolds = fields.keepLowerHolds.isChecked
        model.touchAimAimOnlySensitivity = parseOptionalSensitivityInput(
            fields.aimOnlyTuning.sensitivity.text.toString(), model.touchAimAimOnlySensitivity
        )
        model.touchLowSensitivity = parseOptionalSensitivityInput(
            fields.lowTuning.sensitivity.text.toString(), model.touchLowSensitivity
        )
        model.touchMediumSensitivity = parseOptionalSensitivityInput(
            fields.mediumTuning.sensitivity.text.toString(), model.touchMediumSensitivity
        )
        model.touchHighSensitivity = parseOptionalSensitivityInput(
            fields.highTuning.sensitivity.text.toString(), model.touchHighSensitivity
        )
        model.touchAimAimOnlyEnterConfirmationMs = parseStageConfirmationInput(
            fields.aimOnlyTuning.enterConfirmationMs.text.toString(), model.touchAimAimOnlyEnterConfirmationMs
        )
        model.touchLowEnterConfirmationMs = parseStageConfirmationInput(
            fields.lowTuning.enterConfirmationMs.text.toString(), model.touchLowEnterConfirmationMs
        )
        model.touchMediumEnterConfirmationMs = parseStageConfirmationInput(
            fields.mediumTuning.enterConfirmationMs.text.toString(), model.touchMediumEnterConfirmationMs
        )
        model.touchHighEnterConfirmationMs = parseStageConfirmationInput(
            fields.highTuning.enterConfirmationMs.text.toString(), model.touchHighEnterConfirmationMs
        )
        saveTouchAimContactOptions(fields.contact)
        model.touchStickFullSpeed = fields.stickFullSpeed.floatValue(model.touchStickFullSpeed)
            .coerceAtLeast(1f)
        model.touchInvertY = fields.invertY.isChecked
        model.touchUseResponseCurve = fields.useResponseCurve.isChecked
        model.touchAimStickUsesTouchPosition = fields.stickUsesTouchPosition.isChecked
        val fullDisplacement = fields.stickFullDisplacement
            .floatValue(model.touchAimStickFullDisplacementPx)
            .coerceAtLeast(1f)
        model.touchAimStickFullDisplacementPx = fullDisplacement
        model.touchAimStickDeadzonePx = fields.stickDeadzone
            .floatValue(model.touchAimStickDeadzonePx)
            .coerceIn(0f, (fullDisplacement - 1f).coerceAtLeast(0f))

        model.touchAimAimPayload = fields.aimPayload.text.toString().trim()
        model.touchAimShootPayload = fields.shootPayload.text.toString().trim()
        model.touchAimKeepAimPayloadWhileShooting = fields.keepAimPayload.isChecked
        model.touchAimShootSensitivity = fields.shootSensitivity
            .floatValue(model.touchAimShootSensitivity)
            .coerceIn(0f, 5f)
        model.touchAimShootBehavior = when (fields.shootBehavior.selectedItemPosition) {
            1 -> TouchAimShootBehavior.PRESS_ON_ENTER
            2 -> TouchAimShootBehavior.PRESS_ON_RETURN_TO_AIM
            else -> TouchAimShootBehavior.HOLD_WHILE_ABOVE
        }
        val shootOn = fields.shootOnThreshold.floatValue(model.touchAimShootOnThreshold)
        val shootOff = fields.shootOffThreshold.floatValue(model.touchAimShootOffThreshold)
        model.touchAimShootOnThreshold = shootOn
        model.touchAimShootOffThreshold = shootOff.coerceAtMost(shootOn - 0.01f)
        if (model.touchAimManualThresholdsInitialized ||
            requestedMode == TouchAimMode.MANUAL_TWO_STATE) {
            val manualShootOn = fields.manualShootOnThreshold
                .floatValue(model.touchAimManualShootOnThreshold)
                .coerceAtLeast(0.01f)
            val manualShootOff = fields.manualShootOffThreshold
                .floatValue(model.touchAimManualShootOffThreshold)
                .coerceIn(0f, manualShootOn - 0.01f)
            model.touchAimManualShootOnThreshold = manualShootOn
            model.touchAimManualShootOffThreshold = manualShootOff
            model.touchAimManualThresholdsInitialized = true
        }
        model.touchAimTwoStateSmoothing = fields.twoStateSmoothing
            .floatValue(model.touchAimTwoStateSmoothing)
            .coerceIn(0.05f, 1f)
        model.touchAimEnterShootConfirmationMs = fields.enterConfirmationMs.text.toString()
            .toLongOrNull()?.coerceIn(32L, 2000L) ?: model.touchAimEnterShootConfirmationMs
        model.touchAimReturnToAimConfirmationMs = fields.returnConfirmationMs.text.toString()
            .toLongOrNull()?.coerceIn(32L, 2000L) ?: model.touchAimReturnToAimConfirmationMs

        val applied = model.touchAimAppliedCalibrationId.takeIf { it.isNotBlank() }
            ?.let { TouchAimCalibrationStore.get(context, it) }
        if (model.touchAimMode != TouchAimMode.CALIBRATED_TWO_STATE ||
            applied == null || !model.matchesAppliedCalibration(applied)
        ) {
            model.touchAimAppliedCalibrationId = ""
            model.touchAimAppliedCalibrationName = ""
        }
    }

    private fun Control.matchesAppliedCalibration(
        profile: com.example.simplecontroller.model.TouchAimCalibrationProfile
    ): Boolean = touchAimSensorTransforms == profile.sensors &&
        touchAimTwoStateSmoothing == profile.smoothing &&
        touchAimShootOnThreshold == profile.shootOnThreshold &&
        touchAimShootOffThreshold == profile.shootOffThreshold &&
        touchAimEnterShootConfirmationMs == profile.enterShootConfirmationMs &&
        touchAimReturnToAimConfirmationMs == profile.returnToAimConfirmationMs

    private fun saveButtonDirectionalProperties(fields: ButtonDirectionalComponents) {
        fun read(direction: ButtonDirection): ButtonDirectionStages {
            val inputs = fields.directions.getValue(direction)
            val previous = model.buttonDirectional.stages(direction)
            val first = inputs.firstDistance.floatValue(previous.firstDistancePx).coerceAtLeast(1f)
            val second = inputs.secondDistance.floatValue(previous.secondDistancePx)
                .coerceAtLeast(first + 1f)
            return ButtonDirectionStages(
                firstDistancePx = first,
                firstPayload = inputs.firstPayload.text.toString().trim(),
                secondDistancePx = second,
                secondPayload = inputs.secondPayload.text.toString().trim()
            )
        }
        val settings = ButtonDirectionalSettings(
            enabled = fields.enabled.isChecked,
            up = read(ButtonDirection.UP),
            left = read(ButtonDirection.LEFT),
            right = read(ButtonDirection.RIGHT),
            down = read(ButtonDirection.DOWN)
        )
        if (settings.enabled) {
            val error = ButtonAimPayloadPolicy.stateValidationError(model.payload)
                ?: ButtonDirection.entries.firstNotNullOfOrNull { direction ->
                    val stages = settings.stages(direction)
                    listOf(stages.firstPayload, stages.secondPayload)
                        .firstNotNullOfOrNull(ButtonAimPayloadPolicy::stateValidationError)
                        ?.let { "${direction.name.lowercase()} addition: $it" }
                }
            if (error != null) {
                settings.enabled = false
                Toast.makeText(context, "Directional inputs disabled: $error", Toast.LENGTH_LONG).show()
            }
        }
        model.buttonDirectional = settings
    }

    private fun saveButtonPlusProperties(fields: ButtonPlusComponents) {
        val previous = model.buttonPlus
        fun payload(section: ButtonPlusSection) = fields.payloads.getValue(section).text.toString().trim()
        model.buttonPlus = ButtonPlusSettings(
            enabled = fields.enabled.isChecked,
            mode = ButtonPlusMode.entries[fields.mode.selectedItemPosition.coerceIn(ButtonPlusMode.entries.indices)],
            middlePercent = fields.middle.floatValue(previous.middlePercent)
                .coerceIn(0f, ButtonPlusSettings.MAX_MIDDLE_PERCENT),
            stick = ButtonPlusStick.entries[fields.stick.selectedItemPosition.coerceIn(ButtonPlusStick.entries.indices)],
            stickMaxPercent = fields.stickMax.floatValue(previous.stickMaxPercent).coerceIn(1f, 100f),
            upPayload = payload(ButtonPlusSection.UP),
            upRightPayload = payload(ButtonPlusSection.UP_RIGHT),
            rightPayload = payload(ButtonPlusSection.RIGHT),
            downRightPayload = payload(ButtonPlusSection.DOWN_RIGHT),
            downPayload = payload(ButtonPlusSection.DOWN),
            downLeftPayload = payload(ButtonPlusSection.DOWN_LEFT),
            leftPayload = payload(ButtonPlusSection.LEFT),
            upLeftPayload = payload(ButtonPlusSection.UP_LEFT),
            doubleTapRunLatch = fields.doubleTapRun.isChecked
        )
        turnOffConflictingButtonPlus()
    }

    /** Keeps every Button+ value, so fixing the conflict only needs the checkbox again. */
    private fun turnOffConflictingButtonPlus() {
        if (!model.buttonPlus.enabled) return
        val error = model.buttonPlusError() ?: return
        model.buttonPlus = model.buttonPlus.copy(enabled = false)
        Toast.makeText(context, "Button+ turned off: $error", Toast.LENGTH_LONG).show()
    }

    private fun saveButtonAimProperties(fields: ButtonAimComponents) {
        model.buttonAimEnabled = fields.enabled.isChecked
        model.buttonAimOutput = when (fields.aimOutput.selectedItemPosition) {
            1 -> ButtonAimOutput.RIGHT_STICK
            2 -> ButtonAimOutput.LEFT_STICK
            3 -> ButtonAimOutput.DPAD
            4 -> ButtonAimOutput.GAME_MOUSE
            else -> ButtonAimOutput.MOUSE
        }
        model.buttonAimPayloadTiming = if (fields.payloadTiming.selectedItemPosition == 0) {
            ButtonAimPayloadTiming.IMMEDIATE
        } else {
            ButtonAimPayloadTiming.SEND_ON_RELEASE
        }
        model.buttonAimCancelOnBoundaryExit = fields.cancelOnBoundaryExit.isChecked
        model.buttonAimRearmOnBoundaryReturn = fields.rearmOnBoundaryReturn.isChecked
        model.buttonAimReleaseDelayMs = fields.releaseDelayMs.text.toString()
            .toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: model.buttonAimReleaseDelayMs
        model.buttonAimSensitivity = fields.sensitivity.floatValue(model.buttonAimSensitivity)
            .coerceAtLeast(0f)
        model.buttonAimInvertY = fields.invertY.isChecked
        model.buttonAimStickProfile = when (fields.stickProfile.selectedItemPosition) {
            1 -> ButtonAimStickProfile.RESPONSE_CURVE
            2 -> ButtonAimStickProfile.RADIAL_RESPONSE_CURVE
            else -> ButtonAimStickProfile.LINEAR
        }
        model.buttonAimMouseProfile = if (fields.mouseProfile.selectedItemPosition == 0) {
            ButtonAimMouseProfile.LINEAR_RELATIVE
        } else {
            ButtonAimMouseProfile.SMOOTHED_NONLINEAR
        }
        val fullDisplacement = fields.stickFullDisplacement
            .floatValue(model.buttonAimStickFullDisplacementPx)
            .coerceAtLeast(1f)
        model.buttonAimStickFullDisplacementPx = fullDisplacement
        model.buttonAimStickDeadzonePx = fields.stickDeadzone
            .floatValue(model.buttonAimStickDeadzonePx)
            .coerceIn(0f, (fullDisplacement - 1f).coerceAtLeast(0f))
        model.buttonAimStickUsesTouchPosition = fields.stickUsesTouchPosition.isChecked
        model.buttonAimAutoCenter = fields.autoCenter.isChecked
        model.buttonAimDpadMode = if (fields.dpadMode.selectedItemPosition == 0) {
            ButtonAimDpadMode.FOUR_WAY
        } else {
            ButtonAimDpadMode.EIGHT_WAY
        }
        model.buttonAimDpadOrigin = if (fields.dpadOrigin.selectedItemPosition == 0) {
            // Labels are intentionally reversed at the user's request.
            ButtonAimDpadOrigin.CONTROL_CENTER
        } else {
            ButtonAimDpadOrigin.INITIAL_TOUCH
        }
        model.buttonAimDpadActivationDistancePx = fields.dpadActivationDistance
            .floatValue(model.buttonAimDpadActivationDistancePx)
            .coerceAtLeast(0f)
        model.buttonAimHaptics = fields.haptics.isChecked

        val alternatePayload = fields.alternatePayload.text.toString().trim()
        val requestedOneShot = fields.oneShotAlternateEnabled.isChecked
        model.buttonAimOneShotAlternateEnabled = requestedOneShot && alternatePayload.isNotEmpty()
        model.buttonAimAlternatePayload = alternatePayload
        if (requestedOneShot && alternatePayload.isEmpty()) {
            Toast.makeText(
                context,
                "One-shot alternate was left off because its payload is blank.",
                Toast.LENGTH_LONG
            ).show()
        }
        model.buttonAimAlternatePayloadTiming =
            if (fields.alternatePayloadTiming.selectedItemPosition == 0) {
                ButtonAimPayloadTiming.IMMEDIATE
            } else {
                ButtonAimPayloadTiming.SEND_ON_RELEASE
            }
        model.buttonAimAlternateResetHoldDurationMs = fields.alternateResetHoldDurationMs.text
            .toString()
            .toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: model.buttonAimAlternateResetHoldDurationMs
        model.buttonAimAlternateBaseUnlatchDelayMs = fields.alternateBaseUnlatchDelayMs.text
            .toString()
            .toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: model.buttonAimAlternateBaseUnlatchDelayMs
        model.buttonAimAlternateDisplayName = fields.alternateDisplayName.text.toString().trim()
        model.buttonAimAlternateOutput = when (fields.alternateOutput.selectedItemPosition) {
            1 -> ButtonAimOutput.RIGHT_STICK
            2 -> ButtonAimOutput.LEFT_STICK
            3 -> ButtonAimOutput.DPAD
            4 -> ButtonAimOutput.GAME_MOUSE
            else -> ButtonAimOutput.MOUSE
        }
        model.buttonAimAlternateSensitivity = fields.alternateSensitivity
            .floatValue(model.buttonAimAlternateSensitivity)
            .coerceAtLeast(0f)
        model.buttonAimAlternateInvertY = fields.alternateInvertY.isChecked
        model.buttonAimAlternateStickProfile = when (fields.alternateStickProfile.selectedItemPosition) {
            1 -> ButtonAimStickProfile.RESPONSE_CURVE
            2 -> ButtonAimStickProfile.RADIAL_RESPONSE_CURVE
            else -> ButtonAimStickProfile.LINEAR
        }
        model.buttonAimAlternateMouseProfile =
            if (fields.alternateMouseProfile.selectedItemPosition == 0) {
                ButtonAimMouseProfile.LINEAR_RELATIVE
            } else {
                ButtonAimMouseProfile.SMOOTHED_NONLINEAR
            }
        val alternateFullDisplacement = fields.alternateStickFullDisplacement
            .floatValue(model.buttonAimAlternateStickFullDisplacementPx)
            .coerceAtLeast(1f)
        model.buttonAimAlternateStickFullDisplacementPx = alternateFullDisplacement
        model.buttonAimAlternateStickDeadzonePx = fields.alternateStickDeadzone
            .floatValue(model.buttonAimAlternateStickDeadzonePx)
            .coerceIn(0f, (alternateFullDisplacement - 1f).coerceAtLeast(0f))
        model.buttonAimAlternateStickUsesTouchPosition =
            fields.alternateStickUsesTouchPosition.isChecked
        model.buttonAimAlternateAutoCenter = fields.alternateAutoCenter.isChecked
        model.buttonAimAlternateDpadMode =
            if (fields.alternateDpadMode.selectedItemPosition == 0) {
                ButtonAimDpadMode.FOUR_WAY
            } else {
                ButtonAimDpadMode.EIGHT_WAY
            }
        model.buttonAimAlternateDpadOrigin =
            if (fields.alternateDpadOrigin.selectedItemPosition == 0) {
                // Labels are intentionally reversed at the user's request.
                ButtonAimDpadOrigin.CONTROL_CENTER
            } else {
                ButtonAimDpadOrigin.INITIAL_TOUCH
            }
        model.buttonAimAlternateDpadActivationDistancePx =
            fields.alternateDpadActivationDistance
                .floatValue(model.buttonAimAlternateDpadActivationDistancePx)
                .coerceAtLeast(0f)
        model.buttonAimAlternateHaptics = fields.alternateHaptics.isChecked
    }

    private fun EditText.floatValue(fallback: Float): Float =
        text.toString().toFloatOrNull()?.takeIf(Float::isFinite) ?: fallback

    private fun Spinner.selectedAction(): TouchStageAction =
        if (selectedItemPosition == 0) TouchStageAction.PRESS else TouchStageAction.HOLD
    
    /**
     * Update directional mode settings from UI components
     */
    private fun updateDirectionalModeSettings(directionalContainer: LinearLayout) {
        // Basic directional commands - allow empty strings
        readTextFieldIntoModel(directionalContainer, "up_command") { model.upCommand = it }
        readTextFieldIntoModel(directionalContainer, "down_command") { model.downCommand = it }
        readTextFieldIntoModel(directionalContainer, "left_command") { model.leftCommand = it }
        readTextFieldIntoModel(directionalContainer, "right_command") { model.rightCommand = it }
        
        // Thresholds
        readThresholdValue(directionalContainer, "boost_threshold", "boost_threshold_edit") { model.boostThreshold = it }
        readThresholdValue(directionalContainer, "super_boost_threshold", "super_boost_threshold_edit") { model.superBoostThreshold = it }
        val previous = model.extendedBoost
        val regular = readDirectionalThresholds(directionalContainer, "extended_regular", previous.regular)
            .map { it.coerceAtMost(ExtendedBoostSettings.MAX_DISTANCE - ExtendedBoostSettings.MIN_GAP) }
        val superBoost = readDirectionalThresholds(directionalContainer, "extended_super", previous.superBoost)
            .zipMax(regular, ExtendedBoostSettings.MIN_GAP)
        val outer = readDirectionalThresholds(directionalContainer, "extended_outer", previous.outer)
            .map { it.coerceAtLeast(maxOf(1f, model.superBoostThreshold) + ExtendedBoostSettings.MIN_GAP) }
        val outerCommands = DirectionalCommands(
            up = directionalContainer.findViewWithTag<EditText>("extended_outer_up_command")?.text?.toString().orEmpty(),
            down = directionalContainer.findViewWithTag<EditText>("extended_outer_down_command")?.text?.toString().orEmpty(),
            left = directionalContainer.findViewWithTag<EditText>("extended_outer_left_command")?.text?.toString().orEmpty(),
            right = directionalContainer.findViewWithTag<EditText>("extended_outer_right_command")?.text?.toString().orEmpty()
        )
        model.extendedBoost = ExtendedBoostSettings(
            enabled = directionalContainer.findViewWithTag<CheckBox>("extended_boost_enabled")?.isChecked == true,
            mode = if (directionalContainer.findViewWithTag<Spinner>("extended_boost_mode")?.selectedItemPosition == 1) {
                ExtendedBoostMode.ADD_OUTER_STAGE
            } else ExtendedBoostMode.REPLACE_THRESHOLDS,
            regular = regular,
            superBoost = superBoost,
            outer = outer,
            outerCommands = outerCommands
        )
        
        // Boost commands - allow empty strings
        readTextFieldIntoModel(directionalContainer, "up_boost") { model.upBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "down_boost") { model.downBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "left_boost") { model.leftBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "right_boost") { model.rightBoostCommand = it }
        
        // Super boost commands - allow empty strings
        readTextFieldIntoModel(directionalContainer, "up_super_boost") { model.upSuperBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "down_super_boost") { model.downSuperBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "left_super_boost") { model.leftSuperBoostCommand = it }
        readTextFieldIntoModel(directionalContainer, "right_super_boost") { model.rightSuperBoostCommand = it }
    }

    private fun readDirectionalThresholds(
        container: LinearLayout, prefix: String, fallback: DirectionalThresholds
    ): DirectionalThresholds {
        fun value(direction: String, default: Float): Float =
            container.findViewWithTag<EditText>("${prefix}_${direction}_edit")
                ?.text?.toString()?.toFloatOrNull()?.takeIf(Float::isFinite)
                ?.coerceIn(.1f, ExtendedBoostSettings.MAX_DISTANCE)
                ?: container.findViewWithTag<SeekBar>("${prefix}_$direction")
                    ?.let { .1f + it.progress / 100f } ?: default
        return DirectionalThresholds(
            value("up", fallback.up), value("down", fallback.down),
            value("left", fallback.left), value("right", fallback.right)
        )
    }

    private fun DirectionalThresholds.map(transform: (Float) -> Float) = DirectionalThresholds(
        transform(up), transform(down), transform(left), transform(right)
    )

    private data class ButtonDirectionalStageFields(
        val firstDistance: EditText,
        val firstPayload: EditText,
        val secondDistance: EditText,
        val secondPayload: EditText
    )

    private data class ButtonPlusComponents(
        val enabled: CheckBox,
        val mode: Spinner,
        val middle: EditText,
        val stick: Spinner,
        val stickMax: EditText,
        val payloads: Map<ButtonPlusSection, EditText>,
        val doubleTapRun: CheckBox
    )

    private data class ButtonDirectionalComponents(
        val enabled: CheckBox,
        val directions: Map<ButtonDirection, ButtonDirectionalStageFields>
    )

    private fun DirectionalThresholds.zipMax(other: DirectionalThresholds, gap: Float) =
        DirectionalThresholds(
            maxOf(up, other.up + gap), maxOf(down, other.down + gap),
            maxOf(left, other.left + gap), maxOf(right, other.right + gap)
        )
    
    /**
     * Helper to read text field value into model
     */
    private fun readTextFieldIntoModel(container: LinearLayout, tag: String, setter: (String) -> Unit) {
        container.findViewWithTag<EditText>(tag)?.let {
            setter(it.text.toString())
        }
    }
    
    /**
     * Helper to read threshold value from seekbar or edit field
     */
    private fun readThresholdValue(container: LinearLayout, seekBarTag: String, editTag: String, setter: (Float) -> Unit) {
        container.findViewWithTag<SeekBar>(seekBarTag)?.let {
            setter(0.1f + (it.progress / 100f))
        } ?: container.findViewWithTag<EditText>(editTag)?.let {
            try {
                setter(it.text.toString().toFloat().coerceIn(0.1f, 1.0f))
            } catch (e: NumberFormatException) {
                // Use default if parse fails
                setter(if (seekBarTag.contains("super")) 0.75f else 0.5f)
            }
        }
    }
    
    /**
     * Extension function to use string if not blank or return null
     */
    private fun String.takeIfNotBlank() = takeIf { it.isNotBlank() }
}
