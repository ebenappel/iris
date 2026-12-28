package au.iris.local.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import au.iris.local.BuildConfig
import au.iris.local.audio.IrisVoiceSpeaker
import au.iris.local.audio.OfflineAudioScribe
import au.iris.local.audio.ScribeResult
import au.iris.local.audio.ScribeState
import au.iris.local.audio.VoiceConfirmationDecision
import au.iris.local.audio.VoiceConfirmationParser
import au.iris.local.bridge.AppointmentPrepCard
import au.iris.local.bridge.BillAndReceiptExtractor
import au.iris.local.bridge.BridgeClient
import au.iris.local.bridge.CalendarClashReport
import au.iris.local.bridge.CalendarEventItem
import au.iris.local.bridge.EmailDraftPreview
import au.iris.local.bridge.ExtractedBillOrReceipt
import au.iris.local.bridge.GmailSummaryItem
import au.iris.local.bridge.GoogleTaskItem
import au.iris.local.bridge.OfflineBridgeQueue
import au.iris.local.bridge.WorkspaceCacheStore
import au.iris.local.bridge.buildAppointmentPrepCard
import au.iris.local.bridge.detectCalendarClashes
import au.iris.local.companion.ActiveMoodReaction
import au.iris.local.companion.SpikeDiagnostics
import au.iris.local.companion.SpikeDiagnosticsStore
import au.iris.local.companion.ActivityLogEntry
import au.iris.local.companion.ActivityLogStore
import au.iris.local.companion.AutonomyDecision
import au.iris.local.companion.AutonomyEngine
import au.iris.local.companion.CompanionState
import au.iris.local.companion.CompanionTaskEvent
import au.iris.local.companion.MoodCheckIn
import au.iris.local.companion.MoodCheckInStore
import au.iris.local.companion.MoodReactionComfortGate
import au.iris.local.companion.MoodReactionPolicy
import au.iris.local.companion.ShowMeHowGuide
import au.iris.local.companion.guide.CompanionCaptionTracker
import au.iris.local.companion.guide.WalkthroughEvent
import au.iris.local.companion.guide.WalkthroughProgressCodec
import au.iris.local.companion.guide.WalkthroughState
import au.iris.local.companion.guide.WalkthroughStatus
import au.iris.local.companion.VoiceMacro
import au.iris.local.companion.VoiceMacroEngine
import au.iris.local.companion.canActivateCompanion3d
import au.iris.local.companion.cancelWatchQuickActionNotification
import au.iris.local.companion.isWithinQuietHours
import au.iris.local.companion.postWatchQuickActionNotification
import au.iris.local.companion.requestPauseTileRefresh
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.InstalledThemePackInfo
import au.iris.local.theme.IrisThemeComfortSettings
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.ThemePackManager
import au.iris.local.theme.resolveEffectiveAnimationLevel
import kotlinx.coroutines.delay
import au.iris.local.games.CalmFlashcardsStore
import au.iris.local.games.FlashcardDeck
import au.iris.local.briefing.ActRenewalTemplate
import au.iris.local.briefing.CrossAppRoutineEngine
import au.iris.local.briefing.CrossAppRoutinePlan
import au.iris.local.briefing.DailyBriefing
import au.iris.local.briefing.DailyBriefingEngine
import au.iris.local.eval.AdversarialEvalSuite
import au.iris.local.eval.EvalSuiteReport
import au.iris.local.eval.PersonalEvalSuite
import au.iris.local.eval.Phase1EvalRunner
import au.iris.local.media.VideoMomentTrimmer
import au.iris.local.online.SandboxedUrlSkillResult
import au.iris.local.online.SandboxedUrlSkillRunner
import au.iris.local.online.UrlSkillTemplate
import au.iris.local.llm.EngineState
import au.iris.local.llm.ImagePreprocessor
import au.iris.local.llm.LocalLlmManager
import au.iris.local.memory.BackgroundReindexScheduler
import au.iris.local.memory.EmbeddingGemma2Engine
import au.iris.local.memory.MemorySource
import au.iris.local.memory.NightlyBackupScheduler
import au.iris.local.memory.RankedMemoryResult
import au.iris.local.memory.ReindexStatus
import au.iris.local.memory.UnifiedMemoryIndex
import au.iris.local.model.ModelManager
import au.iris.local.model.ModelStatus
import au.iris.local.model.MoonshineVariant
import au.iris.local.model.VoiceModelManager
import au.iris.local.model.VoiceModelStatus
import au.iris.local.online.DailyUsageSnapshot
import au.iris.local.online.DriveSyncClient
import au.iris.local.online.FreeTierProvider
import au.iris.local.online.FreeTierUsageTracker
import au.iris.local.online.GeminiOnlineClient
import au.iris.local.online.GitHubMonitorClient
import au.iris.local.online.GitHubRepoStatus
import au.iris.local.online.ImprovementProposal
import au.iris.local.online.ImprovementProposalStore
import au.iris.local.online.ProposalStatus
import au.iris.local.online.WebResearchClient
import au.iris.local.online.WebpageFetchResult
import au.iris.local.online.WikipediaSummaryResult
import au.iris.local.life.AboutMeData
import au.iris.local.life.AboutMeProfile
import au.iris.local.life.AboutMeStore
import au.iris.local.life.AppointmentDraft
import au.iris.local.life.DailyCareEngine
import au.iris.local.life.DailyRoutineItem
import au.iris.local.life.DailyRoutineStore
import au.iris.local.life.GentleCatchUpDigest
import au.iris.local.life.RoutineKind
import au.iris.local.life.MealPlanEntry
import au.iris.local.life.PersonNote
import au.iris.local.life.SavedPlace
import au.iris.local.life.SavedPlacesStore
import au.iris.local.life.ShoppingAndMealStore
import au.iris.local.life.ShoppingItem
import au.iris.local.life.TravelMode
import au.iris.local.life.SmsCompanion
import au.iris.local.life.SmsDraftPreview
import au.iris.local.life.SmsReadResult
import au.iris.local.packs.OptionalMlPackId
import au.iris.local.packs.OptionalMlPackManager
import au.iris.local.packs.OptionalMlPackStatus
import au.iris.local.safety.PromptPolicy
import au.iris.local.security.BackupManager
import au.iris.local.security.MemoryItem
import au.iris.local.security.MemoryStore
import au.iris.local.security.SafeModeTracker
import au.iris.local.security.SecurePrefs
import au.iris.local.security.UserPreferences
import au.iris.local.security.VaultBackupPayload
import au.iris.local.system.DiagnosticsEvent
import au.iris.local.system.HeavyConsumer
import au.iris.local.system.MemoryBudgetManager
import au.iris.local.system.MemoryTransitionPlan
import au.iris.local.system.ReleaseUpdateInfo
import au.iris.local.system.UpdateChecker
import au.iris.local.system.appendDiagnosticsEvent
import au.iris.local.studio.AccessibilityPreviewMode
import au.iris.local.studio.AlbumCleanCandidate
import au.iris.local.studio.GenerativeRoute
import au.iris.local.studio.StudioAlbumCleaner
import au.iris.local.studio.StudioBenchmarkEngine
import au.iris.local.studio.StudioBenchmarkReport
import au.iris.local.studio.StudioCardTemplate
import au.iris.local.studio.StudioCollageAndCardEngine
import au.iris.local.studio.StudioCommandParser
import au.iris.local.studio.StudioEditStep
import au.iris.local.studio.StudioFilterPreset
import au.iris.local.studio.StudioGenerativeClient
import au.iris.local.studio.StudioHistoryStack
import au.iris.local.studio.StudioImageProcessor
import au.iris.local.studio.StudioPassportHelper
import au.iris.local.studio.StudioPresetStore
import au.iris.local.studio.StudioSavedPreset
import au.iris.local.studio.StudioSlideshowSlide
import au.iris.local.studio.StudioVoiceCommand
import au.iris.local.studio.StyleStrength
import au.iris.local.studio.selectGenerativeRoute
import au.iris.local.tools.DeviceControlExecutor
import au.iris.local.tools.LocalDocumentReader
import au.iris.local.tools.LocalReminder
import au.iris.local.tools.LocalReminderReceiver
import au.iris.local.tools.LocalReminderStore
import au.iris.local.tools.LocalSearchEngine
import au.iris.local.tools.LocalSearchResult
import au.iris.local.tools.LocalToolAction
import au.iris.local.tools.LocalToolExecutor
import au.iris.local.tools.LocalToolParser
import au.iris.local.tools.MarkdownExporter
import au.iris.local.tools.PendingDocumentAttachment
import au.iris.local.tools.QuickNote
import au.iris.local.tools.QuickNoteStore
import au.iris.local.tools.QuickPrompt
import au.iris.local.tools.QuickPromptStore
import au.iris.local.tools.ReminderScheduling
import au.iris.local.tools.ReminderTiming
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
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class AppSection {
    TODAY,
    CHAT,
    STUDIO,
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
    val imageFileName: String? = null,
    val sourceImageFileNameForOnline: String? = null,
)

data class PendingImageAttachment(
    val fileName: String,
    val filePath: String,
    val fineTextMode: Boolean = false,
    val sourceUri: Uri? = null,
    val tempCameraFilePath: String? = null,
)

data class PendingOnlineRequest(
    val prompt: String,
    val imageFileName: String? = null,
)

data class IrisUiState(
    val activeSection: AppSection = AppSection.TODAY,
    val showLowEnergyHome: Boolean = false,
    val showGroundingSheet: Boolean = false,
    val todaysOneThing: String = "",
    val prefs: UserPreferences = UserPreferences(),
    val modelStatus: ModelStatus = ModelStatus.NotInstalled(),
    val engineState: EngineState = EngineState.Idle,
    val activeChatId: String = UUID.randomUUID().toString(),
    val activeChatCreatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = defaultWelcomeMessages(),
    val chatArchive: List<ChatSummary> = emptyList(),
    val memoryItems: List<MemoryItem> = emptyList(),
    val isGenerating: Boolean = false,
    val isPreparingImage: Boolean = false,
    val pendingImage: PendingImageAttachment? = null,
    val isPreparingDocument: Boolean = false,
    val pendingDocument: PendingDocumentAttachment? = null,
    val isSyncingDrive: Boolean = false,
    val driveFallbackChat: Pair<String, String>? = null,
    val pendingOnlineRequest: PendingOnlineRequest? = null,
    val evalRunning: Boolean = false,
    val evalProgressText: String? = null,
    val evalReport: EvalSuiteReport? = null,
    val statusBanner: String? = null,
    val voiceModelStatus: VoiceModelStatus = VoiceModelStatus.NotDownloaded(),
    val selectedVoiceVariant: MoonshineVariant = MoonshineVariant.BASE_EN,
    val scribeState: ScribeState = ScribeState.Idle,
    val micLevel: Float = 0f,
    val pendingDictationText: String? = null,
    val isSpeaking: Boolean = false,
    val speakingMessageId: String? = null,
    val autoReadReplies: Boolean = false,
    val pendingToolAction: LocalToolAction? = null,
    val quickNotes: List<QuickNote> = emptyList(),
    val localReminders: List<LocalReminder> = emptyList(),
    val quickPrompts: List<QuickPrompt> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<LocalSearchResult> = emptyList(),
    val pendingQuickAction: String? = null,
    val freeInternalStorageBytes: Long = 0L,
    val studioOriginalBitmap: Bitmap? = null,
    val studioCurrentBitmap: Bitmap? = null,
    val studioEditSummary: String? = null,
    val studioSelectedPreset: StudioFilterPreset = StudioFilterPreset.NONE,
    val studioSelectedStrength: StyleStrength = StyleStrength.MEDIUM,
    val studioIsProcessing: Boolean = false,
    val studioIsCutoutPng: Boolean = false,
    val studioStripLocationData: Boolean = true,
    val studioCanUndo: Boolean = false,
    val studioCanRedo: Boolean = false,
    val studioShowKeepReview: Boolean = false,
    val studioSmartResultTitle: String? = null,
    val studioSmartResult: String? = null,
    val studioPendingGenerativeConsent: PendingStudioGenerativeRequest? = null,
    val studioGenerativeProgressLabel: String? = null,
    val studioAccessibilityPreviewMode: AccessibilityPreviewMode = AccessibilityPreviewMode.NORMAL,
    val studioSavedPresets: List<StudioSavedPreset> = emptyList(),
    val studioAlbumCleanCandidates: List<AlbumCleanCandidate> = emptyList(),
    val studioSlideshowSlides: List<StudioSlideshowSlide> = emptyList(),
    val showCompanionControlsSheet: Boolean = false,
    val showNotOkaySupportSheet: Boolean = false,
    val showWorkspaceHubSheet: Boolean = false,
    val isSyncingWorkspace: Boolean = false,
    val workspaceSyncStatus: String? = null,
    val queuedBridgeActionsCount: Int = 0,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val googleTasks: List<GoogleTaskItem> = emptyList(),
    val appointmentPrep: AppointmentPrepCard? = null,
    val calendarClashReport: CalendarClashReport? = null,
    val gmailSummaries: List<GmailSummaryItem> = emptyList(),
    val pendingEmailDraft: EmailDraftPreview? = null,
    val extractedBills: List<ExtractedBillOrReceipt> = emptyList(),
    val memorySearchQuery: String = "",
    val memorySearchResults: List<RankedMemoryResult> = emptyList(),
    val nightlyBackupEnabled: Boolean = false,
    val lastNightlyBackupMs: Long = 0L,
    val activityLog: List<ActivityLogEntry> = emptyList(),
    val moodCheckIns: List<MoodCheckIn> = emptyList(),
    val pendingVoiceMacro: VoiceMacro? = null,
    val screenBrightnessOverride: Float? = null,
    val showLifeAndWebHubSheet: Boolean = false,
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val mealPlan: List<MealPlanEntry> = emptyList(),
    val smsReadResult: SmsReadResult? = null,
    val smsStatusMessage: String? = null,
    val aboutMeData: AboutMeData = AboutMeData(),
    val isResearchingWeb: Boolean = false,
    val webResearchError: String? = null,
    val wikipediaResult: WikipediaSummaryResult? = null,
    val webpageResult: WebpageFetchResult? = null,
    val isFetchingGitHub: Boolean = false,
    val gitHubError: String? = null,
    val gitHubStatus: GitHubRepoStatus? = null,
    val usageSnapshot: DailyUsageSnapshot = DailyUsageSnapshot(dateYmd = "", counts = emptyMap()),
    val improvementProposals: List<ImprovementProposal> = emptyList(),
    val showBriefingAndExtrasSheet: Boolean = false,
    val dailyBriefing: DailyBriefing? = null,
    val briefingWeatherLoading: Boolean = false,
    val briefingFocusNote: String = "",
    val routinePlan: CrossAppRoutinePlan? = null,
    val urlSkillBusy: Boolean = false,
    val urlSkillResult: SandboxedUrlSkillResult? = null,
    val urlSkillError: String? = null,
    val videoTrimBusy: Boolean = false,
    val videoTrimStatus: String? = null,
    val personalEvalReport: EvalSuiteReport? = null,
    val adversarialEvalReport: EvalSuiteReport? = null,
    val savedPlaces: List<SavedPlace> = emptyList(),
    val flashcardDecks: List<FlashcardDeck> = emptyList(),
    val isSafeMode: Boolean = false,
    val showRecoverySheet: Boolean = false,
    val showGuidedSetup: Boolean = false,
    val availableUpdate: ReleaseUpdateInfo? = null,
    val showWhatsNew: Boolean = false,
    val dailyRoutines: List<DailyRoutineItem> = emptyList(),
    val gentleCatchUpDigest: GentleCatchUpDigest? = null,
    val pendingAppointmentDraft: AppointmentDraft? = null,
    val activeHeavyConsumer: HeavyConsumer = HeavyConsumer.NONE,
    val themeComfortSettings: IrisThemeComfortSettings = IrisThemeComfortSettings(),
    val optionalThemePacks: List<InstalledThemePackInfo> = emptyList(),
    val systemRemoveAnimations: Boolean = false,
    val showThemeStudioSheet: Boolean = false,
    val showDiagnosticsSheet: Boolean = false,
    val spikeDiagnostics: SpikeDiagnostics? = null,
    val lastUnloadedConsumer: String? = null,
    val diagnosticsEvents: List<DiagnosticsEvent> = emptyList(),
    val companionCelebrating: Boolean = false,
    val activeMoodReaction: ActiveMoodReaction? = null,
    val showMeHowGuide: ShowMeHowGuide? = null,
    val walkthroughState: WalkthroughState = WalkthroughState(),
    val showMlPacksSheet: Boolean = false,
    val mlPackStatuses: List<OptionalMlPackStatus> = emptyList(),
    val totalMlPackMb: Double = 0.0,
    val busyMlPackId: OptionalMlPackId? = null,
    val reindexStatus: ReindexStatus = ReindexStatus(0L, 0, "Built-in 256-dim Subword (0 MB)"),
    val reindexBusy: Boolean = false,
    val benchmarkReport: StudioBenchmarkReport? = null,
    val benchmarkBusy: Boolean = false,
    val companion3dPreviewActive: Boolean = false,
    val headerCompanion3dPausedForGemma: Boolean = false,
    val companion3dResumeAfterGemma: Boolean = false,
    val companion3dMemoryCheckNonce: Long = 0L,
    val companion3dStatusMessage: String? = null,
) {
    val effectiveAnimationLevel: AnimationLevel
        get() = resolveEffectiveAnimationLevel(
            setting = themeComfortSettings.animationLevel,
            systemRemoveAnimations = systemRemoveAnimations,
            isLowEnergyMode = prefs.lowEnergyMode,
            isSafeMode = isSafeMode,
        )

    val groundingSheetVisible: Boolean
        get() = showGroundingSheet

    val isHeaderCompanion3dActive: Boolean
        get() = themeComfortSettings.activeTheme == IrisThemeId.LITTLE_VIKING &&
            themeComfortSettings.companion3dConfig.enabled &&
            themeComfortSettings.companionVisible &&
            !themeComfortSettings.companionSilenced &&
            !prefs.lowEnergyMode &&
            effectiveAnimationLevel != AnimationLevel.OFF &&
            !headerCompanion3dPausedForGemma

    val companionState: CompanionState
        get() {
            val quietNow = isWithinQuietHours(
                currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                startHour = prefs.quietHoursStartHour,
                endHour = prefs.quietHoursEndHour,
            )
            return when {
                scribeState is ScribeState.Listening -> CompanionState.LISTENING
                isSpeaking && !themeComfortSettings.companionSilenced -> CompanionState.TALKING
                companionCelebrating -> CompanionState.CELEBRATING
                isGenerating || evalRunning -> CompanionState.THINKING
                quietNow || themeComfortSettings.activeTheme == IrisThemeId.NIGHT_SKY -> CompanionState.SLEEPY
                else -> CompanionState.IDLE
            }
        }
}

data class PendingStudioGenerativeRequest(
    val route: GenerativeRoute,
    val prompt: String,
    val isEdit: Boolean,
)

private fun defaultWelcomeMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        role = ChatRole.ASSISTANT,
        text = "Hello. Iris Local keeps your conversation on this phone. Open Model Setup whenever you are ready to load Gemma 4 E2B, or tap Grounding for an instant calm anchor.",
        backendBadge = "On-device companion",
    )
)

internal fun resetStateForNewChat(
    current: IrisUiState,
    newChatId: String = UUID.randomUUID().toString(),
    nowMs: Long = System.currentTimeMillis(),
): IrisUiState {
    return current.copy(
        activeChatId = newChatId,
        activeChatCreatedAt = nowMs,
        messages = defaultWelcomeMessages(),
        isGenerating = false,
        pendingImage = null,
        isPreparingDocument = false,
        pendingDocument = null,
        pendingDictationText = null,
        pendingOnlineRequest = null,
        pendingToolAction = null,
        driveFallbackChat = null,
        statusBanner = null,
        engineState = if (current.engineState is EngineState.Error) EngineState.Idle else current.engineState,
    )
}

class IrisViewModel(application: Application) : AndroidViewModel(application) {
    private val securePrefs = SecurePrefs(application)
    private val chatHistoryStore = ChatHistoryStore(application)
    private val memoryStore = MemoryStore(application)
    private val quickNoteStore = QuickNoteStore(application)
    private val localReminderStore = LocalReminderStore(application)
    private val quickPromptStore = QuickPromptStore(application)
    private val backupManager = BackupManager(
        application,
        securePrefs,
        chatHistoryStore,
        memoryStore,
        quickNoteStore,
        localReminderStore,
    )
    private val modelManager = ModelManager.getInstance(application)
    private val voiceModelManager = VoiceModelManager(application)
    private val audioScribe = OfflineAudioScribe(voiceModelManager)
    private val voiceSpeaker = IrisVoiceSpeaker(application)
    private val llmManager = LocalLlmManager(application)
    private val geminiClient = GeminiOnlineClient()
    private val driveSyncClient = DriveSyncClient()
    private val bridgeClient = BridgeClient()
    private val workspaceCacheStore = WorkspaceCacheStore(application)
    private val offlineBridgeQueue = OfflineBridgeQueue(application)
    private val unifiedMemoryIndex = UnifiedMemoryIndex(application)
    private val evalRunner = Phase1EvalRunner()
    private val activityLogStore = ActivityLogStore(application)
    private val moodCheckInStore = MoodCheckInStore(application)
    private val shoppingAndMealStore = ShoppingAndMealStore(application)
    private val aboutMeStore = AboutMeStore(application)
    private val savedPlacesStore = SavedPlacesStore(application)
    private val calmFlashcardsStore = CalmFlashcardsStore(application)
    private val dailyRoutineStore = DailyRoutineStore(application)
    private val themePackManager = ThemePackManager(application)
    private val mlPackManager = OptionalMlPackManager(application)
    private val usageTracker = FreeTierUsageTracker(application)
    private val proposalStore = ImprovementProposalStore(application)
    private val deviceControlExecutor = DeviceControlExecutor(application) { brightness ->
        _uiState.update { it.copy(screenBrightnessOverride = brightness) }
    }
    private val localToolExecutor = LocalToolExecutor(
        context = application,
        quickNoteStore = quickNoteStore,
        localReminderStore = localReminderStore,
        deviceControlExecutor = deviceControlExecutor,
    )

    private var generationJob: Job? = null
    private var searchJob: Job? = null
    private var studioOnlineJob: Job? = null
    private var moodReactionClearJob: Job? = null
    private var companionCelebrationJob: Job? = null
    private var lastMoodReactionAtMs: Long = Long.MIN_VALUE
    private var moodReactionNonce: Long = 0L
    private var studioHistory: StudioHistoryStack<StudioBitmapSnapshot>? = null
    private var lastGemmaReleaseNote: String? = null

    private data class StudioBitmapSnapshot(
        val bitmap: Bitmap,
        val step: StudioEditStep,
        val isCutoutPng: Boolean = false,
        val preset: StudioFilterPreset = StudioFilterPreset.NONE,
    )

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<IrisUiState> = _uiState.asStateFlow()

    private fun buildInitialState(): IrisUiState {
        val app = getApplication<Application>()
        val prefs = securePrefs.loadPreferences()
        val safeMode = SafeModeTracker.recordStartupBegan(app)
        val guidedDone = app.getSharedPreferences("iris_guided_setup", Context.MODE_PRIVATE)
            .getBoolean("guided_setup_done", false)
        val showWhatsNew = UpdateChecker.shouldShowWhatsNew(
            UpdateChecker.readLastSeenVersion(app),
            BuildConfig.VERSION_NAME,
        )
        val archive = chatHistoryStore.loadIndex()
        val latest = archive.firstOrNull()
        val initialMessages = if (latest != null) {
            chatHistoryStore.loadChat(latest.id) ?: defaultWelcomeMessages()
        } else {
            defaultWelcomeMessages()
        }
        val savedWalkthrough = WalkthroughState.restore(
            progress = WalkthroughProgressCodec.decode(securePrefs.loadWalkthroughProgressRaw()),
        )
        return IrisUiState(
            prefs = prefs,
            modelStatus = modelManager.status.value,
            voiceModelStatus = voiceModelManager.status.value,
            selectedVoiceVariant = voiceModelManager.selectedVariant.value,
            showLowEnergyHome = prefs.lowEnergyMode,
            activeChatId = latest?.id ?: UUID.randomUUID().toString(),
            activeChatCreatedAt = latest?.createdAt ?: System.currentTimeMillis(),
            messages = initialMessages,
            chatArchive = archive,
            memoryItems = memoryStore.loadAll(),
            quickNotes = quickNoteStore.loadAll(),
            localReminders = localReminderStore.loadAll(),
            quickPrompts = quickPromptStore.loadAll(),
            autoReadReplies = prefs.autoReadRepliesAloud,
            freeInternalStorageBytes = queryFreeInternalStorageBytes(),
            studioSavedPresets = StudioPresetStore.loadPresets(getApplication()),
            activityLog = activityLogStore.loadAll(),
            moodCheckIns = moodCheckInStore.loadAll(),
            savedPlaces = savedPlacesStore.loadAll(),
            flashcardDecks = calmFlashcardsStore.loadDecks(),
            isSafeMode = safeMode,
            showGuidedSetup = !guidedDone && !safeMode,
            showWhatsNew = showWhatsNew,
            dailyRoutines = dailyRoutineStore.loadAll(),
            themeComfortSettings = themePackManager.loadComfortSettings(),
            optionalThemePacks = themePackManager.listOptionalPackStatuses(),
            systemRemoveAnimations = readSystemRemoveAnimations(app),
            mlPackStatuses = mlPackManager.listPackStatuses(),
            totalMlPackMb = mlPackManager.totalInstalledPackMb(),
            reindexStatus = BackgroundReindexScheduler.getLastReindexStatus(app),
            walkthroughState = savedWalkthrough,
            spikeDiagnostics = SpikeDiagnosticsStore.current,
        )
    }

    init {
        BackgroundReindexScheduler.scheduleChargingOnlyReindex(application)
        llmManager.onEngineUnloaded = {
            var resume = false
            var wasReady = false
            _uiState.update { state ->
                resume = state.companion3dResumeAfterGemma
                wasReady = state.engineState is EngineState.Ready
                val next = if (wasReady) {
                    state.copy(engineState = EngineState.Idle)
                } else {
                    state
                }
                val clearedConsumer = if (next.activeHeavyConsumer == HeavyConsumer.GEMMA_LLM) {
                    next.copy(activeHeavyConsumer = HeavyConsumer.NONE)
                } else {
                    next
                }
                clearedConsumer.copy(
                    headerCompanion3dPausedForGemma = false,
                    companion3dResumeAfterGemma = false,
                    companion3dMemoryCheckNonce = clearedConsumer.companion3dMemoryCheckNonce + 1L,
                )
            }
            if (wasReady) {
                recordDiagnosticsEvent("Gemma unloaded")
            }
            if (resume) {
                recordDiagnosticsEvent("3D companion resumed")
            }
            if (resume) previewCompanion3d()
        }
        viewModelScope.launch {
            voiceModelManager.status.collect { voiceStatus ->
                _uiState.update { it.copy(voiceModelStatus = voiceStatus) }
            }
        }
        viewModelScope.launch {
            voiceModelManager.selectedVariant.collect { variant ->
                _uiState.update { it.copy(selectedVoiceVariant = variant) }
            }
        }
        viewModelScope.launch {
            audioScribe.state.collect { scribeState ->
                _uiState.update { it.copy(scribeState = scribeState) }
            }
        }
        viewModelScope.launch {
            audioScribe.micLevel.collect { level ->
                _uiState.update { it.copy(micLevel = level) }
            }
        }
        viewModelScope.launch {
            voiceSpeaker.isSpeaking.collect { speaking ->
                _uiState.update { it.copy(isSpeaking = speaking) }
            }
        }
        viewModelScope.launch {
            voiceSpeaker.speakingMessageId.collect { msgId ->
                _uiState.update { it.copy(speakingMessageId = msgId) }
            }
        }
        viewModelScope.launch {
            SpikeDiagnosticsStore.latest.collect { diagnostics ->
                _uiState.update { it.copy(spikeDiagnostics = diagnostics) }
            }
        }
        if (!_uiState.value.isSafeMode) {
            val app = getApplication<Application>()
            val lastCheck = UpdateChecker.readLastCheckedMs(app)
            if (UpdateChecker.shouldCheckForUpdates(lastCheck, System.currentTimeMillis())) {
                viewModelScope.launch {
                    UpdateChecker.markCheckedNow(app)
                    UpdateChecker.fetchLatestGitHubRelease(BuildConfig.VERSION_NAME)
                        .onSuccess { release ->
                            if (release != null) {
                                _uiState.update { it.copy(availableUpdate = release) }
                            }
                        }
                }
            }
        }
        viewModelScope.launch {
            modelManager.status.collect { status ->
                _uiState.update { state ->
                    val nextEngineState = if (status !is ModelStatus.Ready && state.engineState is EngineState.Ready) {
                        EngineState.Idle
                    } else {
                        state.engineState
                    }
                    state.copy(
                        modelStatus = status,
                        engineState = nextEngineState,
                    )
                }
            }
        }
    }

    private fun persistActiveChatAsync() {
        val snapshot = _uiState.value
        val hasUserMessage = snapshot.messages.any { it.role == ChatRole.USER }
        val alreadyArchived = snapshot.chatArchive.any { it.id == snapshot.activeChatId }
        if (!hasUserMessage && !alreadyArchived) return
        viewModelScope.launch(Dispatchers.IO) {
            chatHistoryStore.saveChat(
                chatId = snapshot.activeChatId,
                messages = snapshot.messages,
                createdAt = snapshot.activeChatCreatedAt,
            )
            val refreshed = chatHistoryStore.loadIndex()
            _uiState.update { it.copy(chatArchive = refreshed) }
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
        if (section == AppSection.CHAT) {
            onWalkthroughEvent(WalkthroughEvent.TALK_OPENED)
        } else if (section != AppSection.TODAY) {
            cancelWalkthrough()
        }
    }

    fun openLowEnergyTalk() {
        _uiState.update {
            it.copy(
                activeSection = AppSection.CHAT,
                showLowEnergyHome = false,
            )
        }
        onWalkthroughEvent(WalkthroughEvent.TALK_OPENED)
    }

    fun openLowEnergyHome() {
        _uiState.update {
            it.copy(
                activeSection = AppSection.CHAT,
                showLowEnergyHome = true,
            )
        }
    }

    fun triggerQuickAction(action: String) {
        _uiState.update { it.copy(pendingQuickAction = action) }
    }

    fun consumeQuickAction() {
        _uiState.update { it.copy(pendingQuickAction = null) }
    }

    fun setGroundingSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showGroundingSheet = visible) }
        if (visible) {
            onWalkthroughEvent(WalkthroughEvent.GROUNDING_STARTED)
        }
    }

    fun toggleLowEnergyMode() {
        val next = !_uiState.value.prefs.lowEnergyMode
        securePrefs.saveLowEnergyMode(next)
        if (next) {
            voiceSpeaker.stop()
        }
        onWalkthroughEvent(WalkthroughEvent.LOW_ENERGY_TOGGLED)
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(lowEnergyMode = next),
                showLowEnergyHome = if (next) true else false,
                activeSection = if (next) AppSection.CHAT else state.activeSection,
                companion3dPreviewActive = if (next) false else state.companion3dPreviewActive,
                headerCompanion3dPausedForGemma = if (next) false else state.headerCompanion3dPausedForGemma,
                companion3dResumeAfterGemma = if (next) false else state.companion3dResumeAfterGemma,
                companion3dMemoryCheckNonce = state.companion3dMemoryCheckNonce + 1L,
                activeHeavyConsumer = if (next && state.activeHeavyConsumer == HeavyConsumer.COMPANION_3D) {
                    HeavyConsumer.NONE
                } else {
                    state.activeHeavyConsumer
                },
            )
        }
        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready != null && !_uiState.value.isGenerating) {
            val thinking = _uiState.value.prefs.thinkingEnabled && !next
            llmManager.resetConversation(
                systemPrompt = buildCurrentSystemPrompt(next),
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
                systemPrompt = buildCurrentSystemPrompt(_uiState.value.prefs.lowEnergyMode),
                thinkingEnabled = effectiveThinking,
            )
        }
    }

    fun setAutoReadRepliesAloud(enabled: Boolean) {
        securePrefs.saveAutoReadRepliesAloud(enabled)
        if (!enabled) {
            voiceSpeaker.stop()
        }
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(autoReadRepliesAloud = enabled),
                autoReadReplies = enabled,
            )
        }
    }

    fun setPreferGpuBackend(preferGpu: Boolean) {
        securePrefs.savePreferGpuBackend(preferGpu)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(preferGpuBackend = preferGpu))
        }
        if (!_uiState.value.isGenerating) {
            viewModelScope.launch {
                llmManager.release()
                _uiState.update { state ->
                    val base = if (state.engineState is EngineState.Ready) {
                        state.copy(engineState = EngineState.Idle)
                    } else {
                        state
                    }
                    base.copy(
                        headerCompanion3dPausedForGemma = false,
                        companion3dMemoryCheckNonce = base.companion3dMemoryCheckNonce + 1L,
                    )
                }
            }
        }
    }

    fun onSystemMemoryTrim(@Suppress("UNUSED_PARAMETER") level: Int) {
        if (_uiState.value.isGenerating) return
        viewModelScope.launch {
            llmManager.release()
            _uiState.update { state ->
                val base = if (state.engineState is EngineState.Ready) {
                    state.copy(engineState = EngineState.Idle)
                } else {
                    state
                }
                base.copy(
                    headerCompanion3dPausedForGemma = false,
                    companion3dMemoryCheckNonce = base.companion3dMemoryCheckNonce + 1L,
                )
            }
        }
    }

    fun toggleSpeakMessage(message: ChatMessage) {
        val currentlySpeakingThis = _uiState.value.isSpeaking &&
            _uiState.value.speakingMessageId == message.id
        if (currentlySpeakingThis) {
            voiceSpeaker.stop()
        } else {
            voiceSpeaker.speak(message.text, message.id)
        }
    }

    fun stopSpeaking() {
        voiceSpeaker.stop()
    }

    fun selectVoiceVariant(variant: MoonshineVariant) {
        audioScribe.cancel()
        voiceModelManager.selectVariant(variant)
    }

    fun startVoiceModelDownload() {
        voiceModelManager.startDownload()
    }

    fun cancelVoiceModelDownload() {
        voiceModelManager.cancelDownload()
    }

    fun deleteVoiceModel() {
        audioScribe.cancel()
        voiceModelManager.deleteVoiceModel()
        _uiState.update {
            it.copy(statusBanner = "Offline voice model removed from internal storage.")
        }
    }

    fun startOfflineDictation() {
        if (_uiState.value.isGenerating) return
        val started = audioScribe.startListening { result ->
            handleScribeResult(result)
        }
        if (!started) {
            _uiState.update {
                it.copy(statusBanner = "Could not start microphone capture. Check audio permission.")
            }
        }
    }

    fun stopOfflineDictation() {
        viewModelScope.launch {
            val result = audioScribe.stopAndTranscribe()
            handleScribeResult(result)
        }
    }

    private fun handleScribeResult(result: ScribeResult) {
        val notice = when {
            result.errorMessage != null -> result.errorMessage
            result.cappedAtMaxDuration -> "Stopped at ${OfflineAudioScribe.MAX_CLIP_SECONDS} seconds to keep memory light."
            else -> null
        }
        val spoken = result.text.trim()
        if (spoken.isNotEmpty() && _uiState.value.pendingToolAction != null) {
            handleVoiceConfirmation(spoken)
            if (notice != null) {
                _uiState.update { it.copy(statusBanner = notice) }
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                pendingDictationText = spoken.takeIf { it.isNotEmpty() } ?: state.pendingDictationText,
                statusBanner = notice ?: state.statusBanner,
            )
        }
    }

    fun clearPendingDictationText() {
        _uiState.update { it.copy(pendingDictationText = null) }
    }

    fun translateTextOffline(sourceText: String, targetLanguage: String) {
        val cleaned = sourceText.trim()
        if (cleaned.isEmpty() || _uiState.value.isGenerating) return
        val prompt = "Translate the following text into $targetLanguage. " +
            "Keep the tone natural and accurate, and reply with only the translation:\n\n$cleaned"
        sendLocalMessage(prompt)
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
        val preview = securePrefs.getGeminiApiKeyPreview()
        val hasKey = preview != null
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(
                    hasGeminiKey = hasKey,
                    geminiKeyPreview = preview,
                ),
                statusBanner = if (hasKey) "Gemini API key saved securely on this device. " + au.iris.local.system.SamsungBatteryGuide.GEMINI_FREE_TIER_NOTE else "Gemini API key cleared.",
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
                    headerCompanion3dPausedForGemma = false,
                    companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                    statusBanner = "Local model weights removed from internal storage.",
                )
            }
        }
    }

    fun warmUpEngine(modelPath: String) {
        if (_uiState.value.engineState is EngineState.Loading) return
        viewModelScope.launch {
            prepareHeavyConsumer(HeavyConsumer.GEMMA_LLM)
            _uiState.update { it.copy(engineState = EngineState.Loading("Loading Gemma 4 E2B...")) }
            val prefs = _uiState.value.prefs
            val result = llmManager.ensureLoaded(
                modelPath = modelPath,
                systemPrompt = buildCurrentSystemPrompt(prefs.lowEnergyMode),
                thinkingEnabled = prefs.thinkingEnabled && !prefs.lowEnergyMode,
                preferGpu = prefs.preferGpuBackend,
            )
            _uiState.update {
                it.copy(
                    engineState = result,
                    headerCompanion3dPausedForGemma = if (result is EngineState.Error) false else it.headerCompanion3dPausedForGemma,
                    companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                )
            }
            if (result is EngineState.Ready) {
                recordDiagnosticsEvent("Gemma loaded (${result.backendLabel})")
            }
        }
    }

    fun attachImageFromUri(uri: Uri, tempCameraFilePath: String? = null) {
        if (_uiState.value.isPreparingImage || _uiState.value.isGenerating) return
        val previous = _uiState.value.pendingImage
        _uiState.update { it.copy(isPreparingImage = true, statusBanner = null) }
        viewModelScope.launch {
            if (tempCameraFilePath != null) {
                prepareHeavyConsumer(HeavyConsumer.CAMERA)
            }
            val result = withContext(Dispatchers.IO) {
                ImagePreprocessor.preprocessToPrivateJpeg(
                    context = getApplication(),
                    sourceUri = uri,
                    fineTextMode = false,
                )
            }
            result.onSuccess { processed ->
                withContext(Dispatchers.IO) {
                    if (previous != null) {
                        ImagePreprocessor.deleteChatImage(getApplication(), previous.fileName)
                        deleteTempFileQuietly(previous.tempCameraFilePath)
                    }
                }
                _uiState.update {
                    it.copy(
                        isPreparingImage = false,
                        pendingImage = PendingImageAttachment(
                            fileName = processed.fileName,
                            filePath = processed.file.absolutePath,
                            fineTextMode = false,
                            sourceUri = uri,
                            tempCameraFilePath = tempCameraFilePath,
                        ),
                    )
                }
            }.onFailure { err ->
                withContext(Dispatchers.IO) {
                    deleteTempFileQuietly(tempCameraFilePath)
                }
                _uiState.update {
                    it.copy(
                        isPreparingImage = false,
                        statusBanner = "Could not prepare that photo: ${err.message ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun togglePendingImageFineText() {
        val current = _uiState.value.pendingImage ?: return
        if (_uiState.value.isPreparingImage || _uiState.value.isGenerating) return
        val nextFineText = !current.fineTextMode
        val sourceUri = current.sourceUri
        if (sourceUri == null) {
            _uiState.update { it.copy(pendingImage = current.copy(fineTextMode = nextFineText)) }
            return
        }
        _uiState.update { it.copy(isPreparingImage = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ImagePreprocessor.preprocessToPrivateJpeg(
                    context = getApplication(),
                    sourceUri = sourceUri,
                    fineTextMode = nextFineText,
                )
            }
            result.onSuccess { processed ->
                withContext(Dispatchers.IO) {
                    ImagePreprocessor.deleteChatImage(getApplication(), current.fileName)
                }
                _uiState.update {
                    it.copy(
                        isPreparingImage = false,
                        pendingImage = current.copy(
                            fileName = processed.fileName,
                            filePath = processed.file.absolutePath,
                            fineTextMode = nextFineText,
                        ),
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPreparingImage = false,
                        statusBanner = "Could not adjust photo detail: ${err.message ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun clearPendingImage() {
        val current = _uiState.value.pendingImage ?: return
        _uiState.update { it.copy(pendingImage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            ImagePreprocessor.deleteChatImage(getApplication(), current.fileName)
            deleteTempFileQuietly(current.tempCameraFilePath)
        }
    }

    fun attachDocumentFromUri(uri: Uri) {
        if (_uiState.value.isPreparingDocument || _uiState.value.isGenerating) return
        val previous = _uiState.value.pendingDocument
        _uiState.update { it.copy(isPreparingDocument = true, statusBanner = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                LocalDocumentReader.readFromUri(getApplication(), uri)
            }
            result.onSuccess { doc ->
                withContext(Dispatchers.IO) {
                    LocalDocumentReader.deleteTempRenderedFile(previous?.renderedImagePath)
                    val summaryText = doc.extractedText.orEmpty().trim()
                    if (summaryText.isNotEmpty()) {
                        unifiedMemoryIndex.upsert(
                            id = "doc_${doc.fileName.lowercase()}",
                            source = MemorySource.DOCUMENT,
                            title = doc.fileName,
                            body = summaryText,
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isPreparingDocument = false,
                        pendingDocument = doc,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPreparingDocument = false,
                        statusBanner = "Could not read that document: ${err.message ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun clearPendingDocument() {
        val current = _uiState.value.pendingDocument ?: return
        _uiState.update { it.copy(pendingDocument = null) }
        viewModelScope.launch(Dispatchers.IO) {
            LocalDocumentReader.deleteTempRenderedFile(current.renderedImagePath)
        }
    }

    private fun deleteTempFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { java.io.File(path).delete() }
    }

    fun sendLocalMessage(rawInput: String) {
        if (_uiState.value.isGenerating || _uiState.value.isPreparingImage || _uiState.value.isPreparingDocument) return
        val attachment = _uiState.value.pendingImage
        val docAttachment = _uiState.value.pendingDocument
        val rawTrimmed = rawInput.trim()
        if (rawTrimmed.isEmpty() && attachment == null && docAttachment == null) return
        val input = when {
            rawTrimmed.isNotEmpty() -> rawTrimmed
            docAttachment != null -> DEFAULT_DOCUMENT_PROMPT
            else -> DEFAULT_IMAGE_PROMPT
        }
        val displayUserText = if (docAttachment != null) {
            "$input\n\n[Document: ${docAttachment.fileName}]"
        } else {
            input
        }

        val lowEnergy = _uiState.value.prefs.lowEnergyMode
        val userMsg = ChatMessage(
            role = ChatRole.USER,
            text = displayUserText,
            sourcePromptForOnline = input,
            imageFileName = attachment?.fileName,
            sourceImageFileNameForOnline = attachment?.fileName,
        )

        if (attachment != null) {
            _uiState.update { it.copy(pendingImage = null) }
            viewModelScope.launch(Dispatchers.IO) {
                deleteTempFileQuietly(attachment.tempCameraFilePath)
            }
        }
        if (docAttachment != null) {
            _uiState.update { it.copy(pendingDocument = null) }
        }

        val safety = PromptPolicy.evaluateSafetyBoundary(input)
        if (safety.blocked && safety.safeResponse != null) {
            LocalDocumentReader.deleteTempRenderedFile(docAttachment?.renderedImagePath)
            val guardReply = ChatMessage(
                role = ChatRole.ASSISTANT,
                text = safety.safeResponse,
                backendBadge = "Local safety guard",
            )
            _uiState.update { state ->
                state.copy(messages = state.messages + userMsg + guardReply)
            }
            persistActiveChatAsync()
            return
        }

        if (attachment == null && docAttachment == null) {
            val matchedMacro = VoiceMacroEngine.matchMacro(input)
            if (matchedMacro != null) {
                handleMatchedVoiceMacro(userMsg, matchedMacro)
                return
            }
            val toolAction = LocalToolParser.parse(input)
            if (toolAction != null) {
                handleMatchedToolAction(userMsg, toolAction)
                return
            }
        }

        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready == null) {
            LocalDocumentReader.deleteTempRenderedFile(docAttachment?.renderedImagePath)
            val notice = ChatMessage(
                role = ChatRole.NOTICE,
                text = "Gemma 4 E2B is not installed yet. Open Model Setup to download over Wi-Fi or import a .litertlm file from Downloads. You can also tap Ask Gemini (online) below if you saved an API key.",
                sourcePromptForOnline = input,
                sourceImageFileNameForOnline = attachment?.fileName,
            )
            _uiState.update { state ->
                state.copy(messages = state.messages + userMsg + notice)
            }
            persistActiveChatAsync()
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
            sourceImageFileNameForOnline = attachment?.fileName,
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMsg + placeholderReply,
                isGenerating = true,
            )
        }

        generationJob = viewModelScope.launch {
            val systemPrompt = buildCurrentSystemPrompt(lowEnergy)
            val thinking = _uiState.value.prefs.thinkingEnabled && !lowEnergy
            val recallSnippets = withContext(Dispatchers.IO) {
                chatHistoryStore.recallRelevantSnippets(
                    query = input,
                    excludeChatId = _uiState.value.activeChatId,
                    maxResults = 2,
                )
            }
            val basePrompt = if (docAttachment?.extractedText != null) {
                buildString {
                    appendLine(docAttachment.extractedText)
                    appendLine()
                    append("User request: ").append(input)
                }
            } else {
                input
            }
            val promptForModel = if (recallSnippets.isEmpty()) {
                basePrompt
            } else {
                buildString {
                    appendLine("[Context from earlier archived chats:")
                    for (item in recallSnippets) {
                        appendLine("- \"${item.chatTitle}\": ${item.snippet}")
                    }
                    appendLine("]")
                    appendLine()
                    append("User: ").append(basePrompt)
                }
            }
            val effectiveImagePath = docAttachment?.renderedImagePath ?: attachment?.filePath
            val textBuffer = StringBuilder()
            val thoughtBuffer = StringBuilder()
            var backendUsed = "On-device"
            try {
                val wasEngineReadyBeforeReply = _uiState.value.engineState is EngineState.Ready
                if (!wasEngineReadyBeforeReply) {
                    prepareHeavyConsumer(HeavyConsumer.GEMMA_LLM)
                }
                if (_uiState.value.engineState !is EngineState.Ready) {
                    _uiState.update { it.copy(engineState = EngineState.Loading("Preparing local model...")) }
                }
                llmManager.streamReply(
                    modelPath = ready.modelPath,
                    prompt = promptForModel,
                    systemPrompt = systemPrompt,
                    thinkingEnabled = thinking,
                    lowEnergyMode = lowEnergy,
                    imagePath = effectiveImagePath,
                    preferGpu = _uiState.value.prefs.preferGpuBackend,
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
                val freeRamAfterReply = MemoryBudgetManager.readAvailableRamMb(getApplication())
                val resolvedBackend = backendUsed.removePrefix("On-device · ")
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        engineState = EngineState.Ready(ready.modelPath, resolvedBackend),
                        headerCompanion3dPausedForGemma = freeRamAfterReply < MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB &&
                            (it.isHeaderCompanion3dActive || it.headerCompanion3dPausedForGemma),
                        companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                    )
                }
                if (!wasEngineReadyBeforeReply) {
                    recordDiagnosticsEvent("Gemma loaded ($resolvedBackend)")
                }
                if (_uiState.value.prefs.autoReadRepliesAloud && !lowEnergy) {
                    voiceSpeaker.speak(finalText, replyId)
                }
                evaluateAndDispatchMoodReaction(replyText = finalText)
                persistActiveChatAsync()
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
                persistActiveChatAsync()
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
                        headerCompanion3dPausedForGemma = false,
                        companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                    )
                }
                persistActiveChatAsync()
            } finally {
                LocalDocumentReader.deleteTempRenderedFile(docAttachment?.renderedImagePath)
            }
        }
    }

    fun stopGenerating() {
        llmManager.cancelGeneration()
        generationJob?.cancel()
    }

    fun clearConversation() {
        startNewChat()
    }

    fun startNewChat() {
        stopGenerating()
        clearPendingImage()
        clearPendingDocument()
        val currentState = _uiState.value
        val hasUserMessage = currentState.messages.any { it.role == ChatRole.USER }
        val alreadyArchived = currentState.chatArchive.any { it.id == currentState.activeChatId }
        val lowEnergy = currentState.prefs.lowEnergyMode
        val thinking = currentState.prefs.thinkingEnabled && !lowEnergy
        llmManager.resetConversation(
            systemPrompt = buildCurrentSystemPrompt(lowEnergy),
            thinkingEnabled = thinking,
        )

        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            resetStateForNewChat(state, newChatId = newId, nowMs = now)
        }

        viewModelScope.launch(Dispatchers.IO) {
            var archivedSummary: ChatSummary? = null
            if (hasUserMessage || alreadyArchived) {
                archivedSummary = chatHistoryStore.saveChat(
                    chatId = currentState.activeChatId,
                    messages = currentState.messages,
                    createdAt = currentState.activeChatCreatedAt,
                )
            }
            val refreshed = chatHistoryStore.loadIndex()
            _uiState.update {
                it.copy(chatArchive = refreshed)
            }
            if (archivedSummary != null) {
                autoSyncChatIfEnabled(archivedSummary.id)
            }
        }
    }

    fun openArchivedChat(chatId: String) {
        if (chatId == _uiState.value.activeChatId) return
        stopGenerating()
        clearPendingImage()
        val currentState = _uiState.value

        viewModelScope.launch(Dispatchers.IO) {
            var archivedSummary: ChatSummary? = null
            if (currentState.messages.any { it.role == ChatRole.USER } ||
                currentState.chatArchive.any { it.id == currentState.activeChatId }
            ) {
                archivedSummary = chatHistoryStore.saveChat(
                    chatId = currentState.activeChatId,
                    messages = currentState.messages,
                    createdAt = currentState.activeChatCreatedAt,
                )
            }

            val loaded = chatHistoryStore.loadChat(chatId)
            if (loaded == null) {
                withContext(Dispatchers.Main) {
                    showBanner("Could not load that conversation.")
                }
                return@launch
            }
            val refreshedIndex = chatHistoryStore.loadIndex()
            val summary = refreshedIndex.firstOrNull { it.id == chatId }
            val lowEnergy = currentState.prefs.lowEnergyMode
            val thinking = currentState.prefs.thinkingEnabled && !lowEnergy
            llmManager.resetConversation(
                systemPrompt = buildCurrentSystemPrompt(lowEnergy),
                thinkingEnabled = thinking,
            )

            _uiState.update {
                it.copy(
                    activeChatId = chatId,
                    activeChatCreatedAt = summary?.createdAt ?: System.currentTimeMillis(),
                    messages = loaded,
                    chatArchive = refreshedIndex,
                    isGenerating = false,
                )
            }
            if (archivedSummary != null) {
                autoSyncChatIfEnabled(archivedSummary.id)
            }
        }
    }

    fun deleteArchivedChat(chatId: String) {
        val deletingActive = chatId == _uiState.value.activeChatId
        if (deletingActive) {
            stopGenerating()
            clearPendingImage()
            val lowEnergy = _uiState.value.prefs.lowEnergyMode
            val thinking = _uiState.value.prefs.thinkingEnabled && !lowEnergy
            llmManager.resetConversation(
                systemPrompt = buildCurrentSystemPrompt(lowEnergy),
                thinkingEnabled = thinking,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            chatHistoryStore.deleteChat(chatId)
            val refreshed = chatHistoryStore.loadIndex()
            _uiState.update { state ->
                if (deletingActive) {
                    state.copy(
                        activeChatId = UUID.randomUUID().toString(),
                        activeChatCreatedAt = System.currentTimeMillis(),
                        messages = defaultWelcomeMessages(),
                        chatArchive = refreshed,
                        isGenerating = false,
                    )
                } else {
                    state.copy(chatArchive = refreshed)
                }
            }
        }
    }

    fun buildChatExportContentAsync(
        chatId: String?,
        encrypted: Boolean,
        password: String = "",
        onReady: (Pair<String, String>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = buildChatExportContent(chatId, encrypted, password)
            withContext(Dispatchers.Main) {
                onReady(result)
            }
        }
    }

    fun buildChatExportContent(
        chatId: String?,
        encrypted: Boolean,
        password: String = "",
    ): Pair<String, String> {
        val state = _uiState.value
        val isActive = chatId == null || chatId == state.activeChatId
        val messages = if (isActive) {
            state.messages
        } else {
            chatHistoryStore.loadChat(chatId) ?: emptyList()
        }
        val summary = if (!isActive) {
            state.chatArchive.firstOrNull { it.id == chatId }
        } else {
            null
        }
        val title = summary?.title ?: ChatHistoryStore.deriveTitle(messages)
        val createdAt = summary?.createdAt ?: state.activeChatCreatedAt
        val updatedAt = summary?.updatedAt ?: System.currentTimeMillis()
        val resolvedId = chatId ?: state.activeChatId

        return if (encrypted) {
            val fileName = BackupManager.chatExportFileName(title, "irisbackup")
            val content = backupManager.createEncryptedChatBackup(
                chatId = resolvedId,
                title = title,
                messages = messages,
                createdAt = createdAt,
                updatedAt = updatedAt,
                password = password,
            )
            fileName to content
        } else {
            val fileName = BackupManager.chatExportFileName(title, "md")
            val content = BackupManager.formatChatAsMarkdown(
                title = title,
                messages = messages,
                createdAt = createdAt,
            )
            fileName to content
        }
    }

    fun saveExportContentToUri(uri: Uri, content: String, successMessage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = backupManager.writeToUri(uri, content)
            withContext(Dispatchers.Main) {
                if (result.isSuccess) {
                    showBanner(successMessage)
                } else {
                    showBanner("Could not save file: ${result.exceptionOrNull()?.message ?: "unknown error"}")
                }
            }
        }
    }

    fun stageShareExportFile(
        fileName: String,
        content: String,
        onReady: (Uri) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = backupManager.writeShareExportFile(fileName, content)
            withContext(Dispatchers.Main) {
                result.onSuccess(onReady).onFailure { err ->
                    showBanner("Could not prepare share file: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    fun buildEncryptedVaultAsync(
        password: String,
        onReady: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            // Ensure active chat is persisted before bundling.
            val currentState = _uiState.value
            if (currentState.messages.any { it.role == ChatRole.USER } ||
                currentState.chatArchive.any { it.id == currentState.activeChatId }
            ) {
                chatHistoryStore.saveChat(
                    chatId = currentState.activeChatId,
                    messages = currentState.messages,
                    createdAt = currentState.activeChatCreatedAt,
                )
            }
            val vaultJson = backupManager.createEncryptedVault(password)
            withContext(Dispatchers.Main) {
                onReady(vaultJson)
            }
        }
    }

    fun decryptVaultFromUri(
        uri: Uri,
        password: String,
        onResult: (Result<VaultBackupPayload>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val rawResult = backupManager.readFromUri(uri)
            val parsed = rawResult.fold(
                onSuccess = { raw -> backupManager.decryptVault(raw, password) },
                onFailure = { err -> Result.failure(err) },
            )
            withContext(Dispatchers.Main) {
                onResult(parsed)
            }
        }
    }

    fun applyVaultRestore(
        payload: VaultBackupPayload,
        restoreSettings: Boolean,
        restoreChats: Boolean,
        restoreMemory: Boolean = true,
        restoreNotesAndReminders: Boolean = true,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val (restoredChatCount, restoredMemoryCount) = backupManager.applyRestore(
                payload = payload,
                restoreSettings = restoreSettings,
                restoreChats = restoreChats,
                restoreMemory = restoreMemory,
                restoreNotesAndReminders = restoreNotesAndReminders,
            )
            val updatedPrefs = securePrefs.loadPreferences()
            val updatedThemeSettings = themePackManager.loadComfortSettings()
            val updatedArchive = chatHistoryStore.loadIndex()
            val updatedMemory = memoryStore.loadAll()
            val updatedNotes = quickNoteStore.loadAll()
            val updatedReminders = localReminderStore.loadAll()
            val currentState = _uiState.value
            val shouldLoadRestoredChat = restoreChats &&
                !currentState.messages.any { it.role == ChatRole.USER } &&
                updatedArchive.isNotEmpty()
            val latest = if (shouldLoadRestoredChat) updatedArchive.first() else null
            val latestMessages = latest?.let { chatHistoryStore.loadChat(it.id) }

            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    state.copy(
                        prefs = updatedPrefs,
                        themeComfortSettings = updatedThemeSettings,
                        chatArchive = updatedArchive,
                        memoryItems = updatedMemory,
                        quickNotes = updatedNotes,
                        localReminders = updatedReminders,
                        activeChatId = latest?.id ?: state.activeChatId,
                        activeChatCreatedAt = latest?.createdAt ?: state.activeChatCreatedAt,
                        messages = latestMessages ?: state.messages,
                        statusBanner = buildString {
                            append("Vault restored")
                            if (restoreSettings) append(" · Settings updated")
                            if (restoreChats) append(" · $restoredChatCount chat(s)")
                            if (restoreMemory) append(" · $restoredMemoryCount memory item(s)")
                            if (restoreNotesAndReminders && (payload.quickNotes.isNotEmpty() || payload.localReminders.isNotEmpty())) {
                                append(" · Notes & reminders updated")
                            }
                        },
                    )
                }
                refreshConversationSystemPromptIfReady()
            }
        }
    }

    // --- Personal Memory ---

    fun addMemoryFact(rawText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            memoryStore.add(rawText) ?: return@launch
            val items = memoryStore.loadAll()
            _uiState.update {
                it.copy(
                    memoryItems = items,
                    statusBanner = "Saved to Personal Memory.",
                )
            }
            refreshConversationSystemPromptIfReady()
        }
    }

    fun updateMemoryFact(id: String, rawText: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (memoryStore.update(id, rawText, enabled)) {
                val items = memoryStore.loadAll()
                _uiState.update { it.copy(memoryItems = items) }
                refreshConversationSystemPromptIfReady()
            }
        }
    }

    fun toggleMemoryFact(id: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (memoryStore.setEnabled(id, enabled)) {
                val items = memoryStore.loadAll()
                _uiState.update { it.copy(memoryItems = items) }
                refreshConversationSystemPromptIfReady()
            }
        }
    }

    fun deleteMemoryFact(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            memoryStore.delete(id)
            val items = memoryStore.loadAll()
            _uiState.update { it.copy(memoryItems = items) }
            refreshConversationSystemPromptIfReady()
        }
    }

    // --- Phase 4A Local Tool Layer ---

    fun handleVoiceConfirmation(spokenText: String): Boolean {
        if (_uiState.value.pendingToolAction == null) return false
        return when (VoiceConfirmationParser.parse(spokenText)) {
            VoiceConfirmationDecision.CONFIRMED -> {
                confirmPendingToolAction()
                true
            }
            VoiceConfirmationDecision.CANCELLED -> {
                cancelPendingToolAction()
                true
            }
            VoiceConfirmationDecision.AMBIGUOUS -> {
                _uiState.update {
                    it.copy(statusBanner = "Didn't catch yes or no — tap Confirm or Cancel below.")
                }
                false
            }
        }
    }

    fun confirmPendingToolAction() {
        val action = _uiState.value.pendingToolAction ?: return
        val result = localToolExecutor.execute(action)
        val refreshedNotes = if (action is LocalToolAction.SaveQuickNote && result.success) {
            quickNoteStore.loadAll()
        } else {
            _uiState.value.quickNotes
        }
        val refreshedReminders = if (action is LocalToolAction.SetReminder && result.success) {
            localReminderStore.loadAll()
        } else {
            _uiState.value.localReminders
        }
        activityLogStore.record(
            actionTitle = action.summaryLabel(),
            plainDetail = result.message,
            tierLabel = action.autonomyTier().label,
            status = if (result.success) "Completed" else "Needs attention",
        )
        val toolMsg = ChatMessage(
            role = if (result.success) ChatRole.ASSISTANT else ChatRole.NOTICE,
            text = result.message,
            backendBadge = if (result.success) "Local tool" else null,
        )
        _uiState.update { state ->
            state.copy(
                pendingToolAction = null,
                quickNotes = refreshedNotes,
                localReminders = refreshedReminders,
                activityLog = activityLogStore.loadAll(),
                messages = state.messages + toolMsg,
                showCompanionControlsSheet = state.showCompanionControlsSheet ||
                    action is LocalToolAction.ShowActivityLog,
            )
        }
        if (action is LocalToolAction.SetReminder && result.success) {
            evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.REMINDER_SAVED)
        }
        persistActiveChatAsync()
    }

    fun cancelPendingToolAction() {
        val action = _uiState.value.pendingToolAction ?: return
        activityLogStore.record(
            actionTitle = action.summaryLabel(),
            plainDetail = "Cancelled before running.",
            tierLabel = action.autonomyTier().label,
            status = "Cancelled",
        )
        val cancelMsg = ChatMessage(
            role = ChatRole.NOTICE,
            text = "Action cancelled.",
        )
        _uiState.update { state ->
            state.copy(
                pendingToolAction = null,
                activityLog = activityLogStore.loadAll(),
                messages = state.messages + cancelMsg,
            )
        }
        persistActiveChatAsync()
    }

    // --- Phase 8 Companion Controls, Tiered Autonomy & Voice Macros ---

    private fun handleMatchedToolAction(userMsg: ChatMessage, action: LocalToolAction) {
        if (action is LocalToolAction.ShowActivityLog) {
            val entries = activityLogStore.loadAll()
            val summary = if (entries.isEmpty()) {
                "No actions have been logged yet. Opening Activity Log."
            } else {
                val latest = entries.first()
                "Most recent action: ${latest.actionTitle} (${latest.status}) — ${latest.plainDetail}"
            }
            val reply = ChatMessage(
                role = ChatRole.ASSISTANT,
                text = summary,
                backendBadge = "Activity Log",
            )
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + userMsg + reply,
                    activityLog = entries,
                    showCompanionControlsSheet = true,
                )
            }
            persistActiveChatAsync()
            return
        }

        val prefs = _uiState.value.prefs
        val decision = AutonomyEngine.evaluate(
            tier = action.autonomyTier(),
            actionKey = action.autonomyKey(),
            isPaused = prefs.irisPaused,
            alwaysAllowKeys = prefs.alwaysAllowActionKeys,
        )
        when (decision) {
            AutonomyDecision.BLOCKED_PAUSED -> {
                activityLogStore.record(
                    actionTitle = action.summaryLabel(),
                    plainDetail = "Held because Iris automations are paused.",
                    tierLabel = action.autonomyTier().label,
                    status = "Paused",
                )
                val notice = ChatMessage(
                    role = ChatRole.NOTICE,
                    text = "Iris automations are paused. Unpause Iris in Companion & Controls to run: ${action.summaryLabel()}.",
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + userMsg + notice,
                        activityLog = activityLogStore.loadAll(),
                    )
                }
                persistActiveChatAsync()
            }
            AutonomyDecision.RUN_IMMEDIATELY -> {
                val result = localToolExecutor.execute(action)
                activityLogStore.record(
                    actionTitle = action.summaryLabel(),
                    plainDetail = result.message,
                    tierLabel = action.autonomyTier().label,
                    status = if (result.success) "Completed" else "Needs attention",
                )
                val reply = ChatMessage(
                    role = if (result.success) ChatRole.ASSISTANT else ChatRole.NOTICE,
                    text = result.message,
                    backendBadge = if (result.success) action.autonomyTier().label else null,
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + userMsg + reply,
                        quickNotes = if (action is LocalToolAction.SaveQuickNote && result.success) {
                            quickNoteStore.loadAll()
                        } else {
                            state.quickNotes
                        },
                        localReminders = if (action is LocalToolAction.SetReminder && result.success) {
                            localReminderStore.loadAll()
                        } else {
                            state.localReminders
                        },
                        activityLog = activityLogStore.loadAll(),
                    )
                }
                if (action is LocalToolAction.SetReminder && result.success) {
                    evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.REMINDER_SAVED)
                }
                persistActiveChatAsync()
            }
            AutonomyDecision.REQUIRE_CONFIRMATION -> {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + userMsg,
                        pendingToolAction = action,
                    )
                }
                persistActiveChatAsync()
            }
        }
    }

    private fun handleMatchedVoiceMacro(userMsg: ChatMessage, macro: VoiceMacro) {
        val prefs = _uiState.value.prefs
        val report = VoiceMacroEngine.executeMacro(
            macro = macro,
            isPaused = prefs.irisPaused,
            alwaysAllowKeys = prefs.alwaysAllowActionKeys,
            deviceControlExecutor = deviceControlExecutor,
            activityLogStore = activityLogStore,
            bypassConfirmation = false,
        )
        if (report.decision == AutonomyDecision.REQUIRE_CONFIRMATION) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + userMsg,
                    pendingVoiceMacro = macro,
                )
            }
            persistActiveChatAsync()
            return
        }
        val msg = ChatMessage(
            role = if (report.executed) ChatRole.ASSISTANT else ChatRole.NOTICE,
            text = report.summaryMessage,
            backendBadge = if (report.executed) "Voice Macro" else null,
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMsg + msg,
                activityLog = activityLogStore.loadAll(),
                showGroundingSheet = state.showGroundingSheet || report.openGroundingPrompt,
                statusBanner = when {
                    report.showReminders -> "Active reminders: ${state.localReminders.count { !it.isDone }}."
                    report.openSavedNotes -> "Saved notes: ${state.quickNotes.size} available."
                    else -> state.statusBanner
                },
            )
        }
        persistActiveChatAsync()
    }

    fun setCompanionControlsSheetVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showCompanionControlsSheet = visible,
                activityLog = if (visible) activityLogStore.loadAll() else it.activityLog,
                moodCheckIns = if (visible) moodCheckInStore.loadAll() else it.moodCheckIns,
            )
        }
    }

    fun setNotOkaySupportSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showNotOkaySupportSheet = visible) }
    }

    fun setWorkspaceHubSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showWorkspaceHubSheet = visible) }
        if (visible) {
            refreshWorkspaceHubData()
        }
    }

    fun setLifeAndWebHubSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showLifeAndWebHubSheet = visible) }
        if (visible) {
            refreshLifeAndWebHubData()
        }
    }

    private fun refreshLifeAndWebHubData() {
        viewModelScope.launch(Dispatchers.IO) {
            val shopping = shoppingAndMealStore.loadShoppingList()
            val meals = shoppingAndMealStore.loadMealPlan()
            val aboutMe = aboutMeStore.load()
            val usage = usageTracker.loadSnapshot()
            val proposals = proposalStore.loadAll()
            _uiState.update {
                it.copy(
                    shoppingItems = shopping,
                    mealPlan = meals,
                    aboutMeData = aboutMe,
                    usageSnapshot = usage,
                    improvementProposals = proposals,
                )
            }
        }
    }

    fun addShoppingItem(name: String, quantity: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = shoppingAndMealStore.addItem(name, quantity)
            _uiState.update { it.copy(shoppingItems = updated) }
        }
    }

    fun toggleShoppingItem(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = shoppingAndMealStore.toggleItemChecked(itemId)
            _uiState.update { it.copy(shoppingItems = updated) }
        }
    }

    fun clearCheckedShopping() {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = shoppingAndMealStore.clearChecked()
            _uiState.update { it.copy(shoppingItems = updated) }
        }
    }

    fun importShoppingLines(rawText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = shoppingAndMealStore.importFromLines(rawText)
            _uiState.update { it.copy(shoppingItems = updated) }
        }
    }

    fun addMealIngredientsToShopping(ingredients: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = shoppingAndMealStore.addIngredientsToShoppingList(ingredients)
            _uiState.update { it.copy(shoppingItems = updated) }
        }
    }

    fun refreshSmsSummaries() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = SmsCompanion.readRecentSmsSummaries(getApplication())
            _uiState.update { it.copy(smsReadResult = result, smsStatusMessage = null) }
        }
    }

    fun openAppInfoSettingsForSms() {
        val opened = SmsCompanion.openAppInfoSettings(getApplication())
        if (!opened) {
            _uiState.update {
                it.copy(smsStatusMessage = "Could not open App info automatically. Open Android Settings → Apps → Iris Local.")
            }
        }
    }

    fun sendConfirmedSms(draft: SmsDraftPreview) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = SmsCompanion.sendConfirmedSms(getApplication(), draft)
            _uiState.update { it.copy(smsStatusMessage = outcome.message) }
        }
    }

    fun saveAboutMeProfile(profile: AboutMeProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = aboutMeStore.updateProfile(profile)
            _uiState.update { it.copy(aboutMeData = updated) }
        }
    }

    fun addPersonNote(person: PersonNote) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = aboutMeStore.addOrUpdatePerson(person)
            _uiState.update { it.copy(aboutMeData = updated) }
        }
    }

    fun removePersonNote(personId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = aboutMeStore.removePerson(personId)
            _uiState.update { it.copy(aboutMeData = updated) }
        }
    }

    fun lookupWikipedia(topic: String) {
        _uiState.update { it.copy(isResearchingWeb = true, webResearchError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val usage = usageTracker.recordCall(FreeTierProvider.WEB_RESEARCH)
            val result = WebResearchClient.fetchWikipediaSummary(topic)
            _uiState.update {
                it.copy(
                    isResearchingWeb = false,
                    usageSnapshot = usage,
                    wikipediaResult = result.getOrNull() ?: it.wikipediaResult,
                    webResearchError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun fetchWebpageText(url: String) {
        _uiState.update { it.copy(isResearchingWeb = true, webResearchError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val usage = usageTracker.recordCall(FreeTierProvider.WEB_RESEARCH)
            val result = WebResearchClient.fetchCleanWebpageText(url)
            _uiState.update {
                it.copy(
                    isResearchingWeb = false,
                    usageSnapshot = usage,
                    webpageResult = result.getOrNull() ?: it.webpageResult,
                    webResearchError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun fetchGitHubRepoStatus(owner: String, repo: String, optionalToken: String?) {
        _uiState.update { it.copy(isFetchingGitHub = true, gitHubError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val usage = usageTracker.recordCall(FreeTierProvider.GITHUB_API)
            val result = GitHubMonitorClient.fetchRepoStatus(owner, repo, optionalToken)
            _uiState.update {
                it.copy(
                    isFetchingGitHub = false,
                    usageSnapshot = usage,
                    gitHubStatus = result.getOrNull() ?: it.gitHubStatus,
                    gitHubError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun addImprovementProposal(title: String, rationale: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = proposalStore.addProposal(title, rationale)
            _uiState.update { it.copy(improvementProposals = updated) }
        }
    }

    fun updateImprovementProposalStatus(id: String, status: ProposalStatus) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = proposalStore.updateStatus(id, status)
            _uiState.update { it.copy(improvementProposals = updated) }
        }
    }

    private fun refreshWorkspaceHubData() {
        viewModelScope.launch(Dispatchers.IO) {
            val cached = workspaceCacheStore.load()
            val notes = quickNoteStore.loadAll()
            val reminders = localReminderStore.loadAll()
            val chats = chatHistoryStore.exportAllChats()
            val bills = BillAndReceiptExtractor.extractFromGmailSummaries(cached.gmailSummaries)
            unifiedMemoryIndex.syncFromStores(
                chats = chats,
                notes = notes,
                reminders = reminders,
                bills = bills,
            )
            val nextEvent = cached.events.firstOrNull { it.startMs >= System.currentTimeMillis() - 3_600_000L }
                ?: cached.events.firstOrNull()
            val prep = nextEvent?.let { buildAppointmentPrepCard(it, notes) }
            val queueCount = offlineBridgeQueue.loadAll().size
            val nightlyEnabled = NightlyBackupScheduler.isEnabled(getApplication())
            val lastNightlyMs = NightlyBackupScheduler.getLastBackupMs(getApplication())

            _uiState.update {
                it.copy(
                    calendarEvents = cached.events,
                    googleTasks = cached.tasks,
                    gmailSummaries = cached.gmailSummaries,
                    extractedBills = bills,
                    appointmentPrep = prep,
                    queuedBridgeActionsCount = queueCount,
                    nightlyBackupEnabled = nightlyEnabled,
                    lastNightlyBackupMs = lastNightlyMs,
                )
            }
        }
    }

    fun syncWorkspaceNow() {
        val prefs = _uiState.value.prefs
        if (prefs.wattleBridgeUrl.isBlank()) {
            _uiState.update {
                it.copy(workspaceSyncStatus = "Add your Wattle Bridge URL in Settings to sync online.")
            }
            return
        }
        _uiState.update { it.copy(isSyncingWorkspace = true, workspaceSyncStatus = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val flushed = offlineBridgeQueue.flush(
                bridgeClient = bridgeClient,
                bridgeUrl = prefs.wattleBridgeUrl,
                bridgeToken = prefs.bridgeToken,
            )
            val eventsRes = bridgeClient.listUpcomingEvents(prefs.wattleBridgeUrl, prefs.bridgeToken)
            val tasksRes = bridgeClient.listTasks(prefs.wattleBridgeUrl, prefs.bridgeToken)
            val gmailRes = bridgeClient.searchGmailSummaries(prefs.wattleBridgeUrl, prefs.bridgeToken)

            val prev = workspaceCacheStore.load()
            val nextEvents = eventsRes.getOrElse { prev.events }
            val nextTasks = tasksRes.getOrElse { prev.tasks }
            val nextGmail = gmailRes.getOrElse { prev.gmailSummaries }

            workspaceCacheStore.save(
                WorkspaceCacheStore.CachedWorkspaceSnapshot(
                    events = nextEvents,
                    tasks = nextTasks,
                    gmailSummaries = nextGmail,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            )
            val notes = quickNoteStore.loadAll()
            val bills = BillAndReceiptExtractor.extractFromGmailSummaries(nextGmail)
            val nextEvent = nextEvents.firstOrNull { it.startMs >= System.currentTimeMillis() - 3_600_000L }
                ?: nextEvents.firstOrNull()
            val prep = nextEvent?.let { buildAppointmentPrepCard(it, notes) }
            val queueCount = offlineBridgeQueue.loadAll().size

            val statusMsg = buildString {
                if (eventsRes.isSuccess || tasksRes.isSuccess || gmailRes.isSuccess) {
                    append("Synced ${nextEvents.size} event(s), ${nextTasks.size} task(s).")
                    if (flushed > 0) append(" Flushed $flushed queued action(s).")
                } else {
                    append("Offline or bridge unavailable: ${eventsRes.exceptionOrNull()?.message ?: "check connection"}")
                }
            }

            _uiState.update {
                it.copy(
                    isSyncingWorkspace = false,
                    workspaceSyncStatus = statusMsg,
                    calendarEvents = nextEvents,
                    googleTasks = nextTasks,
                    gmailSummaries = nextGmail,
                    extractedBills = bills,
                    appointmentPrep = prep,
                    queuedBridgeActionsCount = queueCount,
                )
            }
        }
    }

    fun checkCalendarClash(title: String, startMs: Long, endMs: Long) {
        val report = detectCalendarClashes(
            proposedStartMs = startMs,
            proposedEndMs = endMs,
            existingEvents = _uiState.value.calendarEvents,
            bufferMinutes = 30,
        )
        _uiState.update { it.copy(calendarClashReport = report) }
    }

    fun searchGmailSummaries(query: String) {
        val prefs = _uiState.value.prefs
        if (prefs.wattleBridgeUrl.isBlank()) {
            _uiState.update { it.copy(workspaceSyncStatus = "Configure Wattle Bridge in Settings to search Gmail.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = bridgeClient.searchGmailSummaries(prefs.wattleBridgeUrl, prefs.bridgeToken, query)
            res.onSuccess { items ->
                val bills = BillAndReceiptExtractor.extractFromGmailSummaries(items)
                _uiState.update {
                    it.copy(
                        gmailSummaries = items,
                        extractedBills = bills,
                        workspaceSyncStatus = "Loaded ${items.size} email summary(ies).",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(workspaceSyncStatus = "Could not fetch Gmail summaries: ${err.message ?: "offline"}")
                }
            }
        }
    }

    fun createEmailDraft(to: String, subject: String, body: String) {
        val prefs = _uiState.value.prefs
        if (prefs.wattleBridgeUrl.isBlank()) {
            _uiState.update { it.copy(workspaceSyncStatus = "Configure Wattle Bridge in Settings to create drafts.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = bridgeClient.createEmailDraft(prefs.wattleBridgeUrl, prefs.bridgeToken, to, subject, body)
            res.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        pendingEmailDraft = preview,
                        workspaceSyncStatus = "Draft created. Review carefully before sending.",
                    )
                }
            }.onFailure { err ->
                offlineBridgeQueue.enqueue(
                    action = "create_email_draft",
                    payload = org.json.JSONObject().apply {
                        put("to", to)
                        put("subject", subject)
                        put("body", body)
                    },
                    summary = "Draft to $to: $subject",
                )
                _uiState.update {
                    it.copy(
                        queuedBridgeActionsCount = offlineBridgeQueue.loadAll().size,
                        workspaceSyncStatus = "Offline: draft queued for sync (${err.message ?: "no connection"}).",
                    )
                }
            }
        }
    }

    fun confirmSendEmailDraft(draftId: String) {
        val prefs = _uiState.value.prefs
        if (prefs.wattleBridgeUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val res = bridgeClient.confirmSendDraft(prefs.wattleBridgeUrl, prefs.bridgeToken, draftId)
            res.onSuccess { remaining ->
                val capNote = if (remaining >= 0) " ($remaining/15 sends remaining today)" else ""
                _uiState.update {
                    it.copy(
                        pendingEmailDraft = null,
                        workspaceSyncStatus = "Email sent$capNote.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(workspaceSyncStatus = "Send failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    fun discardPendingEmailDraft() {
        _uiState.update {
            it.copy(
                pendingEmailDraft = null,
                workspaceSyncStatus = "Kept as draft in Gmail.",
            )
        }
    }

    fun searchUnifiedMemory(query: String) {
        _uiState.update { it.copy(memorySearchQuery = query) }
        viewModelScope.launch(Dispatchers.IO) {
            val hits = unifiedMemoryIndex.search(query, limit = 8)
            _uiState.update { it.copy(memorySearchResults = hits) }
        }
    }

    fun setNightlyBackupEnabled(enabled: Boolean) {
        NightlyBackupScheduler.setEnabled(getApplication(), enabled)
        _uiState.update { it.copy(nightlyBackupEnabled = enabled) }
    }

    fun runNightlyBackupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = NightlyBackupScheduler.runBackupNow(getApplication())
            res.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        lastNightlyBackupMs = NightlyBackupScheduler.getLastBackupMs(getApplication()),
                        workspaceSyncStatus = "Saved encrypted snapshot: ${file.name}",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(workspaceSyncStatus = "Backup failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    fun setIrisPaused(paused: Boolean) {
        securePrefs.saveIrisPaused(paused)
        activityLogStore.record(
            actionTitle = if (paused) "Paused Iris automations" else "Resumed Iris automations",
            plainDetail = if (paused) {
                "Master kill switch turned on."
            } else {
                "Master kill switch turned off."
            },
            tierLabel = "Companion Control",
            status = if (paused) "Paused" else "Active",
        )
        val catchUp = if (!paused) {
            val st = _uiState.value
            DailyCareEngine.buildGentleCatchUp(
                pausedHours = 1L,
                missedReminders = st.localReminders.map { it.message }.take(3),
                upcomingEvents = st.calendarEvents.map { it.title }.take(3),
            )
        } else {
            null
        }
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(irisPaused = paused),
                activityLog = activityLogStore.loadAll(),
                gentleCatchUpDigest = catchUp ?: state.gentleCatchUpDigest,
                statusBanner = if (paused) "Iris automations paused." else "Iris automations resumed.",
            )
        }
    }

    fun toggleAlwaysAllowActionKey(key: String, allow: Boolean) {
        val updated = _uiState.value.prefs.alwaysAllowActionKeys.toMutableSet()
        if (allow) updated.add(key) else updated.remove(key)
        securePrefs.saveAlwaysAllowActionKeys(updated)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(alwaysAllowActionKeys = updated.toSet()))
        }
    }

    fun updateQuietHours(startHour: Int, endHour: Int) {
        securePrefs.saveQuietHours(startHour, endHour)
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(
                    quietHoursStartHour = startHour.coerceIn(0, 23),
                    quietHoursEndHour = endHour.coerceIn(0, 23),
                ),
            )
        }
    }

    fun updateDailySuggestionCap(cap: Int) {
        val clamped = cap.coerceIn(0, 10)
        securePrefs.saveDailySuggestionCap(clamped)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(dailySuggestionCap = clamped))
        }
    }

    fun runVoiceMacro(macro: VoiceMacro) {
        val prefs = _uiState.value.prefs
        val report = VoiceMacroEngine.executeMacro(
            macro = macro,
            isPaused = prefs.irisPaused,
            alwaysAllowKeys = prefs.alwaysAllowActionKeys,
            deviceControlExecutor = deviceControlExecutor,
            activityLogStore = activityLogStore,
            bypassConfirmation = true,
        )
        val msg = ChatMessage(
            role = if (report.executed) ChatRole.ASSISTANT else ChatRole.NOTICE,
            text = report.summaryMessage,
            backendBadge = if (report.executed) "Voice Macro" else null,
        )
        _uiState.update { state ->
            state.copy(
                pendingVoiceMacro = null,
                messages = state.messages + msg,
                activityLog = activityLogStore.loadAll(),
                showGroundingSheet = state.showGroundingSheet || report.openGroundingPrompt,
                statusBanner = when {
                    report.showReminders -> "Active reminders: ${state.localReminders.count { !it.isDone }}."
                    report.openSavedNotes -> "Saved notes: ${state.quickNotes.size} available."
                    else -> state.statusBanner
                },
            )
        }
        persistActiveChatAsync()
    }

    fun confirmPendingVoiceMacro() {
        val macro = _uiState.value.pendingVoiceMacro ?: return
        runVoiceMacro(macro)
    }

    fun cancelPendingVoiceMacro() {
        val macro = _uiState.value.pendingVoiceMacro ?: return
        activityLogStore.record(
            actionTitle = macro.title,
            plainDetail = "Cancelled before running.",
            tierLabel = macro.tier.label,
            status = "Cancelled",
        )
        _uiState.update { state ->
            state.copy(
                pendingVoiceMacro = null,
                activityLog = activityLogStore.loadAll(),
                messages = state.messages + ChatMessage(
                    role = ChatRole.NOTICE,
                    text = "${macro.title} cancelled.",
                ),
            )
        }
        persistActiveChatAsync()
    }

    fun recordMoodCheckIn(levelLabel: String, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = moodCheckInStore.add(levelLabel, note)
            if (saved != null) {
                activityLogStore.record(
                    actionTitle = "Mood check-in: ${saved.levelLabel}",
                    plainDetail = if (saved.note.isNotBlank()) saved.note else "Saved offline.",
                    tierLabel = "Companion",
                    status = "Saved",
                )
            }
            _uiState.update { state ->
                state.copy(
                    moodCheckIns = moodCheckInStore.loadAll(),
                    activityLog = activityLogStore.loadAll(),
                    statusBanner = "Mood check-in saved offline.",
                )
            }
        }
    }

    fun clearActivityLog() {
        viewModelScope.launch(Dispatchers.IO) {
            activityLogStore.clearAll()
            _uiState.update { it.copy(activityLog = emptyList()) }
        }
    }

    fun deleteQuickNote(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            quickNoteStore.delete(id)
            val updated = quickNoteStore.loadAll()
            _uiState.update { it.copy(quickNotes = updated) }
        }
    }

    fun markReminderDone(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            localReminderStore.markDone(id)
            LocalReminderReceiver.cancel(getApplication(), id)
            val updated = localReminderStore.loadAll()
            _uiState.update { it.copy(localReminders = updated) }
            evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.REMINDER_COMPLETED)
        }
    }

    fun updateReminder(id: String, message: String, triggerAtMillis: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = localReminderStore.update(id, message, triggerAtMillis)
            if (updated != null) {
                LocalReminderReceiver.cancel(getApplication<Application>(), id)
                LocalReminderReceiver.schedule(getApplication<Application>(), updated)
            }
            val refreshed = localReminderStore.loadAll()
            _uiState.update {
                it.copy(
                    localReminders = refreshed,
                    statusBanner = if (updated != null) "Reminder updated." else "Could not update that reminder.",
                )
            }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            localReminderStore.delete(id)
            LocalReminderReceiver.cancel(getApplication(), id)
            val updated = localReminderStore.loadAll()
            _uiState.update { it.copy(localReminders = updated) }
        }
    }

    // --- Google Drive Auto-Save (Wattle Google Bridge) ---

    fun saveWattleBridgeUrl(url: String) {
        securePrefs.saveWattleBridgeUrl(url)
        val cleaned = url.trim()
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(wattleBridgeUrl = cleaned),
                statusBanner = if (cleaned.isNotEmpty()) {
                    "Wattle Bridge URL saved."
                } else {
                    "Wattle Bridge URL cleared."
                },
            )
        }
    }

    fun saveBridgeToken(token: String) {
        securePrefs.saveBridgeToken(token)
        val cleaned = token.trim()
        _uiState.update { state ->
            state.copy(
                prefs = state.prefs.copy(bridgeToken = cleaned),
                statusBanner = if (cleaned.isNotEmpty()) {
                    "Bridge token saved."
                } else {
                    "Bridge token cleared."
                },
            )
        }
    }

    fun setDriveAutoSaveEnabled(enabled: Boolean) {
        securePrefs.saveDriveAutoSaveEnabled(enabled)
        _uiState.update { state ->
            state.copy(prefs = state.prefs.copy(driveAutoSaveEnabled = enabled))
        }
    }

    fun dismissDriveFallback() {
        _uiState.update { it.copy(driveFallbackChat = null) }
    }

    fun syncChatsToDriveNow() {
        if (_uiState.value.isSyncingDrive) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingDrive = true, driveFallbackChat = null) }
            val bridgeUrl = _uiState.value.prefs.wattleBridgeUrl
            val bridgeToken = _uiState.value.prefs.bridgeToken
            val currentState = _uiState.value
            if (currentState.messages.any { it.role == ChatRole.USER } ||
                currentState.chatArchive.any { it.id == currentState.activeChatId }
            ) {
                chatHistoryStore.saveChat(
                    chatId = currentState.activeChatId,
                    messages = currentState.messages,
                    createdAt = currentState.activeChatCreatedAt,
                )
            }

            val unsynced = withContext(Dispatchers.IO) {
                chatHistoryStore.exportAllChats().filterNot { it.summary.syncedToDrive }
            }
            if (unsynced.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isSyncingDrive = false,
                        statusBanner = "All archived chats are already synced to Google Drive.",
                    )
                }
                return@launch
            }

            var syncedCount = 0
            var firstFailed: ChatSummary? = null
            for (chat in unsynced) {
                val md = BackupManager.formatChatAsMarkdown(
                    title = chat.summary.title,
                    messages = chat.messages,
                    createdAt = chat.summary.createdAt,
                )
                val res = driveSyncClient.saveLocalChat(
                    bridgeUrl = bridgeUrl,
                    bridgeToken = bridgeToken,
                    chatId = chat.summary.id,
                    title = chat.summary.title,
                    updatedAt = chat.summary.updatedAt,
                    markdown = md,
                )
                if (res.isSuccess) {
                    chatHistoryStore.markSyncedToDrive(chat.summary.id, true)
                    syncedCount++
                } else if (firstFailed == null) {
                    firstFailed = chat.summary
                }
            }

            val refreshed = withContext(Dispatchers.IO) { chatHistoryStore.loadIndex() }
            _uiState.update {
                it.copy(
                    isSyncingDrive = false,
                    chatArchive = refreshed,
                    driveFallbackChat = firstFailed?.let { f -> f.id to f.title },
                    statusBanner = if (firstFailed == null) {
                        "Synced $syncedCount chat(s) to Google Drive."
                    } else null,
                )
            }
        }
    }

    private fun autoSyncChatIfEnabled(chatId: String) {
        val prefs = _uiState.value.prefs
        if (!prefs.driveAutoSaveEnabled) return
        viewModelScope.launch {
            val archived = withContext(Dispatchers.IO) {
                chatHistoryStore.exportAllChats().firstOrNull { it.summary.id == chatId }
            } ?: return@launch
            if (archived.summary.syncedToDrive) return@launch

            val md = BackupManager.formatChatAsMarkdown(
                title = archived.summary.title,
                messages = archived.messages,
                createdAt = archived.summary.createdAt,
            )
            val result = driveSyncClient.saveLocalChat(
                bridgeUrl = prefs.wattleBridgeUrl,
                bridgeToken = prefs.bridgeToken,
                chatId = archived.summary.id,
                title = archived.summary.title,
                updatedAt = archived.summary.updatedAt,
                markdown = md,
            )
            if (result.isSuccess) {
                withContext(Dispatchers.IO) {
                    chatHistoryStore.markSyncedToDrive(chatId, true)
                }
                val refreshed = withContext(Dispatchers.IO) { chatHistoryStore.loadIndex() }
                _uiState.update { it.copy(chatArchive = refreshed) }
            } else {
                _uiState.update {
                    it.copy(driveFallbackChat = archived.summary.id to archived.summary.title)
                }
            }
        }
    }

    private fun buildCurrentSystemPrompt(
        lowEnergyMode: Boolean = _uiState.value.prefs.lowEnergyMode,
    ): String {
        val base = PromptPolicy.buildSystemPrompt(
            lowEnergyMode = lowEnergyMode,
            memoryFacts = memoryStore.enabledFacts(),
        )
        val today = LocalDate.now().format(
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()),
        )
        return "$base\nToday's date is $today."
    }

    private fun refreshConversationSystemPromptIfReady() {
        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready != null && !_uiState.value.isGenerating) {
            val lowEnergy = _uiState.value.prefs.lowEnergyMode
            val thinking = _uiState.value.prefs.thinkingEnabled && !lowEnergy
            llmManager.resetConversation(
                systemPrompt = buildCurrentSystemPrompt(lowEnergy),
                thinkingEnabled = thinking,
            )
        }
    }

    fun requestAskGeminiOnline(prompt: String, imageFileName: String? = null) {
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
        _uiState.update {
            it.copy(
                pendingOnlineRequest = PendingOnlineRequest(
                    prompt = cleaned,
                    imageFileName = imageFileName,
                )
            )
        }
    }

    fun dismissAskGeminiConfirm() {
        _uiState.update { it.copy(pendingOnlineRequest = null) }
    }

    fun confirmAskGeminiOnline() {
        val request = _uiState.value.pendingOnlineRequest ?: return
        val prompt = request.prompt
        _uiState.update { it.copy(pendingOnlineRequest = null) }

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
            backendBadge = "Online · Gemini 3.5 Flash-Lite",
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + placeholder,
                isGenerating = true,
            )
        }

        viewModelScope.launch {
            try {
                val imageBase64 = if (!request.imageFileName.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        ImagePreprocessor.readBase64Jpeg(getApplication(), request.imageFileName)
                    }
                } else {
                    null
                }
                val missingImageNote = if (!request.imageFileName.isNullOrBlank() && imageBase64 == null) {
                    "Note: The original photo file is no longer on this device, so Gemini answered from your text prompt only.\n\n"
                } else {
                    ""
                }
                val result = geminiClient.askGeminiOnline(
                    apiKey = key,
                    userPrompt = prompt,
                    lowEnergyMode = _uiState.value.prefs.lowEnergyMode,
                    imageBase64Jpeg = imageBase64,
                )
                result.onSuccess { reply ->
                    updateAssistantMessage(
                        messageId = replyId,
                        text = missingImageNote + reply.text,
                        thought = "",
                        streaming = false,
                        badge = if (reply.modelName == "local-safety-guard") {
                            "Local safety guard"
                        } else {
                            "Online · Gemini 3.5 Flash-Lite"
                        },
                    )
                    evaluateAndDispatchMoodReaction(replyText = reply.text)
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
                persistActiveChatAsync()
            }
        }
    }

    fun clearTemporaryCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheRoot = getApplication<Application>().cacheDir
            val freedBytes = deleteDirectoryContents(cacheRoot)
            val freeBytes = queryFreeInternalStorageBytes()
            val message = if (freedBytes > 0L) {
                "Cleared ${formatByteSize(freedBytes)} of temporary cache."
            } else {
                "Temporary cache is already clear."
            }
            _uiState.update {
                it.copy(
                    freeInternalStorageBytes = freeBytes,
                    statusBanner = message,
                )
            }
        }
    }

    private fun queryFreeInternalStorageBytes(): Long {
        return runCatching {
            StatFs(getApplication<Application>().filesDir.absolutePath).availableBytes
        }.getOrDefault(0L)
    }

    private fun deleteDirectoryContents(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var freed = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            if (child.isDirectory) {
                freed += deleteDirectoryContents(child)
                child.delete()
            } else {
                val len = child.length().coerceAtLeast(0L)
                if (child.delete()) {
                    freed += len
                }
            }
        }
        return freed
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

    fun runPersonalEvalSuite() {
        viewModelScope.launch(Dispatchers.Default) {
            val coreReport = PersonalEvalSuite.runAll()
            val advReport = AdversarialEvalSuite.runAll()
            _uiState.update {
                it.copy(
                    personalEvalReport = coreReport,
                    adversarialEvalReport = advReport,
                )
            }
        }
    }

    fun setBriefingAndExtrasSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showBriefingAndExtrasSheet = visible) }
        if (visible && _uiState.value.dailyBriefing == null) {
            refreshDailyBriefing()
        }
    }

    fun refreshDailyBriefing() {
        _uiState.update { it.copy(briefingWeatherLoading = true) }
        viewModelScope.launch {
            val weather = DailyBriefingEngine.fetchCanberraWeather()
            val state = _uiState.value
            val briefing = DailyBriefingEngine.buildDailyBriefing(
                weatherSummary = weather.summaryText,
                upcomingEvents = state.calendarEvents,
                activeReminders = state.localReminders,
                pendingBills = state.extractedBills,
                focusNote = state.briefingFocusNote,
            )
            _uiState.update {
                it.copy(
                    briefingWeatherLoading = false,
                    dailyBriefing = briefing,
                )
            }
        }
    }

    fun updateBriefingFocusNote(note: String) {
        val state = _uiState.value
        val weatherText = state.dailyBriefing?.weatherSummary ?: "Weather unavailable offline"
        val updated = DailyBriefingEngine.buildDailyBriefing(
            weatherSummary = weatherText,
            upcomingEvents = state.calendarEvents,
            activeReminders = state.localReminders,
            pendingBills = state.extractedBills,
            focusNote = note,
        )
        _uiState.update {
            it.copy(
                briefingFocusNote = note,
                dailyBriefing = updated,
            )
        }
    }

    fun readBriefingAloud() {
        val briefing = _uiState.value.dailyBriefing ?: return
        voiceSpeaker.speak(briefing.toSpokenSummary(), "daily_briefing")
    }

    fun planCrossAppRoutine(goal: String) {
        val plan = CrossAppRoutineEngine.planCrossAppRoutine(goal)
        _uiState.update { it.copy(routinePlan = plan) }
    }

    fun createActRenewalReminder(template: ActRenewalTemplate) {
        viewModelScope.launch(Dispatchers.IO) {
            val reminder = CrossAppRoutineEngine.buildRenewalReminder(template)
            val outcome = ReminderScheduling.addAndSchedule(
                context = getApplication<Application>(),
                store = localReminderStore,
                message = ReminderScheduling.renewalCheckInMessage(
                    baseMessage = reminder.message,
                    daysAhead = template.defaultDaysAhead,
                ),
                triggerAtMillis = reminder.triggerAtMillis,
            )
            val refreshed = localReminderStore.loadAll()
            _uiState.update {
                it.copy(
                    localReminders = refreshed,
                    statusBanner = outcome.warning
                        ?: "Check-in reminder saved: ${outcome.reminder?.message.orEmpty()}",
                )
            }
            if (outcome.reminder != null) {
                evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.REMINDER_SAVED)
            }
        }
    }

    fun trimVideoClip(sourceUri: Uri, startMs: Long, endMs: Long) {
        if (_uiState.value.videoTrimBusy) return
        _uiState.update { it.copy(videoTrimBusy = true, videoTrimStatus = "Exporting lossless clip...") }
        viewModelScope.launch {
            val result = VideoMomentTrimmer.trimVideoToIrisStudio(
                context = getApplication(),
                sourceUri = sourceUri,
                startMs = startMs,
                endMs = endMs,
            )
            result.fold(
                onSuccess = { out ->
                    _uiState.update {
                        it.copy(
                            videoTrimBusy = false,
                            videoTrimStatus = "Saved to ${out.displayPath} (${out.durationMs / 1000.0} s)",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            videoTrimBusy = false,
                            videoTrimStatus = "Could not trim video: ${err.message ?: "Unknown error"}",
                        )
                    }
                },
            )
        }
    }

    fun runSandboxedUrlSkill(url: String, template: UrlSkillTemplate, customQuery: String) {
        if (_uiState.value.urlSkillBusy) return
        _uiState.update { it.copy(urlSkillBusy = true, urlSkillError = null) }
        viewModelScope.launch {
            val result = SandboxedUrlSkillRunner.run(url, template, customQuery)
            result.fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            urlSkillBusy = false,
                            urlSkillResult = res,
                            urlSkillError = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            urlSkillBusy = false,
                            urlSkillError = err.message ?: "Could not fetch HTTPS page.",
                        )
                    }
                },
            )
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

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val chats = chatHistoryStore.exportAllChats()
            val snapshot = _uiState.value
            val results = LocalSearchEngine.search(
                query = query,
                chats = chats,
                notes = snapshot.quickNotes,
                reminders = snapshot.localReminders,
            )
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    fun buildActiveChatMarkdownExport(): Pair<String, String> {
        val state = _uiState.value
        val title = ChatHistoryStore.deriveTitle(state.messages)
        val fileName = BackupManager.chatExportFileName(title, "md")
        val content = MarkdownExporter.formatChatAsMarkdown(
            title = title,
            messages = state.messages,
            createdAt = state.activeChatCreatedAt,
        )
        return fileName to content
    }

    fun buildNotesMarkdownExport(): Pair<String, String> {
        val notes = _uiState.value.quickNotes
        return MarkdownExporter.suggestedNotesFileName() to MarkdownExporter.formatNotesAsMarkdown(notes)
    }

    fun addQuickPrompt(text: String) {
        val added = quickPromptStore.add(text) ?: return
        _uiState.update { it.copy(quickPrompts = it.quickPrompts + added) }
        showBanner("Quick prompt added.")
    }

    fun deleteQuickPrompt(id: String) {
        val updated = quickPromptStore.delete(id)
        _uiState.update { it.copy(quickPrompts = updated) }
    }

    fun resetQuickPromptsToDefaults() {
        val defaults = quickPromptStore.resetToDefaults()
        _uiState.update { it.copy(quickPrompts = defaults) }
        showBanner("Quick prompts reset to defaults.")
    }

    fun loadStudioPhoto(uri: Uri) {
        if (_uiState.value.studioIsProcessing) return
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            prepareHeavyConsumer(HeavyConsumer.STUDIO_ML)
            val loaded = runCatching {
                StudioImageProcessor.loadPhotoSafely(getApplication(), uri)
            }.getOrNull()
            if (loaded == null) {
                _uiState.update { it.copy(studioIsProcessing = false) }
                showBanner("Could not load that photo.")
                return@launch
            }
            val initialStep = StudioEditStep(
                id = UUID.randomUUID().toString(),
                label = "Original",
                plainSummary = "Original photo loaded.",
            )
            studioHistory = StudioHistoryStack(
                StudioBitmapSnapshot(bitmap = loaded, step = initialStep),
            )
            _uiState.update {
                it.copy(
                    studioOriginalBitmap = loaded,
                    studioCurrentBitmap = loaded,
                    studioEditSummary = null,
                    studioSelectedPreset = StudioFilterPreset.NONE,
                    studioIsProcessing = false,
                    studioIsCutoutPng = false,
                    studioCanUndo = false,
                    studioCanRedo = false,
                    studioShowKeepReview = false,
                )
            }
        }
    }

    fun applyStudioAutoEnhance() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val (enhanced, summary) = StudioImageProcessor.applyAutoEnhance(base)
            pushStudioSnapshot(
                bitmap = enhanced,
                label = "Auto-Enhance",
                summary = summary,
                isCutoutPng = history.current.isCutoutPng,
                preset = StudioFilterPreset.AUTO_ENHANCE,
            )
        }
    }

    fun applyStudioFilter(
        preset: StudioFilterPreset,
        strength: StyleStrength = _uiState.value.studioSelectedStrength,
    ) {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update {
            it.copy(
                studioIsProcessing = true,
                studioSelectedPreset = preset,
                studioSelectedStrength = strength,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val filtered = StudioImageProcessor.applyFilterPreset(base, preset, strength.fraction)
            val summary = "${preset.plainSummary} (${strength.label.lowercase(Locale.ROOT)} strength)."
            pushStudioSnapshot(
                bitmap = filtered,
                label = preset.label,
                summary = summary,
                isCutoutPng = history.current.isCutoutPng,
                preset = preset,
            )
        }
    }

    fun setStudioStrength(strength: StyleStrength) {
        _uiState.update { it.copy(studioSelectedStrength = strength) }
    }

    fun applyStudioPrivacyBlur(normalizedRect: RectF) {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val blurred = StudioImageProcessor.applyPrivacyBlurRegion(base, normalizedRect)
            pushStudioSnapshot(
                bitmap = blurred,
                label = "Privacy blur",
                summary = "Blurred the selected region for privacy.",
                isCutoutPng = history.current.isCutoutPng,
                preset = history.current.preset,
            )
        }
    }

    fun applyStudioCutout() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = StudioImageProcessor.segmentSubjectCutout(base)
            result.fold(
                onSuccess = { cutout ->
                    pushStudioSnapshot(
                        bitmap = cutout,
                        label = "Cut out subject",
                        summary = "Cut out the main subject onto a transparent background.",
                        isCutoutPng = true,
                        preset = history.current.preset,
                    )
                },
                onFailure = { err ->
                    _uiState.update { it.copy(studioIsProcessing = false) }
                    showBanner(err.message ?: "Subject cut-out is not ready yet.")
                },
            )
        }
    }

    fun applyStudioBlurBackground() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = StudioImageProcessor.blurBackground(base)
            result.fold(
                onSuccess = { blurred ->
                    pushStudioSnapshot(
                        bitmap = blurred,
                        label = "Blur background",
                        summary = "Softly blurred the background while keeping the subject sharp.",
                        isCutoutPng = false,
                        preset = history.current.preset,
                    )
                },
                onFailure = { err ->
                    _uiState.update { it.copy(studioIsProcessing = false) }
                    showBanner(err.message ?: "Background blur is not ready yet.")
                },
            )
        }
    }

    fun studioUndo() {
        val history = studioHistory ?: return
        val prev = history.undo() ?: return
        syncStudioStateFromHistory(history, prev, showKeep = false)
    }

    fun studioRedo() {
        val history = studioHistory ?: return
        val next = history.redo() ?: return
        syncStudioStateFromHistory(history, next, showKeep = false)
    }

    fun studioResetToOriginal() {
        val history = studioHistory ?: return
        val orig = history.resetToOriginal()
        syncStudioStateFromHistory(history, orig, showKeep = false)
    }

    fun studioKeepLastEdit() {
        _uiState.update { it.copy(studioShowKeepReview = false) }
    }

    fun studioTryAgainLastEdit() {
        studioUndo()
    }

    fun setStudioStripLocationData(strip: Boolean) {
        _uiState.update { it.copy(studioStripLocationData = strip) }
    }

    fun saveStudioPhoto() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val stateSnapshot = _uiState.value
        val bitmap = history.current.bitmap
        val isPng = history.current.isCutoutPng
        val labels = history.appliedSteps().map { it.step.label }
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val uri = StudioImageProcessor.saveToIrisStudioGallery(
                context = getApplication(),
                bitmap = bitmap,
                isPng = isPng,
                stripLocationData = stateSnapshot.studioStripLocationData,
                appliedLabels = labels,
            )
            _uiState.update { it.copy(studioIsProcessing = false) }
            if (uri != null) {
                val privacyNote = if (stateSnapshot.studioStripLocationData) {
                    " (location data removed)"
                } else {
                    ""
                }
                showBanner("Saved to Pictures/Iris Studio$privacyNote.")
            } else {
                showBanner("Could not save photo to gallery.")
            }
        }
    }

    fun shareStudioPhoto(onShareReady: (Uri, String) -> Unit) {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val bitmap = history.current.bitmap
        val isPng = history.current.isCutoutPng
        val mime = if (isPng) "image/png" else "image/jpeg"
        viewModelScope.launch(Dispatchers.IO) {
            val uri = StudioImageProcessor.stageShareImage(getApplication(), bitmap, isPng)
            withContext(Dispatchers.Main) {
                if (uri != null) {
                    onShareReady(uri, mime)
                } else {
                    showBanner("Could not prepare photo for sharing.")
                }
            }
        }
    }

    fun executeStudioCommand(rawCommand: String) {
        val parsed = StudioCommandParser.parse(rawCommand)
        if (parsed == null) {
            showBanner("Command not recognised. Try \"auto enhance\", \"warm film a little\", or \"blur the background\".")
            return
        }
        when (parsed) {
            StudioVoiceCommand.AutoEnhance -> applyStudioAutoEnhance()
            is StudioVoiceCommand.ApplyPreset -> applyStudioFilter(parsed.preset, parsed.strength)
            StudioVoiceCommand.BlurBackground -> applyStudioBlurBackground()
            StudioVoiceCommand.RemoveBackground -> applyStudioCutout()
            is StudioVoiceCommand.MagicEraser -> applyStudioMagicEraser(
                normalizedRect = RectF(
                    parsed.region.left,
                    parsed.region.top,
                    parsed.region.right,
                    parsed.region.bottom,
                ),
                regionLabel = parsed.regionLabel,
            )
            StudioVoiceCommand.DescribePhoto -> describeStudioPhotoAloud()
            StudioVoiceCommand.SuggestEdit -> requestStudioSmartSuggestion()
            StudioVoiceCommand.Undo -> studioUndo()
            StudioVoiceCommand.Redo -> studioRedo()
            StudioVoiceCommand.ResetToOriginal -> studioResetToOriginal()
            is StudioVoiceCommand.SavePhoto -> {
                _uiState.update { it.copy(studioStripLocationData = parsed.stripLocationData) }
                saveStudioPhoto()
            }
        }
    }

    fun applyStudioMagicEraser(normalizedRect: RectF, regionLabel: String = "selected area") {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val cleaned = StudioImageProcessor.applyMagicEraser(base, listOf(normalizedRect))
            pushStudioSnapshot(
                bitmap = cleaned,
                label = "Magic Eraser",
                summary = "Removed clutter from the $regionLabel offline.",
                isCutoutPng = history.current.isCutoutPng,
                preset = history.current.preset,
            )
        }
    }

    fun loadScannedDocumentPhoto(uri: Uri) {
        if (_uiState.value.studioIsProcessing) return
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = runCatching {
                StudioImageProcessor.loadPhotoSafely(getApplication(), uri)
            }.getOrNull()
            if (loaded == null) {
                _uiState.update { it.copy(studioIsProcessing = false) }
                showBanner("Could not load the scanned document.")
                return@launch
            }
            val initialStep = StudioEditStep(
                id = UUID.randomUUID().toString(),
                label = "Scanned document",
                plainSummary = "Scanned document loaded into Studio.",
            )
            studioHistory = StudioHistoryStack(
                StudioBitmapSnapshot(bitmap = loaded, step = initialStep),
            )
            _uiState.update {
                it.copy(
                    studioOriginalBitmap = loaded,
                    studioCurrentBitmap = loaded,
                    studioEditSummary = "Scanned document loaded into Studio.",
                    studioSelectedPreset = StudioFilterPreset.NONE,
                    studioIsProcessing = false,
                    studioIsCutoutPng = false,
                    studioCanUndo = false,
                    studioCanRedo = false,
                    studioShowKeepReview = false,
                    studioSmartResult = null,
                    studioSmartResultTitle = null,
                )
            }
            showBanner("Scanned document loaded into Studio.")
        }
    }

    fun requestStudioSmartSuggestion() {
        runStudioGemmaHelper(
            title = "Smart Suggestion",
            prompt = "Look at this photo and suggest one calm, practical edit in 1 or 2 short sentences using Australian English.",
            speakResult = false,
        )
    }

    fun describeStudioPhotoAloud() {
        runStudioGemmaHelper(
            title = "Photo Description",
            prompt = "Write a concise, clear description and alt text for this photo in 1 or 2 calm sentences using Australian English.",
            speakResult = true,
        )
    }

    private fun runStudioGemmaHelper(
        title: String,
        prompt: String,
        speakResult: Boolean,
    ) {
        val currentBitmap = _uiState.value.studioCurrentBitmap ?: return
        if (_uiState.value.studioIsProcessing) return
        val ready = _uiState.value.modelStatus as? ModelStatus.Ready
        if (ready == null) {
            showBanner("Gemma 4 E2B is not installed yet. Open Model Setup to enable offline smart helpers.")
            return
        }

        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val tempFile = File(app.cacheDir, "studio_gemma_helper_${System.currentTimeMillis()}.jpg")
            try {
                tempFile.outputStream().use { out ->
                    currentBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                val buffer = StringBuilder()
                val systemPrompt = buildCurrentSystemPrompt(_uiState.value.prefs.lowEnergyMode)
                llmManager.streamReply(
                    modelPath = ready.modelPath,
                    prompt = prompt,
                    systemPrompt = systemPrompt,
                    thinkingEnabled = false,
                    lowEnergyMode = true,
                    imagePath = tempFile.absolutePath,
                    preferGpu = _uiState.value.prefs.preferGpuBackend,
                ).collect { chunk ->
                    buffer.append(chunk.textDelta)
                }
                val resultText = PromptPolicy.normaliseCalmCopy(buffer.toString())
                    .ifBlank { "I could not read enough detail from this photo." }
                _uiState.update {
                    it.copy(
                        studioIsProcessing = false,
                        studioSmartResultTitle = title,
                        studioSmartResult = resultText,
                    )
                }
                if (speakResult) {
                    withContext(Dispatchers.Main) {
                        voiceSpeaker.speak(resultText)
                    }
                }
            } catch (err: Throwable) {
                _uiState.update { it.copy(studioIsProcessing = false) }
                showBanner(err.message ?: "Offline smart helper could not finish.")
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    fun clearStudioSmartResult() {
        _uiState.update { it.copy(studioSmartResult = null, studioSmartResultTitle = null) }
    }

    fun saveStudioGenerativeSettings(hfSpaceUrl: String, pollinationsKey: String) {
        securePrefs.saveHfZeroGpuSpaceUrl(hfSpaceUrl)
        if (pollinationsKey.isNotBlank()) {
            securePrefs.savePollinationsApiKey(pollinationsKey)
        }
        _uiState.update { it.copy(prefs = securePrefs.loadPreferences()) }
        showBanner("Saved Studio generative service settings.")
    }

    fun clearPollinationsApiKey() {
        securePrefs.savePollinationsApiKey(null)
        securePrefs.saveAllowPollinationsUpload(false)
        _uiState.update { it.copy(prefs = securePrefs.loadPreferences()) }
        showBanner("Removed Pollinations API key.")
    }

    fun requestStudioGenerative(prompt: String, isEdit: Boolean) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            showBanner("Please enter a description or edit instruction first.")
            return
        }
        if (_uiState.value.studioIsProcessing) return

        val prefs = _uiState.value.prefs
        val pollinationsKey = securePrefs.getPollinationsApiKey().orEmpty()
        val route = selectGenerativeRoute(prefs.hfZeroGpuSpaceUrl, pollinationsKey)

        if (route == GenerativeRoute.GEMINI_APP_HANDOFF) {
            showBanner("No online Space URL or Pollinations key is set. Use Open in Gemini app below.")
            return
        }

        val alreadyAllowed = when (route) {
            GenerativeRoute.HF_ZEROGPU -> prefs.allowHfZeroGpuUpload
            GenerativeRoute.POLLINATIONS -> prefs.allowPollinationsUpload
            GenerativeRoute.GEMINI_APP_HANDOFF -> false
        }

        if (!alreadyAllowed) {
            _uiState.update {
                it.copy(
                    studioPendingGenerativeConsent = PendingStudioGenerativeRequest(
                        route = route,
                        prompt = trimmed,
                        isEdit = isEdit,
                    ),
                )
            }
        } else {
            executeStudioGenerative(route, trimmed, isEdit)
        }
    }

    fun resolveStudioGenerativeConsent(allowOnce: Boolean, alwaysAllow: Boolean) {
        val pending = _uiState.value.studioPendingGenerativeConsent ?: return
        _uiState.update { it.copy(studioPendingGenerativeConsent = null) }
        if (!allowOnce && !alwaysAllow) return

        if (alwaysAllow) {
            when (pending.route) {
                GenerativeRoute.HF_ZEROGPU -> securePrefs.saveAllowHfZeroGpuUpload(true)
                GenerativeRoute.POLLINATIONS -> securePrefs.saveAllowPollinationsUpload(true)
                GenerativeRoute.GEMINI_APP_HANDOFF -> Unit
            }
            _uiState.update { it.copy(prefs = securePrefs.loadPreferences()) }
        }
        executeStudioGenerative(pending.route, pending.prompt, pending.isEdit)
    }

    private fun executeStudioGenerative(
        route: GenerativeRoute,
        prompt: String,
        isEdit: Boolean,
    ) {
        val sourceBitmap = if (isEdit) studioHistory?.current?.bitmap else null
        studioOnlineJob?.cancel()
        studioOnlineJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    studioIsProcessing = true,
                    studioGenerativeProgressLabel = "Generating via ${route.displayName}...",
                )
            }
            try {
                val result = when (route) {
                    GenerativeRoute.HF_ZEROGPU -> StudioGenerativeClient.generateWithHfZeroGpu(
                        spaceUrl = _uiState.value.prefs.hfZeroGpuSpaceUrl,
                        prompt = prompt,
                        sourceBitmap = sourceBitmap,
                    )
                    GenerativeRoute.POLLINATIONS -> StudioGenerativeClient.generateWithPollinations(
                        apiKey = securePrefs.getPollinationsApiKey().orEmpty(),
                        prompt = prompt,
                        sourceBitmap = sourceBitmap,
                    )
                    GenerativeRoute.GEMINI_APP_HANDOFF -> Result.failure(
                        IllegalStateException("No online generative service is configured."),
                    )
                }
                result.fold(
                    onSuccess = { generated ->
                        val existingHistory = studioHistory
                        if (existingHistory == null) {
                            val step = StudioEditStep(
                                id = UUID.randomUUID().toString(),
                                label = "Generated image",
                                plainSummary = "Created with ${route.displayName}.",
                            )
                            studioHistory = StudioHistoryStack(
                                StudioBitmapSnapshot(bitmap = generated, step = step),
                            )
                            _uiState.update {
                                it.copy(
                                    studioOriginalBitmap = generated,
                                    studioCurrentBitmap = generated,
                                    studioEditSummary = step.plainSummary,
                                    studioSelectedPreset = StudioFilterPreset.NONE,
                                    studioIsProcessing = false,
                                    studioGenerativeProgressLabel = null,
                                    studioIsCutoutPng = false,
                                    studioCanUndo = false,
                                    studioCanRedo = false,
                                    studioShowKeepReview = false,
                                )
                            }
                        } else {
                            pushStudioSnapshot(
                                bitmap = generated,
                                label = if (isEdit) "Generative edit" else "Generated image",
                                summary = "Created with ${route.displayName}.",
                                isCutoutPng = false,
                                preset = StudioFilterPreset.NONE,
                            )
                        }
                        StudioGenerativeClient.postStudioReadyNotification(
                            context = getApplication(),
                            title = "Iris Studio image ready",
                            message = "Your ${route.displayName} image is ready to view.",
                        )
                    },
                    onFailure = { err ->
                        showBanner(err.message ?: "Online generation could not finish.")
                    },
                )
            } catch (_: kotlinx.coroutines.CancellationException) {
                showBanner("Online generation cancelled.")
            } finally {
                _uiState.update {
                    it.copy(
                        studioIsProcessing = false,
                        studioGenerativeProgressLabel = null,
                    )
                }
            }
        }
    }

    fun cancelStudioGenerativeJob() {
        studioOnlineJob?.cancel()
        studioOnlineJob = null
        _uiState.update {
            it.copy(
                studioIsProcessing = false,
                studioGenerativeProgressLabel = null,
            )
        }
        showBanner("Online generation cancelled.")
    }

    fun applyStudioUpscaleAndRestore() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val (restored, summary) = StudioImageProcessor.applyOfflineUpscaleAndRestore(base)
            pushStudioSnapshot(
                bitmap = restored,
                label = "Upscale & Restore",
                summary = summary,
                isCutoutPng = history.current.isCutoutPng,
                preset = history.current.preset,
            )
        }
    }

    fun applyStudioPassportCrop() {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val cropped = StudioPassportHelper.cropToPassportRatio(base)
            pushStudioSnapshot(
                bitmap = cropped,
                label = "Passport Crop",
                summary = "Cropped cleanly to the 35:45 Australian passport ratio with no beauty or retouching filters.",
                isCutoutPng = false,
                preset = StudioFilterPreset.NONE,
            )
        }
    }

    fun createStudioCollage(uris: List<Uri>, twoByTwo: Boolean) {
        if (uris.isEmpty() || _uiState.value.studioIsProcessing) return
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = uris.take(if (twoByTwo) 4 else 2).mapNotNull { uri ->
                runCatching { StudioImageProcessor.loadPhotoSafely(getApplication(), uri) }.getOrNull()
            }
            if (loaded.isEmpty()) {
                _uiState.update { it.copy(studioIsProcessing = false) }
                showBanner("Could not load those photos for a collage.")
                return@launch
            }
            val collage = StudioCollageAndCardEngine.createCollage(loaded, twoByTwo)
            loaded.forEach { it.recycle() }

            val step = StudioEditStep(
                id = UUID.randomUUID().toString(),
                label = if (twoByTwo) "2×2 Collage" else "Side-by-Side Collage",
                plainSummary = "Created a ${if (twoByTwo) "4-photo grid" else "2-photo side-by-side"} collage.",
            )
            studioHistory = StudioHistoryStack(
                StudioBitmapSnapshot(bitmap = collage, step = step),
            )
            _uiState.update {
                it.copy(
                    studioOriginalBitmap = collage,
                    studioCurrentBitmap = collage,
                    studioEditSummary = step.plainSummary,
                    studioSelectedPreset = StudioFilterPreset.NONE,
                    studioIsProcessing = false,
                    studioIsCutoutPng = false,
                    studioCanUndo = false,
                    studioCanRedo = false,
                    studioShowKeepReview = false,
                )
            }
        }
    }

    fun applyStudioCardFrame(template: StudioCardTemplate, title: String, message: String) {
        val history = studioHistory ?: return
        if (_uiState.value.studioIsProcessing) return
        val base = history.current.bitmap
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val card = StudioCollageAndCardEngine.renderCardOrFrame(base, template, title, message)
            pushStudioSnapshot(
                bitmap = card,
                label = template.label,
                summary = "Added a ${template.label.lowercase(Locale.ROOT)} frame around your photo.",
                isCutoutPng = false,
                preset = history.current.preset,
            )
        }
    }

    fun setStudioAccessibilityPreviewMode(mode: AccessibilityPreviewMode) {
        _uiState.update { it.copy(studioAccessibilityPreviewMode = mode) }
    }

    fun saveCurrentStudioPreset(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            showBanner("Please enter a preset name first.")
            return
        }
        val state = _uiState.value
        val preset = StudioSavedPreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            filterPreset = state.studioSelectedPreset,
            strength = state.studioSelectedStrength,
        )
        val updated = state.studioSavedPresets + preset
        StudioPresetStore.savePresets(getApplication(), updated)
        _uiState.update { it.copy(studioSavedPresets = updated) }
        showBanner("Saved preset \"$cleanName\".")
    }

    fun applySavedStudioPreset(saved: StudioSavedPreset) {
        applyStudioFilter(saved.filterPreset, saved.strength)
    }

    fun scanStudioAlbumForCleanup(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.studioIsProcessing) return
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val flagged = StudioAlbumCleaner.scanPickedPhotos(getApplication(), uris)
            _uiState.update {
                it.copy(
                    studioIsProcessing = false,
                    studioAlbumCleanCandidates = flagged,
                )
            }
            if (flagged.isEmpty()) {
                showBanner("No duplicates or blurry shots found in the selected photos.")
            } else {
                showBanner("Found ${flagged.size} photo(s) to review in Album Clean-Up.")
            }
        }
    }

    fun moveStudioCandidateToArchive(candidate: AlbumCleanCandidate) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = StudioAlbumCleaner.logMoveToIrisArchive(getApplication(), candidate)
            if (ok) {
                _uiState.update { state ->
                    state.copy(
                        studioAlbumCleanCandidates = state.studioAlbumCleanCandidates.map {
                            if (it.uriString == candidate.uriString) it.copy(archived = true) else it
                        },
                    )
                }
                showBanner("Logged ${candidate.displayLabel} to Iris Archive (original kept safe).")
            }
        }
    }

    fun dismissStudioAlbumCleanup() {
        _uiState.update { it.copy(studioAlbumCleanCandidates = emptyList()) }
    }

    fun startStudioSlideshow(uris: List<Uri>, caption: String) {
        if (_uiState.value.studioIsProcessing) return
        val cleanCaption = caption.trim()
        if (uris.isEmpty()) {
            val current = _uiState.value.studioCurrentBitmap ?: return
            _uiState.update {
                it.copy(
                    studioSlideshowSlides = listOf(
                        StudioSlideshowSlide(bitmap = current, caption = cleanCaption),
                    ),
                )
            }
            return
        }
        _uiState.update { it.copy(studioIsProcessing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val slides = uris.take(10).mapIndexedNotNull { idx, uri ->
                val bmp = runCatching { StudioImageProcessor.loadPhotoSafely(getApplication(), uri) }.getOrNull()
                    ?: return@mapIndexedNotNull null
                val slideCaption = if (cleanCaption.isNotEmpty() && idx == 0) cleanCaption else ""
                StudioSlideshowSlide(bitmap = bmp, caption = slideCaption)
            }
            _uiState.update {
                it.copy(
                    studioIsProcessing = false,
                    studioSlideshowSlides = slides,
                )
            }
            if (slides.isEmpty()) {
                showBanner("Could not load photos for the slideshow.")
            }
        }
    }

    fun speakSlideshowCaption(text: String) {
        voiceSpeaker.speak(text)
    }

    fun stopSlideshowSpeech() {
        voiceSpeaker.stop()
    }

    fun speakCompanionTestSentence() {
        voiceSpeaker.speak(TEST_SENTENCE, null)
    }

    fun closeStudioSlideshow() {
        voiceSpeaker.stop()
        _uiState.update { it.copy(studioSlideshowSlides = emptyList()) }
    }

    private fun pushStudioSnapshot(
        bitmap: Bitmap,
        label: String,
        summary: String,
        isCutoutPng: Boolean,
        preset: StudioFilterPreset,
    ) {
        val history = studioHistory ?: return
        val snapshot = StudioBitmapSnapshot(
            bitmap = bitmap,
            step = StudioEditStep(
                id = UUID.randomUUID().toString(),
                label = label,
                plainSummary = summary,
            ),
            isCutoutPng = isCutoutPng,
            preset = preset,
        )
        history.push(snapshot)
        syncStudioStateFromHistory(history, snapshot, showKeep = true)
    }

    private fun syncStudioStateFromHistory(
        history: StudioHistoryStack<StudioBitmapSnapshot>,
        active: StudioBitmapSnapshot,
        showKeep: Boolean,
    ) {
        _uiState.update {
            it.copy(
                studioCurrentBitmap = active.bitmap,
                studioEditSummary = if (history.canUndo) active.step.plainSummary else null,
                studioSelectedPreset = active.preset,
                studioIsProcessing = false,
                studioIsCutoutPng = active.isCutoutPng,
                studioCanUndo = history.canUndo,
                studioCanRedo = history.canRedo,
                studioShowKeepReview = showKeep && history.canUndo,
            )
        }
    }

    override fun onCleared() {
        generationJob?.cancel()
        searchJob?.cancel()
        studioOnlineJob?.cancel()
        audioScribe.cancel()
        LocalDocumentReader.deleteTempRenderedFile(_uiState.value.pendingDocument?.renderedImagePath)
        voiceSpeaker.release()
        llmManager.shutdown()
        super.onCleared()
    }

    fun setEmbeddingModelPath(path: String) {
        securePrefs.saveEmbeddingModelPath(path)
        _uiState.update { it.copy(prefs = securePrefs.loadPreferences()) }
    }

    fun setWatchQuickActionsEnabled(enabled: Boolean) {
        securePrefs.saveWatchQuickActionsEnabled(enabled)
        _uiState.update { it.copy(prefs = securePrefs.loadPreferences()) }
        val app = getApplication<Application>()
        if (enabled) {
            postWatchQuickActionNotification(app)
        } else {
            cancelWatchQuickActionNotification(app)
        }
        requestPauseTileRefresh(app)
    }

    fun addSavedPlace(
        label: String,
        addressOrQuery: String,
        category: String = "Personal",
        preferredMode: TravelMode = TravelMode.DRIVING,
    ) {
        val updated = savedPlacesStore.addPlace(label, addressOrQuery, category, preferredMode)
        _uiState.update { it.copy(savedPlaces = updated) }
    }

    fun deleteSavedPlace(id: String) {
        val updated = savedPlacesStore.deletePlace(id)
        _uiState.update { it.copy(savedPlaces = updated) }
    }

    fun addFlashcardDeck(title: String) {
        val updated = calmFlashcardsStore.addDeck(title)
        _uiState.update { it.copy(flashcardDecks = updated) }
    }

    fun addFlashcard(deckId: String, front: String, back: String) {
        val updated = calmFlashcardsStore.addCard(deckId, front, back)
        _uiState.update { it.copy(flashcardDecks = updated) }
    }

    fun reviewFlashcard(deckId: String, cardId: String, gotIt: Boolean) {
        val updated = calmFlashcardsStore.reviewCard(deckId, cardId, gotIt)
        _uiState.update { it.copy(flashcardDecks = updated) }
    }

    private fun planHeavyConsumer(requested: HeavyConsumer): MemoryTransitionPlan {
        val app = getApplication<Application>()
        val state = _uiState.value
        val current = when {
            state.engineState is EngineState.Ready -> HeavyConsumer.GEMMA_LLM
            state.activeHeavyConsumer == HeavyConsumer.GEMMA_LLM -> HeavyConsumer.NONE
            else -> state.activeHeavyConsumer
        }
        return MemoryBudgetManager.planTransition(
            current = current,
            requested = requested,
            availableRamMb = MemoryBudgetManager.readAvailableRamMb(app),
            totalRamMb = MemoryBudgetManager.readTotalRamMb(app),
            companion3dActive = state.companion3dPreviewActive,
            headerCompanion3dActive = state.isHeaderCompanion3dActive,
        )
    }

    suspend fun prepareHeavyConsumer(requested: HeavyConsumer): MemoryTransitionPlan {
        val app = getApplication<Application>()
        val plan = planHeavyConsumer(requested)
        val availBefore = MemoryBudgetManager.readAvailableRamMb(app)
        if (plan.shouldUnloadGemma) {
            llmManager.release()
            val availAfter = MemoryBudgetManager.readAvailableRamMb(app)
            val note = MemoryBudgetManager.describeGemmaRelease(availBefore, availAfter)
            lastGemmaReleaseNote = note
            _uiState.update {
                it.copy(
                    engineState = EngineState.Idle,
                    activeHeavyConsumer = requested,
                    lastUnloadedConsumer = HeavyConsumer.GEMMA_LLM.label,
                    headerCompanion3dPausedForGemma = false,
                    companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                    statusBanner = "${plan.reason}. $note",
                )
            }
            recordDiagnosticsEvent("Gemma unloaded (planner: ${requested.label})")
        } else if (plan.shouldReleaseCompanion3d) {
            _uiState.update {
                it.copy(
                    companion3dPreviewActive = false,
                    headerCompanion3dPausedForGemma = it.isHeaderCompanion3dActive || it.headerCompanion3dPausedForGemma,
                    companion3dResumeAfterGemma = if (it.companion3dPreviewActive) {
                        plan.resumeCompanion3dAfterGemma
                    } else {
                        it.companion3dResumeAfterGemma
                    },
                    companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                    companion3dStatusMessage = plan.reason,
                    activeHeavyConsumer = requested,
                    lastUnloadedConsumer = HeavyConsumer.COMPANION_3D.label,
                    statusBanner = plan.reason,
                )
            }
            recordDiagnosticsEvent("3D companion paused (${plan.reason})")
        } else {
            _uiState.update {
                it.copy(
                    activeHeavyConsumer = requested,
                    headerCompanion3dPausedForGemma = if (requested == HeavyConsumer.GEMMA_LLM) {
                        false
                    } else {
                        it.headerCompanion3dPausedForGemma
                    },
                    companion3dMemoryCheckNonce = if (requested == HeavyConsumer.GEMMA_LLM) {
                        it.companion3dMemoryCheckNonce + 1L
                    } else {
                        it.companion3dMemoryCheckNonce
                    },
                    statusBanner = if (plan.lowMemoryWarning) plan.reason else it.statusBanner,
                )
            }
        }
        return plan
    }

    fun prepareCameraForPhotoToReminder() {
        viewModelScope.launch {
            prepareHeavyConsumer(HeavyConsumer.CAMERA)
        }
    }

    fun processPhotoToReminderText(rawText: String) {
        val draft = DailyCareEngine.extractAppointmentDraftFromText(rawText)
        if (draft == null) {
            showBanner("Could not spot a date or time in that photo. You can add a reminder in Talk.")
        } else {
            _uiState.update { it.copy(pendingAppointmentDraft = draft) }
        }
    }

    fun confirmAppointmentDraft(draft: AppointmentDraft) {
        val timing = ReminderTiming.appointmentTiming(
            dateText = draft.dateText,
            timeText = draft.timeText,
            nowMillis = System.currentTimeMillis(),
        )
        if (timing == null) {
            // Keep the draft open: do not guess a time. The user can dismiss it and add the
            // reminder in Talk with an exact time.
            showBanner(
                "Iris could not read a clear future date and time from that photo, so no reminder " +
                    "was saved. Add it in Talk with the exact time.",
            )
            return
        }
        val outcome = ReminderScheduling.addAndSchedule(
            context = getApplication<Application>(),
            store = localReminderStore,
            message = "${draft.title} (${draft.dateText} ${draft.timeText})",
            triggerAtMillis = timing.triggerAtMillis,
        )
        _uiState.update {
            it.copy(
                pendingAppointmentDraft = null,
                localReminders = localReminderStore.loadAll(),
                statusBanner = outcome.warning
                    ?: "Saved reminder: ${outcome.reminder?.message ?: draft.title}",
            )
        }
        if (outcome.reminder != null) {
            evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.REMINDER_SAVED)
        }
    }

    fun dismissAppointmentDraft() {
        _uiState.update { it.copy(pendingAppointmentDraft = null) }
    }

    fun markStartupClean() {
        SafeModeTracker.markStartupClean(getApplication())
    }

    fun exitSafeMode() {
        SafeModeTracker.exitSafeMode(getApplication())
        _uiState.update { it.copy(isSafeMode = false, statusBanner = "Exited Safe Mode.") }
    }

    fun setRecoverySheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showRecoverySheet = visible) }
    }

    fun setGuidedSetupVisible(visible: Boolean) {
        _uiState.update { it.copy(showGuidedSetup = visible) }
    }

    fun completeGuidedSetup(preferredName: String, lowEnergyDefault: Boolean) {
        val app = getApplication<Application>()
        app.getSharedPreferences("iris_guided_setup", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("guided_setup_done", true)
            .apply()
        if (preferredName.isNotBlank()) {
            val currentAbout = aboutMeStore.load()
            val updatedAbout = currentAbout.copy(
                profile = currentAbout.profile.copy(preferredName = preferredName),
            )
            aboutMeStore.save(updatedAbout)
            _uiState.update { it.copy(aboutMeData = updatedAbout) }
        }
        if (lowEnergyDefault != _uiState.value.prefs.lowEnergyMode) {
            securePrefs.saveLowEnergyMode(lowEnergyDefault)
        }
        _uiState.update {
            it.copy(
                showGuidedSetup = false,
                prefs = it.prefs.copy(lowEnergyMode = lowEnergyDefault),
                statusBanner = "Setup saved. You can re-open it anytime in Settings.",
            )
        }
        triggerCompanionCelebration()
    }

    fun dismissWhatsNew() {
        UpdateChecker.markVersionSeen(getApplication(), BuildConfig.VERSION_NAME)
        _uiState.update { it.copy(showWhatsNew = false) }
    }

    fun checkForUpdatesNow() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            UpdateChecker.markCheckedNow(app)
            UpdateChecker.fetchLatestGitHubRelease(BuildConfig.VERSION_NAME)
                .onSuccess { release ->
                    _uiState.update {
                        it.copy(
                            availableUpdate = release,
                            statusBanner = if (release != null) {
                                "New release ${release.tagName} available."
                            } else {
                                "You are on the latest release (${BuildConfig.VERSION_NAME})."
                            },
                        )
                    }
                }
                .onFailure {
                    showBanner("Could not check GitHub releases while offline.")
                }
        }
    }

    fun addDailyRoutine(title: String, timeLabel: String, kind: RoutineKind) {
        val updated = _uiState.value.dailyRoutines + DailyRoutineItem(
            title = title,
            timeLabel = timeLabel,
            kind = kind,
        )
        dailyRoutineStore.saveAll(updated)
        _uiState.update { it.copy(dailyRoutines = updated) }
        triggerCompanionCelebration()
    }

    fun markDailyRoutineDone(id: String) {
        val updated = _uiState.value.dailyRoutines.map { item ->
            if (item.id == id) item.copy(completedToday = true, snoozedUntilMs = 0L) else item
        }
        dailyRoutineStore.saveAll(updated)
        _uiState.update { it.copy(dailyRoutines = updated) }
        evaluateAndDispatchMoodReaction(taskEvent = CompanionTaskEvent.ROUTINE_COMPLETED)
    }

    fun snoozeDailyRoutine(id: String, snoozeMinutes: Int) {
        val snoozedUntil = DailyCareEngine.computeSnoozeUntilMs(System.currentTimeMillis(), snoozeMinutes)
        val updated = _uiState.value.dailyRoutines.map { item ->
            if (item.id == id) item.copy(snoozedUntilMs = snoozedUntil) else item
        }
        dailyRoutineStore.saveAll(updated)
        _uiState.update {
            it.copy(
                dailyRoutines = updated,
                statusBanner = "Snoozed for $snoozeMinutes minutes.",
            )
        }
    }

    fun dismissCatchUpDigest() {
        _uiState.update { it.copy(gentleCatchUpDigest = null) }
    }

    private fun readSystemRemoveAnimations(context: Context): Boolean {
        return runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    fun setThemeStudioVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showThemeStudioSheet = visible,
                systemRemoveAnimations = readSystemRemoveAnimations(getApplication()),
                optionalThemePacks = themePackManager.listOptionalPackStatuses(),
            )
        }
        if (visible) {
            onWalkthroughEvent(WalkthroughEvent.THEMES_OPENED)
        }
    }

    fun setDiagnosticsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showDiagnosticsSheet = visible) }
    }

    fun updateSpikeDiagnostics(diagnostics: SpikeDiagnostics?) {
        SpikeDiagnosticsStore.update(diagnostics)
    }

    fun recordFilamentFallback(reason: String) {
        recordDiagnosticsEvent("Filament fallback: $reason")
    }

    private fun recordDiagnosticsEvent(message: String) {
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                diagnosticsEvents = appendDiagnosticsEvent(
                    existing = it.diagnosticsEvents,
                    message = message,
                    timestampMs = now,
                ),
            )
        }
    }

    fun selectTheme(themeId: IrisThemeId) {
        if (themeId.isOptionalPack && !themePackManager.isPackInstalledAndVerified(themeId)) {
            installOptionalThemePack(themeId)
            return
        }
        val updated = _uiState.value.themeComfortSettings.copy(activeTheme = themeId)
        themePackManager.saveComfortSettings(updated)
        _uiState.update {
            it.copy(
                themeComfortSettings = updated,
                statusBanner = "Switched theme to ${themeId.displayName}.",
            )
        }
    }

    fun revertToCalmTheme() {
        val updated = themePackManager.revertToCalm()
        _uiState.update {
            it.copy(
                themeComfortSettings = updated,
                statusBanner = "Reverted to Calm default theme.",
            )
        }
    }

    fun setAnimationLevel(level: AnimationLevel) {
        val updated = _uiState.value.themeComfortSettings.copy(animationLevel = level)
        themePackManager.saveComfortSettings(updated)
        _uiState.update { it.copy(themeComfortSettings = updated) }
    }

    fun setCartoonIntensity(intensity: Float) {
        val updated = _uiState.value.themeComfortSettings.copy(
            cartoonIntensity = intensity.coerceIn(0f, 1f),
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update { it.copy(themeComfortSettings = updated) }
    }

    fun toggleCompanionVisible() {
        val nextVisible = !_uiState.value.themeComfortSettings.companionVisible
        val updated = _uiState.value.themeComfortSettings.copy(
            companionVisible = nextVisible,
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update { state ->
            state.copy(
                themeComfortSettings = updated,
                companion3dPreviewActive = if (nextVisible) state.companion3dPreviewActive else false,
                headerCompanion3dPausedForGemma = if (nextVisible) state.headerCompanion3dPausedForGemma else false,
                companion3dResumeAfterGemma = if (nextVisible) state.companion3dResumeAfterGemma else false,
                companion3dMemoryCheckNonce = state.companion3dMemoryCheckNonce + 1L,
                activeHeavyConsumer = if (!nextVisible && state.activeHeavyConsumer == HeavyConsumer.COMPANION_3D) {
                    HeavyConsumer.NONE
                } else {
                    state.activeHeavyConsumer
                },
            )
        }
        if (!nextVisible) {
            cancelWalkthrough()
        }
    }

    fun toggleCompanionSilenced() {
        val nextSilenced = !_uiState.value.themeComfortSettings.companionSilenced
        val updated = _uiState.value.themeComfortSettings.copy(
            companionSilenced = nextSilenced,
        )
        themePackManager.saveComfortSettings(updated)
        if (nextSilenced) {
            voiceSpeaker.stop()
        }
        _uiState.update { state ->
            state.copy(
                themeComfortSettings = updated,
                companion3dPreviewActive = if (nextSilenced) false else state.companion3dPreviewActive,
                headerCompanion3dPausedForGemma = if (nextSilenced) false else state.headerCompanion3dPausedForGemma,
                companion3dResumeAfterGemma = if (nextSilenced) false else state.companion3dResumeAfterGemma,
                companion3dMemoryCheckNonce = state.companion3dMemoryCheckNonce + 1L,
                activeHeavyConsumer = if (nextSilenced && state.activeHeavyConsumer == HeavyConsumer.COMPANION_3D) {
                    HeavyConsumer.NONE
                } else {
                    state.activeHeavyConsumer
                },
            )
        }
    }

    fun toggleLittleVikingAurora() {
        val updated = _uiState.value.themeComfortSettings.copy(
            littleVikingAuroraNight = !_uiState.value.themeComfortSettings.littleVikingAuroraNight,
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update { it.copy(themeComfortSettings = updated) }
    }

    fun toggleNatureAmbientSound() {
        val updated = _uiState.value.themeComfortSettings.copy(
            natureAmbientSoundEnabled = !_uiState.value.themeComfortSettings.natureAmbientSoundEnabled,
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update { it.copy(themeComfortSettings = updated) }
    }

    fun toggleCompanion3dEnabled() {
        val current = _uiState.value.themeComfortSettings.companion3dConfig
        val nextEnabled = !current.enabled
        val updated = _uiState.value.themeComfortSettings.copy(
            companion3dConfig = current.copy(enabled = nextEnabled),
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update {
            it.copy(
                themeComfortSettings = updated,
                companion3dPreviewActive = if (nextEnabled) it.companion3dPreviewActive else false,
                headerCompanion3dPausedForGemma = if (nextEnabled) it.headerCompanion3dPausedForGemma else false,
                companion3dResumeAfterGemma = if (nextEnabled) it.companion3dResumeAfterGemma else false,
                companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                companion3dStatusMessage = if (nextEnabled) {
                    "Experimental 3D Companion enabled for this session."
                } else {
                    "Experimental 3D Companion turned off (using calm 2D companion)."
                },
            )
        }
        if (!nextEnabled && _uiState.value.activeHeavyConsumer == HeavyConsumer.COMPANION_3D) {
            _uiState.update { it.copy(activeHeavyConsumer = HeavyConsumer.NONE) }
        }
    }

    fun toggleCompanion3dNoticeAccepted() {
        val current = _uiState.value.themeComfortSettings.companion3dConfig
        val updated = _uiState.value.themeComfortSettings.copy(
            companion3dConfig = current.copy(
                experimentalNoticeAccepted = !current.experimentalNoticeAccepted,
            ),
        )
        themePackManager.saveComfortSettings(updated)
        _uiState.update { it.copy(themeComfortSettings = updated) }
    }

    fun previewCompanion3d() {
        viewModelScope.launch {
            val state = _uiState.value
            val plan = planHeavyConsumer(HeavyConsumer.COMPANION_3D)
            val availMb = if (plan.projectedAvailableRamMb >= 0L) {
                plan.projectedAvailableRamMb
            } else {
                MemoryBudgetManager.readAvailableRamMb(getApplication())
            }
            val decision = canActivateCompanion3d(
                config = state.themeComfortSettings.companion3dConfig,
                isSafeMode = state.isSafeMode,
                isLowEnergyMode = state.prefs.lowEnergyMode,
                availableRamMb = availMb,
            )
            if (!decision.allowed) {
                _uiState.update {
                    it.copy(
                        companion3dPreviewActive = false,
                        companion3dResumeAfterGemma = false,
                        companion3dStatusMessage = decision.reason,
                        statusBanner = decision.reason,
                    )
                }
                return@launch
            }
            lastGemmaReleaseNote = null
            prepareHeavyConsumer(HeavyConsumer.COMPANION_3D)
            val message = listOfNotNull(decision.reason, lastGemmaReleaseNote).joinToString(" ")
            _uiState.update {
                it.copy(
                    companion3dPreviewActive = true,
                    companion3dResumeAfterGemma = false,
                    companion3dStatusMessage = message,
                    statusBanner = message,
                )
            }
            recordDiagnosticsEvent("3D companion preview opened")
        }
    }

    fun closeCompanion3dPreview() {
        viewModelScope.launch {
            if (_uiState.value.activeHeavyConsumer == HeavyConsumer.COMPANION_3D) {
                prepareHeavyConsumer(HeavyConsumer.NONE)
            }
            _uiState.update {
                it.copy(
                    companion3dPreviewActive = false,
                    companion3dResumeAfterGemma = false,
                    companion3dStatusMessage = "Returned to 2D Companion.",
                    statusBanner = "Returned to 2D Companion.",
                )
            }
            recordDiagnosticsEvent("3D companion preview closed")
        }
    }

    fun installOptionalThemePack(themeId: IrisThemeId) {
        themePackManager.installOptionalPack(themeId)
            .onSuccess {
                val updatedSettings = _uiState.value.themeComfortSettings.copy(activeTheme = themeId)
                themePackManager.saveComfortSettings(updatedSettings)
                _uiState.update {
                    it.copy(
                        themeComfortSettings = updatedSettings,
                        optionalThemePacks = themePackManager.listOptionalPackStatuses(),
                        statusBanner = "${themeId.displayName} pack installed & verified.",
                    )
                }
            }
            .onFailure { err ->
                showBanner("Could not install ${themeId.displayName}: ${err.message}")
            }
    }

    fun removeOptionalThemePack(themeId: IrisThemeId) {
        val updatedSettings = themePackManager.removeOptionalPack(themeId)
        _uiState.update {
            it.copy(
                themeComfortSettings = updatedSettings,
                optionalThemePacks = themePackManager.listOptionalPackStatuses(),
                statusBanner = "Removed ${themeId.displayName} pack.",
            )
        }
    }

    fun startShowMeHowTour() {
        val updatedSettings = _uiState.value.themeComfortSettings.copy(companionVisible = true)
        themePackManager.saveComfortSettings(updatedSettings)
        _uiState.update {
            it.copy(
                themeComfortSettings = updatedSettings,
                showMeHowGuide = ShowMeHowGuide.defaultTour(),
                activeSection = AppSection.TODAY,
            )
        }
    }

    fun advanceShowMeHowTour() {
        val current = _uiState.value.showMeHowGuide ?: return
        val next = current.advanceOnDone()
        _uiState.update {
            it.copy(
                showMeHowGuide = if (next.isActive) next else null,
                statusBanner = if (next.isCompleted) "Guided tour finished — you are all set!" else it.statusBanner,
            )
        }
        if (next.isCompleted) {
            triggerCompanionCelebration()
        }
    }

    fun dismissShowMeHowTour() {
        _uiState.update { it.copy(showMeHowGuide = null) }
    }

    fun startWalkthroughFromHelp() {
        val started = WalkthroughState().start()
        applyWalkthroughState(started, navigateHome = true)
    }

    fun resumeWalkthroughFromHelp() {
        val current = _uiState.value.walkthroughState
        val next = if (current.canResume) current.resume() else WalkthroughState().start()
        applyWalkthroughState(next, navigateHome = true)
    }

    fun pauseWalkthrough() {
        applyWalkthroughState(_uiState.value.walkthroughState.pause())
    }

    fun resumeWalkthrough() {
        applyWalkthroughState(_uiState.value.walkthroughState.resume())
    }

    fun skipWalkthroughStep() {
        applyWalkthroughState(_uiState.value.walkthroughState.skip())
    }

    fun repeatWalkthroughStep() {
        val next = _uiState.value.walkthroughState.repeat()
        CompanionCaptionTracker.enable()
        applyWalkthroughState(next)
    }

    fun cancelWalkthrough() {
        val current = _uiState.value.walkthroughState
        if (!current.isActive && !current.isPaused) return
        applyWalkthroughState(current.cancel())
    }

    fun onWalkthroughEvent(event: WalkthroughEvent) {
        val current = _uiState.value.walkthroughState
        if (!current.isActive) return
        val next = current.onEvent(event)
        if (next != current) {
            applyWalkthroughState(next)
        }
    }

    private fun applyWalkthroughState(
        next: WalkthroughState,
        navigateHome: Boolean = false,
    ) {
        securePrefs.saveWalkthroughProgressRaw(WalkthroughProgressCodec.encode(next.toProgress()))
        CompanionCaptionTracker.setGuidedCaption(next.currentStep?.caption)
        _uiState.update { state ->
            state.copy(
                walkthroughState = next,
                activeSection = if (navigateHome) AppSection.TODAY else state.activeSection,
                showLowEnergyHome = if (navigateHome) false else state.showLowEnergyHome,
                statusBanner = if (next.status == WalkthroughStatus.COMPLETED) {
                    "Walkthrough finished. You can revisit it from Help anytime."
                } else {
                    state.statusBanner
                },
            )
        }
    }

    fun triggerCompanionCelebration(durationMs: Long = MoodReactionPolicy.TASK_COMPLETE_DURATION_MS) {
        val state = _uiState.value
        if (!state.themeComfortSettings.companionVisible ||
            state.themeComfortSettings.companionSilenced ||
            state.prefs.lowEnergyMode ||
            state.effectiveAnimationLevel == AnimationLevel.OFF
        ) {
            return
        }
        companionCelebrationJob?.cancel()
        companionCelebrationJob = viewModelScope.launch {
            _uiState.update { it.copy(companionCelebrating = true) }
            delay(durationMs.coerceIn(400L, MoodReactionPolicy.MAX_REACTION_DURATION_MS))
            _uiState.update { it.copy(companionCelebrating = false) }
        }
    }

    private fun evaluateAndDispatchMoodReaction(
        replyText: String? = null,
        taskEvent: CompanionTaskEvent = CompanionTaskEvent.NONE,
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val comfort = MoodReactionComfortGate(
                companionVisible = state.themeComfortSettings.companionVisible,
                companionSilenced = state.themeComfortSettings.companionSilenced,
                animationsEnabled = state.effectiveAnimationLevel != AnimationLevel.OFF,
                isLowEnergyMode = state.prefs.lowEnergyMode,
                is3dActive = state.isHeaderCompanion3dActive,
            )
            val nowMs = SystemClock.elapsedRealtime()
            val decision = MoodReactionPolicy.evaluate(
                replyText = replyText,
                taskEvent = taskEvent,
                comfort = comfort,
                nowMs = nowMs,
                lastReactionAtMs = lastMoodReactionAtMs,
            )
            if (!decision.hasReaction) return@launch

            lastMoodReactionAtMs = nowMs
            val reaction = ActiveMoodReaction(
                id = ++moodReactionNonce,
                kind = decision.kind,
                durationMs = decision.durationMs,
            )
            _uiState.update { it.copy(activeMoodReaction = reaction) }
            recordDiagnosticsEvent("Mood reaction: ${decision.kind.name.lowercase(Locale.US)}")
            moodReactionClearJob?.cancel()
            moodReactionClearJob = viewModelScope.launch {
                delay(decision.durationMs)
                _uiState.update { current ->
                    if (current.activeMoodReaction?.id == reaction.id) {
                        current.copy(activeMoodReaction = null)
                    } else {
                        current
                    }
                }
            }
            if (decision.triggerCelebrateState) {
                triggerCompanionCelebration(durationMs = decision.durationMs)
            }
        }
    }

    fun setMlPacksSheetVisible(visible: Boolean) {
        if (visible) {
            refreshMlPacksAndReindexStatus()
        }
        _uiState.update { it.copy(showMlPacksSheet = visible) }
    }

    fun refreshMlPacksAndReindexStatus() {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(
                mlPackStatuses = mlPackManager.listPackStatuses(),
                totalMlPackMb = mlPackManager.totalInstalledPackMb(),
                reindexStatus = BackgroundReindexScheduler.getLastReindexStatus(app),
            )
        }
    }

    fun installMlPack(id: OptionalMlPackId) {
        if (_uiState.value.busyMlPackId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMlPackId = id) }
            val result = mlPackManager.installPack(id)
            refreshMlPacksAndReindexStatus()
            _uiState.update { state ->
                val banner = result.fold(
                    onSuccess = { "${it.spec.displayName} installed and SHA-256 verified." },
                    onFailure = { it.message ?: "Pack download failed. Built-in fallback remains active." },
                )
                state.copy(busyMlPackId = null, statusBanner = banner)
            }
        }
    }

    fun removeMlPack(id: OptionalMlPackId) {
        if (_uiState.value.busyMlPackId != null) return
        mlPackManager.removePack(id)
        refreshMlPacksAndReindexStatus()
        _uiState.update {
            it.copy(statusBanner = "Optional pack removed. 0 MB built-in fallback active.")
        }
    }

    fun reindexMemoriesNow() {
        if (_uiState.value.reindexBusy) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(reindexBusy = true) }
            val currentHeavy = if (_uiState.value.engineState is EngineState.Ready) {
                HeavyConsumer.GEMMA_LLM
            } else {
                _uiState.value.activeHeavyConsumer
            }
            val result = BackgroundReindexScheduler.runReindexNow(
                context = getApplication(),
                currentHeavyConsumer = currentHeavy,
                onUnloadGemma = {
                    viewModelScope.launch {
                        llmManager.release()
                        _uiState.update {
                            it.copy(
                                engineState = EngineState.Idle,
                                lastUnloadedConsumer = HeavyConsumer.GEMMA_LLM.label,
                                headerCompanion3dPausedForGemma = false,
                                companion3dMemoryCheckNonce = it.companion3dMemoryCheckNonce + 1L,
                            )
                        }
                        recordDiagnosticsEvent("Gemma unloaded (embeddings re-index)")
                    }
                },
            )
            _uiState.update { state ->
                result.fold(
                    onSuccess = { status ->
                        state.copy(
                            reindexBusy = false,
                            reindexStatus = status,
                            statusBanner = "Re-indexed ${status.lastItemCount} memories using ${status.activeBackendLabel}.",
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            reindexBusy = false,
                            statusBanner = err.message ?: "Could not re-index memories.",
                        )
                    },
                )
            }
        }
    }

    fun runStudioBenchmark() {
        if (_uiState.value.benchmarkBusy) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(benchmarkBusy = true) }
            val report = runCatching { StudioBenchmarkEngine.runBenchmark(getApplication()) }.getOrNull()
            _uiState.update {
                it.copy(
                    benchmarkBusy = false,
                    benchmarkReport = report,
                    statusBanner = report?.summary?.headline ?: "Benchmark could not complete.",
                )
            }
        }
    }

    companion object {
        const val DEFAULT_IMAGE_PROMPT = "Describe this image clearly."
        const val DEFAULT_DOCUMENT_PROMPT = "Summarise this document clearly."
        private const val TEST_SENTENCE =
            "Hello, I am your Little Viking. I am here beside you, calm and ready to help. Take a slow breath with me, and tell me what you need."
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024L
    val mb = kb * 1024L
    val gb = mb * 1024L
    return when {
        bytes < kb -> "$bytes B"
        bytes < mb -> "${bytes / kb} KB"
        bytes < gb -> String.format(Locale.US, "%.1f MB", bytes.toDouble() / mb)
        else -> String.format(Locale.US, "%.1f GB", bytes.toDouble() / gb)
    }
}
