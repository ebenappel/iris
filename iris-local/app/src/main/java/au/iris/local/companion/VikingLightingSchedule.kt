package au.iris.local.companion

import java.util.Calendar

/**
 * Time-of-day lighting slots for the 3D Little Viking companion (VC03).
 *
 * - [MORNING]: 06:00–11:00 — clean warm daylight (1.0x baseline)
 * - [DAY]: 11:00–17:00 — neutral daylight (1.0x baseline)
 * - [EVENING]: 17:00–21:00 — warm amber tint, 0.88x key light, warmer fill
 * - [NIGHT]: 21:00–06:00 — dimmed soft twilight (0.65x key, higher ambient ratio, optional aurora boreal tint)
 */
enum class VikingLightingSlot(val displayName: String) {
    MORNING("Morning"),
    DAY("Day"),
    EVENING("Evening"),
    NIGHT("Night"),
}

/**
 * Linear RGB color triple in [0f, 1f] used by Filament directional and indirect lights.
 */
data class VikingLightRgb(
    val r: Float,
    val g: Float,
    val b: Float,
)

/**
 * Resolved lighting parameters for the Filament 3D Little Viking scene.
 * All intensity multipliers are strictly clamped to <= 1.0x to prevent over-exposure.
 */
data class VikingLightingPreset(
    val slot: VikingLightingSlot,
    val auroraNight: Boolean,
    val keyColor: VikingLightRgb,
    val fillColor: VikingLightRgb,
    val ambientColor: VikingLightRgb,
    val keyMultiplier: Float,
    val fillMultiplier: Float,
    val ambientMultiplier: Float,
    val keyIntensity: Float,
    val fillIntensity: Float,
    val ambientIntensity: Float,
)

/**
 * Pure-Kotlin, strictly offline time-of-day lighting schedule for the 3D Little Viking companion.
 *
 * Anchored to the accepted VC01 baseline intensities (Key: 107,500; Fill: 22,500; Ambient: 17,500)
 * with every intensity multiplier clamped to [0f, 1.0f] to prevent over-exposure.
 */
object VikingLightingSchedule {

    const val BASE_KEY_INTENSITY = 107_500f
    const val BASE_FILL_INTENSITY = 22_500f
    const val BASE_AMBIENT_INTENSITY = 17_500f
    const val MAX_INTENSITY_MULTIPLIER = 1.0f

    const val MORNING_START_HOUR = 6
    const val DAY_START_HOUR = 11
    const val EVENING_START_HOUR = 17
    const val NIGHT_START_HOUR = 21

    const val EVENING_KEY_MULTIPLIER = 0.88f
    const val NIGHT_KEY_MULTIPLIER = 0.65f

    /**
     * Normalizes an arbitrary integer hour into 0..23 and resolves its [VikingLightingSlot].
     */
    fun slotForHour(hourOfDay: Int): VikingLightingSlot {
        val normalizedHour = ((hourOfDay % 24) + 24) % 24
        return when {
            normalizedHour in MORNING_START_HOUR until DAY_START_HOUR -> VikingLightingSlot.MORNING
            normalizedHour in DAY_START_HOUR until EVENING_START_HOUR -> VikingLightingSlot.DAY
            normalizedHour in EVENING_START_HOUR until NIGHT_START_HOUR -> VikingLightingSlot.EVENING
            else -> VikingLightingSlot.NIGHT
        }
    }

    /**
     * Clamps any lighting intensity multiplier to [0f, 1.0f] so no slot can over-expose the scene.
     */
    fun clampMultiplier(multiplier: Float): Float {
        if (!multiplier.isFinite()) return 0f
        return multiplier.coerceIn(0f, MAX_INTENSITY_MULTIPLIER)
    }

    /**
     * Builds a [VikingLightingPreset] with clamped multipliers and derived Filament intensities.
     */
    fun buildPreset(
        slot: VikingLightingSlot,
        auroraNight: Boolean,
        keyColor: VikingLightRgb,
        fillColor: VikingLightRgb,
        ambientColor: VikingLightRgb,
        keyMultiplier: Float,
        fillMultiplier: Float,
        ambientMultiplier: Float,
    ): VikingLightingPreset {
        val clampedKey = clampMultiplier(keyMultiplier)
        val clampedFill = clampMultiplier(fillMultiplier)
        val clampedAmbient = clampMultiplier(ambientMultiplier)
        return VikingLightingPreset(
            slot = slot,
            auroraNight = auroraNight && slot == VikingLightingSlot.NIGHT,
            keyColor = clampRgb(keyColor),
            fillColor = clampRgb(fillColor),
            ambientColor = clampRgb(ambientColor),
            keyMultiplier = clampedKey,
            fillMultiplier = clampedFill,
            ambientMultiplier = clampedAmbient,
            keyIntensity = BASE_KEY_INTENSITY * clampedKey,
            fillIntensity = BASE_FILL_INTENSITY * clampedFill,
            ambientIntensity = BASE_AMBIENT_INTENSITY * clampedAmbient,
        )
    }

    /**
     * Resolves the lighting preset for a given [hourOfDay] (0..23) and [auroraNight] preference.
     */
    fun presetForHour(
        hourOfDay: Int,
        auroraNight: Boolean = false,
    ): VikingLightingPreset = presetForSlot(
        slot = slotForHour(hourOfDay),
        auroraNight = auroraNight,
    )

    /**
     * Resolves the lighting preset for a given [slot] and [auroraNight] preference.
     */
    fun presetForSlot(
        slot: VikingLightingSlot,
        auroraNight: Boolean = false,
    ): VikingLightingPreset = when (slot) {
        VikingLightingSlot.MORNING -> buildPreset(
            slot = slot,
            auroraNight = false,
            keyColor = VikingLightRgb(1.00f, 0.96f, 0.90f),
            fillColor = VikingLightRgb(1.00f, 0.95f, 0.88f),
            ambientColor = VikingLightRgb(1.00f, 0.97f, 0.92f),
            keyMultiplier = 1.00f,
            fillMultiplier = 1.00f,
            ambientMultiplier = 1.00f,
        )

        VikingLightingSlot.DAY -> buildPreset(
            slot = slot,
            auroraNight = false,
            keyColor = VikingLightRgb(1.00f, 0.98f, 0.96f),
            fillColor = VikingLightRgb(0.98f, 0.97f, 0.95f),
            ambientColor = VikingLightRgb(0.99f, 0.99f, 0.98f),
            keyMultiplier = 1.00f,
            fillMultiplier = 1.00f,
            ambientMultiplier = 1.00f,
        )

        VikingLightingSlot.EVENING -> buildPreset(
            slot = slot,
            auroraNight = false,
            keyColor = VikingLightRgb(1.00f, 0.86f, 0.72f),
            fillColor = VikingLightRgb(1.00f, 0.84f, 0.68f),
            ambientColor = VikingLightRgb(0.98f, 0.90f, 0.82f),
            keyMultiplier = EVENING_KEY_MULTIPLIER,
            fillMultiplier = 0.94f,
            ambientMultiplier = 0.92f,
        )

        VikingLightingSlot.NIGHT -> if (auroraNight) {
            buildPreset(
                slot = slot,
                auroraNight = true,
                keyColor = VikingLightRgb(0.76f, 0.96f, 0.92f),
                fillColor = VikingLightRgb(0.72f, 0.94f, 0.96f),
                ambientColor = VikingLightRgb(0.74f, 0.96f, 0.90f),
                keyMultiplier = NIGHT_KEY_MULTIPLIER,
                fillMultiplier = 0.75f,
                ambientMultiplier = 1.00f,
            )
        } else {
            buildPreset(
                slot = slot,
                auroraNight = false,
                keyColor = VikingLightRgb(0.84f, 0.88f, 1.00f),
                fillColor = VikingLightRgb(0.80f, 0.86f, 0.98f),
                ambientColor = VikingLightRgb(0.82f, 0.88f, 0.98f),
                keyMultiplier = NIGHT_KEY_MULTIPLIER,
                fillMultiplier = 0.72f,
                ambientMultiplier = 1.00f,
            )
        }
    }

    /**
     * Resolves the preset for the current local wall-clock hour.
     */
    fun currentPreset(auroraNight: Boolean = false): VikingLightingPreset {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return presetForHour(hourOfDay = hour, auroraNight = auroraNight)
    }

    private fun clampRgb(rgb: VikingLightRgb): VikingLightRgb = VikingLightRgb(
        r = if (rgb.r.isFinite()) rgb.r.coerceIn(0f, 1f) else 1f,
        g = if (rgb.g.isFinite()) rgb.g.coerceIn(0f, 1f) else 1f,
        b = if (rgb.b.isFinite()) rgb.b.coerceIn(0f, 1f) else 1f,
    )
}
