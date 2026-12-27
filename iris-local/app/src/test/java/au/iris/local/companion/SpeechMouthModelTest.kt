package au.iris.local.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SpeechMouthModelTest {

    private val sample = "Hello there. How are you"

    @Before
    fun reset() {
        SpeechMouthTracker.clear(0L)
    }

    @Test
    fun syllableEstimatesAreSensible() {
        assertEquals(2, SpeechMouthModel.estimateSyllables("hello"))
        assertEquals(1, SpeechMouthModel.estimateSyllables("here"))
        assertEquals(1, SpeechMouthModel.estimateSyllables("the"))
        assertEquals(2, SpeechMouthModel.estimateSyllables("table"))
        assertEquals(1, SpeechMouthModel.estimateSyllables("a"))
        assertEquals(4, SpeechMouthModel.estimateSyllables("2026"))
    }

    @Test
    fun timelineInsertsPausesAtPunctuation() {
        val tl = SpeechMouthModel.buildTimeline(sample, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
        assertEquals(5, tl.words.size)
        assertEquals(
            SpeechMouthModel.WORD_GAP_MS,
            tl.words[1].startMs - tl.words[0].endMs,
        )
        assertEquals(
            SpeechMouthModel.WORD_GAP_MS + SpeechMouthModel.SENTENCE_PAUSE_MS,
            tl.words[2].startMs - tl.words[1].endMs,
        )
    }

    @Test
    fun jawIsClosedInPausesAndAlwaysWithinLimits() {
        val tl = SpeechMouthModel.buildTimeline(sample, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
        val insidePause = tl.words[1].endMs + 100L
        assertEquals(0f, SpeechMouthModel.jawWeightAt(tl, insidePause), 0f)
        assertEquals(0f, SpeechMouthModel.jawWeightAt(tl, -50L), 0f)
        var peak = 0f
        var t = 0L
        while (t <= tl.totalMs + 200L) {
            val w = SpeechMouthModel.jawWeightAt(tl, t)
            assertTrue(w >= 0f && w <= SpeechMouthModel.OPEN_WIDE)
            if (w > peak) peak = w
            t += 10L
        }
        assertTrue(peak > 0.2f)
    }

    @Test
    fun trackerResyncsWhenTheEngineReportsAWordStart() {
        SpeechMouthTracker.prepare("u1", sample, 1f)
        assertEquals(0f, SpeechMouthTracker.jawWeight(100L)!!, 0f)
        SpeechMouthTracker.onStart("u1", 1000L)
        SpeechMouthTracker.onRange("u1", 13, 3000L)
        val weight = SpeechMouthTracker.jawWeight(3100L)!!
        assertTrue(weight > 0.2f)
    }

    @Test
    fun trackerIgnoresEventsFromAnOlderUtterance() {
        SpeechMouthTracker.prepare("a", sample, 1f)
        SpeechMouthTracker.prepare("b", sample, 1f)
        SpeechMouthTracker.onStart("a", 10L)
        assertEquals(0f, SpeechMouthTracker.jawWeight(20L)!!, 0f)
        SpeechMouthTracker.onDone("a", 30L)
        assertTrue(SpeechMouthTracker.isActive())
    }

    @Test
    fun mouthStaysClosedBrieflyAfterSpeechThenHandsBackToTheDemoCurve() {
        SpeechMouthTracker.prepare("a", "Hello there", 1f)
        SpeechMouthTracker.onStart("a", 0L)
        SpeechMouthTracker.onDone("a", 2000L)
        assertEquals(0f, SpeechMouthTracker.jawWeight(2100L)!!, 0f)
        assertNull(SpeechMouthTracker.jawWeight(2000L + SpeechMouthTracker.TAIL_MS + 10L))
    }

    @Test
    fun shortUtterancesDoNotChangeTheLearnedSpeed() {
        val tl = SpeechMouthModel.buildTimeline("Hello there", 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
        assertNull(SpeechMouthModel.observedMsPerSyllable(tl, 1200L))
    }
}
