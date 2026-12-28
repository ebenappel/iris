package au.iris.local.companion.gaze

import au.iris.local.companion.CompanionState
import au.iris.local.companion.MIN_MAIN_FILAMENT_RAM_MB
import au.iris.local.companion.evaluateFilamentMainCompanion
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeId
import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VikingMicroGestureGroundingTest {

    @Test
    fun groundingStatePacesPitchAtZeroPointOneTwoFiveHertzBreathingCycle() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.05f
        var elapsedSec = 0f
        var prevPitch = 0f
        val upwardZeroCrossings = mutableListOf<Float>()
        var minPitch = Float.POSITIVE_INFINITY
        var maxPitch = Float.NEGATIVE_INFINITY

        // Run 4 full 8-second breathing cycles (32s)
        repeat(640) { step ->
            elapsedSec += dt
            val out = engine.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.IDLE,
                animationsEnabled = true,
                isGroundingActive = true,
            )
            assertEquals("Grounding", engine.activeGestureName)
            if (elapsedSec >= 2.0f) {
                if (out.pitchDeg < minPitch) minPitch = out.pitchDeg
                if (out.pitchDeg > maxPitch) maxPitch = out.pitchDeg
                if (step > 0 && prevPitch < 0f && out.pitchDeg >= 0f) {
                    upwardZeroCrossings.add(elapsedSec)
                }
            }
            prevPitch = out.pitchDeg
        }

        assertTrue(
            "Expected at least 3 breathing cycles in 32s, got ${upwardZeroCrossings.size}",
            upwardZeroCrossings.size >= 3,
        )
        for (i in 1 until upwardZeroCrossings.size) {
            val periodSec = upwardZeroCrossings[i] - upwardZeroCrossings[i - 1]
            val freqHz = 1.0f / periodSec
            assertEquals(
                "Breathing period should be ~8.0s (4s in / 4s out), got $periodSec",
                VikingMicroGestureEngine.GROUNDING_BREATH_PERIOD_SEC,
                periodSec,
                0.2f,
            )
            assertEquals(
                "Breathing frequency should be 0.125 Hz, got $freqHz",
                VikingMicroGestureEngine.GROUNDING_BREATH_FREQUENCY_HZ,
                freqHz,
                0.005f,
            )
        }

        assertTrue("Expected gentle positive inhale pitch (> 2.0 deg), got $maxPitch", maxPitch > 2.0f)
        assertTrue("Expected gentle negative exhale pitch (< -2.0 deg), got $minPitch", minPitch < -2.0f)
        assertTrue("Grounding pitch must stay calm and well within limits", maxPitch <= 3.0f && minPitch >= -3.0f)
    }

    @Test
    fun groundingSuppressesRapidSaccadesCompletely() {
        // Two engines with different RNG seeds must produce identical yaw/pitch during Grounding
        // because stochastic micro-saccades are completely suppressed.
        val engineA = VikingMicroGestureEngine(Random(1L))
        val engineB = VikingMicroGestureEngine(Random(999L))
        val dt = 0.05f
        var elapsedSec = 0f

        repeat(400) { // 20 seconds (well past default 4.5s saccade trigger)
            elapsedSec += dt
            val outA = engineA.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.THINKING,
                animationsEnabled = true,
                isGroundingActive = true,
            )
            val outB = engineB.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.THINKING,
                animationsEnabled = true,
                isGroundingActive = true,
            )
            assertEquals("Yaw must have zero stochastic saccade divergence at t=$elapsedSec", outA.yawDeg, outB.yawDeg, 0.0001f)
            assertEquals("Pitch must have zero stochastic saccade divergence at t=$elapsedSec", outA.pitchDeg, outB.pitchDeg, 0.0001f)
        }
    }

    @Test
    fun groundingMaintainsCalmFourToEightSecondBlinkInterval() {
        val engine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.02f
        var elapsedSec = 0f
        val blinkStartTimes = mutableListOf<Float>()
        var inBlink = false

        repeat(3000) { // 60 seconds
            elapsedSec += dt
            val out = engine.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.IDLE,
                animationsEnabled = true,
                isGroundingActive = true,
            )
            if (out.blinkWeight > 0.05f && !inBlink) {
                inBlink = true
                blinkStartTimes.add(elapsedSec)
            } else if (out.blinkWeight == 0f && inBlink) {
                inBlink = false
            }
        }

        assertTrue("Expected at least 6 calm blinks in 60s, got ${blinkStartTimes.size}", blinkStartTimes.size >= 6)
        assertTrue(
            "First blink during Grounding should wait at least 4.0s, got ${blinkStartTimes.first()}",
            blinkStartTimes.first() >= 3.98f,
        )
        for (i in 1 until blinkStartTimes.size) {
            val interval = blinkStartTimes[i] - blinkStartTimes[i - 1]
            assertTrue("Blink interval too rapid during Grounding (< 4.0s): $interval", interval >= 3.98f)
            assertTrue("Blink interval exceeded calm 8s window (+ blink duration): $interval", interval <= 8.5f)
        }
    }

    @Test
    fun lowEnergyReducedMotionHalvesGazeAmplitudeAndPreservesSafeFallbackByDefault() {
        val fullEngine = VikingMicroGestureEngine(Random(42L))
        val lowEnergyEngine = VikingMicroGestureEngine(Random(42L))
        val dt = 0.05f
        var elapsedSec = 0f
        var observedNonZero = false

        repeat(160) {
            elapsedSec += dt
            val fullOut = fullEngine.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.IDLE,
                animationsEnabled = true,
                isGroundingActive = true,
                lowEnergyReducedMotion = false,
            )
            val lowOut = lowEnergyEngine.update(
                elapsedSec = elapsedSec,
                deltaSec = dt,
                companionState = CompanionState.IDLE,
                animationsEnabled = true,
                isGroundingActive = true,
                lowEnergyReducedMotion = true,
            )
            if (abs(fullOut.pitchDeg) > 0.5f) {
                observedNonZero = true
            }
            assertEquals(fullOut.yawDeg * 0.5f, lowOut.yawDeg, 0.001f)
            assertEquals(fullOut.pitchDeg * 0.5f, lowOut.pitchDeg, 0.001f)
        }
        assertTrue("Expected non-zero grounding pitch motion", observedNonZero)

        // Default Low-Energy Mode stays on safe 2D calm fallback
        val defaultLowEnergy = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            isLowEnergyMode = true,
        )
        assertFalse(defaultLowEnergy.useFilament3d)
        assertFalse(defaultLowEnergy.lowEnergy3dPacing)

        // Explicit opt-in enables 15 FPS + halved motion 3D pacing while preserving RAM/Gemma gate
        val explicitLowEnergy3d = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            isLowEnergyMode = true,
            allowLowEnergy3d = true,
        )
        assertTrue(explicitLowEnergy3d.useFilament3d)
        assertTrue(explicitLowEnergy3d.lowEnergy3dPacing)

        val explicitBlockedByRam = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = MIN_MAIN_FILAMENT_RAM_MB - 1L,
            isLowEnergyMode = true,
            allowLowEnergy3d = true,
        )
        assertFalse(explicitBlockedByRam.useFilament3d)

        val explicitBlockedByGemma = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            isLowEnergyMode = true,
            pausedForMemoryBudget = true,
            allowLowEnergy3d = true,
        )
        assertFalse(explicitBlockedByGemma.useFilament3d)
    }
}
