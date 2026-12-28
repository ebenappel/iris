package au.iris.local.companion.guide

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One sentence span inside a spoken utterance. */
data class CaptionSentence(
    val text: String,
    val charStart: Int,
    val charEnd: Int,
)

/**
 * Pure-Kotlin sentence splitter for live captions.
 * Splits on terminal punctuation (., !, ?) or line breaks while keeping character offsets
 * aligned with Android TextToSpeech onRangeStart indices.
 */
object CompanionCaptionSplitter {
    fun splitSentences(text: String): List<CaptionSentence> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<CaptionSentence>()
        val length = text.length
        var start = 0

        fun emitSpan(rawStart: Int, rawEnd: Int) {
            var s = rawStart
            var e = rawEnd
            while (s < e && text[s].isWhitespace()) s++
            while (e > s && text[e - 1].isWhitespace()) e--
            if (s < e) {
                result.add(CaptionSentence(text.substring(s, e), s, e))
            }
        }

        var i = 0
        while (i < length) {
            val ch = text[i]
            if (ch == '\n' || ch == '\r') {
                emitSpan(start, i)
                while (i < length && (text[i] == '\n' || text[i] == '\r')) i++
                start = i
                continue
            }
            if (ch == '.' || ch == '!' || ch == '?') {
                var end = i + 1
                while (end < length && (text[end] == '.' || text[end] == '!' || text[end] == '?' || text[end] == '"' || text[end] == '\'' || text[end] == '”' || text[end] == '’' || text[end] == ')')) {
                    end++
                }
                val atEnd = end >= length
                val followedBySpaceOrBreak = !atEnd && text[end].isWhitespace()
                if (atEnd || followedBySpaceOrBreak) {
                    emitSpan(start, end)
                    start = end
                    i = end
                    continue
                }
            }
            i++
        }
        if (start < length) {
            emitSpan(start, length)
        }
        return result
    }
}

/**
 * Pure-Kotlin state for the live companion caption line (VE01).
 * Tracks the active spoken sentence in step with speech start/range/done/stop/error events,
 * and carries an optional guided step caption so captions remain available even when
 * the companion is 2D, still, hidden, or silenced.
 */
data class CompanionCaptionState(
    val utteranceId: String? = null,
    val sentences: List<CaptionSentence> = emptyList(),
    val activeSentenceIndex: Int = -1,
    val isSpeaking: Boolean = false,
    val guidedText: String? = null,
    val dismissed: Boolean = false,
) {
    val currentSpokenSentence: String?
        get() = if (isSpeaking && activeSentenceIndex in sentences.indices) {
            sentences[activeSentenceIndex].text
        } else {
            null
        }

    val displayText: String?
        get() = currentSpokenSentence ?: guidedText?.takeIf { it.isNotBlank() }

    val isVisible: Boolean
        get() = !dismissed && displayText != null

    val hasCaptionContent: Boolean
        get() = displayText != null

    fun onSpeechPrepared(utteranceId: String, text: String): CompanionCaptionState {
        val split = CompanionCaptionSplitter.splitSentences(text)
        if (split.isEmpty()) {
            return copy(
                utteranceId = null,
                sentences = emptyList(),
                activeSentenceIndex = -1,
                isSpeaking = false,
            )
        }
        return copy(
            utteranceId = utteranceId,
            sentences = split,
            activeSentenceIndex = 0,
            isSpeaking = false,
        )
    }

    fun onSpeechStart(utteranceId: String): CompanionCaptionState {
        if (this.utteranceId != utteranceId || sentences.isEmpty()) return this
        return copy(
            activeSentenceIndex = 0,
            isSpeaking = true,
        )
    }

    fun onSpeechRange(utteranceId: String, charStart: Int): CompanionCaptionState {
        if (this.utteranceId != utteranceId || !isSpeaking || sentences.isEmpty()) return this
        val idx = sentences.indexOfLast { charStart >= it.charStart }.coerceAtLeast(0)
        return copy(activeSentenceIndex = idx)
    }

    fun onSpeechDone(utteranceId: String): CompanionCaptionState {
        if (this.utteranceId != utteranceId) return this
        return clearSpeech()
    }

    fun onSpeechStoppedOrError(): CompanionCaptionState = clearSpeech()

    fun withGuidedCaption(text: String?): CompanionCaptionState =
        copy(guidedText = text?.trim()?.takeIf { it.isNotEmpty() })

    fun dismiss(): CompanionCaptionState = copy(dismissed = true)

    fun enable(): CompanionCaptionState = copy(dismissed = false)

    private fun clearSpeech(): CompanionCaptionState = copy(
        utteranceId = null,
        sentences = emptyList(),
        activeSentenceIndex = -1,
        isSpeaking = false,
    )
}

/**
 * Process-wide hand-off from IrisVoiceSpeaker and walkthrough steps to the caption UI.
 * Mirrors SpeechMouthTracker so captions stay strictly in step with TTS events.
 */
object CompanionCaptionTracker {
    private val _state = MutableStateFlow(CompanionCaptionState())
    val state: StateFlow<CompanionCaptionState> = _state.asStateFlow()

    fun onPrepared(utteranceId: String, text: String) {
        _state.update { it.onSpeechPrepared(utteranceId, text) }
    }

    fun onStart(utteranceId: String) {
        _state.update { it.onSpeechStart(utteranceId) }
    }

    fun onRange(utteranceId: String, charStart: Int) {
        _state.update { it.onSpeechRange(utteranceId, charStart) }
    }

    fun onDone(utteranceId: String) {
        _state.update { it.onSpeechDone(utteranceId) }
    }

    fun onStoppedOrError() {
        _state.update { it.onSpeechStoppedOrError() }
    }

    fun setGuidedCaption(text: String?) {
        _state.update { it.withGuidedCaption(text) }
    }

    fun dismiss() {
        _state.update { it.dismiss() }
    }

    fun enable() {
        _state.update { it.enable() }
    }

    fun reset() {
        _state.value = CompanionCaptionState()
    }
}
