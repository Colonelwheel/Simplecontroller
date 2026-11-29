package com.example.simplecontroller.ui

import com.example.simplecontroller.model.TouchStageAction
import org.junit.Assert.*
import org.junit.Test

class TouchAimLatchTest {
    private val all = setOf(TouchContactLevel.MEDIUM, TouchContactLevel.HIGH)

    @Test fun latchedStage_confirmsOnItsOwnTimer_evenWhileTheTargetIsAlreadyHigher() {
        // Stage 3 fallback: quick squeeze latches ADS fast; keeping it squeezed for 1 s also fires.
        val latch = TouchAimStageLatchTracker {
            when (it) {
                TouchContactLevel.MEDIUM -> 30L
                TouchContactLevel.HIGH -> 1000L
                else -> 0L
            }
        }
        assertFalse(latch.onTarget(TouchContactLevel.HIGH, 0L, all) { true })
        assertEquals(30L, latch.nextDeadlineMs())
        assertTrue(latch.onTime(30L))
        assertEquals(TouchContactLevel.MEDIUM, latch.highestLatched())
        // Relaxing below High before 1 s keeps ADS only.
        latch.onTarget(TouchContactLevel.AIM_ONLY, 500L, all) { true }
        assertEquals(setOf(TouchContactLevel.MEDIUM), latch.latched)
        assertNull(latch.nextDeadlineMs())
        // Holding High for a full second latches it too.
        latch.onTarget(TouchContactLevel.HIGH, 600L, all) { true }
        assertFalse(latch.onTime(1599L))
        assertTrue(latch.onTime(1600L))
        assertEquals(TouchContactLevel.HIGH, latch.highestLatched())
    }

    @Test fun dipBelowAStage_restartsItsTimer() {
        val latch = TouchAimStageLatchTracker { 100L }
        latch.onTarget(TouchContactLevel.MEDIUM, 0L, all) { true }
        latch.onTarget(TouchContactLevel.LOW, 50L, all) { true }
        latch.onTarget(TouchContactLevel.MEDIUM, 60L, all) { true }
        assertFalse(latch.onTime(159L))
        assertTrue(latch.onTime(160L))
    }

    @Test fun onlyLatchableAndAllowedStagesLatch() {
        val latch = TouchAimStageLatchTracker { 0L }
        assertTrue(latch.onTarget(TouchContactLevel.HIGH, 0L, setOf(TouchContactLevel.HIGH)) {
            it != TouchContactLevel.MEDIUM
        })
        assertEquals(setOf(TouchContactLevel.HIGH), latch.latched)
        val gated = TouchAimStageLatchTracker { 0L }
        assertFalse(gated.onTarget(TouchContactLevel.HIGH, 0L, all) { false })
        assertTrue(gated.latched.isEmpty())
    }

    @Test fun retainOnly_keepsClickLockLatchesForTheNextTouch() {
        val latch = TouchAimStageLatchTracker { 0L }
        latch.onTarget(TouchContactLevel.HIGH, 0L, all) { true }
        latch.retainOnly(setOf(TouchContactLevel.MEDIUM))
        assertEquals(setOf(TouchContactLevel.MEDIUM), latch.latched)
        latch.clear()
        assertTrue(latch.latched.isEmpty())
    }

    @Test fun latchedStage_staysHeldBelowItsThreshold_untilLift() {
        val f = Fixture()
        f.stages = listOf(stage(TouchContactLevel.MEDIUM, "LT:1.0"), stage(TouchContactLevel.HIGH, "RT:1.0"))
        f.controller.transition(f.stages, TouchContactLevel.MEDIUM, false, emptySet(), setOf(TouchContactLevel.MEDIUM))
        f.controller.transition(f.stages, TouchContactLevel.AIM_ONLY, false, emptySet(), setOf(TouchContactLevel.MEDIUM))
        assertEquals(listOf("LT:1.0"), f.events)
        f.controller.finish(cancelled = false)
        assertEquals(listOf("LT:1.0", "LT:0.0"), f.events)
    }

    @Test fun keptLevels_surviveANaturalLift_butAHardCancelReleasesThem() {
        val f = Fixture()
        f.stages = listOf(stage(TouchContactLevel.MEDIUM, "LT:1.0"))
        f.controller.transition(f.stages, TouchContactLevel.MEDIUM, true, emptySet(), setOf(TouchContactLevel.MEDIUM))
        f.controller.finish(cancelled = false, keepLevels = setOf(TouchContactLevel.MEDIUM))
        assertEquals(listOf("LT:1.0"), f.events)
        // The next touch keeps the same hold without a new edge.
        f.controller.transition(f.stages, TouchContactLevel.MEDIUM, true, emptySet(), setOf(TouchContactLevel.MEDIUM))
        assertEquals(listOf("LT:1.0"), f.events)
        f.controller.finish(cancelled = true)
        assertEquals(listOf("LT:1.0", "LT:0.0"), f.events)
    }

    @Test fun sharedTrigger_staysHeldWhileEitherTheClickLockOrTheStageOwnsIt() {
        val f = Fixture()
        f.stages = listOf(stage(TouchContactLevel.HIGH, "RT:1.0"))
        val lock = (f.executor.activate(ButtonAimPayloadOwner.ALTERNATE, "RT:1.0")
            as ButtonAimPayloadActivationResult.Activated).lease
        f.controller.transition(f.stages, TouchContactLevel.HIGH, true, emptySet())
        f.controller.transition(f.stages, TouchContactLevel.AIM_ONLY, true, emptySet())
        assertEquals(listOf("RT:1.0"), f.events) // leaving the stage doesn't drop the locked trigger
        f.controller.transition(f.stages, TouchContactLevel.HIGH, true, emptySet())
        f.executor.releaseNormally(lock)
        assertEquals(listOf("RT:1.0"), f.events) // unlocking doesn't drop the stage's trigger
        f.controller.finish(cancelled = false)
        assertEquals(listOf("RT:1.0", "RT:0.0"), f.events)
    }

    @Test fun clickLockCommand_supportsSeveralCommandsAndModifiers() {
        val f = Fixture()
        val lock = (f.executor.activate(ButtonAimPayloadOwner.ALTERNATE, "RT:1.0,X360A(HRD200)")
            as ButtonAimPayloadActivationResult.Activated).lease
        assertTrue(f.events.containsAll(listOf("RT:1.0")))
        assertEquals(2, f.events.size)
        f.executor.releaseNormally(lock)
        assertTrue("RT:0.0" in f.events)
        val beforeTail = f.events.size
        f.advance(199L)
        assertEquals(beforeTail, f.events.size)
        f.advance(1L)
        assertEquals(beforeTail + 1, f.events.size) // X360A released after its HRD tail
    }

    private fun stage(level: TouchContactLevel, payload: String) =
        TouchAimPayloadStage(level, payload, TouchStageAction.HOLD)

    private class Fixture {
        val events = mutableListOf<String>()
        private var nowMs = 0L
        private data class Task(val deadline: Long, val action: () -> Unit, var cancelled: Boolean = false)
        private val tasks = mutableListOf<Task>()
        val executor = ButtonAimPayloadExecutor(object : ButtonAimPayloadTransport {
            override fun sendCommand(command: String) { events += command }
            override fun sendKey(key: String, pressed: Boolean) { events += "$key:$pressed" }
            override fun sendStickMacro(stickName: String, x: Float, y: Float) { events += "$stickName:$x,$y" }
            override fun onCameraFollow(command: String) = error("Unexpected edge action")
            override fun onScrollToggle() = error("Unexpected edge action")
            override fun onReleaseAll() = error("Unexpected edge action")
        }, ButtonAimPayloadScheduler { delayMs, action ->
            val task = Task(nowMs + delayMs, action)
            tasks += task
            ButtonAimScheduledTask { task.cancelled = true }
        })
        val controller = TouchAimStagePayloadController(executor) { error(it) }
        var stages = emptyList<TouchAimPayloadStage>()

        fun advance(durationMs: Long) {
            val target = nowMs + durationMs
            while (true) {
                val task = tasks.filter { it.deadline <= target }.minByOrNull { it.deadline } ?: break
                tasks.remove(task)
                nowMs = task.deadline
                if (!task.cancelled) task.action()
            }
            nowMs = target
        }
    }
}
