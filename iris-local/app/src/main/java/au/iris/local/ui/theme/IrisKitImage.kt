package au.iris.local.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class KitNineMargins(
    val w: Int,
    val h: Int,
    val l: Int,
    val r: Int,
    val t: Int,
    val b: Int,
    val x: List<Pair<Int, Int>>,
    val y: List<Pair<Int, Int>>,
)

internal data class KitNineImage(
    val bitmap: ImageBitmap,
    val margins: KitNineMargins?,
    val centerColor: Color?,
    val middleAvgColor: Color? = null,
)

internal data class Segment1D(
    val srcStart: Int,
    val srcLen: Int,
    val dstStart: Int,
    val dstLen: Int,
)

internal object IrisKitAssets {
    private const val FOLDER = "viking_kit"
    private const val MARGINS_FILE = "$FOLDER/stretch_margins.json"
    private const val DEFAULT_MAX_DIM_PX = 1024

    @Volatile
    private var marginsCache: Map<String, KitNineMargins>? = null
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val centerColorCache = ConcurrentHashMap<String, Color>()
    private val middleAvgColorCache = ConcurrentHashMap<String, Color>()
    private val failedKeys = ConcurrentHashMap.newKeySet<String>()

    fun parseMarginsJson(jsonText: String): Map<String, KitNineMargins> {
        val root = JSONObject(jsonText)
        val out = LinkedHashMap<String, KitNineMargins>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = root.getJSONObject(key)
            val xArr = obj.optJSONArray("x")
            val yArr = obj.optJSONArray("y")
            val xRanges = buildList {
                if (xArr != null) {
                    for (i in 0 until xArr.length()) {
                        val pair = xArr.getJSONArray(i)
                        add(pair.getInt(0) to pair.getInt(1))
                    }
                }
            }
            val yRanges = buildList {
                if (yArr != null) {
                    for (i in 0 until yArr.length()) {
                        val pair = yArr.getJSONArray(i)
                        add(pair.getInt(0) to pair.getInt(1))
                    }
                }
            }
            out[key] = KitNineMargins(
                w = obj.getInt("w"),
                h = obj.getInt("h"),
                l = obj.getInt("l"),
                r = obj.getInt("r"),
                t = obj.getInt("t"),
                b = obj.getInt("b"),
                x = xRanges,
                y = yRanges,
            )
        }
        return out
    }

    private fun getMargins(context: Context): Map<String, KitNineMargins> {
        marginsCache?.let { return it }
        val parsed = runCatching {
            context.applicationContext.assets.open(MARGINS_FILE).bufferedReader().use {
                parseMarginsJson(it.readText())
            }
        }.getOrElse { emptyMap() }
        marginsCache = parsed
        return parsed
    }

    fun getCachedBitmap(kit: String, name: String): ImageBitmap? =
        bitmapCache["$kit/$name"]

    fun getCachedNineImage(context: Context, kit: String, name: String): KitNineImage? {
        val key = "$kit/$name"
        val bmp = bitmapCache[key] ?: return null
        val margins = getMargins(context)[key]
        return KitNineImage(bmp, margins, centerColorCache[key], middleAvgColorCache[key])
    }

    suspend fun loadBitmap(
        context: Context,
        kit: String,
        name: String,
        maxDimPx: Int = DEFAULT_MAX_DIM_PX,
    ): ImageBitmap? {
        val key = "$kit/$name"
        bitmapCache[key]?.let { return it }
        if (failedKeys.contains(key)) return null
        return withContext(Dispatchers.IO) {
            bitmapCache[key]?.let { return@withContext it }
            val loaded = runCatching {
                val assets = context.applicationContext.assets
                val path = "$FOLDER/$key.png"
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > maxDimPx) {
                    sample *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            }.getOrNull()
            if (loaded != null) {
                bitmapCache[key] = loaded
                runCatching {
                    val pm = loaded.toPixelMap()
                    centerColorCache[key] = pm[pm.width / 2, pm.height / 2]
                    val y = pm.height / 2
                    val xStart = (pm.width * 0.30f).roundToInt().coerceIn(0, pm.width - 1)
                    val xEnd = (pm.width * 0.70f).roundToInt().coerceIn(xStart, pm.width - 1)
                    var rSum = 0f
                    var gSum = 0f
                    var bSum = 0f
                    var count = 0
                    for (x in xStart..xEnd) {
                        val c = pm[x, y]
                        rSum += c.red
                        gSum += c.green
                        bSum += c.blue
                        count++
                    }
                    if (count > 0) {
                        middleAvgColorCache[key] = Color(rSum / count, gSum / count, bSum / count, 1f)
                    }
                }
            } else {
                failedKeys.add(key)
            }
            loaded
        }
    }

    suspend fun loadNineImage(
        context: Context,
        kit: String,
        name: String,
        maxDimPx: Int = DEFAULT_MAX_DIM_PX,
    ): KitNineImage? {
        val bmp = loadBitmap(context, kit, name, maxDimPx) ?: return null
        val key = "$kit/$name"
        val margins = getMargins(context)[key]
        return KitNineImage(bmp, margins, centerColorCache[key], middleAvgColorCache[key])
    }

    /**
     * Splits a 1D source axis of length [srcTotal] into fixed and stretchable segments
     * matching [stretchRanges], mapping them onto a destination axis of length [dstTotal].
     */
    fun computeSegments(
        srcTotal: Int,
        dstTotal: Int,
        stretchRanges: List<Pair<Int, Int>>,
    ): List<Segment1D> {
        if (srcTotal <= 0 || dstTotal <= 0) return emptyList()
        if (stretchRanges.isEmpty()) {
            return listOf(Segment1D(0, srcTotal, 0, dstTotal))
        }

        val sorted = stretchRanges
            .map { (s, e) -> s.coerceIn(0, srcTotal) to e.coerceIn(0, srcTotal) }
            .filter { (s, e) -> e > s }
            .sortedBy { it.first }

        if (sorted.isEmpty()) {
            return listOf(Segment1D(0, srcTotal, 0, dstTotal))
        }

        val rawParts = ArrayList<Triple<Int, Int, Boolean>>(sorted.size * 2 + 1)
        var cursor = 0
        for ((s, e) in sorted) {
            if (s > cursor) rawParts.add(Triple(cursor, s - cursor, false))
            rawParts.add(Triple(s, e - s, true))
            cursor = e
        }
        if (cursor < srcTotal) {
            rawParts.add(Triple(cursor, srcTotal - cursor, false))
        }

        val totalFixedSrc = rawParts.filter { !it.third }.sumOf { it.second }
        val totalStretchSrc = rawParts.filter { it.third }.sumOf { it.second }

        val result = ArrayList<Segment1D>(rawParts.size)
        var dstCursor = 0

        if (dstTotal <= totalFixedSrc || totalStretchSrc <= 0) {
            // Destination is smaller than fixed corners: scale fixed parts proportionally, collapse stretch.
            val denom = if (totalFixedSrc > 0) totalFixedSrc else srcTotal
            var accFixed = 0
            rawParts.forEachIndexed { index, (srcStart, srcLen, isStretch) ->
                val dstLen = if (isStretch && totalFixedSrc > 0) {
                    0
                } else if (index == rawParts.lastIndex) {
                    dstTotal - dstCursor
                } else {
                    accFixed += srcLen
                    val targetEnd = (accFixed.toLong() * dstTotal / denom).toInt()
                    (targetEnd - dstCursor).coerceAtLeast(0)
                }
                if (srcLen > 0 && dstLen > 0) {
                    result.add(Segment1D(srcStart, srcLen, dstCursor, dstLen))
                }
                dstCursor += dstLen
            }
        } else {
            val stretchDstTotal = dstTotal - totalFixedSrc
            var accStretch = 0
            var stretchCursor = 0
            val lastStretchIndex = rawParts.indexOfLast { it.third }
            rawParts.forEachIndexed { index, (srcStart, srcLen, isStretch) ->
                val dstLen = if (!isStretch) {
                    srcLen
                } else if (index == lastStretchIndex) {
                    stretchDstTotal - stretchCursor
                } else {
                    accStretch += srcLen
                    val targetStretchEnd = (accStretch.toLong() * stretchDstTotal / totalStretchSrc).toInt()
                    (targetStretchEnd - stretchCursor).coerceAtLeast(0)
                }
                if (isStretch) stretchCursor += dstLen
                if (srcLen > 0 && dstLen > 0) {
                    result.add(Segment1D(srcStart, srcLen, dstCursor, dstLen))
                }
                dstCursor += dstLen
            }
        }
        return result
    }
}

@Composable
internal fun rememberKitBitmap(
    kit: String?,
    name: String,
    maxDimPx: Int = 1024,
): ImageBitmap? {
    val context = LocalContext.current
    val initial = if (kit != null) IrisKitAssets.getCachedBitmap(kit, name) else null
    val state by produceState(initialValue = initial, kit, name, maxDimPx) {
        value = if (kit == null) null else IrisKitAssets.loadBitmap(context, kit, name, maxDimPx)
    }
    return state
}

@Composable
internal fun rememberKitNineImage(
    kit: String?,
    name: String,
    maxDimPx: Int = 1024,
): KitNineImage? {
    val context = LocalContext.current
    val initial = if (kit != null) IrisKitAssets.getCachedNineImage(context, kit, name) else null
    val state by produceState(initialValue = initial, kit, name, maxDimPx) {
        value = if (kit == null) null else IrisKitAssets.loadNineImage(context, kit, name, maxDimPx)
    }
    return state
}

/**
 * Draws a [KitNineImage] onto the full [DrawScope] bounds using its stretch_margins segments.
 */
internal fun DrawScope.drawKitNineImage(
    kitImage: KitNineImage,
    colorFilter: ColorFilter? = null,
    alpha: Float = 1f,
) {
    val bmp = kitImage.bitmap
    val dstW = size.width.roundToInt()
    val dstH = size.height.roundToInt()
    if (dstW <= 0 || dstH <= 0 || bmp.width <= 0 || bmp.height <= 0) return

    val margins = kitImage.margins
    if (margins == null || margins.w <= 0 || margins.h <= 0) {
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(dstW, dstH),
            alpha = alpha,
            colorFilter = colorFilter,
        )
        return
    }

    val scaleX = bmp.width.toFloat() / margins.w.toFloat()
    val scaleY = bmp.height.toFloat() / margins.h.toFloat()
    val scaledX = margins.x.map { (s, e) ->
        (s * scaleX).roundToInt() to (e * scaleX).roundToInt()
    }
    val scaledY = margins.y.map { (s, e) ->
        (s * scaleY).roundToInt() to (e * scaleY).roundToInt()
    }

    val xSegs = IrisKitAssets.computeSegments(bmp.width, dstW, scaledX)
    val ySegs = IrisKitAssets.computeSegments(bmp.height, dstH, scaledY)

    for (ys in ySegs) {
        for (xs in xSegs) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(xs.srcStart, ys.srcStart),
                srcSize = IntSize(xs.srcLen, ys.srcLen),
                dstOffset = IntOffset(xs.dstStart, ys.dstStart),
                dstSize = IntSize(xs.dstLen, ys.dstLen),
                alpha = alpha,
                colorFilter = colorFilter,
            )
        }
    }
}

/** Multiplies [roleColor] channel-by-channel by [imageColor] (matching BlendMode.Modulate). */
internal fun modulateColor(roleColor: Color, imageColor: Color): Color = Color(
    red = (roleColor.red * imageColor.red).coerceIn(0f, 1f),
    green = (roleColor.green * imageColor.green).coerceIn(0f, 1f),
    blue = (roleColor.blue * imageColor.blue).coerceIn(0f, 1f),
    alpha = (roleColor.alpha * imageColor.alpha).coerceIn(0f, 1f),
)

/** WCAG 2.1 contrast ratio between two opaque/composited colours. */
internal fun contrastRatio(a: Color, b: Color): Double {
    val l1 = a.luminance().toDouble()
    val l2 = b.luminance().toDouble()
    val bright = maxOf(l1, l2)
    val dark = minOf(l1, l2)
    return (bright + 0.05) / (dark + 0.05)
}

/**
 * Keeps [preferred] when its contrast against [background] is >= [minRatio],
 * otherwise picks dark ink or white depending on whichever has higher contrast.
 */
internal fun ensureContrast(
    preferred: Color,
    background: Color,
    minRatio: Double = 4.5,
): Color {
    if (contrastRatio(preferred, background) >= minRatio) return preferred
    val dark = Color(0xFF181410)
    return if (contrastRatio(dark, background) >= contrastRatio(Color.White, background)) {
        dark
    } else {
        Color.White
    }
}
