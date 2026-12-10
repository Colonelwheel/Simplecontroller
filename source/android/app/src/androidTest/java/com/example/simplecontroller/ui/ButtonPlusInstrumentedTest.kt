package com.example.simplecontroller.ui

import android.app.Activity
import android.app.AppComponentFactory
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.*
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.rules.AppComponentFactoryRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.simplecontroller.MainActivity
import com.example.simplecontroller.model.*
import com.example.simplecontroller.net.NetworkClient
import com.example.simplecontroller.net.PhoneOutputProtocol
import com.example.simplecontroller.net.UdpClient
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URLDecoder
import java.util.Locale

/** Real touches on real controls, with a loopback socket standing in for the Windows receiver. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class ButtonPlusInstrumentedTest {
    @get:Rule
    val factory = AppComponentFactoryRule(object : AppComponentFactory() {
        override fun instantiateActivity(cl: ClassLoader, className: String, intent: Intent?): Activity {
            check(className == MainActivity::class.java.name)
            return TouchAimEditorHostActivity()
        }
    })

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val output get() = instrumentation.targetContext.getExternalFilesDir(null)!!
    private val walk = ButtonPlusSettings(
        enabled = true, upPayload = "LS:U60", rightPayload = "LS:R60",
        downPayload = "LS:D60", leftPayload = "LS:L60", doubleTapRunLatch = true
    )

    @Test fun landRightThenSwipeLeft_walksRightWhileAimingLeftAndShooting() = onBothProtocols(shoot()) {
        val button = views[0]
        touch(button, MotionEvent.ACTION_DOWN, RIGHT)
        for (step in 1..12) touch(button, MotionEvent.ACTION_MOVE, RIGHT.first - step * 33f to RIGHT.second)
        SystemClock.sleep(150)
        assertEquals(listOf("LS 0.60,0.00"), walking())
        assertEquals("RT:1.0", triggers().last())
        assertTrue("aim moved left: $log", aim() < -20f)
        touch(button, MotionEvent.ACTION_UP, LEFT)
        settle()
        assertEquals(listOf("LS 0.60,0.00", "LS 0.00,0.00"), walking())
        assertEquals("RT:0.0", triggers().last())
    }

    @Test fun doubleTapRun_thenRight_thenTop_matchTheRequestedExamples() = onBothProtocols(shoot()) {
        val button = views[0]
        doubleTapTop(button)
        settle()
        assertEquals("LS 0.00,-1.00", walking().last())
        assertEquals(1, commands().count { it == "X360LS_HOLD" })
        assertEquals("X360LS_RELEASE", commands().last { it.startsWith("X360LS") })
        assertEquals("RT:0.0", triggers().last())
        draw(button, "run-$label")

        clear()
        touch(button, MotionEvent.ACTION_DOWN, RIGHT)
        settle()
        assertEquals(listOf("LS 0.60,0.00"), walking())
        assertEquals("RT:1.0", triggers().last())
        touch(button, MotionEvent.ACTION_UP, RIGHT)
        settle()
        assertEquals(listOf("LS 0.60,0.00", "LS 0.00,0.00"), walking())

        doubleTapTop(button)
        settle()
        clear()
        touch(button, MotionEvent.ACTION_DOWN, TOP)
        settle()
        assertEquals(listOf("LS 0.00,-0.60"), walking())
        touch(button, MotionEvent.ACTION_UP, TOP)
        settle()
        assertEquals(listOf("LS 0.00,-0.60", "LS 0.00,0.00"), walking())
    }

    @Test fun latchedButton_keepsItsDirectionAndOneTapStopsBoth() = listOf(true, false).forEach { aim ->
        val held = shoot().copy(holdToggle = true, holdDurationMs = 250L, buttonAimEnabled = aim)
        onBothProtocols(held) {
            val button = views[0]
            touch(button, MotionEvent.ACTION_DOWN, RIGHT)
            SystemClock.sleep(450)
            touch(button, MotionEvent.ACTION_UP, RIGHT)
            settle()
            assertEquals("aim=$aim $log", listOf("LS 0.60,0.00"), walking())
            assertEquals("aim=$aim $log", "RT:1.0", triggers().last())
            tap(button, LEFT)
            settle()
            assertEquals("aim=$aim $log", listOf("LS 0.60,0.00", "LS 0.00,0.00"), walking())
            assertEquals("aim=$aim $log", "RT:0.0", triggers().last())
        }
    }

    @Test fun heldStick_isReplacedByADirectionButNotByTheMiddle() = onBothProtocols(shoot(), stick()) {
        val (button, stick) = views
        holdStickRight(stick)
        tap(button, CENTER)
        settle()
        clear()
        SystemClock.sleep(250)
        assertFalse("middle leaves the stick alone: $log", sticks().any { it == "STICK_L 0.00,0.00" })

        touch(button, MotionEvent.ACTION_DOWN, LEFT)
        settle()
        assertEquals(listOf("LS -0.60,0.00"), walking())
        assertEquals("held stick centered: $log", "STICK_L 0.00,0.00", sticks().last())
        touch(button, MotionEvent.ACTION_UP, LEFT)
        settle()
        assertEquals("LS 0.00,0.00", walking().last())
        clear()
        SystemClock.sleep(300)
        assertTrue("stands still after lift: $log", sticks().all { it == "STICK_L 0.00,0.00" })
    }

    @Test fun movingAStickOrEditMode_endsTheRun() = onBothProtocols(shoot(), stick()) {
        val (button, stick) = views
        doubleTapTop(button)
        settle()
        assertEquals("LS 0.00,-1.00", walking().last())
        holdStickRight(stick)
        settle()
        assertEquals("stick takes over: $log", "LS 0.00,0.00", walking().last())
        onMain { SwipeManager.recenterAllSticks() }
        settle()

        doubleTapTop(button)
        settle()
        assertEquals("LS 0.00,-1.00", walking().last())
        onMain { GlobalSettings.editMode = true }
        settle()
        assertEquals("Edit Mode stops it: $log", "LS 0.00,0.00", walking().last())
        onMain { GlobalSettings.editMode = false }
    }

    @Test fun excludedButton_marksItsWalkingForCameraFollow() =
        onBothProtocols(shoot().copy(excludeFromCameraFollow = true)) {
            tap(views[0], RIGHT)
            settle()
            assertTrue("$log", log.any { it.startsWith("STICK_MACRO_L_NO_FOLLOW") && "0.6" in it })
            assertFalse("$log", log.any { it.startsWith("STICK_MACRO_L:") && "0.6" in it })
        }

    @Test fun editor_showsSavesAndExcludesConflictingModes() {
        val control = shoot().copy(buttonPlus = ButtonPlusSettings())
        ActivityScenario.launch<Activity>(Intent(instrumentation.targetContext, MainActivity::class.java)).use { scenario ->
            scenario.onActivity { PropertySheetBuilder(it, control) {}.showPropertySheet() }
            instrumentation.waitForIdleSync()
            val root = onMain { WindowInspector.getGlobalWindowViews().last { it.findViewById<View>(android.R.id.button1) != null } }
            fun check(text: String) = nodes(root).filterIsInstance<CheckBox>().first { text in it.text }
            fun field(label: String): EditText {
                val all = nodes(root)
                val index = all.indexOfFirst { it is TextView && it !is EditText && it.text.toString() == label }
                check(index >= 0) { "No editor label \"$label\"" }
                return all.drop(index + 1).filterIsInstance<EditText>().first()
            }
            onMain { check("where I first touch").isChecked = true }
            instrumentation.waitForIdleSync()
            assertTrue(onMain { check("xclude from").isShown })
            assertTrue(onMain { field("Right payload").isShown })
            assertFalse(onMain { field("Top right payload").isShown })
            onMain {
                field("Top payload").setText("LS:U60")
                field("Right payload").setText("LS:R60")
                check("Double-tap the top").isChecked = true
            }
            scrollTo(root, onMain { check("where I first touch") })
            SystemClock.sleep(500)
            screenshot("editor")
            onMain { check("acro").isChecked = true }
            assertFalse(onMain { check("where I first touch").isChecked })
            onMain { check("where I first touch").isChecked = true }
            onMain { root.findViewById<Button>(android.R.id.button1).performClick() }
        }
        assertEquals(
            ButtonPlusSettings(enabled = true, upPayload = "LS:U60", rightPayload = "LS:R60", doubleTapRunLatch = true),
            control.buttonPlus
        )
        assertFalse(control.macroModeEnabled)
    }

    // ── Controls ──

    private fun shoot() = Control(
        id = "shoot", type = ControlType.BUTTON, x = 20f, y = 400f, w = W, h = H, payload = "RT:1.0",
        name = "Shoot", buttonAimEnabled = true, buttonAimOutput = ButtonAimOutput.GAME_MOUSE, buttonPlus = walk
    )

    private fun stick() = Control(
        id = "walk", type = ControlType.STICK, x = 20f, y = 900f, w = 400f, h = 400f, payload = "STICK_L",
        autoCenter = false
    )

    // ── Harness ──

    private fun onBothProtocols(vararg controls: Control, block: Session.() -> Unit) {
        for (scoped in listOf(false, true)) Receiver(scoped).use { receiver ->
            onMain {
                GlobalSettings.editMode = false
                NetworkClient.updateSettings("127.0.0.1", receiver.port, false)
            }
            UdpClient.initialize("127.0.0.1", receiver.port)
            SystemClock.sleep(300)
            NetworkClient.start()
            await("protocol scoped=$scoped") { UdpClient.floatingSupported == scoped && receiver.connected }
            ActivityScenario.launch<Activity>(Intent(instrumentation.targetContext, MainActivity::class.java)).use { scenario ->
                val views = mutableListOf<ControlView>()
                scenario.onActivity { activity ->
                    val frame = FrameLayout(activity)
                    activity.setContentView(frame)
                    controls.forEach { control ->
                        // copy() keeps each protocol run independent of the last one.
                        val view = ControlView(activity, control.copy())
                        frame.addView(view, FrameLayout.LayoutParams(control.w.toInt(), control.h.toInt()).apply {
                            leftMargin = control.x.toInt(); topMargin = control.y.toInt()
                        })
                        views += view
                    }
                }
                instrumentation.waitForIdleSync()
                val session = Session(views, receiver, if (scoped) "confirmed" else "legacy")
                session.settle()
                session.clear()
                try {
                    session.block()
                } catch (failure: AssertionError) {
                    throw AssertionError("${session.label}: ${failure.message}\nsent: ${session.log}", failure)
                } finally {
                    onMain { views.forEach(ControlView::releaseFloatingRuntime) }
                    SystemClock.sleep(200)
                }
            }
            onMain { NetworkClient.close() }
            UdpClient.close()
        }
    }

    private inner class Session(val views: List<ControlView>, val receiver: Receiver, val label: String) {
        val log get() = receiver.commands()
        fun commands() = log
        fun clear() = receiver.clear()
        fun settle() = SystemClock.sleep(350)
        fun triggers() = log.filter { it.startsWith("RT:") }
        private fun positions(name: String, shown: String) = log.filter { it.startsWith(name) }.map {
            val (x, y) = it.substringAfterLast(':').split(',').map(String::toFloat)
            String.format(Locale.US, "%s %.2f,%.2f", shown, x + 0f, y + 0f)
        }
        /** Consecutive repeats collapse: only changes matter to the receiver. */
        fun walking() = positions("STICK_MACRO_L", "LS").fold(listOf<String>()) { all, next ->
            if (all.lastOrNull() == next) all else all + next
        }
        fun sticks() = positions("STICK_L", "STICK_L")
        fun aim() = log.filter { it.startsWith("GAME_DELTA:") }
            .sumOf { it.substringAfter(':').substringBefore(',').toDouble() }.toFloat()

        private var downTime = 0L
        /** [time] is when the finger moved, as a touchscreen reports it, not when the app got to it. */
        fun touch(view: View, action: Int, point: Pair<Float, Float>, time: Long? = null) {
            onMain {
                val now = time ?: SystemClock.uptimeMillis()
                if (action == MotionEvent.ACTION_DOWN) downTime = now
                val event = MotionEvent.obtain(downTime, now, action, point.first, point.second, 0)
                try { view.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            if (action == MotionEvent.ACTION_MOVE) SystemClock.sleep(12)
        }
        fun tap(view: View, point: Pair<Float, Float>, start: Long = SystemClock.uptimeMillis()) {
            touch(view, MotionEvent.ACTION_DOWN, point, start)
            SystemClock.sleep(40)
            touch(view, MotionEvent.ACTION_UP, point, start + 80)
        }
        fun doubleTapTop(view: View) {
            val start = SystemClock.uptimeMillis()
            tap(view, TOP, start)
            SystemClock.sleep(40)
            tap(view, TOP, start + 160)
        }
        fun holdStickRight(view: View) {
            touch(view, MotionEvent.ACTION_DOWN, 200f to 200f)
            for (x in listOf(260f, 320f, 380f)) touch(view, MotionEvent.ACTION_MOVE, x to 200f)
            touch(view, MotionEvent.ACTION_UP, 380f to 200f)
            settle()
        }
        fun draw(view: View, name: String) = onMain {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            save(bitmap, name)
        }
    }

    /** Acknowledges like the real receiver when [scoped]; otherwise behaves like an older one. */
    private class Receiver(private val scoped: Boolean) : AutoCloseable {
        private val socket = DatagramSocket(0, InetAddress.getByName("127.0.0.1"))
        private val received = sortedMapOf<Long, String>()
        private var clearedThrough = -1L
        @Volatile var connected = false
        val port get() = socket.localPort
        private val thread = Thread {
            val packet = DatagramPacket(ByteArray(2048), 2048)
            while (!socket.isClosed) {
                packet.length = 2048
                runCatching { socket.receive(packet) }.onFailure { return@Thread }
                val text = String(packet.data, 0, packet.length)
                handle(text.removePrefix("player1:").trim()) { reply ->
                    val bytes = reply.toByteArray()
                    runCatching { socket.send(DatagramPacket(bytes, bytes.size, packet.socketAddress)) }
                }
            }
        }.apply { isDaemon = true; start() }

        private fun handle(text: String, reply: (String) -> Unit) {
            val parts = text.split(':')
            when {
                text.startsWith("CONNECT") || text.startsWith("REGISTER") -> connected = true
                parts[0] == "PHONE_CAPS_V1" -> if (scoped) reply(PhoneOutputProtocol.capabilityAck(parts[1], parts[2]))
                parts[0].startsWith("PHONE_") -> {
                    if (parts[0] == "PHONE_STATE_V1") record(parts[2].toLong(), decode(parts[4]))
                    if (parts[0] == "PHONE_EVENT_V1") record(parts[2].toLong(), decode(parts[6]))
                    reply(PhoneOutputProtocol.acknowledgement(parts[1], parts[2].toLong()))
                }
                parts[0] == "OUTPUT" -> record(parts[2].toLong(), parts.drop(3).joinToString(":"))
                parts[0].startsWith("STICK_") && parts.size == 4 -> record(parts[2].toLong(), "${parts[0]}:${parts[3]}")
            }
        }
        private fun decode(value: String) = URLDecoder.decode(value, "UTF-8")
        @Synchronized private fun record(sequence: Long, command: String) {
            if (sequence > clearedThrough) received[sequence] = command
        }
        @Synchronized fun commands(): List<String> = received.values.toList()
        @Synchronized fun clear() {
            clearedThrough = received.keys.lastOrNull() ?: clearedThrough
            received.clear()
        }
        override fun close() { socket.close(); thread.join(1000) }
    }

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { "Timed out waiting for $what" }
            SystemClock.sleep(25)
        }
    }

    private fun nodes(view: View): List<View> = listOf(view) +
        if (view is ViewGroup && view !is Spinner) view.children.flatMap { nodes(it).asSequence() }.toList() else emptyList()

    private fun scrollTo(root: View, child: View) = onMain {
        val bounds = android.graphics.Rect()
        child.getDrawingRect(bounds)
        val scroll = nodes(root).filterIsInstance<ScrollView>().first()
        (scroll.getChildAt(0) as ViewGroup).offsetDescendantRectToMyCoords(child, bounds)
        scroll.scrollTo(0, bounds.top)
    }

    private fun screenshot(name: String) =
        save(instrumentation.uiAutomation.takeScreenshot() ?: error("Screenshot unavailable"), name)

    private fun save(bitmap: Bitmap, name: String) {
        File(output, "button-plus-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun <T> onMain(action: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(action) }
        return result!!.getOrThrow()
    }

    private companion object {
        const val W = 465f
        const val H = 271f
        val TOP = 232f to 15f
        val RIGHT = 445f to 135f
        val LEFT = 20f to 135f
        val CENTER = 235f to 138f
    }
}
