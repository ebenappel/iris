package au.iris.local.companion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import au.iris.local.theme.IrisThemeId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Decorated backing ring behind the companion character, drawn before the character itself.
 * Pixar Pop: soft white disc with a teal and pink ring. Little Viking: red shield with a metal rim and rivets.
 * Fantasy Creatures: pale mint disc with a gold ring and sparkles. Other themes draw nothing.
 */
internal fun DrawScope.drawCompanionRing(
    theme: IrisThemeId,
    kit: String? = null,
    kitBitmap: ImageBitmap? = null,
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension * 0.46f
    val stroke = size.minDimension * 0.04f
    when (theme) {
        IrisThemeId.PIXAR_POP -> {
            drawCircle(Color.White.copy(alpha = 0.40f), r, c)
            drawCircle(Color(0xFF8FD9D2), r, c, style = Stroke(width = stroke))
            drawCircle(Color(0xFFFFB6CE), r - stroke * 1.6f, c, style = Stroke(width = stroke * 0.5f))
        }

        IrisThemeId.LITTLE_VIKING -> {
            if (kit != null && kitBitmap != null && kitBitmap.width > 0 && kitBitmap.height > 0) {
                val side = (r * 2f).roundToInt().coerceAtLeast(1)
                drawImage(
                    image = kitBitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(kitBitmap.width, kitBitmap.height),
                    dstOffset = IntOffset((c.x - side / 2f).roundToInt(), (c.y - side / 2f).roundToInt()),
                    dstSize = IntSize(side, side),
                )
            } else {
                drawCircle(Color(0xFFB8452E).copy(alpha = 0.90f), r, c)
                drawCircle(Color(0xFF8F949A), r, c, style = Stroke(width = stroke * 1.3f))
                for (i in 0 until 4) {
                    val angle = (i * PI / 2.0 + PI / 4.0).toFloat()
                    val spot = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)
                    drawCircle(Color(0xFFD5D8DC), stroke * 0.5f, spot)
                }
            }
        }

        IrisThemeId.FANTASY_CREATURES -> {
            val gold = Color(0xFFF2B93B)
            drawCircle(Color(0xFFD7F0E0).copy(alpha = 0.65f), r, c)
            drawCircle(gold, r, c, style = Stroke(width = stroke))
            for (i in 0 until 4) {
                val angle = (i * PI / 2.0 + PI / 4.0).toFloat()
                val spot = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)
                drawCircle(gold, stroke * 0.7f, spot)
                drawCircle(Color.White.copy(alpha = 0.9f), stroke * 0.3f, spot)
            }
        }

        else -> Unit
    }
}