package au.iris.local.system

import android.app.ActivityManager
import android.content.Context

enum class HeavyConsumer(val label: String) {
    NONE("Idle"),
    GEMMA_LLM("Gemma LLM"),
    CAMERA("Camera"),
    STUDIO_ML("Iris Studio ML"),
    EMBEDDINGS_REINDEX("Embeddings Re-index"),
    COMPANION_3D("3D Companion"),
}

data class MemoryTransitionPlan(
    val current: HeavyConsumer,
    val requested: HeavyConsumer,
    val shouldUnloadGemma: Boolean,
    val lowMemoryWarning: Boolean,
    val reason: String,
)

/**
 * Enforces a strict single-heavy-consumer RAM budget for 8 GB devices.
 * Pure-Kotlin transition planner + Android ActivityManager RAM reader.
 */
object MemoryBudgetManager {
    const val LOW_MEMORY_THRESHOLD_MB = 1400L

    fun evaluateMemoryTransition(
        current: HeavyConsumer,
        requested: HeavyConsumer,
        availableRamMb: Long,
    ): MemoryTransitionPlan {
        val unloadForOtherHeavy = current == HeavyConsumer.GEMMA_LLM && (
            requested == HeavyConsumer.CAMERA ||
                requested == HeavyConsumer.STUDIO_ML ||
                requested == HeavyConsumer.EMBEDDINGS_REINDEX ||
                requested == HeavyConsumer.COMPANION_3D
            )

        val lowRamWarning = requested == HeavyConsumer.GEMMA_LLM && availableRamMb < LOW_MEMORY_THRESHOLD_MB

        val reason = when {
            unloadForOtherHeavy -> "Freeing RAM before opening ${requested.label}"
            lowRamWarning -> "Available RAM is low (${availableRamMb} MB); closing background apps may help"
            requested == HeavyConsumer.NONE -> "Releasing ${current.label}"
            else -> "Ready for ${requested.label}"
        }

        return MemoryTransitionPlan(
            current = current,
            requested = requested,
            shouldUnloadGemma = unloadForOtherHeavy,
            lowMemoryWarning = lowRamWarning,
            reason = reason,
        )
    }

    fun readAvailableRamMb(context: Context): Long {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.availMem / (1024L * 1024L)
        } catch (_: Throwable) {
            0L
        }
    }
}
