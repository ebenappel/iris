package au.iris.local.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.tools.LocalReminder
import au.iris.local.tools.ReminderEditing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** An Edit button that opens a calm dialog: change the text, move the time with big buttons. */
@Composable
fun ReminderEditButton(
    reminder: LocalReminder,
    onSave: (String, String, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { open = true },
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Text("Edit")
    }
    if (open) {
        ReminderEditDialog(
            reminder = reminder,
            onDismiss = { open = false },
            onSave = { message, triggerAt ->
                onSave(reminder.id, message, triggerAt)
                open = false
            },
        )
    }
}

@Composable
private fun ReminderEditDialog(
    reminder: LocalReminder,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
) {
    val openedAt = System.currentTimeMillis()
    var message by remember(reminder.id) { mutableStateOf(reminder.message) }
    var triggerAt by remember(reminder.id) {
        mutableLongStateOf(ReminderEditing.startingPoint(reminder.triggerAtMillis, openedAt))
    }
    val formatter = remember { SimpleDateFormat("EEEE d MMMM, h:mm a", Locale.forLanguageTag("en-AU")) }
    val valid = ReminderEditing.isValid(message, triggerAt, System.currentTimeMillis())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Reminder") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Time: ${formatter.format(Date(triggerAt))}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!valid) {
                    Text(
                        text = "Choose a time in the future and keep some text to save.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (au.iris.local.ui.theme.isKitLookActive()) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReminderEditing.SHIFT_STEPS_MINUTES.forEach { step ->
                            OutlinedButton(
                                onClick = { triggerAt = ReminderEditing.shift(triggerAt, step) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(ReminderEditing.stepLabel(step), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                } else {
                    ReminderEditing.SHIFT_STEPS_MINUTES.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { step ->
                                OutlinedButton(
                                    onClick = { triggerAt = ReminderEditing.shift(triggerAt, step) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(ReminderEditing.stepLabel(step), maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(message, triggerAt) },
                enabled = valid,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}
