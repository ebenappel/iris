package au.iris.local.theme

import android.content.Context
import au.iris.local.companion.Companion3dConfig
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class InstalledThemePackInfo(
    val themeId: IrisThemeId,
    val installed: Boolean,
    val verified: Boolean,
    val sha256Hex: String?,
    val sizeBytes: Long,
)

/**
 * Optional themes are compiled into the app. The "pack" file written here is a small local
 * unlock marker generated from built-in colours. Its SHA-256 is a consistency check on that
 * marker, not proof of a download or an integrity guarantee. Nothing is fetched over the network.
 */
class ThemePackManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val prefsJsonFile = File(appContext.filesDir, "iris_theme_prefs.json")
    private val packsDir = File(appContext.filesDir, "packs/themes")

    fun loadComfortSettings(): IrisThemeComfortSettings {
        val raw = if (prefsJsonFile.exists()) {
            runCatching { prefsJsonFile.readText(Charsets.UTF_8) }.getOrNull()
        } else {
            prefs.getString(KEY_SETTINGS_JSON, null)
        }
        val parsed = decodeComfortSettingsJson(raw)
        // Always default 3D Companion Experiment to enabled = false on startup/restore.
        val safeParsed = parsed.copy(
            companion3dConfig = parsed.companion3dConfig.copy(enabled = false),
        )
        // If active theme is an optional pack that is no longer installed, fall back safely to Calm.
        return if (safeParsed.activeTheme.isOptionalPack && !isPackInstalledAndVerified(safeParsed.activeTheme)) {
            safeParsed.copy(activeTheme = IrisThemeId.CALM)
        } else {
            safeParsed
        }
    }

    fun saveComfortSettings(settings: IrisThemeComfortSettings) {
        val normalized = settings.normalized()
        val json = encodeComfortSettingsJson(normalized)
        prefs.edit().putString(KEY_SETTINGS_JSON, json).apply()
        runCatching {
            prefsJsonFile.parentFile?.mkdirs()
            prefsJsonFile.writeText(json, Charsets.UTF_8)
        }
    }

    fun revertToCalm(): IrisThemeComfortSettings {
        val updated = loadComfortSettings().copy(activeTheme = IrisThemeId.CALM)
        saveComfortSettings(updated)
        return updated
    }

    fun packFileFor(themeId: IrisThemeId): File {
        val packId = themeId.name.lowercase()
        return File(packsDir, "$packId.json")
    }

    fun isPackInstalledAndVerified(themeId: IrisThemeId): Boolean {
        if (!themeId.isOptionalPack) return true
        val file = packFileFor(themeId)
        if (!file.exists()) return false
        return verifyPackFile(file, themeId)
    }

    fun listOptionalPackStatuses(): List<InstalledThemePackInfo> {
        return IrisThemeCatalog.optionalPacks.map { id ->
            val file = packFileFor(id)
            if (!file.exists()) {
                InstalledThemePackInfo(
                    themeId = id,
                    installed = false,
                    verified = false,
                    sha256Hex = null,
                    sizeBytes = 0L,
                )
            } else {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                val verified = bytes != null && verifyPackPayloadBytes(bytes, id)
                InstalledThemePackInfo(
                    themeId = id,
                    installed = true,
                    verified = verified,
                    sha256Hex = bytes?.let(::computeSha256Hex),
                    sizeBytes = file.length(),
                )
            }
        }
    }

    fun installOptionalPack(themeId: IrisThemeId): Result<InstalledThemePackInfo> {
        if (!themeId.isOptionalPack) {
            return Result.success(
                InstalledThemePackInfo(
                    themeId = themeId,
                    installed = true,
                    verified = true,
                    sha256Hex = null,
                    sizeBytes = 0L,
                )
            )
        }
        return runCatching {
            packsDir.mkdirs()
            val payloadBytes = buildPackPayloadBytes(themeId)
            val digest = computeSha256Hex(payloadBytes)
            val file = packFileFor(themeId)
            file.writeBytes(payloadBytes)
            check(verifyPackPayloadBytes(payloadBytes, themeId)) {
                "SHA-256 verification failed for ${themeId.displayName}"
            }
            InstalledThemePackInfo(
                themeId = themeId,
                installed = true,
                verified = true,
                sha256Hex = digest,
                sizeBytes = file.length(),
            )
        }
    }

    fun removeOptionalPack(themeId: IrisThemeId): IrisThemeComfortSettings {
        if (themeId.isOptionalPack) {
            val file = packFileFor(themeId)
            if (file.exists()) {
                file.delete()
            }
        }
        val current = loadComfortSettings()
        return if (current.activeTheme == themeId) {
            val reverted = current.copy(activeTheme = IrisThemeId.CALM)
            saveComfortSettings(reverted)
            reverted
        } else {
            current
        }
    }

    companion object {
        private const val PREFS_NAME = "iris_theme_prefs"
        private const val KEY_SETTINGS_JSON = "comfort_settings_json"

        fun computeSha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(((b.toInt() ushr 4) and 0xF).toString(16))
                sb.append((b.toInt() and 0xF).toString(16))
            }
            return sb.toString()
        }

        fun buildPackPayloadBytes(themeId: IrisThemeId): ByteArray {
            val spec = IrisThemeCatalog.specFor(themeId)
            val coreJson = JSONObject().apply {
                put("packId", themeId.name.lowercase())
                put("displayName", spec.displayName)
                put("surface", spec.surface)
                put("primary", spec.primary)
                put("buttonContainer", spec.buttonContainer)
                put("sceneryType", spec.sceneryType.name)
                put("estimatedPackSizeMb", spec.estimatedPackSizeMb)
            }.toString()
            val expectedSha = computeSha256Hex(coreJson.toByteArray(Charsets.UTF_8))
            val envelope = JSONObject().apply {
                put("packId", themeId.name.lowercase())
                put("core", coreJson)
                put("sha256", expectedSha)
            }.toString()
            return envelope.toByteArray(Charsets.UTF_8)
        }

        fun verifyPackPayloadBytes(bytes: ByteArray, expectedTheme: IrisThemeId): Boolean {
            return runCatching {
                val root = JSONObject(String(bytes, Charsets.UTF_8))
                val packId = root.optString("packId", "")
                val core = root.optString("core", "")
                val sha = root.optString("sha256", "")
                if (packId != expectedTheme.name.lowercase() || core.isBlank() || sha.isBlank()) {
                    return false
                }
                val actualSha = computeSha256Hex(core.toByteArray(Charsets.UTF_8))
                actualSha.equals(sha, ignoreCase = true)
            }.getOrDefault(false)
        }

        fun verifyPackFile(file: File, expectedTheme: IrisThemeId): Boolean {
            if (!file.exists()) return false
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: return false
            return verifyPackPayloadBytes(bytes, expectedTheme)
        }

        fun encodeComfortSettingsJson(settings: IrisThemeComfortSettings): String {
            val norm = settings.normalized()
            return JSONObject().apply {
                put("activeTheme", norm.activeTheme.name)
                put("animationLevel", norm.animationLevel.name)
                put("cartoonIntensity", norm.cartoonIntensity.toDouble())
                put("companionVisible", norm.companionVisible)
                put("companionSilenced", norm.companionSilenced)
                put("littleVikingAuroraNight", norm.littleVikingAuroraNight)
                put("natureAmbientSoundEnabled", norm.natureAmbientSoundEnabled)
                put(
                    "companion3d",
                    JSONObject().apply {
                        put("enabled", norm.companion3dConfig.enabled)
                        put("experimentalNoticeAccepted", norm.companion3dConfig.experimentalNoticeAccepted)
                        if (!norm.companion3dConfig.customGlbPackPath.isNullOrBlank()) {
                            put("customGlbPackPath", norm.companion3dConfig.customGlbPackPath)
                        }
                        put("estimatedActiveRamMb", norm.companion3dConfig.estimatedActiveRamMb)
                    },
                )
            }.toString()
        }

        fun decodeComfortSettingsJson(raw: String?): IrisThemeComfortSettings {
            if (raw.isNullOrBlank()) return IrisThemeComfortSettings()
            return runCatching {
                val obj = JSONObject(raw)
                val theme = runCatching {
                    IrisThemeId.valueOf(obj.optString("activeTheme", IrisThemeId.CALM.name))
                }.getOrDefault(IrisThemeId.CALM)
                val anim = runCatching {
                    AnimationLevel.valueOf(obj.optString("animationLevel", AnimationLevel.GENTLE.name))
                }.getOrDefault(AnimationLevel.GENTLE)
                val intensity = obj.optDouble("cartoonIntensity", 0.7).toFloat().coerceIn(0f, 1f)
                val c3dObj = obj.optJSONObject("companion3d")
                val c3dConfig = Companion3dConfig(
                    enabled = c3dObj?.optBoolean("enabled", false) ?: false,
                    experimentalNoticeAccepted = c3dObj?.optBoolean("experimentalNoticeAccepted", false) ?: false,
                    customGlbPackPath = c3dObj?.optString("customGlbPackPath", "")?.takeIf { it.isNotBlank() },
                    estimatedActiveRamMb = c3dObj?.optLong("estimatedActiveRamMb", 220L) ?: 220L,
                )
                IrisThemeComfortSettings(
                    activeTheme = theme,
                    animationLevel = anim,
                    cartoonIntensity = intensity,
                    companionVisible = obj.optBoolean("companionVisible", true),
                    companionSilenced = obj.optBoolean("companionSilenced", false),
                    littleVikingAuroraNight = obj.optBoolean("littleVikingAuroraNight", false),
                    natureAmbientSoundEnabled = obj.optBoolean("natureAmbientSoundEnabled", false),
                    companion3dConfig = c3dConfig,
                )
            }.getOrDefault(IrisThemeComfortSettings())
        }
    }
}
