package au.iris.local.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import au.iris.local.theme.IrisThemeId

/**
 * Corner ornaments for standard cards: candy dots on the stitched edge (Pixar Pop),
 * iron corner brackets (Little Viking) and small vine curls (Fantasy Creatures).
 */
internal fun DrawScope.drawCardOrnaments(id: IrisThemeId) {
    val w = size.width
    val h = size.height
    when (id) {
        IrisThemeId.PIXAR_POP -> {
            val pink = Color(0xFFFF9EBF).copy(alpha = 0.9f)
            val teal = Color(0xFF7FD6CC).copy(alpha = 0.9f)
            val x = 26.dp.toPx()
            val y = 6.dp.toPx()
            val r = 3.5f.dp.toPx()
            val dots = listOf(
                Offset(x, y) to pink,
                Offset(w - x, y) to teal,
                Offset(x, h - y) to teal,
                Offset(w - x, h - y) to pink,
            )
            dots.forEach { (spot, color) ->
                drawCircle(color, r, spot)
                drawCircle(Color.White.copy(alpha = 0.85f), r * 0.35f, spot - Offset(r * 0.25f, r * 0.25f))
            }
        }

        IrisThemeId.LITTLE_VIKING -> {
            val iron = Color(0xFF6B6F76).copy(alpha = 0.85f)
            val inset = 4.dp.toPx()
            val len = 16.dp.toPx()
            val sw = 2.5f.dp.toPx()
            listOf(
                Triple(inset, inset, 1f to 1f),
                Triple(w - inset, inset, -1f to 1f),
                Triple(inset, h - inset, 1f to -1f),
                Triple(w - inset, h - inset, -1f to -1f),
            ).forEach { (cx, cy, dir) ->
                drawLine(iron, Offset(cx, cy), Offset(cx + dir.first * len, cy), sw, StrokeCap.Square)
                drawLine(iron, Offset(cx, cy), Offset(cx, cy + dir.second * len), sw, StrokeCap.Square)
            }
        }

        IrisThemeId.FANTASY_CREATURES -> {
            val vine = Color(0xFF6DBE8C).copy(alpha = 0.75f)
            val box = 12.dp.toPx()
            val off = 15.dp.toPx()
            val style = Stroke(width = 1.5f.dp.toPx(), cap = StrokeCap.Round)
            listOf(
                Offset(off, off),
                Offset(w - off - box, off),
                Offset(off, h - off - box),
                Offset(w - off - box, h - off - box),
            ).forEachIndexed { i, topLeft ->
                drawArc(
                    color = vine,
                    startAngle = 200f + 90f * i,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(box, box),
                    style = style,
                )
            }
        }

        else -> Unit
    }
}