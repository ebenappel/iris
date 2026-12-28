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

/**
 * SINGLE_HEAVY: one heavy consumer at a time (8 GB phones and anything unknown).
 * ROOMY: enough total RAM that Gemma and the 3D companion may share memory when free RAM allows.
 */
enum class MemoryTier { SINGLE_HEAVY, ROOMY }

data class MemoryTransitionPlan(
    val current: HeavyConsumer,
    val requested: HeavyConsumer,
    val shouldUnloadGemma: Boolean,
    val lowMemoryWarning: Boolean,
    val reason: String,
    val shouldReleaseCompanion3d: Boolean = false,
    val resumeCompanion3dAfterGemma: Boolean = false,
    val projectedAvailableRamMb: Long = -1L,
)

/**
 * Pure-Kotlin transition planner plus Android ActivityManager RAM readers.
 *
 * evaluateMemoryTransition keeps the original strict single-heavy-consumer rule.
 * planTransition adds device-tier awareness, Gemma priority over the 3D companion on
 * smaller phones, and a projected free-RAM figure that counts memory freed by unloading Gemma.
 */
object MemoryBudgetManager {
    const val LOW_MEMORY_THRESHOLD_MB = 1400L

    /** ActivityManager reports about 7.0 GB on an 8 GB phone and about 11 GB on a 12 GB phone. */
    const val ROOMY_TOTAL_RAM_MB = 10_000L

    const val COMPANION_3D_ESTIMATE_MB = 220L

    /** The Gemma 4 E2B bundle is about 2.5 GB on disk. Replace with a measured value when available. */
    const val GEMMA_FOOTPRINT_ESTIMATE_MB = 2400L

    /** Conservative credit for RAM freed by unloading Gemma, used when checking 3D readiness. */
    const val GEMMA_RELEASE_CREDIT_MB = 1500L

    fun tierFor(totalRamMb: Long): MemoryTier =
        if (totalRamMb >= ROOMY_TOTAL_RAM_MB) MemoryTier.ROOMY else MemoryTier.SINGLE_HEAVY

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

    /**
     * Device-aware plan. Rules:
     * 1. Gemma requested while the 3D companion is active: on SINGLE_HEAVY phones the 3D companion
     *    steps aside and resumes after Gemma unloads. On ROOMY phones both stay if free RAM after
     *    Gemma loads would still sit above the low-memory threshold.
     * 2. 3D companion requested while Gemma is loaded: Gemma unloads, unless the phone is ROOMY and
     *    free RAM after the 3D companion starts stays above the low-memory threshold.
     * 3. Everything else follows evaluateMemoryTransition.
     * projectedAvailableRamMb is the free RAM to use for readiness checks after the plan is applied.
     */
    fun planTransition(
        current: HeavyConsumer,
        requested: HeavyConsumer,
        availableRamMb: Long,
        totalRamMb: Long,
        companion3dActive: Boolean,
        headerCompanion3dActive: Boolean = false,
    ): MemoryTransitionPlan {
        val base = evaluateMemoryTransition(current, requested, availableRamMb)
        val roomy = tierFor(totalRamMb) == MemoryTier.ROOMY
        val anyCompanion3dActive = companion3dActive || headerCompanion3dActive

        if (requested == HeavyConsumer.GEMMA_LLM &&
            (current == HeavyConsumer.COMPANION_3D || anyCompanion3dActive)
        ) {
            val afterGemma = availableRamMb - GEMMA_FOOTPRINT_ESTIMATE_MB
            val canCoexist = roomy && afterGemma >= LOW_MEMORY_THRESHOLD_MB
            return if (canCoexist) {
                base.copy(
                    lowMemoryWarning = false,
                    reason = "Enough RAM to run Gemma and the 3D companion together",
                    projectedAvailableRamMb = afterGemma,
                )
            } else {
                base.copy(
                    shouldReleaseCompanion3d = true,
                    resumeCompanion3dAfterGemma = true,
                    reason = "Pausing the 3D companion while Gemma replies",
                    projectedAvailableRamMb = availableRamMb + COMPANION_3D_ESTIMATE_MB,
                )
            }
        }

        if (requested == HeavyConsumer.COMPANION_3D && current == HeavyConsumer.GEMMA_LLM) {
            val afterCompanion = availableRamMb - COMPANION_3D_ESTIMATE_MB
            val keepGemma = roomy && afterCompanion >= LOW_MEMORY_THRESHOLD_MB
            return if (keepGemma) {
                base.copy(
                    shouldUnloadGemma = false,
                    reason = "Enough RAM to keep Gemma loaded beside the 3D companion",
                    projectedAvailableRamMb = afterCompanion,
                )
            } else {
                base.copy(projectedAvailableRamMb = availableRamMb + GEMMA_RELEASE_CREDIT_MB)
            }
        }

        val projected = if (base.shouldUnloadGemma) availableRamMb + GEMMA_RELEASE_CREDIT_MB else availableRamMb
        return base.copy(projectedAvailableRamMb = projected)
    }

    /** Status text that records the measured effect of unloading Gemma, so the credit can be tuned. */
    fun describeGemmaRelease(beforeMb: Long, afterMb: Long): String =
        if (beforeMb < 0L || afterMb < 0L) {
            "Gemma released"
        } else {
            "Gemma released: free RAM $beforeMb MB to $afterMb MB"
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

    fun readTotalRamMb(context: Context): Long {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.totalMem / (1024L * 1024L)
        } catch (_: Throwable) {
            0L
        }
    }
}
