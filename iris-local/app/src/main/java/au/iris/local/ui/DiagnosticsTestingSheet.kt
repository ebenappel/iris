package au.iris.local.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.BuildInfo
import au.iris.local.system.DIAGNOSTICS_EVENT_LOG_CAP
import au.iris.local.system.DiagnosticsReadoutInput
import au.iris.local.system.computeDiagnosticsFloorStatus
import au.iris.local.system.formatDiagnosticsReadout
import au.iris.local.system.formatDiagnosticsTime
import au.iris.local.system.formatGemmaStateLabel
import au.iris.local.system.sampleDeviceDiagnostics
import au.iris.local.system.updateLowestFreeRamMb
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsTestingSheet(
    state: IrisUiState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var sample by remember { mutableStateOf(sampleDeviceDiagnostics(context)) }
    var lowestFreeRamMb by remember { mutableStateOf<Long?>(sample.availRamMb) }
    var copiedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000L)
            val fresh = withContext(Dispatchers.Default) {
                sampleDeviceDiagnostics(context)
            }
            sample = fresh
            lowestFreeRamMb = updateLowestFreeRamMb(lowestFreeRamMb, fresh.availRamMb)
        }
    }

    LaunchedEffect(copiedBanner) {
        if (copiedBanner) {
            delay(2500L)
            copiedBanner = false
        }
    }

    val gemmaLabel = formatGemmaStateLabel(state.engineState)
    val floor = computeDiagnosticsFloorStatus(
        totalRamMb = sample.totalRamMb,
        availRamMb = sample.availRamMb,
    )
    val headroomText = if (floor.headroomMb >= 0L) "+${floor.headroomMb} MB" else "${floor.headroomMb} MB"
    val spike = state.spikeDiagnostics

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Diagnostics (testing)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Read-only on-device readings. Refreshes every 2 seconds while this sheet is open; nothing leaves the device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 1. Gemma & Planner
            DiagnosticsSectionCard(title = "Gemma & Memory Planner") {
                DiagnosticsLine("Gemma state", gemmaLabel)
                DiagnosticsLine("Active consumer", state.activeHeavyConsumer.label)
                DiagnosticsLine("Last unloaded by planner", state.lastUnloadedConsumer ?: "None")
            }

            // 2 & 3. RAM Floor & Low-Point
            DiagnosticsSectionCard(title = "Device RAM & 3D Floor") {
                DiagnosticsLine("Device RAM", "${floor.totalRamMb} MB")
                DiagnosticsLine("Free RAM", "${floor.availRamMb} MB")
                DiagnosticsLine("3D RAM floor", "${floor.floorMb} MB")
                DiagnosticsLine("Headroom", "$headroomText (${floor.marker})")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lowest free RAM (since opened)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = lowestFreeRamMb?.let { "$it MB" } ?: "n/a",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = { lowestFreeRamMb = sample.availRamMb },
                        modifier = Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 48.dp),
                    ) {
                        Text("Reset")
                    }
                }
            }

            // Existing memory & 3D spike readings
            DiagnosticsSectionCard(title = "Process Memory & 3D Companion") {
                DiagnosticsLine("Iris PSS", "${sample.pssMb} MB")
                DiagnosticsLine("Native PSS", "${sample.nativePssMb} MB")
                DiagnosticsLine("Native heap", "${sample.nativeHeapMb} MB")
                DiagnosticsLine(
                    "Graphics",
                    if (sample.graphicsMb >= 0L) "${sample.graphicsMb} MB" else "n/a",
                )
                DiagnosticsLine(
                    "Filament",
                    if (spike != null) "Running" else "Not running",
                )
                DiagnosticsLine(
                    "Load time",
                    when {
                        spike == null -> "Filament not running"
                        spike.loadTimeMs > 0L -> "${spike.loadTimeMs} ms"
                        else -> "loading"
                    },
                )
                DiagnosticsLine(
                    "FPS",
                    spike?.let { String.format(Locale.US, "%.0f FPS", it.fps) } ?: "Filament not running",
                )
                DiagnosticsLine(
                    "Gesture",
                    spike?.activeGesture ?: "Filament not running",
                )
            }

            // 5. Modes and thermal
            DiagnosticsSectionCard(title = "Modes & Thermal") {
                DiagnosticsLine(
                    "Animation level",
                    "${state.effectiveAnimationLevel.name} (setting: ${state.themeComfortSettings.animationLevel.name})",
                )
                DiagnosticsLine("Low-Energy mode", if (state.prefs.lowEnergyMode) "On" else "Off")
                DiagnosticsLine("Safe Mode", if (state.isSafeMode) "On" else "Off")
                DiagnosticsLine("Thermal status", sample.thermalStatusLabel)
                DiagnosticsLine("System low-memory flag", if (sample.systemLowMemory) "Yes" else "No")
            }

            // 4. Event log
            DiagnosticsSectionCard(title = "Event Log (last $DIAGNOSTICS_EVENT_LOG_CAP, in memory)") {
                if (state.diagnosticsEvents.isEmpty()) {
                    Text(
                        text = "No events recorded in this session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.diagnosticsEvents.forEach { ev ->
                        Text(
                            text = "[${formatDiagnosticsTime(ev.timestampMs)}] ${ev.message}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // 6. Build line & Copy button
            DiagnosticsSectionCard(title = "Build") {
                Text(
                    text = BuildInfo.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Button(
                    onClick = {
                        val readout = formatDiagnosticsReadout(
                            DiagnosticsReadoutInput(
                                gemmaStateLabel = gemmaLabel,
                                activeConsumerLabel = state.activeHeavyConsumer.label,
                                lastUnloadedConsumer = state.lastUnloadedConsumer,
                                sample = sample,
                                spike = spike,
                                lowestFreeRamMb = lowestFreeRamMb,
                                animationLevel = state.effectiveAnimationLevel,
                                lowEnergyMode = state.prefs.lowEnergyMode,
                                safeMode = state.isSafeMode,
                                buildLabel = BuildInfo.label,
                                events = state.diagnosticsEvents,
                                generatedAtMs = System.currentTimeMillis(),
                            ),
                        )
                        clipboardManager.setText(AnnotatedString(readout))
                        copiedBanner = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (copiedBanner) "Copied readout to clipboard" else "Copy readout")
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Close")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DiagnosticsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun DiagnosticsLine(
    label: String,
    value: String,
) {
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
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
