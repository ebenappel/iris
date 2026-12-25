package au.iris.local.ui.theme

import androidx.compose.runtime.Composable
import au.iris.local.theme.IrisThemeId

enum class IrisButtonRole { DEFAULT, SILENCE, HIDE, CHANGE, PRIMARY, CHIP, DANGER }

data class IrisLook(
    val name: String,
    val silence: Long,
    val silenceText: Long,
    val hide: Long,
    val hideText: Long,
    val change: Long,
    val changeText: Long,
    val primary: Long,
    val kit: String? = null,
) {
    fun fillFor(role: IrisButtonRole, isPrimary: Boolean): Long = when {
        isPrimary || role == IrisButtonRole.PRIMARY -> primary
        role == IrisButtonRole.SILENCE -> silence
        role == IrisButtonRole.HIDE -> hide
        role == IrisButtonRole.CHIP -> hide
        role == IrisButtonRole.DANGER -> 0xFFF4C7C3
        else -> change
    }

    fun textFor(role: IrisButtonRole, isPrimary: Boolean): Long = when {
        isPrimary || role == IrisButtonRole.PRIMARY -> 0xFFFFFFFF
        role == IrisButtonRole.SILENCE -> silenceText
        role == IrisButtonRole.HIDE -> hideText
        role == IrisButtonRole.CHIP -> hideText
        role == IrisButtonRole.DANGER -> 0xFF8A1C1C
        else -> changeText
    }
}

/** Nine looks matching the reference mockups. Look index 0, 1, 2 matches background picture 1, 2, 3. */
object IrisLooks {
    private val pixarPop = listOf(
        IrisLook("Pastel Beats", 0xFFD3E6F5, 0xFF3D5A80, 0xFFFDDCC9, 0xFFB5532D, 0xFFCDEDE2, 0xFF2F7A5E, 0xFFFC8B95),
        IrisLook("Dreamy Clouds", 0xFFD4DBF3, 0xFF4A4A9A, 0xFFFAE4D1, 0xFFB5603A, 0xFFE3D6EF, 0xFF6B4FA3, 0xFF9493D7),
        IrisLook("Pastel Meadow", 0xFFD2ECE9, 0xFF2F6F6A, 0xFFFADCD2, 0xFFB5524A, 0xFFD1E9D4, 0xFF3E7A45, 0xFF7CC6BB),
    )

    private val littleViking = listOf(
        IrisLook("Nordic Cabin", 0xFF95C7BC, 0xFF1F4F4A, 0xFFE99C73, 0xFF7A2E18, 0xFFDAB07C, 0xFF5A3A1A, 0xFF2A6865, kit = "wood"),
        IrisLook("Northern Lights", 0xFF399192, 0xFFFFFFFF, 0xFF4B547D, 0xFFFFFFFF, 0xFF9DE8C4, 0xFF1E5A45, 0xFF248F80, kit = "frost"),
        IrisLook("Snowy Village", 0xFFB77948, 0xFFFFFFFF, 0xFFEEB287, 0xFF6B3217, 0xFFF6ECDA, 0xFF5A3A1A, 0xFFA75D30, kit = "birch"),
    )

    private val fantasyCreatures = listOf(
        IrisLook("Enchanted Forest", 0xFFC7E8E7, 0xFF2D6A6A, 0xFFFCD7BB, 0xFFA9502B, 0xFFC4E5B5, 0xFF3A6E2F, 0xFF339467),
        IrisLook("Starry Twilight", 0xFF444E83, 0xFFFFFFFF, 0xFF9D7FB2, 0xFFFFFFFF, 0xFF7398C4, 0xFFFFFFFF, 0xFF464B90),
        IrisLook("Cherry Blossom", 0xFFFBCDD0, 0xFF8B2E4A, 0xFFFBDCC7, 0xFFA5622F, 0xFFD6E2C0, 0xFF4B7A33, 0xFFED8091),
    )

    fun lookFor(id: IrisThemeId, index: Int): IrisLook? {
        val list = when (id) {
            IrisThemeId.PIXAR_POP -> pixarPop
            IrisThemeId.LITTLE_VIKING -> littleViking
            IrisThemeId.FANTASY_CREATURES -> fantasyCreatures
            else -> return null
        }
        return list.getOrNull(index) ?: list.firstOrNull()
    }
}

internal fun isKitLook(themeId: IrisThemeId, lookIndex: Int): Boolean =
    IrisLooks.lookFor(themeId, lookIndex)?.kit != null

internal fun shouldStackKitButtonRow(kitLookActive: Boolean): Boolean = kitLookActive

@Composable
internal fun isKitLookActive(): Boolean {
    val skin = LocalIrisSkin.current
    return skin != null && skin.isFullSkin &&
        isKitLook(skin.id, IrisSkinState.backgroundLook(skin.id.name))
}