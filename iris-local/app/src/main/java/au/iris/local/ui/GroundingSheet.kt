package au.iris.local.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.ui.theme.isKitLookActive
import kotlinx.coroutines.delay

enum class GroundingActivity {
    SENSORY_54321,
    SLOW_BREATHING,
}

private data class SensoryStep(
    val countLabel: String,
    val prompt: String,
    val gentleHint: String,
)

private val SENSORY_STEPS = listOf(
    SensoryStep(
        countLabel = "5 things you can see",
        prompt = "Look quietly around the room and notice five ordinary shapes or colours.",
        gentleHint = "For example: a light switch, a shadow on the wall, a mug, a tree outside, or your sleeve.",
    ),
    SensoryStep(
        countLabel = "4 things you can feel",
        prompt = "Notice four physical sensations touching you right now.",
        gentleHint = "For example: your feet resting on the floor, the chair supporting your back, warm fabric, or cool air.",
    ),
    SensoryStep(
        countLabel = "3 things you can hear",
        prompt = "Listen gently for three sounds near or far, without needing to judge them.",
        gentleHint = "For example: a fan, birds outside, distant traffic, or your own quiet breathing.",
    ),
    SensoryStep(
        countLabel = "2 things you can smell",
        prompt = "Notice two soft scents in the space, or simply notice the freshness of the air.",
        gentleHint = "If nothing stands out, notice clean air or the scent of tea, soap, or fabric.",
    ),
    SensoryStep(
        countLabel = "1 slow breath",
        prompt = "Take one unhurried breath in and let your shoulders drop as you breathe out.",
        gentleHint = "There is no rush. Stay here as long as feels steady.",
    ),
)

private val BREATH_CUES = listOf(
    "Breathe in gently through your nose...",
    "Pause softly, without holding tightly...",
    "Breathe out slowly through your mouth...",
    "Rest quietly before the next breath...",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroundingBottomSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activity by remember { mutableStateOf(GroundingActivity.SENSORY_54321) }
    var sensoryIndex by remember { mutableIntStateOf(0) }
    var breathIndex by remember { mutableIntStateOf(0) }
    var gentleFadeEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(activity, gentleFadeEnabled) {
        if (activity == GroundingActivity.SLOW_BREATHING && gentleFadeEnabled) {
            while (true) {
                delay(4200L)
                breathIndex = (breathIndex + 1) % BREATH_CUES.size
            }
        }
    }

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
                text = "Offline Grounding Guide",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Runs instantly on your device with no timer pressure and no AI wait.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val stackButtons = isKitLookActive()
            val sensorySelected = activity == GroundingActivity.SENSORY_54321
            val breathingSelected = activity == GroundingActivity.SLOW_BREATHING
            if (stackButtons) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (sensorySelected) {
                        Button(
                            onClick = { activity = GroundingActivity.SENSORY_54321 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("5-4-3-2-1 Anchor", maxLines = 1, softWrap = false)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { activity = GroundingActivity.SENSORY_54321 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("5-4-3-2-1 Anchor", maxLines = 1, softWrap = false)
                        }
                    }
                    if (breathingSelected) {
                        Button(
                            onClick = { activity = GroundingActivity.SLOW_BREATHING },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Slow Breathing", maxLines = 1, softWrap = false)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { activity = GroundingActivity.SLOW_BREATHING },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Slow Breathing", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sensorySelected) {
                        Button(
                            onClick = { activity = GroundingActivity.SENSORY_54321 },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("5-4-3-2-1 Anchor")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { activity = GroundingActivity.SENSORY_54321 },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("5-4-3-2-1 Anchor")
                        }
                    }

                    if (breathingSelected) {
                        Button(
                            onClick = { activity = GroundingActivity.SLOW_BREATHING },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Slow Breathing")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { activity = GroundingActivity.SLOW_BREATHING },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Slow Breathing")
                        }
                    }
                }
            }

            if (activity == GroundingActivity.SENSORY_54321) {
                val finished = sensoryIndex >= SENSORY_STEPS.size
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!finished) {
                            val step = SENSORY_STEPS[sensoryIndex]
                            Text(
                                text = "Step ${sensoryIndex + 1} of ${SENSORY_STEPS.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = step.countLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = step.prompt,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = step.gentleHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Sensory check complete",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "You moved through all five anchors at your own pace. Take another quiet breath before continuing your day.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }

                if (stackButtons) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { sensoryIndex = 0 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Start again", maxLines = 1, softWrap = false)
                        }
                        if (!finished) {
                            Button(
                                onClick = { sensoryIndex += 1 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Next step", maxLines = 1, softWrap = false)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Close guide", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { sensoryIndex = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Start again")
                        }
                        if (!finished) {
                            Button(
                                onClick = { sensoryIndex += 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Next step")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Close guide")
                            }
                        }
                    }
                }
            } else {
                val cueAlpha by animateFloatAsState(
                    targetValue = if (!gentleFadeEnabled || breathIndex % 2 == 0) 1f else 0.72f,
                    animationSpec = tween(durationMillis = 1800),
                    label = "breath_cue_fade",
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Slow Paced Breathing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = BREATH_CUES[breathIndex],
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.alpha(cueAlpha),
                        )
                        Text(
                            text = "Move at whatever rhythm feels comfortable. There is no countdown.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Gentle auto-cue pace",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            au.iris.local.ui.theme.IrisSquishySwitch(
                                checked = gentleFadeEnabled,
                                onCheckedChange = { gentleFadeEnabled = it },
                            )
                        }
                    }
                }

                if (stackButtons) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Close", maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = { breathIndex = (breathIndex + 1) % BREATH_CUES.size },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Next cue", maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = { breathIndex = (breathIndex + 1) % BREATH_CUES.size },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Next cue")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            AustralianSupportCard()
        }
    }
}
