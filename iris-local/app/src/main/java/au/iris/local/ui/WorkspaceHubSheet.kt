package au.iris.local.ui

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
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.ButtonDefaults
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.bridge.AppointmentPrepCard
import au.iris.local.bridge.BillAndReceiptExtractor
import au.iris.local.bridge.CalendarClashReport
import au.iris.local.bridge.CalendarEventItem
import au.iris.local.bridge.EmailDraftPreview
import au.iris.local.bridge.ExtractedBillOrReceipt
import au.iris.local.bridge.GmailSummaryItem
import au.iris.local.bridge.GoogleTaskItem
import au.iris.local.bridge.ScamCheckEngine
import au.iris.local.bridge.ScamCheckResult
import au.iris.local.bridge.ScamRiskLevel
import au.iris.local.memory.RankedMemoryResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkspaceHubSheet(
    bridgeConfigured: Boolean,
    isSyncing: Boolean,
    syncStatusMessage: String?,
    queuedActionCount: Int,
    events: List<CalendarEventItem>,
    tasks: List<GoogleTaskItem>,
    appointmentPrep: AppointmentPrepCard?,
    clashReport: CalendarClashReport?,
    gmailSummaries: List<GmailSummaryItem>,
    pendingEmailDraft: EmailDraftPreview?,
    extractedBills: List<ExtractedBillOrReceipt>,
    memoryQuery: String,
    memoryResults: List<RankedMemoryResult>,
    nightlyBackupEnabled: Boolean,
    lastNightlyBackupMs: Long,
    onDismiss: () -> Unit,
    onSyncWorkspaceNow: () -> Unit,
    onCheckCalendarClash: (String, Long, Long) -> Unit,
    onSearchGmail: (String) -> Unit,
    onCreateEmailDraft: (String, String, String) -> Unit,
    onConfirmSendDraft: (String) -> Unit,
    onDiscardEmailDraft: () -> Unit,
    onSearchMemory: (String) -> Unit,
    onToggleNightlyBackup: (Boolean) -> Unit,
    onRunNightlyBackupNow: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    var gmailQuery by remember { mutableStateOf("in:inbox") }
    var draftTo by remember { mutableStateOf("") }
    var draftSubject by remember { mutableStateOf("") }
    var draftBody by remember { mutableStateOf("") }

    var scamInput by remember { mutableStateOf("") }
    var scamResult by remember { mutableStateOf<ScamCheckResult?>(null) }

    var receiptInput by remember { mutableStateOf("") }
    var localExtractedReceipt by remember { mutableStateOf<ExtractedBillOrReceipt?>(null) }

    var clashEventTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Workspace & Memory Hub",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Calmly manage appointments, emails, bills, scam checks, and your encrypted local memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 1. Offline Queue & Sync Status Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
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
                            text = if (bridgeConfigured) "Wattle Bridge Ready" else "Offline Mode (Local Only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (queuedActionCount > 0) {
                            Text(
                                text = "$queuedActionCount queued",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (!syncStatusMessage.isNullOrBlank()) {
                        Text(
                            text = syncStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onSyncWorkspaceNow() },
                            enabled = !isSyncing,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(if (isSyncing) "Syncing..." else "Sync Calendar & Tasks")
                        }
                    }
                }
            }

            // 2. Unified Memory Search + Nightly Backup
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Encrypted Local Memory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = memoryQuery,
                        onValueChange = { q -> onSearchMemory(q) },
                        label = { Text("Search chats, notes, bills, documents") },
                        placeholder = { Text("e.g. Where's my Medicare letter?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (memoryResults.isNotEmpty()) {
                        memoryResults.take(5).forEach { hit ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "${hit.record.source.label}: ${hit.record.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = hit.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else if (memoryQuery.isNotBlank()) {
                        Text(
                            text = "No matching local memory entries found yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nightly Encrypted Backup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (lastNightlyBackupMs > 0L) {
                                    "Last snapshot: ${formatLocalDateTime(lastNightlyBackupMs)}"
                                } else {
                                    "Keeps last 7 daily .irisvault snapshots locally"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        au.iris.local.ui.theme.IrisSquishySwitch(
                            checked = nightlyBackupEnabled,
                            onCheckedChange = { enabled -> onToggleNightlyBackup(enabled) },
                        )
                    }
                    ReliabilityChecksCard()
                    OutlinedButton(
                        onClick = { onRunNightlyBackupNow() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Save Encrypted Snapshot Now")
                    }
                }
            }

            // 3. Upcoming Appointments, Prep Card & Clash Check
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Appointments & Clash Check",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (appointmentPrep != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Next Appointment Prep",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = appointmentPrep.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = "Suggested leave time: ${formatLocalDateTime(appointmentPrep.suggestedLeaveTimeMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                appointmentPrep.relatedNotes.forEach { note ->
                                    Text(
                                        text = "Note: ${note.text}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    if (events.isEmpty()) {
                        Text(
                            text = "No upcoming cached events. Tap Sync Calendar & Tasks when online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        events.take(4).forEach { ev ->
                            Text(
                                text = "• ${ev.title} (${ev.startIso.take(16).replace('T', ' ')})",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    if (tasks.isNotEmpty()) {
                        Text(
                            text = "Tasks (${tasks.size}): ${tasks.take(3).joinToString(", ") { it.title }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedTextField(
                        value = clashEventTitle,
                        onValueChange = { value -> clashEventTitle = value },
                        label = { Text("Check a 1-hour slot in 2 hours") },
                        placeholder = { Text("e.g. Dentist appointment") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = {
                            val nowMs = System.currentTimeMillis()
                            val startMs = nowMs + 2 * 60 * 60_000L
                            val endMs = startMs + 60 * 60_000L
                            onCheckCalendarClash(clashEventTitle.ifBlank { "Proposed event" }, startMs, endMs)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Check Clashes (30 min buffer)")
                    }
                    if (clashReport != null) {
                        Text(
                            text = clashReport.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (clashReport.hasOverlap) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // 4. Gmail Summaries & Tier C 2-Step Draft Composer
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Gmail Summaries & 2-Step Drafts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = gmailQuery,
                            onValueChange = { q -> gmailQuery = q },
                            label = { Text("Gmail search") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = { onSearchGmail(gmailQuery) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Fetch")
                        }
                    }
                    gmailSummaries.take(3).forEach { msg ->
                        Text(
                            text = "• ${msg.subject} — ${msg.from}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    OutlinedTextField(
                        value = draftTo,
                        onValueChange = { v -> draftTo = v },
                        label = { Text("To") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = draftSubject,
                        onValueChange = { v -> draftSubject = v },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = draftBody,
                        onValueChange = { v -> draftBody = v },
                        label = { Text("Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onCreateEmailDraft(draftTo, draftSubject, draftBody) },
                        enabled = draftSubject.isNotBlank() || draftBody.isNotBlank(),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Create Draft Preview (Step 1)")
                    }

                    if (pendingEmailDraft != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Draft Ready to Review",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "To: ${pendingEmailDraft.to}\nSubject: ${pendingEmailDraft.subject}\n${pendingEmailDraft.preview}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onConfirmSendDraft(pendingEmailDraft.draftId) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Confirm & Send (Step 2)")
                                    }
                                    OutlinedButton(
                                        onClick = { onDiscardEmailDraft() },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Keep as Draft")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Bills & Woolworths Tracker
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Bills & Woolworths Tracker",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (extractedBills.isEmpty()) {
                        Text(
                            text = "No bills detected from recent email summaries yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        extractedBills.take(4).forEach { bill ->
                            val details = listOfNotNull(bill.totalAud, bill.dueDate?.let { "Due $it" }).joinToString(" • ")
                            Text(
                                text = "• ${bill.merchant}: ${details.ifBlank { bill.category }}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = receiptInput,
                        onValueChange = { v -> receiptInput = v },
                        label = { Text("Paste receipt or bill text") },
                        placeholder = { Text("e.g. Woolworths Total $84.50") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = { localExtractedReceipt = BillAndReceiptExtractor.extract(receiptInput) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Extract Bill Details")
                    }
                    localExtractedReceipt?.let { parsed ->
                        Text(
                            text = "Detected: ${parsed.merchant} • ${parsed.totalAud ?: "No AUD total"} • ${parsed.dueDate ?: "No due date"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // 6. Scam Check
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Scam Check",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = scamInput,
                        onValueChange = { v -> scamInput = v },
                        label = { Text("Paste SMS or email to check") },
                        placeholder = { Text("e.g. AusPost urgent redelivery link...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { scamResult = ScamCheckEngine.analyse(scamInput) },
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Check for Scam Signs")
                    }
                    scamResult?.let { res ->
                        val riskColor = when (res.riskLevel) {
                            ScamRiskLevel.HIGH -> MaterialTheme.colorScheme.error
                            ScamRiskLevel.CAUTION -> MaterialTheme.colorScheme.tertiary
                            ScamRiskLevel.LOW -> MaterialTheme.colorScheme.primary
                        }
                        Text(
                            text = "${res.riskLevel.label} (${res.score}/100)",
                            style = MaterialTheme.typography.titleSmall,
                            color = riskColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                        res.reasons.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = res.advice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { onDismiss() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Close")
                }
            }
        }
    }
}

private fun formatLocalDateTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Not scheduled"
    return runCatching {
        DateTimeFormatter.ofPattern("dd MMM, h:mm a", Locale.forLanguageTag("en-AU"))
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(epochMs))
    }.getOrDefault("Unknown")
}
