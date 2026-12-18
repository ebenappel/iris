package au.iris.local.studio

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

enum class AccessibilityPreviewMode(
    val label: String,
    val description: String,
) {
    NORMAL("Normal", "Original Studio colours"),
    HIGH_CONTRAST("High contrast", "Stronger contrast for clearer detail"),
    DEUTERANOPIA("Deuteranopia", "Red-green (green-weak) colour-vision preview"),
    PROTANOPIA("Protanopia", "Red-green (red-weak) colour-vision preview"),
}

object StudioAccessibilityPreview {
    fun colorFilterFor(mode: AccessibilityPreviewMode): ColorFilter? = when (mode) {
        AccessibilityPreviewMode.NORMAL -> null
        AccessibilityPreviewMode.HIGH_CONTRAST -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.38f, 0f, 0f, 0f, -38f,
                    0f, 1.38f, 0f, 0f, -38f,
                    0f, 0f, 1.38f, 0f, -38f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
        AccessibilityPreviewMode.DEUTERANOPIA -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.625f, 0.375f, 0f, 0f, 0f,
                    0.700f, 0.300f, 0f, 0f, 0f,
                    0f, 0.300f, 0.700f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
        AccessibilityPreviewMode.PROTANOPIA -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.567f, 0.433f, 0f, 0f, 0f,
                    0.558f, 0.442f, 0f, 0f, 0f,
                    0f, 0.242f, 0.758f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }
}
