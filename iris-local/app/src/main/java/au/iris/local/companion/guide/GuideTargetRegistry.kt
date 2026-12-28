package au.iris.local.companion.guide

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Stable IDs for real on-screen controls that guided walkthroughs may highlight (VE02).
 * No model-invented coordinates are permitted; highlights always resolve live layout bounds.
 */
enum class GuideTargetId(val stableId: String, val label: String) {
    TALK("guide_talk", "Talk"),
    GROUNDING("guide_grounding", "Grounding"),
    THEMES("guide_themes", "Themes"),
    HELP("guide_help", "Help"),
    LOW_ENERGY("guide_low_energy", "Low-Energy"),
    REMINDERS("guide_reminders", "Reminders"),
}

/** Pure-Kotlin axis-aligned rectangle in root window pixels. */
data class GuideRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun isValid(): Boolean =
        left.isFinite() &&
            top.isFinite() &&
            right.isFinite() &&
            bottom.isFinite() &&
            width > 0f &&
            height > 0f

    fun intersects(viewport: GuideRect): Boolean {
        if (!isValid() || !viewport.isValid()) return false
        return right > viewport.left &&
            left < viewport.right &&
            bottom > viewport.top &&
            top < viewport.bottom
    }
}

/** Supplementary side cue for the 3D companion (`present_left` / `present_right`). */
enum class GuidePresentDirection {
    NONE,
    LEFT,
    RIGHT,
}

/**
 * Live registry mapping stable [GuideTargetId]s to their current on-screen bounds.
 * Updates on layout or scroll changes and returns null whenever a target is missing or off-screen.
 */
class GuideTargetRegistry {
    private val _bounds = MutableStateFlow<Map<GuideTargetId, GuideRect>>(emptyMap())
    val bounds: StateFlow<Map<GuideTargetId, GuideRect>> = _bounds.asStateFlow()

    fun register(id: GuideTargetId, rect: GuideRect) {
        if (!rect.isValid()) {
            unregister(id)
            return
        }
        _bounds.update { current ->
            if (current[id] == rect) current else current + (id to rect)
        }
    }

    fun unregister(id: GuideTargetId) {
        _bounds.update { current ->
            if (id !in current) current else current - id
        }
    }

    fun clear() {
        _bounds.value = emptyMap()
    }

    fun registeredIds(): Set<GuideTargetId> = _bounds.value.keys

    /**
     * Resolves current on-screen bounds for [id], or null if missing, invalid, or outside [viewport].
     */
    fun resolve(id: GuideTargetId, viewport: GuideRect? = null): GuideRect? {
        val rect = _bounds.value[id] ?: return null
        if (!rect.isValid()) return null
        if (viewport != null && !rect.intersects(viewport)) return null
        return rect
    }

    /**
     * Resolves a supplementary left/right presentation cue relative to [viewport], or NONE if off-screen.
     */
    fun resolveDirection(id: GuideTargetId, viewport: GuideRect): GuidePresentDirection {
        val rect = resolve(id, viewport) ?: return GuidePresentDirection.NONE
        return if (rect.centerX < viewport.centerX) {
            GuidePresentDirection.LEFT
        } else {
            GuidePresentDirection.RIGHT
        }
    }
}
