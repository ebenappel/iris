package au.iris.local.audio

import android.content.Context
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import au.iris.local.companion.SpeechMouthTracker
import au.iris.local.companion.guide.CompanionCaptionTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class IrisVoiceSpeaker(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isReleased = false
    private var pendingSpeech: Pair<String, String?>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (isReleased) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                configureAustralianVoice()
                isReady = true
                pendingSpeech?.let { (text, messageId) ->
                    pendingSpeech = null
                    speakInternal(text, messageId)
                }
            } else {
                isReady = false
                pendingSpeech = null
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
                if (utteranceId != null) {
                    SpeechMouthTracker.onStart(utteranceId, SystemClock.elapsedRealtime())
                    CompanionCaptionTracker.onStart(utteranceId)
                }
            }

            /** Only some voice engines send word timing; when they do, the mouth re-syncs on every word. */
            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId != null) {
                    SpeechMouthTracker.onRange(utteranceId, start, SystemClock.elapsedRealtime())
                    CompanionCaptionTracker.onRange(utteranceId, start)
                }
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
                if (utteranceId != null) {
                    SpeechMouthTracker.onDone(utteranceId, SystemClock.elapsedRealtime())
                    CompanionCaptionTracker.onDone(utteranceId)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
                SpeechMouthTracker.clear(SystemClock.elapsedRealtime())
                CompanionCaptionTracker.onStoppedOrError()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
                SpeechMouthTracker.clear(SystemClock.elapsedRealtime())
                CompanionCaptionTracker.onStoppedOrError()
            }
        })
    }

    private fun configureAustralianVoice() {
        val engine = tts ?: return
        val auLocale = Locale("en", "AU")
        val auResult = engine.setLanguage(auLocale)
        if (auResult == TextToSpeech.LANG_MISSING_DATA ||
            auResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            val ukResult = engine.setLanguage(Locale.UK)
            if (ukResult == TextToSpeech.LANG_MISSING_DATA ||
                ukResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                Locale.getDefault().let { engine.setLanguage(it) }
            }
        }
        engine.setSpeechRate(CALM_SPEECH_RATE)
        engine.setPitch(1.0f)
    }

    fun speak(text: String, messageId: String? = null) {
        if (isReleased) return
        val cleaned = stripMarkdownForSpeech(text)
        if (cleaned.isEmpty()) return

        if (!isReady) {
            pendingSpeech = cleaned to messageId
            return
        }
        speakInternal(cleaned, messageId)
    }

    private fun speakInternal(text: String, messageId: String?) {
        val engine = tts ?: return
        _speakingMessageId.value = messageId
        _isSpeaking.value = true
        val utteranceId = messageId ?: UUID.randomUUID().toString()
        SpeechMouthTracker.prepare(utteranceId, text, CALM_SPEECH_RATE)
        CompanionCaptionTracker.onPrepared(utteranceId, text)
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _isSpeaking.value = false
            _speakingMessageId.value = null
            SpeechMouthTracker.clear(SystemClock.elapsedRealtime())
            CompanionCaptionTracker.onStoppedOrError()
        }
    }

    fun stop() {
        pendingSpeech = null
        tts?.stop()
        _isSpeaking.value = false
        _speakingMessageId.value = null
        SpeechMouthTracker.clear(SystemClock.elapsedRealtime())
        CompanionCaptionTracker.onStoppedOrError()
    }

    fun release() {
        isReleased = true
        pendingSpeech = null
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
        _isSpeaking.value = false
        _speakingMessageId.value = null
        SpeechMouthTracker.clear(SystemClock.elapsedRealtime())
        CompanionCaptionTracker.onStoppedOrError()
    }

    companion object {
        const val CALM_SPEECH_RATE = 0.95f

        private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val CODE_FENCE_REGEX = Regex("```[a-zA-Z0-9_-]*")
        private val HEADING_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s*")
        private val BULLET_REGEX = Regex("(?m)^\\s*[-*•+]\\s+")
        private val EMPHASIS_UNDERSCORE_REGEX = Regex("(?<=^|\\s)_([^_]+)_(?=\\s|[.,!?;:]|$)")

        fun stripMarkdownForSpeech(text: String): String {
            if (text.isBlank()) return ""
            return text
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace(MARKDOWN_LINK_REGEX, "$1")
                .replace(CODE_FENCE_REGEX, "")
                .replace("`", "")
                .replace(HEADING_REGEX, "")
                .replace(BULLET_REGEX, "")
                .replace("**", "")
                .replace("__", "")
                .replace("*", "")
                .replace(EMPHASIS_UNDERSCORE_REGEX, "$1")
                .lines()
                .joinToString("\n") { it.replace(Regex("\\s+"), " ").trim() }
                .replace(Regex("\n{2,}"), "\n")
                .trim()
        }
    }
}
