package au.iris.local.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Squishy replacement for the Material Switch. On a full skin the track takes its tint
 * from the chosen look (same source as IrisSquishyPillButton); otherwise it uses theme colours.
 */
@Composable
fun IrisSquishySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val skin = LocalIrisSkin.current
    val look = if (skin != null && skin.isFullSkin) {
        IrisLooks.lookFor(skin.id, IrisSkinState.backgroundLook(skin.id.name))
    } else {
        null
    }
    val onFill: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DEFAULT, true)) else MaterialTheme.colorScheme.primary
    val offFill: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DEFAULT, false)) else MaterialTheme.colorScheme.surfaceVariant
    val chosen = if (checked) onFill else offFill
    val fill = if (enabled) chosen else chosen.copy(alpha = 0.45f)
    val edge = lerp(fill, Color.Black, 0.28f)
    val travel by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "squishySwitchThumb",
    )
    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .then(toggleModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(fill, Color.White, 0.22f),
                            fill,
                            lerp(fill, Color.Black, 0.10f),
                        ),
                    ),
                )
                .border(1.5.dp, edge, CircleShape)
                .padding(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = travel)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE8E8E8))))
                    .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape),
            )
        }
    }
}