package au.iris.local.studio

enum class StudioFilterPreset(
    val label: String,
    val plainSummary: String,
    val isArtStyle: Boolean = false,
) {
    NONE("Original", "Original photo with no filter applied."),
    AUTO_ENHANCE("Auto-Enhance", "Gently lifted shadows and balanced contrast for a clearer look."),
    WARM_FILM_35MM("Warm Film 35mm", "Added a warm 35mm film tone with soft highlights."),
    POLAROID("Polaroid", "Applied a gentle vintage instant-film colour cast."),
    NOIR_BW("Noir B&W", "Converted to high-contrast black and white."),
    SEPIA("Sepia", "Applied a warm sepia tone."),
    CRISP_HDR("Crisp HDR", "Boosted clarity, contrast, and colour vibrancy."),
    GENTLE_NATURAL("Gentle Natural", "Softened contrast slightly with warm natural tones."),
    WATERCOLOUR("Watercolour", "Softened colours with gentle brushwork and paper-edge outlines.", isArtStyle = true),
    PENCIL_SKETCH("Pencil Sketch", "Converted to a soft graphite pencil sketch.", isArtStyle = true),
    INK_LINE_ART("Ink Line Art", "Highlighted crisp ink outlines on a clean light page.", isArtStyle = true),
    OIL_PAINT("Oil Paint", "Blended rich colour blocks with textured painterly strokes.", isArtStyle = true),
    CARTOONIFY("Cartoonify", "Simplified colours with bold, clean comic outlines.", isArtStyle = true),
}

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

enum class StyleStrength(
    val fraction: Float,
    val label: String,
) {
    A_LITTLE(0.35f, "A little"),
    MEDIUM(0.65f, "Medium"),
    A_LOT(1.0f, "A lot"),
}

data class StudioEditStep(
    val id: String,
    val label: String,
    val plainSummary: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin non-destructive history stack supporting undo, redo, and reset to original.
 */
class StudioHistoryStack<T>(original: T) {
    private val items: MutableList<T> = mutableListOf(original)
    private var cursor: Int = 0

    val current: T
        get() = items[cursor]

    val originalItem: T
        get() = items.first()

    val canUndo: Boolean
        get() = cursor > 0

    val canRedo: Boolean
        get() = cursor < items.lastIndex

    val stepCount: Int
        get() = cursor

    fun push(item: T) {
        if (cursor < items.lastIndex) {
            items.subList(cursor + 1, items.size).clear()
        }
        items.add(item)
        cursor = items.lastIndex
    }

    fun undo(): T? {
        if (!canUndo) return null
        cursor--
        return items[cursor]
    }

    fun redo(): T? {
        if (!canRedo) return null
        cursor++
        return items[cursor]
    }

    fun resetToOriginal(): T {
        cursor = 0
        return items[0]
    }

    fun appliedSteps(): List<T> =
        if (cursor <= 0) emptyList() else items.subList(1, cursor + 1).toList()
}
