package au.iris.local.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import au.iris.local.model.MoonshineModelPaths
import au.iris.local.model.VoiceModelManager
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

sealed interface ScribeState {
    data object Idle : ScribeState
    data class Listening(val elapsedSeconds: Int) : ScribeState
    data object Transcribing : ScribeState
}

data class ScribeResult(
    val text: String,
    val cappedAtMaxDuration: Boolean = false,
    val errorMessage: String? = null,
)

class SilenceAutoStopDetector(
    private val speechThresholdRms: Float = OfflineAudioScribe.SPEECH_RMS_THRESHOLD,
    private val silenceTimeoutMs: Long = OfflineAudioScribe.SILENCE_AUTO_STOP_MS,
) {
    var hasDetectedSpeech: Boolean = false
        private set
    private var silenceStartMs: Long? = null

    fun onAudioFrame(rms: Float, nowMs: Long): Boolean {
        if (rms >= speechThresholdRms) {
            hasDetectedSpeech = true
            silenceStartMs = null
            return false
        }
        if (!hasDetectedSpeech) {
            return false
        }
        val started = silenceStartMs
        if (started == null) {
            silenceStartMs = nowMs
            return false
        }
        return (nowMs - started) >= silenceTimeoutMs
    }

    fun reset() {
        hasDetectedSpeech = false
        silenceStartMs = null
    }
}

class OfflineAudioScribe(
    private val voiceModelManager: VoiceModelManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCapturing = AtomicBoolean(false)
    private var captureJob: Job? = null
    private val pcmBuffer = ByteArrayOutputStream()
    private val bufferLock = Any()

    private val _state = MutableStateFlow<ScribeState>(ScribeState.Idle)
    val state: StateFlow<ScribeState> = _state.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    val isVoiceModelReady: Boolean
        get() = voiceModelManager.isReady

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(minBufferBytes: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            val candidate = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBufferBytes * 2,
                )
            } catch (_: SecurityException) {
                return null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (candidate != null) {
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return candidate
                }
                runCatching { candidate.release() }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun startListening(onAutoStopped: (ScribeResult) -> Unit): Boolean {
        if (!voiceModelManager.isReady) return false
        if (!isCapturing.compareAndSet(false, true)) return false

        synchronized(bufferLock) {
            pcmBuffer.reset()
        }

        val minBufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(SAMPLE_RATE_HZ * 2 / 4)

        val audioRecord = createAudioRecord(minBufferBytes)
        if (audioRecord == null) {
            isCapturing.set(false)
            return false
        }

        _micLevel.value = 0f
        _state.value = ScribeState.Listening(elapsedSeconds = 0)
        val silenceDetector = SilenceAutoStopDetector()
        captureJob = scope.launch {
            var hitCap = false
            var autoStoppedBySilence = false
            val readBuffer = ShortArray(READ_CHUNK_SAMPLES)
            val byteBuffer = ByteArray(READ_CHUNK_SAMPLES * 2)
            val startMs = System.currentTimeMillis()
            var lastReportedSecond = 0

            try {
                audioRecord.startRecording()
                while (isActive && isCapturing.get()) {
                    val readSamples = audioRecord.read(readBuffer, 0, readBuffer.size)
                    if (readSamples > 0) {
                        val byteCount = readSamples * 2
                        ByteBuffer.wrap(byteBuffer, 0, byteCount)
                            .order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer()
                            .put(readBuffer, 0, readSamples)

                        var totalBytes: Int
                        synchronized(bufferLock) {
                            pcmBuffer.write(byteBuffer, 0, byteCount)
                            totalBytes = pcmBuffer.size()
                        }

                        val nowMs = System.currentTimeMillis()
                        val rms = computeRmsAmplitude(readBuffer, readSamples)
                        _micLevel.value = rms

                        val elapsedSeconds = ((nowMs - startMs) / 1000L).toInt()
                        if (elapsedSeconds != lastReportedSecond) {
                            lastReportedSecond = elapsedSeconds
                            _state.value = ScribeState.Listening(elapsedSeconds = elapsedSeconds)
                        }

                        if (silenceDetector.onAudioFrame(rms, nowMs)) {
                            autoStoppedBySilence = true
                            isCapturing.set(false)
                            break
                        }

                        if (totalBytes >= MAX_PCM_BYTES) {
                            hitCap = true
                            isCapturing.set(false)
                            break
                        }
                    } else if (readSamples < 0) {
                        break
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _micLevel.value = 0f
                runCatching {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                runCatching { audioRecord.release() }
            }

            if (hitCap || autoStoppedBySilence) {
                val result = transcribeCapturedAudio(cappedAtMaxDuration = hitCap)
                withContext(Dispatchers.Main) {
                    onAutoStopped(result)
                }
            }
        }
        return true
    }

    suspend fun stopAndTranscribe(): ScribeResult {
        isCapturing.set(false)
        captureJob?.join()
        captureJob = null
        _micLevel.value = 0f
        return transcribeCapturedAudio(cappedAtMaxDuration = false)
    }

    fun cancel() {
        isCapturing.set(false)
        captureJob?.cancel()
        captureJob = null
        synchronized(bufferLock) {
            pcmBuffer.reset()
        }
        _micLevel.value = 0f
        _state.value = ScribeState.Idle
    }

    private suspend fun transcribeCapturedAudio(cappedAtMaxDuration: Boolean): ScribeResult {
        val rawBytes: ByteArray = synchronized(bufferLock) {
            val copy = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            copy
        }

        if (rawBytes.size < MIN_AUDIO_BYTES) {
            _state.value = ScribeState.Idle
            return ScribeResult(
                text = "",
                cappedAtMaxDuration = cappedAtMaxDuration,
                errorMessage = "No speech captured. Tap the microphone and speak calmly.",
            )
        }

        val paths = voiceModelManager.resolveModelPaths()
        if (paths == null) {
            _state.value = ScribeState.Idle
            return ScribeResult(
                text = "",
                cappedAtMaxDuration = cappedAtMaxDuration,
                errorMessage = "Offline voice model is not ready.",
            )
        }

        _state.value = ScribeState.Transcribing
        return withContext(Dispatchers.IO) {
            try {
                val floatSamples = appendTrailingSilence(pcm16LittleEndianToFloatArray(rawBytes))
                val transcript = runMoonshineRecognizer(paths, floatSamples)
                ScribeResult(
                    text = transcript,
                    cappedAtMaxDuration = cappedAtMaxDuration,
                    errorMessage = if (transcript.isBlank()) {
                        "I couldn't catch any words. Please try speaking a little closer."
                    } else {
                        null
                    },
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                ScribeResult(
                    text = "",
                    cappedAtMaxDuration = cappedAtMaxDuration,
                    errorMessage = e.message ?: "Offline transcription failed.",
                )
            } finally {
                _state.value = ScribeState.Idle
            }
        }
    }

    private fun runMoonshineRecognizer(
        paths: MoonshineModelPaths,
        samples: FloatArray,
    ): String {
        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(),
            modelConfig = OfflineModelConfig(
                moonshine = OfflineMoonshineModelConfig(
                    preprocessor = paths.preprocessor.absolutePath,
                    encoder = paths.encoder.absolutePath,
                    uncachedDecoder = paths.uncachedDecoder.absolutePath,
                    cachedDecoder = paths.cachedDecoder.absolutePath,
                ),
                tokens = paths.tokens.absolutePath,
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
            decodingMethod = "greedy_search",
        )

        var recognizer: OfflineRecognizer? = null
        var stream: OfflineStream? = null
        return try {
            recognizer = OfflineRecognizer(assetManager = null, config = config)
            stream = recognizer.createStream()
            stream.acceptWaveform(samples = samples, sampleRate = SAMPLE_RATE_HZ)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally {
            // Release native Sherpa-ONNX memory immediately to protect 8 GB RAM alongside Gemma 4 E2B.
            runCatching { stream?.release() }
            runCatching { recognizer?.release() }
        }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val MAX_CLIP_SECONDS = 90
        const val TRAILING_SILENCE_SAMPLES = SAMPLE_RATE_HZ / 2 // 0.5 s = 8,000 zero floats
        const val SPEECH_RMS_THRESHOLD = 0.015f
        const val SILENCE_AUTO_STOP_MS = 2_000L
        private const val READ_CHUNK_SAMPLES = 1_600 // 100 ms at 16 kHz
        private const val MAX_PCM_BYTES = SAMPLE_RATE_HZ * 2 * MAX_CLIP_SECONDS
        private const val MIN_AUDIO_BYTES = SAMPLE_RATE_HZ * 2 / 4 // 250 ms

        fun computeRmsAmplitude(samples: ShortArray, count: Int): Float {
            if (count <= 0) return 0f
            var sumSq = 0.0
            for (i in 0 until count) {
                val normalised = samples[i] / 32768.0
                sumSq += normalised * normalised
            }
            return sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
        }

        fun appendTrailingSilence(
            samples: FloatArray,
            silenceSamples: Int = TRAILING_SILENCE_SAMPLES,
        ): FloatArray {
            if (silenceSamples <= 0) return samples
            return samples.copyOf(samples.size + silenceSamples)
        }

        fun pcm16LittleEndianToFloatArray(pcmBytes: ByteArray): FloatArray {
            val sampleCount = pcmBytes.size / 2
            val floats = FloatArray(sampleCount)
            val shortBuffer = ByteBuffer.wrap(pcmBytes, 0, sampleCount * 2)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
            for (i in 0 until sampleCount) {
                floats[i] = shortBuffer.get(i) / 32768.0f
            }
            return floats
        }
    }
}
