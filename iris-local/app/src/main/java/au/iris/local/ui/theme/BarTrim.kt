package au.iris.local.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalDensity
import au.iris.local.theme.IrisThemeId

/**
 * Card trim for the bottom navigation bar. The bar extends behind the system navigation area,
 * so the trim is drawn only above that inset and its bottom corners stay visible.
 */
@Composable
fun Modifier.irisBarTrim(): Modifier {
    val skin = LocalIrisSkin.current
    if (skin == null || !skin.isFullSkin) return this
    val id = skin.id
    val bottomInset = WindowInsets.navigationBars.getBottom(LocalDensity.current).toFloat()
    return when (id) {
        IrisThemeId.PIXAR_POP,
        IrisThemeId.FANTASY_CREATURES,
        IrisThemeId.LITTLE_VIKING,
        -> this.drawWithContent {
            drawContent()
            inset(0f, 0f, 0f, bottomInset) { drawCardTrim(id) }
        }

        else -> this
    }
}