package com.example.simplecontroller.ui

import android.app.Activity
import android.app.AppComponentFactory
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.rules.AppComponentFactoryRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.simplecontroller.MainActivity
import com.example.simplecontroller.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A real editor window, without MainActivity loading or autosaving keeper profiles. */
class TouchAimEditorHostActivity : AppCompatActivity() {
    override fun onCreate(state: Bundle?) {
        setTurnScreenOn(true)
        setShowWhenLocked(true)
        super.onCreate(state)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(FrameLayout(this))
    }
}

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class TouchAimEditorInstrumentedTest {
    @get:Rule
    val factory = AppComponentFactoryRule(object : AppComponentFactory() {
        override fun instantiateActivity(cl: ClassLoader, className: String, intent: Intent?): Activity {
            check(className == MainActivity::class.java.name)
            return TouchAimEditorHostActivity()
        }
    })

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val json = Json { encodeDefaults = true; prettyPrint = true }
    private val prefix get() = InstrumentationRegistry.getArguments().getString("capturePrefix", "candidate")
    private val output get() = instrumentation.targetContext.getExternalFilesDir(null)!!

    @Test fun captureModes_andSaveWithoutEditing() {
        for (mode in TouchAimMode.entries) {
            val control = fixture(mode)
            withEditor(control) { root, updates ->
                scrollTo(root, findText(root, "Mode"))
                capture(root, "${mode.name.lowercase()}-overview")
                if (mode == TouchAimMode.MANUAL_THREE_STAGE) {
                    scrollTo(root, findText(root, "Manual three-stage settings"))
                    capture(root, "stages-overview")
                    expand(root, "Medium level")
                    scrollTo(root, findText(root, "Medium level"))
                    capture(root, "medium-stage")
                    expand(root, "Click lock")
                    expand(root, "Adjust lock gesture")
                    scrollTo(root, findText(root, "Click lock command"))
                    capture(root, "click-lock")
                } else {
                    expand(root, "Aim / Shoot actions")
                    scrollTo(root, findText(root, "Optional Aim-state payload"))
                    capture(root, "${mode.name.lowercase()}-actions")
                }
                onMain { root.findViewById<Button>(android.R.id.button1).performClick() }
                assertEquals(1, updates())
                File(output, "touch-aim-$prefix-${mode.name.lowercase()}-saved.json")
                    .writeText(json.encodeToString(control))
            }
        }
    }

    @Test fun visibilityChanges_andCancel_preserveEveryValue() {
        val control = fixture(TouchAimMode.MANUAL_THREE_STAGE)
        val original = json.encodeToString(control)
        withEditor(control) { root, updates ->
            val originalFields = onMain { nodes(root).filterIsInstance<EditText>().associateWith { it.text.toString() } }
            val expandAll = nodes(root).filterIsInstance<Button>().find { it.text.toString() == "Expand all settings" }
            onMain { expandAll?.performClick() }
            if (expandAll != null) {
                onMain {
                    assertTrue(nodes(root).filterIsInstance<EditText>().any { it.text.toString() == "2.000" && it.isShown })
                    assertTrue(nodes(root).filterIsInstance<EditText>().any { it.text.toString() == "0.400" && it.isShown })
                }
            }
            val growth = nodes(root).filterIsInstance<CheckBox>().first { it.text.contains("growth from first touch") }
            val lock = nodes(root).filterIsInstance<CheckBox>().first { it.text.contains("Click lock (double-tap") }
            onMain {
                growth.toggle(); growth.toggle()
                lock.toggle(); lock.toggle()
            }
            val mode = onMain {
                nodes(root).filterIsInstance<Spinner>().first {
                    it.adapter.count == 3 && it.adapter.getItem(0).toString() == "Manual three-stage"
                }
            }
            for (position in listOf(1, 2, 0)) {
                onMain { mode.setSelection(position) }
                instrumentation.waitForIdleSync()
                originalFields.forEach { (field, value) -> assertEquals(value, onMain { field.text.toString() }) }
            }
            assertEquals(original, json.encodeToString(control))
            assertEquals(0, updates())
            onMain {
                nodes(root).filterIsInstance<EditText>().first { it.text.toString() == control.touchMediumPayload }
                    .setText("X360B")
                root.findViewById<Button>(android.R.id.button2).performClick()
            }
            assertEquals(original, json.encodeToString(control))
            assertEquals(0, updates())
        }
    }

    @Test fun editingMediumCommand_changesOnlyThatSavedField() {
        val baseline = fixture(TouchAimMode.MANUAL_THREE_STAGE)
        withEditor(baseline) { root, _ -> onMain { root.findViewById<Button>(android.R.id.button1).performClick() } }
        val edited = fixture(TouchAimMode.MANUAL_THREE_STAGE)
        withEditor(edited) { root, _ ->
            onMain {
                nodes(root).filterIsInstance<EditText>().first { it.text.toString() == edited.touchMediumPayload }
                    .setText("LT:0.5(D100)(HRD200)")
                root.findViewById<Button>(android.R.id.button1).performClick()
            }
        }
        assertEquals(baseline.copy(touchMediumPayload = "LT:0.5(D100)(HRD200)"), edited)
    }

    @Test fun allLatchCombinations_andInheritedSensitivity_surviveSave() {
        for (lift in listOf(false, true)) for (lock in listOf(false, true)) {
            val control = fixture(TouchAimMode.MANUAL_THREE_STAGE).apply {
                touchMediumOptions = touchMediumOptions.copy(latchUntilLift = lift, latchUntilClickLockOff = lock)
            }
            withEditor(control) { root, _ -> onMain { root.findViewById<Button>(android.R.id.button1).performClick() } }
            assertEquals(lift, control.touchMediumOptions.latchUntilLift)
            assertEquals(lock, control.touchMediumOptions.latchUntilClickLockOff)
            assertNull(control.touchHighSensitivity)
            assertTrue(control.touchGrowth.enabled)
            assertEquals(4.0f, control.touchMediumThreshold)
        }
    }

    private fun fixture(mode: TouchAimMode) = Control(
        id = "review-control", type = ControlType.TOUCH_AIM,
        x = 0f, y = 0f, w = 320f, h = 320f, payload = "TOUCH_AIM", name = "TouchAim review",
        sensitivity = 0.137f, touchAimMode = mode,
        touchLowSensitivity = 0.5f, touchMediumSensitivity = 0.25f,
        touchMediumEnterConfirmationMs = 120, touchHighEnterConfirmationMs = 450,
        touchMediumPayload = "LT:1.0(D100)(HRD200)", touchHighPayload = "RT:1.0(R120)(U40)",
        touchGrowth = TouchAimGrowthSettings(enabled = true, settleMs = 120, lowGrowth = 0.4f, mediumGrowth = 1.2f, highGrowth = 2.8f),
        touchScoreEaseOffSmoothing = 0.15f,
        touchMediumOptions = TouchAimStageOptions(latchUntilLift = true, latchUntilClickLockOff = true,
            quickRiseAmount = 0.8f, quickRiseWindowMs = 160, noStartWhileMovingPx = 5f, noStartWhileMovingMs = 120),
        touchAimClickLock = TouchAimClickLockSettings(enabled = true, payload = "RT:1.0", lockedMediumGrowth = 1.5f),
        touchAimManualThresholdsInitialized = true, touchAimManualShootOnThreshold = 5.7f, touchAimManualShootOffThreshold = 5.1f,
        touchAimSensorTransforms = listOf(TouchAimSensorTransform(TouchAimSensor.SIZE, 0.1f, 0.02f)),
        touchAimShootSensitivity = 0.4f
    )

    private fun withEditor(control: Control, block: (View, () -> Int) -> Unit) {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            var updateCount = 0
            scenario.onActivity { activity ->
                assertTrue(activity is TouchAimEditorHostActivity)
                PropertySheetBuilder(activity, control) { updateCount++ }.showPropertySheet()
            }
            instrumentation.waitForIdleSync()
            val root = onMain { WindowInspector.getGlobalWindowViews().last { it.findViewById<View>(android.R.id.button1) != null } }
            awaitFrame(root)
            block(root) { updateCount }
            onMain { root.findViewById<Button>(android.R.id.button2)?.performClick() }
        }
    }

    private fun nodes(view: View): List<View> = listOf(view) +
        if (view is ViewGroup && view !is Spinner) view.children.flatMap { nodes(it).asSequence() }.toList() else emptyList()

    private fun findText(root: View, text: String): View = onMain {
        val labels = nodes(root).filterIsInstance<TextView>()
        labels.firstOrNull { it.text.toString() == text }
            ?: labels.first { it.text.toString().endsWith(" $text") }
    }

    private fun expand(root: View, title: String) = onMain {
        nodes(root).filterIsInstance<Button>().firstOrNull { it.text.toString() == "Show $title" }?.performClick()
    }

    private fun scrollTo(root: View, child: View) {
        onMain {
            val scroll = nodes(root).filterIsInstance<ScrollView>().first()
            val bounds = Rect()
            child.getDrawingRect(bounds)
            scroll.getChildAt(0).let { (it as ViewGroup).offsetDescendantRectToMyCoords(child, bounds) }
            scroll.scrollTo(0, bounds.top)
        }
        instrumentation.waitForIdleSync()
    }

    private fun awaitFrame(root: View) {
        val committed = CountDownLatch(1)
        onMain {
            root.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            root.invalidate()
        }
        assertTrue("Editor frame was not committed", committed.await(30, TimeUnit.SECONDS))
    }

    private fun capture(root: View, label: String) {
        awaitFrame(root)
        // Frame commit submits the buffer; a second frame lets the compositor present it.
        awaitFrame(root)
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("Screenshot unavailable")
        val sampleColours = (1..9).flatMap { x -> (1..9).map { y ->
            bitmap.getPixel(bitmap.width * x / 10, bitmap.height * y / 10)
        } }.toSet()
        assertTrue("Screenshot is blank", sampleColours.size > 1)
        File(output, "touch-aim-$prefix-$label.png").outputStream().use {
            check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    private fun <T> onMain(action: () -> T): T {
        var result: T? = null
        instrumentation.runOnMainSync { result = action() }
        instrumentation.waitForIdleSync()
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
}
