package au.iris.local.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeId
import au.iris.local.ui.theme.IrisSquishyPillButton

@Composable
fun CompanionCard(
    themeId: IrisThemeId,
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    isSpeaking: Boolean,
    cartoonIntensity: Float,
    companionSilenced: Boolean,
    showMeHowStep: ShowMeHowStep?,
    onAdvanceShowMeHow: () -> Unit,
    onDismissShowMeHow: () -> Unit,
    onHideCompanion: () -> Unit,
    onToggleSilenceCompanion: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardContext = LocalContext.current
    var showAvatarPicker by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ComposeLayeredCompanionRenderer.RenderAvatar(
                    themeId = themeId,
                    companionState = companionState,
                    effectiveAnimationLevel = effectiveAnimationLevel,
                    isSpeaking = isSpeaking && !companionSilenced,
                    cartoonIntensity = cartoonIntensity,
                    size = 76.dp,
                    modifier = Modifier,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = CompanionAvatarPrefs.titleFor(cardContext, themeId),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (companionSilenced) "Silenced · Visual only" else companionState.statusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (showMeHowStep != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "SHOW ME HOW · ${showMeHowStep.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = showMeHowStep.instruction,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IrisSquishyPillButton(
                                onClick = onAdvanceShowMeHow,
                                isPrimary = true,
                            ) {
                                Text("Done")
                            }
                            IrisSquishyPillButton(
                                onClick = onDismissShowMeHow,
                            ) {
                                Text("Close guide")
                            }
                        }
                    }
                }
            }

            IrisSquishyPillButton(
                onClick = onToggleSilenceCompanion,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (companionSilenced) "Unsilence Companion" else "Silence Companion", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = onHideCompanion,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Hide Companion", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = { showAvatarPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Change character", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = onOpenThemeStudio,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open Themes", maxLines = 1)
            }

            if (showAvatarPicker) {
                CompanionAvatarPickerDialog(
                    currentTheme = themeId,
                    onDismiss = { showAvatarPicker = false },
                )
            }
        }
    }
}
