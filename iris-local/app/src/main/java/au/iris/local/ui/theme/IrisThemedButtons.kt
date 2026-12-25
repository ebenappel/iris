package au.iris.local.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Drop-in replacements for Material Button, OutlinedButton and FilledTonalButton.
 * They render the look-tinted squishy pill. Custom colours, shape and padding are ignored on purpose.
 * Pass buttonRole = IrisButtonRole.DANGER for destructive actions.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun IrisThemedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    buttonRole: IrisButtonRole = IrisButtonRole.DEFAULT,
    isTopBar: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    IrisSquishyPillButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        isPrimary = buttonRole == IrisButtonRole.DEFAULT,
        buttonRole = buttonRole,
        isTopBar = isTopBar,
        content = content,
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun IrisThemedSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    buttonRole: IrisButtonRole = IrisButtonRole.CHANGE,
    isTopBar: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    IrisSquishyPillButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        buttonRole = buttonRole,
        isTopBar = isTopBar,
        content = content,
    )
}