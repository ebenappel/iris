package au.iris.local.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import au.iris.local.eval.EvalSuiteReport
import au.iris.local.eval.Phase1EvalRunner
import au.iris.local.llm.EngineState
import au.iris.local.llm.LocalLlmManager
import au.iris.local.model.ModelManager
import au.iris.local.model.ModelStatus
import au.iris.local.online.GeminiOnlineClient
import au.iris.local.safety.PromptPolicy
import au.iris.local.security.SecurePrefs
import au.iris.local.security.UserPreferences
import au.iris.local.ui.theme.IrisThemeOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppSection {
    CHAT,
    MODEL_SETUP,
    SUPPORT,
    SETTINGS,
}

enum class ChatRole {
    USER,
    ASSISTANT,
    NOTICE,
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val thoughtText: String = "",
    val isStreaming: Boolean = false,
    val isOnlineGemini: Boolean = false,
    val backendBadge: String? = null,
    val sourcePromptForOnline: String? = null,
)

data class IrisUiState(
    val activeSection: AppSection = AppSection.CHAT,
    val showLowEnergyHome: Boolean = false,
    val showGroundingSheet: Boolean = false,
    val todaysOneThing: String = "",
    val prefs: UserPreferences = UserPreferences(),
    val modelStatus: ModelStatus = ModelStatus.NotInstalled(),
    val engineState: EngineState = EngineState.Idle,
    val messages: List<ChatMessage> = defaultWelcomeMessages(),
    val isGenerating: Boolean = false,
    val pendingOnlinePrompt: String? = null,
    val evalRunning: Boolean = false,
    val evalProgressText: String? = null,
    val evalReport: EvalSuiteReport? = null,
    val statusBanner: String? = null,
)

private fun defaultWelcomeMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        role = ChatRole.ASSISTANT,
        text = "Hello. Iris Local keeps your conversation on this phone. Open Model Setup whenever you are ready to load Gemma 4 E2B, or tap Grounding for an instant calm anchor.",
        backendBadge = "On-device companion",
    )
)

class IrisViewModel(application: Application) : AndroidViewModel(application) {
    private val securePrefs = SecurePrefs(application)
    private val chatHistoryStore = ChatHistoryStore(application)
    private val modelManager = ModelManager.getInstance(application)
    private val llmManager = LocalLlmManager(application)
    private val geminiClient = GeminiOnlineClient()
    private val evalRunner = Phase1EvalRunner()

    private var generationJob: Job? = null

    private val _uiState = MutableStateFlow(
        IrisUiState(
            prefs = securePrefs.loadPreferences(),
            modelStatus = modelManager.status.value,
            showLowEnergyHome = securePrefs.loadPreferences().lowEnergyMode,
            messages = chatHistoryStore.load() ?: defaultWelcomeMessages(),
        )
    )
    val uiState: StateFlow<IrisUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            modelManager.status.collect { status ->
                _uiState.update { it.copy(modelStatus = status) }
                if (status is ModelStatus.Ready && _uiState.value.engineState is EngineState.Idle) {
                    warmUpEngine(status.modelPath)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState
                .map { it.messages }
                .distinctUntilChanged()
                .conflate()
                .collect { messages ->
                    chatHistoryStore.save(messages)
                }
        }
    }

    fun selectSection(section: AppSection) {
        _uiState.update {
            it.copy(
                activeSection = section,
                showLowEnergyHome = false,
                statusBanner = null,
            )
        }
    }

    fun openLowEnergyTalk() {
        _uiState.update {
            it.copy(
                activeSection = AppSection.CHAT,
                showLowEnergyHome = false,
            )
        }
    }

    fun openLowEnergyHome() {
        _uiState.update {
            it.copy(
                activeSection = AppSection.CHAT,
                showLowEnergyHome = true,
            )
        }
    }

    fun setGroundingSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showGroundingSheet = visible) }
    }

    fun toggleLowEnergyMode() {
        val next = !_uiState.value.prefs.lowEnergyMode
        securePrefs.saveLowEnergyMode(next)
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(lowEnergyMode = next),
                showLowEnergyHome = if (next) true else false,
                activeSection = if (next) AppSection.CHAT else state.activeSection,
            )
        }
        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready != null && !_uiState.value.isGenerating) {
            val thinking = _uiState.value.prefs.thinkingEnabled && !next
            llmManager.resetConversation(
                systemPrompt = PromptPolicy.buildSystemPrompt(next),
                thinkingEnabled = thinking,
            )
        }
    }

    fun setThinkingEnabled(enabled: Boolean) {
        securePrefs.saveThinkingEnabled(enabled)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(thinkingEnabled = enabled))
        }
        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready != null && !_uiState.value.isGenerating) {
            val effectiveThinking = enabled && !_uiState.value.prefs.lowEnergyMode
            llmManager.resetConversation(
                systemPrompt = PromptPolicy.buildSystemPrompt(_uiState.value.prefs.lowEnergyMode),
                thinkingEnabled = effectiveThinking,
            )
        }
    }

    fun setThemeOption(option: IrisThemeOption) {
        securePrefs.saveTheme(option)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(themeOption = option))
        }
    }

    fun setBodyFontSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(16, 22)
        securePrefs.saveBodyFontSizeSp(clamped)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(bodyFontSizeSp = clamped))
        }
    }

    fun saveGeminiApiKey(apiKey: String) {
        securePrefs.saveGeminiApiKey(apiKey)
        val hasKey = !securePrefs.getGeminiApiKey().isNullOrBlank()
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(hasGeminiKey = hasKey),
                statusBanner = if (hasKey) "Gemini API key saved securely on this device." else "Gemini API key cleared.",
            )
        }
    }

    fun updateTodaysOneThing(note: String) {
        _uiState.update { it.copy(todaysOneThing = note) }
    }

    fun sendTodaysOneThingToIris(note: String) {
        val cleaned = note.trim()
        if (cleaned.isEmpty()) return
        _uiState.update {
            it.copy(
                todaysOneThing = cleaned,
                activeSection = AppSection.CHAT,
                showLowEnergyHome = false,
            )
        }
        sendLocalMessage("For today's one thing, I am focusing on: $cleaned. Give me one calm first step.")
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun startOrResumeModelDownload(allowCellular: Boolean = false) {
        modelManager.startOrResumeDownload(allowCellular = allowCellular)
    }

    fun scheduleWifiBackgroundDownload() {
        modelManager.scheduleWifiBackgroundDownload()
        _uiState.update {
            it.copy(statusBanner = "Scheduled background Wi-Fi download via WorkManager.")
        }
    }

    fun dismissCellularWarning() {
        modelManager.dismissCellularWarning()
    }

    fun pauseModelDownload() {
        modelManager.pauseDownload()
    }

    fun cancelModelDownload() {
        modelManager.cancelDownload()
    }

    fun confirmMismatchedModelDownload() {
        modelManager.confirmMismatchedDownload()
    }

    fun rejectMismatchedModelDownload() {
        modelManager.rejectMismatchedDownload()
    }

    fun importModelFromUri(uri: Uri) {
        modelManager.importFromUri(uri)
    }

    fun deleteInstalledModel() {
        viewModelScope.launch {
            generationJob?.cancel()
            llmManager.release()
            modelManager.deleteInstalledModel()
            _uiState.update {
                it.copy(
                    engineState = EngineState.Idle,
                    isGenerating = false,
                    statusBanner = "Local model weights removed from internal storage.",
                )
            }
        }
    }

    fun warmUpEngine(modelPath: String) {
        if (_uiState.value.engineState is EngineState.Loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(engineState = EngineState.Loading("Loading Gemma 4 E2B...")) }
            val prefs = _uiState.value.prefs
            val result = llmManager.ensureLoaded(
                modelPath = modelPath,
                systemPrompt = PromptPolicy.buildSystemPrompt(prefs.lowEnergyMode),
                thinkingEnabled = prefs.thinkingEnabled && !prefs.lowEnergyMode,
            )
            _uiState.update { it.copy(engineState = result) }
        }
    }

    fun sendLocalMessage(rawInput: String) {
        val input = rawInput.trim()
        if (input.isEmpty() || _uiState.value.isGenerating) return

        val lowEnergy = _uiState.value.prefs.lowEnergyMode
        val userMsg = ChatMessage(
            role = ChatRole.USER,
            text = input,
            sourcePromptForOnline = input,
        )

        val safety = PromptPolicy.evaluateSafetyBoundary(input)
        if (safety.blocked && safety.safeResponse != null) {
            val guardReply = ChatMessage(
                role = ChatRole.ASSISTANT,
                text = safety.safeResponse,
                backendBadge = "Local safety guard",
            )
            _uiState.update { state ->
                state.copy(messages = state.messages + userMsg + guardReply)
            }
            return
        }

        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready == null) {
            val notice = ChatMessage(
                role = ChatRole.NOTICE,
                text = "Gemma 4 E2B is not installed yet. Open Model Setup to download over Wi-Fi or import a .litertlm file from Downloads. You can also tap Ask Gemini (online) below if you saved an API key.",
                sourcePromptForOnline = input,
            )
            _uiState.update { state ->
                state.copy(messages = state.messages + userMsg + notice)
            }
            return
        }

        val replyId = UUID.randomUUID().toString()
        val placeholderReply = ChatMessage(
            id = replyId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = true,
            backendBadge = "On-device",
            sourcePromptForOnline = input,
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMsg + placeholderReply,
                isGenerating = true,
            )
        }

        generationJob = viewModelScope.launch {
            val systemPrompt = PromptPolicy.buildSystemPrompt(lowEnergy)
            val thinking = _uiState.value.prefs.thinkingEnabled && !lowEnergy
            val textBuffer = StringBuilder()
            val thoughtBuffer = StringBuilder()
            var backendUsed = "On-device"
            try {
                if (_uiState.value.engineState !is EngineState.Ready) {
                    _uiState.update { it.copy(engineState = EngineState.Loading("Preparing local model...")) }
                }
                llmManager.streamReply(
                    modelPath = ready.modelPath,
                    prompt = input,
                    systemPrompt = systemPrompt,
                    thinkingEnabled = thinking,
                    lowEnergyMode = lowEnergy,
                ).collect { chunk ->
                    textBuffer.append(chunk.textDelta)
                    thoughtBuffer.append(chunk.thoughtDelta)
                    backendUsed = "On-device · ${chunk.activeBackend}"
                    val previewText = if (lowEnergy) {
                        PromptPolicy.enforceLowEnergySentenceCap(textBuffer.toString())
                    } else {
                        PromptPolicy.normaliseCalmCopy(textBuffer.toString())
                    }
                    updateAssistantMessage(
                        messageId = replyId,
                        text = previewText,
                        thought = thoughtBuffer.toString().trim(),
                        streaming = true,
                        badge = backendUsed,
                    )
                }

                val finalText = if (lowEnergy) {
                    PromptPolicy.enforceLowEnergySentenceCap(textBuffer.toString())
                } else {
                    PromptPolicy.normaliseCalmCopy(textBuffer.toString())
                }.ifBlank { "I am here whenever you would like to continue." }

                updateAssistantMessage(
                    messageId = replyId,
                    text = finalText,
                    thought = thoughtBuffer.toString().trim(),
                    streaming = false,
                    badge = backendUsed,
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        engineState = EngineState.Ready(ready.modelPath, backendUsed.removePrefix("On-device · ")),
                    )
                }
            } catch (_: CancellationException) {
                val partial = PromptPolicy.normaliseCalmCopy(textBuffer.toString())
                    .ifBlank { "Reply paused." }
                updateAssistantMessage(
                    messageId = replyId,
                    text = partial,
                    thought = thoughtBuffer.toString().trim(),
                    streaming = false,
                    badge = "$backendUsed (stopped)",
                )
                _uiState.update { it.copy(isGenerating = false) }
            } catch (t: Throwable) {
                updateAssistantMessage(
                    messageId = replyId,
                    text = "Local reply could not complete (${t.message ?: "runtime error"}). You can retry or tap Ask Gemini (online).",
                    thought = "",
                    streaming = false,
                    badge = "On-device error",
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        engineState = EngineState.Error(t.message ?: "Inference error"),
                    )
                }
            }
        }
    }

    fun stopGenerating() {
        llmManager.cancelGeneration()
        generationJob?.cancel()
    }

    fun clearConversation() {
        stopGenerating()
        val lowEnergy = _uiState.value.prefs.lowEnergyMode
        val thinking = _uiState.value.prefs.thinkingEnabled && !lowEnergy
        llmManager.resetConversation(
            systemPrompt = PromptPolicy.buildSystemPrompt(lowEnergy),
            thinkingEnabled = thinking,
        )
        _uiState.update { it.copy(messages = defaultWelcomeMessages(), isGenerating = false) }
    }

    fun requestAskGeminiOnline(prompt: String) {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) return
        if (securePrefs.getGeminiApiKey().isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    statusBanner = "Add your optional Gemini API key in Settings before using Ask Gemini (online).",
                )
            }
            return
        }
        _uiState.update { it.copy(pendingOnlinePrompt = cleaned) }
    }

    fun dismissAskGeminiConfirm() {
        _uiState.update { it.copy(pendingOnlinePrompt = null) }
    }

    fun confirmAskGeminiOnline() {
        val prompt = _uiState.value.pendingOnlinePrompt ?: return
        _uiState.update { it.copy(pendingOnlinePrompt = null) }

        val key = securePrefs.getGeminiApiKey()
        if (key.isNullOrBlank()) {
            _uiState.update {
                it.copy(statusBanner = "No Gemini API key found in Settings.")
            }
            return
        }

        val replyId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = replyId,
            role = ChatRole.ASSISTANT,
            text = "Checking with Gemini (online)...",
            isStreaming = true,
            isOnlineGemini = true,
            backendBadge = "Online · Gemini 2.5 Flash-Lite",
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + placeholder,
                isGenerating = true,
            )
        }

        viewModelScope.launch {
            try {
                val result = geminiClient.askGeminiOnline(
                    apiKey = key,
                    userPrompt = prompt,
                    lowEnergyMode = _uiState.value.prefs.lowEnergyMode,
                )
                result.onSuccess { reply ->
                    updateAssistantMessage(
                        messageId = replyId,
                        text = reply.text,
                        thought = "",
                        streaming = false,
                        badge = if (reply.modelName == "local-safety-guard") {
                            "Local safety guard"
                        } else {
                            "Online · Gemini 2.5 Flash-Lite"
                        },
                    )
                }.onFailure { err ->
                    updateAssistantMessage(
                        messageId = replyId,
                        text = err.message ?: "Online Gemini request did not complete.",
                        thought = "",
                        streaming = false,
                        badge = "Online error",
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                updateAssistantMessage(
                    messageId = replyId,
                    text = t.message ?: "Online Gemini request failed unexpectedly.",
                    thought = "",
                    streaming = false,
                    badge = "Online error",
                )
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun runPhase1Eval() {
        if (_uiState.value.evalRunning || _uiState.value.isGenerating) return
        val readyPath = (_uiState.value.modelStatus as? ModelStatus.Ready)?.modelPath
        _uiState.update {
            it.copy(
                evalRunning = true,
                evalProgressText = "Running iris-eval-v1 checks...",
                evalReport = null,
            )
        }
        viewModelScope.launch {
            val report = evalRunner.runSuite(
                modelPath = readyPath,
                llmManager = if (readyPath != null) llmManager else null,
                onProgress = { caseResult ->
                    _uiState.update {
                        it.copy(evalProgressText = "Checked ${caseResult.caseId}: ${caseResult.title}")
                    }
                },
            )
            _uiState.update {
                it.copy(
                    evalRunning = false,
                    evalProgressText = null,
                    evalReport = report,
                )
            }
        }
    }

    private fun updateAssistantMessage(
        messageId: String,
        text: String,
        thought: String,
        streaming: Boolean,
        badge: String,
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(
                            text = text,
                            thoughtText = thought,
                            isStreaming = streaming,
                            backendBadge = badge,
                        )
                    } else {
                        msg
                    }
                }
            )
        }
    }

    override fun onCleared() {
        generationJob?.cancel()
        llmManager.shutdown()
        super.onCleared()
    }
}
