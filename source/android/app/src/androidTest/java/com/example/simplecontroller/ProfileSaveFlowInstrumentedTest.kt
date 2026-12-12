package com.example.simplecontroller

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.simplecontroller.io.deleteControllerProfile
import com.example.simplecontroller.io.deleteUnsavedProfileDraft
import com.example.simplecontroller.io.saveControllerProfile
import com.example.simplecontroller.model.Control
import com.example.simplecontroller.model.ControlType
import com.example.simplecontroller.model.ControllerPage
import com.example.simplecontroller.model.ControllerProfile
import com.example.simplecontroller.ui.ControlView
import com.example.simplecontroller.ui.GlobalSettings
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Runs the real MainActivity: edits reach a saved profile only through an explicit Save, leaving the
 * app keeps them in a separate draft, and Save as leaves the original as it was last saved.
 * Uses three throwaway profile names and restores the "current profile" preference afterward.
 *
 * The activity never counts as idle (its status label keeps requesting layout), so this drives the
 * real lifecycle itself and polls, instead of ActivityScenario, whose steps wait for an idle app.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class ProfileSaveFlowInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context: Context get() = instrumentation.targetContext
    private val prefs get() = context.getSharedPreferences("layout", Context.MODE_PRIVATE)

    private val original = "zz save test original"
    private val copy = "zz save test fortnite"
    private val other = "zz save test other"
    private val names = listOf(original, copy, other)
    private var previousCurrent: String? = null

    @Before fun setUp() {
        previousCurrent = prefs.getString("current", null)
        names.forEach { deleteControllerProfile(context, it); deleteUnsavedProfileDraft(context, it) }
        saveControllerProfile(context, original, profile("A")).getOrThrow()
        saveControllerProfile(context, other, profile("O")).getOrThrow()
        check(prefs.edit().putString("current", original).commit())
    }

    @After fun tearDown() {
        // Close the app first: closing can write a draft, which the cleanup below then removes.
        val open = onMain {
            Stage.values().flatMap { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it) }
                .filterIsInstance<MainActivity>()
        }
        open.forEach { activity -> onMain { activity.finish() } }
        open.forEach { activity -> runCatching { awaitTrue("app closed") { onMain { activity.isDestroyed } } } }
        instrumentation.runOnMainSync { GlobalSettings.editMode = false }
        names.forEach { deleteControllerProfile(context, it); deleteUnsavedProfileDraft(context, it) }
        prefs.edit().apply {
            if (previousCurrent == null) remove("current") else putString("current", previousCurrent)
        }.commit()
    }

    @Test fun editsReachOnlyTheProfileTheyAreSavedTo() {
        val originalBytes = savedFile(original).readBytes()
        val otherBytes = savedFile(other).readBytes()
        var activity = openApp()
        awaitPayload("A")
        settle()

        // Leaving the app without edits writes nothing, in Play or in Edit.
        leaveApp(activity)
        assertFalse("draft after no edits", draftFile(original).exists())
        activity = returnToApp(activity)
        clickAppButton("Edit")
        settle()
        leaveApp(activity)
        assertFalse("draft after entering Edit", draftFile(original).exists())
        activity = returnToApp(activity)
        settle()

        // An edit, then leaving the app: the draft holds it and the saved profile is untouched.
        edit("B")
        leaveApp(activity)
        assertArrayEquals(originalBytes, savedFile(original).readBytes())
        assertTrue(draftFile(original).readText().contains("\"payload\": \"B\""))

        // Closing and reopening brings the unsaved edit back; the saved profile is still untouched.
        closeApp(activity)
        instrumentation.runOnMainSync { GlobalSettings.editMode = false } // as after a fresh start
        activity = openApp()
        awaitPayload("B")
        settle()
        assertArrayEquals(originalBytes, savedFile(original).readBytes())
        clickAppButton("Edit")
        settle()

        // Save as a new name: the new profile gets the edit, the original keeps its saved version.
        clickAppButton("Save")
        val save = dialog("Save profile")
        val input = onMain { nodes(save).filterIsInstance<EditText>().single() }
        assertEquals("the Save box starts with the open name", original, onMain { input.text.toString() })
        onMain { input.setText(copy); save.findViewById<Button>(android.R.id.button1).performClick() }
        settle()
        assertArrayEquals(originalBytes, savedFile(original).readBytes())
        assertTrue(savedFile(copy).readText().contains("\"payload\": \"B\""))
        assertFalse(draftFile(original).exists())
        assertFalse(draftFile(copy).exists())
        assertEquals(copy, onActivity { it.activeLayoutName() })

        // Save as another existing profile asks first; Cancel leaves that profile alone.
        edit("C")
        clickAppButton("Save")
        val again = dialog("Save profile")
        onMain {
            nodes(again).filterIsInstance<EditText>().single().setText(other)
            again.findViewById<Button>(android.R.id.button1).performClick()
        }
        val replace = dialog("Replace \"$other\"?")
        onMain { replace.findViewById<Button>(android.R.id.button2).performClick() }
        settle()
        assertArrayEquals(otherBytes, savedFile(other).readBytes())

        // Loading with unsaved changes asks. Cancel stays put with the changes.
        loadFromList(original)
        val cancelPrompt = dialog("Unsaved changes")
        onMain { cancelPrompt.findViewById<Button>(android.R.id.button2).performClick() }
        settle()
        assertEquals(copy, onActivity { it.activeLayoutName() })
        awaitPayload("C")

        // Discard loads the other profile; the discarded edit never reaches the saved copy.
        loadFromList(original)
        val discardPrompt = dialog("Unsaved changes")
        onMain { discardPrompt.findViewById<Button>(android.R.id.button3).performClick() }
        awaitPayload("A")
        assertEquals(original, onActivity { it.activeLayoutName() })
        assertTrue(savedFile(copy).readText().contains("\"payload\": \"B\""))
        assertFalse(draftFile(copy).exists())
        assertArrayEquals(originalBytes, savedFile(original).readBytes())

        // Save in the prompt writes the open profile under its own name, then loads.
        settle()
        edit("D")
        loadFromList(other)
        val savePrompt = dialog("Unsaved changes")
        onMain { savePrompt.findViewById<Button>(android.R.id.button1).performClick() }
        awaitPayload("O")
        assertEquals(other, onActivity { it.activeLayoutName() })
        assertTrue(savedFile(original).readText().contains("\"payload\": \"D\""))
        assertArrayEquals(otherBytes, savedFile(other).readBytes())
        closeApp(activity)
    }

    // ── Helpers ──

    private fun profile(payload: String) = ControllerProfile(
        homePageId = "base",
        pages = listOf(
            ControllerPage(
                "base", "Base",
                listOf(Control("btn", ControlType.BUTTON, 200f, 300f, 220f, 220f, payload, name = "Save test"))
            )
        )
    )

    private fun savedFile(name: String) = File(context.filesDir, "layout_$name.json")
    private fun draftFile(name: String) = File(context.filesDir, "unsaved_layout_$name.json")

    // ── App lifecycle, driven for real ──

    /** The intent the home-screen icon sends, so returning brings the same screen back. */
    private fun launchIntent(): Intent =
        context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    private fun openApp(): MainActivity {
        context.startActivity(launchIntent())
        return awaitResumedActivity()
    }

    /** Leaves for the home screen: the real pause and stop. */
    private fun leaveApp(activity: MainActivity) {
        onMain { activity.moveTaskToBack(true) }
        awaitTrue("app stopped") { stageOf(activity) == Stage.STOPPED }
    }

    private fun returnToApp(activity: MainActivity): MainActivity {
        context.startActivity(launchIntent())
        val resumed = awaitResumedActivity()
        assertSame("returning shows the same screen again", activity, resumed)
        return resumed
    }

    private fun closeApp(activity: MainActivity) {
        onMain { activity.finish() }
        awaitTrue("app closed") { onMain { activity.isDestroyed } }
    }

    private fun stageOf(activity: MainActivity): Stage? =
        onMain { runCatching { ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(activity) }.getOrNull() }

    private fun resumedActivity(): MainActivity? = onMain {
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
            .filterIsInstance<MainActivity>().singleOrNull()
    }

    private fun awaitResumedActivity(): MainActivity {
        var found: MainActivity? = null
        awaitTrue("app on screen") { resumedActivity()?.also { found = it } != null }
        return found!!
    }

    private fun awaitTrue(what: String, timeoutMs: Long = 30_000, done: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (done()) return
            SystemClock.sleep(100)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    /** Lets posted work run, with main-thread round trips rather than an idle wait. */
    private fun settle() {
        drainMain()
        SystemClock.sleep(600)
        drainMain()
    }

    private fun drainMain() {
        repeat(3) { instrumentation.runOnMainSync {} }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    /** Runs [block] on the app's on-screen activity. */
    private fun <T> onActivity(block: (MainActivity) -> T): T = onMain {
        val activity = ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(Stage.RESUMED).filterIsInstance<MainActivity>().single()
        block(activity)
    }

    // ── Screen contents ──

    private fun nodes(root: View): List<View> =
        listOf(root) + ((root as? ViewGroup)?.let { group ->
            (0 until group.childCount).flatMap { nodes(group.getChildAt(it)) }
        } ?: emptyList())

    private fun controlView(activity: MainActivity): ControlView? =
        nodes(activity.window.decorView).filterIsInstance<ControlView>().firstOrNull { it.model.id == "btn" }

    private fun awaitPayload(payload: String) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (onActivity { controlView(it)?.model?.payload } == payload) return
            SystemClock.sleep(100)
        }
        throw AssertionError("Control never showed payload $payload; it shows " +
            onActivity { controlView(it)?.model?.payload })
    }

    private fun edit(payload: String) {
        onActivity { controlView(it)!!.model.payload = payload }
    }

    /** Taps an on-screen app button, as the user would; hidden buttons don't count. */
    private fun clickAppButton(text: String) {
        onActivity { activity ->
            nodes(activity.window.decorView).filterIsInstance<Button>()
                .first { it.isShown && it.text.toString() == text }.performClick()
        }
        drainMain()
    }

    /** The newest window that shows [text]. */
    private fun dialog(text: String): View {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            val found = onMain {
                WindowInspector.getGlobalWindowViews().lastOrNull { root ->
                    root.isShown && nodes(root).any { it is TextView && text in it.text.toString() }
                }
            }
            if (found != null) return found
            SystemClock.sleep(100)
        }
        throw AssertionError("No window showing \"$text\"")
    }

    private fun loadFromList(name: String) {
        clickAppButton("Load")
        val root = dialog("Load layout")
        val list = onMain { nodes(root).filterIsInstance<ListView>().single() }
        val position = onMain {
            (0 until list.adapter.count).first { list.adapter.getItem(it).toString() == name }
        }
        onMain { list.setSelection(position) }
        drainMain()
        onMain {
            list.performItemClick(
                list.getChildAt(position - list.firstVisiblePosition),
                position,
                list.adapter.getItemId(position)
            )
        }
        drainMain()
    }
}
