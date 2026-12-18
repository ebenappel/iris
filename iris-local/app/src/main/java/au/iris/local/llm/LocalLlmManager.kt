package au.iris.local.llm

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

data class LlmChunk(
    val textDelta: String = "",
    val thoughtDelta: String = "",
    val activeBackend: String = "CPU",
)

sealed interface EngineState {
    data object Idle : EngineState
    data class Loading(val message: String) : EngineState
    data class Ready(val modelPath: String, val backendLabel: String) : EngineState
    data class Error(val message: String) : EngineState
}

class LocalLlmManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "iris-litertlm-owner").apply { isDaemon = true }
    }
    private val engineDispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + engineDispatcher)
    // Lock ordering: always acquire streamMutex before lifecycleMutex.
    private val streamMutex = Mutex()
    private val lifecycleMutex = Mutex()

    private var engine: Engine? = null
    @Volatile
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null
    private var loadedSystemPrompt: String? = null
    private var loadedThinkingEnabled: Boolean = false
    private var activeBackendLabel: String = "Unloaded"
    private var idleUnloadJob: Job? = null
    @Volatile
    var onEngineUnloaded: (() -> Unit)? = null

    init {
        try {
            Engine.setNativeMinLogSeverity(LogSeverity.WARNING)
        } catch (_: Throwable) {
            // Ignore in JVM unit test environments without JNI libs
        }
    }

    suspend fun ensureLoaded(
        modelPath: String,
        systemPrompt: String,
        thinkingEnabled: Boolean,
        preferGpu: Boolean = true,
    ): EngineState = withContext(engineDispatcher) {
        idleUnloadJob?.cancel()
        val state = streamMutex.withLock {
            lifecycleMutex.withLock {
                ensureLoadedLocked(
                    modelPath = modelPath,
                    systemPrompt = systemPrompt,
                    thinkingEnabled = thinkingEnabled,
                    preferGpu = preferGpu,
                )
            }
        }
        if (state is EngineState.Ready) {
            scheduleIdleUnload()
        }
        state
    }

    private fun ensureLoadedLocked(
        modelPath: String,
        systemPrompt: String,
        thinkingEnabled: Boolean,
        preferGpu: Boolean,
    ): EngineState {
        val file = File(modelPath)
        if (!file.exists() || !file.isFile) {
            return EngineState.Error("Model file is missing from storage.")
        }

        val backendMatches = if (preferGpu) true else !activeBackendLabel.startsWith("GPU")
        if (engine != null &&
            loadedModelPath == modelPath &&
            backendMatches &&
            conversation?.isAlive == true &&
            loadedSystemPrompt == systemPrompt &&
            loadedThinkingEnabled == thinkingEnabled
        ) {
            return EngineState.Ready(modelPath, activeBackendLabel)
        }

        if (engine != null && loadedModelPath == modelPath && backendMatches) {
            recreateConversationLocked(systemPrompt, thinkingEnabled)
            return EngineState.Ready(modelPath, activeBackendLabel)
        }

        releaseLocked()

        val cacheDir = File(appContext.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
        var gpuFailure: Throwable? = null

        if (preferGpu) {
            val gpuResult = tryInitEngine(
                modelPath = modelPath,
                backend = Backend.GPU(),
                visionBackend = Backend.GPU(),
                cacheDir = cacheDir,
                systemPrompt = systemPrompt,
                thinkingEnabled = thinkingEnabled,
                label = "GPU (OpenCL)",
            )
            if (gpuResult.isSuccess) {
                return EngineState.Ready(modelPath, activeBackendLabel)
            }
            gpuFailure = gpuResult.exceptionOrNull()

            // If GPU vision initialisation fails, try GPU text with CPU vision before full CPU fallback.
            val hybridResult = tryInitEngine(
                modelPath = modelPath,
                backend = Backend.GPU(),
                visionBackend = Backend.CPU(),
                cacheDir = cacheDir,
                systemPrompt = systemPrompt,
                thinkingEnabled = thinkingEnabled,
                label = "GPU + CPU vision",
            )
            if (hybridResult.isSuccess) {
                return EngineState.Ready(modelPath, activeBackendLabel)
            }
        }

        val cpuLabel = if (gpuFailure != null) "CPU (fallback)" else "CPU"
        val cpuResult = tryInitEngine(
            modelPath = modelPath,
            backend = Backend.CPU(),
            visionBackend = Backend.CPU(),
            cacheDir = cacheDir,
            systemPrompt = systemPrompt,
            thinkingEnabled = thinkingEnabled,
            label = cpuLabel,
        )

        return if (cpuResult.isSuccess) {
            EngineState.Ready(modelPath, activeBackendLabel)
        } else {
            val err = cpuResult.exceptionOrNull() ?: gpuFailure
            EngineState.Error("Could not start local runtime: ${err?.message ?: "unknown error"}")
        }
    }

    private fun tryInitEngine(
        modelPath: String,
        backend: Backend,
        visionBackend: Backend?,
        cacheDir: String,
        systemPrompt: String,
        thinkingEnabled: Boolean,
        label: String,
    ): Result<Unit> {
        var candidateEngine: Engine? = null
        var candidateConversation: Conversation? = null
        return try {
            val config = EngineConfig(
                modelPath = modelPath,
                backend = backend,
                visionBackend = visionBackend,
                cacheDir = cacheDir,
                maxNumTokens = DEFAULT_MAX_NUM_TOKENS,
            )
            val createdEngine = Engine(config)
            createdEngine.initialize()
            // Store only after initialize() returns cleanly
            candidateEngine = createdEngine

            val convConfig = buildConversationConfig(systemPrompt, thinkingEnabled)
            val createdConversation = createdEngine.createConversation(convConfig)
            candidateConversation = createdConversation

            engine = createdEngine
            conversation = createdConversation
            loadedModelPath = modelPath
            loadedSystemPrompt = systemPrompt
            loadedThinkingEnabled = thinkingEnabled
            activeBackendLabel = label
            Result.success(Unit)
        } catch (t: Throwable) {
            try {
                if (candidateConversation?.isAlive == true) {
                    candidateConversation.close()
                }
            } catch (_: Throwable) {
            }
            try {
                if (candidateEngine?.isInitialized() == true) {
                    candidateEngine.close()
                }
            } catch (_: Throwable) {
            }
            Result.failure(t)
        }
    }

    private fun recreateConversationLocked(systemPrompt: String, thinkingEnabled: Boolean) {
        val currentEngine = engine ?: return
        if (!currentEngine.isInitialized()) return
        try {
            conversation?.let { conv ->
                if (conv.isAlive) conv.close()
            }
        } catch (_: Throwable) {
        } finally {
            conversation = null
        }
        conversation = currentEngine.createConversation(
            buildConversationConfig(systemPrompt, thinkingEnabled)
        )
        loadedSystemPrompt = systemPrompt
        loadedThinkingEnabled = thinkingEnabled
    }

    private fun buildConversationConfig(
        systemPrompt: String,
        thinkingEnabled: Boolean,
    ): ConversationConfig {
        return ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            samplerConfig = SamplerConfig(
                topK = 40,
                topP = 0.95,
                temperature = 0.7,
            ),
            maxOutputToken = if (thinkingEnabled) 1024 else 512,
            thinkingConfig = ThinkingConfig(
                enableThinking = thinkingEnabled,
                thinkingTokenBudget = if (thinkingEnabled) 512 else 0,
            ),
        )
    }

    fun resetConversation(systemPrompt: String, thinkingEnabled: Boolean) {
        scope.launch {
            streamMutex.withLock {
                lifecycleMutex.withLock {
                    recreateConversationLocked(systemPrompt, thinkingEnabled)
                }
            }
        }
    }

    fun streamReply(
        modelPath: String,
        prompt: String,
        systemPrompt: String,
        thinkingEnabled: Boolean,
        lowEnergyMode: Boolean,
        imagePath: String? = null,
        preferGpu: Boolean = true,
    ): Flow<LlmChunk> = flow {
        idleUnloadJob?.cancel()
        streamMutex.withLock {
            val effectiveThinking = thinkingEnabled && !lowEnergyMode
            val state = lifecycleMutex.withLock {
                ensureLoadedLocked(
                    modelPath = modelPath,
                    systemPrompt = systemPrompt,
                    thinkingEnabled = effectiveThinking,
                    preferGpu = preferGpu,
                )
            }
            if (state is EngineState.Error) {
                throw IllegalStateException(state.message)
            }

            val activeConv = lifecycleMutex.withLock {
                conversation?.takeIf { it.isAlive }
                    ?: throw IllegalStateException("Conversation is not active.")
            }

            val maxOutputTokens = if (lowEnergyMode) 180 else if (effectiveThinking) 1024 else 512
            val turnThinking = ThinkingConfig(
                enableThinking = effectiveThinking,
                thinkingTokenBudget = if (effectiveThinking) 512 else 0,
            )

            var emittedAnyToken = false
            try {
                collectMessageFlow(
                    conv = activeConv,
                    prompt = prompt,
                    imagePath = imagePath,
                    maxOutputTokens = maxOutputTokens,
                    turnThinking = turnThinking,
                    onToken = { emittedAnyToken = true },
                )
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    invalidateConversationAfterCancel(activeConv)
                }
                throw ce
            } catch (t: Throwable) {
                withContext(NonCancellable) {
                    invalidateConversationAfterCancel(activeConv)
                }
                // If GPU fails before first token (e.g. OpenCL vision or missing OpenCL), try hybrid GPU+CPU vision then full CPU
                if (!emittedAnyToken && activeBackendLabel.startsWith("GPU")) {
                    val fallbackConfigs = buildList {
                        if (activeBackendLabel == "GPU (OpenCL)" && !imagePath.isNullOrBlank()) {
                            add(Triple(Backend.GPU(), Backend.CPU(), "GPU + CPU vision"))
                        }
                        add(Triple(Backend.CPU(), Backend.CPU(), "CPU (fallback)"))
                    }
                    var lastError: Throwable = t
                    for ((backend, visionBackend, label) in fallbackConfigs) {
                        val fallbackState = lifecycleMutex.withLock {
                            releaseLocked()
                            val cacheDir = File(appContext.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
                            val result = tryInitEngine(
                                modelPath = modelPath,
                                backend = backend,
                                visionBackend = visionBackend,
                                cacheDir = cacheDir,
                                systemPrompt = systemPrompt,
                                thinkingEnabled = effectiveThinking,
                                label = label,
                            )
                            if (result.isSuccess) {
                                EngineState.Ready(modelPath, activeBackendLabel)
                            } else {
                                EngineState.Error(result.exceptionOrNull()?.message ?: "$label failed")
                            }
                        }
                        if (fallbackState is EngineState.Ready) {
                            val retryConv = lifecycleMutex.withLock {
                                conversation?.takeIf { it.isAlive }
                            }
                            if (retryConv != null) {
                                var retryEmitted = false
                                try {
                                    collectMessageFlow(
                                        conv = retryConv,
                                        prompt = prompt,
                                        imagePath = imagePath,
                                        maxOutputTokens = maxOutputTokens,
                                        turnThinking = turnThinking,
                                        onToken = { retryEmitted = true },
                                    )
                                    return@withLock
                                } catch (ce: CancellationException) {
                                    withContext(NonCancellable) {
                                        invalidateConversationAfterCancel(retryConv)
                                    }
                                    throw ce
                                } catch (retryErr: Throwable) {
                                    withContext(NonCancellable) {
                                        invalidateConversationAfterCancel(retryConv)
                                    }
                                    lastError = retryErr
                                    if (retryEmitted) {
                                        throw retryErr
                                    }
                                }
                            }
                        }
                    }
                    throw lastError
                }
                throw t
            } finally {
                if (engine != null) {
                    scheduleIdleUnload()
                }
            }
        }
    }.flowOn(engineDispatcher)

    private suspend fun kotlinx.coroutines.flow.FlowCollector<LlmChunk>.collectMessageFlow(
        conv: Conversation,
        prompt: String,
        imagePath: String?,
        maxOutputTokens: Int,
        turnThinking: ThinkingConfig,
        onToken: () -> Unit,
    ) {
        buildMessageFlow(
            conv = conv,
            prompt = prompt,
            imagePath = imagePath,
            maxOutputTokens = maxOutputTokens,
            turnThinking = turnThinking,
        ).collect { message ->
            val thought = message.channels["thought"]
                ?: message.channels["thinking"]
                ?: ""
            val text = message.toString()
            if (text.isNotEmpty() || thought.isNotEmpty()) {
                onToken()
                emit(
                    LlmChunk(
                        textDelta = text,
                        thoughtDelta = thought,
                        activeBackend = activeBackendLabel,
                    )
                )
            }
        }
    }

    private fun buildMessageFlow(
        conv: Conversation,
        prompt: String,
        imagePath: String?,
        maxOutputTokens: Int,
        turnThinking: ThinkingConfig,
    ): Flow<Message> {
        return if (!imagePath.isNullOrBlank()) {
            conv.sendMessageAsync(
                Contents.of(
                    Content.ImageFile(imagePath),
                    Content.Text(prompt),
                ),
                maxOutputToken = maxOutputTokens,
                thinkingConfig = turnThinking,
            )
        } else {
            conv.sendMessageAsync(
                text = prompt,
                maxOutputToken = maxOutputTokens,
                thinkingConfig = turnThinking,
            )
        }
    }

    private suspend fun invalidateConversationAfterCancel(targetConv: Conversation) {
        lifecycleMutex.withLock {
            invalidateConversationAfterCancelLocked(targetConv)
        }
    }

    private fun invalidateConversationAfterCancelLocked(targetConv: Conversation) {
        try {
            if (targetConv.isAlive) {
                targetConv.cancelProcess()
            }
        } catch (_: Throwable) {
        }
        try {
            if (targetConv.isAlive) {
                targetConv.close()
            }
        } catch (_: Throwable) {
        } finally {
            if (conversation === targetConv) {
                conversation = null
            }
        }
    }

    fun cancelGeneration() {
        scope.launch {
            lifecycleMutex.withLock {
                conversation?.let { conv ->
                    invalidateConversationAfterCancelLocked(conv)
                }
            }
        }
    }

    private fun scheduleIdleUnload() {
        idleUnloadJob?.cancel()
        idleUnloadJob = scope.launch {
            delay(IDLE_UNLOAD_TIMEOUT_MS)
            var unloaded = false
            streamMutex.withLock {
                lifecycleMutex.withLock {
                    if (engine != null) {
                        releaseLocked()
                        unloaded = true
                    }
                }
            }
            if (unloaded) {
                onEngineUnloaded?.invoke()
            }
        }
    }

    private fun releaseLocked() {
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        try {
            conversation?.let { conv ->
                if (conv.isAlive) {
                    conv.close()
                }
            }
        } catch (_: Throwable) {
        } finally {
            conversation = null
        }

        try {
            engine?.let { eng ->
                if (eng.isInitialized()) {
                    eng.close()
                }
            }
        } catch (_: Throwable) {
        } finally {
            engine = null
        }

        loadedModelPath = null
        loadedSystemPrompt = null
        loadedThinkingEnabled = false
        activeBackendLabel = "Unloaded"
    }

    suspend fun release() = withContext(engineDispatcher) {
        streamMutex.withLock {
            lifecycleMutex.withLock {
                releaseLocked()
            }
        }
    }

    fun shutdown() {
        scope.launch {
            streamMutex.withLock {
                lifecycleMutex.withLock {
                    releaseLocked()
                }
            }
            executor.shutdown()
        }.invokeOnCompletion {
            scope.cancel()
        }
    }

    companion object {
        const val DEFAULT_MAX_NUM_TOKENS = 4096
        const val IDLE_UNLOAD_TIMEOUT_MS = 3L * 60L * 1000L
    }
}
