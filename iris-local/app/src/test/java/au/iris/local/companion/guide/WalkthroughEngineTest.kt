package au.iris.local.companion.guide

import au.iris.local.companion.CompanionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkthroughEngineTest {

    @Test
    fun firstTourStepOrderAndCalmCopy() {
        val steps = WalkthroughCatalog.firstTourSteps()
        assertEquals(
            listOf(
                GuideTargetId.TALK,
                GuideTargetId.GROUNDING,
                GuideTargetId.THEMES,
                GuideTargetId.LOW_ENERGY,
                GuideTargetId.HELP,
            ),
            steps.map { it.targetId },
        )
        for (step in steps) {
            assertFalse("Calm copy should not use exclamation marks: ${step.caption}", step.caption.contains("!"))
            assertTrue(step.caption.isNotBlank())
        }
    }

    @Test
    fun advancesOnlyOnMatchingAppEvent() {
        var state = WalkthroughState().start()
        assertEquals("talk", state.currentStep?.id)

        // Wrong event does not advance
        state = state.onEvent(WalkthroughEvent.THEMES_OPENED)
        assertEquals("talk", state.currentStep?.id)

        // Matching events advance step by step in order
        state = state.onEvent(WalkthroughEvent.TALK_OPENED)
        assertEquals("grounding", state.currentStep?.id)

        state = state.onEvent(WalkthroughEvent.GROUNDING_STARTED)
        assertEquals("themes", state.currentStep?.id)

        state = state.onEvent(WalkthroughEvent.THEMES_OPENED)
        assertEquals("low_energy", state.currentStep?.id)

        state = state.onEvent(WalkthroughEvent.LOW_ENERGY_TOGGLED)
        assertEquals("help", state.currentStep?.id)

        state = state.onEvent(WalkthroughEvent.HELP_OPENED)
        assertEquals(WalkthroughStatus.COMPLETED, state.status)
        assertNull(state.currentStep)
    }

    @Test
    fun pauseAndResumeGateEventAdvancement() {
        val started = WalkthroughState().start()
        val paused = started.pause()
        assertTrue(paused.isPaused)
        assertEquals("talk", paused.currentStep?.id)

        // Matching event ignored while paused
        val stillPaused = paused.onEvent(WalkthroughEvent.TALK_OPENED)
        assertTrue(stillPaused.isPaused)
        assertEquals("talk", stillPaused.currentStep?.id)

        // Resume allows advancement on real event
        val resumed = stillPaused.resume()
        assertTrue(resumed.isActive)
        val advanced = resumed.onEvent(WalkthroughEvent.TALK_OPENED)
        assertEquals("grounding", advanced.currentStep?.id)
    }

    @Test
    fun skipAndRepeatBehavePredictably() {
        var state = WalkthroughState().start()
        val repeated = state.repeat()
        assertEquals("talk", repeated.currentStep?.id)
        assertEquals(1, repeated.repeatNonce)
        assertTrue(repeated.isActive)

        // Repeat from paused wakes back to active on same step
        val repeatedFromPaused = repeated.pause().repeat()
        assertTrue(repeatedFromPaused.isActive)
        assertEquals("talk", repeatedFromPaused.currentStep?.id)
        assertEquals(2, repeatedFromPaused.repeatNonce)

        // Skip advances without requiring the event
        state = repeatedFromPaused.skip()
        assertEquals("grounding", state.currentStep?.id)
    }

    @Test
    fun persistenceRoundTripNeverAutoStartsOnRestore() {
        val activeAtStep2 = WalkthroughState()
            .start()
            .onEvent(WalkthroughEvent.TALK_OPENED)
            .onEvent(WalkthroughEvent.GROUNDING_STARTED)

        val encoded = WalkthroughProgressCodec.encode(activeAtStep2.toProgress())
        val decoded = WalkthroughProgressCodec.decode(encoded)
        val restored = WalkthroughState.restore(progress = decoded)

        // Previously active walkthrough restores as PAUSED, never auto-running on launch
        assertEquals(WalkthroughStatus.PAUSED, restored.status)
        assertEquals(2, restored.currentIndex)
        assertEquals("themes", restored.currentStep?.id)
        assertTrue(restored.canResume)

        // Corrupt input restores cleanly to IDLE
        assertNull(WalkthroughProgressCodec.decode("not-valid"))
        assertEquals(WalkthroughStatus.IDLE, WalkthroughState.restore(progress = null).status)
    }

    @Test
    fun cancellationStopsTourCleanly() {
        val cancelled = WalkthroughState().start().cancel()
        assertEquals(WalkthroughStatus.CANCELLED, cancelled.status)
        assertNull(cancelled.currentStep)
        assertFalse(cancelled.isActive)

        val afterEvent = cancelled.onEvent(WalkthroughEvent.TALK_OPENED)
        assertEquals(WalkthroughStatus.CANCELLED, afterEvent.status)
    }

    @Test
    fun deduplicatesDuplicateStepIds() {
        val dupStep = WalkthroughCatalog.firstTourSteps().first()
        val secondStep = WalkthroughCatalog.firstTourSteps()[1]
        val state = WalkthroughState(steps = listOf(dupStep, dupStep, secondStep)).start()

        assertEquals(2, state.totalSteps)
        val next = state.onEvent(WalkthroughEvent.TALK_OPENED)
        assertEquals(secondStep.id, next.currentStep?.id)
        val done = next.onEvent(WalkthroughEvent.GROUNDING_STARTED)
        assertEquals(WalkthroughStatus.COMPLETED, done.status)
    }

    @Test
    fun talkingListeningAndComfortModesTakePriorityOverGuideGestures() {
        // Active guide + idle companion -> allows present_left
        assertEquals(
            GuidePresentDirection.LEFT,
            resolveGuideGestureDirection(
                walkthroughActive = true,
                companionVisible = true,
                companionState = CompanionState.IDLE,
                isSpeaking = false,
                isLowEnergyMode = false,
                isSafeMode = false,
                animationsEnabled = true,
                targetDirection = GuidePresentDirection.LEFT,
            ),
        )

        // Talking and listening always take priority
        assertEquals(
            "talk",
            resolveVikingClipName(
                state = CompanionState.TALKING,
                isSpeaking = true,
                guideDirection = GuidePresentDirection.LEFT,
                suppressGuideMotion = false,
            ),
        )
        assertEquals(
            "listen",
            resolveVikingClipName(
                state = CompanionState.LISTENING,
                isSpeaking = false,
                guideDirection = GuidePresentDirection.RIGHT,
                suppressGuideMotion = false,
            ),
        )
        assertEquals(
            "present_right",
            resolveVikingClipName(
                state = CompanionState.IDLE,
                isSpeaking = false,
                guideDirection = GuidePresentDirection.RIGHT,
                suppressGuideMotion = false,
            ),
        )

        // Low-Energy, Safe Mode, Animations Off, or hidden companion suppress guide motion
        assertEquals(
            GuidePresentDirection.NONE,
            resolveGuideGestureDirection(
                walkthroughActive = true,
                companionVisible = true,
                companionState = CompanionState.IDLE,
                isSpeaking = false,
                isLowEnergyMode = true,
                isSafeMode = false,
                animationsEnabled = true,
                targetDirection = GuidePresentDirection.LEFT,
            ),
        )
        assertEquals(
            GuidePresentDirection.NONE,
            resolveGuideGestureDirection(
                walkthroughActive = true,
                companionVisible = true,
                companionState = CompanionState.IDLE,
                isSpeaking = false,
                isLowEnergyMode = false,
                isSafeMode = true,
                animationsEnabled = true,
                targetDirection = GuidePresentDirection.RIGHT,
            ),
        )
        assertEquals(
            GuidePresentDirection.NONE,
            resolveGuideGestureDirection(
                walkthroughActive = true,
                companionVisible = false,
                companionState = CompanionState.IDLE,
                isSpeaking = false,
                isLowEnergyMode = false,
                isSafeMode = false,
                animationsEnabled = true,
                targetDirection = GuidePresentDirection.RIGHT,
            ),
        )
    }
}
