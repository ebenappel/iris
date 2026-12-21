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
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.life.AboutMeData
import au.iris.local.life.AboutMeProfile
import au.iris.local.life.MealPlanEntry
import au.iris.local.life.PersonNote
import au.iris.local.life.SavedPlace
import au.iris.local.life.SavedPlacesStore
import au.iris.local.life.ShoppingItem
import au.iris.local.life.SmsCompanion
import au.iris.local.life.SmsDraftPreview
import au.iris.local.life.SmsReadResult
import au.iris.local.life.TravelMode
import au.iris.local.life.buildMapsNavigationUri
import au.iris.local.life.buildMapsNearbySearchUri
import au.iris.local.life.groupShoppingByAisle
import au.iris.local.online.DailyUsageSnapshot
import au.iris.local.online.FreeTierProvider
import au.iris.local.online.GitHubRepoStatus
import au.iris.local.online.ImprovementProposal
import au.iris.local.online.ProposalStatus
import au.iris.local.online.WebpageFetchResult
import au.iris.local.online.WikipediaSummaryResult
import au.iris.local.online.selectNextAvailableProvider

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LifeAndWebHubSheet(
    shoppingItems: List<ShoppingItem>,
    mealPlan: List<MealPlanEntry>,
    smsReadResult: SmsReadResult?,
    smsStatusMessage: String?,
    aboutMeData: AboutMeData,
    isResearchingWeb: Boolean,
    webResearchError: String?,
    wikipediaResult: WikipediaSummaryResult?,
    webpageResult: WebpageFetchResult?,
    isFetchingGitHub: Boolean,
    gitHubError: String?,
    gitHubStatus: GitHubRepoStatus?,
    usageSnapshot: DailyUsageSnapshot,
    proposals: List<ImprovementProposal>,
    savedPlaces: List<SavedPlace>,
    onDismiss: () -> Unit,
    onAddShoppingItem: (String, String) -> Unit,
    onToggleShoppingItem: (String) -> Unit,
    onClearCheckedShopping: () -> Unit,
    onImportShoppingLines: (String) -> Unit,
    onAddMealIngredientsToShopping: (List<String>) -> Unit,
    onRefreshSms: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onSendConfirmedSms: (SmsDraftPreview) -> Unit,
    onSaveAboutMeProfile: (AboutMeProfile) -> Unit,
    onAddPersonNote: (PersonNote) -> Unit,
    onRemovePersonNote: (String) -> Unit,
    onLookupWikipedia: (String) -> Unit,
    onFetchWebpage: (String) -> Unit,
    onFetchGitHubRepo: (String, String, String?) -> Unit,
    onAddProposal: (String, String) -> Unit,
    onUpdateProposalStatus: (String, ProposalStatus) -> Unit,
    onAddSavedPlace: (String, String, String, TravelMode) -> Unit,
    onDeleteSavedPlace: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabTitles = listOf(
        "Shopping & Meals",
        "SMS & About Me",
        "Web & GitHub",
        "Usage & Ideas",
        "Places & Maps",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Life & Web Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Offline-first tools, Tier C SMS, and free-tier web lookups",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { onDismiss() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Close")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tabTitles.forEachIndexed { index, title ->
                    au.iris.local.ui.theme.IrisSquishyPillButton(
                        onClick = { selectedTab = index },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        isPrimary = selectedTab == index,
                    ) {
                        Text(title)
                    }
                }
            }

            HorizontalDivider()

            when (selectedTab) {
                0 -> ShoppingAndMealsSection(
                    shoppingItems = shoppingItems,
                    mealPlan = mealPlan,
                    onAddShoppingItem = onAddShoppingItem,
                    onToggleShoppingItem = onToggleShoppingItem,
                    onClearCheckedShopping = onClearCheckedShopping,
                    onImportShoppingLines = onImportShoppingLines,
                    onAddMealIngredientsToShopping = onAddMealIngredientsToShopping,
                )

                1 -> SmsAndAboutMeSection(
                    smsReadResult = smsReadResult,
                    smsStatusMessage = smsStatusMessage,
                    aboutMeData = aboutMeData,
                    onRefreshSms = onRefreshSms,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onSendConfirmedSms = onSendConfirmedSms,
                    onSaveAboutMeProfile = onSaveAboutMeProfile,
                    onAddPersonNote = onAddPersonNote,
                    onRemovePersonNote = onRemovePersonNote,
                )

                2 -> WebAndGitHubSection(
                    isResearchingWeb = isResearchingWeb,
                    webResearchError = webResearchError,
                    wikipediaResult = wikipediaResult,
                    webpageResult = webpageResult,
                    isFetchingGitHub = isFetchingGitHub,
                    gitHubError = gitHubError,
                    gitHubStatus = gitHubStatus,
                    onLookupWikipedia = onLookupWikipedia,
                    onFetchWebpage = onFetchWebpage,
                    onFetchGitHubRepo = onFetchGitHubRepo,
                )

                3 -> UsageAndIdeasSection(
                    usageSnapshot = usageSnapshot,
                    proposals = proposals,
                    onAddProposal = onAddProposal,
                    onUpdateProposalStatus = onUpdateProposalStatus,
                    onAddSavedPlace = onAddSavedPlace,
                    onDeleteSavedPlace = onDeleteSavedPlace,
                )

                else -> SavedPlacesAndMapsSection(
                    savedPlaces = savedPlaces,
                    onAddSavedPlace = onAddSavedPlace,
                    onDeleteSavedPlace = onDeleteSavedPlace,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShoppingAndMealsSection(
    shoppingItems: List<ShoppingItem>,
    mealPlan: List<MealPlanEntry>,
    onAddShoppingItem: (String, String) -> Unit,
    onToggleShoppingItem: (String) -> Unit,
    onClearCheckedShopping: () -> Unit,
    onImportShoppingLines: (String) -> Unit,
    onAddMealIngredientsToShopping: (List<String>) -> Unit,
) {
    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("") }
    var importLines by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Smart Shopping List",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newItemName,
                    onValueChange = { newItemName = it },
                    label = { Text("Item (e.g. Milk, Spinach)") },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = newItemQty,
                    onValueChange = { newItemQty = it },
                    label = { Text("Qty") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (newItemName.isNotBlank()) {
                            onAddShoppingItem(newItemName, newItemQty)
                            newItemName = ""
                            newItemQty = ""
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Add item")
                }
                OutlinedButton(
                    onClick = { onClearCheckedShopping() },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Clear checked")
                }
            }

            val grouped = remember(shoppingItems) { groupShoppingByAisle(shoppingItems) }
            if (grouped.isEmpty()) {
                Text(
                    text = "Your shopping list is empty. Add an item above or tap a meal below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                grouped.forEach { (aisle, items) ->
                    Text(
                        text = aisle.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { onToggleShoppingItem(item.id) },
                            )
                            Text(
                                text = if (item.quantity.isNotBlank()) "${item.name} (${item.quantity})" else item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = importLines,
                onValueChange = { importLines = it },
                label = { Text("Paste receipt or list lines to import") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    if (importLines.isNotBlank()) {
                        onImportShoppingLines(importLines)
                        importLines = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Import lines into list")
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Gentle Meal Planner",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            mealPlan.forEach { meal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${meal.dayOfWeek} · ${meal.mealTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${meal.applianceTag} · ${meal.gutFriendlyNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Ingredients: ${meal.ingredients.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(
                            onClick = { onAddMealIngredientsToShopping(meal.ingredients) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Add ingredients to shopping list")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsAndAboutMeSection(
    smsReadResult: SmsReadResult?,
    smsStatusMessage: String?,
    aboutMeData: AboutMeData,
    onRefreshSms: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onSendConfirmedSms: (SmsDraftPreview) -> Unit,
    onSaveAboutMeProfile: (AboutMeProfile) -> Unit,
    onAddPersonNote: (PersonNote) -> Unit,
    onRemovePersonNote: (String) -> Unit,
) {
    var smsRecipient by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var pendingConfirmDraft by remember { mutableStateOf<SmsDraftPreview?>(null) }

    var preferredName by remember(aboutMeData.profile.preferredName) {
        mutableStateOf(aboutMeData.profile.preferredName)
    }
    var dietaryNotes by remember(aboutMeData.profile.dietaryNotes) {
        mutableStateOf(aboutMeData.profile.dietaryNotes)
    }
    var dailyRoutines by remember(aboutMeData.profile.dailyRoutines) {
        mutableStateOf(aboutMeData.profile.dailyRoutines)
    }
    var commStyle by remember(aboutMeData.profile.communicationStyle) {
        mutableStateOf(aboutMeData.profile.communicationStyle)
    }

    var personName by remember { mutableStateOf("") }
    var personRelationship by remember { mutableStateOf("") }
    var personBirthday by remember { mutableStateOf("") }
    var personNotes by remember { mutableStateOf("") }

    if (pendingConfirmDraft != null) {
        val draft = pendingConfirmDraft!!
        AlertDialog(
            onDismissRequest = { pendingConfirmDraft = null },
            title = { Text("Confirm SMS (Tier C)") },
            text = {
                Text("Send this message to ${draft.recipient}?\n\n\"${draft.body}\"")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendConfirmedSms(draft)
                        pendingConfirmDraft = null
                        smsBody = ""
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Confirm & Send")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingConfirmDraft = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Sideloaded SMS Companion (Tier C)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = SmsCompanion.restrictedSettingsGuideText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onRefreshSms() },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Read recent SMS")
                }
                OutlinedButton(
                    onClick = { onOpenAppInfoSettings() },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("App info")
                }
            }
            if (!smsStatusMessage.isNullOrBlank()) {
                Text(
                    text = smsStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            smsReadResult?.let { result ->
                Text(
                    text = result.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                result.messages.take(5).forEach { msg ->
                    Text(
                        text = "${if (msg.isInbox) "From" else "To"} ${msg.address}: ${msg.preview}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            HorizontalDivider()

            OutlinedTextField(
                value = smsRecipient,
                onValueChange = { smsRecipient = it },
                label = { Text("Recipient number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = smsBody,
                onValueChange = { smsBody = it },
                label = { Text("Message draft") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (smsRecipient.isNotBlank() && smsBody.isNotBlank()) {
                        pendingConfirmDraft = SmsDraftPreview(
                            recipient = smsRecipient.trim(),
                            body = smsBody.trim(),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Preview & Confirm SMS")
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "About Me & People Notes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = preferredName,
                onValueChange = { preferredName = it },
                label = { Text("Preferred name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = dietaryNotes,
                onValueChange = { dietaryNotes = it },
                label = { Text("Dietary notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = dailyRoutines,
                onValueChange = { dailyRoutines = it },
                label = { Text("Daily routines") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = commStyle,
                onValueChange = { commStyle = it },
                label = { Text("Communication style") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    onSaveAboutMeProfile(
                        AboutMeProfile(
                            preferredName = preferredName.trim(),
                            dietaryNotes = dietaryNotes.trim(),
                            dailyRoutines = dailyRoutines.trim(),
                            communicationStyle = commStyle.trim(),
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Save About Me")
            }

            HorizontalDivider()

            Text(
                text = "People Notes (${aboutMeData.people.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            aboutMeData.people.forEach { person ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${person.name}${if (person.relationship.isNotBlank()) " (${person.relationship})" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        if (person.birthday.isNotBlank() || person.notes.isNotBlank()) {
                            Text(
                                text = listOf(person.birthday, person.notes).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = { onRemovePersonNote(person.id) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Remove")
                    }
                }
            }

            OutlinedTextField(
                value = personName,
                onValueChange = { personName = it },
                label = { Text("Person name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = personRelationship,
                    onValueChange = { personRelationship = it },
                    label = { Text("Relationship") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = personBirthday,
                    onValueChange = { personBirthday = it },
                    label = { Text("Birthday") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = personNotes,
                onValueChange = { personNotes = it },
                label = { Text("Helpful notes") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    if (personName.isNotBlank()) {
                        onAddPersonNote(
                            PersonNote(
                                name = personName.trim(),
                                relationship = personRelationship.trim(),
                                birthday = personBirthday.trim(),
                                notes = personNotes.trim(),
                            )
                        )
                        personName = ""
                        personRelationship = ""
                        personBirthday = ""
                        personNotes = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Add person note")
            }
        }
    }
}

@Composable
private fun WebAndGitHubSection(
    isResearchingWeb: Boolean,
    webResearchError: String?,
    wikipediaResult: WikipediaSummaryResult?,
    webpageResult: WebpageFetchResult?,
    isFetchingGitHub: Boolean,
    gitHubError: String?,
    gitHubStatus: GitHubRepoStatus?,
    onLookupWikipedia: (String) -> Unit,
    onFetchWebpage: (String) -> Unit,
    onFetchGitHubRepo: (String, String, String?) -> Unit,
) {
    var wikiTopic by remember { mutableStateOf("") }
    var webUrl by remember { mutableStateOf("https://") }
    var ghOwner by remember { mutableStateOf("ebenappel") }
    var ghRepo by remember { mutableStateOf("iris") }
    var ghToken by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Web Research & Wikipedia (Injection-Guarded)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = wikiTopic,
                onValueChange = { wikiTopic = it },
                label = { Text("Wikipedia topic") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { if (wikiTopic.isNotBlank()) onLookupWikipedia(wikiTopic) },
                enabled = !isResearchingWeb,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (isResearchingWeb) "Looking up..." else "Summarise Wikipedia")
            }

            OutlinedTextField(
                value = webUrl,
                onValueChange = { webUrl = it },
                label = { Text("HTTPS URL (12 KB plain text cap)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { if (webUrl.isNotBlank()) onFetchWebpage(webUrl) },
                enabled = !isResearchingWeb,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Fetch clean webpage text")
            }

            if (!webResearchError.isNullOrBlank()) {
                Text(
                    text = webResearchError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            wikipediaResult?.let { wiki ->
                Text(
                    text = "${wiki.title}${if (wiki.description.isNotBlank()) " — ${wiki.description}" else ""}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (wiki.sanitised.hadSuspiciousDirectives) {
                        "Prompt-injection guard: stripped ${wiki.sanitised.strippedCount} directive(s)"
                    } else {
                        "Prompt-injection guard: clean untrusted data"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = wiki.extract,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            webpageResult?.let { page ->
                Text(
                    text = if (page.sanitised.hadSuspiciousDirectives) {
                        "Prompt-injection guard: stripped ${page.sanitised.strippedCount} directive(s)"
                    } else {
                        "Prompt-injection guard: clean untrusted data"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = page.sanitised.cleanedText.take(800),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Read-Only GitHub Monitor",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = ghOwner,
                    onValueChange = { ghOwner = it },
                    label = { Text("Owner") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = ghRepo,
                    onValueChange = { ghRepo = it },
                    label = { Text("Repository") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = ghToken,
                onValueChange = { ghToken = it },
                label = { Text("Optional read-only PAT (never saved)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onFetchGitHubRepo(ghOwner, ghRepo, ghToken.ifBlank { null }) },
                enabled = !isFetchingGitHub,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (isFetchingGitHub) "Checking..." else "Check repository status")
            }
            if (!gitHubError.isNullOrBlank()) {
                Text(
                    text = gitHubError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            gitHubStatus?.let { status ->
                Text(
                    text = "${status.fullName} (default: ${status.defaultBranch}, open issues: ${status.openIssuesCount})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (status.openPulls.isNotEmpty()) {
                    Text(
                        text = "Open PRs:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    status.openPulls.forEach { pr ->
                        Text(
                            text = "#${pr.number} ${pr.title} (${pr.author})",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (status.recentRuns.isNotEmpty()) {
                    Text(
                        text = "Recent Actions:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    status.recentRuns.forEach { run ->
                        Text(
                            text = "${run.name}: ${run.status} (${run.conclusion})",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageAndIdeasSection(
    usageSnapshot: DailyUsageSnapshot,
    proposals: List<ImprovementProposal>,
    onAddProposal: (String, String) -> Unit,
    onUpdateProposalStatus: (String, ProposalStatus) -> Unit,
    onAddSavedPlace: (String, String, String, TravelMode) -> Unit,
    onDeleteSavedPlace: (String) -> Unit,
) {
    var proposalTitle by remember { mutableStateOf("") }
    var proposalRationale by remember { mutableStateOf("") }

    val nextProvider = remember(usageSnapshot) {
        selectNextAvailableProvider(
            usage = usageSnapshot.counts,
            limits = FreeTierProvider.DEFAULT_DAILY_LIMITS,
            priorityOrder = FreeTierProvider.DEFAULT_PRIORITY,
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Free-Tier Usage (${usageSnapshot.dateYmd})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Next available fallback: ${nextProvider ?: "All free caps reached for today"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            FreeTierProvider.DEFAULT_PRIORITY.forEach { provider ->
                val used = usageSnapshot.counts[provider] ?: 0
                val limit = FreeTierProvider.DEFAULT_DAILY_LIMITS[provider] ?: 100
                val progress = (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(provider, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("$used / $limit", style = MaterialTheme.typography.bodySmall)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Sandboxed Improvement Ideas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Log-only workflow suggestions — never modifies app code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            proposals.forEach { proposal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${proposal.title} [${proposal.status.name}]",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (proposal.rationale.isNotBlank()) {
                            Text(
                                text = proposal.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (proposal.status == ProposalStatus.PENDING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onUpdateProposalStatus(proposal.id, ProposalStatus.APPROVED) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = { onUpdateProposalStatus(proposal.id, ProposalStatus.DISMISSED) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = proposalTitle,
                onValueChange = { proposalTitle = it },
                label = { Text("New idea title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = proposalRationale,
                onValueChange = { proposalRationale = it },
                label = { Text("Why it helps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    if (proposalTitle.isNotBlank()) {
                        onAddProposal(proposalTitle, proposalRationale)
                        proposalTitle = ""
                        proposalRationale = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Log idea")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedPlacesAndMapsSection(
    savedPlaces: List<SavedPlace>,
    onAddSavedPlace: (String, String, String, TravelMode) -> Unit,
    onDeleteSavedPlace: (String) -> Unit,
) {
    val context = LocalContext.current
    var newLabel by remember { mutableStateOf("") }
    var newQuery by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Personal") }
    var newMode by remember { mutableStateOf(TravelMode.DRIVING) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Saved Places & Maps",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "One-tap offline-first shortcuts into Google Maps for Canberra & everyday trips.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = "Search Nearby",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SavedPlacesStore.nearbyCategories.forEach { category ->
                OutlinedButton(
                    onClick = {
                        val uri = Uri.parse(buildMapsNearbySearchUri(category))
                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }.let { }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(category)
                }
            }
        }

        HorizontalDivider()

        savedPlaces.forEach { place ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${place.label} · ${place.category}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = place.addressOrQuery,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { onDeleteSavedPlace(place.id) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Remove")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                val uri = Uri.parse(buildMapsNavigationUri(place.addressOrQuery, place.preferredMode.code))
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }.let { }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Navigate")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse(buildMapsNavigationUri(place.addressOrQuery, TravelMode.WALKING.code))
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }.let { }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Walk")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse(buildMapsNavigationUri(place.addressOrQuery, TravelMode.TRANSIT.code))
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }.let { }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Transit")
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Add Saved Place",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    label = { Text("Label (e.g. Chemist)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newQuery,
                    onValueChange = { newQuery = it },
                    label = { Text("Address or place query") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newCategory,
                    onValueChange = { newCategory = it },
                    label = { Text("Category (e.g. Medical, Family)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TravelMode.entries.forEach { mode ->
                        FilterChip(
                            selected = newMode == mode,
                            onClick = { newMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
                Button(
                    onClick = {
                        if (newLabel.isNotBlank() && newQuery.isNotBlank()) {
                            onAddSavedPlace(newLabel, newQuery, newCategory, newMode)
                            newLabel = ""
                            newQuery = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Save Place")
                }
            }
        }
    }
}
