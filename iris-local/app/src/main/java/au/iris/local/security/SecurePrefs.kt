package au.iris.local.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import au.iris.local.ui.theme.IrisThemeOption

data class UserPreferences(
    val themeOption: IrisThemeOption = IrisThemeOption.SYSTEM_DEFAULT,
    val bodyFontSizeSp: Int = 18,
    val lowEnergyMode: Boolean = false,
    val thinkingEnabled: Boolean = false,
    val hasGeminiKey: Boolean = false,
    val geminiKeyPreview: String? = null,
    val wattleBridgeUrl: String = "",
    val bridgeToken: String = "",
    val driveAutoSaveEnabled: Boolean = false,
    val autoReadRepliesAloud: Boolean = false,
    val preferGpuBackend: Boolean = true,
    val hfZeroGpuSpaceUrl: String = "",
    val hasPollinationsKey: Boolean = false,
    val allowHfZeroGpuUpload: Boolean = false,
    val allowPollinationsUpload: Boolean = false,
    val irisPaused: Boolean = false,
    val alwaysAllowActionKeys: Set<String> = emptySet(),
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val dailySuggestionCap: Int = 3,
    val embeddingModelPath: String = "",
    val watchQuickActionsEnabled: Boolean = false,
)

class SecurePrefs(context: Context) {
    private val appContext = context.applicationContext

    private val regularPrefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_GENERAL, Context.MODE_PRIVATE)

    private val encryptedPrefs: SharedPreferences by lazy {
        createEncryptedPrefs()
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_SECURE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Exception) {
            // Recover gracefully if Keystore key was invalidated after restore/reinstall
            appContext.deleteSharedPreferences(PREFS_SECURE)
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_SECURE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
    }

    fun loadPreferences(): UserPreferences {
        val themeName = regularPrefs.getString(KEY_THEME, IrisThemeOption.SYSTEM_DEFAULT.name)
        val theme = runCatching { IrisThemeOption.valueOf(themeName ?: "") }
            .getOrDefault(IrisThemeOption.SYSTEM_DEFAULT)
        val fontSize = regularPrefs.getInt(KEY_FONT_SIZE_SP, 18).coerceIn(16, 22)
        val lowEnergy = regularPrefs.getBoolean(KEY_LOW_ENERGY, false)
        val thinking = regularPrefs.getBoolean(KEY_THINKING, false)
        val keyPreview = getGeminiApiKeyPreview()
        val hasKey = keyPreview != null
        val bridgeUrl = regularPrefs.getString(KEY_WATTLE_BRIDGE_URL, "").orEmpty().trim()
        val bridgeToken = getBridgeToken().orEmpty()
        val driveAutoSave = regularPrefs.getBoolean(KEY_DRIVE_AUTO_SAVE, false)
        val autoReadReplies = regularPrefs.getBoolean(KEY_AUTO_READ_REPLIES, false)
        val preferGpuBackend = regularPrefs.getBoolean(KEY_PREFER_GPU_BACKEND, true)
        val hfZeroGpuSpaceUrl = regularPrefs.getString(KEY_HF_ZEROGPU_SPACE_URL, "").orEmpty().trim()
        val hasPollinationsKey = getPollinationsApiKey() != null
        val allowHfZeroGpuUpload = regularPrefs.getBoolean(KEY_ALLOW_HF_ZEROGPU_UPLOAD, false)
        val allowPollinationsUpload = regularPrefs.getBoolean(KEY_ALLOW_POLLINATIONS_UPLOAD, false)
        val irisPaused = regularPrefs.getBoolean(KEY_IRIS_PAUSED, false)
        val alwaysAllowActionKeys = regularPrefs.getStringSet(KEY_ALWAYS_ALLOW_KEYS, emptySet())
            ?.toSet()
            .orEmpty()
        val quietHoursStartHour = regularPrefs.getInt(KEY_QUIET_HOURS_START, 22).coerceIn(0, 23)
        val quietHoursEndHour = regularPrefs.getInt(KEY_QUIET_HOURS_END, 7).coerceIn(0, 23)
        val dailySuggestionCap = regularPrefs.getInt(KEY_DAILY_SUGGESTION_CAP, 3).coerceIn(0, 10)
        val embeddingModelPath = regularPrefs.getString(KEY_EMBEDDING_MODEL_PATH, "").orEmpty().trim()
        val watchQuickActionsEnabled = regularPrefs.getBoolean(KEY_WATCH_QUICK_ACTIONS, false)
        return UserPreferences(
            themeOption = theme,
            bodyFontSizeSp = fontSize,
            lowEnergyMode = lowEnergy,
            thinkingEnabled = thinking,
            hasGeminiKey = hasKey,
            geminiKeyPreview = keyPreview,
            wattleBridgeUrl = bridgeUrl,
            bridgeToken = bridgeToken,
            driveAutoSaveEnabled = driveAutoSave,
            autoReadRepliesAloud = autoReadReplies,
            preferGpuBackend = preferGpuBackend,
            hfZeroGpuSpaceUrl = hfZeroGpuSpaceUrl,
            hasPollinationsKey = hasPollinationsKey,
            allowHfZeroGpuUpload = allowHfZeroGpuUpload,
            allowPollinationsUpload = allowPollinationsUpload,
            irisPaused = irisPaused,
            alwaysAllowActionKeys = alwaysAllowActionKeys,
            quietHoursStartHour = quietHoursStartHour,
            quietHoursEndHour = quietHoursEndHour,
            dailySuggestionCap = dailySuggestionCap,
            embeddingModelPath = embeddingModelPath,
            watchQuickActionsEnabled = watchQuickActionsEnabled,
        )
    }

    fun saveTheme(option: IrisThemeOption) {
        regularPrefs.edit().putString(KEY_THEME, option.name).apply()
    }

    fun saveBodyFontSizeSp(sizeSp: Int) {
        regularPrefs.edit().putInt(KEY_FONT_SIZE_SP, sizeSp.coerceIn(16, 22)).apply()
    }

    fun saveLowEnergyMode(enabled: Boolean) {
        regularPrefs.edit().putBoolean(KEY_LOW_ENERGY, enabled).apply()
    }

    fun saveThinkingEnabled(enabled: Boolean) {
        regularPrefs.edit().putBoolean(KEY_THINKING, enabled).apply()
    }

    fun saveWattleBridgeUrl(url: String) {
        regularPrefs.edit().putString(KEY_WATTLE_BRIDGE_URL, url.trim()).apply()
    }

    fun getBridgeToken(): String? {
        return try {
            encryptedPrefs.getString(KEY_BRIDGE_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun saveBridgeToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) {
            encryptedPrefs.edit().remove(KEY_BRIDGE_TOKEN).apply()
        } else {
            encryptedPrefs.edit().putString(KEY_BRIDGE_TOKEN, cleaned).apply()
        }
    }

    fun saveDriveAutoSaveEnabled(enabled: Boolean) {
        regularPrefs.edit().putBoolean(KEY_DRIVE_AUTO_SAVE, enabled).apply()
    }

    fun saveAutoReadRepliesAloud(enabled: Boolean) {
        regularPrefs.edit().putBoolean(KEY_AUTO_READ_REPLIES, enabled).apply()
    }

    fun savePreferGpuBackend(preferGpu: Boolean) {
        regularPrefs.edit().putBoolean(KEY_PREFER_GPU_BACKEND, preferGpu).apply()
    }

    fun getGeminiApiKey(): String? {
        return try {
            encryptedPrefs.getString(KEY_GEMINI_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun getGeminiApiKeyPreview(): String? {
        val key = getGeminiApiKey() ?: return null
        return if (key.length > 8) {
            "${key.take(4)}...${key.takeLast(4)}"
        } else {
            "••••"
        }
    }

    fun saveGeminiApiKey(apiKey: String?) {
        val cleaned = apiKey?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            encryptedPrefs.edit().remove(KEY_GEMINI_API_KEY).apply()
        } else {
            encryptedPrefs.edit().putString(KEY_GEMINI_API_KEY, cleaned).apply()
        }
    }

    fun getHfZeroGpuSpaceUrl(): String =
        regularPrefs.getString(KEY_HF_ZEROGPU_SPACE_URL, "").orEmpty().trim()

    fun saveHfZeroGpuSpaceUrl(url: String) {
        regularPrefs.edit().putString(KEY_HF_ZEROGPU_SPACE_URL, url.trim()).apply()
    }

    fun getPollinationsApiKey(): String? {
        return try {
            encryptedPrefs.getString(KEY_POLLINATIONS_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun savePollinationsApiKey(apiKey: String?) {
        val cleaned = apiKey?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            encryptedPrefs.edit().remove(KEY_POLLINATIONS_API_KEY).apply()
        } else {
            encryptedPrefs.edit().putString(KEY_POLLINATIONS_API_KEY, cleaned).apply()
        }
    }

    fun saveAllowHfZeroGpuUpload(allow: Boolean) {
        regularPrefs.edit().putBoolean(KEY_ALLOW_HF_ZEROGPU_UPLOAD, allow).apply()
    }

    fun saveAllowPollinationsUpload(allow: Boolean) {
        regularPrefs.edit().putBoolean(KEY_ALLOW_POLLINATIONS_UPLOAD, allow).apply()
    }

    fun saveIrisPaused(paused: Boolean) {
        regularPrefs.edit().putBoolean(KEY_IRIS_PAUSED, paused).apply()
    }

    fun saveAlwaysAllowActionKeys(keys: Set<String>) {
        regularPrefs.edit().putStringSet(KEY_ALWAYS_ALLOW_KEYS, HashSet(keys)).apply()
    }

    fun saveQuietHours(startHour: Int, endHour: Int) {
        regularPrefs.edit()
            .putInt(KEY_QUIET_HOURS_START, startHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_HOURS_END, endHour.coerceIn(0, 23))
            .apply()
    }

    fun saveDailySuggestionCap(cap: Int) {
        regularPrefs.edit().putInt(KEY_DAILY_SUGGESTION_CAP, cap.coerceIn(0, 10)).apply()
    }

    fun saveEmbeddingModelPath(path: String) {
        regularPrefs.edit().putString(KEY_EMBEDDING_MODEL_PATH, path.trim()).apply()
    }

    fun saveWatchQuickActionsEnabled(enabled: Boolean) {
        regularPrefs.edit().putBoolean(KEY_WATCH_QUICK_ACTIONS, enabled).apply()
    }

    fun loadWalkthroughProgressRaw(): String? =
        regularPrefs.getString(KEY_WALKTHROUGH_PROGRESS, null)

    fun saveWalkthroughProgressRaw(raw: String?) {
        val cleaned = raw?.trim().orEmpty()
        regularPrefs.edit().apply {
            if (cleaned.isEmpty()) remove(KEY_WALKTHROUGH_PROGRESS)
            else putString(KEY_WALKTHROUGH_PROGRESS, cleaned)
        }.apply()
    }

    companion object {
        private const val PREFS_GENERAL = "iris_local_prefs"
        private const val PREFS_SECURE = "iris_local_secure_prefs"
        private const val KEY_THEME = "theme_option"
        private const val KEY_FONT_SIZE_SP = "body_font_size_sp"
        private const val KEY_LOW_ENERGY = "low_energy_mode"
        private const val KEY_THINKING = "thinking_enabled"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_WATTLE_BRIDGE_URL = "wattle_bridge_url"
        private const val KEY_BRIDGE_TOKEN = "wattle_bridge_token"
        private const val KEY_DRIVE_AUTO_SAVE = "drive_auto_save_enabled"
        private const val KEY_AUTO_READ_REPLIES = "auto_read_replies_aloud"
        private const val KEY_PREFER_GPU_BACKEND = "prefer_gpu_backend"
        private const val KEY_HF_ZEROGPU_SPACE_URL = "hf_zerogpu_space_url"
        private const val KEY_POLLINATIONS_API_KEY = "pollinations_api_key"
        private const val KEY_ALLOW_HF_ZEROGPU_UPLOAD = "allow_hf_zerogpu_upload"
        private const val KEY_ALLOW_POLLINATIONS_UPLOAD = "allow_pollinations_upload"
        private const val KEY_IRIS_PAUSED = "iris_paused"
        private const val KEY_ALWAYS_ALLOW_KEYS = "always_allow_action_keys"
        private const val KEY_QUIET_HOURS_START = "quiet_hours_start_hour"
        private const val KEY_QUIET_HOURS_END = "quiet_hours_end_hour"
        private const val KEY_DAILY_SUGGESTION_CAP = "daily_suggestion_cap"
        private const val KEY_EMBEDDING_MODEL_PATH = "embedding_model_path"
        private const val KEY_WATCH_QUICK_ACTIONS = "watch_quick_actions_enabled"
        private const val KEY_WALKTHROUGH_PROGRESS = "walkthrough_progress_v1"
    }
}
