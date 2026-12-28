package au.iris.local.companion

import au.iris.local.companion.gaze.VikingMicroGestureEngine
import au.iris.local.ui.IrisUiState
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodReactionPolicyTest {

    private val fullComfort = MoodReactionComfortGate(
        companionVisible = true,
        companionSilenced = false,
        animationsEnabled = true,
        isLowEnergyMode = false,
        is3dActive = true,
    )

    @Test
    fun sympatheticReplyTriggersBriefSympatheticReaction() {
        val samples = listOf(
            "I'm sorry you are carrying so much right now. Take a slow breath.",
            "That sounds really hard. One step at a time.",
            "You're not alone — be gentle with yourself today.",
            "It's okay to rest when things feel heavy. No rush.",
        )

        for (reply in samples) {
            val decision = MoodReactionPolicy.evaluate(
                replyText = reply,
                comfort = fullComfort,
                nowMs = 10_000L,
            )
            assertTrue("Expected sympathetic reaction for: $reply", decision.hasReaction)
            assertEquals(MoodReactionKind.SYMPATHETIC, decision.kind)
            assertFalse("Sympathetic reply should not trigger celebrate clip", decision.triggerCelebrateState)
            assertTrue(
                "Reaction must be brief (< 2000ms), got ${decision.durationMs}",
                decision.durationMs in 1L until 2_000L,
            )
        }
    }

    @Test
    fun taskCompleteEventsTriggerBriefCelebrateReaction() {
        val events = listOf(
            CompanionTaskEvent.REMINDER_SAVED,
            CompanionTaskEvent.REMINDER_COMPLETED,
            CompanionTaskEvent.ROUTINE_COMPLETED,
        )

        for (event in events) {
            val decision = MoodReactionPolicy.evaluate(
                taskEvent = event,
                comfort = fullComfort,
                nowMs = 10_000L,
            )
            assertTrue("Expected reaction for $event", decision.hasReaction)
            assertEquals(MoodReactionKind.TASK_COMPLETE, decision.kind)
            assertTrue("Task complete should trigger celebrate state", decision.triggerCelebrateState)
            assertTrue(
                "Task complete reaction must be brief (< 2000ms), got ${decision.durationMs}",
                decision.durationMs in 1L until 2_000L,
            )
        }
    }

    @Test
    fun neutralRepliesTriggerNoReaction() {
        val neutralSamples = listOf(
            null,
            "",
            "   ",
            "Okay.",
            "Canberra is the capital of Australia.",
            "Here is a three-point summary of your notes.",
            "Your next appointment is on Tuesday at 2:00 pm.",
            "I have listed the ingredients for your dinner.",
        )

        for (reply in neutralSamples) {
            val decision = MoodReactionPolicy.evaluate(
                replyText = reply,
                comfort = fullComfort,
                nowMs = 10_000L,
            )
            assertFalse("Expected no reaction for neutral reply: $reply", decision.hasReaction)
            assertEquals(MoodReactionKind.NONE, decision.kind)
            assertEquals(0L, decision.durationMs)
            assertFalse(decision.triggerCelebrateState)
        }
    }

    @Test
    fun ambiguousOrTechnicalRepliesTriggerNoReaction() {
        val ambiguousSamples = listOf(
            "Sorry, I didn't catch that. Could you please clarify?",
            "Sorry, what did you mean by that?",
            "I'm sorry you hit an error — the request failed, please retry.",
            "That sounds hard, could not save your note due to timeout.",
            "I'm sorry you had a tough morning, congratulations and well done!",
            "Take a breath and hooray, all done!",
        )

        for (reply in ambiguousSamples) {
            val decision = MoodReactionPolicy.evaluate(
                replyText = reply,
                comfort = fullComfort,
                nowMs = 10_000L,
            )
            assertFalse("Expected no reaction for ambiguous reply: $reply", decision.hasReaction)
            assertEquals(MoodReactionKind.NONE, decision.kind)
        }
    }

    @Test
    fun cooldownBlocksBackToBackReactionsAndAllowsAfterExpiry() {
        val first = MoodReactionPolicy.evaluate(
            replyText = "That sounds really hard. Take a slow breath.",
            comfort = fullComfort,
            nowMs = 10_000L,
            lastReactionAtMs = Long.MIN_VALUE,
        )
        assertEquals(MoodReactionKind.SYMPATHETIC, first.kind)

        // Immediately back-to-back (0ms later) -> blocked
        val immediate = MoodReactionPolicy.evaluate(
            taskEvent = CompanionTaskEvent.ROUTINE_COMPLETED,
            comfort = fullComfort,
            nowMs = 10_000L,
            lastReactionAtMs = 10_000L,
        )
        assertEquals(MoodReactionKind.NONE, immediate.kind)

        // Just before cooldown expiry -> blocked
        val justBefore = MoodReactionPolicy.evaluate(
            replyText = "You are not alone — one step at a time.",
            comfort = fullComfort,
            nowMs = 10_000L + MoodReactionPolicy.DEFAULT_COOLDOWN_MS - 1L,
            lastReactionAtMs = 10_000L,
        )
        assertEquals(MoodReactionKind.NONE, justBefore.kind)

        // Clock anomaly (nowMs < lastReactionAtMs) -> blocked
        val clockBehind = MoodReactionPolicy.evaluate(
            taskEvent = CompanionTaskEvent.REMINDER_SAVED,
            comfort = fullComfort,
            nowMs = 9_500L,
            lastReactionAtMs = 10_000L,
        )
        assertEquals(MoodReactionKind.NONE, clockBehind.kind)

        // Exactly at cooldown expiry -> allowed
        val afterCooldown = MoodReactionPolicy.evaluate(
            taskEvent = CompanionTaskEvent.REMINDER_SAVED,
            comfort = fullComfort,
            nowMs = 10_000L + MoodReactionPolicy.DEFAULT_COOLDOWN_MS,
            lastReactionAtMs = 10_000L,
        )
        assertEquals(MoodReactionKind.TASK_COMPLETE, afterCooldown.kind)
    }

    @Test
    fun comfortSettingsGateSuppressesAllReactions() {
        val blockedGates = listOf(
            "hidden" to fullComfort.copy(companionVisible = false),
            "silenced" to fullComfort.copy(companionSilenced = true),
            "animation off" to fullComfort.copy(animationsEnabled = false),
            "low-energy on" to fullComfort.copy(isLowEnergyMode = true),
            "2D fallback active" to fullComfort.copy(is3dActive = false),
        )

        for ((label, gate) in blockedGates) {
            val sympathetic = MoodReactionPolicy.evaluate(
                replyText = "That sounds really hard. Take a breath.",
                comfort = gate,
                nowMs = 10_000L,
            )
            assertEquals("Expected $label to block sympathetic reaction", MoodReactionKind.NONE, sympathetic.kind)

            val taskDone = MoodReactionPolicy.evaluate(
                taskEvent = CompanionTaskEvent.ROUTINE_COMPLETED,
                comfort = gate,
                nowMs = 20_000L,
            )
            assertEquals("Expected $label to block task-complete reaction", MoodReactionKind.NONE, taskDone.kind)
        }
    }

    @Test
    fun sympatheticMicroGestureShowsGentleTiltAndSettlesUnderTwoSeconds() {
        val baseline = VikingMicroGestureEngine(Random(42L))
        val reacting = VikingMicroGestureEngine(Random(42L))
        val dt = 0.05f
        var elapsedSec = 0f

        reacting.triggerMoodReaction(
            kind = MoodReactionKind.SYMPATHETIC,
            timeSec = 0.10f,
            durationSec = MoodReactionPolicy.SYMPATHETIC_DURATION_MS / 1000f,
        )

        var sawSympatheticName = false
        var maxYawShift = 0f
        var maxPitchDip = 0f

        repeat(60) {
            elapsedSec += dt
            val baseOut = baseline.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)
            val reactOut = reacting.update(elapsedSec, dt, CompanionState.IDLE, animationsEnabled = true)

            if (elapsedSec in 0.15f..1.80f) {
                if (reacting.activeGestureName == "Sympathetic") {
                    sawSympatheticName = true
                }
                val yawShift = reactOut.yawDeg - baseOut.yawDeg
                val pitchDelta = reactOut.pitchDeg - baseOut.pitchDeg
                if (yawShift > maxYawShift) maxYawShift = yawShift
                if (pitchDelta < maxPitchDip) maxPitchDip = pitchDelta
            }
        }

        assertTrue("Expected activeGestureName to enter Sympathetic", sawSympatheticName)
        assertTrue("Expected gentle yaw tilt >= 3.0 deg, got $maxYawShift", maxYawShift >= 3.0f)
        assertTrue("Expected gentle downward pitch dip <= -2.0 deg, got $maxPitchDip", maxPitchDip <= -2.0f)
        assertEquals("Ambient Drift", reacting.activeGestureName)
    }

    @Test
    fun taskCompleteMicroGesturePlaysOnceAndRespectsAnimationsOff() {
        val engine = VikingMicroGestureEngine(Random(42L))
        engine.triggerMoodReaction(
            kind = MoodReactionKind.TASK_COMPLETE,
            timeSec = 0.10f,
            durationSec = MoodReactionPolicy.TASK_COMPLETE_DURATION_MS / 1000f,
        )

        val mid = engine.update(0.50f, 0.05f, CompanionState.CELEBRATING, animationsEnabled = true)
        assertEquals("Happy", engine.activeGestureName)
        assertTrue("Expected clamped yaw", mid.yawDeg in -18f..18f)
        assertTrue("Expected clamped pitch", mid.pitchDeg in -12f..12f)

        // Past 2 seconds: must have finished and returned to Ambient Drift (never loops)
        engine.update(2.10f, 0.05f, CompanionState.IDLE, animationsEnabled = true)
        assertEquals("Ambient Drift", engine.activeGestureName)

        // Animations off clears reaction and returns strictly zero
        engine.triggerMoodReaction(MoodReactionKind.SYMPATHETIC, timeSec = 2.20f, durationSec = 1.5f)
        val disabled = engine.update(2.50f, 0.05f, CompanionState.IDLE, animationsEnabled = false)
        assertEquals(0f, disabled.yawDeg, 0f)
        assertEquals(0f, disabled.pitchDeg, 0f)
        assertEquals(0f, disabled.blinkWeight, 0f)
        assertEquals("Ambient Drift", engine.activeGestureName)
    }

    @Test
    fun talkingStateTakesPrecedenceOverCelebrationToPreserveMouthSync() {
        val speakingAndCelebrating = IrisUiState(
            isSpeaking = true,
            companionCelebrating = true,
        )
        assertEquals(CompanionState.TALKING, speakingAndCelebrating.companionState)

        val notSpeakingCelebrating = IrisUiState(
            isSpeaking = false,
            companionCelebrating = true,
        )
        assertEquals(CompanionState.CELEBRATING, notSpeakingCelebrating.companionState)
    }
}
