package au.iris.local.companion

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import au.iris.local.theme.IrisThemeId
import java.io.File

/**
 * Companion characters drawn in-app on a Compose Canvas. Each one reuses the existing
 * hand-drawn character of the theme named in [drawingTheme]. Nothing is downloaded.
 */
enum class CompanionAvatarId(val label: String, val drawingTheme: IrisThemeId) {
    CALM_ORB("Calm Orb", IrisThemeId.CALM),
    MARSHMALLOW("Marshmallow", IrisThemeId.PIXAR_POP),
    VIKING_BUDDY("Viking Buddy", IrisThemeId.LITTLE_VIKING),
    BABY_DRAGON("Baby Dragon", IrisThemeId.FANTASY_CREATURES),
    LANTERN_CREATURE("Lantern Creature", IrisThemeId.STORYBOOK),
    CAPE_SPRITE("Cape Sprite", IrisThemeId.COMIC_POP),
    CRESCENT_STAR("Crescent Star", IrisThemeId.NIGHT_SKY),
    TURTLE_BUDDY("Turtle Buddy", IrisThemeId.NATURE),
}

/**
 * Plain-text format for the saved choice. null means "Match theme".
 * Anything missing, blank or unrecognised decodes to null.
 */
object CompanionAvatarCodec {
    const val MATCH_THEME = "MATCH_THEME"

    fun encode(id: CompanionAvatarId?): String = id?.name ?: MATCH_THEME

    fun decode(raw: String?): CompanionAvatarId? {
        val text = raw?.trim().orEmpty()
        return CompanionAvatarId.entries.firstOrNull { it.name == text }
    }
}

/**
 * Local, private store for the companion character choice, independent of the active theme.
 * Saved in the app's private files directory; it is not part of the vault backup.
 */
object CompanionAvatarPrefs {
    private const val FILE_NAME = "iris_companion_avatar.txt"

    private var loaded = false
    private var choice: CompanionAvatarId? = null
    private var version by mutableStateOf(0)

    fun current(context: Context): CompanionAvatarId? {
        if (version < 0) return null
        if (!loaded) {
            choice = readSaved(context)
            loaded = true
        }
        return choice
    }

    fun select(context: Context, id: CompanionAvatarId?) {
        choice = id
        loaded = true
        version += 1
        runCatching { writeSaved(context, id) }
    }

    fun drawingThemeFor(context: Context, themeId: IrisThemeId): IrisThemeId =
        current(context)?.drawingTheme ?: themeId

    fun titleFor(context: Context, themeId: IrisThemeId): String =
        current(context)?.let { "${it.label} Companion" } ?: "${themeId.displayName} Companion"

    private fun fileFor(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)

    private fun readSaved(context: Context): CompanionAvatarId? = runCatching {
        val file = fileFor(context)
        if (file.exists()) CompanionAvatarCodec.decode(file.readText(Charsets.UTF_8)) else null
    }.getOrNull()

    private fun writeSaved(context: Context, id: CompanionAvatarId?) {
        val file = fileFor(context)
        val temp = File(file.parentFile, "$FILE_NAME.tmp")
        temp.writeText(CompanionAvatarCodec.encode(id), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(CompanionAvatarCodec.encode(id), Charsets.UTF_8)
            temp.delete()
        }
    }
}
