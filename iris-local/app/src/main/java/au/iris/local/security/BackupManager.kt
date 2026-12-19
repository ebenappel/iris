package au.iris.local.security

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import au.iris.local.games.CalmFlashcardsStore
import au.iris.local.games.FlashcardDeck
import au.iris.local.life.AboutMeData
import au.iris.local.life.AboutMeStore
import au.iris.local.life.DailyRoutineItem
import au.iris.local.life.DailyRoutineStore
import au.iris.local.life.SavedPlace
import au.iris.local.life.SavedPlacesStore
import au.iris.local.tools.LocalReminder
import au.iris.local.tools.LocalReminderReceiver
import au.iris.local.tools.LocalReminderStore
import au.iris.local.tools.QuickNote
import au.iris.local.tools.QuickNoteStore
import au.iris.local.theme.IrisThemeComfortSettings
import au.iris.local.theme.ThemePackManager
import au.iris.local.ui.ArchivedChat
import au.iris.local.ui.ChatHistoryStore
import au.iris.local.ui.ChatMessage
import au.iris.local.ui.ChatRole
import au.iris.local.ui.ChatSummary
import au.iris.local.ui.theme.IrisThemeOption
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class RestoredSettings(
    val themeOption: IrisThemeOption,
    val bodyFontSizeSp: Int,
    val lowEnergyMode: Boolean,
    val thinkingEnabled: Boolean,
    val geminiApiKey: String?,
    val wattleBridgeUrl: String = "",
    val bridgeToken: String = "",
    val driveAutoSaveEnabled: Boolean = false,
)

data class VaultBackupPayload(
    val version: Int,
    val exportedAt: Long,
    val settings: RestoredSettings?,
    val chats: List<ArchivedChat>,
    val memory: List<MemoryItem> = emptyList(),
    val quickNotes: List<QuickNote> = emptyList(),
    val localReminders: List<LocalReminder> = emptyList(),
    val aboutMe: AboutMeData? = null,
    val savedPlaces: List<SavedPlace>? = null,
    val flashcardDecks: List<FlashcardDeck>? = null,
    val dailyRoutines: List<DailyRoutineItem>? = null,
    val themeComfortSettings: IrisThemeComfortSettings? = null,
)

/**
 * Handles encrypted .irisvault backup/restore, single-chat .md / .irisbackup exports,
 * SAF document I/O, and FileProvider staging for Android Share Sheet.
 */
class BackupManager(
    context: Context,
    private val securePrefs: SecurePrefs,
    private val chatHistoryStore: ChatHistoryStore,
    private val memoryStore: MemoryStore,
    private val quickNoteStore: QuickNoteStore = QuickNoteStore(context),
    private val localReminderStore: LocalReminderStore = LocalReminderStore(context),
    private val aboutMeStore: AboutMeStore = AboutMeStore(context),
    private val savedPlacesStore: SavedPlacesStore = SavedPlacesStore(context),
    private val calmFlashcardsStore: CalmFlashcardsStore = CalmFlashcardsStore(context),
    private val dailyRoutineStore: DailyRoutineStore = DailyRoutineStore(context),
    private val themePackManager: ThemePackManager = ThemePackManager(context),
) {
    private val appContext = context.applicationContext

    /**
     * Builds an encrypted vault. Manual exports keep [includeSecrets] = true. Automatic nightly
     * snapshots pass false so the Gemini API key and bridge token are never written to them.
     */
    fun createEncryptedVault(password: String, includeSecrets: Boolean = true): String {
        val prefs = securePrefs.loadPreferences()
        val apiKey = secretForVault(securePrefs.getGeminiApiKey(), includeSecrets)
        val bridgeToken = secretForVault(prefs.bridgeToken, includeSecrets).orEmpty()
        val chats = chatHistoryStore.exportAllChats()

        val settingsJson = JSONObject().apply {
            put("themeOption", prefs.themeOption.name)
            put("bodyFontSizeSp", prefs.bodyFontSizeSp)
            put("lowEnergyMode", prefs.lowEnergyMode)
            put("thinkingEnabled", prefs.thinkingEnabled)
            put("geminiApiKey", apiKey ?: JSONObject.NULL)
            put("wattleBridgeUrl", prefs.wattleBridgeUrl)
            put("bridgeToken", bridgeToken)
            put("driveAutoSaveEnabled", prefs.driveAutoSaveEnabled)
        }

        val chatsArray = JSONArray()
        for (chat in chats) {
            val chatObj = JSONObject().apply {
                put("id", chat.summary.id)
                put("title", chat.summary.title)
                put("createdAt", chat.summary.createdAt)
                put("updatedAt", chat.summary.updatedAt)
                put("messageCount", chat.summary.messageCount)
                put("preview", chat.summary.preview)
                put("messages", JSONArray(chatHistoryStore.encodeMessages(chat.messages)))
            }
            chatsArray.put(chatObj)
        }

        val memoryItems = memoryStore.loadAll()
        val quickNotes = quickNoteStore.loadAll()
        val localReminders = localReminderStore.loadAll()
        val aboutMe = aboutMeStore.load()
        val savedPlaces = savedPlacesStore.loadAll()
        val flashcardDecks = calmFlashcardsStore.loadDecks()
        val dailyRoutines = dailyRoutineStore.loadAll()
        val root = JSONObject().apply {
            put("version", VAULT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", settingsJson)
            put("chats", chatsArray)
            put("memory", JSONArray(memoryStore.encodeItems(memoryItems)))
            put("quickNotes", JSONArray(QuickNoteStore.encodeNotes(quickNotes)))
            put("localReminders", JSONArray(LocalReminderStore.encodeReminders(localReminders)))
            put("aboutMe", AboutMeStore.encodeAboutMeJson(aboutMe))
            put("savedPlaces", SavedPlacesStore.encodePlacesJson(savedPlaces))
            put("flashcardDecks", CalmFlashcardsStore.encodeDecksJson(flashcardDecks))
            put("dailyRoutines", DailyRoutineStore.encodeRoutinesJson(dailyRoutines))
            put("themeComfortSettings", ThemePackManager.encodeComfortSettingsJson(themePackManager.loadComfortSettings()))
        }

        return VaultCrypto.encrypt(root.toString(), password)
    }

    fun decryptVault(envelopeJson: String, password: String): Result<VaultBackupPayload> {
        val decrypted = VaultCrypto.decrypt(envelopeJson, password)
        if (decrypted.isFailure) {
            return Result.failure(decrypted.exceptionOrNull()!!)
        }

        return try {
            val root = JSONObject(decrypted.getOrThrow())
            val version = root.optInt("version", VAULT_VERSION)
            val exportedAt = root.optLong("exportedAt", 0L)

            val settingsObj = root.optJSONObject("settings")
            val settings = settingsObj?.let { s ->
                val themeName = s.optString("themeOption", IrisThemeOption.SYSTEM_DEFAULT.name)
                val theme = runCatching { IrisThemeOption.valueOf(themeName) }
                    .getOrDefault(IrisThemeOption.SYSTEM_DEFAULT)
                val fontSize = s.optInt("bodyFontSizeSp", 18).coerceIn(16, 22)
                val lowEnergy = s.optBoolean("lowEnergyMode", false)
                val thinking = s.optBoolean("thinkingEnabled", false)
                val apiKey = if (s.isNull("geminiApiKey")) {
                    null
                } else {
                    s.optString("geminiApiKey", "").trim().takeIf { it.isNotEmpty() }
                }
                val bridgeUrl = s.optString("wattleBridgeUrl", "").trim()
                val bridgeToken = s.optString("bridgeToken", "").trim()
                val driveAutoSave = s.optBoolean("driveAutoSaveEnabled", false)
                RestoredSettings(
                    themeOption = theme,
                    bodyFontSizeSp = fontSize,
                    lowEnergyMode = lowEnergy,
                    thinkingEnabled = thinking,
                    geminiApiKey = apiKey,
                    wattleBridgeUrl = bridgeUrl,
                    bridgeToken = bridgeToken,
                    driveAutoSaveEnabled = driveAutoSave,
                )
            }

            val chatsArray = root.optJSONArray("chats") ?: JSONArray()
            val chats = ArrayList<ArchivedChat>(chatsArray.length())
            for (i in 0 until chatsArray.length()) {
                val obj = chatsArray.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").ifBlank { continue }
                val messagesJson = obj.optJSONArray("messages")?.toString() ?: "[]"
                val messages = chatHistoryStore.decodeMessages(messagesJson)
                if (messages.isEmpty()) continue
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val updatedAt = obj.optLong("updatedAt", createdAt)
                val title = obj.optString("title", "")
                    .ifBlank { ChatHistoryStore.deriveTitle(messages) }
                val preview = obj.optString("preview", "")
                    .ifBlank { ChatHistoryStore.derivePreview(messages) }
                chats.add(
                    ArchivedChat(
                        summary = ChatSummary(
                            id = id,
                            title = title,
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                            messageCount = messages.size,
                            preview = preview,
                        ),
                        messages = messages,
                    )
                )
            }

            val memoryJson = root.optJSONArray("memory")?.toString() ?: "[]"
            val memoryItems = memoryStore.decodeItems(memoryJson)
            val quickNotesJson = root.optJSONArray("quickNotes")?.toString() ?: "[]"
            val quickNotes = QuickNoteStore.decodeNotes(quickNotesJson)
            val localRemindersJson = root.optJSONArray("localReminders")?.toString() ?: "[]"
            val localReminders = LocalReminderStore.decodeReminders(localRemindersJson)
            val aboutMeObj = root.optJSONObject("aboutMe")
            val aboutMe = aboutMeObj?.let { AboutMeStore.decodeAboutMeJson(it) }
            val savedPlacesArr = root.optJSONArray("savedPlaces")
            val savedPlaces = savedPlacesArr?.let { SavedPlacesStore.decodePlacesJson(it) }
            val flashcardDecksArr = root.optJSONArray("flashcardDecks")
            val flashcardDecks = flashcardDecksArr?.let { CalmFlashcardsStore.decodeDecksJson(it) }
            val dailyRoutinesArr = root.optJSONArray("dailyRoutines")
            val dailyRoutines = dailyRoutinesArr?.let { DailyRoutineStore.decodeRoutinesJson(it.toString()) }
            val themeComfortRaw = root.optString("themeComfortSettings", "").takeIf { it.isNotBlank() }
            val themeComfortSettings = themeComfortRaw?.let { ThemePackManager.decodeComfortSettingsJson(it) }
            Result.success(
                VaultBackupPayload(
                    version = version,
                    exportedAt = exportedAt,
                    settings = settings,
                    chats = chats,
                    memory = memoryItems,
                    quickNotes = quickNotes,
                    localReminders = localReminders,
                    aboutMe = aboutMe,
                    savedPlaces = savedPlaces,
                    flashcardDecks = flashcardDecks,
                    dailyRoutines = dailyRoutines,
                    themeComfortSettings = themeComfortSettings,
                )
            )
        } catch (e: Exception) {
            Result.failure(VaultDecryptionException("Incorrect password or corrupted backup file", e))
        }
    }

    fun applyRestore(
        payload: VaultBackupPayload,
        restoreSettings: Boolean,
        restoreChats: Boolean,
        restoreMemory: Boolean = true,
        restoreNotesAndReminders: Boolean = true,
    ): Pair<Int, Int> {
        if (restoreSettings && payload.settings != null) {
            val s = payload.settings
            securePrefs.saveTheme(s.themeOption)
            securePrefs.saveBodyFontSizeSp(s.bodyFontSizeSp)
            securePrefs.saveLowEnergyMode(s.lowEnergyMode)
            securePrefs.saveThinkingEnabled(s.thinkingEnabled)
            if (!s.geminiApiKey.isNullOrBlank()) {
                securePrefs.saveGeminiApiKey(s.geminiApiKey)
            }
            if (s.wattleBridgeUrl.isNotBlank()) {
                securePrefs.saveWattleBridgeUrl(s.wattleBridgeUrl)
            }
            if (s.bridgeToken.isNotBlank()) {
                securePrefs.saveBridgeToken(s.bridgeToken)
            }
            securePrefs.saveDriveAutoSaveEnabled(s.driveAutoSaveEnabled)
        }
        if (restoreSettings && payload.themeComfortSettings != null) {
            themePackManager.saveComfortSettings(payload.themeComfortSettings)
        }
        val restoredChats = if (restoreChats && payload.chats.isNotEmpty()) {
            chatHistoryStore.importChats(payload.chats)
        } else {
            0
        }
        val restoredMemory = if (restoreMemory && payload.memory.isNotEmpty()) {
            memoryStore.importItems(payload.memory)
        } else {
            0
        }
        if (restoreNotesAndReminders) {
            if (payload.quickNotes.isNotEmpty()) {
                quickNoteStore.importNotes(payload.quickNotes)
            }
            if (payload.localReminders.isNotEmpty()) {
                val importedCount = localReminderStore.importReminders(payload.localReminders)
                if (importedCount > 0) {
                    val now = System.currentTimeMillis()
                    payload.localReminders
                        .filter { !it.isDone && it.triggerAtMillis > now }
                        .forEach { reminder -> LocalReminderReceiver.schedule(appContext, reminder) }
                }
            }
            if (payload.aboutMe != null) {
                aboutMeStore.importFromVault(payload.aboutMe)
            }
            if (!payload.savedPlaces.isNullOrEmpty()) {
                savedPlacesStore.importFromVault(payload.savedPlaces)
            }
            if (!payload.flashcardDecks.isNullOrEmpty()) {
                calmFlashcardsStore.importFromVault(payload.flashcardDecks)
            }
            if (!payload.dailyRoutines.isNullOrEmpty()) {
                dailyRoutineStore.importFromVault(payload.dailyRoutines)
            }
        }
        return restoredChats to restoredMemory
    }

    fun createEncryptedChatBackup(
        chatId: String,
        title: String,
        messages: List<ChatMessage>,
        createdAt: Long,
        updatedAt: Long,
        password: String,
    ): String {
        val payload = JSONObject().apply {
            put("version", VAULT_VERSION)
            put("type", "iris_chat_backup")
            put("exportedAt", System.currentTimeMillis())
            put("id", chatId)
            put("title", title)
            put("createdAt", createdAt)
            put("updatedAt", updatedAt)
            put("messages", JSONArray(chatHistoryStore.encodeMessages(messages)))
        }
        return VaultCrypto.encrypt(payload.toString(), password)
    }

    fun writeToUri(uri: Uri, content: String): Result<Unit> = runCatching {
        appContext.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open destination file for writing.")
    }

    fun readFromUri(uri: Uri): Result<String> = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not open selected backup file.")
    }

    fun writeShareExportFile(fileName: String, content: String): Result<Uri> = runCatching {
        val exportsDir = File(appContext.cacheDir, EXPORTS_DIR).apply { mkdirs() }
        val target = File(exportsDir, fileName)
        target.writeText(content, Charsets.UTF_8)
        FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            target,
        )
    }

    companion object {
        private const val VAULT_VERSION = 1
        private const val EXPORTS_DIR = "exports"
        private val dateFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
        private val timestampFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

        /** Pure helper (JVM-testable): returns [secret] only when secrets are allowed in the vault. */
        fun secretForVault(secret: String?, includeSecrets: Boolean): String? =
            if (includeSecrets) secret else null

        fun vaultFileName(nowMs: Long = System.currentTimeMillis()): String {
            val date = Instant.ofEpochMilli(nowMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(dateFormatter)
            return "iris-vault-$date.irisvault"
        }

        fun extractNotesAndRemindersFromVaultJson(
            rootJson: String,
        ): Pair<List<QuickNote>, List<LocalReminder>> {
            val root = JSONObject(rootJson)
            val notesJson = root.optJSONArray("quickNotes")?.toString() ?: "[]"
            val remindersJson = root.optJSONArray("localReminders")?.toString() ?: "[]"
            return QuickNoteStore.decodeNotes(notesJson) to LocalReminderStore.decodeReminders(remindersJson)
        }

        fun chatExportFileName(title: String, extension: String): String {
            val slug = title.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(40)
                .ifBlank { "iris-chat" }
            val ext = extension.trimStart('.')
            return "$slug.$ext"
        }

        fun formatChatAsMarkdown(
            title: String,
            messages: List<ChatMessage>,
            createdAt: Long? = null,
            exportedAt: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): String {
            val sb = StringBuilder()
            sb.append("# ").append(title.ifBlank { "Iris Local Conversation" }).append("\n\n")
            if (createdAt != null && createdAt > 0L) {
                val createdStr = Instant.ofEpochMilli(createdAt)
                    .atZone(zoneId)
                    .format(timestampFormatter)
                sb.append("- **Started:** ").append(createdStr).append("\n")
            }
            val exportedStr = Instant.ofEpochMilli(exportedAt)
                .atZone(zoneId)
                .format(timestampFormatter)
            sb.append("- **Exported:** ").append(exportedStr).append("\n\n")
            sb.append("---\n\n")

            for (msg in messages) {
                val hasImage = !msg.imageFileName.isNullOrBlank()
                if (msg.text.isBlank() && !hasImage) continue
                val speaker = when (msg.role) {
                    ChatRole.USER -> "You"
                    ChatRole.ASSISTANT -> "Iris Local"
                    ChatRole.NOTICE -> "Notice"
                }
                val badge = msg.backendBadge?.takeIf { it.isNotBlank() }
                sb.append("### ").append(speaker)
                if (badge != null) {
                    sb.append(" (").append(badge).append(")")
                }
                sb.append("\n\n")
                if (hasImage) {
                    sb.append("*[Photo attached: ").append(msg.imageFileName).append("]*\n\n")
                }
                if (msg.text.isNotBlank()) {
                    sb.append(msg.text.trim()).append("\n\n")
                }
                if (msg.thoughtText.isNotBlank()) {
                    sb.append("<details>\n<summary>Internal reasoning</summary>\n\n")
                    sb.append(msg.thoughtText.trim()).append("\n\n")
                    sb.append("</details>\n\n")
                }
            }
            return sb.toString().trimEnd() + "\n"
        }
    }
}
