package au.iris.local.studio

import android.graphics.Bitmap
import kotlin.math.roundToInt

data class PassportCropRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Pure-Kotlin helper computing a centred 35:45 (7:9) Australian passport crop rectangle.
 */
fun computePassportCropRect(
    imageWidth: Int,
    imageHeight: Int,
): PassportCropRect {
    require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive." }
    val targetRatio = 35.0 / 45.0
    val currentRatio = imageWidth.toDouble() / imageHeight.toDouble()
    return if (currentRatio > targetRatio) {
        val cropW = (imageHeight * targetRatio).roundToInt().coerceIn(1, imageWidth)
        val left = (imageWidth - cropW) / 2
        PassportCropRect(left = left, top = 0, right = left + cropW, bottom = imageHeight)
    } else {
        val cropH = (imageWidth / targetRatio).roundToInt().coerceIn(1, imageHeight)
        val top = (imageHeight - cropH) / 2
        PassportCropRect(left = 0, top = top, right = imageWidth, bottom = top + cropH)
    }
}

object StudioPassportHelper {
    const val DFAT_COMPLIANCE_NOTE =
        "Guide only (35–40 × 45–50 mm, head 32–36 mm). Official Australian passport photos must be unedited and printed on 200+ gsm glossy dye-sublimation paper — check passports.gov.au before printing."

    /**
     * Crops [bitmap] cleanly to the 35:45 aspect ratio WITHOUT applying any beauty or retouching filters.
     */
    fun cropToPassportRatio(bitmap: Bitmap): Bitmap {
        val rect = computePassportCropRect(bitmap.width, bitmap.height)
        return Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.width, rect.height)
    }
}
