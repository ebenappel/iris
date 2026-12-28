package au.iris.local.companion.gaze

import au.iris.local.companion.CompanionState
import au.iris.local.companion.MoodReactionKind
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

enum class MicroGestureState(val displayName: String) {
    TRACKING("Tracking"),
    NOD("Nod"),
    SQUINT("Squint"),
    GROUNDING("Grounding"),
    SYMPATHETIC("Sympathetic"),
    HAPPY("Happy"),
    AMBIENT_DRIFT("Ambient Drift"),
}

data class MicroGestureOutput(
    val yawDeg: Float,
    val pitchDeg: Float,
    val blinkWeight: Float,
)

class VikingMicroGestureEngine(
    private val random: Random = Random(42L),
) {
    companion object {
        const val MAX_GAZE_YAW_DEG = 18f
        const val MAX_GAZE_PITCH_DEG = 12f
        const val AMBIENT_YAW_AMPLITUDE = 3.0f
        const val AMBIENT_PITCH_AMPLITUDE = 2.0f
        const val DOUBLE_TAP_WINDOW_SEC = 0.35f
        const val TAP_REACTION_DURATION_SEC = 0.35f
        const val MAX_MOOD_REACTION_DURATION_SEC = 1.9f
        const val GROUNDING_BREATH_PERIOD_SEC = 8.0f
        const val GROUNDING_BREATH_FREQUENCY_HZ = 0.125f
        const val GROUNDING_BREATH_PITCH_AMPLITUDE = 2.6f
        const val GROUNDING_BREATH_YAW_AMPLITUDE = 0.45f
        const val GROUNDING_BLINK_MIN_INTERVAL_SEC = 4.0f
        const val GROUNDING_BLINK_MAX_INTERVAL_SEC = 8.0f
        const val LOW_ENERGY_MOTION_SCALE = 0.5f
        const val SLEEPY_DROWSY_LIDS_BASELINE = 0.90f
    }

    private var currentYaw = 0f
    private var currentPitch = 0f
    private var targetYaw = 0f
    private var targetPitch = 0f

    private var isDragging = false
    private var lastTapTimeSec = -1f
    private var tapReactionActive = false
    private var tapReactionStartTimeSec = 0f
    private var isDoubleTap = false

    private var moodReactionKind: MoodReactionKind = MoodReactionKind.NONE
    private var moodReactionStartTimeSec = -1f
    private var moodReactionDurationSec = 0f

    private var wasGroundingActive = false
    private var groundingStartTimeSec = 0f

    @Volatile
    private var activeGestureState: MicroGestureState = MicroGestureState.AMBIENT_DRIFT

    val activeGestureName: String
        get() = activeGestureState.displayName

    // Blinking schedule
    private var nextBlinkTimeSec = 3.2f
    private var blinkStartTimeSec = -1f
    private var isDoubleBlinking = false

    // Saccade schedule
    private var nextSaccadeTimeSec = 4.5f
    private var saccadeTargetYaw = 0f
    private var saccadeTargetPitch = 0f

    fun onTouchDown(normalizedX: Float, normalizedY: Float, timeSec: Float) {
        isDragging = true
        activeGestureState = MicroGestureState.TRACKING
        updateTouchTarget(normalizedX, normalizedY)
    }

    fun onTouchMove(normalizedX: Float, normalizedY: Float) {
        if (isDragging) {
            updateTouchTarget(normalizedX, normalizedY)
        }
    }

    fun onTouchUp(timeSec: Float, isTap: Boolean = true) {
        isDragging = false
        targetYaw = 0f
        targetPitch = 0f

        if (!isTap) {
            tapReactionActive = false
            isDoubleTap = false
            lastTapTimeSec = -1f
            activeGestureState = MicroGestureState.AMBIENT_DRIFT
            return
        }

        // Detect tap vs double-tap reaction
        if (lastTapTimeSec >= 0f && (timeSec - lastTapTimeSec) < DOUBLE_TAP_WINDOW_SEC) {
            isDoubleTap = true
            tapReactionActive = true
            tapReactionStartTimeSec = timeSec
            lastTapTimeSec = -1f
            activeGestureState = MicroGestureState.SQUINT
        } else {
            isDoubleTap = false
            tapReactionActive = true
            tapReactionStartTimeSec = timeSec
            lastTapTimeSec = timeSec
            activeGestureState = MicroGestureState.NOD
        }
    }

    private fun updateTouchTarget(normalizedX: Float, normalizedY: Float) {
        targetYaw = (normalizedX * MAX_GAZE_YAW_DEG).coerceIn(-MAX_GAZE_YAW_DEG, MAX_GAZE_YAW_DEG)
        targetPitch = (normalizedY * MAX_GAZE_PITCH_DEG).coerceIn(-MAX_GAZE_PITCH_DEG, MAX_GAZE_PITCH_DEG)
    }

    /**
     * Triggers a brief, non-repeating mood micro-gesture (capped under 2 seconds).
     * Touch interactions and TALKING mouth sync always remain unaffected.
     */
    fun triggerMoodReaction(
        kind: MoodReactionKind,
        timeSec: Float,
        durationSec: Float,
    ) {
        if (kind == MoodReactionKind.NONE || !timeSec.isFinite() || !durationSec.isFinite() || durationSec <= 0f) {
            clearMoodReaction()
            return
        }
        moodReactionKind = kind
        moodReactionStartTimeSec = timeSec.coerceAtLeast(0f)
        moodReactionDurationSec = durationSec.coerceIn(0.2f, MAX_MOOD_REACTION_DURATION_SEC)
    }

    fun clearMoodReaction() {
        moodReactionKind = MoodReactionKind.NONE
        moodReactionStartTimeSec = -1f
        moodReactionDurationSec = 0f
    }

    fun update(
        elapsedSec: Float,
        deltaSec: Float,
        companionState: CompanionState,
        animationsEnabled: Boolean,
        isGroundingActive: Boolean = false,
        lowEnergyReducedMotion: Boolean = false,
    ): MicroGestureOutput {
        if (!animationsEnabled) {
            clearMoodReaction()
            wasGroundingActive = false
            activeGestureState = MicroGestureState.AMBIENT_DRIFT
            return MicroGestureOutput(0f, 0f, 0f)
        }

        if (isGroundingActive && !wasGroundingActive) {
            groundingStartTimeSec = elapsedSec
            saccadeTargetYaw = 0f
            saccadeTargetPitch = 0f
            clearMoodReaction()
            if (blinkStartTimeSec < 0f) {
                nextBlinkTimeSec = maxOf(nextBlinkTimeSec, elapsedSec + GROUNDING_BLINK_MIN_INTERVAL_SEC)
            }
        }
        wasGroundingActive = isGroundingActive

        // Resolve active mood reaction window (plays once, never loops; suppressed during Grounding)
        var moodActive = false
        var moodPhase = 0f
        if (!isGroundingActive && moodReactionKind != MoodReactionKind.NONE && moodReactionStartTimeSec >= 0f) {
            val moodElapsed = elapsedSec - moodReactionStartTimeSec
            if (moodElapsed in 0f..moodReactionDurationSec) {
                moodActive = true
                moodPhase = (moodElapsed / moodReactionDurationSec).coerceIn(0f, 1f)
            } else if (moodElapsed > moodReactionDurationSec) {
                clearMoodReaction()
            }
        }
        val sympatheticActive = moodActive && moodReactionKind == MoodReactionKind.SYMPATHETIC

        // 1. Ambient drift & saccades (or calm 4s-in / 4s-out breathing cadence during Grounding)
        var ambientYaw = 0f
        var ambientPitch = 0f

        if (!isDragging) {
            if (isGroundingActive) {
                val groundingElapsed = (elapsedSec - groundingStartTimeSec).coerceAtLeast(0f)
                val breathAngle = (2.0 * PI * GROUNDING_BREATH_FREQUENCY_HZ * groundingElapsed).toFloat()
                // Suppress rapid saccades during Grounding
                saccadeTargetYaw = 0f
                saccadeTargetPitch = 0f
                nextSaccadeTimeSec = maxOf(nextSaccadeTimeSec, elapsedSec + 3.5f)
                // Rhythmic 4s-in / 4s-out breathing pitch cycle (0.125 Hz) + gentle calm drift
                ambientPitch = -cos(breathAngle) * GROUNDING_BREATH_PITCH_AMPLITUDE
                ambientYaw = sin(breathAngle) * GROUNDING_BREATH_YAW_AMPLITUDE
            } else {
                val driftScale = when {
                    companionState == CompanionState.SLEEPY -> 0.35f
                    sympatheticActive -> 0.35f
                    else -> 1.0f
                }
                val baseSine = sin(elapsedSec * 0.8f * driftScale) * cos(elapsedSec * 0.35f)
                val pitchSine = sin(elapsedSec * 0.65f * driftScale + 1.2f)

                // Trigger micro-saccade
                if (elapsedSec >= nextSaccadeTimeSec) {
                    saccadeTargetYaw = (random.nextFloat() * 2f - 1f) * AMBIENT_YAW_AMPLITUDE
                    saccadeTargetPitch = (random.nextFloat() * 2f - 1f) * AMBIENT_PITCH_AMPLITUDE
                    nextSaccadeTimeSec = elapsedSec + 3.5f + random.nextFloat() * 3.5f
                }

                ambientYaw = (baseSine * (AMBIENT_YAW_AMPLITUDE * 0.6f) + saccadeTargetYaw * 0.4f)
                ambientPitch = (pitchSine * (AMBIENT_PITCH_AMPLITUDE * 0.6f) + saccadeTargetPitch * 0.4f)

                // State bias
                when (companionState) {
                    CompanionState.SLEEPY -> ambientPitch -= 3.5f
                    CompanionState.THINKING -> {
                        ambientPitch += 4.5f
                        ambientYaw += 5.5f
                    }
                    CompanionState.LISTENING -> ambientPitch += 2.0f
                    CompanionState.CELEBRATING -> ambientPitch += sin(elapsedSec * 4.5f) * 1.2f
                    else -> Unit
                }
            }
        }

        val effectiveTargetYaw = if (isDragging) targetYaw else ambientYaw
        val effectiveTargetPitch = if (isDragging) targetPitch else ambientPitch

        // 2. Critically damped spring smoothing (slower, gentler during sympathetic reaction or Grounding)
        val smoothTimeConst = if ((sympatheticActive || isGroundingActive) && !isDragging) 0.22f else 0.12f
        val smoothFactor = (1.0f - exp(-deltaSec / smoothTimeConst)).coerceIn(0.01f, 1.0f)
        currentYaw += (effectiveTargetYaw - currentYaw) * smoothFactor
        currentPitch += (effectiveTargetPitch - currentPitch) * smoothFactor

        // 3. Touch tap reaction (nod / squint)
        var reactionYaw = 0f
        var reactionPitch = 0f
        var reactionBlinkBoost = 0f
        if (tapReactionActive) {
            val reactionElapsed = elapsedSec - tapReactionStartTimeSec
            if (reactionElapsed in 0f..TAP_REACTION_DURATION_SEC) {
                if (isDoubleTap) {
                    // Cheerful squint + playful left-to-right head shimmy
                    reactionBlinkBoost = 0.38f
                    reactionPitch = -sin(reactionElapsed / TAP_REACTION_DURATION_SEC * PI.toFloat()) * 2.0f
                    reactionYaw = sin(reactionElapsed / TAP_REACTION_DURATION_SEC * 2f * PI.toFloat()) * 2.2f
                } else {
                    // Attentive nod
                    val phase = reactionElapsed / TAP_REACTION_DURATION_SEC
                    reactionPitch = sin(phase * PI.toFloat()) * 3.5f
                    if (phase in 0.3f..0.7f) {
                        reactionBlinkBoost = sin((phase - 0.3f) / 0.4f * PI.toFloat()) * 0.85f
                    }
                }
            } else if (reactionElapsed > TAP_REACTION_DURATION_SEC) {
                tapReactionActive = false
            }
        }

        // 3b. Gentle mood reaction micro-gesture (yields to direct touch/tap)
        var moodYaw = 0f
        var moodPitch = 0f
        var moodBlinkBoost = 0f
        if (moodActive && !isDragging && !tapReactionActive) {
            val envelope = sin(moodPhase * PI.toFloat())
            when (moodReactionKind) {
                MoodReactionKind.SYMPATHETIC -> {
                    // Slight attentive head dip/turn + warm softened eyelids (no bone overrides)
                    moodYaw = envelope * 4.2f
                    moodPitch = -envelope * 3.2f
                    moodBlinkBoost = envelope * 0.18f
                }
                MoodReactionKind.TASK_COMPLETE -> {
                    // Brief happy nod + gentle cheerful squint
                    moodPitch = sin(moodPhase * 2f * PI.toFloat()).coerceAtLeast(0f) * 2.8f
                    moodYaw = sin(moodPhase * 2f * PI.toFloat()) * 1.8f
                    moodBlinkBoost = envelope * 0.28f
                }
                MoodReactionKind.NONE -> Unit
            }
        }

        activeGestureState = when {
            isDragging -> MicroGestureState.TRACKING
            tapReactionActive && isDoubleTap -> MicroGestureState.SQUINT
            tapReactionActive -> MicroGestureState.NOD
            isGroundingActive -> MicroGestureState.GROUNDING
            moodActive && moodReactionKind == MoodReactionKind.SYMPATHETIC -> MicroGestureState.SYMPATHETIC
            moodActive && moodReactionKind == MoodReactionKind.TASK_COMPLETE -> MicroGestureState.HAPPY
            else -> MicroGestureState.AMBIENT_DRIFT
        }

        // 4. Organic stochastic blinking (calm 4–8s single-blink cadence during Grounding)
        if (blinkStartTimeSec < 0f && elapsedSec >= nextBlinkTimeSec) {
            blinkStartTimeSec = elapsedSec
            isDoubleBlinking = !isGroundingActive && random.nextFloat() < 0.18f
        }

        var blinkWeight = 0f
        if (blinkStartTimeSec >= 0f) {
            val blinkElapsed = elapsedSec - blinkStartTimeSec
            val singleBlinkDur = 0.22f
            if (!isDoubleBlinking) {
                if (blinkElapsed < singleBlinkDur) {
                    val p = blinkElapsed / singleBlinkDur
                    blinkWeight = 1f - abs(p * 2f - 1f)
                } else {
                    blinkStartTimeSec = -1f
                    nextBlinkTimeSec = nextBlinkTimestamp(elapsedSec, isGroundingActive)
                }
            } else {
                val totalDur = singleBlinkDur * 2.1f
                if (blinkElapsed < totalDur) {
                    val p1 = (blinkElapsed / singleBlinkDur).coerceIn(0f, 1f)
                    val w1 = if (blinkElapsed <= singleBlinkDur) 1f - abs(p1 * 2f - 1f) else 0f
                    val p2 = ((blinkElapsed - singleBlinkDur * 1.1f) / singleBlinkDur).coerceIn(0f, 1f)
                    val w2 = if (blinkElapsed > singleBlinkDur * 1.1f) 1f - abs(p2 * 2f - 1f) else 0f
                    blinkWeight = maxOf(w1, w2)
                } else {
                    blinkStartTimeSec = -1f
                    isDoubleBlinking = false
                    nextBlinkTimeSec = nextBlinkTimestamp(elapsedSec, isGroundingActive)
                }
            }
        }

        val drowsyLids = if (companionState == CompanionState.SLEEPY && !isGroundingActive) {
            SLEEPY_DROWSY_LIDS_BASELINE
        } else {
            0f
        }
        val motionScale = if (lowEnergyReducedMotion) LOW_ENERGY_MOTION_SCALE else 1.0f
        val finalYaw = ((currentYaw + reactionYaw + moodYaw) * motionScale).coerceIn(-MAX_GAZE_YAW_DEG, MAX_GAZE_YAW_DEG)
        val finalPitch = ((currentPitch + reactionPitch + moodPitch) * motionScale).coerceIn(-MAX_GAZE_PITCH_DEG, MAX_GAZE_PITCH_DEG)
        val finalBlink = maxOf(blinkWeight, reactionBlinkBoost, moodBlinkBoost, drowsyLids).coerceIn(0f, 1f)

        return MicroGestureOutput(
            yawDeg = finalYaw,
            pitchDeg = finalPitch,
            blinkWeight = finalBlink,
        )
    }

    private fun nextBlinkTimestamp(elapsedSec: Float, isGroundingActive: Boolean): Float {
        return if (isGroundingActive) {
            elapsedSec + GROUNDING_BLINK_MIN_INTERVAL_SEC +
                random.nextFloat() * (GROUNDING_BLINK_MAX_INTERVAL_SEC - GROUNDING_BLINK_MIN_INTERVAL_SEC)
        } else {
            elapsedSec + 2.5f + random.nextFloat() * 3.8f
        }
    }
}
