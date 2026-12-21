package au.iris.local.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import au.iris.local.theme.BackgroundDetail
import au.iris.local.theme.IrisBackgroundPictures
import au.iris.local.theme.IrisSceneryType
import au.iris.local.theme.IrisSkinTokens
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalIrisSkin = staticCompositionLocalOf<IrisSkinTokens?> { null }

/** Saved "Background detail" setting (Off to Full) and the chosen picture per theme. Default detail is Medium. */
object IrisSkinState {
    private const val PREFS = "iris_theme_skin"
    private const val KEY = "background_detail"
    private const val LOOK_PREFIX = "background_look_"

    var backgroundDetail by mutableStateOf(BackgroundDetail.MEDIUM)
        private set

    private val looks = mutableStateMapOf<String, Int>()

    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        backgroundDetail = BackgroundDetail.fromName(prefs.getString(KEY, null))
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(LOOK_PREFIX) && value is Int) {
                looks[key.removePrefix(LOOK_PREFIX)] = value
            }
        }
    }

    fun setBackgroundDetail(context: Context, detail: BackgroundDetail) {
        backgroundDetail = detail
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, detail.name)
            .apply()
    }

    /** Index (0, 1 or 2) of the chosen background picture for a theme. Default is the first. */
    fun backgroundLook(themeKey: String): Int = looks[themeKey] ?: 0

    fun setBackgroundLook(context: Context, themeKey: String, index: Int) {
        looks[themeKey] = index
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(LOOK_PREFIX + themeKey, index)
            .apply()
    }
}

/** Loads one background picture from assets, scaled down so it never holds more memory than needed. */
private suspend fun loadBackgroundPicture(context: Context, file: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val assets = context.applicationContext.assets
            val path = IrisBackgroundPictures.FOLDER + "/" + file
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
        }.getOrNull()
    }

/** Backdrop behind every screen of a full skin: the chosen picture, or drawn scenery if the picture cannot load. */
@Composable
fun IrisSkinBackdrop(
    tokens: IrisSkinTokens,
    detail: BackgroundDetail,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val files = IrisBackgroundPictures.filesFor(tokens.scenery)
    val file = files.getOrNull(IrisSkinState.backgroundLook(tokens.id.name)) ?: files.firstOrNull()
    val picture by produceState(initialValue = Pair(false, null as ImageBitmap?), file) {
        value = if (file == null) {
            Pair(true, null)
        } else {
            Pair(true, loadBackgroundPicture(context, file))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(tokens.backdropTop), Color(tokens.backdropBottom)),
                ),
            ),
    ) {
        val strength = detail.decorationAlpha
        if (strength > 0f) {
            val bitmap = picture.second
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = (0.3f + 0.7f * strength).coerceIn(0f, 1f),
                    modifier = Modifier.matchParentSize(),
                )
            } else if (picture.first) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawSkinScenery(tokens.scenery, strength)
                }
            }
        }
        content()
    }
}

private fun Color.scaled(f: Float): Color = copy(alpha = (alpha * f).coerceIn(0f, 1f))

private fun DrawScope.rollingHill(baseY: Float, amp: Float, shift: Float, color: Color) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(0f, h)
        lineTo(0f, baseY + amp * shift)
        cubicTo(w * 0.22f, baseY - amp, w * 0.42f, baseY + amp, w * 0.62f, baseY - amp * 0.3f)
        cubicTo(w * 0.78f, baseY - amp * 0.9f, w * 0.90f, baseY + amp * 0.4f, w, baseY - amp * shift)
        lineTo(w, h)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.cloud(cx: Float, cy: Float, r: Float, color: Color) {
    drawCircle(color, r, Offset(cx, cy))
    drawCircle(color, r * 0.8f, Offset(cx - r * 1.0f, cy + r * 0.25f))
    drawCircle(color, r * 0.85f, Offset(cx + r * 1.0f, cy + r * 0.2f))
    drawCircle(color, r * 0.6f, Offset(cx + r * 1.8f, cy + r * 0.4f))
}

private fun DrawScope.sparkle(cx: Float, cy: Float, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r * 0.25f, cy - r * 0.25f)
        lineTo(cx + r, cy)
        lineTo(cx + r * 0.25f, cy + r * 0.25f)
        lineTo(cx, cy + r)
        lineTo(cx - r * 0.25f, cy + r * 0.25f)
        lineTo(cx - r, cy)
        lineTo(cx - r * 0.25f, cy - r * 0.25f)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.mountain(left: Float, right: Float, baseY: Float, peakX: Float, peakY: Float, color: Color) {
    val p = Path().apply {
        moveTo(left, baseY)
        lineTo(peakX, peakY)
        lineTo(right, baseY)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.tree(x: Float, baseY: Float, height: Float, trunk: Color, leaves: Color) {
    val tw = height * 0.10f
    drawRect(trunk, Offset(x - tw / 2f, baseY - height * 0.4f), Size(tw, height * 0.4f))
    drawCircle(leaves, height * 0.28f, Offset(x, baseY - height * 0.62f))
    drawCircle(leaves, height * 0.22f, Offset(x - height * 0.2f, baseY - height * 0.48f))
    drawCircle(leaves, height * 0.22f, Offset(x + height * 0.2f, baseY - height * 0.48f))
    drawCircle(leaves, height * 0.20f, Offset(x, baseY - height * 0.85f))
}

private fun DrawScope.drawSkinScenery(scenery: IrisSceneryType, strength: Float) {
    val w = size.width
    val h = size.height
    val far: Color
    val mid: Color
    val near: Color
    val accent: Color
    when (scenery) {
        IrisSceneryType.CANDY_PATH -> {
            far = Color(0xFFFFA8C5).copy(alpha = 0.55f * strength)
            mid = Color(0xFF6FD3CB).copy(alpha = 0.60f * strength)
            near = Color(0xFFA98BEA).copy(alpha = 0.75f * strength)
            accent = Color(0xFFFFC857).copy(alpha = 0.90f * strength)
        }

        IrisSceneryType.VIKING_FJORDS -> {
            far = Color(0xFF8FAFD3).copy(alpha = 0.55f * strength)
            mid = Color(0xFF5F86B3).copy(alpha = 0.60f * strength)
            near = Color(0xFF6B4A30).copy(alpha = 0.80f * strength)
            accent = Color(0xFFE5A530).copy(alpha = 0.90f * strength)
        }

        else -> {
            far = Color(0xFF63B896).copy(alpha = 0.50f * strength)
            mid = Color(0xFF3A8A74).copy(alpha = 0.60f * strength)
            near = Color(0xFF7B5EA7).copy(alpha = 0.75f * strength)
            accent = Color(0xFFF2B93B).copy(alpha = 0.90f * strength)
        }
    }
    when (scenery) {
        IrisSceneryType.CANDY_PATH -> {
            drawCircle(accent, w * 0.14f, Offset(w * 0.82f, h * 0.09f))
            cloud(w * 0.20f, h * 0.07f, w * 0.07f, far)
            cloud(w * 0.70f, h * 0.26f, w * 0.05f, far)
            cloud(w * 0.10f, h * 0.40f, w * 0.045f, far)
            rollingHill(h * 0.80f, h * 0.035f, 1f, far)
            rollingHill(h * 0.86f, h * 0.030f, -1f, mid)
            val path = Path().apply {
                moveTo(w * 0.40f, h)
                cubicTo(w * 0.30f, h * 0.94f, w * 0.62f, h * 0.90f, w * 0.52f, h * 0.84f)
                lineTo(w * 0.58f, h * 0.84f)
                cubicTo(w * 0.68f, h * 0.90f, w * 0.40f, h * 0.95f, w * 0.52f, h)
                close()
            }
            drawPath(path, accent)
            for (i in 0..3) {
                val x = w * (0.12f + 0.22f * i)
                val y = h * (0.90f + 0.02f * (i % 2))
                drawRect(near, Offset(x - w * 0.004f, y), Size(w * 0.008f, h * 0.07f))
                drawCircle(near, w * 0.03f, Offset(x, y))
                drawCircle(accent, w * 0.016f, Offset(x, y))
            }
            sparkle(w * 0.30f, h * 0.20f, w * 0.03f, accent)
            sparkle(w * 0.88f, h * 0.45f, w * 0.025f, accent)
            sparkle(w * 0.06f, h * 0.68f, w * 0.022f, accent)
            sparkle(w * 0.78f, h * 0.72f, w * 0.02f, accent)
        }

        IrisSceneryType.VIKING_FJORDS -> {
            drawCircle(accent, w * 0.12f, Offset(w * 0.80f, h * 0.10f))
            mountain(-w * 0.1f, w * 0.60f, h * 0.78f, w * 0.22f, h * 0.50f, far)
            mountain(w * 0.30f, w * 1.10f, h * 0.78f, w * 0.78f, h * 0.44f, far)
            mountain(w * 0.10f, w * 0.80f, h * 0.82f, w * 0.48f, h * 0.60f, mid)
            drawRect(mid, Offset(0f, h * 0.80f), Size(w, h * 0.20f))
            for (i in 0..5) {
                val y = h * (0.84f + 0.025f * i)
                val x0 = w * (0.05f + 0.07f * (i % 3))
                drawLine(far, Offset(x0, y), Offset(x0 + w * 0.30f, y), h * 0.002f, StrokeCap.Round)
                drawLine(far, Offset(w * 0.60f - x0, y + h * 0.01f), Offset(w * 0.92f - x0, y + h * 0.01f), h * 0.002f, StrokeCap.Round)
            }
            val hull = Path().apply {
                moveTo(w * 0.52f, h * 0.775f)
                lineTo(w * 0.80f, h * 0.775f)
                lineTo(w * 0.83f, h * 0.745f)
                lineTo(w * 0.78f, h * 0.805f)
                lineTo(w * 0.56f, h * 0.805f)
                lineTo(w * 0.49f, h * 0.745f)
                close()
            }
            drawPath(hull, near)
            drawLine(near, Offset(w * 0.66f, h * 0.775f), Offset(w * 0.66f, h * 0.68f), w * 0.006f, StrokeCap.Round)
            val sail = Path().apply {
                moveTo(w * 0.66f, h * 0.685f)
                lineTo(w * 0.76f, h * 0.700f)
                lineTo(w * 0.66f, h * 0.760f)
                close()
            }
            drawPath(sail, accent)
        }

        IrisSceneryType.ENCHANTED_GLADE -> {
            drawCircle(accent.scaled(0.45f), w * 0.15f, Offset(w * 0.85f, h * 0.09f))
            drawCircle(accent, w * 0.07f, Offset(w * 0.85f, h * 0.09f))
            rollingHill(h * 0.84f, h * 0.03f, 1f, far)
            tree(w * 0.07f, h * 0.90f, h * 0.30f, near, mid)
            tree(w * 0.93f, h * 0.88f, h * 0.26f, near, mid)
            tree(w * 0.20f, h * 0.92f, h * 0.18f, near, mid)
            rollingHill(h * 0.92f, h * 0.02f, -1f, mid)
            for (i in 0..2) {
                val x = w * (0.40f + 0.12f * i)
                val y = h * (0.93f + 0.015f * (i % 2))
                val cap = w * (0.035f + 0.01f * (i % 2))
                drawRect(far, Offset(x - cap * 0.2f, y), Size(cap * 0.4f, h * 0.035f))
                drawArc(near, 180f, 180f, true, Offset(x - cap, y - cap * 0.8f), Size(cap * 2f, cap * 1.6f))
            }
            val flies = listOf(
                0.20f to 0.18f, 0.64f to 0.30f, 0.12f to 0.52f, 0.82f to 0.60f,
                0.46f to 0.72f, 0.30f to 0.40f, 0.72f to 0.82f,
            )
            for ((fx, fy) in flies) {
                drawCircle(accent.scaled(0.5f), w * 0.022f, Offset(w * fx, h * fy))
                drawCircle(accent, w * 0.008f, Offset(w * fx, h * fy))
            }
        }

        else -> Unit
    }
}

/** Calm, mostly opaque panel for text blocks, bubbles and forms on a full skin. */
@Composable
fun IrisScrim(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tokens = LocalIrisSkin.current
    val color = if (tokens != null && tokens.isFullSkin) {
        MaterialTheme.colorScheme.surface.copy(alpha = tokens.scrimAlpha)
    } else {
        Color.Transparent
    }
    Surface(
        modifier = modifier,
        color = color,
        shape = MaterialTheme.shapes.medium,
        content = content,
    )
}

/** Off / Low / Medium / Full slider for decoration behind every screen, plus the picture picker on full skins. */
@Composable
fun BackgroundDetailControl(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val detail = IrisSkinState.backgroundDetail
    val tokens = LocalIrisSkin.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Background detail: ${detail.label}",
            style = MaterialTheme.typography.bodyMedium,
        )
        Slider(
            value = detail.ordinal.toFloat(),
            onValueChange = { value ->
                val index = value.roundToInt().coerceIn(0, BackgroundDetail.entries.size - 1)
                IrisSkinState.setBackgroundDetail(context, BackgroundDetail.entries[index])
            },
            valueRange = 0f..(BackgroundDetail.entries.size - 1).toFloat(),
            steps = BackgroundDetail.entries.size - 2,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (tokens != null && tokens.isFullSkin) {
            val files = IrisBackgroundPictures.filesFor(tokens.scenery)
            if (files.isNotEmpty()) {
                val selected = IrisSkinState.backgroundLook(tokens.id.name).coerceIn(0, files.size - 1)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Background picture: ${selected + 1} of ${files.size}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    files.indices.forEach { i ->
                        val buttonModifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Background picture ${i + 1}" }
                        val choose = { IrisSkinState.setBackgroundLook(context, tokens.id.name, i) }
                        if (i == selected) {
                            IrisThemedButton(onClick = choose, modifier = buttonModifier) {
                                Text("${i + 1}")
                            }
                        } else {
                            IrisThemedSecondaryButton(onClick = choose, modifier = buttonModifier) {
                                Text("${i + 1}")
                            }
                        }
                    }
                }
            }
        }
    }
}
