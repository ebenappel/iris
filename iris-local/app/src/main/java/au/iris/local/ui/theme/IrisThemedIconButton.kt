package au.iris.local.ui.theme

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.IconButtonColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Drop-in replacement for Material FilledTonalIconButton.
 * Renders the look-tinted squishy pill. Custom colours and shape are ignored on purpose.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun IrisThemedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: IconButtonColors? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    IrisSquishyPillButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        buttonRole = IrisButtonRole.CHANGE,
        isIconOnly = true,
        content = { content() },
    )
}