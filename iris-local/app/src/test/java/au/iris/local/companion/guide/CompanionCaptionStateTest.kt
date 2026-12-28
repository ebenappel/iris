package au.iris.local.companion.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionCaptionStateTest {

    @Test
    fun splitsMultipleSentencesWithAccurateOffsets() {
        val text = "First sentence here. Second one? Third line\nFourth without dot"
        val sentences = CompanionCaptionSplitter.splitSentences(text)

        assertEquals(4, sentences.size)
        assertEquals("First sentence here.", sentences[0].text)
        assertEquals("Second one?", sentences[1].text)
        assertEquals("Third line", sentences[2].text)
        assertEquals("Fourth without dot", sentences[3].text)

        for (sentence in sentences) {
            assertEquals(sentence.text, text.substring(sentence.charStart, sentence.charEnd))
        }
    }

    @Test
    fun blankTextSplitsToEmptyList() {
        assertTrue(CompanionCaptionSplitter.splitSentences("   \n\t  ").isEmpty())
    }

    @Test
    fun advancesSentencesWithSpeechEventsAndClearsOnDone() {
        val text = "Hello there. Take a quiet breath. Ready when you are."
        val prepared = CompanionCaptionState().onSpeechPrepared("utt-1", text)
        assertFalse(prepared.isSpeaking)
        assertNull(prepared.currentSpokenSentence)

        val started = prepared.onSpeechStart("utt-1")
        assertTrue(started.isSpeaking)
        assertTrue(started.isVisible)
        assertEquals("Hello there.", started.displayText)

        val secondOffset = text.indexOf("Take")
        val onSecond = started.onSpeechRange("utt-1", secondOffset)
        assertEquals("Take a quiet breath.", onSecond.displayText)

        val thirdOffset = text.indexOf("Ready")
        val onThird = onSecond.onSpeechRange("utt-1", thirdOffset)
        assertEquals("Ready when you are.", onThird.displayText)

        val done = onThird.onSpeechDone("utt-1")
        assertFalse(done.isSpeaking)
        assertNull(done.displayText)
        assertFalse(done.isVisible)
        assertTrue(done.sentences.isEmpty())
    }

    @Test
    fun clearsOnStopOrErrorLeavingNoStaleText() {
        val speaking = CompanionCaptionState()
            .onSpeechPrepared("utt-2", "First sentence. Second sentence.")
            .onSpeechStart("utt-2")
        assertTrue(speaking.isVisible)

        val cleared = speaking.onSpeechStoppedOrError()
        assertFalse(cleared.isSpeaking)
        assertNull(cleared.utteranceId)
        assertNull(cleared.currentSpokenSentence)
        assertNull(cleared.displayText)
        assertFalse(cleared.isVisible)
        assertTrue(cleared.sentences.isEmpty())
    }

    @Test
    fun ignoresMismatchedUtteranceEvents() {
        val state = CompanionCaptionState()
            .onSpeechPrepared("utt-a", "Sentence A. Sentence B.")
            .onSpeechStart("utt-a")

        val afterWrongDone = state.onSpeechDone("utt-other")
        assertTrue(afterWrongDone.isSpeaking)
        assertEquals("Sentence A.", afterWrongDone.displayText)

        val afterWrongRange = state.onSpeechRange("utt-other", 15)
        assertEquals("Sentence A.", afterWrongRange.displayText)
    }

    @Test
    fun dismissAndEnableToggleVisibilityCleanly() {
        val active = CompanionCaptionState()
            .onSpeechPrepared("utt-3", "Calm spoken sentence.")
            .onSpeechStart("utt-3")

        val dismissed = active.dismiss()
        assertTrue(dismissed.dismissed)
        assertFalse(dismissed.isVisible)
        assertTrue(dismissed.hasCaptionContent)

        val reEnabled = dismissed.enable()
        assertFalse(reEnabled.dismissed)
        assertTrue(reEnabled.isVisible)
        assertEquals("Calm spoken sentence.", reEnabled.displayText)
    }

    @Test
    fun guidedCaptionRemainsAvailableWhenSilentOrNotSpeaking() {
        val guided = CompanionCaptionState().withGuidedCaption("Tap Grounding for a quiet pause.")
        assertFalse(guided.isSpeaking)
        assertTrue(guided.isVisible)
        assertEquals("Tap Grounding for a quiet pause.", guided.displayText)

        val clearedGuide = guided.withGuidedCaption(null)
        assertFalse(clearedGuide.isVisible)
        assertNull(clearedGuide.displayText)
    }
}
