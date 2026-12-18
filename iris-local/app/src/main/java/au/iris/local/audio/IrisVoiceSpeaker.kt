package au.iris.local.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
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
            val enResult = engine.setLanguage(Locale.ENGLISH)
            if (enResult == TextToSpeech.LANG_MISSING_DATA ||
                enResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                Locale.getDefault().let { engine.setLanguage(it) }
            }
        }
        engine.setSpeechRate(CALM_SPEECH_RATE)
        engine.setPitch(1.0f)
    }

    fun speak(text: String, messageId: String? = null) {
        if (isReleased) return
        val cleaned = text.trim()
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
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _isSpeaking.value = false
            _speakingMessageId.value = null
        }
    }

    fun stop() {
        pendingSpeech = null
        tts?.stop()
        _isSpeaking.value = false
        _speakingMessageId.value = null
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
    }

    companion object {
        const val CALM_SPEECH_RATE = 0.95f
    }
}
