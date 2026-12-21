package au.iris.local.security

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Pure-Kotlin threshold check for crash-loop Safe Mode.
 */
fun shouldEnterSafeMode(crashCount: Int): Boolean = crashCount >= 2

object SafeModeTracker {
    private const val PREFS_NAME = "iris_safe_mode"
    private const val KEY_CRASH_COUNT = "startup_crash_count"
    private const val KEY_SAFE_MODE_ACTIVE = "safe_mode_active"

    fun readCrashCount(context: Context): Int {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_CRASH_COUNT, 0)
    }

    fun recordStartupBegan(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_CRASH_COUNT, 0) + 1
        val enterSafe = shouldEnterSafeMode(next)
        prefs.edit()
            .putInt(KEY_CRASH_COUNT, next)
            .putBoolean(KEY_SAFE_MODE_ACTIVE, enterSafe)
            .apply()
        return enterSafe
    }

    fun markStartupClean(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_CRASH_COUNT, 0)
            .apply()
    }

    fun exitSafeMode(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_CRASH_COUNT, 0)
            .putBoolean(KEY_SAFE_MODE_ACTIVE, false)
            .apply()
    }
}

@Composable
fun SafeModeBanner(
    onExitSafeMode: () -> Unit,
    onOpenRecovery: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Safe Mode is active — heavy AI auto-load and animations are paused so Iris stays steady.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onExitSafeMode,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Exit Safe Mode")
                }
                OutlinedButton(
                    onClick = onOpenRecovery,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Recovery Guide")
                }
            }
        }
    }
}

@Composable
fun RecoverySheetDialog(
    onDismiss: () -> Unit,
    onExportEverything: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup & Recovery Guide") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "1. Keep your .irisvault passphrase safe",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Iris never stores your vault passphrase in plaintext. Write it down in a password manager or locked notebook so you can restore on a new phone.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "2. APK signing key & updates",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Always install Iris Local updates from the same official GitHub release signing key. If a build ever won't install over an older one, export an encrypted .irisvault first, reinstall cleanly, then restore.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "3. Export Everything in 1 tap",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Creates an encrypted .irisvault snapshot with your chats, memory, About Me, saved places, shopping/meal plans, flashcards, and daily routines.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = onExportEverything,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Export Everything (.irisvault)")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Close")
            }
        },
    )
}
