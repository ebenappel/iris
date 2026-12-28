package au.iris.local.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.BuildInfo
import au.iris.local.companion.CompanionCard
import au.iris.local.companion.CompanionState
import au.iris.local.companion.ShowMeHowStep
import au.iris.local.companion.guide.GuideTargetId
import au.iris.local.companion.guide.registerGuideTarget
import au.iris.local.life.AppointmentDraft
import au.iris.local.life.DailyCareEngine
import au.iris.local.life.DailyRoutineItem
import au.iris.local.life.GentleCatchUpDigest
import au.iris.local.life.RoutineKind
import au.iris.local.system.ReleaseUpdateInfo
import au.iris.local.system.UpdateChecker
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeComfortSettings
import au.iris.local.ui.theme.IrisSquishyPillButton
import au.iris.local.ui.theme.IrisButtonRole
import au.iris.local.ui.theme.isKitLookActive

enum class PrimaryTodayActionKind {
    APPOINTMENT,
    ROUTINE,
    BILL,
    BRIEFING,
}

data class PrimaryTodayAction(
    val kind: PrimaryTodayActionKind,
    val title: String,
    val subtitle: String,
    val ctaLabel: String,
)

fun selectPrimaryTodayAction(
    upcomingAppointments: List<String>,
    dueRoutines: List<DailyRoutineItem>,
    pendingBills: List<String>,
    dailyBriefingSummary: String?,
): PrimaryTodayAction {
    val firstAppointment = upcomingAppointments.firstOrNull { it.isNotBlank() }
    if (firstAppointment != null) {
        return PrimaryTodayAction(
            kind = PrimaryTodayActionKind.APPOINTMENT,
            title = firstAppointment,
            subtitle = "Upcoming appointment",
            ctaLabel = "View in Talk",
        )
    }
    val firstRoutine = dueRoutines.firstOrNull { !it.completedToday }
    if (firstRoutine != null) {
        return PrimaryTodayAction(
            kind = PrimaryTodayActionKind.ROUTINE,
            title = firstRoutine.title,
            subtitle = "${firstRoutine.kind.label} · ${firstRoutine.timeLabel}",
            ctaLabel = "Mark Done",
        )
    }
    val firstBill = pendingBills.firstOrNull { it.isNotBlank() }
    if (firstBill != null) {
        return PrimaryTodayAction(
            kind = PrimaryTodayActionKind.BILL,
            title = firstBill,
            subtitle = "Pending bill or receipt",
            ctaLabel = "Review",
        )
    }
    val briefingText = dailyBriefingSummary?.takeIf { it.isNotBlank() }
        ?: "Everything is calm. Tap below to talk or plan one small step."
    return PrimaryTodayAction(
        kind = PrimaryTodayActionKind.BRIEFING,
        title = "Today's Calm Briefing",
        subtitle = briefingText,
        ctaLabel = "Open Talk",
    )
}

enum class HelpScreenId(val title: String, val bullets: List<String>) {
    TODAY(
        title = "Today Home",
        bullets = listOf(
            "Shows one calm next action at a time so you are never overwhelmed.",
            "Use Photo-to-Reminder to snap an appointment card and save it after you confirm.",
            "Tap the big Mic button at the bottom anytime to speak to Iris offline.",
        ),
    ),
    CHAT(
        title = "Talk & Chat",
        bullets = listOf(
            "All on-device chats stay private on your phone with zero cloud cost.",
            "Use the attachment icons to ask about a photo or document, or tap Read Aloud.",
            "Any action that sends messages or changes settings asks for your confirmation first.",
        ),
    ),
    STUDIO(
        title = "Iris Studio",
        bullets = listOf(
            "Edit photos privately on-device: enhance, crop, blur sensitive details, or make cards.",
            "Iris automatically frees Gemma RAM before opening heavy photo tools.",
            "Every edit keeps an Undo history so you can step back anytime.",
        ),
    ),
    LIFE_HUB(
        title = "Life Hub",
        bullets = listOf(
            "Keep shopping lists, meal plans, saved places, and About Me details in one place.",
            "Everything is stored locally and included in encrypted .irisvault backups.",
            "Nothing is shared online unless you tap an explicit action.",
        ),
    ),
    SETTINGS(
        title = "Settings & Safety",
        bullets = listOf(
            "Run App Health checks, manage your encrypted .irisvault backups, and review Safe Mode.",
            "Re-open Guided First-Run Setup anytime if you want to adjust calm defaults.",
            "Check for optional GitHub releases or track updates with free Obtainium.",
        ),
    ),
}

@Composable
fun HelpMeButton(
    screenId: HelpScreenId,
    modifier: Modifier = Modifier,
    onHelpOpened: () -> Unit = {},
    canResumeWalkthrough: Boolean = false,
    onStartWalkthrough: (() -> Unit)? = null,
    onResumeWalkthrough: (() -> Unit)? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    IrisSquishyPillButton(
        onClick = {
            onHelpOpened()
            showDialog = true
        },
        buttonRole = IrisButtonRole.CHIP,
        modifier = modifier,
    ) {
        Icon(
            imageVector = Icons.Default.HelpOutline,
            contentDescription = "Help me with this",
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(4.dp))
        Text("Help", maxLines = 1)
    }

    if (showDialog) {
        ScreenHelpDialog(
            screenId = screenId,
            onDismiss = { showDialog = false },
            canResumeWalkthrough = canResumeWalkthrough,
            onStartWalkthrough = onStartWalkthrough?.let { start ->
                {
                    showDialog = false
                    start()
                }
            },
            onResumeWalkthrough = onResumeWalkthrough?.let { resume ->
                {
                    showDialog = false
                    resume()
                }
            },
        )
    }
}

@Composable
fun ScreenHelpDialog(
    screenId: HelpScreenId,
    onDismiss: () -> Unit,
    canResumeWalkthrough: Boolean = false,
    onStartWalkthrough: (() -> Unit)? = null,
    onResumeWalkthrough: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Help: ${screenId.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                screenId.bullets.forEachIndexed { idx, bullet ->
                    Text(
                        text = "${idx + 1}. $bullet",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (canResumeWalkthrough && onResumeWalkthrough != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onResumeWalkthrough,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Resume Guided Walkthrough")
                    }
                }
                if (onStartWalkthrough != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = onStartWalkthrough,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(if (canResumeWalkthrough) "Restart Guided Walkthrough" else "Start Guided Walkthrough")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Got it")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayHomeView(
    preferredName: String,
    isOnline: Boolean,
    isIrisPaused: Boolean,
    lowEnergyMode: Boolean,
    primaryAction: PrimaryTodayAction,
    catchUpDigest: GentleCatchUpDigest?,
    showWhatsNew: Boolean,
    whatsNewVersion: String,
    availableUpdate: ReleaseUpdateInfo?,
    routines: List<DailyRoutineItem>,
    pendingAppointmentDraft: AppointmentDraft?,
    isListeningMic: Boolean,
    themeComfortSettings: IrisThemeComfortSettings,
    effectiveAnimationLevel: AnimationLevel,
    companionState: CompanionState,
    isSpeaking: Boolean,
    showMeHowStep: ShowMeHowStep?,
    onOpenThemeStudio: () -> Unit,
    onToggleSilenceCompanion: () -> Unit,
    onHideCompanion: () -> Unit,
    onAdvanceShowMeHow: () -> Unit,
    onDismissShowMeHow: () -> Unit,
    onPrimaryActionTap: (PrimaryTodayAction) -> Unit,
    onTogglePauseIris: () -> Unit,
    onToggleLowEnergy: () -> Unit,
    onDismissCatchUp: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onOpenPhotoToReminderCamera: () -> Unit,
    onOpenPhotoToReminderGallery: () -> Unit,
    onConfirmAppointmentDraft: (AppointmentDraft) -> Unit,
    onDismissAppointmentDraft: () -> Unit,
    onAddRoutine: (String, String, RoutineKind) -> Unit,
    onMarkRoutineDone: (String) -> Unit,
    onSnoozeRoutine: (String, Int) -> Unit,
    onToggleMic: () -> Unit,
    onOpenTalk: () -> Unit,
    canResumeWalkthrough: Boolean = false,
    onHelpOpened: () -> Unit = {},
    onStartWalkthrough: () -> Unit = {},
    onResumeWalkthrough: () -> Unit = {},
) {
    val context = LocalContext.current
    val themeSpec = IrisThemeCatalog.specFor(
        id = themeComfortSettings.activeTheme,
        littleVikingAuroraNight = themeComfortSettings.littleVikingAuroraNight,
    )
    var newRoutineTitle by remember { mutableStateOf("") }
    var newRoutineTime by remember { mutableStateOf("09:00 AM") }
    var newRoutineKind by remember { mutableStateOf(RoutineKind.MEDICATION) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IrisHeaderSceneryBanner(themeSpec = themeSpec) {
                Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (preferredName.isNotBlank()) "Today for $preferredName" else "Today",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = androidx.compose.ui.graphics.Color(themeSpec.onSurface),
                        )
                    }
                    IrisSquishyPillButton(
                        onClick = onOpenThemeStudio,
                        buttonRole = IrisButtonRole.CHIP,
                        modifier = Modifier.registerGuideTarget(GuideTargetId.THEMES),
                    ) {
                        Text("Themes", maxLines = 1)
                    }
                    HelpMeButton(
                        screenId = HelpScreenId.TODAY,
                        modifier = Modifier.registerGuideTarget(GuideTargetId.HELP),
                        onHelpOpened = onHelpOpened,
                        canResumeWalkthrough = canResumeWalkthrough,
                        onStartWalkthrough = onStartWalkthrough,
                        onResumeWalkthrough = onResumeWalkthrough,
                    )
                }
                Text(
                    text = BuildInfo.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.ui.graphics.Color(themeSpec.onSurface),
                    modifier = Modifier.padding(top = 4.dp),
                )
                }
            }

            // Compact status row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IrisSquishyPillButton(
                    onClick = {},
                    buttonRole = IrisButtonRole.CHIP,
                ) {
                    Text(if (isOnline) "Online ready" else "Offline only", maxLines = 1)
                }
                IrisSquishyPillButton(
                    onClick = onTogglePauseIris,
                    buttonRole = IrisButtonRole.CHIP,
                ) {
                    Text(if (isIrisPaused) "Iris: Paused" else "Pause Iris", maxLines = 1)
                }
                IrisSquishyPillButton(
                    onClick = onToggleLowEnergy,
                    buttonRole = IrisButtonRole.CHIP,
                ) {
                    Text(if (lowEnergyMode) "Low-Energy: On" else "Low-Energy", maxLines = 1)
                }
            }

            if (themeComfortSettings.companionVisible) {
                CompanionCard(
                    themeId = themeComfortSettings.activeTheme,
                    companionState = companionState,
                    effectiveAnimationLevel = effectiveAnimationLevel,
                    isSpeaking = isSpeaking,
                    cartoonIntensity = themeComfortSettings.cartoonIntensity,
                    companionSilenced = themeComfortSettings.companionSilenced,
                    showMeHowStep = showMeHowStep,
                    onAdvanceShowMeHow = onAdvanceShowMeHow,
                    onDismissShowMeHow = onDismissShowMeHow,
                    onHideCompanion = onHideCompanion,
                    onToggleSilenceCompanion = onToggleSilenceCompanion,
                    onOpenThemeStudio = onOpenThemeStudio,
                    companion3dConfig = themeComfortSettings.companion3dConfig,
                    isLowEnergyMode = lowEnergyMode,
                    companionVisible = themeComfortSettings.companionVisible,
                    showAvatar = false,
                )
            }

            // ONE big next-action card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "NEXT CALM STEP",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = primaryAction.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = primaryAction.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    IrisSquishyPillButton(
                        onClick = { onPrimaryActionTap(primaryAction) },
                        isPrimary = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(primaryAction.ctaLabel)
                    }
                }
            }

            // Gentle Catch-Up card
            if (catchUpDigest != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = catchUpDigest.headline,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(catchUpDigest.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = catchUpDigest.gentleNextStep,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        TextButton(
                            onClick = onDismissCatchUp,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            // What's New card
            if (showWhatsNew) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "What's new in $whatsNewVersion",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        UpdateChecker.whatsNewBulletsFor(whatsNewVersion).forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(
                            onClick = onDismissWhatsNew,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            // Optional New Version + Obtainium card
            if (availableUpdate != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "New version available: ${availableUpdate.releaseName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Updates are always optional. You can download the APK from GitHub or track releases automatically with free, open-source Obtainium.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisSquishyPillButton(
                                onClick = {
                                    UpdateChecker.openUrl(
                                        context,
                                        availableUpdate.apkDownloadUrl ?: availableUpdate.htmlUrl,
                                    )
                                },
                                isPrimary = true,
                            ) {
                                Text("Download APK")
                            }
                            IrisSquishyPillButton(
                                onClick = { UpdateChecker.openUrl(context, UpdateChecker.REPO_URL) },
                            ) {
                                Text("Track with Obtainium")
                            }
                        }
                    }
                }
            }

            // Photo-to-Reminder card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .registerGuideTarget(GuideTargetId.REMINDERS),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Photo-to-Reminder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Snap or pick an appointment card or letter. Iris frees Gemma RAM first, extracts the date and clinic, and asks you to confirm before saving.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (isKitLookActive()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisSquishyPillButton(
                                onClick = onOpenPhotoToReminderCamera,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "Take Photo",
                                    maxLines = 2,
                                )
                            }
                            IrisSquishyPillButton(
                                onClick = onOpenPhotoToReminderGallery,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "Gallery",
                                    maxLines = 2,
                                )
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisSquishyPillButton(
                                onClick = onOpenPhotoToReminderCamera,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Take Photo")
                            }
                            IrisSquishyPillButton(
                                onClick = onOpenPhotoToReminderGallery,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Gallery")
                            }
                        }
                    }
                    if (pendingAppointmentDraft != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Confirm appointment & reminder",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${pendingAppointmentDraft.title} · ${pendingAppointmentDraft.dateText} at ${pendingAppointmentDraft.timeText}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IrisSquishyPillButton(
                                        onClick = { onConfirmAppointmentDraft(pendingAppointmentDraft) },
                                        isPrimary = true,
                                    ) {
                                        Text("Save Event & Reminder")
                                    }
                                    TextButton(
                                        onClick = onDismissAppointmentDraft,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Guilt-free Medication & Appointment Routine
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Guilt-Free Daily Routines",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = DailyCareEngine.NON_CLINICAL_NOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    routines.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${item.title} (${item.timeLabel})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (!item.completedToday) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IrisSquishyPillButton(
                                            onClick = { onMarkRoutineDone(item.id) },
                                            isPrimary = true,
                                        ) {
                                            Text("Done")
                                        }
                                        IrisSquishyPillButton(
                                            onClick = { onSnoozeRoutine(item.id, 10) },
                                        ) {
                                            Text("10m")
                                        }
                                        IrisSquishyPillButton(
                                            onClick = { onSnoozeRoutine(item.id, 30) },
                                        ) {
                                            Text("30m")
                                        }
                                        IrisSquishyPillButton(
                                            onClick = { onSnoozeRoutine(item.id, 60) },
                                        ) {
                                            Text("1h")
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Checked off for today — nice work!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Primary Mic Bar with clear spring squish
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            color = androidx.compose.ui.graphics.Color.Transparent,
        ) {
            IrisSquishyPillButton(
                onClick = onToggleMic,
                isPrimary = true,
                minHeight = 56.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isListeningMic) "Stop Listening" else "Tap to Speak to Iris",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
