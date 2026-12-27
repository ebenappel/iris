package au.iris.local.companion.gaze

import au.iris.local.companion.CompanionState
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VikingMicroGestureEngineTest {

    @Test
    fun gazeOutputAlwaysStaysClampedAcrossRandomizedUpdates() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val rng = Random(1234L)
        val states = CompanionState.entries
        var elapsedSec = 0f

        repeat(1000) { step ->
            val deltaSec = 0.008f + rng.nextFloat() * 0.08f
            elapsedSec += deltaSec

            when (step % 25) {
                0 -> engine.onTouchDown(
                    normalizedX = rng.nextFloat() * 4f - 2f,
                    normalizedY = rng.nextFloat() * 4f - 2f,
                    timeSec = elapsedSec,
                )
                1, 2, 3 -> engine.onTouchMove(
                    normalizedX = rng.nextFloat() * 4f - 2f,
                    normalizedY = rng.nextFloat() * 4f - 2f,
                )
                4 -> engine.onTouchUp(elapsedSec)
            }

            val state = states[rng.nextInt(states.size)]
            val output = engine.update(
                elapsedSec = elapsedSec,
                deltaSec = deltaSec,
                companionState = state,
                animationsEnabled = true,
            )

            assertTrue(
                "yawDeg out of bounds: ${output.yawDeg}",
                output.yawDeg in -VikingMicroGestureEngine.MAX_GAZE_YAW_DEG..VikingMicroGestureEngine.MAX_GAZE_YAW_DEG,
            )
            assertTrue(
                "pitchDeg out of bounds: ${output.pitchDeg}",
                output.pitchDeg in -VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG..VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG,
            )
            assertTrue(
                "blinkWeight out of bounds: ${output.blinkWeight}",
                output.blinkWeight in 0f..1f,
            )
        }
    }

    @Test
    fun animationsDisabledReturnsStrictlyZero() {
        val engine = VikingMicroGestureEngine(Random(42L))
        engine.onTouchDown(1.0f, 1.0f, 0.5f)
        engine.onTouchUp(0.6f)

        var elapsedSec = 0f
        repeat(300) {
            elapsedSec += 0.02f
            val output = engine.update(
                elapsedSec = elapsedSec,
                deltaSec = 0.02f,
                companionState = CompanionState.THINKING,
                animationsEnabled = false,
            )
            assertEquals(0f, output.yawDeg, 0f)
            assertEquals(0f, output.pitchDeg, 0f)
            assertEquals(0f, output.blinkWeight, 0f)
        }
    }

    @Test
    fun touchDragInterpolatesSmoothlyAndConvergesWithinHalfSecond() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 1f / 60f
        var elapsedSec = 0f

        engine.onTouchDown(1.0f, 1.0f, elapsedSec)

        // First frame should move smoothly toward target, not snap immediately
        elapsedSec += dt
        val firstFrame = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
        assertTrue("First frame yaw should be positive: ${firstFrame.yawDeg}", firstFrame.yawDeg > 0.5f)
        assertTrue(
            "First frame yaw should not snap to max: ${firstFrame.yawDeg}",
            firstFrame.yawDeg < VikingMicroGestureEngine.MAX_GAZE_YAW_DEG * 0.5f,
        )

        // Step up to 0.5s total
        var latest = firstFrame
        repeat(29) {
            elapsedSec += dt
            latest = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            assertTrue(latest.yawDeg <= VikingMicroGestureEngine.MAX_GAZE_YAW_DEG)
            assertTrue(latest.pitchDeg <= VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG)
        }

        assertEquals(VikingMicroGestureEngine.MAX_GAZE_YAW_DEG, latest.yawDeg, 0.6f)
        assertEquals(VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG, latest.pitchDeg, 0.5f)
    }

    @Test
    fun touchReleaseSmoothlyReturnsGazeTowardZero() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 1f / 60f
        var elapsedSec = 0f

        engine.onTouchDown(1.0f, 1.0f, elapsedSec)
        var preRelease = MicroGestureOutput(0f, 0f, 0f)
        repeat(60) {
            elapsedSec += dt
            preRelease = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
        }
        assertTrue(preRelease.yawDeg > 17f)

        engine.onTouchUp(elapsedSec)

        // Immediately after release, gaze should decrease smoothly rather than snapping to 0
        elapsedSec += dt
        val justAfterRelease = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
        assertTrue(justAfterRelease.yawDeg < preRelease.yawDeg)
        assertTrue(justAfterRelease.yawDeg > 10f)

        // After 1.0s post-release, gaze should settle back into ambient range near zero
        var settled = justAfterRelease
        repeat(59) {
            elapsedSec += dt
            settled = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
        }
        assertTrue(
            "Yaw should return near ambient range after release: ${settled.yawDeg}",
            kotlin.math.abs(settled.yawDeg) <= VikingMicroGestureEngine.AMBIENT_YAW_AMPLITUDE + 0.5f,
        )
        assertTrue(
            "Pitch should return near ambient range after release: ${settled.pitchDeg}",
            kotlin.math.abs(settled.pitchDeg) <= VikingMicroGestureEngine.AMBIENT_PITCH_AMPLITUDE + 0.5f,
        )
    }

    @Test
    fun tapReactionTriggersPositiveNodWithinWindowAndReturnsToBaseline() {
        val baselineEngine = VikingMicroGestureEngine(Random(42L))
        val tapEngine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.02f
        var elapsedSec = 0f

        tapEngine.onTouchDown(0f, 0f, 0.02f)
        tapEngine.onTouchUp(0.04f)

        var maxNodDelta = 0f
        var postReactionDelta = 0f

        repeat(40) { step ->
            elapsedSec += dt
            val baseOut = baselineEngine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            val tapOut = tapEngine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            val pitchDelta = tapOut.pitchDeg - baseOut.pitchDeg

            if (elapsedSec <= 0.04f + 0.35f) {
                if (pitchDelta > maxNodDelta) {
                    maxNodDelta = pitchDelta
                }
            } else if (step == 39) {
                postReactionDelta = kotlin.math.abs(pitchDelta)
            }
        }

        assertTrue("Expected positive nod pitch delta >= 3.0f, got $maxNodDelta", maxNodDelta >= 3.0f)
        assertTrue("Expected nod reaction to return to 0 after 0.35s, got $postReactionDelta", postReactionDelta < 0.05f)
    }

    @Test
    fun doubleTapTriggersCheerfulSquint() {
        val engine = VikingMicroGestureEngine(Random(42L))
        engine.onTouchDown(0f, 0f, 0.1f)
        engine.onTouchUp(0.12f)
        engine.onTouchDown(0f, 0f, 0.22f)
        engine.onTouchUp(0.24f)

        val duringSquint = engine.update(0.30f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertTrue(
            "Expected squint blinkWeight >= 0.35f on double-tap, got ${duringSquint.blinkWeight}",
            duringSquint.blinkWeight >= 0.35f,
        )
    }

    @Test
    fun blinkWeightsStayInUnitRangeAndPeriodicBlinksOccur() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 1f / 60f
        var elapsedSec = 0f
        var blinkCount = 0
        var inBlink = false

        // Before initial scheduled blink at 3.2s, blinkWeight should be 0
        while (elapsedSec < 3.1f) {
            elapsedSec += dt
            val out = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            assertEquals(0f, out.blinkWeight, 0f)
        }

        // Run up to 30s and count distinct blink pulses
        while (elapsedSec < 30f) {
            elapsedSec += dt
            val out = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            assertTrue("blinkWeight out of [0, 1]: ${out.blinkWeight}", out.blinkWeight in 0f..1f)
            if (out.blinkWeight > 0.2f && !inBlink) {
                inBlink = true
                blinkCount++
            } else if (out.blinkWeight == 0f && inBlink) {
                inBlink = false
            }
        }

        assertTrue("Expected at least 4 blinks in 30s, got $blinkCount", blinkCount >= 4)
    }

    @Test
    fun stateModulationAppliesSleepyAndThinkingBiases() {
        val sleepyEngine = VikingMicroGestureEngine(Random(42L))
        val thinkingEngine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.05f
        var elapsedSec = 0f
        lateinit var sleepyOut: MicroGestureOutput
        lateinit var thinkingOut: MicroGestureOutput

        repeat(40) {
            elapsedSec += dt
            sleepyOut = sleepyEngine.update(elapsedSec, dt, CompanionState.SLEEPY, animationsEnabled = true)
            thinkingOut = thinkingEngine.update(elapsedSec, dt, CompanionState.THINKING, animationsEnabled = true)
        }

        assertTrue("SLEEPY should bias pitch downward: ${sleepyOut.pitchDeg}", sleepyOut.pitchDeg < -1.0f)
        assertTrue("THINKING should bias pitch upward: ${thinkingOut.pitchDeg}", thinkingOut.pitchDeg > 2.0f)
        assertTrue("THINKING should bias yaw positively: ${thinkingOut.yawDeg}", thinkingOut.yawDeg > 2.0f)
    }
}
