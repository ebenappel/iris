package au.iris.local.companion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** One spoken word with its predicted timing inside an utterance. */
data class MouthWord(
    val charStart: Int,
    val charEnd: Int,
    val startMs: Long,
    val endMs: Long,
    val syllables: Int,
    val openness: Float,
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

    private val WORD_REGEX = Regex("[\\p{L}\\p{N}'’-]+")
    private val VOWEL_GROUP_REGEX = Regex("[aeiouy]+")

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
            words.add(MouthWord(m.range.first, m.range.last + 1, t, t + dur, syl, opennessFor(m.value)))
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
}
