package au.iris.local.companion

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun vowelClassesMapToExpectedVisemes() {
        fun firstSyllablePeakMs(tl: MouthTimeline): Long {
            val w = tl.words[0]
            return w.startMs + (w.endMs - w.startMs) / (2L * w.syllables)
        }

        // Rounded vowels (o, u, w) -> ROUND
        for (word in listOf("go", "moon", "blue", "up", "wood", "wow", "we")) {
            assertEquals("Expected ROUND for '$word'", MouthVisemeClass.ROUND, SpeechMouthModel.visemeClassFor(word))
            val tl = SpeechMouthModel.buildTimeline(word, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
            val w = SpeechMouthModel.visemeTargetAt(tl, firstSyllablePeakMs(tl))
            assertTrue("Expected round > 0.3 for '$word'", w.round > 0.3f)
            assertEquals("Expected wide == 0 for '$word'", 0f, w.wide, 0f)
            assertEquals("Expected close == 0 for '$word'", 0f, w.close, 0f)
        }

        // Spread vowels (i, e, ee) -> WIDE
        for (word in listOf("hi", "sit", "yes", "see", "tree", "sweet", "hello")) {
            assertEquals("Expected WIDE for '$word'", MouthVisemeClass.WIDE, SpeechMouthModel.visemeClassFor(word))
            val tl = SpeechMouthModel.buildTimeline(word, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
            val w = SpeechMouthModel.visemeTargetAt(tl, firstSyllablePeakMs(tl))
            assertTrue("Expected wide > 0.3 for '$word'", w.wide > 0.3f)
            assertEquals("Expected round == 0 for '$word'", 0f, w.round, 0f)
            assertEquals("Expected close == 0 for '$word'", 0f, w.close, 0f)
        }

        // Open vowels (a) -> OPEN (jaw only)
        for (word in listOf("cat", "car", "father", "are", "mama")) {
            assertEquals("Expected OPEN for '$word'", MouthVisemeClass.OPEN, SpeechMouthModel.visemeClassFor(word))
            val tl = SpeechMouthModel.buildTimeline(word, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
            val w = SpeechMouthModel.visemeTargetAt(tl, firstSyllablePeakMs(tl))
            assertTrue("Expected jaw > 0.2 for '$word'", w.jaw > 0.2f)
            assertEquals("Expected round == 0 for '$word'", 0f, w.round, 0f)
            assertEquals("Expected wide == 0 for '$word'", 0f, w.wide, 0f)
            assertEquals("Expected close == 0 for '$word'", 0f, w.close, 0f)
        }
    }

    @Test
    fun pausesAndWordGapsRaiseCloseAndDropJaw() {
        val text = "Hello there, how are you.\nGood"
        val tl = SpeechMouthModel.buildTimeline(text, 1f, SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE)
        assertEquals(6, tl.words.size)

        // Inter-word gap between "Hello" and "there"
        val wordGapMs = tl.words[0].endMs + 10L
        val wordGap = SpeechMouthModel.visemeTargetAt(tl, wordGapMs)
        assertEquals(0f, wordGap.jaw, 0f)
        assertTrue("Expected close > 0 in word gap", wordGap.close >= SpeechMouthModel.WORD_GAP_CLOSE)

        // Comma pause between "there," and "how"
        val commaGapMs = tl.words[1].endMs + 80L
        val commaGap = SpeechMouthModel.visemeTargetAt(tl, commaGapMs)
        assertEquals(0f, commaGap.jaw, 0f)
        assertTrue("Expected higher close in comma pause", commaGap.close >= SpeechMouthModel.COMMA_PAUSE_CLOSE)

        // Full stop + line break pause between "you." and "Good"
        val lineGapMs = tl.words[4].endMs + 150L
        val lineGap = SpeechMouthModel.visemeTargetAt(tl, lineGapMs)
        assertEquals(0f, lineGap.jaw, 0f)
        assertTrue("Expected highest close in sentence/line pause", lineGap.close >= SpeechMouthModel.SENTENCE_PAUSE_CLOSE)
    }

    @Test
    fun roundAndWideNeverOverlapAboveThreshold() {
        val tl = SpeechMouthModel.buildTimeline(
            "moon see wood tree go bee who me",
            1f,
            SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE,
        )
        val smoother = SpeechVisemeSmoother()
        val buf = SpeechVisemeBuffer()
        var sawRound = false
        var sawWide = false
        var t = 0L
        while (t <= tl.totalMs + 200L) {
            SpeechMouthModel.sampleVisemeTargetInto(tl, t, buf)
            smoother.step(buf.jaw, buf.round, buf.wide, buf.close, 16f)
            assertFalse(
                "round (${smoother.round}) and wide (${smoother.wide}) overlapped above 0.3 at t=$t",
                smoother.round > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT &&
                    smoother.wide > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT,
            )
            if (smoother.round > 0.35f) sawRound = true
            if (smoother.wide > 0.35f) sawWide = true
            t += 16L
        }
        assertTrue("Expected smoothed round to activate", sawRound)
        assertTrue("Expected smoothed wide to activate", sawWide)
    }

    @Test
    fun visemeWeightsStayWithinClamps() {
        val smoother = SpeechVisemeSmoother()
        // Feed extreme and non-finite inputs
        for (i in 0..30) {
            smoother.step(targetJaw = 5f, targetRound = 5f, targetWide = 0f, targetClose = 5f, deltaMs = 20f)
            assertTrue(smoother.jaw in 0f..SpeechMouthModel.MAX_JAW)
            assertTrue(smoother.round in 0f..SpeechMouthModel.MAX_ROUND)
            assertTrue(smoother.wide in 0f..SpeechMouthModel.MAX_WIDE)
            assertTrue(smoother.close in 0f..SpeechMouthModel.MAX_CLOSE)
        }
        smoother.step(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -2f, 16f)
        assertTrue(smoother.jaw in 0f..SpeechMouthModel.MAX_JAW)
        assertTrue(smoother.round in 0f..SpeechMouthModel.MAX_ROUND)
        assertTrue(smoother.wide in 0f..SpeechMouthModel.MAX_WIDE)
        assertTrue(smoother.close in 0f..SpeechMouthModel.MAX_CLOSE)
    }

    @Test
    fun smoothingLimitsMaximumStepPerFrame() {
        val smoother = SpeechVisemeSmoother()
        val maxAllowedStepAt60Fps = 0.25f

        // Instantaneous jump from 0 -> max on all channels at 16ms frames
        var prev = smoother.snapshot()
        for (frame in 0 until 20) {
            smoother.step(
                targetJaw = SpeechMouthModel.MAX_JAW,
                targetRound = SpeechMouthModel.MAX_ROUND,
                targetWide = 0f,
                targetClose = SpeechMouthModel.MAX_CLOSE,
                deltaMs = 16f,
            )
            val cur = smoother.snapshot()
            assertTrue("Jaw jumped too fast: ${cur.jaw - prev.jaw}", abs(cur.jaw - prev.jaw) <= maxAllowedStepAt60Fps)
            assertTrue("Round jumped too fast: ${cur.round - prev.round}", abs(cur.round - prev.round) <= maxAllowedStepAt60Fps)
            assertTrue("Close jumped too fast: ${cur.close - prev.close}", abs(cur.close - prev.close) <= maxAllowedStepAt60Fps)
            prev = cur
        }
        val attackFirstStep = run {
            val s = SpeechVisemeSmoother()
            s.step(0f, 0f, 0f, 1f, 16f)
            s.close
        }

        // Instantaneous drop from max -> 0 on all channels at 16ms frames
        var releaseFirstStep = 0f
        for (frame in 0 until 20) {
            smoother.step(0f, 0f, 0f, 0f, 16f)
            val cur = smoother.snapshot()
            if (frame == 0) releaseFirstStep = prev.close - cur.close
            assertTrue("Jaw dropped too fast", abs(cur.jaw - prev.jaw) <= maxAllowedStepAt60Fps)
            assertTrue("Round dropped too fast", abs(cur.round - prev.round) <= maxAllowedStepAt60Fps)
            assertTrue("Close dropped too fast", abs(cur.close - prev.close) <= maxAllowedStepAt60Fps)
            prev = cur
        }
        assertTrue("Expected release ($releaseFirstStep) to be gentler than attack ($attackFirstStep)", releaseFirstStep < attackFirstStep)
    }

    @Test
    fun visemeWeightsResetOnStopAndClear() {
        SpeechMouthTracker.prepare("u-stop", "Moon tree cat", 1f)
        SpeechMouthTracker.onStart("u-stop", 1000L)
        val active = SpeechMouthTracker.visemeTarget(1100L)!!
        assertTrue(active.jaw > 0f || active.round > 0f)

        val smoother = SpeechVisemeSmoother()
        smoother.step(active.jaw, active.round, active.wide, active.close, 30f)
        assertTrue(smoother.jaw > 0f)

        SpeechMouthTracker.clear(1200L)
        assertFalse(SpeechMouthTracker.isActive())
        assertEquals(SpeechVisemeWeights.ZERO, SpeechMouthTracker.visemeTarget(1250L))
        assertNull(SpeechMouthTracker.visemeTarget(1200L + SpeechMouthTracker.TAIL_MS + 10L))

        smoother.reset()
        assertEquals(SpeechVisemeWeights.ZERO, smoother.snapshot())
    }

    @Test
    fun missingMorphsFallBackSilentlyToJawOnly() {
        // R1-style asset without mouthClose, mouthRound, mouthWide
        val legacyNames = listOf("jawOpen", "mouthSmile", "eyeBlinkLeft", "eyeBlinkRight", "browUp")
        val legacyIndices = resolveVikingMorphIndices(legacyNames)
        assertEquals(0, legacyIndices.jawOpen)
        assertEquals(2, legacyIndices.blinkLeft)
        assertEquals(3, legacyIndices.blinkRight)
        assertEquals(-1, legacyIndices.mouthClose)
        assertEquals(-1, legacyIndices.mouthRound)
        assertEquals(-1, legacyIndices.mouthWide)
        assertFalse(legacyIndices.hasExtendedMouthMorphs)

        val legacyWeights = FloatArray(legacyNames.size)
        writeVikingMorphWeights(
            indices = legacyIndices,
            weights = legacyWeights,
            blinkWeight = 0.7f,
            jawWeight = 0.4f,
            roundWeight = 0.6f,
            wideWeight = 0.5f,
            closeWeight = 0.8f,
        )
        assertEquals(0.4f, legacyWeights[0], 1e-6f)
        assertEquals(0f, legacyWeights[1], 1e-6f)
        assertEquals(0.7f, legacyWeights[2], 1e-6f)
        assertEquals(0.7f, legacyWeights[3], 1e-6f)
        assertEquals(0f, legacyWeights[4], 1e-6f)

        // Full M1 asset in shuffled order proves name-based resolution (not fixed indices)
        val shuffledM1 = listOf(
            "mouthWide",
            "browUp",
            "mouthRound",
            "eyeBlinkRight",
            "mouthClose",
            "jawOpen",
            "mouthSmile",
            "eyeBlinkLeft",
        )
        val m1Indices = resolveVikingMorphIndices(shuffledM1)
        assertTrue(m1Indices.hasExtendedMouthMorphs)
        val m1Weights = FloatArray(shuffledM1.size)
        writeVikingMorphWeights(
            indices = m1Indices,
            weights = m1Weights,
            blinkWeight = 0.9f,
            jawWeight = 0.35f,
            roundWeight = 0.55f,
            wideWeight = 0.25f,
            closeWeight = 0.75f,
        )
        assertEquals(0.25f, m1Weights[0], 1e-6f) // mouthWide
        assertEquals(0.55f, m1Weights[2], 1e-6f) // mouthRound
        assertEquals(0.9f, m1Weights[3], 1e-6f)  // eyeBlinkRight
        assertEquals(0.75f, m1Weights[4], 1e-6f) // mouthClose
        assertEquals(0.35f, m1Weights[5], 1e-6f) // jawOpen
        assertEquals(0.9f, m1Weights[7], 1e-6f)  // eyeBlinkLeft

        // Empty morph list never crashes
        val emptyIndices = resolveVikingMorphIndices(emptyList())
        assertFalse(emptyIndices.hasAnyBoundMorph)
        writeVikingMorphWeights(emptyIndices, FloatArray(0), 1f, 0.5f, 0.8f, 0.8f, 1f)
    }

    @Test
    fun visemeOutputIsDeterministicForSameInput() {
        fun runSequence(): List<SpeechVisemeWeights> {
            val tl = SpeechMouthModel.buildTimeline(
                "Hello there, moon and tree.\nHow are you",
                1f,
                SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE,
            )
            val smoother = SpeechVisemeSmoother()
            val buf = SpeechVisemeBuffer()
            val out = mutableListOf<SpeechVisemeWeights>()
            var t = 0L
            while (t <= tl.totalMs + 100L) {
                SpeechMouthModel.sampleVisemeTargetInto(tl, t, buf)
                smoother.step(buf.jaw, buf.round, buf.wide, buf.close, 16f)
                out.add(smoother.snapshot())
                t += 16L
            }
            return out
        }

        assertEquals(runSequence(), runSequence())
    }
}
