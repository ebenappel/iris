package au.iris.local.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ChipColors
import androidx.compose.material3.ChipElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Drop-in replacement for Material AssistChip.
 * Renders the look-tinted squishy pill. Custom colours, shape and border are ignored on purpose.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun IrisThemedAssistChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape? = null,
    colors: ChipColors? = null,
    elevation: ChipElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    IrisSquishyPillButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        buttonRole = IrisButtonRole.CHANGE,
        kitAssetName = "chip",
        content = {
            leadingIcon?.invoke()
            label()
            trailingIcon?.invoke()
        },
    )
}