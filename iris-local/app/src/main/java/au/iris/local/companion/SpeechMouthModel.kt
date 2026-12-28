package au.iris.local.companion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Broad vowel-driven viseme class used to shape the Viking mouth morphs. */
enum class MouthVisemeClass {
    OPEN,
    ROUND,
    WIDE,
}

/** Per-frame viseme weight set for jawOpen, mouthRound, mouthWide, and mouthClose. */
data class SpeechVisemeWeights(
    val jaw: Float = 0f,
    val round: Float = 0f,
    val wide: Float = 0f,
    val close: Float = 0f,
) {
    companion object {
        val ZERO = SpeechVisemeWeights(0f, 0f, 0f, 0f)
    }
}

/** Mutable reusable buffer so doFrame can sample visemes without per-frame allocation. */
class SpeechVisemeBuffer(
    var jaw: Float = 0f,
    var round: Float = 0f,
    var wide: Float = 0f,
    var close: Float = 0f,
) {
    fun set(jaw: Float, round: Float, wide: Float, close: Float) {
        this.jaw = jaw
        this.round = round
        this.wide = wide
        this.close = close
    }

    fun zero() {
        jaw = 0f
        round = 0f
        wide = 0f
        close = 0f
    }

    fun snapshot(): SpeechVisemeWeights = SpeechVisemeWeights(jaw, round, wide, close)
}

/**
 * Pure-Kotlin name-resolved morph indices for a Filament mesh.
 * Missing morphs are stored as -1 and skipped silently on write.
 */
data class VikingMorphIndices(
    val blinkLeft: Int = -1,
    val blinkRight: Int = -1,
    val jawOpen: Int = -1,
    val mouthClose: Int = -1,
    val mouthRound: Int = -1,
    val mouthWide: Int = -1,
) {
    val hasAnyBoundMorph: Boolean
        get() = blinkLeft >= 0 || blinkRight >= 0 || jawOpen >= 0 ||
            mouthClose >= 0 || mouthRound >= 0 || mouthWide >= 0

    val hasExtendedMouthMorphs: Boolean
        get() = mouthClose >= 0 || mouthRound >= 0 || mouthWide >= 0
}

fun resolveVikingMorphIndices(targetNames: List<String>): VikingMorphIndices = VikingMorphIndices(
    blinkLeft = targetNames.indexOfFirst { it == "eyeBlinkLeft" },
    blinkRight = targetNames.indexOfFirst { it == "eyeBlinkRight" },
    jawOpen = targetNames.indexOfFirst { it == "jawOpen" },
    mouthClose = targetNames.indexOfFirst { it == "mouthClose" },
    mouthRound = targetNames.indexOfFirst { it == "mouthRound" },
    mouthWide = targetNames.indexOfFirst { it == "mouthWide" },
)

/**
 * Writes morph weights into a reused FloatArray using name-resolved indices.
 * Any missing morph (-1) or out-of-bounds index is ignored silently.
 */
fun writeVikingMorphWeights(
    indices: VikingMorphIndices,
    weights: FloatArray,
    blinkWeight: Float,
    jawWeight: Float,
    roundWeight: Float,
    wideWeight: Float,
    closeWeight: Float,
) {
    val count = weights.size
    if (indices.blinkLeft in 0 until count) weights[indices.blinkLeft] = blinkWeight
    if (indices.blinkRight in 0 until count) weights[indices.blinkRight] = blinkWeight
    if (indices.jawOpen in 0 until count) weights[indices.jawOpen] = jawWeight
    if (indices.mouthRound in 0 until count) weights[indices.mouthRound] = roundWeight
    if (indices.mouthWide in 0 until count) weights[indices.mouthWide] = wideWeight
    if (indices.mouthClose in 0 until count) weights[indices.mouthClose] = closeWeight
}

/** One spoken word with its predicted timing inside an utterance. */
data class MouthWord(
    val charStart: Int,
    val charEnd: Int,
    val startMs: Long,
    val endMs: Long,
    val syllables: Int,
    val openness: Float,
    val visemeClass: MouthVisemeClass = MouthVisemeClass.OPEN,
)

data class MouthTimeline(
    val words: List<MouthWord>,
    val totalMs: Long,
    val totalSyllables: Int,
    val nonSpeechMs: Long,
    val speechRate: Float,
)

/**
 * Text-driven mouth model. It predicts when each word and syllable is spoken from the text alone,
 * so no microphone permission or audio capture is needed. Real timing from the TTS engine
 * (word start events) is used to correct the prediction as the utterance plays.
 */
object SpeechMouthModel {
    const val DEFAULT_MS_PER_SYLLABLE = 230f
    const val MIN_MS_PER_SYLLABLE = 120f
    const val MAX_MS_PER_SYLLABLE = 420f
    const val WORD_GAP_MS = 30L
    const val COMMA_PAUSE_MS = 160L
    const val SENTENCE_PAUSE_MS = 320L
    const val LINE_PAUSE_MS = 380L
    const val EDGE_RAMP_MS = 40f
    const val SYLLABLE_FLOOR = 0.25f
    const val OPEN_WIDE = 0.50f
    const val OPEN_MID = 0.40f
    const val OPEN_NARROW = 0.32f
    const val MAX_JAW = OPEN_WIDE
    const val MAX_ROUND = 0.80f
    const val MAX_WIDE = 0.80f
    const val MAX_CLOSE = 1.00f
    const val ROUND_WIDE_OVERLAP_LIMIT = 0.30f
    const val VISEME_ATTACK_MS = 60f
    const val VISEME_RELEASE_MS = 90f
    const val ROUND_PEAK = 0.72f
    const val WIDE_PEAK = 0.68f
    const val WORD_GAP_CLOSE = 0.45f
    const val COMMA_PAUSE_CLOSE = 0.75f
    const val SENTENCE_PAUSE_CLOSE = 0.90f

    private val WORD_REGEX = Regex("[\\p{L}\\p{N}'’-]+")
    private val VOWEL_GROUP_REGEX = Regex("[aeiouy]+")
    private val VISEME_CUE_REGEX = Regex("[aeiouw]+")

    fun estimateSyllables(word: String): Int {
        val lower = word.lowercase()
        val letters = lower.filter { it.isLetter() }
        if (letters.isEmpty()) {
            return max(1, lower.count { it.isDigit() })
        }
        var count = VOWEL_GROUP_REGEX.findAll(letters).count()
        if (count > 1 && letters.endsWith("e") && !letters.endsWith("le")) count -= 1
        return max(1, count)
    }

    fun opennessFor(word: String): Float {
        val first = VOWEL_GROUP_REGEX.find(word.lowercase())?.value?.firstOrNull() ?: return OPEN_MID
        return when (first) {
            'a', 'o' -> OPEN_WIDE
            'e', 'u' -> OPEN_MID
            else -> OPEN_NARROW
        }
    }

    /**
     * Classifies a word's primary vowel cue into a mouth viseme:
     * - Rounded (o, u, w) -> ROUND
     * - Spread (i, e, ee) -> WIDE
     * - Open (a, or fallback) -> OPEN (jaw only)
     */
    fun visemeClassFor(word: String): MouthVisemeClass {
        val lower = word.lowercase()
        val cue = VISEME_CUE_REGEX.find(lower)?.value ?: return MouthVisemeClass.OPEN
        if (cue.contains("ee")) return MouthVisemeClass.WIDE
        return when (cue.first()) {
            'o', 'u', 'w' -> MouthVisemeClass.ROUND
            'i', 'e' -> MouthVisemeClass.WIDE
            else -> MouthVisemeClass.OPEN
        }
    }

    private fun pauseAfter(separator: String): Long = when {
        separator.contains('\n') -> LINE_PAUSE_MS
        separator.any { it == '.' || it == '!' || it == '?' } -> SENTENCE_PAUSE_MS
        separator.any { it == ',' || it == ';' || it == ':' || it == '—' || it == '–' } -> COMMA_PAUSE_MS
        else -> 0L
    }

    fun buildTimeline(text: String, speechRate: Float, msPerSyllable: Float): MouthTimeline {
        val rate = if (speechRate.isFinite() && speechRate > 0.1f) speechRate else 1f
        val msPer = msPerSyllable.coerceIn(MIN_MS_PER_SYLLABLE, MAX_MS_PER_SYLLABLE)
        val matches = WORD_REGEX.findAll(text).toList()
        val words = ArrayList<MouthWord>(matches.size)
        var t = 0L
        var syllableTotal = 0
        var nonSpeech = 0L
        for ((i, m) in matches.withIndex()) {
            val syl = estimateSyllables(m.value)
            val dur = (syl * msPer / rate).toLong().coerceAtLeast(60L)
            words.add(
                MouthWord(
                    m.range.first,
                    m.range.last + 1,
                    t,
                    t + dur,
                    syl,
                    opennessFor(m.value),
                    visemeClassFor(m.value),
                ),
            )
            syllableTotal += syl
            t += dur
            if (i < matches.size - 1) {
                val separator = text.substring(m.range.last + 1, matches[i + 1].range.first)
                val gap = WORD_GAP_MS + pauseAfter(separator)
                nonSpeech += gap
                t += gap
            }
        }
        return MouthTimeline(words, t, syllableTotal, nonSpeech, rate)
    }

    /** Jaw opening (0 to 0.5) at tMs after the utterance started. Closed in pauses and before and after speech. */
    fun jawWeightAt(timeline: MouthTimeline, tMs: Long): Float {
        val words = timeline.words
        if (words.isEmpty() || tMs < 0L) return 0f
        var lo = 0
        var hi = words.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val w = words[mid]
            if (tMs < w.startMs) {
                hi = mid - 1
            } else if (tMs >= w.endMs) {
                lo = mid + 1
            } else {
                found = mid
                break
            }
        }
        if (found < 0) return 0f
        val w = words[found]
        val len = (w.endMs - w.startMs).toFloat()
        val pos = (tMs - w.startMs).toFloat()
        val syllablePos = pos / len * w.syllables
        val phase = syllablePos % 1f
        val pulse = 0.5f - 0.5f * cos(2.0 * PI * phase).toFloat()
        val syllableIndex = min(w.syllables - 1, syllablePos.toInt())
        val syllableScale = if (syllableIndex == 0) 1f else 0.85f
        val edge = min(1f, min(pos, len - pos) / EDGE_RAMP_MS)
        val weight = w.openness * syllableScale * (SYLLABLE_FLOOR + (1f - SYLLABLE_FLOOR) * pulse) * edge
        return weight.coerceIn(0f, OPEN_WIDE)
    }

    /**
     * Unsmoothed target viseme weights at tMs after the utterance started, written into [out]
     * without allocating. In pauses and gaps between words, jaw drops to 0 and close rises.
     */
    fun sampleVisemeTargetInto(timeline: MouthTimeline, tMs: Long, out: SpeechVisemeBuffer) {
        val words = timeline.words
        if (words.isEmpty() || tMs < 0L) {
            out.zero()
            return
        }
        var lo = 0
        var hi = words.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val w = words[mid]
            if (tMs < w.startMs) {
                hi = mid - 1
            } else if (tMs >= w.endMs) {
                lo = mid + 1
            } else {
                found = mid
                break
            }
        }
        if (found < 0) {
            val afterIdx = lo
            if (afterIdx in 1 until words.size) {
                val gapMs = words[afterIdx].startMs - words[afterIdx - 1].endMs
                val close = when {
                    gapMs >= WORD_GAP_MS + SENTENCE_PAUSE_MS -> SENTENCE_PAUSE_CLOSE
                    gapMs >= WORD_GAP_MS + COMMA_PAUSE_MS -> COMMA_PAUSE_CLOSE
                    else -> WORD_GAP_CLOSE
                }.coerceIn(0f, MAX_CLOSE)
                out.set(jaw = 0f, round = 0f, wide = 0f, close = close)
            } else {
                out.zero()
            }
            return
        }

        val w = words[found]
        val len = (w.endMs - w.startMs).toFloat()
        val pos = (tMs - w.startMs).toFloat()
        val syllablePos = pos / len * w.syllables
        val phase = syllablePos % 1f
        val pulse = 0.5f - 0.5f * cos(2.0 * PI * phase).toFloat()
        val syllableIndex = min(w.syllables - 1, syllablePos.toInt())
        val syllableScale = if (syllableIndex == 0) 1f else 0.85f
        val edge = min(1f, min(pos, len - pos) / EDGE_RAMP_MS)
        val envelope = syllableScale * (SYLLABLE_FLOOR + (1f - SYLLABLE_FLOOR) * pulse) * edge
        val jaw = (w.openness * envelope).coerceIn(0f, MAX_JAW)
        val round = if (w.visemeClass == MouthVisemeClass.ROUND) {
            (ROUND_PEAK * envelope).coerceIn(0f, MAX_ROUND)
        } else {
            0f
        }
        val wide = if (w.visemeClass == MouthVisemeClass.WIDE) {
            (WIDE_PEAK * envelope).coerceIn(0f, MAX_WIDE)
        } else {
            0f
        }
        out.set(jaw = jaw, round = round, wide = wide, close = 0f)
    }

    /** Convenience allocating wrapper around [sampleVisemeTargetInto] for tests and callers. */
    fun visemeTargetAt(timeline: MouthTimeline, tMs: Long): SpeechVisemeWeights {
        val buf = SpeechVisemeBuffer()
        sampleVisemeTargetInto(timeline, tMs, buf)
        return buf.snapshot()
    }

    /** Measured milliseconds per syllable at speech rate 1.0, or null when the utterance was too short to trust. */
    fun observedMsPerSyllable(timeline: MouthTimeline, elapsedMs: Long): Float? {
        if (timeline.totalSyllables < 6 || elapsedMs < 1500L) return null
        val speechMs = (elapsedMs - timeline.nonSpeechMs).toFloat()
        if (speechMs <= 0f) return null
        return (speechMs * timeline.speechRate / timeline.totalSyllables)
            .coerceIn(MIN_MS_PER_SYLLABLE, MAX_MS_PER_SYLLABLE)
    }
}

/**
 * Shared hand-off between the voice (IrisVoiceSpeaker) and the Filament view, so no UI plumbing is needed.
 * All times are SystemClock.elapsedRealtime() style milliseconds supplied by the caller.
 */
object SpeechMouthTracker {
    const val TAIL_MS = 600L
    private const val MAX_OFFSET_MS = 3000L

    private class Session(val utteranceId: String, val timeline: MouthTimeline) {
        @Volatile var startedAtMs: Long = -1L
        @Volatile var offsetMs: Long = 0L
    }

    @Volatile private var session: Session? = null
    @Volatile private var endedAtMs: Long = -1L
    @Volatile private var learnedMsPerSyllable: Float = SpeechMouthModel.DEFAULT_MS_PER_SYLLABLE

    fun prepare(utteranceId: String, text: String, speechRate: Float) {
        endedAtMs = -1L
        session = Session(utteranceId, SpeechMouthModel.buildTimeline(text, speechRate, learnedMsPerSyllable))
    }

    fun onStart(utteranceId: String, nowMs: Long) {
        val s = session ?: return
        if (s.utteranceId != utteranceId) return
        s.startedAtMs = nowMs
        s.offsetMs = 0L
    }

    /** The engine reports that the word at charStart is about to be spoken. Re-anchors the prediction. */
    fun onRange(utteranceId: String, charStart: Int, nowMs: Long) {
        val s = session ?: return
        if (s.utteranceId != utteranceId || s.startedAtMs < 0L) return
        val word = s.timeline.words.firstOrNull { it.charEnd > charStart } ?: return
        s.offsetMs = ((nowMs - s.startedAtMs) - word.startMs).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
    }

    fun onDone(utteranceId: String, nowMs: Long) {
        val s = session ?: return
        if (s.utteranceId != utteranceId) return
        if (s.startedAtMs >= 0L) {
            SpeechMouthModel.observedMsPerSyllable(s.timeline, nowMs - s.startedAtMs)?.let { observed ->
                learnedMsPerSyllable = (0.6f * learnedMsPerSyllable + 0.4f * observed)
                    .coerceIn(SpeechMouthModel.MIN_MS_PER_SYLLABLE, SpeechMouthModel.MAX_MS_PER_SYLLABLE)
            }
        }
        session = null
        endedAtMs = nowMs
    }

    fun clear(nowMs: Long) {
        if (session != null) endedAtMs = nowMs
        session = null
    }

    fun isActive(): Boolean = session != null

    /**
     * Jaw weight for the current moment, or null when no spoken utterance is being tracked
     * (callers then fall back to the demo curve). Returns 0 while the voice engine is still
     * preparing audio and for a short tail after speech ends, so the mouth never flickers.
     */
    fun jawWeight(nowMs: Long): Float? {
        val s = session
        if (s == null) {
            val ended = endedAtMs
            return if (ended >= 0L && nowMs - ended < TAIL_MS) 0f else null
        }
        val started = s.startedAtMs
        if (started < 0L) return 0f
        return SpeechMouthModel.jawWeightAt(s.timeline, nowMs - started - s.offsetMs)
    }

    /**
     * Writes the current unsmoothed viseme target into [out] without allocating.
     * Returns true when a spoken utterance (or its post-speech tail) is being tracked,
     * or false when no spoken utterance is active.
     */
    fun sampleVisemeTargetInto(nowMs: Long, out: SpeechVisemeBuffer): Boolean {
        val s = session
        if (s == null) {
            val ended = endedAtMs
            if (ended >= 0L && nowMs - ended < TAIL_MS) {
                out.zero()
                return true
            }
            return false
        }
        val started = s.startedAtMs
        if (started < 0L) {
            out.zero()
            return true
        }
        SpeechMouthModel.sampleVisemeTargetInto(s.timeline, nowMs - started - s.offsetMs, out)
        return true
    }

    fun visemeTarget(nowMs: Long): SpeechVisemeWeights? {
        val buf = SpeechVisemeBuffer()
        return if (sampleVisemeTargetInto(nowMs, buf)) buf.snapshot() else null
    }
}

/**
 * Exponential attack/release smoother for [SpeechVisemeWeights].
 * Maintains mutable float fields for zero per-frame allocation, clamps every channel to its
 * legal range, and enforces mutual exclusion so round and wide are never both above 0.3.
 */
class SpeechVisemeSmoother(
    private val attackMs: Float = SpeechMouthModel.VISEME_ATTACK_MS,
    private val releaseMs: Float = SpeechMouthModel.VISEME_RELEASE_MS,
) {
    var jaw: Float = 0f
        private set
    var round: Float = 0f
        private set
    var wide: Float = 0f
        private set
    var close: Float = 0f
        private set

    fun reset() {
        jaw = 0f
        round = 0f
        wide = 0f
        close = 0f
    }

    fun step(
        targetJaw: Float,
        targetRound: Float,
        targetWide: Float,
        targetClose: Float,
        deltaMs: Float,
    ) {
        val dt = if (deltaMs.isFinite()) deltaMs.coerceIn(0f, 100f) else 0f
        val clampedJaw = sanitize(targetJaw, SpeechMouthModel.MAX_JAW)
        var clampedRound = sanitize(targetRound, SpeechMouthModel.MAX_ROUND)
        var clampedWide = sanitize(targetWide, SpeechMouthModel.MAX_WIDE)
        val clampedClose = sanitize(targetClose, SpeechMouthModel.MAX_CLOSE)

        // Hold back an incoming round/wide target while the opposite channel is still releasing.
        if (round > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT && clampedWide > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT) {
            clampedWide = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
        }
        if (wide > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT && clampedRound > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT) {
            clampedRound = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
        }
        if (clampedRound > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT && clampedWide > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT) {
            if (clampedRound >= clampedWide) {
                clampedWide = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
            } else {
                clampedRound = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
            }
        }

        jaw = smoothChannel(jaw, clampedJaw, dt).coerceIn(0f, SpeechMouthModel.MAX_JAW)
        round = smoothChannel(round, clampedRound, dt).coerceIn(0f, SpeechMouthModel.MAX_ROUND)
        wide = smoothChannel(wide, clampedWide, dt).coerceIn(0f, SpeechMouthModel.MAX_WIDE)
        close = smoothChannel(close, clampedClose, dt).coerceIn(0f, SpeechMouthModel.MAX_CLOSE)

        // Defensive mutual-exclusion invariant.
        if (round > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT && wide > SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT) {
            if (round >= wide) {
                wide = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
            } else {
                round = SpeechMouthModel.ROUND_WIDE_OVERLAP_LIMIT
            }
        }
    }

    fun snapshot(): SpeechVisemeWeights = SpeechVisemeWeights(jaw, round, wide, close)

    private fun sanitize(value: Float, maxValue: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, maxValue) else 0f

    private fun smoothChannel(current: Float, target: Float, dtMs: Float): Float {
        if (dtMs <= 0f) return current
        val tau = if (target >= current) attackMs else releaseMs
        if (tau <= 0f) return target
        val alpha = 1f - exp((-dtMs / tau).toDouble()).toFloat()
        return current + (target - current) * alpha
    }
}
