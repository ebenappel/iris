package au.iris.local.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import au.iris.local.companion.guide.GuideTargetId
import au.iris.local.companion.guide.registerGuideTarget

/**
 * Compact Talk toolbar. The four everyday actions are icon buttons, the rarer ones sit in a
 * More menu, and "I'm not okay" stays one tap away. It wraps to a second line when space is
 * short instead of squashing buttons (which made the old header very tall).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatToolbar(
    onSearch: () -> Unit,
    onNotes: () -> Unit,
    onExportMarkdown: () -> Unit,
    onHistory: () -> Unit,
    onNewChat: () -> Unit,
    onControls: () -> Unit,
    onHub: () -> Unit,
    onLife: () -> Unit,
    onBriefing: () -> Unit,
    onNotOkay: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        IconButton(onClick = onSearch, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Search, contentDescription = "Search chats, notes and reminders")
        }
        IconButton(
            onClick = onNotes,
            modifier = Modifier
                .size(48.dp)
                .registerGuideTarget(GuideTargetId.REMINDERS),
        ) {
            Icon(Icons.Default.BookmarkBorder, contentDescription = "Saved notes")
        }
        IconButton(onClick = onHistory, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.History, contentDescription = "Chat history")
        }
        IconButton(onClick = onNewChat, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Add, contentDescription = "New chat")
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "More: export, controls, hub, life, briefing",
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 1f)),
            ) {
                DropdownMenuItem(
                    text = { Text("Export chat (.md)") },
                    onClick = { menuOpen = false; onExportMarkdown() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Companion controls") },
                    onClick = { menuOpen = false; onControls() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Workspace hub") },
                    onClick = { menuOpen = false; onHub() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Life and web hub") },
                    onClick = { menuOpen = false; onLife() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Briefing and extras") },
                    onClick = { menuOpen = false; onBriefing() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }
        Button(
            onClick = onNotOkay,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text("I'm not okay", maxLines = 1, softWrap = false)
        }
    }
}
