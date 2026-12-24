package au.iris.local.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import au.iris.local.theme.IrisThemeId

/**
 * Bottom navigation icon. On the three full skins the standard icon sits on a themed badge:
 * a candy bubble (Pixar Pop), an iron plate with rivets (Little Viking) or a gold-ringed
 * mint disc with a sparkle (Fantasy Creatures). Other themes show the plain icon.
 */
@Composable
fun IrisNavIcon(icon: ImageVector, contentDescription: String) {
    val skin = LocalIrisSkin.current
    val id: IrisThemeId? = if (skin != null && skin.isFullSkin) skin.id else null
    val kit = if (id == IrisThemeId.LITTLE_VIKING) {
        IrisLooks.lookFor(id, IrisSkinState.backgroundLook(id.name))?.kit
    } else {
        null
    }
    val kitIconName = kitNavIconName(contentDescription)
    val kitBitmap = if (kit != null && kitIconName != null) {
        rememberKitBitmap(kit, kitIconName, maxDimPx = 512)
    } else {
        null
    }
    if (kitBitmap != null) {
        Image(
            bitmap = kitBitmap,
            contentDescription = contentDescription,
            modifier = Modifier.size(30.dp),
            contentScale = ContentScale.Fit,
        )
        return
    }
    when (id) {
        IrisThemeId.PIXAR_POP,
        IrisThemeId.FANTASY_CREATURES,
        IrisThemeId.LITTLE_VIKING,
        -> Box(
            modifier = Modifier
                .size(30.dp)
                .drawBehind { drawNavBadge(id) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, modifier = Modifier.size(22.dp))
        }

        else -> Icon(icon, contentDescription)
    }
}

private fun DrawScope.drawNavBadge(id: IrisThemeId?) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val half = size.minDimension / 2f
    val sw = 1.5f.dp.toPx()
    when (id) {
        IrisThemeId.PIXAR_POP -> {
            drawCircle(Color(0xFFFFD6E4).copy(alpha = 0.85f), half, c)
            drawCircle(Color.White, half - sw / 2f, c, style = Stroke(width = sw))
            drawCircle(Color(0xFF8FD9D2), 3.dp.toPx(), Offset(size.width - 4.dp.toPx(), 4.dp.toPx()))
        }

        IrisThemeId.LITTLE_VIKING -> {
            val r = CornerRadius(7.dp.toPx())
            drawRoundRect(Color(0xFFD9C8AA).copy(alpha = 0.90f), cornerRadius = r)
            drawRoundRect(
                color = Color(0xFF8F949A),
                topLeft = Offset(sw / 2f, sw / 2f),
                size = Size(size.width - sw, size.height - sw),
                cornerRadius = r,
                style = Stroke(width = sw * 1.4f),
            )
            val pad = 4.5f.dp.toPx()
            listOf(
                Offset(pad, pad),
                Offset(size.width - pad, pad),
                Offset(pad, size.height - pad),
                Offset(size.width - pad, size.height - pad),
            ).forEach { drawCircle(Color(0xFF6B6F76), 1.3f.dp.toPx(), it) }
        }

        IrisThemeId.FANTASY_CREATURES -> {
            val gold = Color(0xFFF2B93B)
            drawCircle(Color(0xFFD7F0E0).copy(alpha = 0.85f), half, c)
            drawCircle(gold, half - sw / 2f, c, style = Stroke(width = sw))
            val spark = Offset(size.width - 4.dp.toPx(), 4.dp.toPx())
            drawCircle(gold, 2.5f.dp.toPx(), spark)
            drawCircle(Color.White, 1f.dp.toPx(), spark)
        }

        else -> Unit
    }
}

private fun kitNavIconName(contentDescription: String): String? = when {
    contentDescription.equals("Today", ignoreCase = true) -> "icon_today"
    contentDescription.equals("Talk", ignoreCase = true) -> "icon_talk"
    contentDescription.equals("Studio", ignoreCase = true) -> "icon_studio"
    contentDescription.equals("Model", ignoreCase = true) ||
        contentDescription.startsWith("Model", ignoreCase = true) -> "icon_model"
    contentDescription.equals("Support", ignoreCase = true) -> "icon_support"
    contentDescription.equals("Settings", ignoreCase = true) -> "icon_settings"
    else -> null
}