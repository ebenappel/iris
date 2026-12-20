package au.iris.local.ui.theme

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import au.iris.local.theme.BackgroundDetail
import au.iris.local.theme.IrisSceneryType
import au.iris.local.theme.IrisSkinTokens
import kotlin.math.roundToInt

val LocalIrisSkin = staticCompositionLocalOf<IrisSkinTokens?> { null }

/** Saved "Background detail" setting (Off to Full). Default is Medium. */
object IrisSkinState {
    private const val PREFS = "iris_theme_skin"
    private const val KEY = "background_detail"

    var backgroundDetail by mutableStateOf(BackgroundDetail.MEDIUM)
        private set

    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val saved = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
        backgroundDetail = BackgroundDetail.fromName(saved)
    }

    fun setBackgroundDetail(context: Context, detail: BackgroundDetail) {
        backgroundDetail = detail
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, detail.name)
            .apply()
    }
}

/** Gradient backdrop with soft, static decoration. Used behind every screen of a full skin. */
@Composable
fun IrisSkinBackdrop(
    tokens: IrisSkinTokens,
    detail: BackgroundDetail,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(tokens.backdropTop), Color(tokens.backdropBottom)),
                ),
            ),
    ) {
        val alpha = tokens.decorationMaxAlpha * detail.decorationAlpha
        if (alpha > 0f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawSkinDecoration(tokens.scenery, Color(tokens.decorationColor).copy(alpha = alpha))
            }
        }
        content()
    }
}

private fun DrawScope.drawSkinDecoration(scenery: IrisSceneryType, color: Color) {
    val w = size.width
    val h = size.height
    when (scenery) {
        IrisSceneryType.CANDY_PATH -> {
            drawCircle(color, w * 0.30f, Offset(w * 0.95f, h * 0.06f))
            drawCircle(color, w * 0.22f, Offset(w * 0.02f, h * 0.55f))
            drawCircle(color, w * 0.16f, Offset(w * 0.90f, h * 0.88f))
        }

        IrisSceneryType.VIKING_FJORDS -> {
            drawCircle(color, w * 0.16f, Offset(w * 0.84f, h * 0.10f))
            val hills = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.90f)
                lineTo(w * 0.28f, h * 0.80f)
                lineTo(w * 0.52f, h * 0.90f)
                lineTo(w * 0.78f, h * 0.78f)
                lineTo(w, h * 0.88f)
                lineTo(w, h)
                close()
            }
            drawPath(hills, color)
        }

        IrisSceneryType.ENCHANTED_GLADE -> {
            drawCircle(color, w * 0.26f, Offset(w * 0.92f, h * 0.08f))
            drawCircle(color, w * 0.012f, Offset(w * 0.20f, h * 0.18f))
            drawCircle(color, w * 0.010f, Offset(w * 0.64f, h * 0.30f))
            drawCircle(color, w * 0.014f, Offset(w * 0.10f, h * 0.72f))
            drawCircle(color, w * 0.010f, Offset(w * 0.80f, h * 0.66f))
            drawCircle(color, w * 0.012f, Offset(w * 0.42f, h * 0.92f))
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

/** Off / Low / Medium / Full slider for decoration behind every screen. */
@Composable
fun BackgroundDetailControl(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val detail = IrisSkinState.backgroundDetail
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
        )
    }
}
