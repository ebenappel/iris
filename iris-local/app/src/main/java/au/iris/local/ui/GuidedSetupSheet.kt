package au.iris.local.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.model.ModelStatus
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeComfortSettings

@Composable
fun GuidedSetupDialog(
    initialName: String,
    initialLowEnergyDefault: Boolean,
    modelStatus: ModelStatus,
    themeComfortSettings: IrisThemeComfortSettings = IrisThemeComfortSettings(),
    onOpenModelSetup: () -> Unit,
    onOpenBackupGuide: () -> Unit,
    onComplete: (preferredName: String, lowEnergyDefault: Boolean) -> Unit,
    onSkip: () -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var preferredName by remember { mutableStateOf(initialName) }
    var lowEnergyDefault by remember { mutableStateOf(initialLowEnergyDefault) }
    val themeSpec = IrisThemeCatalog.specFor(
        id = themeComfortSettings.activeTheme,
        littleVikingAuroraNight = themeComfortSettings.littleVikingAuroraNight,
    )

    AlertDialog(
        onDismissRequest = onSkip,
        title = {
            Text(
                text = "Guided Setup (Step $step of 4)",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IrisHeaderSceneryBanner(themeSpec = themeSpec) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Step $step of 4",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = androidx.compose.ui.graphics.Color(themeSpec.onSurface),
                        )
                        LinearProgressIndicator(
                            progress = { step / 4f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                when (step) {
                    1 -> {
                        Text(
                            text = "1. Preferred Name & Calm Defaults",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = preferredName,
                            onValueChange = { preferredName = it },
                            label = { Text("What should Iris call you? (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Start in Low-Energy calm mode",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = lowEnergyDefault,
                                onCheckedChange = { lowEnergyDefault = it },
                            )
                        }
                    }
                    2 -> {
                        Text(
                            text = "2. Offline Model Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val statusText = when (modelStatus) {
                            is ModelStatus.Ready -> "Gemma offline model is installed and ready."
                            else -> "No offline Gemma model installed yet. You can download or import it anytime in Model Setup."
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(statusText, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(
                                    onClick = onOpenModelSetup,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Open Model Setup")
                                }
                            }
                        }
                    }
                    3 -> {
                        Text(
                            text = "3. Optional Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Iris Local works offline without granting extra permissions up front. Microphone, camera, and calendar permissions are only requested when you tap those features.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    else -> {
                        Text(
                            text = "4. Backup Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Your chats, memory, and routines stay on this phone. Creating an encrypted .irisvault backup once a week keeps everything safe if you change phones.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = onOpenBackupGuide,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Open Recovery Guide")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 4) {
                Button(
                    onClick = { step += 1 },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = { onComplete(preferredName.trim(), lowEnergyDefault) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Finish")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Skip")
            }
        },
    )
}
