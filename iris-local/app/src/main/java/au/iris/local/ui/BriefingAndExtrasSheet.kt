package au.iris.local.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.ButtonDefaults
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import au.iris.local.briefing.ActHelperLink
import au.iris.local.briefing.ActRenewalTemplate
import au.iris.local.briefing.CrossAppRoutineEngine
import au.iris.local.briefing.CrossAppRoutinePlan
import au.iris.local.briefing.DailyBriefing
import au.iris.local.games.CalmMemoryGames
import au.iris.local.games.CalmWordGames
import au.iris.local.games.FlashcardDeck
import au.iris.local.games.LetterMatch
import au.iris.local.games.SequenceTile
import au.iris.local.games.selectNextDueCards
import au.iris.local.media.VideoMomentBookmark
import au.iris.local.media.VideoMomentTrimmer
import au.iris.local.media.validateTrimRange
import au.iris.local.online.SandboxedUrlSkillResult
import au.iris.local.online.UrlSkillTemplate
import kotlinx.coroutines.delay
import java.util.UUID

private enum class ExtrasTab(val label: String) {
    BRIEFING("Briefing"),
    ROUTINES("Routines & ACT"),
    VIDEO_TRIM("Video Trim"),
    URL_SKILLS("URL Skills"),
    CALM_GAMES("Calm Games"),
}

private enum class CalmGameTab(val label: String) {
    WORD_5("5-Letter Word"),
    UNSCRAMBLE("Unscramble"),
    CARD_MATCH("Card Match"),
    SEQUENCE("Sequence Recall"),
    NUMBER_SPAN("Number Span"),
    FLASHCARDS("Flashcards"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BriefingAndExtrasSheet(
    briefing: DailyBriefing?,
    weatherLoading: Boolean,
    focusNote: String,
    isSpeaking: Boolean,
    routinePlan: CrossAppRoutinePlan?,
    urlSkillBusy: Boolean,
    urlSkillResult: SandboxedUrlSkillResult?,
    urlSkillError: String?,
    videoTrimBusy: Boolean,
    videoTrimStatus: String?,
    flashcardDecks: List<FlashcardDeck>,
    onRefreshBriefing: () -> Unit,
    onUpdateFocusNote: (String) -> Unit,
    onReadBriefingAloud: () -> Unit,
    onStopSpeaking: () -> Unit,
    onPlanRoutine: (String) -> Unit,
    onCreateActRenewalReminder: (ActRenewalTemplate) -> Unit,
    onTrimVideo: (Uri, Long, Long) -> Unit,
    onRunUrlSkill: (String, UrlSkillTemplate, String) -> Unit,
    onAddFlashcardDeck: (String) -> Unit,
    onAddFlashcard: (String, String, String) -> Unit,
    onReviewFlashcard: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf(ExtrasTab.BRIEFING) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Briefing, Routines & Calm Extras",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Close", maxLines = 1, softWrap = false)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExtrasTab.entries.forEach { tab ->
                    au.iris.local.ui.theme.IrisSquishyPillButton(
                        onClick = { selectedTab = tab },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        isPrimary = selectedTab == tab,
                    ) {
                        Text(tab.label)
                    }
                }
            }

            HorizontalDivider()

            when (selectedTab) {
                ExtrasTab.BRIEFING -> DailyBriefingSection(
                    briefing = briefing,
                    weatherLoading = weatherLoading,
                    focusNote = focusNote,
                    isSpeaking = isSpeaking,
                    onRefreshBriefing = onRefreshBriefing,
                    onUpdateFocusNote = onUpdateFocusNote,
                    onReadBriefingAloud = onReadBriefingAloud,
                    onStopSpeaking = onStopSpeaking,
                )

                ExtrasTab.ROUTINES -> RoutinesAndActSection(
                    routinePlan = routinePlan,
                    onPlanRoutine = onPlanRoutine,
                    onCreateActRenewalReminder = onCreateActRenewalReminder,
                )

                ExtrasTab.VIDEO_TRIM -> VideoMomentTrimSection(
                    busy = videoTrimBusy,
                    statusMessage = videoTrimStatus,
                    onTrimVideo = onTrimVideo,
                )

                ExtrasTab.URL_SKILLS -> SandboxedUrlSkillsSection(
                    busy = urlSkillBusy,
                    result = urlSkillResult,
                    error = urlSkillError,
                    onRunUrlSkill = onRunUrlSkill,
                )

                ExtrasTab.CALM_GAMES -> CalmGamesSection(
                    flashcardDecks = flashcardDecks,
                    onAddFlashcardDeck = onAddFlashcardDeck,
                    onAddFlashcard = onAddFlashcard,
                    onReviewFlashcard = onReviewFlashcard,
                )
            }
        }
    }
}

@Composable
private fun DailyBriefingSection(
    briefing: DailyBriefing?,
    weatherLoading: Boolean,
    focusNote: String,
    isSpeaking: Boolean,
    onRefreshBriefing: () -> Unit,
    onUpdateFocusNote: (String) -> Unit,
    onReadBriefingAloud: () -> Unit,
    onStopSpeaking: () -> Unit,
) {
    var focusDraft by remember(focusNote) { mutableStateOf(focusNote) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "A calm 4-part summary of Canberra weather, appointments, tasks & bills, and today's focus.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onRefreshBriefing,
                enabled = !weatherLoading,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (weatherLoading) "Refreshing..." else "Refresh Weather")
            }
            OutlinedButton(
                onClick = {
                    if (isSpeaking) onStopSpeaking() else onReadBriefingAloud()
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (isSpeaking) "Stop Reading" else "Read Aloud")
            }
        }

        if (weatherLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        OutlinedTextField(
            value = focusDraft,
            onValueChange = {
                focusDraft = it
                onUpdateFocusNote(it)
            },
            label = { Text("Today's Focus note (optional)") },
            placeholder = { Text("e.g. One gentle walk and a quiet cuppa") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        briefing?.sections?.forEach { section ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${section.number}. ${section.title}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    section.lines.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutinesAndActSection(
    routinePlan: CrossAppRoutinePlan?,
    onPlanRoutine: (String) -> Unit,
    onCreateActRenewalReminder: (ActRenewalTemplate) -> Unit,
) {
    val context = LocalContext.current
    var goalInput by remember { mutableStateOf("Find specialist email, check calendar clashes, add event, set reminder") }
    var reminderSavedNotice by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Cross-App Routine Planner",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Plans multi-step routines tagged with Autonomy Tiers (Tier A auto, Tier B confirm, Tier C always confirm). Respects Pause Iris.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "Find specialist email, check calendar clashes, add event, set reminder",
                "Prepare for appointment",
                "Weekly bill & shopping check",
            ).forEach { preset ->
                OutlinedButton(
                    onClick = {
                        goalInput = preset
                        onPlanRoutine(preset)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = when {
                            preset.contains("specialist") -> "Specialist & Calendar"
                            preset.contains("Prepare") -> "Appointment Prep"
                            else -> "Weekly Bills & Shop"
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = goalInput,
            onValueChange = { goalInput = it },
            label = { Text("Routine goal") },
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = { onPlanRoutine(goalInput) },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Plan Cross-App Routine")
        }

        routinePlan?.let { plan ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = plan.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    plan.steps.forEach { step ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${step.index}. ${step.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${step.appSource} · ${step.autonomyTier.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Text(
            text = "ACT Local Helpers",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        CrossAppRoutineEngine.actLocalHelpers().forEach { helper: ActHelperLink ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(helper.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            helper.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(helper.url))
                            runCatching { context.startActivity(intent) }.let { }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Open")
                    }
                }
            }
        }

        Text(
            text = "One-Tap ACT Concessions & Renewal Reminders",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        reminderSavedNotice?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        CrossAppRoutineEngine.actRenewalTemplates().forEach { template ->
            OutlinedButton(
                onClick = {
                    onCreateActRenewalReminder(template)
                    reminderSavedNotice = "Saved offline reminder: ${template.reminderMessage}"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Add Reminder: ${template.title} (${template.defaultDaysAhead} days)")
            }
        }
    }
}

@Composable
private fun VideoMomentTrimSection(
    busy: Boolean,
    statusMessage: String?,
    onTrimVideo: (Uri, Long, Long) -> Unit,
) {
    val context = LocalContext.current
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var startSecText by remember { mutableStateOf("0") }
    var endSecText by remember { mutableStateOf("10") }
    var bookmarkLabel by remember { mutableStateOf("") }
    var bookmarks by remember { mutableStateOf<List<VideoMomentBookmark>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            val dur = VideoMomentTrimmer.getVideoDurationMs(context, uri)
            durationMs = dur
            previewBitmap = VideoMomentTrimmer.extractVideoThumbnail(context, uri, 0L)
            startSecText = "0"
            endSecText = ((dur / 1000L).coerceAtLeast(1L)).toString()
        }
    }

    val startMs = ((startSecText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    val endMs = ((endSecText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    val validation = if (durationMs > 0L) validateTrimRange(startMs, endMs, durationMs) else null

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Video Moment Finder & Lossless Trimmer",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Bookmark moments and export a trimmed MP4 clip to Movies/Iris Studio/. Your original video is never modified.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { picker.launch("video/*") },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text(if (pickedUri == null) "Choose Video" else "Choose Another Video")
        }

        previewBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Video moment preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        if (pickedUri != null) {
            Text(
                text = "Video duration: ${durationMs / 1000.0} s",
                style = MaterialTheme.typography.bodyMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = startSecText,
                    onValueChange = { startSecText = it },
                    label = { Text("Start (sec)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = endSecText,
                    onValueChange = { endSecText = it },
                    label = { Text("End (sec)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = bookmarkLabel,
                    onValueChange = { bookmarkLabel = it },
                    label = { Text("Moment bookmark label") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        val label = bookmarkLabel.trim().ifBlank { "Moment at ${startSecText}s" }
                        bookmarks = bookmarks + VideoMomentBookmark(
                            id = UUID.randomUUID().toString(),
                            timestampMs = startMs.coerceAtLeast(0L),
                            label = label,
                        )
                        bookmarkLabel = ""
                        pickedUri?.let { u ->
                            previewBitmap = VideoMomentTrimmer.extractVideoThumbnail(context, u, startMs.coerceAtLeast(0L) * 1000L)
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Bookmark")
                }
            }

            bookmarks.forEach { bm ->
                OutlinedButton(
                    onClick = {
                        startSecText = (bm.timestampMs / 1000L).toString()
                        pickedUri?.let { u ->
                            previewBitmap = VideoMomentTrimmer.extractVideoThumbnail(context, u, bm.timestampMs * 1000L)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Jump to: ${bm.label} (${bm.timestampMs / 1000L}s)")
                }
            }

            validation?.let { v ->
                Text(
                    text = v.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (v.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val uri = pickedUri
                    if (uri != null && validation?.isValid == true) {
                        onTrimVideo(uri, validation.startMs, validation.endMs)
                    }
                },
                enabled = !busy && (validation?.isValid == true),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (busy) "Exporting Clip..." else "Export Lossless Clip to Movies/Iris Studio")
            }
        }

        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SandboxedUrlSkillsSection(
    busy: Boolean,
    result: SandboxedUrlSkillResult?,
    error: String?,
    onRunUrlSkill: (String, UrlSkillTemplate, String) -> Unit,
) {
    var urlInput by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(UrlSkillTemplate.KEY_POINTS_SUMMARY) }
    var customQuery by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Sandboxed URL Agent Skills",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Strictly read-only HTTPS fetch with prompt-injection sanitisation. No scripts or code are ever executed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("HTTPS URL") },
            placeholder = { Text("https://...") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            UrlSkillTemplate.entries.forEach { template ->
                au.iris.local.ui.theme.IrisSquishyPillButton(
                    onClick = { selectedTemplate = template },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    isPrimary = selectedTemplate == template,
                ) {
                    Text(template.label)
                }
            }
        }

        if (selectedTemplate == UrlSkillTemplate.CUSTOM_EXTRACT) {
            OutlinedTextField(
                value = customQuery,
                onValueChange = { customQuery = it },
                label = { Text("What would you like to extract?") },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Button(
            onClick = { onRunUrlSkill(urlInput, selectedTemplate, customQuery) },
            enabled = !busy && urlInput.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text(if (busy) "Fetching & Sanitising..." else "Run Read-Only Skill")
        }

        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        error?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        result?.let { res ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${res.template.label} · ${if (res.hadSuspiciousDirectives) "${res.strippedCount} directive(s) stripped" else "Clean"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = res.structuredPrompt.take(1500),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalmGamesSection(
    flashcardDecks: List<FlashcardDeck>,
    onAddFlashcardDeck: (String) -> Unit,
    onAddFlashcard: (String, String, String) -> Unit,
    onReviewFlashcard: (String, String, Boolean) -> Unit,
) {
    var selectedGame by remember { mutableStateOf(CalmGameTab.WORD_5) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "100% offline, gentle, no timers, and no streak pressure.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CalmGameTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedGame == tab,
                    onClick = { selectedGame = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        when (selectedGame) {
            CalmGameTab.WORD_5 -> CalmFiveLetterWordGame()
            CalmGameTab.UNSCRAMBLE -> CalmUnscrambleGame()
            CalmGameTab.CARD_MATCH -> CalmCardMatchGame()
            CalmGameTab.SEQUENCE -> CalmSequenceRecallGame()
            CalmGameTab.NUMBER_SPAN -> CalmNumberSpanGame()
            CalmGameTab.FLASHCARDS -> CalmFlashcardsGame(
                decks = flashcardDecks,
                onAddDeck = onAddFlashcardDeck,
                onAddCard = onAddFlashcard,
                onReviewCard = onReviewFlashcard,
            )
        }
    }
}

@Composable
private fun CalmFiveLetterWordGame() {
    var seed by remember { mutableIntStateOf(1) }
    val target = remember(seed) { CalmWordGames.pickFiveLetterWord(seed) }
    var guessInput by remember { mutableStateOf("") }
    var guesses by remember(seed) { mutableStateOf<List<Pair<String, List<LetterMatch>>>>(emptyList()) }
    val solved = guesses.any { it.first == target }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Calm 5-Letter Word", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            guesses.forEach { (word, matches) ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    word.forEachIndexed { idx, ch ->
                        val match = matches.getOrNull(idx) ?: LetterMatch.ABSENT
                        val bg = when (match) {
                            LetterMatch.EXACT -> Color(0xFF4F772D)
                            LetterMatch.PRESENT -> Color(0xFFD4A373)
                            LetterMatch.ABSENT -> MaterialTheme.colorScheme.surface
                        }
                        val fg = if (match == LetterMatch.ABSENT) MaterialTheme.colorScheme.onSurface else Color.White
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(ch.toString(), color = fg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (solved) {
                Text("Well done — the word was $target.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }

            OutlinedTextField(
                value = guessInput,
                onValueChange = { if (it.length <= 5) guessInput = it.uppercase() },
                label = { Text("Enter 5-letter word") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val clean = guessInput.trim().uppercase()
                        if (clean.length == 5) {
                            guesses = guesses + (clean to CalmWordGames.evaluateWordGuess(target, clean))
                            guessInput = ""
                        }
                    },
                    enabled = guessInput.trim().length == 5 && !solved,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Check Word")
                }
                OutlinedButton(
                    onClick = {
                        seed += 1
                        guessInput = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("New Word")
                }
            }
        }
    }
}

@Composable
private fun CalmUnscrambleGame() {
    var seed by remember { mutableIntStateOf(0) }
    val entry = remember(seed) { CalmWordGames.pickUnscrambleEntry(seed) }
    val scrambled = remember(entry, seed) { CalmWordGames.scrambleWord(entry.word, seed + 17) }
    var answerInput by remember { mutableStateOf("") }
    var showHint by remember(seed) { mutableStateOf(false) }
    var feedback by remember(seed) { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Gentle Word Unscramble", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = scrambled.toCharArray().joinToString("  "),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (showHint) {
                Text("Hint: ${entry.hint}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedTextField(
                value = answerInput,
                onValueChange = { answerInput = it.uppercase() },
                label = { Text("Your unscrambled word") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            feedback?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        feedback = if (answerInput.trim().equals(entry.word, ignoreCase = true)) {
                            "Lovely! The word is ${entry.word}."
                        } else {
                            "Not quite yet — take your time or tap Hint."
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Check")
                }
                OutlinedButton(
                    onClick = { showHint = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Hint")
                }
                OutlinedButton(
                    onClick = {
                        seed += 1
                        answerInput = ""
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Next")
                }
            }
        }
    }
}

@Composable
private fun CalmCardMatchGame() {
    var pairCount by remember { mutableIntStateOf(6) }
    var seed by remember { mutableIntStateOf(1) }
    var deck by remember(pairCount, seed) { mutableStateOf(CalmMemoryGames.createMemoryDeck(pairCount, seed)) }
    val solved = CalmMemoryGames.isBoardSolved(deck)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Calm Card Match", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = pairCount == 6,
                        onClick = { pairCount = 6 },
                        label = { Text("4×3") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    FilterChip(
                        selected = pairCount == 8,
                        onClick = { pairCount = 8 },
                        label = { Text("4×4") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            if (solved) {
                Text(
                    text = "All pairs matched! Nice and steady.",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            deck.chunked(4).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowCards.forEach { card ->
                        val showFront = card.isFaceUp || card.isMatched
                        OutlinedButton(
                            onClick = { deck = CalmMemoryGames.flipCard(deck, card.index) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp),
                        ) {
                            Text(
                                text = if (showFront) "${card.emoji}\n${card.label}" else "?",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { seed += 1 },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Shuffle New Board")
            }
        }
    }
}

@Composable
private fun CalmSequenceRecallGame() {
    var seed by remember { mutableIntStateOf(1) }
    var sequence by remember { mutableStateOf(listOf(SequenceTile.SAGE, SequenceTile.OCHRE, SequenceTile.SLATE)) }
    var userInput by remember { mutableStateOf<List<SequenceTile>>(emptyList()) }
    var activeHighlight by remember { mutableStateOf<SequenceTile?>(null) }
    var replayTrigger by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("Tap Replay Sequence to watch, then tap the tiles in order.") }

    LaunchedEffect(replayTrigger) {
        if (replayTrigger > 0) {
            userInput = emptyList()
            for (tile in sequence) {
                activeHighlight = tile
                delay(700L)
                activeHighlight = null
                delay(250L)
            }
            statusText = "Your turn — tap ${sequence.size} tiles at your own pace."
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Gentle Sequence Recall", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(statusText, style = MaterialTheme.typography.bodySmall)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SequenceTile.entries.forEach { tile ->
                    val highlighted = activeHighlight == tile
                    Button(
                        onClick = {
                            val nextInput = userInput + tile
                            userInput = nextInput
                            val check = CalmMemoryGames.checkSequenceInput(sequence, nextInput)
                            statusText = check.message
                            if (!check.isCorrectSoFar) {
                                userInput = emptyList()
                            } else if (check.isComplete) {
                                sequence = CalmMemoryGames.generateNextSequence(sequence, seed++)
                                userInput = emptyList()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (highlighted) Color.White else Color(tile.colorHex),
                            contentColor = if (highlighted) Color.Black else Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp),
                    ) {
                        Text(tile.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { replayTrigger += 1 },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Replay Sequence")
                }
                OutlinedButton(
                    onClick = {
                        seed += 1
                        sequence = listOf(SequenceTile.SAGE, SequenceTile.OCHRE, SequenceTile.SLATE)
                        userInput = emptyList()
                        statusText = "Reset to 3 gentle steps."
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun CalmNumberSpanGame() {
    var length by remember { mutableIntStateOf(4) }
    var seed by remember { mutableIntStateOf(1) }
    val target = remember(length, seed) { CalmMemoryGames.generateNumberSpan(length, seed) }
    var isHidden by remember(length, seed) { mutableStateOf(false) }
    var attempt by remember(length, seed) { mutableStateOf("") }
    var resultMessage by remember(length, seed) { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Calm Number Span ($length digits)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (!isHidden) {
                Text(
                    text = target.toCharArray().joinToString("  "),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = { isHidden = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Hide & Recall")
                }
            } else {
                OutlinedTextField(
                    value = attempt,
                    onValueChange = { attempt = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Enter the $length digits") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            resultMessage = if (CalmMemoryGames.checkNumberSpan(target, attempt)) {
                                "Spot on! ($target)"
                            } else {
                                "Close — the number was $target. No rush."
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Check")
                    }
                    OutlinedButton(
                        onClick = {
                            length = (length + 1).coerceAtMost(9)
                            seed += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Next Level")
                    }
                }
            }
            resultMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalmFlashcardsGame(
    decks: List<FlashcardDeck>,
    onAddDeck: (String) -> Unit,
    onAddCard: (String, String, String) -> Unit,
    onReviewCard: (String, String, Boolean) -> Unit,
) {
    var selectedDeckId by remember(decks) {
        mutableStateOf(decks.firstOrNull()?.id.orEmpty())
    }
    val activeDeck = decks.firstOrNull { it.id == selectedDeckId } ?: decks.firstOrNull()
    val orderedCards = remember(activeDeck) {
        activeDeck?.let { selectNextDueCards(it.cards) }.orEmpty()
    }
    val currentCard = orderedCards.firstOrNull()
    var isFlipped by remember(currentCard?.id) { mutableStateOf(false) }
    var newDeckTitle by remember { mutableStateOf("") }
    var newFront by remember { mutableStateOf("") }
    var newBack by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            decks.forEach { deck ->
                FilterChip(
                    selected = deck.id == activeDeck?.id,
                    onClick = {
                        selectedDeckId = deck.id
                        isFlipped = false
                    },
                    label = { Text("${deck.title} (${deck.cards.size})") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        if (activeDeck != null && currentCard != null) {
            Card(
                onClick = { isFlipped = !isFlipped },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 140.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (isFlipped) {
                            "Answer · Box ${currentCard.boxLevel} of 5"
                        } else {
                            "Prompt · Box ${currentCard.boxLevel} of 5 (Tap to Flip)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (isFlipped) currentCard.back else currentCard.front,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onReviewCard(activeDeck.id, currentCard.id, false)
                        isFlipped = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Still Learning")
                }
                Button(
                    onClick = {
                        onReviewCard(activeDeck.id, currentCard.id, true)
                        isFlipped = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Got It")
                }
            }
        } else {
            Text(
                text = "This deck has no cards yet. Add one below at your own pace.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (activeDeck != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Add Card to ${activeDeck.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = newFront,
                        onValueChange = { newFront = it },
                        label = { Text("Front (question or cue)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newBack,
                        onValueChange = { newBack = it },
                        label = { Text("Back (calm answer)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (newFront.isNotBlank() && newBack.isNotBlank()) {
                                onAddCard(activeDeck.id, newFront, newBack)
                                newFront = ""
                                newBack = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Add Card")
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Add Deck",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = newDeckTitle,
                    onValueChange = { newDeckTitle = it },
                    label = { Text("Deck title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        if (newDeckTitle.isNotBlank()) {
                            onAddDeck(newDeckTitle)
                            newDeckTitle = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Add Deck")
                }
            }
        }
    }
}
