package au.iris.local.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import au.iris.local.eval.EvalSuiteReport
import au.iris.local.eval.Phase1EvalRunner
import au.iris.local.llm.EngineState
import au.iris.local.model.ModelSpec
import au.iris.local.model.ModelStatus
import au.iris.local.model.Sha256Verifier
import au.iris.local.ui.theme.IrisLocalTheme
import au.iris.local.ui.theme.IrisThemeOption
import kotlin.math.roundToInt

@Composable
fun IrisLocalApp(
    viewModel: IrisViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showTodaysOneThingDialog by rememberSaveable { mutableStateOf(false) }
    var dismissedMismatchSha by remember { mutableStateOf<String?>(null) }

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
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                IrisTopBar(
                    lowEnergyMode = state.prefs.lowEnergyMode,
                    onToggleLowEnergy = viewModel::toggleLowEnergyMode,
                    onOpenGrounding = { viewModel.setGroundingSheetVisible(true) },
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

                if (state.showLowEnergyHome && state.prefs.lowEnergyMode) {
                    LowEnergyHomeView(
                        todaysOneThing = state.todaysOneThing,
                        modelStatus = state.modelStatus,
                        onTalk = viewModel::openLowEnergyTalk,
                        onGrounding = { viewModel.setGroundingSheetVisible(true) },
                        onTodaysOneThing = { showTodaysOneThingDialog = true },
                        onOpenSupport = { viewModel.selectSection(AppSection.SUPPORT) },
                        onOpenModels = { viewModel.selectSection(AppSection.MODEL_SETUP) },
                        onOpenSettings = { viewModel.selectSection(AppSection.SETTINGS) },
                    )
                } else {
                    when (state.activeSection) {
                        AppSection.CHAT -> ChatScreen(
                            state = state,
                            onSendMessage = viewModel::sendLocalMessage,
                            onStopGenerating = viewModel::stopGenerating,
                            onClearChat = viewModel::clearConversation,
                            onRequestGeminiOnline = viewModel::requestAskGeminiOnline,
                            onOpenModelSetup = { viewModel.selectSection(AppSection.MODEL_SETUP) },
                            onReturnToLowEnergyHome = viewModel::openLowEnergyHome,
                            onVoiceInputUnavailable = {
                                viewModel.showBanner("Voice recognition is not available on this device.")
                            },
                        )

                        AppSection.MODEL_SETUP -> ModelSetupScreen(
                            modelStatus = state.modelStatus,
                            engineState = state.engineState,
                            onStartOrResume = { viewModel.startOrResumeModelDownload(allowCellular = false) },
                            onScheduleWifi = viewModel::scheduleWifiBackgroundDownload,
                            onPause = viewModel::pauseModelDownload,
                            onCancel = viewModel::cancelModelDownload,
                            onConfirmMismatch = viewModel::confirmMismatchedModelDownload,
                            onRejectMismatch = viewModel::rejectMismatchedModelDownload,
                            onImportFromDownloads = { openDocumentLauncher.launch(arrayOf("*/*")) },
                            onLoadEngine = { path -> viewModel.warmUpEngine(path) },
                            onDeleteModel = viewModel::deleteInstalledModel,
                        )

                        AppSection.SUPPORT -> SupportScreen(
                            onOpenGrounding = { viewModel.setGroundingSheetVisible(true) },
                        )

                        AppSection.SETTINGS -> SettingsAndEvalScreen(
                            state = state,
                            onThemeSelected = viewModel::setThemeOption,
                            onFontSizeChanged = viewModel::setBodyFontSizeSp,
                            onThinkingChanged = viewModel::setThinkingEnabled,
                            onSaveGeminiKey = viewModel::saveGeminiApiKey,
                            onRunPhase1Eval = viewModel::runPhase1Eval,
                        )
                    }
                }
            }
        }

        if (state.showGroundingSheet) {
            GroundingBottomSheet(
                onDismiss = { viewModel.setGroundingSheetVisible(false) },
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

        val pendingOnline = state.pendingOnlinePrompt
        if (pendingOnline != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissAskGeminiConfirm,
                title = { Text("Ask Gemini (online)?") },
                text = {
                    Text(
                        "Iris Local keeps chat offline by default. Sending this single prompt uses your saved Gemini API key over the internet (gemini-2.5-flash-lite)."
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
    }
}

@Composable
private fun IrisTopBar(
    lowEnergyMode: Boolean,
    onToggleLowEnergy: () -> Unit,
    onOpenGrounding: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Iris Local",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (lowEnergyMode) {
                Button(
                    onClick = onToggleLowEnergy,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("Low-Energy: On", maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = onToggleLowEnergy,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("Low-Energy", maxLines = 1)
                }
            }

            FilledTonalButton(
                onClick = onOpenGrounding,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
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
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        NavigationBarItem(
            selected = activeSection == AppSection.CHAT,
            onClick = { onSelectSection(AppSection.CHAT) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Talk") },
            label = { Text("Talk") },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.MODEL_SETUP,
            onClick = { onSelectSection(AppSection.MODEL_SETUP) },
            icon = { Icon(Icons.Default.Info, contentDescription = "Model Setup") },
            label = { Text("Model") },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.SUPPORT,
            onClick = { onSelectSection(AppSection.SUPPORT) },
            icon = { Icon(Icons.Default.Phone, contentDescription = "Support") },
            label = { Text("Support") },
        )
        NavigationBarItem(
            selected = activeSection == AppSection.SETTINGS,
            onClick = { onSelectSection(AppSection.SETTINGS) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Settings") },
        )
    }
}

@Composable
private fun LowEnergyHomeView(
    todaysOneThing: String,
    modelStatus: ModelStatus,
    onTalk: () -> Unit,
    onGrounding: () -> Unit,
    onTodaysOneThing: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenSettings: () -> Unit,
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

@Composable
private fun ChatScreen(
    state: IrisUiState,
    onSendMessage: (String) -> Unit,
    onStopGenerating: () -> Unit,
    onClearChat: () -> Unit,
    onRequestGeminiOnline: (String) -> Unit,
    onOpenModelSetup: () -> Unit,
    onReturnToLowEnergyHome: () -> Unit,
    onVoiceInputUnavailable: () -> Unit,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                inputText = if (inputText.isBlank()) {
                    spoken
                } else {
                    "${inputText.trimEnd()} $spoken"
                }
            }
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                TextButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("New chat")
                }
            }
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
                    onRequestGeminiOnline = onRequestGeminiOnline,
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (state.prefs.lowEnergyMode) {
                            "A short note is plenty..."
                        } else {
                            "Write calmly here..."
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = true,
                    keyboardType = KeyboardType.Text,
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp),
                maxLines = 5,
            )

            IconButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-AU")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak calmly to Iris Local")
                    }
                    try {
                        speechLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        onVoiceInputUnavailable()
                    }
                },
                enabled = !state.isGenerating,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 52.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Voice input",
                )
            }

            if (state.isGenerating) {
                OutlinedButton(
                    onClick = onStopGenerating,
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 52.dp),
                ) {
                    Text("Stop")
                }
            } else {
                Button(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 52.dp),
                ) {
                    Text("Send")
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Start a fresh conversation?") },
            text = { Text("This clears the current chat messages from the screen.") },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearChat()
                    },
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Clear chat")
                }
            },
        )
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessage,
    onRequestGeminiOnline: (String) -> Unit,
) {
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
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        message.backendBadge?.let { badge ->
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
                        if (message.text.isNotBlank() && !message.isStreaming) {
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                    copied = true
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = if (copied) "Copied" else "Copy message",
                                    modifier = Modifier.size(18.dp),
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

                if (message.thoughtText.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            TextButton(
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
                        onClick = { onRequestGeminiOnline(promptForOnline) },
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
    onStartOrResume: () -> Unit,
    onScheduleWifi: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onConfirmMismatch: () -> Unit,
    onRejectMismatch: () -> Unit,
    onImportFromDownloads: () -> Unit,
    onLoadEngine: (String) -> Unit,
    onDeleteModel: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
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
        Text(
            text = "Support & Calm Grounding",
            style = MaterialTheme.typography.titleLarge,
        )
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
    onSaveGeminiKey: (String) -> Unit,
    onRunPhase1Eval: () -> Unit,
) {
    var keyDraft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Accessibility, Privacy & Checks",
            style = MaterialTheme.typography.titleLarge,
        )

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
                            RadioButton(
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
                Slider(
                    value = state.prefs.bodyFontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChanged(it.roundToInt()) },
                    valueRange = 16f..22f,
                    steps = 5,
                )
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
                Switch(
                    checked = state.prefs.thinkingEnabled && !state.prefs.lowEnergyMode,
                    enabled = !state.prefs.lowEnergyMode,
                    onCheckedChange = onThinkingChanged,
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
                Text(
                    text = if (state.prefs.hasGeminiKey) {
                        "A Gemini API key is saved in EncryptedSharedPreferences. It is only used when you tap Ask Gemini (online) and confirm."
                    } else {
                        "Optional. Store a free-tier Gemini API key locally to enable the explicit Ask Gemini (online) button."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    placeholder = { Text("Paste Gemini API key (AIza...)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                    ) {
                        Text("Clear key")
                    }
                    Button(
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

        // Built-in Phase 1 Eval Runner (iris-eval-v1)
        Phase1EvalCard(
            evalRunning = state.evalRunning,
            progressText = state.evalProgressText,
            report = state.evalReport,
            onRun = onRunPhase1Eval,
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
