package au.iris.local.companion.gaze

import androidx.compose.ui.graphics.Color
import au.iris.local.companion.CompanionState
import au.iris.local.companion.SLEEPY_Z_MAX_ALPHA
import au.iris.local.companion.SLEEPY_Z_MIN_FADE_ALPHA
import au.iris.local.companion.SLEEPY_Z_TEXT_COLOR
import au.iris.local.companion.SpikeDiagnostics
import au.iris.local.companion.computeSleepyZFrame
import au.iris.local.companion.formatSpikeDiagnostics
import au.iris.local.companion.isQuickTap
import au.iris.local.companion.shouldShowSleepyFloatingZs
import au.iris.local.theme.AnimationLevel
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun activeGestureNameTracksAmbientTrackingNodSquintAndDragRelease() {
        val engine = VikingMicroGestureEngine(Random(42L))
        assertEquals("Ambient Drift", engine.activeGestureName)

        // Touch down enters Tracking
        engine.onTouchDown(0.2f, 0.1f, 0.10f)
        assertEquals("Tracking", engine.activeGestureName)
        engine.update(0.12f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Tracking", engine.activeGestureName)

        // Quick tap release enters Nod
        engine.onTouchUp(0.14f, isTap = true)
        assertEquals("Nod", engine.activeGestureName)
        engine.update(0.25f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Nod", engine.activeGestureName)

        // Second quick tap within double-tap window enters Squint
        engine.onTouchDown(0.2f, 0.1f, 0.28f)
        assertEquals("Tracking", engine.activeGestureName)
        engine.onTouchUp(0.32f, isTap = true)
        assertEquals("Squint", engine.activeGestureName)
        engine.update(0.45f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Squint", engine.activeGestureName)

        // After reaction duration expires, returns to Ambient Drift
        engine.update(0.75f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Ambient Drift", engine.activeGestureName)

        // Drag release (isTap = false) returns directly to Ambient Drift without Nod/Squint
        engine.onTouchDown(0.0f, 0.0f, 1.00f)
        assertEquals("Tracking", engine.activeGestureName)
        engine.onTouchMove(0.8f, 0.5f)
        engine.onTouchUp(1.20f, isTap = false)
        assertEquals("Ambient Drift", engine.activeGestureName)
        engine.update(1.25f, 0.02f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Ambient Drift", engine.activeGestureName)
    }

    @Test
    fun formatSpikeDiagnosticsDisplaysActiveGestureAlongsideFpsAndLoad() {
        val diagnostics = SpikeDiagnostics(
            totalRamMb = 8192L,
            availRamMb = 4096L,
            pssMb = 200L,
            nativePssMb = 90L,
            nativeHeapMb = 64L,
            graphicsMb = 40L,
            baselinePssMb = 160L,
            baselineGraphicsMb = 20L,
            loadTimeMs = 350L,
            fps = 60f,
            activeGesture = "Squint",
        )
        val formatted = formatSpikeDiagnostics(diagnostics)
        assertTrue("Expected load time in diagnostics: $formatted", formatted.contains("Viking load 350 ms"))
        assertTrue("Expected FPS in diagnostics: $formatted", formatted.contains("60 FPS"))
        assertTrue("Expected Gesture in diagnostics: $formatted", formatted.contains("Gesture: Squint"))
    }

    @Test
    fun isQuickTapDifferentiatesTapFromDragAndLongHold() {
        val touchSlopPx = 24f
        assertTrue(isQuickTap(maxTravelPx = 0f, touchSlopPx = touchSlopPx, durationMs = 60L))
        assertTrue(isQuickTap(maxTravelPx = 12f, touchSlopPx = touchSlopPx, durationMs = 200L))
        assertTrue(isQuickTap(maxTravelPx = 24f, touchSlopPx = touchSlopPx, durationMs = 400L))

        // Exceeds drag threshold
        assertFalse(isQuickTap(maxTravelPx = 24.5f, touchSlopPx = touchSlopPx, durationMs = 80L))
        // Exceeds tap duration (long hold)
        assertFalse(isQuickTap(maxTravelPx = 4f, touchSlopPx = touchSlopPx, durationMs = 450L))
        // Invalid inputs
        assertFalse(isQuickTap(maxTravelPx = Float.NaN, touchSlopPx = touchSlopPx, durationMs = 50L))
        assertFalse(isQuickTap(maxTravelPx = 0f, touchSlopPx = -1f, durationMs = 50L))
    }

    @Test
    fun largeDeltaSecOnResumeClampsSmoothlyWithoutNanOrOutOfBounds() {
        val engine = VikingMicroGestureEngine(Random(42L))
        engine.onTouchDown(1.0f, -1.0f, 0.5f)
        engine.update(0.6f, 0.1f, CompanionState.IDLE, animationsEnabled = true)
        engine.onTouchUp(0.6f, isTap = false)
        assertEquals("Ambient Drift", engine.activeGestureName)

        val largeDeltaSec = 5.0f
        var elapsedSec = 0.6f + largeDeltaSec
        val resumed = engine.update(
            elapsedSec = elapsedSec,
            deltaSec = largeDeltaSec,
            companionState = CompanionState.THINKING,
            animationsEnabled = true,
        )

        assertFalse("yawDeg should not be NaN", resumed.yawDeg.isNaN())
        assertFalse("pitchDeg should not be NaN", resumed.pitchDeg.isNaN())
        assertFalse("blinkWeight should not be NaN", resumed.blinkWeight.isNaN())
        assertTrue("yawDeg should be finite", resumed.yawDeg.isFinite())
        assertTrue("pitchDeg should be finite", resumed.pitchDeg.isFinite())
        assertTrue("blinkWeight should be finite", resumed.blinkWeight.isFinite())
        assertTrue(
            "yawDeg out of bounds after large delta: ${resumed.yawDeg}",
            resumed.yawDeg in -VikingMicroGestureEngine.MAX_GAZE_YAW_DEG..VikingMicroGestureEngine.MAX_GAZE_YAW_DEG,
        )
        assertTrue(
            "pitchDeg out of bounds after large delta: ${resumed.pitchDeg}",
            resumed.pitchDeg in -VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG..VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG,
        )
        assertTrue(
            "blinkWeight out of bounds after large delta: ${resumed.blinkWeight}",
            resumed.blinkWeight in 0f..1f,
        )

        val dt = 1f / 60f
        repeat(30) {
            elapsedSec += dt
            val out = engine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            assertTrue(out.yawDeg.isFinite())
            assertTrue(out.pitchDeg.isFinite())
            assertTrue(out.blinkWeight.isFinite())
            assertTrue(out.yawDeg in -VikingMicroGestureEngine.MAX_GAZE_YAW_DEG..VikingMicroGestureEngine.MAX_GAZE_YAW_DEG)
            assertTrue(out.pitchDeg in -VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG..VikingMicroGestureEngine.MAX_GAZE_PITCH_DEG)
            assertTrue(out.blinkWeight in 0f..1f)
        }
    }

    @Test
    fun sleepyStateMaintainsDrowsyLidsBlinkBaseline() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.05f
        var elapsedSec = 0f

        repeat(100) {
            elapsedSec += dt
            val out = engine.update(elapsedSec, dt, CompanionState.SLEEPY, animationsEnabled = true)
            assertTrue(
                "Expected SLEEPY blinkWeight >= 0.88f (gently closed eyes), got ${out.blinkWeight} at t=$elapsedSec",
                out.blinkWeight >= 0.88f,
            )
            assertTrue("blinkWeight out of [0, 1]: ${out.blinkWeight}", out.blinkWeight in 0f..1f)
        }
    }

    @Test
    fun sleepyFloatingZsRenderOnlyInSleepyWithAnimationsAndNormalEnergy() {
        assertTrue(
            shouldShowSleepyFloatingZs(
                companionState = CompanionState.SLEEPY,
                effectiveAnimationLevel = AnimationLevel.FULL,
                lowEnergy3dPacing = false,
            ),
        )
        assertTrue(
            shouldShowSleepyFloatingZs(
                companionState = CompanionState.SLEEPY,
                effectiveAnimationLevel = AnimationLevel.GENTLE,
                lowEnergy3dPacing = false,
            ),
        )
        // Disabled when Remove Animations (OFF) is active
        assertFalse(
            shouldShowSleepyFloatingZs(
                companionState = CompanionState.SLEEPY,
                effectiveAnimationLevel = AnimationLevel.OFF,
                lowEnergy3dPacing = false,
            ),
        )
        // Disabled when Low-Energy mode is active
        assertFalse(
            shouldShowSleepyFloatingZs(
                companionState = CompanionState.SLEEPY,
                effectiveAnimationLevel = AnimationLevel.GENTLE,
                lowEnergy3dPacing = true,
            ),
        )
        // Disabled for every non-SLEEPY companion state
        for (state in CompanionState.entries) {
            if (state != CompanionState.SLEEPY) {
                assertFalse(
                    "Floating Zs must not render in state $state",
                    shouldShowSleepyFloatingZs(
                        companionState = state,
                        effectiveAnimationLevel = AnimationLevel.FULL,
                        lowEnergy3dPacing = false,
                    ),
                )
            }
        }
    }

    @Test
    fun sleepyZFrameRisesAndFadesWithDarkWarmCharcoalTone() {
        val start = computeSleepyZFrame(0f)
        val peak = computeSleepyZFrame(0.12f)
        val mid = computeSleepyZFrame(0.55f)
        val lateFade = computeSleepyZFrame(0.92f)
        val nearEnd = computeSleepyZFrame(0.99f)

        assertEquals(Color(0xFF2C241E), SLEEPY_Z_TEXT_COLOR)
        assertEquals(0.90f, SLEEPY_Z_MAX_ALPHA, 0.001f)
        assertEquals(0.15f, SLEEPY_Z_MIN_FADE_ALPHA, 0.001f)
        assertEquals(0f, start.alpha, 0.001f)
        assertEquals(SLEEPY_Z_MAX_ALPHA, peak.alpha, 0.001f)
        assertTrue("Alpha should fade down smoothly after peak: ${mid.alpha}", mid.alpha in 0.25f..0.45f)
        assertEquals(SLEEPY_Z_MIN_FADE_ALPHA, lateFade.alpha, 0.001f)
        assertTrue("Alpha should taper cleanly toward 0 at end of cycle: ${nearEnd.alpha}", nearEnd.alpha < 0.03f)
        assertTrue(
            "Z should rise monotonically",
            start.riseFraction < peak.riseFraction &&
                peak.riseFraction < mid.riseFraction &&
                mid.riseFraction < lateFade.riseFraction &&
                lateFade.riseFraction < nearEnd.riseFraction,
        )
    }

    @Test
    fun doubleTapReactionExhibitsCheerfulYawShimmyDeflection() {
        val baselineEngine = VikingMicroGestureEngine(Random(42L))
        val doubleTapEngine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.01f
        var elapsedSec = 0f

        doubleTapEngine.onTouchDown(0f, 0f, 0.02f)
        doubleTapEngine.onTouchUp(0.04f)
        doubleTapEngine.onTouchDown(0f, 0f, 0.10f)
        doubleTapEngine.onTouchUp(0.12f)

        var maxPositiveShimmy = 0f
        var maxNegativeShimmy = 0f
        var postReactionDelta = 0f

        repeat(60) { step ->
            elapsedSec += dt
            val baseOut = baselineEngine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            val tapOut = doubleTapEngine.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            val yawDelta = tapOut.yawDeg - baseOut.yawDeg

            if (elapsedSec in 0.12f..(0.12f + VikingMicroGestureEngine.TAP_REACTION_DURATION_SEC)) {
                if (yawDelta > maxPositiveShimmy) maxPositiveShimmy = yawDelta
                if (yawDelta < maxNegativeShimmy) maxNegativeShimmy = yawDelta
            } else if (step == 59) {
                postReactionDelta = kotlin.math.abs(yawDelta)
            }
        }

        assertTrue("Expected positive yaw shimmy >= 1.8f, got $maxPositiveShimmy", maxPositiveShimmy >= 1.8f)
        assertTrue("Expected negative yaw shimmy <= -1.8f, got $maxNegativeShimmy", maxNegativeShimmy <= -1.8f)
        assertTrue("Expected yaw shimmy to settle after reaction window, got $postReactionDelta", postReactionDelta < 0.05f)
    }
}
