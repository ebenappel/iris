package au.iris.local.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun CompanionAvatarPickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val selected = CompanionAvatarPrefs.current(context)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Companion character",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "These characters are drawn inside the app. Nothing is downloaded. Match theme uses the character that goes with your active theme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AvatarChoiceButton(
                    label = "Match theme",
                    isSelected = selected == null,
                    onClick = { CompanionAvatarPrefs.select(context, null) },
                )
                CompanionAvatarId.entries.forEach { id ->
                    AvatarChoiceButton(
                        label = id.label,
                        isSelected = selected == id,
                        onClick = { CompanionAvatarPrefs.select(context, id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun AvatarChoiceButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val text = if (isSelected) "$label (selected)" else label
    val buttonModifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
    if (isSelected) {
        Button(onClick = onClick, modifier = buttonModifier) {
            Text(text)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = buttonModifier) {
            Text(text)
        }
    }
}
