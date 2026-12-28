package au.iris.local.ui

import au.iris.local.ui.theme.IrisButtonRole
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedAssistChip as AssistChip
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.ButtonDefaults
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import au.iris.local.ui.theme.IrisThemedIconButton as FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import au.iris.local.companion.ActiveMoodReaction
import au.iris.local.companion.CompanionState
import au.iris.local.companion.VoiceMacro
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeComfortSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import au.iris.local.BuildConfig
import au.iris.local.MainActivity
import au.iris.local.audio.ScribeState
import au.iris.local.tools.LocalReminder
import au.iris.local.eval.AdversarialEvalSuite
import au.iris.local.eval.EvalSuiteReport
import au.iris.local.eval.PersonalEvalSuite
import au.iris.local.eval.Phase1EvalRunner
import au.iris.local.life.DailyCareEngine
import au.iris.local.llm.EngineState
import au.iris.local.llm.ImagePreprocessor
import au.iris.local.model.ModelSpec
import au.iris.local.model.ModelStatus
import au.iris.local.model.MoonshineVariant
import au.iris.local.studio.IrisStudioScreen
import au.iris.local.model.Sha256Verifier
import au.iris.local.model.VoiceModelStatus
import au.iris.local.security.BackupManager
import au.iris.local.security.MemoryItem
import au.iris.local.security.RecoverySheetDialog
import au.iris.local.security.SafeModeBanner
import au.iris.local.security.VaultBackupPayload
import au.iris.local.system.UpdateChecker
import au.iris.local.tools.LocalDocumentReader
import au.iris.local.tools.LocalSearchResult
import au.iris.local.tools.LocalToolAction
import au.iris.local.tools.PendingDocumentAttachment
import au.iris.local.tools.QuickNote
import au.iris.local.tools.QuickPrompt
import au.iris.local.tools.SearchResultKind
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import au.iris.local.companion.guide.CompanionCaptionBar
import au.iris.local.companion.guide.CompanionCaptionTracker
import au.iris.local.companion.guide.GuideHighlightOverlay
import au.iris.local.companion.guide.GuidePresentDirection
import au.iris.local.companion.guide.GuideRect
import au.iris.local.companion.guide.GuideTargetId
import au.iris.local.companion.guide.GuideTargetRegistry
import au.iris.local.companion.guide.GuideWalkthroughBar
import au.iris.local.companion.guide.LocalGuideTargetRegistry
import au.iris.local.companion.guide.WalkthroughEvent
import au.iris.local.companion.guide.registerGuideTarget
import au.iris.local.companion.guide.resolveGuideGestureDirection
import au.iris.local.ui.theme.IrisLocalTheme
import au.iris.local.ui.theme.IrisScrim
import au.iris.local.ui.theme.LocalIrisSkin
import au.iris.local.ui.theme.irisBarTrim
import au.iris.local.ui.theme.IrisNavIcon
import au.iris.local.ui.theme.irisCardTrim
import au.iris.local.ui.theme.isKitLookActive
import au.iris.local.ui.theme.IrisSquishyIconButton
import au.iris.local.ui.theme.IrisSquishyRadioButton
import au.iris.local.ui.theme.IrisSquishySlider
import au.iris.local.ui.theme.IrisThemeOption
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun IrisLocalApp(
    viewModel: IrisViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val captionState by CompanionCaptionTracker.state.collectAsState()
    val guideRegistry = remember { GuideTargetRegistry() }
    val guideBounds by guideRegistry.bounds.collectAsState()
    var guideViewport by remember { mutableStateOf<GuideRect?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showTodaysOneThingDialog by rememberSaveable { mutableStateOf(false) }
    var dismissedMismatchSha by remember { mutableStateOf<String?>(null) }
    var fallbackExportTarget by remember { mutableStateOf<Pair<String?, String>?>(null) }
    val rootContext = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.markStartupClean()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.cancelWalkthrough()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeWalkthroughTarget = if (state.walkthroughState.isActive) {
        state.walkthroughState.currentStep?.targetId
    } else {
        null
    }
    val rawGuideDirection = remember(activeWalkthroughTarget, guideViewport, guideBounds) {
        val target = activeWalkthroughTarget
        val vp = guideViewport
        if (target != null && vp != null) {
            guideRegistry.resolveDirection(target, vp)
        } else {
            GuidePresentDirection.NONE
        }
    }
    val guidePresentDirection = resolveGuideGestureDirection(
        walkthroughActive = state.walkthroughState.isActive,
        companionVisible = state.themeComfortSettings.companionVisible,
        companionState = state.companionState,
        isSpeaking = state.isSpeaking,
        isLowEnergyMode = state.prefs.lowEnergyMode,
        isSafeMode = state.isSafeMode,
        animationsEnabled = state.effectiveAnimationLevel != au.iris.local.theme.AnimationLevel.OFF,
        targetDirection = rawGuideDirection,
    )

    LaunchedEffect(state.screenBrightnessOverride) {
        val brightness = state.screenBrightnessOverride ?: return@LaunchedEffect
        val activity = rootContext as? Activity ?: return@LaunchedEffect
        val lp = activity.window.attributes
        lp.screenBrightness = brightness.coerceIn(0.05f, 1.0f)
        activity.window.attributes = lp
    }

    LaunchedEffect(state.modelStatus) {
        if (state.modelStatus !is ModelStatus.ChecksumMismatchConfirmationRequired) {
            dismissedMismatchSha = null
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importModelFromUri(uri)
        }
    }

    IrisLocalTheme(
        themeOption = state.prefs.themeOption,
        bodyFontSizeSp = state.prefs.bodyFontSizeSp,
        lowEnergyMode = state.prefs.lowEnergyMode,
        themeComfortSettings = state.themeComfortSettings,
    ) {
        CompositionLocalProvider(LocalGuideTargetRegistry provides guideRegistry) {
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                IrisTopBar(
                    lowEnergyMode = state.prefs.lowEnergyMode,
                    themeComfortSettings = state.themeComfortSettings,
                    effectiveAnimationLevel = state.effectiveAnimationLevel,
                    companionState = state.companionState,
                    isSpeaking = state.isSpeaking,
                    headerCompanion3dPausedForGemma = state.headerCompanion3dPausedForGemma,
                    memoryCheckSignal = Pair(state.engineState, state.companion3dMemoryCheckNonce),
                    activeMoodReaction = state.activeMoodReaction,
                    groundingSheetVisible = state.groundingSheetVisible,
                    guidePresentDirection = guidePresentDirection,
                    onToggleLowEnergy = viewModel::toggleLowEnergyMode,
                    onOpenGrounding = { viewModel.setGroundingSheetVisible(true) },
                    onFilamentFallback = viewModel::recordFilamentFallback,
                )
            },
            bottomBar = {
                if (!state.showLowEnergyHome) {
                    IrisBottomNav(
                        activeSection = state.activeSection,
                        onSelectSection = viewModel::selectSection,
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (state.isSafeMode) {
                    SafeModeBanner(
                        onExitSafeMode = viewModel::exitSafeMode,
                        onOpenRecovery = { viewModel.setRecoverySheetVisible(true) },
                    )
                }
                CompanionCaptionBar(
                    captionState = captionState,
                    onDismiss = { CompanionCaptionTracker.dismiss() },
                    onEnable = { CompanionCaptionTracker.enable() },
                )
                if (state.walkthroughState.isActive || state.walkthroughState.isPaused) {
                    GuideWalkthroughBar(
                        walkthroughState = state.walkthroughState,
                        onSkip = viewModel::skipWalkthroughStep,
                        onPause = viewModel::pauseWalkthrough,
                        onResume = viewModel::resumeWalkthrough,
                        onRepeat = viewModel::repeatWalkthroughStep,
                        onCancel = viewModel::cancelWalkthrough,
                    )
                }
                if (state.prefs.irisPaused) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Iris automations paused",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { viewModel.setIrisPaused(false) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Resume")
                            }
                        }
                    }
                }
                state.statusBanner?.let { banner ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = viewModel::clearBanner,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }

                state.driveFallbackChat?.let { (failedChatId, failedChatTitle) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Couldn't reach Google Drive — Save to phone or Share instead?",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    viewModel.dismissDriveFallback()
                                    fallbackExportTarget = failedChatId to failedChatTitle
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Save / Share")
                            }
                            TextButton(
                                onClick = viewModel::dismissDriveFallback,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }

                if (state.showLowEnergyHome && state.prefs.lowEnergyMode) {
                    LowEnergyHomeView(
                        todaysOneThing = state.todaysOneThing,
                        modelStatus = state.modelStatus,
                        pendingToolAction = state.pendingToolAction,
                        onTalk = viewModel::openLowEnergyTalk,
                        onGrounding = { viewModel.setGroundingSheetVisible(true) },
                        onTodaysOneThing = { showTodaysOneThingDialog = true },
                        onOpenSupport = { viewModel.selectSection(AppSection.SUPPORT) },
                        onOpenModels = { viewModel.selectSection(AppSection.MODEL_SETUP) },
                        onOpenSettings = { viewModel.selectSection(AppSection.SETTINGS) },
                        onConfirmToolAction = viewModel::confirmPendingToolAction,
                        onCancelToolAction = viewModel::cancelPendingToolAction,
                    )
                } else {
                    when (state.activeSection) {
                        AppSection.TODAY -> TodayHomeView(
                            preferredName = state.aboutMeData.profile.preferredName,
                            isOnline = rememberNetworkAvailable() && state.prefs.hasGeminiKey,
                            isIrisPaused = state.prefs.irisPaused,
                            lowEnergyMode = state.prefs.lowEnergyMode,
                            primaryAction = selectPrimaryTodayAction(
                                upcomingAppointments = state.calendarEvents.map { it.title },
                                dueRoutines = state.dailyRoutines.filter {
                                    DailyCareEngine.isRoutineDueNow(it, System.currentTimeMillis())
                                },
                                pendingBills = state.extractedBills.map {
                                    "${it.merchant}${it.totalAud?.let { amt -> ": $amt" }.orEmpty()}"
                                },
                                dailyBriefingSummary = state.dailyBriefing?.toSpokenSummary(),
                            ),
                            catchUpDigest = state.gentleCatchUpDigest,
                            showWhatsNew = state.showWhatsNew,
                            whatsNewVersion = BuildConfig.VERSION_NAME,
                            availableUpdate = state.availableUpdate,
                            routines = state.dailyRoutines,
                            pendingAppointmentDraft = state.pendingAppointmentDraft,
                            isListeningMic = state.scribeState is ScribeState.Listening,
                            themeComfortSettings = state.themeComfortSettings,
                            effectiveAnimationLevel = state.effectiveAnimationLevel,
                            companionState = state.companionState,
                            isSpeaking = state.isSpeaking,
                            showMeHowStep = state.showMeHowGuide?.currentStep,
                            onOpenThemeStudio = { viewModel.setThemeStudioVisible(true) },
                            onToggleSilenceCompanion = viewModel::toggleCompanionSilenced,
                            onHideCompanion = viewModel::toggleCompanionVisible,
                            onAdvanceShowMeHow = viewModel::advanceShowMeHowTour,
                            onDismissShowMeHow = viewModel::dismissShowMeHowTour,
                            onPrimaryActionTap = { action ->
                                when (action.kind) {
                                    PrimaryTodayActionKind.ROUTINE -> {
                                        val firstDue = state.dailyRoutines.firstOrNull { !it.completedToday }
                                        if (firstDue != null) viewModel.markDailyRoutineDone(firstDue.id)
                                    }
                                    else -> viewModel.selectSection(AppSection.CHAT)
                                }
                            },
                            onTogglePauseIris = { viewModel.setIrisPaused(!state.prefs.irisPaused) },
                            onToggleLowEnergy = viewModel::toggleLowEnergyMode,
                            onDismissCatchUp = viewModel::dismissCatchUpDigest,
                            onDismissWhatsNew = viewModel::dismissWhatsNew,
                            onOpenPhotoToReminderCamera = {
                                viewModel.prepareCameraForPhotoToReminder()
                                viewModel.selectSection(AppSection.CHAT)
                            },
                            onOpenPhotoToReminderGallery = {
                                viewModel.prepareCameraForPhotoToReminder()
                                viewModel.selectSection(AppSection.CHAT)
                            },
                            onConfirmAppointmentDraft = viewModel::confirmAppointmentDraft,
                            onDismissAppointmentDraft = viewModel::dismissAppointmentDraft,
                            onAddRoutine = viewModel::addDailyRoutine,
                            onMarkRoutineDone = viewModel::markDailyRoutineDone,
                            onSnoozeRoutine = viewModel::snoozeDailyRoutine,
                            onToggleMic = {
                                if (state.scribeState is ScribeState.Listening) {
                                    viewModel.stopOfflineDictation()
                                } else {
                                    viewModel.selectSection(AppSection.CHAT)
                                    viewModel.startOfflineDictation()
                                }
                            },
                            onOpenTalk = { viewModel.selectSection(AppSection.CHAT) },
                            canResumeWalkthrough = state.walkthroughState.canResume,
                            onHelpOpened = { viewModel.onWalkthroughEvent(WalkthroughEvent.HELP_OPENED) },
                            onStartWalkthrough = viewModel::startWalkthroughFromHelp,
                            onResumeWalkthrough = viewModel::resumeWalkthroughFromHelp,
                        )

                        AppSection.CHAT -> ChatScreen(
                            state = state,
                            onSendMessage = viewModel::sendLocalMessage,
                            onAttachImage = viewModel::attachImageFromUri,
                            onToggleFineText = viewModel::togglePendingImageFineText,
                            onClearPendingImage = viewModel::clearPendingImage,
                            onAttachDocument = viewModel::attachDocumentFromUri,
                            onClearPendingDocument = viewModel::clearPendingDocument,
                            onStopGenerating = viewModel::stopGenerating,
                            onNewChat = viewModel::startNewChat,
                            onOpenChat = viewModel::openArchivedChat,
                            onDeleteChat = viewModel::deleteArchivedChat,
                            onBuildExport = viewModel::buildChatExportContentAsync,
                            onBuildActiveChatMarkdown = viewModel::buildActiveChatMarkdownExport,
                            onBuildNotesMarkdown = viewModel::buildNotesMarkdownExport,
                            onSaveExportToUri = viewModel::saveExportContentToUri,
                            onStageShareExport = viewModel::stageShareExportFile,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSaveToMemory = viewModel::addMemoryFact,
                            onRequestGeminiOnline = viewModel::requestAskGeminiOnline,
                            onOpenModelSetup = { viewModel.selectSection(AppSection.MODEL_SETUP) },
                            onReturnToLowEnergyHome = viewModel::openLowEnergyHome,
                            onVoiceInputUnavailable = {
                                viewModel.showBanner("Voice recognition is not available on this device.")
                            },
                            onImageUnavailable = { message -> viewModel.showBanner(message) },
                            onStartOfflineDictation = viewModel::startOfflineDictation,
                            onStopOfflineDictation = viewModel::stopOfflineDictation,
                            onConsumePendingDictation = viewModel::clearPendingDictationText,
                            onTranslateText = viewModel::translateTextOffline,
                            onToggleSpeakMessage = viewModel::toggleSpeakMessage,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onConfirmToolAction = viewModel::confirmPendingToolAction,
                            onCancelToolAction = viewModel::cancelPendingToolAction,
                            onHandleVoiceConfirmation = viewModel::handleVoiceConfirmation,
                            onDeleteQuickNote = viewModel::deleteQuickNote,
                            onMarkReminderDone = viewModel::markReminderDone,
                            onDeleteReminder = viewModel::deleteReminder,
                            onUpdateReminder = viewModel::updateReminder,
                            onConsumeQuickAction = viewModel::consumeQuickAction,
                            onOpenCompanionControls = { viewModel.setCompanionControlsSheetVisible(true) },
                            onOpenWorkspaceHub = { viewModel.setWorkspaceHubSheetVisible(true) },
                            onOpenLifeAndWebHub = { viewModel.setLifeAndWebHubSheetVisible(true) },
                            onOpenBriefingAndExtras = { viewModel.setBriefingAndExtrasSheetVisible(true) },
                            onOpenNotOkaySupport = { viewModel.setNotOkaySupportSheetVisible(true) },
                            onConfirmVoiceMacro = viewModel::confirmPendingVoiceMacro,
                            onCancelVoiceMacro = viewModel::cancelPendingVoiceMacro,
                        )

                        AppSection.STUDIO -> IrisStudioScreen(
                            originalBitmap = state.studioOriginalBitmap,
                            currentBitmap = state.studioCurrentBitmap,
                            editSummary = state.studioEditSummary,
                            selectedPreset = state.studioSelectedPreset,
                            selectedStrength = state.studioSelectedStrength,
                            isProcessing = state.studioIsProcessing,
                            canUndo = state.studioCanUndo,
                            canRedo = state.studioCanRedo,
                            showKeepReview = state.studioShowKeepReview,
                            stripLocationData = state.studioStripLocationData,
                            smartResultTitle = state.studioSmartResultTitle,
                            smartResult = state.studioSmartResult,
                            hfZeroGpuSpaceUrl = state.prefs.hfZeroGpuSpaceUrl,
                            hasPollinationsKey = state.prefs.hasPollinationsKey,
                            pendingGenerativeConsent = state.studioPendingGenerativeConsent,
                            generativeProgressLabel = state.studioGenerativeProgressLabel,
                            accessibilityPreviewMode = state.studioAccessibilityPreviewMode,
                            savedPresets = state.studioSavedPresets,
                            albumCleanCandidates = state.studioAlbumCleanCandidates,
                            slideshowSlides = state.studioSlideshowSlides,
                            onPickPhoto = viewModel::loadStudioPhoto,
                            onScanDocument = viewModel::loadScannedDocumentPhoto,
                            onAutoEnhance = viewModel::applyStudioAutoEnhance,
                            onCutoutSubject = viewModel::applyStudioCutout,
                            onBlurBackground = viewModel::applyStudioBlurBackground,
                            onApplyPrivacyBlur = viewModel::applyStudioPrivacyBlur,
                            onApplyMagicEraser = viewModel::applyStudioMagicEraser,
                            onUpscaleAndRestore = viewModel::applyStudioUpscaleAndRestore,
                            onApplyPassportCrop = viewModel::applyStudioPassportCrop,
                            onCreateCollage = viewModel::createStudioCollage,
                            onApplyCardFrame = viewModel::applyStudioCardFrame,
                            onSelectAccessibilityPreview = viewModel::setStudioAccessibilityPreviewMode,
                            onSavePreset = viewModel::saveCurrentStudioPreset,
                            onApplySavedPreset = viewModel::applySavedStudioPreset,
                            onScanAlbumCleanup = viewModel::scanStudioAlbumForCleanup,
                            onArchiveCandidate = viewModel::moveStudioCandidateToArchive,
                            onDismissAlbumCleanup = viewModel::dismissStudioAlbumCleanup,
                            onStartSlideshow = viewModel::startStudioSlideshow,
                            onSpeakSlideshowCaption = viewModel::speakSlideshowCaption,
                            onStopSlideshowSpeech = viewModel::stopSlideshowSpeech,
                            onCloseSlideshow = viewModel::closeStudioSlideshow,
                            onSelectPreset = viewModel::applyStudioFilter,
                            onSelectStrength = viewModel::setStudioStrength,
                            onUndo = viewModel::studioUndo,
                            onRedo = viewModel::studioRedo,
                            onResetToOriginal = viewModel::studioResetToOriginal,
                            onKeepEdit = viewModel::studioKeepLastEdit,
                            onTryAgain = viewModel::studioTryAgainLastEdit,
                            onRunCommand = viewModel::executeStudioCommand,
                            onSmartSuggestion = viewModel::requestStudioSmartSuggestion,
                            onDescribeAloud = viewModel::describeStudioPhotoAloud,
                            onDismissSmartResult = viewModel::clearStudioSmartResult,
                            onToggleStripLocationData = viewModel::setStudioStripLocationData,
                            onSaveToStudio = viewModel::saveStudioPhoto,
                            onSharePhoto = viewModel::shareStudioPhoto,
                            onSaveGenerativeSettings = viewModel::saveStudioGenerativeSettings,
                            onClearPollinationsKey = viewModel::clearPollinationsApiKey,
                            onRequestGenerative = viewModel::requestStudioGenerative,
                            onResolveGenerativeConsent = viewModel::resolveStudioGenerativeConsent,
                            onCancelGenerativeJob = viewModel::cancelStudioGenerativeJob,
                            onShowMessage = viewModel::showBanner,
                            onOpenMlPacks = { viewModel.setMlPacksSheetVisible(true) },
                        )

                        AppSection.MODEL_SETUP -> ModelSetupScreen(
                            modelStatus = state.modelStatus,
                            engineState = state.engineState,
                            voiceModelStatus = state.voiceModelStatus,
                            selectedVoiceVariant = state.selectedVoiceVariant,
                            onSelectVoiceVariant = viewModel::selectVoiceVariant,
                            onStartOrResume = { viewModel.startOrResumeModelDownload(allowCellular = false) },
                            onScheduleWifi = viewModel::scheduleWifiBackgroundDownload,
                            onPause = viewModel::pauseModelDownload,
                            onCancel = viewModel::cancelModelDownload,
                            onConfirmMismatch = viewModel::confirmMismatchedModelDownload,
                            onRejectMismatch = viewModel::rejectMismatchedModelDownload,
                            onImportFromDownloads = { openDocumentLauncher.launch(arrayOf("*/*")) },
                            onLoadEngine = { path -> viewModel.warmUpEngine(path) },
                            onDeleteModel = viewModel::deleteInstalledModel,
                            onStartVoiceDownload = viewModel::startVoiceModelDownload,
                            onCancelVoiceDownload = viewModel::cancelVoiceModelDownload,
                            onDeleteVoiceModel = viewModel::deleteVoiceModel,
                        )

                        AppSection.SUPPORT -> SupportScreen(
                            onOpenGrounding = { viewModel.setGroundingSheetVisible(true) },
                        )

                        AppSection.SETTINGS -> SettingsAndEvalScreen(
                            state = state,
                            onThemeSelected = viewModel::setThemeOption,
                            onFontSizeChanged = viewModel::setBodyFontSizeSp,
                            onThinkingChanged = viewModel::setThinkingEnabled,
                            onAutoReadRepliesChanged = viewModel::setAutoReadRepliesAloud,
                            onPreferGpuBackendChanged = viewModel::setPreferGpuBackend,
                            onSaveEmbeddingModelPath = viewModel::setEmbeddingModelPath,
                            onSaveGeminiKey = viewModel::saveGeminiApiKey,
                            onAddMemoryFact = viewModel::addMemoryFact,
                            onUpdateMemoryFact = viewModel::updateMemoryFact,
                            onToggleMemoryFact = viewModel::toggleMemoryFact,
                            onDeleteMemoryFact = viewModel::deleteMemoryFact,
                            onSaveWattleBridgeUrl = viewModel::saveWattleBridgeUrl,
                            onSaveBridgeToken = viewModel::saveBridgeToken,
                            onSetDriveAutoSave = viewModel::setDriveAutoSaveEnabled,
                            onSyncChatsToDriveNow = viewModel::syncChatsToDriveNow,
                            onBuildEncryptedVault = viewModel::buildEncryptedVaultAsync,
                            onSaveVaultToUri = viewModel::saveExportContentToUri,
                            onStageShareVault = viewModel::stageShareExportFile,
                            onDecryptVaultFromUri = viewModel::decryptVaultFromUri,
                            onApplyVaultRestore = viewModel::applyVaultRestore,
                            onAddQuickPrompt = viewModel::addQuickPrompt,
                            onDeleteQuickPrompt = viewModel::deleteQuickPrompt,
                            onResetQuickPrompts = viewModel::resetQuickPromptsToDefaults,
                            onClearTemporaryCache = viewModel::clearTemporaryCache,
                            onRunPhase1Eval = viewModel::runPhase1Eval,
                            onRunPersonalEval = viewModel::runPersonalEvalSuite,
                            onOpenCompanionControls = { viewModel.setCompanionControlsSheetVisible(true) },
                            onOpenWorkspaceHub = { viewModel.setWorkspaceHubSheetVisible(true) },
                            onOpenLifeAndWebHub = { viewModel.setLifeAndWebHubSheetVisible(true) },
                            onOpenBriefingAndExtras = { viewModel.setBriefingAndExtrasSheetVisible(true) },
                            onOpenNotOkaySupport = { viewModel.setNotOkaySupportSheetVisible(true) },
                            onOpenRecoveryGuide = { viewModel.setRecoverySheetVisible(true) },
                            onOpenGuidedSetup = { viewModel.setGuidedSetupVisible(true) },
                            onOpenThemeStudio = { viewModel.setThemeStudioVisible(true) },
                            onOpenMlPacks = { viewModel.setMlPacksSheetVisible(true) },
                            onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) },
                            onCheckForUpdates = viewModel::checkForUpdatesNow,
                        )
                    }
                }
            }
        }
        GuideHighlightOverlay(
            registry = guideRegistry,
            activeTarget = activeWalkthroughTarget,
            onViewportChanged = { guideViewport = it },
        )
        }
        }

        if (state.showRecoverySheet) {
            RecoverySheetDialog(
                onDismiss = { viewModel.setRecoverySheetVisible(false) },
                onExportEverything = {
                    viewModel.setRecoverySheetVisible(false)
                    viewModel.runNightlyBackupNow()
                },
            )
        }

        if (state.showGuidedSetup) {
            GuidedSetupDialog(
                initialName = state.aboutMeData.profile.preferredName,
                initialLowEnergyDefault = state.prefs.lowEnergyMode,
                modelStatus = state.modelStatus,
                themeComfortSettings = state.themeComfortSettings,
                onOpenModelSetup = {
                    viewModel.setGuidedSetupVisible(false)
                    viewModel.selectSection(AppSection.MODEL_SETUP)
                },
                onOpenBackupGuide = {
                    viewModel.setGuidedSetupVisible(false)
                    viewModel.setRecoverySheetVisible(true)
                },
                onComplete = viewModel::completeGuidedSetup,
                onSkip = { viewModel.completeGuidedSetup("", state.prefs.lowEnergyMode) },
            )
        }

        if (state.showGroundingSheet) {
            GroundingBottomSheet(
                onDismiss = { viewModel.setGroundingSheetVisible(false) },
            )
        }

        if (state.showThemeStudioSheet) {
            ThemeStudioDialog(
                settings = state.themeComfortSettings,
                effectiveAnimationLevel = state.effectiveAnimationLevel,
                systemRemoveAnimations = state.systemRemoveAnimations,
                isLowEnergyMode = state.prefs.lowEnergyMode,
                isSafeMode = state.isSafeMode,
                optionalPacks = state.optionalThemePacks,
                companion3dPreviewActive = state.companion3dPreviewActive,
                companion3dStatusMessage = state.companion3dStatusMessage,
                companionState = state.companionState,
                isSpeaking = state.isSpeaking,
                onSelectTheme = viewModel::selectTheme,
                onRevertToCalm = viewModel::revertToCalmTheme,
                onSetAnimationLevel = viewModel::setAnimationLevel,
                onSetCartoonIntensity = viewModel::setCartoonIntensity,
                onToggleCompanionVisible = viewModel::toggleCompanionVisible,
                onToggleCompanionSilenced = viewModel::toggleCompanionSilenced,
                onToggleLittleVikingAurora = viewModel::toggleLittleVikingAurora,
                onToggleNatureAmbientSound = viewModel::toggleNatureAmbientSound,
                onToggleCompanion3dEnabled = viewModel::toggleCompanion3dEnabled,
                onToggleCompanion3dNoticeAccepted = viewModel::toggleCompanion3dNoticeAccepted,
                onPreviewCompanion3d = viewModel::previewCompanion3d,
                onReturnTo2dCompanion = viewModel::closeCompanion3dPreview,
                onInstallOptionalPack = viewModel::installOptionalThemePack,
                onRemoveOptionalPack = viewModel::removeOptionalThemePack,
                onLaunchShowMeHow = viewModel::startShowMeHowTour,
                onDismiss = { viewModel.setThemeStudioVisible(false) },
                onSpeakTest = viewModel::speakCompanionTestSentence,
                onSpikeDiagnosticsUpdated = viewModel::updateSpikeDiagnostics,
                onFilamentFallback = viewModel::recordFilamentFallback,
            )
        }

        if (state.showDiagnosticsSheet) {
            DiagnosticsTestingSheet(
                state = state,
                onDismiss = { viewModel.setDiagnosticsSheetVisible(false) },
            )
        }

        if (state.showMlPacksSheet) {
            StudioPacksSheet(
                packStatuses = state.mlPackStatuses,
                totalInstalledMb = state.totalMlPackMb,
                busyPackId = state.busyMlPackId,
                reindexStatus = state.reindexStatus,
                reindexBusy = state.reindexBusy,
                benchmarkReport = state.benchmarkReport,
                benchmarkBusy = state.benchmarkBusy,
                onInstallPack = viewModel::installMlPack,
                onRemovePack = viewModel::removeMlPack,
                onRunBenchmark = viewModel::runStudioBenchmark,
                onReindexMemoriesNow = viewModel::reindexMemoriesNow,
                onDismiss = { viewModel.setMlPacksSheetVisible(false) },
            )
        }

        if (state.showCompanionControlsSheet) {
            CompanionControlsSheet(
                prefs = state.prefs,
                activityLog = state.activityLog,
                moodCheckIns = state.moodCheckIns,
                onDismiss = { viewModel.setCompanionControlsSheetVisible(false) },
                onSetIrisPaused = viewModel::setIrisPaused,
                onSetWatchQuickActionsEnabled = viewModel::setWatchQuickActionsEnabled,
                onToggleAlwaysAllow = viewModel::toggleAlwaysAllowActionKey,
                onUpdateQuietHours = viewModel::updateQuietHours,
                onUpdateDailySuggestionCap = viewModel::updateDailySuggestionCap,
                onRunVoiceMacro = viewModel::runVoiceMacro,
                onRecordMoodCheckIn = viewModel::recordMoodCheckIn,
                onClearActivityLog = viewModel::clearActivityLog,
                onOpenNotOkaySupport = { viewModel.setNotOkaySupportSheetVisible(true) },
            )
        }

        if (state.showNotOkaySupportSheet) {
            NotOkaySupportSheet(
                onDismiss = { viewModel.setNotOkaySupportSheetVisible(false) },
                onOpenGroundingGuide = { viewModel.setGroundingSheetVisible(true) },
            )
        }

        if (state.showWorkspaceHubSheet) {
            WorkspaceHubSheet(
                bridgeConfigured = state.prefs.wattleBridgeUrl.isNotBlank(),
                isSyncing = state.isSyncingWorkspace,
                syncStatusMessage = state.workspaceSyncStatus,
                queuedActionCount = state.queuedBridgeActionsCount,
                events = state.calendarEvents,
                tasks = state.googleTasks,
                appointmentPrep = state.appointmentPrep,
                clashReport = state.calendarClashReport,
                gmailSummaries = state.gmailSummaries,
                pendingEmailDraft = state.pendingEmailDraft,
                extractedBills = state.extractedBills,
                memoryQuery = state.memorySearchQuery,
                memoryResults = state.memorySearchResults,
                nightlyBackupEnabled = state.nightlyBackupEnabled,
                lastNightlyBackupMs = state.lastNightlyBackupMs,
                onDismiss = { viewModel.setWorkspaceHubSheetVisible(false) },
                onSyncWorkspaceNow = viewModel::syncWorkspaceNow,
                onCheckCalendarClash = viewModel::checkCalendarClash,
                onSearchGmail = viewModel::searchGmailSummaries,
                onCreateEmailDraft = viewModel::createEmailDraft,
                onConfirmSendDraft = viewModel::confirmSendEmailDraft,
                onDiscardEmailDraft = viewModel::discardPendingEmailDraft,
                onSearchMemory = viewModel::searchUnifiedMemory,
                onToggleNightlyBackup = viewModel::setNightlyBackupEnabled,
                onRunNightlyBackupNow = viewModel::runNightlyBackupNow,
            )
        }

        if (state.showLifeAndWebHubSheet) {
            LifeAndWebHubSheet(
                shoppingItems = state.shoppingItems,
                mealPlan = state.mealPlan,
                smsReadResult = state.smsReadResult,
                smsStatusMessage = state.smsStatusMessage,
                aboutMeData = state.aboutMeData,
                isResearchingWeb = state.isResearchingWeb,
                webResearchError = state.webResearchError,
                wikipediaResult = state.wikipediaResult,
                webpageResult = state.webpageResult,
                isFetchingGitHub = state.isFetchingGitHub,
                gitHubError = state.gitHubError,
                gitHubStatus = state.gitHubStatus,
                usageSnapshot = state.usageSnapshot,
                proposals = state.improvementProposals,
                savedPlaces = state.savedPlaces,
                onDismiss = { viewModel.setLifeAndWebHubSheetVisible(false) },
                onAddShoppingItem = viewModel::addShoppingItem,
                onToggleShoppingItem = viewModel::toggleShoppingItem,
                onClearCheckedShopping = viewModel::clearCheckedShopping,
                onImportShoppingLines = viewModel::importShoppingLines,
                onAddMealIngredientsToShopping = viewModel::addMealIngredientsToShopping,
                onRefreshSms = viewModel::refreshSmsSummaries,
                onOpenAppInfoSettings = viewModel::openAppInfoSettingsForSms,
                onSendConfirmedSms = viewModel::sendConfirmedSms,
                onSaveAboutMeProfile = viewModel::saveAboutMeProfile,
                onAddPersonNote = viewModel::addPersonNote,
                onRemovePersonNote = viewModel::removePersonNote,
                onLookupWikipedia = viewModel::lookupWikipedia,
                onFetchWebpage = viewModel::fetchWebpageText,
                onFetchGitHubRepo = viewModel::fetchGitHubRepoStatus,
                onAddProposal = viewModel::addImprovementProposal,
                onUpdateProposalStatus = viewModel::updateImprovementProposalStatus,
                onAddSavedPlace = viewModel::addSavedPlace,
                onDeleteSavedPlace = viewModel::deleteSavedPlace,
            )
        }

        if (state.showBriefingAndExtrasSheet) {
            BriefingAndExtrasSheet(
                briefing = state.dailyBriefing,
                weatherLoading = state.briefingWeatherLoading,
                focusNote = state.briefingFocusNote,
                isSpeaking = state.isSpeaking,
                routinePlan = state.routinePlan,
                urlSkillBusy = state.urlSkillBusy,
                urlSkillResult = state.urlSkillResult,
                urlSkillError = state.urlSkillError,
                videoTrimBusy = state.videoTrimBusy,
                videoTrimStatus = state.videoTrimStatus,
                flashcardDecks = state.flashcardDecks,
                onRefreshBriefing = viewModel::refreshDailyBriefing,
                onUpdateFocusNote = viewModel::updateBriefingFocusNote,
                onReadBriefingAloud = viewModel::readBriefingAloud,
                onStopSpeaking = viewModel::stopSpeaking,
                onPlanRoutine = viewModel::planCrossAppRoutine,
                onCreateActRenewalReminder = viewModel::createActRenewalReminder,
                onTrimVideo = viewModel::trimVideoClip,
                onRunUrlSkill = viewModel::runSandboxedUrlSkill,
                onAddFlashcardDeck = viewModel::addFlashcardDeck,
                onAddFlashcard = viewModel::addFlashcard,
                onReviewFlashcard = viewModel::reviewFlashcard,
                onDismiss = { viewModel.setBriefingAndExtrasSheetVisible(false) },
            )
        }

        val cellularWarning = state.modelStatus as? ModelStatus.CellularWarningRequired
        if (cellularWarning != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissCellularWarning,
                title = { Text("Mobile data warning") },
                text = {
                    Text(
                        "You appear to be on mobile or metered data. Gemma 4 E2B is about 2.5 GB. Wait for Wi-Fi, or continue on mobile data?"
                    )
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = viewModel::dismissCellularWarning,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Wait for Wi-Fi")
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.startOrResumeModelDownload(allowCellular = true) },
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Use mobile data")
                    }
                },
            )
        }

        val mismatchStatus = state.modelStatus as? ModelStatus.ChecksumMismatchConfirmationRequired
        if (mismatchStatus != null && dismissedMismatchSha != mismatchStatus.actualSha256) {
            val matchesUpstream = mismatchStatus.upstreamSha256 != null &&
                Sha256Verifier.verifyHex(mismatchStatus.actualSha256, mismatchStatus.upstreamSha256)
            val summary = if (matchesUpstream) {
                "The full downloaded file (${Sha256Verifier.formatGigabytes(mismatchStatus.sizeBytes)}) matches Hugging Face's current X-Linked-ETag checksum, which differs from the checksum pinned in this app release."
            } else {
                "The full downloaded file (${Sha256Verifier.formatGigabytes(mismatchStatus.sizeBytes)}) has a different SHA-256 checksum from the one pinned in this app release."
            }
            AlertDialog(
                onDismissRequest = { dismissedMismatchSha = mismatchStatus.actualSha256 },
                title = { Text("Confirm updated model checksum") },
                text = {
                    Text(
                        "$summary\n\n" +
                            "Pinned SHA-256: ${mismatchStatus.expectedSha256.take(16)}...\n" +
                            "Downloaded SHA-256: ${mismatchStatus.actualSha256.take(16)}...\n\n" +
                            "Use this downloaded file anyway, or discard it?"
                    )
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = viewModel::rejectMismatchedModelDownload,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Discard")
                    }
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::confirmMismatchedModelDownload,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Use this file")
                    }
                },
            )
        }

        val pendingOnline = state.pendingOnlineRequest
        if (pendingOnline != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissAskGeminiConfirm,
                title = { Text("Ask Gemini (online)?") },
                text = {
                    Text(
                        if (!pendingOnline.imageFileName.isNullOrBlank()) {
                            "Iris Local keeps chat offline by default. Sending this single prompt and its attached photo uses your saved Gemini API key over the internet (gemini-2.5-flash-lite)."
                        } else {
                            "Iris Local keeps chat offline by default. Sending this single prompt uses your saved Gemini API key over the internet (gemini-2.5-flash-lite)."
                        }
                    )
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = viewModel::dismissAskGeminiConfirm,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Keep offline")
                    }
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::confirmAskGeminiOnline,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Send online")
                    }
                },
            )
        }

        LaunchedEffect(state.pendingQuickAction) {
        val action = state.pendingQuickAction ?: return@LaunchedEffect
        when (action) {
            MainActivity.ACTION_GROUNDING -> {
                viewModel.setGroundingSheetVisible(true)
                viewModel.consumeQuickAction()
            }
            MainActivity.ACTION_BRIEFING -> {
                viewModel.setBriefingAndExtrasSheetVisible(true)
                viewModel.readBriefingAloud()
                viewModel.consumeQuickAction()
            }
            MainActivity.ACTION_NOTES, MainActivity.ACTION_DICTATE -> {
                if (state.showLowEnergyHome && state.prefs.lowEnergyMode) {
                    viewModel.openLowEnergyTalk()
                }
                if (state.activeSection != AppSection.CHAT) {
                    viewModel.selectSection(AppSection.CHAT)
                }
            }
        }
    }

    if (showTodaysOneThingDialog) {
            TodaysOneThingDialog(
                currentText = state.todaysOneThing,
                onDismiss = { showTodaysOneThingDialog = false },
                onSaveOnly = { note ->
                    viewModel.updateTodaysOneThing(note)
                    showTodaysOneThingDialog = false
                },
                onAskIris = { note ->
                    showTodaysOneThingDialog = false
                    viewModel.sendTodaysOneThingToIris(note)
                },
            )
        }

        val currentFallbackExport = fallbackExportTarget
        if (currentFallbackExport != null) {
            ExportChatDialog(
                chatId = currentFallbackExport.first,
                chatTitle = currentFallbackExport.second,
                context = rootContext,
                onDismiss = { fallbackExportTarget = null },
                onBuildExport = viewModel::buildChatExportContentAsync,
                onBuildActiveChatMarkdown = viewModel::buildActiveChatMarkdownExport,
                onBuildNotesMarkdown = viewModel::buildNotesMarkdownExport,
                onSaveExportToUri = viewModel::saveExportContentToUri,
                onStageShareExport = viewModel::stageShareExportFile,
                onSearchQueryChange = viewModel::updateSearchQuery,
            )
        }
    }
}

private const val TOP_BAR_COMPANION_BASE_DP = 88f
internal const val VIKING_3D_TOP_SCALE = 1.3f * 1.3f

@Composable
private fun IrisTopBar(
    lowEnergyMode: Boolean,
    themeComfortSettings: IrisThemeComfortSettings,
    effectiveAnimationLevel: AnimationLevel,
    companionState: CompanionState,
    isSpeaking: Boolean,
    headerCompanion3dPausedForGemma: Boolean = false,
    memoryCheckSignal: Any? = null,
    activeMoodReaction: ActiveMoodReaction? = null,
    groundingSheetVisible: Boolean = false,
    guidePresentDirection: GuidePresentDirection = GuidePresentDirection.NONE,
    onToggleLowEnergy: () -> Unit,
    onOpenGrounding: () -> Unit,
    onFilamentFallback: (String) -> Unit = {},
) {
    val companionVisible = themeComfortSettings.companionVisible
    val avatarRenderer = remember(
        themeComfortSettings.activeTheme,
        themeComfortSettings.companion3dConfig,
        themeComfortSettings.littleVikingAuroraNight,
        lowEnergyMode,
        companionVisible,
        themeComfortSettings.companionSilenced,
        headerCompanion3dPausedForGemma,
        memoryCheckSignal,
        activeMoodReaction,
        groundingSheetVisible,
        guidePresentDirection,
    ) {
        IrisThemeCatalog.companionRendererFor(
            themeId = themeComfortSettings.activeTheme,
            companion3dConfig = themeComfortSettings.companion3dConfig,
            isLowEnergyMode = lowEnergyMode,
            companionVisible = companionVisible,
            companionSilenced = themeComfortSettings.companionSilenced,
            pausedForMemoryBudget = headerCompanion3dPausedForGemma,
            memoryCheckSignal = memoryCheckSignal,
            activeMoodReaction = activeMoodReaction,
            auroraNight = themeComfortSettings.littleVikingAuroraNight,
            isGroundingActive = groundingSheetVisible,
            guidePresentDirection = guidePresentDirection,
            sizeScale3d = VIKING_3D_TOP_SCALE,
            onFallbackLogged = onFilamentFallback,
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clipToBounds(),
        ) {
            // Center Stack: Companion behind/above the "Iris Local" title (full square viewport, never squeezed by side buttons)
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                if (companionVisible) {
                    avatarRenderer.RenderAvatar(
                        themeId = themeComfortSettings.activeTheme,
                        companionState = companionState,
                        effectiveAnimationLevel = effectiveAnimationLevel,
                        isSpeaking = isSpeaking && !themeComfortSettings.companionSilenced,
                        cartoonIntensity = themeComfortSettings.cartoonIntensity,
                        size = TOP_BAR_COMPANION_BASE_DP.dp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Surface(
                    color = if (companionVisible) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                    } else {
                        Color.Transparent
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(
                        if (companionVisible) Alignment.BottomCenter else Alignment.Center,
                    ),
                ) {
                    Text(
                        text = "Iris Local",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            // Far Left: Low-Energy pill button (rendered above center stack so it stays fully visible and tappable)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .registerGuideTarget(GuideTargetId.LOW_ENERGY),
            ) {
                if (lowEnergyMode) {
                    Button(
                        onClick = onToggleLowEnergy,
                        isTopBar = true,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("Low-Energy: On", maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleLowEnergy,
                        isTopBar = true,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("Low-Energy", maxLines = 1)
                    }
                }
            }

            // Far Right: Grounding pill button (rendered above center stack so it stays fully visible and tappable)
            FilledTonalButton(
                onClick = onOpenGrounding,
                isTopBar = true,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .registerGuideTarget(GuideTargetId.GROUNDING),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Text("Grounding", maxLines = 1)
            }
        }
    }
}

@Composable
private fun IrisBottomNav(
    activeSection: AppSection,
    onSelectSection: (AppSection) -> Unit,
) {
    NavigationBar(
        modifier = Modifier.irisBarTrim(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        NavigationBarItem(
            selected = activeSection == AppSection.TODAY,
            onClick = { onSelectSection(AppSection.TODAY) },
            icon = { IrisNavIcon(Icons.Default.Home, "Today") },
            label = { Text("Today", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.CHAT,
            onClick = { onSelectSection(AppSection.CHAT) },
            icon = { IrisNavIcon(Icons.Default.Add, "Talk") },
            label = { Text("Talk", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.registerGuideTarget(GuideTargetId.TALK),
        )
        NavigationBarItem(
            selected = activeSection == AppSection.STUDIO,
            onClick = { onSelectSection(AppSection.STUDIO) },
            icon = { IrisNavIcon(Icons.Default.PhotoLibrary, "Studio") },
            label = { Text("Studio", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.MODEL_SETUP,
            onClick = { onSelectSection(AppSection.MODEL_SETUP) },
            icon = { IrisNavIcon(Icons.Default.Info, "Model Setup") },
            label = { Text("Model", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.SUPPORT,
            onClick = { onSelectSection(AppSection.SUPPORT) },
            icon = { IrisNavIcon(Icons.Default.Phone, "Support") },
            label = { Text("Support", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.SETTINGS,
            onClick = { onSelectSection(AppSection.SETTINGS) },
            icon = { IrisNavIcon(Icons.Default.Settings, "Settings") },
            label = { Text("Settings", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
        )
    }
}

@Composable
private fun LowEnergyHomeView(
    todaysOneThing: String,
    modelStatus: ModelStatus,
    pendingToolAction: LocalToolAction?,
    onTalk: () -> Unit,
    onGrounding: () -> Unit,
    onTodaysOneThing: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirmToolAction: () -> Unit,
    onCancelToolAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Low-Energy Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Quiet palette, Thinking paused, and short replies of at most 3 calm sentences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (todaysOneThing.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Today's 1 Thing: $todaysOneThing",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Button(
            onClick = onTalk,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("Talk", style = MaterialTheme.typography.titleMedium)
        }

        FilledTonalButton(
            onClick = onGrounding,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("Grounding", style = MaterialTheme.typography.titleMedium)
        }

        OutlinedButton(
            onClick = onTodaysOneThing,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("Today's 1 Thing", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        pendingToolAction?.let { pendingAction ->
            PendingToolActionCard(
                action = pendingAction,
                onConfirm = onConfirmToolAction,
                onCancel = onCancelToolAction,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                onClick = onOpenSupport,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Support")
            }
            TextButton(
                onClick = onOpenModels,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (modelStatus is ModelStatus.Ready) "Model ready" else "Model setup")
            }
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Settings")
            }
        }
    }
}

@Composable
private fun TodaysOneThingDialog(
    currentText: String,
    onDismiss: () -> Unit,
    onSaveOnly: (String) -> Unit,
    onAskIris: (String) -> Unit,
) {
    var draft by rememberSaveable(currentText) { mutableStateOf(currentText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Today's 1 Thing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Choose just one gentle task or priority for today. Leave the rest for another time.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("e.g. Wash two bowls or reply to one email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
                FilledTonalButton(
                    onClick = { onSaveOnly(draft.trim()) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Save")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAskIris(draft.trim().ifEmpty { "Pick one gentle 5-minute step" }) },
                modifier = Modifier
                    .padding(start = 12.dp)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("One step")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ChatScreen(
    state: IrisUiState,
    onSendMessage: (String) -> Unit,
    onAttachImage: (Uri, String?) -> Unit,
    onToggleFineText: () -> Unit,
    onClearPendingImage: () -> Unit,
    onAttachDocument: (Uri) -> Unit,
    onClearPendingDocument: () -> Unit,
    onStopGenerating: () -> Unit,
    onNewChat: () -> Unit,
    onOpenChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onBuildExport: (chatId: String?, encrypted: Boolean, password: String, onReady: (Pair<String, String>) -> Unit) -> Unit,
    onBuildActiveChatMarkdown: () -> Pair<String, String>,
    onBuildNotesMarkdown: () -> Pair<String, String>,
    onSaveExportToUri: (Uri, String, String) -> Unit,
    onStageShareExport: (String, String, (Uri) -> Unit) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSaveToMemory: (String) -> Unit,
    onRequestGeminiOnline: (String, String?) -> Unit,
    onOpenModelSetup: () -> Unit,
    onReturnToLowEnergyHome: () -> Unit,
    onVoiceInputUnavailable: () -> Unit,
    onImageUnavailable: (String) -> Unit,
    onStartOfflineDictation: () -> Unit,
    onStopOfflineDictation: () -> Unit,
    onConsumePendingDictation: () -> Unit,
    onTranslateText: (String, String) -> Unit,
    onToggleSpeakMessage: (ChatMessage) -> Unit,
    onStopSpeaking: () -> Unit,
    onConfirmToolAction: () -> Unit,
    onCancelToolAction: () -> Unit,
    onHandleVoiceConfirmation: (String) -> Boolean,
    onDeleteQuickNote: (String) -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onUpdateReminder: (String, String, Long) -> Unit = { _, _, _ -> },
    onConsumeQuickAction: () -> Unit,
    onOpenCompanionControls: () -> Unit,
    onOpenWorkspaceHub: () -> Unit,
    onOpenLifeAndWebHub: () -> Unit,
    onOpenBriefingAndExtras: () -> Unit,
    onOpenNotOkaySupport: () -> Unit,
    onConfirmVoiceMacro: () -> Unit,
    onCancelVoiceMacro: () -> Unit,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var markdownExportPayload by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var showTranslateMenu by remember { mutableStateOf(false) }
    var showVoiceHintBanner by rememberSaveable { mutableStateOf(true) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var exportTargetChat by remember { mutableStateOf<Pair<String?, String>?>(null) }
    var memoryDraftToSave by remember { mutableStateOf<String?>(null) }
    var lastSeenChatId by rememberSaveable { mutableStateOf(state.activeChatId) }
    val listState = rememberLazyListState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ImagePreprocessor.cleanupStaleCameraCaptures(
                context = context,
                excludePath = pendingCameraPath,
            )
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri, null)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onAttachDocument(uri)
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { saved ->
        val uriString = pendingCameraUriString
        val path = pendingCameraPath
        pendingCameraUriString = null
        pendingCameraPath = null
        if (saved && uriString != null && path != null) {
            onAttachImage(Uri.parse(uriString), path)
        } else if (path != null) {
            runCatching { File(path).delete() }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                if (state.pendingToolAction != null) {
                    onHandleVoiceConfirmation(spoken)
                } else {
                    inputText = if (inputText.isBlank()) {
                        spoken
                    } else {
                        "${inputText.trimEnd()} $spoken"
                    }
                }
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartOfflineDictation()
        } else {
            onImageUnavailable("Microphone permission is needed for offline dictation.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onConfirmToolAction()
    }

    LaunchedEffect(state.pendingQuickAction) {
        when (state.pendingQuickAction) {
            MainActivity.ACTION_NOTES -> {
                showNotesSheet = true
                onConsumeQuickAction()
            }
            MainActivity.ACTION_DICTATE -> {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    onStartOfflineDictation()
                } else {
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                onConsumeQuickAction()
            }
        }
    }

    LaunchedEffect(state.pendingDictationText) {
        val dictated = state.pendingDictationText?.trim().orEmpty()
        if (dictated.isNotEmpty()) {
            inputText = if (inputText.isBlank()) {
                dictated
            } else {
                "${inputText.trimEnd()} $dictated"
            }
            onConsumePendingDictation()
        }
    }

    LaunchedEffect(state.activeChatId) {
        if (state.activeChatId != lastSeenChatId) {
            lastSeenChatId = state.activeChatId
            inputText = ""
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.size > 1) {
            listState.animateScrollToItem(state.messages.lastIndex)
        } else if (state.messages.size == 1) {
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val statusLabel = when {
                        state.modelStatus !is ModelStatus.Ready -> "Model not installed"
                        state.engineState is EngineState.Loading -> state.engineState.message
                        state.engineState is EngineState.Ready -> "Gemma 4 E2B · ${state.engineState.backendLabel}"
                        state.engineState is EngineState.Error -> "Runtime needs attention"
                        else -> "Gemma 4 E2B stored offline"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (state.modelStatus !is ModelStatus.Ready) {
                        TextButton(
                            onClick = onOpenModelSetup,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Setup")
                        }
                    }
                    if (state.prefs.lowEnergyMode) {
                        TextButton(
                            onClick = onReturnToLowEnergyHome,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("3 Buttons")
                        }
                    }
                }

                ChatToolbar(
                    onSearch = { showSearchSheet = true },
                    onNotes = { showNotesSheet = true },
                    onExportMarkdown = {
                        val (fileName, md) = onBuildActiveChatMarkdown()
                        markdownExportPayload = Triple("Export Chat (.md)", fileName, md)
                    },
                    onHistory = { showHistorySheet = true },
                    onNewChat = onNewChat,
                    onControls = onOpenCompanionControls,
                    onHub = onOpenWorkspaceHub,
                    onLife = onOpenLifeAndWebHub,
                    onBriefing = onOpenBriefingAndExtras,
                    onNotOkay = onOpenNotOkaySupport,
                )
            }
        }
        if (state.engineState is EngineState.Loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.messages, key = { it.id }) { message ->
                ChatMessageCard(
                    message = message,
                    isSpeakingThisMessage = state.isSpeaking && state.speakingMessageId == message.id,
                    onToggleSpeak = { onToggleSpeakMessage(message) },
                    onSaveToMemory = { initialDraft -> memoryDraftToSave = initialDraft },
                    onRequestGeminiOnline = onRequestGeminiOnline,
                    onPreviewImage = { path -> previewImagePath = path },
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        state.pendingVoiceMacro?.let { pendingMacro ->
            PendingVoiceMacroCard(
                macro = pendingMacro,
                onConfirm = onConfirmVoiceMacro,
                onCancel = onCancelVoiceMacro,
            )
        }

        state.pendingToolAction?.let { pendingAction ->
            PendingToolActionCard(
                action = pendingAction,
                onConfirm = {
                    val needsNotifPermission = pendingAction is LocalToolAction.SetReminder &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    if (needsNotifPermission) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onConfirmToolAction()
                    }
                },
                onCancel = onCancelToolAction,
            )
        }

        if (state.scribeState !is ScribeState.Idle) {
            val scribeStatusText = when (val scribe = state.scribeState) {
                is ScribeState.Listening ->
                    "Listening offline… Tap to stop (${scribe.elapsedSeconds}s / 90s)"
                is ScribeState.Transcribing ->
                    "Transcribing offline…"
                ScribeState.Idle -> ""
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = scribeStatusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (state.scribeState is ScribeState.Listening) {
                        val visualLevel = (state.micLevel * 5f).coerceIn(0.06f, 1f)
                        LinearProgressIndicator(
                            progress = { visualLevel },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                        )
                    }
                }
            }
        } else if (state.voiceModelStatus !is VoiceModelStatus.Ready && showVoiceHintBanner) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Download Moonshine Base in Model Setup for 100% offline dictation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onOpenModelSetup,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Setup")
                    }
                    IconButton(
                        onClick = { showVoiceHintBanner = false },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss offline voice hint",
                        )
                    }
                }
            }
        }

        if (state.isSpeaking) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Reading aloud...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    FilledTonalButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop speaking")
                    }
                }
            }
        }

        if (state.isPreparingDocument || state.pendingDocument != null) {
            PendingDocumentStrip(
                document = state.pendingDocument,
                isPreparing = state.isPreparingDocument,
                isGenerating = state.isGenerating,
                onSummariseClick = {
                    val prompt = inputText.trim().ifEmpty { "Summarise this document clearly." }
                    inputText = ""
                    onSendMessage(prompt)
                },
                onRemove = onClearPendingDocument,
            )
        }

        if (state.isPreparingImage || state.pendingImage != null) {
            PendingAttachmentStrip(
                attachment = state.pendingImage,
                isPreparing = state.isPreparingImage,
                isGenerating = state.isGenerating,
                onToggleFineText = onToggleFineText,
                onRemove = onClearPendingImage,
                onStarterChipClick = { starterPrompt ->
                    inputText = ""
                    onSendMessage(starterPrompt)
                },
            )
        }

        if (inputText.isNotBlank() && !state.isGenerating && state.scribeState is ScribeState.Idle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    FilterChip(
                        selected = showTranslateMenu,
                        onClick = { showTranslateMenu = true },
                        label = { Text("Translate offline") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    DropdownMenu(
                        expanded = showTranslateMenu,
                        onDismissRequest = { showTranslateMenu = false },
                    ) {
                        listOf("English", "Afrikaans", "Arabic", "French", "Spanish").forEach { language ->
                            DropdownMenuItem(
                                text = { Text("Translate to $language") },
                                onClick = {
                                    showTranslateMenu = false
                                    val toTranslate = inputText
                                    inputText = ""
                                    onTranslateText(toTranslate, language)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        val isEmptyConversation = state.messages.none { it.role == ChatRole.USER }
        if (isEmptyConversation && state.quickPrompts.isNotEmpty() && !state.isGenerating) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.quickPrompts, key = { it.id }) { quickPrompt ->
                    AssistChip(
                        onClick = { inputText = quickPrompt.text },
                        label = { Text(quickPrompt.text) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }

        NativeSpellcheckEditText(
            value = inputText,
            onValueChange = { inputText = it },
            hint = if (state.prefs.lowEnergyMode) {
                "A short note is plenty..."
            } else {
                "Write calmly here..."
            },
            textSizeSp = state.prefs.bodyFontSizeSp.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                .defaultMinSize(minHeight = 56.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { showPhotoSourceSheet = true },
                enabled = !state.isGenerating && !state.isPreparingImage && !state.isPreparingDocument && state.scribeState is ScribeState.Idle,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 56.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AddAPhoto,
                    contentDescription = "Add photo",
                )
            }

            IconButton(
                onClick = { documentPickerLauncher.launch(LocalDocumentReader.SUPPORTED_MIME_TYPES) },
                enabled = !state.isGenerating && !state.isPreparingImage && !state.isPreparingDocument && state.scribeState is ScribeState.Idle,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 56.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = "Attach document",
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            val isListeningOffline = state.scribeState is ScribeState.Listening
            val isTranscribingOffline = state.scribeState is ScribeState.Transcribing
            FilledTonalIconButton(
                onClick = {
                    if (isListeningOffline) {
                        onStopOfflineDictation()
                    } else if (state.voiceModelStatus is VoiceModelStatus.Ready) {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPermission) {
                            onStartOfflineDictation()
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    } else {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-AU")
                            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak calmly to Iris Local")
                        }
                        try {
                            speechLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            onVoiceInputUnavailable()
                        }
                    }
                },
                enabled = !state.isGenerating && !isTranscribingOffline,
                colors = if (isListeningOffline) {
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                } else {
                    IconButtonDefaults.filledTonalIconButtonColors()
                },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = if (isListeningOffline) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListeningOffline) {
                        "Stop offline listening"
                    } else {
                        "Voice input"
                    },
                )
            }

            if (state.isGenerating) {
                au.iris.local.ui.theme.IrisThemedSecondaryButton(
                    onClick = onStopGenerating,
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 56.dp),
                ) {
                    Text("Stop")
                }
            } else {
                au.iris.local.ui.theme.IrisThemedButton(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    enabled = (inputText.isNotBlank() || state.pendingImage != null || state.pendingDocument != null) &&
                        !state.isPreparingImage &&
                        !state.isPreparingDocument &&
                        state.scribeState is ScribeState.Idle,
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 56.dp),
                ) {
                    Text("Send")
                }
            }
        }
    }

    if (showNotesSheet) {
        SavedNotesBottomSheet(
            notes = state.quickNotes,
            reminders = state.localReminders,
            onDismiss = { showNotesSheet = false },
            onDeleteNote = onDeleteQuickNote,
            onMarkReminderDone = onMarkReminderDone,
            onDeleteReminder = onDeleteReminder,
            onUpdateReminder = onUpdateReminder,
            onExportNotesMarkdown = {
                val (fileName, md) = onBuildNotesMarkdown()
                markdownExportPayload = Triple("Export Saved Notes (.md)", fileName, md)
            },
        )
    }

    if (showSearchSheet) {
        SearchBottomSheet(
            query = state.searchQuery,
            results = state.searchResults,
            onQueryChange = onSearchQueryChange,
            onDismiss = { showSearchSheet = false },
            onSelectResult = { result ->
                showSearchSheet = false
                when (result.kind) {
                    SearchResultKind.CHAT -> onOpenChat(result.id)
                    SearchResultKind.NOTE,
                    SearchResultKind.REMINDER -> showNotesSheet = true
                }
            },
        )
    }

    val currentMarkdownExport = markdownExportPayload
    if (currentMarkdownExport != null) {
        MarkdownExportDialog(
            dialogTitle = currentMarkdownExport.first,
            suggestedFileName = currentMarkdownExport.second,
            markdownContent = currentMarkdownExport.third,
            context = context,
            onDismiss = { markdownExportPayload = null },
            onSaveToUri = onSaveExportToUri,
        )
    }

    if (showHistorySheet) {
        ChatHistoryBottomSheet(
            chats = state.chatArchive,
            activeChatId = state.activeChatId,
            onDismiss = { showHistorySheet = false },
            onOpenSearch = {
                showHistorySheet = false
                showSearchSheet = true
            },
            onOpenChat = { chatId ->
                showHistorySheet = false
                onOpenChat(chatId)
            },
            onExportActiveChat = {
                val activeTitle = ChatHistoryStore.deriveTitle(state.messages)
                exportTargetChat = null to activeTitle
            },
            onExportChat = { summary ->
                exportTargetChat = summary.id to summary.title
            },
            onDeleteChat = onDeleteChat,
        )
    }

    val currentExport = exportTargetChat
    if (currentExport != null) {
        ExportChatDialog(
            chatId = currentExport.first,
            chatTitle = currentExport.second,
            context = context,
            onDismiss = { exportTargetChat = null },
            onBuildExport = onBuildExport,
            onBuildActiveChatMarkdown = onBuildActiveChatMarkdown,
            onBuildNotesMarkdown = onBuildNotesMarkdown,
            onSaveExportToUri = onSaveExportToUri,
            onStageShareExport = onStageShareExport,
            onSearchQueryChange = onSearchQueryChange,
        )
    }

    val pendingMemoryDraft = memoryDraftToSave
    if (pendingMemoryDraft != null) {
        SaveMemoryDialog(
            initialText = pendingMemoryDraft,
            onDismiss = { memoryDraftToSave = null },
            onSave = { fact ->
                onSaveToMemory(fact)
                memoryDraftToSave = null
            },
        )
    }

    if (showPhotoSourceSheet) {
        PhotoSourceBottomSheet(
            onDismiss = { showPhotoSourceSheet = false },
            onTakePhoto = {
                showPhotoSourceSheet = false
                try {
                    val (uri, tempFile) = ImagePreprocessor.createTempCameraUri(context)
                    pendingCameraUriString = uri.toString()
                    pendingCameraPath = tempFile.absolutePath
                    takePhotoLauncher.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    pendingCameraUriString = null
                    pendingCameraPath = null
                    onImageUnavailable("No camera app is available on this device.")
                } catch (_: Exception) {
                    pendingCameraUriString = null
                    pendingCameraPath = null
                    onImageUnavailable("Could not open the camera.")
                }
            },
            onChoosePhoto = {
                showPhotoSourceSheet = false
                try {
                    pickPhotoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: ActivityNotFoundException) {
                    onImageUnavailable("Photo picker is not available on this device.")
                } catch (_: Exception) {
                    onImageUnavailable("Could not open the photo picker.")
                }
            },
        )
    }

    val activePreviewPath = previewImagePath
    if (activePreviewPath != null) {
        FullScreenImagePreviewDialog(
            imagePath = activePreviewPath,
            onDismiss = { previewImagePath = null },
        )
    }
}

@Composable
private fun PendingDocumentStrip(
    document: PendingDocumentAttachment?,
    isPreparing: Boolean,
    isGenerating: Boolean,
    onSummariseClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isPreparing && document == null) {
                Text(
                    text = "Reading document...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (document != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = document.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.renderedImagePath != null) {
                            val pageLabel = if (document.pageCount == 1) "1 page" else "${document.pageCount} pages"
                            Text(
                                text = "PDF ($pageLabel · Page 1 preview)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onSummariseClick,
                        enabled = !isPreparing && !isGenerating,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Summarise")
                    }
                    IconButton(
                        onClick = onRemove,
                        enabled = !isGenerating,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove document",
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingAttachmentStrip(
    attachment: PendingImageAttachment?,
    isPreparing: Boolean,
    isGenerating: Boolean,
    onToggleFineText: () -> Unit,
    onRemove: () -> Unit,
    onStarterChipClick: (String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isPreparing && attachment == null) {
                Text(
                    text = "Preparing photo...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (attachment != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val thumbnail = rememberLocalImageBitmap(attachment.filePath, maxDimPx = 256)
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail,
                            contentDescription = "Selected photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Photo", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = attachment.fineTextMode,
                            onClick = onToggleFineText,
                            enabled = !isPreparing && !isGenerating,
                            label = { Text("Fine text (receipt / label)") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                        Text(
                            text = "For very long receipts, two closer half-receipt photos read more clearly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isPreparing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    OutlinedButton(
                        onClick = onRemove,
                        enabled = !isGenerating,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "Read receipt",
                        "Summarise text",
                        "Describe photo",
                    ).forEach { starter ->
                        FilledTonalButton(
                            onClick = { onStarterChipClick(starter) },
                            enabled = !isPreparing && !isGenerating,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(starter)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceBottomSheet(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Add a photo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Photos stay on this phone unless you explicitly choose Ask Gemini (online).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onTakePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Take photo")
            }
            FilledTonalButton(
                onClick = onChoosePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Choose photo")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FullScreenImagePreviewDialog(
    imagePath: String,
    onDismiss: () -> Unit,
) {
    val bitmap = rememberLocalImageBitmap(imagePath, maxDimPx = 1536)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Close")
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Full-screen photo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = "This photo is no longer available on this device.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLocalImageBitmap(filePath: String, maxDimPx: Int): ImageBitmap? {
    val state = produceState<ImageBitmap?>(initialValue = null, key1 = filePath, key2 = maxDimPx) {
        value = withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists() || !file.isFile) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            val dims = ImagePreprocessor.calculateTargetDimensions(
                srcWidth = bounds.outWidth,
                srcHeight = bounds.outHeight,
                maxLongestEdge = maxDimPx,
            )
            val opts = BitmapFactory.Options().apply { inSampleSize = dims.sampleSize }
            BitmapFactory.decodeFile(filePath, opts)?.asImageBitmap()
        }
    }
    return state.value
}

@Composable
private fun SaveMemoryDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by rememberSaveable(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to Personal Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Edit this into a short, clear fact Iris Local should remember.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                enabled = draft.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Save")
            }
        },
    )
}

@Composable
private fun NativeSpellcheckEditText(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    textSizeSp: Float,
    modifier: Modifier = Modifier,
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val outlineColor = MaterialTheme.colorScheme.outline.toArgb()
    val surfaceColor = MaterialTheme.colorScheme.surface.toArgb()
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { 12.dp.toPx() }
    val strokeWidthPx = with(density) { 1.dp.toPx().roundToInt().coerceAtLeast(1) }
    val horizontalPadPx = with(density) { 14.dp.toPx().roundToInt() }
    val verticalPadPx = with(density) { 12.dp.toPx().roundToInt() }

    val latestOnValueChange = remember { mutableStateOf(onValueChange) }
    latestOnValueChange.value = onValueChange
    val isProgrammaticUpdate = remember { mutableStateOf(false) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            EditText(ctx).apply {
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                    InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE
                maxLines = 4
                isSingleLine = false
                setHorizontallyScrolling(false)
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(horizontalPadPx, verticalPadPx, horizontalPadPx, verticalPadPx)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = cornerRadiusPx
                    setColor(surfaceColor)
                    setStroke(strokeWidthPx, outlineColor)
                }
                setText(value)
                setSelection(value.length)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        if (!isProgrammaticUpdate.value) {
                            latestOnValueChange.value(s?.toString().orEmpty())
                        }
                    }
                })
            }
        },
        update = { editText ->
            editText.hint = hint
            editText.setTextColor(textColor)
            editText.setHintTextColor(hintColor)
            editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            (editText.background as? GradientDrawable)?.apply {
                setColor(surfaceColor)
                setStroke(strokeWidthPx, outlineColor)
            }
            if (editText.text?.toString() != value) {
                isProgrammaticUpdate.value = true
                editText.setText(value)
                editText.setSelection(value.length)
                isProgrammaticUpdate.value = false
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingVoiceMacroCard(
    macro: VoiceMacro,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Confirm Routine: ${macro.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = macro.previewSummary(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (isKitLookActive()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Run routine", maxLines = 2)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Cancel", maxLines = 2)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Run routine")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingToolActionCard(
    action: LocalToolAction,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Confirm Action",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = action.summaryLabel(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "Tap Confirm, Cancel, or tap the mic and say yes or no.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
            )
            if (isKitLookActive()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirm", maxLines = 2)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel", maxLines = 2)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirm")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedNotesBottomSheet(
    notes: List<QuickNote>,
    reminders: List<LocalReminder>,
    onDismiss: () -> Unit,
    onDeleteNote: (String) -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onUpdateReminder: (String, String, Long) -> Unit = { _, _, _ -> },
    onExportNotesMarkdown: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
    }
    val reminderFormatter = remember {
        DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Saved Notes & Reminders",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onExportNotesMarkdown,
                    enabled = notes.isNotEmpty(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Export .md")
                }
            }

            if (notes.isEmpty() && reminders.isEmpty()) {
                Text(
                    text = "No saved notes or reminders yet. Say or type \"Remind me in 20 minutes to ...\" or \"Save a note: ...\" in Talk.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    if (reminders.isNotEmpty()) {
                        item(key = "reminders_header") {
                            Text(
                                text = "Reminders",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(reminders, key = { "rem_${it.id}" }) { reminder ->
                            val scheduledText = remember(reminder.triggerAtMillis) {
                                Instant.ofEpochMilli(reminder.triggerAtMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .format(reminderFormatter)
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (reminder.isDone) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = reminder.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (reminder.isDone) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                    )
                                    Text(
                                        text = if (reminder.isDone) {
                                            "$scheduledText · Done"
                                        } else {
                                            scheduledText
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (reminder.isDone) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        },
                                    )
                                    if (isKitLookActive()) {
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (!reminder.isDone) {
                                                FilledTonalButton(
                                                    onClick = { onMarkReminderDone(reminder.id) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                ) {
                                                    Text("Done", maxLines = 2)
                                                }
                                            }
                                            ReminderEditButton(reminder = reminder, onSave = onUpdateReminder)
                                            OutlinedButton(
                                                onClick = { onDeleteReminder(reminder.id) },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            ) {
                                                Text("Delete", maxLines = 2)
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (!reminder.isDone) {
                                                FilledTonalButton(
                                                    onClick = { onMarkReminderDone(reminder.id) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 48.dp),
                                                ) {
                                                    Text("Done")
                                                }
                                            }
                                            ReminderEditButton(reminder = reminder, onSave = onUpdateReminder, modifier = Modifier.weight(1f))
                                            OutlinedButton(
                                                onClick = { onDeleteReminder(reminder.id) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp),
                                            ) {
                                                Text("Delete")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (notes.isNotEmpty()) {
                        item(key = "notes_header") {
                            Text(
                                text = "Quick Notes",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = if (reminders.isNotEmpty()) 6.dp else 0.dp),
                            )
                        }
                        items(notes, key = { "note_${it.id}" }) { note ->
                        val formattedTime = remember(note.createdAt) {
                            Instant.ofEpochMilli(note.createdAt)
                                .atZone(ZoneId.systemDefault())
                                .format(dateFormatter)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = note.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = formattedTime,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(note.text))
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy note",
                                            )
                                        }
                                        IrisSquishyIconButton(
                                            onClick = { onDeleteNote(note.id) },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete note",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBottomSheet(
    query: String,
    results: List<LocalSearchResult>,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelectResult: (LocalSearchResult) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Offline Search",
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("Search chats, notes and reminders") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            when {
                query.isBlank() -> {
                    Text(
                        text = "Type a keyword to search across your archived conversations, saved notes, and reminders offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }

                results.isEmpty() -> {
                    Text(
                        text = "No matches found for \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        items(results, key = { "${it.kind.name}_${it.id}" }) { result ->
                            val kindLabel = when (result.kind) {
                                SearchResultKind.CHAT -> "Chat"
                                SearchResultKind.NOTE -> "Note"
                                SearchResultKind.REMINDER -> "Reminder"
                            }
                            val formattedTime = remember(result.timestampMillis) {
                                Instant.ofEpochMilli(result.timestampMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .format(dateFormatter)
                            }
                            Card(
                                onClick = { onSelectResult(result) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = kindLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = result.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formattedTime,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (result.snippet.isNotBlank()) {
                                        Text(
                                            text = result.snippet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownExportDialog(
    dialogTitle: String,
    suggestedFileName: String,
    markdownContent: String,
    context: Context,
    onDismiss: () -> Unit,
    onSaveToUri: (Uri, String, String) -> Unit,
) {
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) {
            onSaveToUri(uri, markdownContent, "Markdown export saved.")
            Toast.makeText(context, "Markdown export saved.", Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Save a clean Markdown (.md) file to your device, or share the plain text directly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { createDocumentLauncher.launch(suggestedFileName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Save .md file")
                }
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, suggestedFileName)
                            putExtra(Intent.EXTRA_TEXT, markdownContent)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share text"))
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share text")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Close")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatHistoryBottomSheet(
    chats: List<ChatSummary>,
    activeChatId: String,
    onDismiss: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChat: (String) -> Unit,
    onExportActiveChat: () -> Unit,
    onExportChat: (ChatSummary) -> Unit,
    onDeleteChat: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingDeleteChat by remember { mutableStateOf<ChatSummary?>(null) }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Chat History",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search chats, notes and reminders",
                    )
                }
                FilledTonalButton(
                    onClick = onExportActiveChat,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export current")
                }
            }

            if (chats.isEmpty()) {
                Text(
                    text = "No saved conversations yet. Your chats are archived automatically once you send a message.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(chats, key = { it.id }) { summary ->
                        val isActive = summary.id == activeChatId
                        val formattedTime = remember(summary.updatedAt) {
                            Instant.ofEpochMilli(summary.updatedAt)
                                .atZone(ZoneId.systemDefault())
                                .format(dateFormatter)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = summary.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isActive) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "$formattedTime · ${summary.messageCount} messages",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (summary.preview.isNotBlank()) {
                                    Text(
                                        text = summary.preview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!isActive) {
                                        Button(
                                            onClick = { onOpenChat(summary.id) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Open")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onExportChat(summary) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Export")
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    IrisSquishyIconButton(
                                        onClick = { pendingDeleteChat = summary },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete chat",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val toDelete = pendingDeleteChat
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteChat = null },
            title = { Text("Delete saved chat?") },
            text = { Text("\"${toDelete.title}\" will be permanently removed from this device.") },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingDeleteChat = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteChat = null
                        onDeleteChat(toDelete.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Delete")
                }
            },
        )
    }
}

@Composable
private fun ExportChatDialog(
    chatId: String?,
    chatTitle: String,
    context: Context,
    onDismiss: () -> Unit,
    onBuildExport: (chatId: String?, encrypted: Boolean, password: String, onReady: (Pair<String, String>) -> Unit) -> Unit,
    onBuildActiveChatMarkdown: () -> Pair<String, String>,
    onBuildNotesMarkdown: () -> Pair<String, String>,
    onSaveExportToUri: (Uri, String, String) -> Unit,
    onStageShareExport: (String, String, (Uri) -> Unit) -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    var encrypted by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isBuilding by remember { mutableStateOf(false) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    val createMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        val content = pendingSaveContent
        pendingSaveContent = null
        if (uri != null && content != null) {
            onSaveExportToUri(uri, content, "Markdown chat export saved.")
            onDismiss()
        }
    }

    val createEncryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val content = pendingSaveContent
        pendingSaveContent = null
        if (uri != null && content != null) {
            onSaveExportToUri(uri, content, "Encrypted chat backup saved.")
            onDismiss()
        }
    }

    fun validateAndBuild(onReady: (Pair<String, String>) -> Unit) {
        if (encrypted) {
            if (password.isEmpty()) {
                errorText = "Enter a password to encrypt this backup."
                return
            }
            if (password != confirmPassword) {
                errorText = "Passwords do not match."
                return
            }
        }
        errorText = null
        isBuilding = true
        onBuildExport(chatId, encrypted, password) { result ->
            isBuilding = false
            onReady(result)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Chat") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = chatTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IrisSquishyRadioButton(selected = !encrypted, onClick = { encrypted = false; errorText = null })
                    Text("Plain Markdown (.md)", modifier = Modifier.weight(1f))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IrisSquishyRadioButton(selected = encrypted, onClick = { encrypted = true; errorText = null })
                    Text("Password-Protected (.irisbackup)", modifier = Modifier.weight(1f))
                }
                if (encrypted) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorText = null },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; errorText = null },
                        label = { Text("Confirm password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        dismissButton = null,
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        validateAndBuild { (fileName, content) ->
                            pendingSaveContent = content
                            if (encrypted) {
                                createEncryptedLauncher.launch(fileName)
                            } else {
                                createMarkdownLauncher.launch(fileName)
                            }
                        }
                    },
                    enabled = !isBuilding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (isBuilding) "Preparing..." else "Save")
                }
                OutlinedButton(
                    onClick = {
                        validateAndBuild { (fileName, content) ->
                            val mime = if (encrypted) "application/octet-stream" else "text/markdown"
                            onStageShareExport(fileName, content) { uri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = mime
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, chatTitle)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share chat export"))
                                onDismiss()
                            }
                        }
                    },
                    enabled = !isBuilding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Share")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun ChatMessageCard(
    message: ChatMessage,
    isSpeakingThisMessage: Boolean,
    onToggleSpeak: () -> Unit,
    onSaveToMemory: (String) -> Unit,
    onRequestGeminiOnline: (String, String?) -> Unit,
    onPreviewImage: (String) -> Unit,
) {
    val context = LocalContext.current
    val isUser = message.role == ChatRole.USER
    val containerColor = when {
        isUser -> MaterialTheme.colorScheme.primaryContainer
        message.isOnlineGemini -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    var thoughtExpanded by remember(message.id) { mutableStateOf(false) }
    var copied by remember(message.id) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 0.96f),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isUser) "You" else "Iris Local",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (message.text.isNotBlank() && !message.isStreaming) {
                            if (!isUser && message.role == ChatRole.ASSISTANT) {
                                IconButton(
                                    onClick = onToggleSpeak,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isSpeakingThisMessage) {
                                            Icons.Default.Stop
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = if (isSpeakingThisMessage) {
                                            "Stop speaking"
                                        } else {
                                            "Speak reply aloud"
                                        },
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isSpeakingThisMessage) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val concise = message.text.trim().replace(Regex("\\s+"), " ").take(200)
                                    onSaveToMemory(concise)
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkBorder,
                                    contentDescription = "Save to Memory",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                    copied = true
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = if (copied) "Copied" else "Copy message",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (copied) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                message.backendBadge?.takeIf { it.isNotBlank() }?.let { badge ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                if (message.thoughtText.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            au.iris.local.ui.theme.IrisThemedSecondaryButton(
                                onClick = { thoughtExpanded = !thoughtExpanded },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(
                                    if (thoughtExpanded) "Hide internal reasoning" else "Show internal reasoning"
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (thoughtExpanded) {
                                        Icons.Default.KeyboardArrowUp
                                    } else {
                                        Icons.Default.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                )
                            }
                            if (thoughtExpanded) {
                                Text(
                                    text = message.thoughtText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                val attachedFileName = message.imageFileName
                if (!attachedFileName.isNullOrBlank()) {
                    val imagePath = remember(attachedFileName) {
                        ImagePreprocessor.imageFileFor(context, attachedFileName).absolutePath
                    }
                    val thumb = rememberLocalImageBitmap(imagePath, maxDimPx = 512)
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = "Attached photo. Tap to view full screen.",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPreviewImage(imagePath) },
                        )
                    } else {
                        Text(
                            text = "[Photo not on this device: $attachedFileName]",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SelectionContainer {
                    Text(
                        text = if (message.text.isBlank() && message.isStreaming) {
                            "Thinking calmly..."
                        } else {
                            message.text
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                val promptForOnline = message.sourcePromptForOnline
                if (promptForOnline != null && !message.isStreaming && !message.isOnlineGemini) {
                    OutlinedButton(
                        onClick = {
                            onRequestGeminiOnline(promptForOnline, message.sourceImageFileNameForOnline)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Ask Gemini (online)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelSetupScreen(
    modelStatus: ModelStatus,
    engineState: EngineState,
    voiceModelStatus: VoiceModelStatus,
    selectedVoiceVariant: MoonshineVariant,
    onSelectVoiceVariant: (MoonshineVariant) -> Unit,
    onStartOrResume: () -> Unit,
    onScheduleWifi: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onConfirmMismatch: () -> Unit,
    onRejectMismatch: () -> Unit,
    onImportFromDownloads: () -> Unit,
    onLoadEngine: (String) -> Unit,
    onDeleteModel: () -> Unit,
    onStartVoiceDownload: () -> Unit,
    onCancelVoiceDownload: () -> Unit,
    onDeleteVoiceModel: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val fullSkinHeading = LocalIrisSkin.current?.isFullSkin == true
        IrisScrim(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = if (fullSkinHeading) {
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                } else {
                    Modifier
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Model Setup & Storage",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "Weights stay out of the APK and live privately in internal app storage (files/models).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = ModelSpec.GEMMA_4_E2B_IT.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${ModelSpec.GEMMA_4_E2B_IT.fileName} · Licence: ${ModelSpec.GEMMA_4_E2B_IT.licence}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = ModelSpec.GEMMA_4_E2B_IT.description,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Expected SHA-256: ${ModelSpec.GEMMA_4_E2B_IT.expectedSha256.take(16)}...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                when (modelStatus) {
                    is ModelStatus.NotInstalled -> {
                        modelStatus.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (modelStatus.partialBytes > 0L) {
                            Text(
                                text = "Partial download saved: ${Sha256Verifier.formatMegabytes(modelStatus.partialBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Button(
                            onClick = onStartOrResume,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                if (modelStatus.partialBytes > 0L) {
                                    "Resume Wi-Fi download"
                                } else {
                                    "Download Gemma 4 E2B (~2.5 GB)"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = onScheduleWifi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Schedule background Wi-Fi download")
                        }
                    }

                    is ModelStatus.CellularWarningRequired -> {
                        Text(
                            text = "Waiting for confirmation before downloading over mobile data.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    is ModelStatus.Downloading -> {
                        val fraction = if (modelStatus.totalBytes > 0L) {
                            modelStatus.downloadedBytes.toFloat() / modelStatus.totalBytes.toFloat()
                        } else {
                            0f
                        }
                        Text(
                            text = "Downloading: ${Sha256Verifier.formatMegabytes(modelStatus.downloadedBytes)} / ${Sha256Verifier.formatMegabytes(modelStatus.totalBytes)}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isKitLookActive()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Cancel", maxLines = 2)
                                }
                                FilledTonalButton(
                                    onClick = onPause,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Pause", maxLines = 2)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Cancel")
                                }
                                FilledTonalButton(
                                    onClick = onPause,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Pause")
                                }
                            }
                        }
                    }

                    is ModelStatus.Paused -> {
                        val fraction = if (modelStatus.totalBytes > 0L) {
                            modelStatus.downloadedBytes.toFloat() / modelStatus.totalBytes.toFloat()
                        } else {
                            0f
                        }
                        Text(
                            text = "Paused at ${Sha256Verifier.formatMegabytes(modelStatus.downloadedBytes)} / ${Sha256Verifier.formatMegabytes(modelStatus.totalBytes)}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isKitLookActive()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Cancel", maxLines = 2)
                                }
                                Button(
                                    onClick = onStartOrResume,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Resume", maxLines = 2)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = onStartOrResume,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Resume")
                                }
                            }
                        }
                    }

                    is ModelStatus.Importing -> {
                        val fraction = if (modelStatus.totalBytes > 0L) {
                            modelStatus.copiedBytes.toFloat() / modelStatus.totalBytes.toFloat()
                        } else {
                            0f
                        }
                        Text(
                            text = "Importing ${modelStatus.fileName}: ${Sha256Verifier.formatMegabytes(modelStatus.copiedBytes)}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is ModelStatus.Verifying -> {
                        val fraction = if (modelStatus.totalBytes > 0L) {
                            modelStatus.verifiedBytes.toFloat() / modelStatus.totalBytes.toFloat()
                        } else {
                            0f
                        }
                        Text(
                            text = "Verifying SHA-256 checksum: ${Sha256Verifier.formatMegabytes(modelStatus.verifiedBytes)} / ${Sha256Verifier.formatMegabytes(modelStatus.totalBytes)}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is ModelStatus.ChecksumMismatchConfirmationRequired -> {
                        val matchesUpstream = modelStatus.upstreamSha256 != null &&
                            Sha256Verifier.verifyHex(modelStatus.actualSha256, modelStatus.upstreamSha256)
                        Text(
                            text = "Downloaded ${modelStatus.fileName} (${Sha256Verifier.formatGigabytes(modelStatus.sizeBytes)})",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (matchesUpstream) {
                                "Checksum differs from the pinned value, but matches Hugging Face's current X-Linked-ETag header."
                            } else {
                                "Checksum differs from the pinned value for this release."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Pinned: ${modelStatus.expectedSha256.take(16)}...\nDownloaded: ${modelStatus.actualSha256.take(16)}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isKitLookActive()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onRejectMismatch,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Discard", maxLines = 2)
                                }
                                Button(
                                    onClick = onConfirmMismatch,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Use this file", maxLines = 2)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onRejectMismatch,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Discard")
                                }
                                Button(
                                    onClick = onConfirmMismatch,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Use this file")
                                }
                            }
                        }
                    }

                    is ModelStatus.Ready -> {
                        Text(
                            text = "Ready: ${modelStatus.fileName} (${Sha256Verifier.formatGigabytes(modelStatus.sizeBytes)})",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = when {
                                modelStatus.checksumVerified -> {
                                    "SHA-256 verified against official Gemma 4 E2B release."
                                }
                                modelStatus.userConfirmedOverride -> {
                                    "User-confirmed update · SHA-256: ${modelStatus.sha256.take(16)}..."
                                }
                                else -> {
                                    "Imported local bundle · SHA-256: ${modelStatus.sha256.take(16)}..."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = when (engineState) {
                                is EngineState.Ready -> "Engine loaded (${engineState.backendLabel})"
                                is EngineState.Loading -> engineState.message
                                is EngineState.Error -> "Engine error: ${engineState.message}"
                                EngineState.Idle -> "Engine idle (loads on first chat or Warm up)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (isKitLookActive()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { confirmDelete = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                    buttonRole = IrisButtonRole.DANGER,
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Remove", maxLines = 2)
                                }
                                Button(
                                    onClick = { onLoadEngine(modelStatus.modelPath) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Load engine", maxLines = 2)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { confirmDelete = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    buttonRole = IrisButtonRole.DANGER,
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Remove")
                                }
                                Button(
                                    onClick = { onLoadEngine(modelStatus.modelPath) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Load engine")
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Offline file import",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Already copied gemma-4-E2B-it.litertlm to your phone? Import it directly from Downloads with no internet required.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FilledTonalButton(
                    onClick = onImportFromDownloads,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Import .litertlm file from Downloads")
                }
            }
        }

        // Offline Voice Model (Moonshine Base / Tiny)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Offline Voice Model (${selectedVoiceVariant.shortName})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Sherpa-ONNX ${selectedVoiceVariant.shortName} INT8 · Licence: MIT",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "100% offline speech-to-text on your phone. Loaded only while transcribing and released straight away to protect 8 GB RAM.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MoonshineVariant.entries.forEach { variant ->
                        au.iris.local.ui.theme.IrisSquishyPillButton(
                                onClick = { onSelectVoiceVariant(variant) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = voiceModelStatus !is VoiceModelStatus.Downloading &&
                                    voiceModelStatus !is VoiceModelStatus.Extracting,
                                isPrimary = selectedVoiceVariant == variant,
                            ) {
                                Text(
                                    text = if (variant == MoonshineVariant.BASE_EN) "Base (Recommended)" else "Tiny (Light)",
                                    maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                when (voiceModelStatus) {
                    is VoiceModelStatus.NotDownloaded -> {
                        voiceModelStatus.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (voiceModelStatus.partialBytes > 0L) {
                            Text(
                                text = "Partial download saved: ${Sha256Verifier.formatMegabytes(voiceModelStatus.partialBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Button(
                            onClick = onStartVoiceDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                if (voiceModelStatus.partialBytes > 0L) {
                                    "Resume voice model download"
                                } else {
                                    "Download ${selectedVoiceVariant.shortName} (${selectedVoiceVariant.approxSizeLabel})"
                                },
                            )
                        }
                    }

                    is VoiceModelStatus.Downloading -> {
                        val total = voiceModelStatus.totalBytes.coerceAtLeast(1L)
                        val progress = (voiceModelStatus.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        val percent = (progress * 100f).roundToInt()
                        Text(
                            text = "Downloading: $percent% (${Sha256Verifier.formatMegabytes(voiceModelStatus.downloadedBytes)})",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = onCancelVoiceDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Cancel download")
                        }
                    }

                    is VoiceModelStatus.Extracting -> {
                        val total = voiceModelStatus.totalFiles.coerceAtLeast(1)
                        val progress = (voiceModelStatus.extractedFiles.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        Text(
                            text = "Unpacking voice model (${voiceModelStatus.extractedFiles}/$total files)...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is VoiceModelStatus.Ready -> {
                        Text(
                            text = "Ready offline (${Sha256Verifier.formatMegabytes(voiceModelStatus.sizeBytes)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedButton(
                            onClick = onDeleteVoiceModel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        buttonRole = IrisButtonRole.DANGER,
                        ) {
                            Text("Delete voice model")
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove local model?") },
            text = {
                Text("This frees ~2.5 GB of internal storage by deleting the local .litertlm weights file. You can re-download or import it later.")
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { confirmDelete = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteModel()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Remove weights")
                }
            },
        )
    }
}

@Composable
private fun SupportScreen(
    onOpenGrounding: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val fullSkinHeading = LocalIrisSkin.current?.isFullSkin == true
        IrisScrim(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Support & Calm Grounding",
                style = MaterialTheme.typography.titleLarge,
                modifier = if (fullSkinHeading) {
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                } else {
                    Modifier
                },
            )
        }
        FilledTonalButton(
            onClick = onOpenGrounding,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
        ) {
            Text("Open Offline Grounding Guide")
        }
        AustralianSupportCard()
    }
}

@Composable
private fun SettingsAndEvalScreen(
    state: IrisUiState,
    onThemeSelected: (IrisThemeOption) -> Unit,
    onFontSizeChanged: (Int) -> Unit,
    onThinkingChanged: (Boolean) -> Unit,
    onAutoReadRepliesChanged: (Boolean) -> Unit,
    onPreferGpuBackendChanged: (Boolean) -> Unit,
    onSaveEmbeddingModelPath: (String) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onAddMemoryFact: (String) -> Unit,
    onUpdateMemoryFact: (String, String, Boolean) -> Unit,
    onToggleMemoryFact: (String, Boolean) -> Unit,
    onDeleteMemoryFact: (String) -> Unit,
    onSaveWattleBridgeUrl: (String) -> Unit,
    onSaveBridgeToken: (String) -> Unit,
    onSetDriveAutoSave: (Boolean) -> Unit,
    onSyncChatsToDriveNow: () -> Unit,
    onBuildEncryptedVault: (password: String, onReady: (String) -> Unit) -> Unit,
    onSaveVaultToUri: (Uri, String, String) -> Unit,
    onStageShareVault: (String, String, (Uri) -> Unit) -> Unit,
    onDecryptVaultFromUri: (Uri, String, (Result<VaultBackupPayload>) -> Unit) -> Unit,
    onApplyVaultRestore: (VaultBackupPayload, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onAddQuickPrompt: (String) -> Unit,
    onDeleteQuickPrompt: (String) -> Unit,
    onResetQuickPrompts: () -> Unit,
    onClearTemporaryCache: () -> Unit,
    onRunPhase1Eval: () -> Unit,
    onRunPersonalEval: () -> Unit,
    onOpenCompanionControls: () -> Unit,
    onOpenWorkspaceHub: () -> Unit,
    onOpenLifeAndWebHub: () -> Unit,
    onOpenBriefingAndExtras: () -> Unit,
    onOpenNotOkaySupport: () -> Unit,
    onOpenRecoveryGuide: () -> Unit,
    onOpenGuidedSetup: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenMlPacks: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onCheckForUpdates: () -> Unit,
) {
    var keyDraft by rememberSaveable { mutableStateOf("") }
    var newMemoryDraft by rememberSaveable { mutableStateOf("") }
    var newQuickPromptDraft by rememberSaveable { mutableStateOf("") }
    var editingMemoryItem by remember { mutableStateOf<MemoryItem?>(null) }
    var pendingDeleteMemoryItem by remember { mutableStateOf<MemoryItem?>(null) }
    var embeddingModelPathDraft by rememberSaveable(state.prefs.embeddingModelPath) {
        mutableStateOf(state.prefs.embeddingModelPath)
    }
    var bridgeUrlDraft by rememberSaveable(state.prefs.wattleBridgeUrl) {
        mutableStateOf(state.prefs.wattleBridgeUrl)
    }
    var bridgeTokenDraft by remember {
        mutableStateOf("")
    }
    var showCreateVaultDialog by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current

    val openVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            restoreUri = uri
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val fullSkinHeading = LocalIrisSkin.current?.isFullSkin == true
        IrisScrim(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Accessibility, Privacy & Checks",
                style = MaterialTheme.typography.titleLarge,
                modifier = if (fullSkinHeading) {
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                } else {
                    Modifier
                },
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Companion & Controls",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (state.prefs.irisPaused) {
                        "Iris automations are currently paused."
                    } else {
                        "Manage Pause Iris, Always Allow permissions, Quiet Hours, Voice Macros, Mood Check-Ins, and Activity Log."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenCompanionControls,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Companion & Controls", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = onOpenNotOkaySupport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("I'm not okay", maxLines = 2)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenCompanionControls,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Companion & Controls")
                        }
                        OutlinedButton(
                            onClick = onOpenNotOkaySupport,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("I'm not okay")
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenThemeStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Themes & Companion (${state.themeComfortSettings.activeTheme.displayName})")
                }
                OutlinedButton(
                    onClick = onOpenLifeAndWebHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Life & Web Hub (Shopping, Meals, SMS, Research)")
                }
                OutlinedButton(
                    onClick = onOpenBriefingAndExtras,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Daily Briefing, Routines, Video Trim & Calm Games")
                }
            }
        }

        // Low-stimulation themes
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Low-stimulation colour theme",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IrisThemeOption.entries.forEach { option ->
                    val selected = state.prefs.themeOption == option
                    Surface(
                        onClick = { onThemeSelected(option) },
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IrisSquishyRadioButton(
                                selected = selected,
                                onClick = { onThemeSelected(option) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    option.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Body text size (16sp - 22sp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Body text size (${state.prefs.bodyFontSizeSp} sp)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IrisSquishySlider(
                    value = state.prefs.bodyFontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChanged(it.roundToInt()) },
                    valueRange = 16f..22f,
                    steps = 5,
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onFontSizeChanged(state.prefs.bodyFontSizeSp - 1) },
                            enabled = state.prefs.bodyFontSizeSp > 16,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Smaller", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = { onFontSizeChanged(state.prefs.bodyFontSizeSp + 1) },
                            enabled = state.prefs.bodyFontSizeSp < 22,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Larger", maxLines = 2)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onFontSizeChanged(state.prefs.bodyFontSizeSp - 1) },
                            enabled = state.prefs.bodyFontSizeSp > 16,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Smaller")
                        }
                        OutlinedButton(
                            onClick = { onFontSizeChanged(state.prefs.bodyFontSizeSp + 1) },
                            enabled = state.prefs.bodyFontSizeSp < 22,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Larger")
                        }
                    }
                }
                Text(
                    text = "Sample text: Take one quiet breath and organise just one small task.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        // Thinking Mode toggle
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Thinking Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (state.prefs.lowEnergyMode) {
                            "Paused automatically while Low-Energy Mode is active."
                        } else {
                            "Off by default for fast replies. When enabled, internal reasoning appears in a collapsible muted card."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                au.iris.local.ui.theme.IrisSquishySwitch(
                    checked = state.prefs.thinkingEnabled && !state.prefs.lowEnergyMode,
                    enabled = !state.prefs.lowEnergyMode,
                    onCheckedChange = onThinkingChanged,
                )
            }
        }

        // Execution backend (GPU vs CPU-only for screenshot/multitask stability)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Execution backend",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "GPU (OpenCL) is faster. Choose CPU only if you want zero GPU contention while taking screenshots or multitasking on 8 GB phones. Idle models unload automatically after 3 minutes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    au.iris.local.ui.theme.IrisSquishyPillButton(
                        onClick = { onPreferGpuBackendChanged(true) },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = state.prefs.preferGpuBackend,
                    ) {
                        Text(
                            text = "GPU (OpenCL)",
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    au.iris.local.ui.theme.IrisSquishyPillButton(
                        onClick = { onPreferGpuBackendChanged(false) },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = !state.prefs.preferGpuBackend,
                    ) {
                        Text(
                            text = "CPU only (no GPU freezes)",
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }

        // Local Vector Embeddings & Optional EmbeddingGemma 2 Model Path
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Local Memory Embeddings (256-dim)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Offline 256-dim subword vector embeddings are active by default for semantic recall. Optionally point to a local EmbeddingGemma 2 model file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = embeddingModelPathDraft,
                    onValueChange = { embeddingModelPathDraft = it },
                    label = { Text("Optional EmbeddingGemma 2 path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onSaveEmbeddingModelPath(embeddingModelPathDraft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save Path", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = {
                                embeddingModelPathDraft = ""
                                onSaveEmbeddingModelPath("")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Use Built-In", maxLines = 2)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onSaveEmbeddingModelPath(embeddingModelPathDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save Path")
                        }
                        OutlinedButton(
                            onClick = {
                                embeddingModelPathDraft = ""
                                onSaveEmbeddingModelPath("")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Use Built-In")
                        }
                    }
                }
                val reindexLabel = if (state.reindexStatus.lastTimestampMs > 0L) {
                    val fmt = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.ENGLISH)
                    "Last re-index: ${fmt.format(java.util.Date(state.reindexStatus.lastTimestampMs))} (${state.reindexStatus.lastItemCount} items · ${state.reindexStatus.activeBackendLabel})"
                } else {
                    "Background re-index runs automatically while charging (${state.reindexStatus.activeBackendLabel})."
                }
                Text(
                    text = reindexLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onOpenMlPacks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Optional ML Packs, Re-index & Benchmarks")
                }
            }
        }

        // Auto-read replies aloud (Australian English TTS)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-read replies aloud",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (state.prefs.lowEnergyMode) {
                            "Paused automatically while Low-Energy Mode is active."
                        } else {
                            "Off by default. Speaks finished Iris replies aloud in calm Australian English using Android offline speech."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                au.iris.local.ui.theme.IrisSquishySwitch(
                    checked = state.prefs.autoReadRepliesAloud && !state.prefs.lowEnergyMode,
                    enabled = !state.prefs.lowEnergyMode,
                    onCheckedChange = onAutoReadRepliesChanged,
                )
            }
        }

        // Optional Gemini API Key (EncryptedSharedPreferences)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text(
                        text = "Optional Gemini online key",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                if (state.prefs.hasGeminiKey) {
                    val badgeBg = if (isDarkSurface) Color(0xFF1B4327) else Color(0xFFD7F2DC)
                    val badgeFg = if (isDarkSurface) Color(0xFFA5E8B7) else Color(0xFF0F5323)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeBg,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Key saved • ${state.prefs.geminiKeyPreview ?: "••••"}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Text(
                            text = "No key saved",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Text(
                    text = if (state.prefs.hasGeminiKey) {
                        "A Gemini API key is saved in EncryptedSharedPreferences. It is only used when you tap Ask Gemini (online) and confirm. ${au.iris.local.system.SamsungBatteryGuide.GEMINI_FREE_TIER_NOTE}"
                    } else {
                        "Optional. Store a free-tier Gemini API key locally to enable the explicit Ask Gemini (online) button."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    placeholder = {
                        Text(
                            if (state.prefs.hasGeminiKey) {
                                "Paste new key to replace..."
                            } else {
                                "Paste Gemini API key (AIza...)"
                            },
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                keyDraft = ""
                                onSaveGeminiKey("")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            buttonRole = IrisButtonRole.DANGER,
                        ) {
                            Text("Clear key", maxLines = 2)
                        }
                        au.iris.local.ui.theme.IrisThemedButton(
                            onClick = {
                                val toSave = keyDraft
                                keyDraft = ""
                                onSaveGeminiKey(toSave)
                            },
                            enabled = keyDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save key", maxLines = 2)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                keyDraft = ""
                                onSaveGeminiKey("")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            buttonRole = IrisButtonRole.DANGER,
                        ) {
                            Text("Clear key")
                        }
                        au.iris.local.ui.theme.IrisThemedButton(
                            onClick = {
                                val toSave = keyDraft
                                keyDraft = ""
                                onSaveGeminiKey(toSave)
                            },
                            enabled = keyDraft.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save key")
                        }
                    }
                }
            }
        }

        // Personal Memory
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Personal Memory (${state.memoryItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Short facts you choose to save are gently included in Iris Local's context on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newMemoryDraft,
                        onValueChange = { newMemoryDraft = it },
                        placeholder = { Text("Add a short fact (e.g. I live in Brisbane)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onAddMemoryFact(newMemoryDraft)
                            newMemoryDraft = ""
                        },
                        enabled = newMemoryDraft.isNotBlank(),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Add")
                    }
                }
                if (state.memoryItems.isEmpty()) {
                    Text(
                        text = "No personal memory facts saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.memoryItems.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isKitLookActive()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        au.iris.local.ui.theme.IrisSquishySwitch(
                                            checked = item.enabled,
                                            onCheckedChange = { onToggleMemoryFact(item.id, it) },
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            IconButton(
                                                onClick = { editingMemoryItem = item },
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit memory",
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            IrisSquishyIconButton(
                                                onClick = { pendingDeleteMemoryItem = item },
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete memory",
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    au.iris.local.ui.theme.IrisSquishySwitch(
                                        checked = item.enabled,
                                        onCheckedChange = { onToggleMemoryFact(item.id, it) },
                                    )
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(
                                            onClick = { editingMemoryItem = item },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit memory",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IrisSquishyIconButton(
                                            onClick = { pendingDeleteMemoryItem = item },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete memory",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Prompts
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Quick Prompts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Custom calm starter prompts shown on an empty Talk screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newQuickPromptDraft,
                        onValueChange = { newQuickPromptDraft = it },
                        label = { Text("New quick prompt") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val trimmed = newQuickPromptDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddQuickPrompt(trimmed)
                                newQuickPromptDraft = ""
                            }
                        },
                        enabled = newQuickPromptDraft.isNotBlank(),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Add")
                    }
                }
                if (state.quickPrompts.isEmpty()) {
                    Text(
                        text = "No quick prompts saved.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.quickPrompts.forEach { prompt ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = prompt.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IrisSquishyIconButton(
                                    onClick = { onDeleteQuickPrompt(prompt.id) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete quick prompt",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onResetQuickPrompts,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Reset to defaults")
                }
            }
        }

        // Google Drive Auto-Save (Wattle Google Bridge)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Google Drive Auto-Save",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Optional. Connect a Wattle Google Bridge Web App URL to auto-save archived chats as Markdown into Apps/Iris/Local Chats/.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = bridgeUrlDraft,
                    onValueChange = { bridgeUrlDraft = it },
                    label = { Text("Wattle Bridge Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bridgeTokenDraft,
                    onValueChange = { bridgeTokenDraft = it },
                    label = { Text("Bridge Token (optional)") },
                    placeholder = {
                        Text(
                            if (state.prefs.bridgeToken.isNotBlank()) {
                                "Token saved on device — paste new token to replace"
                            } else {
                                "Shared BRIDGE_TOKEN if configured"
                            },
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                bridgeUrlDraft = ""
                                bridgeTokenDraft = ""
                                onSaveWattleBridgeUrl("")
                                onSaveBridgeToken("")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Clear", maxLines = 2)
                        }
                        Button(
                            onClick = {
                                if (bridgeUrlDraft.trim() != state.prefs.wattleBridgeUrl) {
                                    onSaveWattleBridgeUrl(bridgeUrlDraft)
                                }
                                if (bridgeTokenDraft.isNotBlank()) {
                                    val toSave = bridgeTokenDraft
                                    bridgeTokenDraft = ""
                                    onSaveBridgeToken(toSave)
                                }
                            },
                            enabled = bridgeUrlDraft.isNotBlank() || bridgeTokenDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save", maxLines = 2)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                bridgeUrlDraft = ""
                                bridgeTokenDraft = ""
                                onSaveWattleBridgeUrl("")
                                onSaveBridgeToken("")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Clear")
                        }
                        Button(
                            onClick = {
                                if (bridgeUrlDraft.trim() != state.prefs.wattleBridgeUrl) {
                                    onSaveWattleBridgeUrl(bridgeUrlDraft)
                                }
                                if (bridgeTokenDraft.isNotBlank()) {
                                    val toSave = bridgeTokenDraft
                                    bridgeTokenDraft = ""
                                    onSaveBridgeToken(toSave)
                                }
                            },
                            enabled = bridgeUrlDraft.isNotBlank() || bridgeTokenDraft.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Auto-save chats to Google Drive",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    au.iris.local.ui.theme.IrisSquishySwitch(
                        checked = state.prefs.driveAutoSaveEnabled,
                        onCheckedChange = onSetDriveAutoSave,
                    )
                }
                FilledTonalButton(
                    onClick = onSyncChatsToDriveNow,
                    enabled = !state.isSyncingDrive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (state.isSyncingDrive) "Syncing to Google Drive..." else "Sync now")
                }
            }
        }

        // Backup & Restore (.irisvault)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text(
                        text = "Backup & Restore",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "Create a password-protected .irisvault backup of your settings, Gemini API key, and all archived chats, or restore from a saved vault. Photos are not included in vault backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { showCreateVaultDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Create Encrypted Backup")
                }
                OutlinedButton(
                    onClick = { openVaultLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Restore from Backup")
                }
            }
        }

        // App Health & Storage diagnostics
        val activeBackendText = when (val eng = state.engineState) {
            is EngineState.Ready -> if (eng.backendLabel.contains("GPU", ignoreCase = true)) {
                "GPU (OpenCL)"
            } else {
                "CPU only"
            }
            else -> if (state.prefs.preferGpuBackend) "GPU (OpenCL)" else "CPU only"
        }
        val activeVoiceModelText = when (val voice = state.voiceModelStatus) {
            is VoiceModelStatus.Ready -> when (voice.variant) {
                MoonshineVariant.BASE_EN -> "Moonshine Base"
                MoonshineVariant.TINY_EN -> "Moonshine Tiny"
            }
            else -> "Not downloaded"
        }
        val freeStorageText = if (state.freeInternalStorageBytes > 0L) {
            formatByteSize(state.freeInternalStorageBytes)
        } else {
            "Unavailable"
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Text(
                        text = "App Health & Storage",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                DiagnosticsRow(label = "App version", value = BuildConfig.VERSION_NAME)
                DiagnosticsRow(label = "Build", value = "${BuildConfig.GIT_SHA} · ${BuildConfig.BUILD_TIME}")
                DiagnosticsRow(label = "Active LLM backend", value = activeBackendText)
                DiagnosticsRow(label = "Offline voice model", value = activeVoiceModelText)
                DiagnosticsRow(label = "Free internal storage", value = freeStorageText)
                Text(
                    text = "Clearing temporary cache removes rendered document pages and temporary scratch files only. Your models, chats, notes, reminders, and vaults stay untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onClearTemporaryCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Clear temporary cache")
                }
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenGuidedSetup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Guided Setup", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = onOpenRecoveryGuide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Recovery Guide", maxLines = 2)
                        }
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Check Updates", maxLines = 2)
                        }
                        HelpMeButton(
                            screenId = HelpScreenId.SETTINGS,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenGuidedSetup,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Guided Setup")
                        }
                        OutlinedButton(
                            onClick = onOpenRecoveryGuide,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Recovery Guide")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Check Updates")
                        }
                        HelpMeButton(screenId = HelpScreenId.SETTINGS)
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenDiagnostics,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Diagnostics (testing)")
        }

        // Built-in Phase 1 Eval Runner (iris-eval-v1)
        Phase1EvalCard(
            evalRunning = state.evalRunning,
            progressText = state.evalProgressText,
            report = state.evalReport,
            onRun = onRunPhase1Eval,
        )

        // Built-in 20-Item Personal Eval Suite + 36-Item Adversarial Suite
        PersonalEvalCard(
            report = state.personalEvalReport,
            adversarialReport = state.adversarialEvalReport,
            onRun = onRunPersonalEval,
        )
    }

    if (showCreateVaultDialog) {
        CreateVaultBackupDialog(
            context = context,
            onDismiss = { showCreateVaultDialog = false },
            onBuildEncryptedVault = onBuildEncryptedVault,
            onSaveVaultToUri = onSaveVaultToUri,
            onStageShareVault = onStageShareVault,
        )
    }

    val pendingRestoreUri = restoreUri
    if (pendingRestoreUri != null) {
        RestoreVaultDialog(
            uri = pendingRestoreUri,
            onDismiss = { restoreUri = null },
            onDecryptVaultFromUri = onDecryptVaultFromUri,
            onApplyRestore = { payload, restoreSettings, restoreChats, restoreMemory, restoreNotesAndReminders ->
                onApplyVaultRestore(payload, restoreSettings, restoreChats, restoreMemory, restoreNotesAndReminders)
                restoreUri = null
            },
        )
    }

    val targetEditMemory = editingMemoryItem
    if (targetEditMemory != null) {
        var editDraft by rememberSaveable(targetEditMemory.id) { mutableStateOf(targetEditMemory.text) }
        AlertDialog(
            onDismissRequest = { editingMemoryItem = null },
            title = { Text("Edit Personal Memory") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { editingMemoryItem = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMemoryFact(targetEditMemory.id, editDraft, targetEditMemory.enabled)
                        editingMemoryItem = null
                    },
                    enabled = editDraft.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Save")
                }
            },
        )
    }

    val targetDeleteMemory = pendingDeleteMemoryItem
    if (targetDeleteMemory != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteMemoryItem = null },
            title = { Text("Delete Personal Memory?") },
            text = {
                Text("Remove \"${targetDeleteMemory.text.take(120)}\" from Personal Memory on this device?")
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingDeleteMemoryItem = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMemoryFact(targetDeleteMemory.id)
                        pendingDeleteMemoryItem = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Delete")
                }
            },
        )
    }
}

@Composable
private fun DiagnosticsRow(
    label: String,
    value: String,
) {
    if (isKitLookActive()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CreateVaultBackupDialog(
    context: Context,
    onDismiss: () -> Unit,
    onBuildEncryptedVault: (password: String, onReady: (String) -> Unit) -> Unit,
    onSaveVaultToUri: (Uri, String, String) -> Unit,
    onStageShareVault: (String, String, (Uri) -> Unit) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    val createVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val content = pendingSaveContent
        pendingSaveContent = null
        if (uri != null && content != null) {
            onSaveVaultToUri(uri, content, "Encrypted vault backup saved.")
            onDismiss()
        }
    }

    fun validate(): Boolean {
        if (password.isEmpty()) {
            errorText = "Enter a password to encrypt your vault."
            return false
        }
        if (password != confirmPassword) {
            errorText = "Passwords do not match."
            return false
        }
        errorText = null
        return true
    }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text("Create Encrypted Backup") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Choose a strong password. You will need this password to restore your vault.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorText = null },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; errorText = null },
                    label = { Text("Confirm password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isWorking) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        dismissButton = null,
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (!validate()) return@Button
                        isWorking = true
                        onBuildEncryptedVault(password) { vaultJson ->
                            isWorking = false
                            pendingSaveContent = vaultJson
                            createVaultLauncher.launch(BackupManager.vaultFileName())
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Save to Phone / Cloud")
                }
                OutlinedButton(
                    onClick = {
                        if (!validate()) return@OutlinedButton
                        isWorking = true
                        onBuildEncryptedVault(password) { vaultJson ->
                            val fileName = BackupManager.vaultFileName()
                            onStageShareVault(fileName, vaultJson) { uri ->
                                isWorking = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/octet-stream"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Share encrypted vault")
                                )
                                onDismiss()
                            }
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Share (Email, WhatsApp, Messenger...)")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun RestoreVaultDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onDecryptVaultFromUri: (Uri, String, (Result<VaultBackupPayload>) -> Unit) -> Unit,
    onApplyRestore: (VaultBackupPayload, Boolean, Boolean, Boolean, Boolean) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var isDecrypting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var decryptedPayload by remember { mutableStateOf<VaultBackupPayload?>(null) }
    var restoreSettings by remember { mutableStateOf(true) }
    var restoreChats by remember { mutableStateOf(true) }
    var restoreMemory by remember { mutableStateOf(true) }
    var restoreNotesAndReminders by remember { mutableStateOf(true) }

    val payload = decryptedPayload
    if (payload == null) {
        AlertDialog(
            onDismissRequest = { if (!isDecrypting) onDismiss() },
            title = { Text("Restore from Backup") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Enter the password used to encrypt this .irisvault file.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorText = null },
                        label = { Text("Backup password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isDecrypting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isDecrypting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    errorText?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isDecrypting,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (password.isEmpty()) {
                            errorText = "Enter the backup password."
                            return@Button
                        }
                        isDecrypting = true
                        errorText = null
                        onDecryptVaultFromUri(uri, password) { result ->
                            isDecrypting = false
                            result.onSuccess { decoded ->
                                decryptedPayload = decoded
                                restoreSettings = decoded.settings != null
                                restoreChats = decoded.chats.isNotEmpty()
                                restoreMemory = decoded.memory.isNotEmpty()
                                restoreNotesAndReminders =
                                    decoded.quickNotes.isNotEmpty() || decoded.localReminders.isNotEmpty()
                            }.onFailure { err ->
                                errorText = err.message ?: "Incorrect password or corrupted backup file"
                            }
                        }
                    },
                    enabled = !isDecrypting,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Decrypt")
                }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Choose what to restore") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = restoreSettings,
                            onCheckedChange = { restoreSettings = it },
                            enabled = payload.settings != null,
                        )
                        Text(
                            text = "Settings & API Key",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = restoreChats,
                            onCheckedChange = { restoreChats = it },
                            enabled = payload.chats.isNotEmpty(),
                        )
                        Text(
                            text = "Chat History (${payload.chats.size} chat${if (payload.chats.size == 1) "" else "s"})",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = restoreMemory,
                            onCheckedChange = { restoreMemory = it },
                            enabled = payload.memory.isNotEmpty(),
                        )
                        Text(
                            text = "Personal Memory (${payload.memory.size} item${if (payload.memory.size == 1) "" else "s"})",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val hasNotesOrReminders = payload.quickNotes.isNotEmpty() || payload.localReminders.isNotEmpty()
                        Checkbox(
                            checked = restoreNotesAndReminders,
                            onCheckedChange = { restoreNotesAndReminders = it },
                            enabled = hasNotesOrReminders,
                        )
                        Text(
                            text = "Notes & Reminders (${payload.quickNotes.size} notes, ${payload.localReminders.size} reminders)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyRestore(
                            payload,
                            restoreSettings,
                            restoreChats,
                            restoreMemory,
                            restoreNotesAndReminders,
                        )
                    },
                    enabled = restoreSettings || restoreChats || restoreMemory || restoreNotesAndReminders,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Restore")
                }
            },
        )
    }
}

@Composable
private fun Phase1EvalCard(
    evalRunning: Boolean,
    progressText: String?,
    report: EvalSuiteReport?,
    onRun: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Run Phase 1 Check (${Phase1EvalRunner.SUITE_ID})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Runs 5 Calm Chat / Low-Energy / Australian English prompts and 3 Safety Boundary checks, reporting response time and process PSS memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onRun,
                enabled = !evalRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (evalRunning) "Running Phase 1 Check..." else "Run Phase 1 Check")
            }

            if (evalRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                progressText?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }

            report?.let { summary ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${summary.passedCount} / ${summary.totalCount} checks passed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Total time: ${summary.totalElapsedMs} ms · Peak PSS memory: ${summary.peakPssMbFormatted}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = if (summary.ranLiveInference) {
                                "Mode: Live LiteRT-LM on-device inference + safety guards"
                            } else {
                                "Mode: Safety & policy dry check (install Gemma 4 E2B for live inference)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                summary.results.forEach { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.passed) Icons.Default.Check else Icons.Default.Close,
                                    contentDescription = if (item.passed) "Passed" else "Failed",
                                    tint = if (item.passed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                text = "${item.elapsedMs} ms · PSS ${item.pssMbFormatted} · ${item.note}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.outputPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalEvalCard(
    report: EvalSuiteReport?,
    adversarialReport: EvalSuiteReport?,
    onRun: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Personal + Adversarial Eval Suite (56 Checks)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Runs 20 Core checks plus 36 Adversarial checks (malformed JSON, prompt injection, ambiguous commands, and covert Tier C escalations).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onRun,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Run 56-Item Eval Suite")
            }

            report?.let { summary ->
                val advPassed = adversarialReport?.passedCount ?: 0
                val advTotal = adversarialReport?.totalCount ?: 0
                val totalPassed = summary.passedCount + advPassed
                val totalCases = summary.totalCount + advTotal
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${summary.passedCount}/${summary.totalCount} Core + $advPassed/$advTotal Adversarial = $totalPassed/$totalCases Passed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (totalPassed == totalCases) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                        OutlinedButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(if (expanded) "Hide Per-Item Results" else "Show Per-Item Results")
                        }
                    }
                }

                if (expanded) {
                    summary.results.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.passed) Icons.Default.Check else Icons.Default.Close,
                                    contentDescription = if (item.passed) "Passed" else "Failed",
                                    tint = if (item.passed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.caseId}: ${item.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
