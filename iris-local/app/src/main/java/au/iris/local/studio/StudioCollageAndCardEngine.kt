package au.iris.local.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

enum class StudioCardTemplate(
    val label: String,
    val defaultTitle: String,
    val backgroundColor: Int,
    val borderColor: Int,
    val textColor: Int,
) {
    BIRTHDAY(
        label = "Birthday",
        defaultTitle = "Happy Birthday",
        backgroundColor = Color.rgb(252, 246, 238),
        borderColor = Color.rgb(198, 134, 96),
        textColor = Color.rgb(58, 42, 34),
    ),
    THANK_YOU(
        label = "Thank You",
        defaultTitle = "Thank You",
        backgroundColor = Color.rgb(241, 247, 244),
        borderColor = Color.rgb(88, 136, 115),
        textColor = Color.rgb(34, 54, 46),
    ),
    APPOINTMENT_INFO(
        label = "Appointment Info",
        defaultTitle = "Appointment Reminder",
        backgroundColor = Color.rgb(241, 245, 251),
        borderColor = Color.rgb(79, 116, 168),
        textColor = Color.rgb(29, 45, 68),
    ),
    CAPTION_FRAME(
        label = "Caption Frame",
        defaultTitle = "",
        backgroundColor = Color.rgb(250, 249, 246),
        borderColor = Color.rgb(168, 162, 152),
        textColor = Color.rgb(42, 40, 38),
    ),
}

object StudioCollageAndCardEngine {
    private const val CANVAS_SIZE = 1600
    private const val SIDE_BY_SIDE_WIDTH = 1800
    private const val SIDE_BY_SIDE_HEIGHT = 1000
    private const val MARGIN = 36f

    /**
     * Renders a 2-photo side-by-side or 4-photo 2x2 grid collage with calm margins.
     */
    fun createCollage(bitmaps: List<Bitmap>, twoByTwo: Boolean): Bitmap {
        val safeList = bitmaps.take(if (twoByTwo) 4 else 2)
        require(safeList.isNotEmpty()) { "Pick at least one photo for a collage." }

        return if (!twoByTwo) {
            val out = Bitmap.createBitmap(SIDE_BY_SIDE_WIDTH, SIDE_BY_SIDE_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.rgb(246, 244, 240))
            val slotW = (SIDE_BY_SIDE_WIDTH - MARGIN * 3f) / 2f
            val slotH = SIDE_BY_SIDE_HEIGHT - MARGIN * 2f
            safeList.forEachIndexed { idx, bmp ->
                val left = MARGIN + idx * (slotW + MARGIN)
                drawCenterCropped(canvas, bmp, RectF(left, MARGIN, left + slotW, MARGIN + slotH))
            }
            out
        } else {
            val out = Bitmap.createBitmap(CANVAS_SIZE, CANVAS_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.rgb(246, 244, 240))
            val cell = (CANVAS_SIZE - MARGIN * 3f) / 2f
            safeList.forEachIndexed { idx, bmp ->
                val col = idx % 2
                val row = idx / 2
                val left = MARGIN + col * (cell + MARGIN)
                val top = MARGIN + row * (cell + MARGIN)
                drawCenterCropped(canvas, bmp, RectF(left, top, left + cell, top + cell))
            }
            out
        }
    }

    /**
     * Renders a calm border, title, and readable message onto a copy of [bitmap].
     */
    fun renderCardOrFrame(
        bitmap: Bitmap,
        template: StudioCardTemplate,
        title: String,
        message: String,
    ): Bitmap {
        val width = 1400
        val photoHeight = 960
        val footerHeight = 320
        val height = photoHeight + footerHeight + 96
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(template.backgroundColor)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.borderColor
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRect(24f, 24f, width - 24f, height - 24f, borderPaint)

        val photoRect = RectF(56f, 56f, width - 56f, 56f + photoHeight)
        drawCenterCropped(canvas, bitmap, photoRect)

        val resolvedTitle = title.trim().ifEmpty { template.defaultTitle }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.textColor
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.textColor
            textSize = 38f
            typeface = Typeface.DEFAULT
            textAlign = Paint.Align.CENTER
        }

        var textY = photoRect.bottom + 82f
        if (resolvedTitle.isNotEmpty()) {
            canvas.drawText(resolvedTitle, width / 2f, textY, titlePaint)
            textY += 64f
        }
        val cleanMsg = message.trim()
        if (cleanMsg.isNotEmpty()) {
            val lines = wrapText(cleanMsg, bodyPaint, maxWidth = width - 160f).take(3)
            for (line in lines) {
                canvas.drawText(line, width / 2f, textY, bodyPaint)
                textY += 50f
            }
        }
        return out
    }

    private fun drawCenterCropped(canvas: Canvas, bitmap: Bitmap, dst: RectF) {
        val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val srcRect = if (srcRatio > dstRatio) {
            val targetW = (bitmap.height * dstRatio).toInt().coerceIn(1, bitmap.width)
            val xOff = (bitmap.width - targetW) / 2
            Rect(xOff, 0, xOff + targetW, bitmap.height)
        } else {
            val targetH = (bitmap.width / dstRatio).toInt().coerceIn(1, bitmap.height)
            val yOff = (bitmap.height - targetH) / 2
            Rect(0, yOff, bitmap.width, yOff + targetH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, srcRect, dst, paint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder(words.first())
        for (word in words.drop(1)) {
            val candidate = "${current} $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        lines.add(current.toString())
        return lines
    }
}
