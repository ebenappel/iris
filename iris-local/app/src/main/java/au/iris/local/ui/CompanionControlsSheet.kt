package au.iris.local.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Phone
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.ButtonDefaults
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import au.iris.local.companion.ActivityLogEntry
import au.iris.local.companion.AutonomyActionKeys
import au.iris.local.companion.CompanionSupportCatalog
import au.iris.local.companion.MoodCheckIn
import au.iris.local.companion.SupportServiceEntry
import au.iris.local.companion.VoiceMacro
import au.iris.local.companion.VoiceMacroEngine
import au.iris.local.security.UserPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompanionControlsSheet(
    prefs: UserPreferences,
    activityLog: List<ActivityLogEntry>,
    moodCheckIns: List<MoodCheckIn>,
    onDismiss: () -> Unit,
    onSetIrisPaused: (Boolean) -> Unit,
    onSetWatchQuickActionsEnabled: (Boolean) -> Unit,
    onToggleAlwaysAllow: (String, Boolean) -> Unit,
    onUpdateQuietHours: (Int, Int) -> Unit,
    onUpdateDailySuggestionCap: (Int) -> Unit,
    onRunVoiceMacro: (VoiceMacro) -> Unit,
    onRecordMoodCheckIn: (String, String) -> Unit,
    onClearActivityLog: () -> Unit,
    onOpenNotOkaySupport: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var moodNote by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Companion & Controls",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "All automations run locally on your device. You stay in charge of every action.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 1-tap "I'm not okay" support button
            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onOpenNotOkaySupport()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Support",
                )
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("I'm not okay — open calm Australian support")
            }

            // Master Kill Switch
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (prefs.irisPaused) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pause Iris",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (prefs.irisPaused) {
                                    "Iris automations paused. Macros and device actions are held until you resume."
                                } else {
                                    "Master kill switch — pause all device actions and voice macros immediately."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        au.iris.local.ui.theme.IrisSquishySwitch(
                            checked = prefs.irisPaused,
                            onCheckedChange = { paused -> onSetIrisPaused(paused) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        )
                    }
                }
            }

            // Galaxy Watch Ultra Quick Actions
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Galaxy Watch Quick Actions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Show a calm wrist card on your Galaxy Watch Ultra with 1-tap Bedtime Mode, Pause / Resume Iris, and Read Daily Briefing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    au.iris.local.ui.theme.IrisSquishySwitch(
                        checked = prefs.watchQuickActionsEnabled,
                        onCheckedChange = { enabled -> onSetWatchQuickActionsEnabled(enabled) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    )
                }
            }

            HorizontalDivider()

            // Voice Macros
            Text(
                text = "Voice Macros (Offline Routines)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            VoiceMacroEngine.builtInMacros.forEach { macro ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = macro.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = macro.previewSummary(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onRunVoiceMacro(macro)
                                    onDismiss()
                                },
                                enabled = !prefs.irisPaused,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Run routine")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Always Allow toggles for Tier B
            Text(
                text = "Tier B Always Allow",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Tier A (Torch, Volume, Brightness) runs immediately. Tier C (Phone Dialler) always asks first.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AutonomyActionKeys.tierBToggleOptions.forEach { (key, label) ->
                val enabled = key in prefs.alwaysAllowActionKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    au.iris.local.ui.theme.IrisSquishySwitch(
                        checked = enabled,
                        onCheckedChange = { checked -> onToggleAlwaysAllow(key, checked) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    )
                }
            }

            HorizontalDivider()

            // Quiet Hours & Daily Suggestion Cap
            Text(
                text = "Quiet Hours & Suggestions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Quiet hours: ${formatHour24(prefs.quietHoursStartHour)} – ${formatHour24(prefs.quietHoursEndHour)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val nextStart = (prefs.quietHoursStartHour + 23) % 24
                            onUpdateQuietHours(nextStart, prefs.quietHoursEndHour)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Start -1h")
                    }
                    OutlinedButton(
                        onClick = {
                            val nextStart = (prefs.quietHoursStartHour + 1) % 24
                            onUpdateQuietHours(nextStart, prefs.quietHoursEndHour)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Start +1h")
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Daily suggestion cap: ${prefs.dailySuggestionCap}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onUpdateDailySuggestionCap((prefs.dailySuggestionCap - 1).coerceAtLeast(0))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("-")
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateDailySuggestionCap((prefs.dailySuggestionCap + 1).coerceAtMost(10))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("+")
                    }
                }
            }

            HorizontalDivider()

            // Mood Check-In
            Text(
                text = "Gentle Mood Check-In",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompanionSupportCatalog.moodPresets.forEach { preset ->
                    if (selectedMood == preset) {
                        Button(
                            onClick = { selectedMood = preset },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(preset)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { selectedMood = preset },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(preset)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = moodNote,
                onValueChange = { moodNote = it },
                label = { Text("Optional note (stored offline only)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(
                onClick = {
                    val level = selectedMood ?: return@Button
                    onRecordMoodCheckIn(level, moodNote)
                    moodNote = ""
                    selectedMood = null
                },
                enabled = selectedMood != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Save check-in")
            }
            if (moodCheckIns.isNotEmpty()) {
                moodCheckIns.take(3).forEach { entry ->
                    Text(
                        text = "• ${formatShortTime(entry.timestampMillis)} — ${entry.levelLabel}${if (entry.note.isNotBlank()) ": ${entry.note}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()

            // Activity Log ("What did you just do?")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Activity Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (activityLog.isNotEmpty()) {
                    TextButton(
                        onClick = onClearActivityLog,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Clear log")
                    }
                }
            }
            if (activityLog.isEmpty()) {
                Text(
                    text = "No actions logged yet. Ask \"What did you just do?\" anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                activityLog.take(12).forEach { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${entry.actionTitle} · ${entry.status}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = entry.plainDetail,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "${formatShortTime(entry.timestampMillis)} · ${entry.tierLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotOkaySupportSheet(
    onDismiss: () -> Unit,
    onOpenGroundingGuide: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "You're not alone — calm support",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Iris is not a clinical service. Take one slow breath. If you want to talk to someone, tapping a button below opens your phone dialler with the number pre-filled.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Gentle grounding (offline)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CompanionSupportCatalog.gentleGroundingSteps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenGroundingGuide()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Open 5-4-3-2-1 Grounding Guide")
                    }
                }
            }

            Text(
                text = "24/7 Australian Support Services",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            CompanionSupportCatalog.services.forEach { service ->
                NotOkayServiceCard(
                    service = service,
                    onDial = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${service.dialNumber}")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }.let { }
                    },
                    onSms = service.smsNumber?.let { sms ->
                        {
                            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$sms")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(smsIntent) }.let { }
                        }
                    },
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun NotOkayServiceCard(
    service: SupportServiceEntry,
    onDial: () -> Unit,
    onSms: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = service.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${service.numberDisplay} · ${service.availability}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = service.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (au.iris.local.ui.theme.isKitLookActive()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onDial,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Dial ${service.name}",
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Call ${service.numberDisplay}", maxLines = 1, softWrap = false)
                    }
                    if (onSms != null) {
                        OutlinedButton(
                            onClick = onSms,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Text Lifeline", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onDial,
                        modifier = Modifier
                            .weight(if (onSms != null) 1.5f else 1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Dial ${service.name}",
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Call ${service.numberDisplay}")
                    }
                    if (onSms != null) {
                        OutlinedButton(
                            onClick = onSms,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Text Lifeline")
                        }
                    }
                }
            }
        }
    }
}

private fun formatHour24(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    return String.format(Locale.getDefault(), "%02d:00", h)
}

private fun formatShortTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Just now"
    val formatter = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.getDefault())
    return Instant.ofEpochMilli(timestampMillis)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}
