package au.iris.local.companion

import au.iris.local.system.HeavyConsumer
import au.iris.local.system.MemoryBudgetManager
import au.iris.local.system.MemoryTransitionPlan
import kotlin.math.cos
import kotlin.math.sin

const val MIN_COMPANION_3D_RAM_MB = MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB

/**
 * Configuration for the opt-in Phase 13F 3D Companion experiment.
 * Strictly OFF by default so Iris remains lean, calm, and offline-first.
 */
data class Companion3dConfig(
    val enabled: Boolean = false,
    val experimentalNoticeAccepted: Boolean = false,
    val customGlbPackPath: String? = null,
    val estimatedActiveRamMb: Long = 220L,
)

data class Companion3dDecision(
    val allowed: Boolean,
    val reason: String,
)

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
)

/**
 * Pure-Kotlin safety and memory gate for the opt-in 3D Companion experiment.
 */
fun canActivateCompanion3d(
    config: Companion3dConfig,
    isSafeMode: Boolean,
    isLowEnergyMode: Boolean,
    availableRamMb: Long,
): Companion3dDecision {
    if (!config.enabled) {
        return Companion3dDecision(
            allowed = false,
            reason = "Experimental 3D Companion is turned off (using calm 2D companion).",
        )
    }
    if (!config.experimentalNoticeAccepted) {
        return Companion3dDecision(
            allowed = false,
            reason = "Please accept the experimental 3D notice before opening the preview.",
        )
    }
    if (isSafeMode) {
        return Companion3dDecision(
            allowed = false,
            reason = "Safe Mode is active — keeping the lightweight 2D companion.",
        )
    }
    if (isLowEnergyMode) {
        return Companion3dDecision(
            allowed = false,
            reason = "Low-Energy Mode is active — keeping the lightweight 2D companion.",
        )
    }
    if (availableRamMb < MIN_COMPANION_3D_RAM_MB) {
        return Companion3dDecision(
            allowed = false,
            reason = "Available RAM is ${availableRamMb} MB (needs at least ${MIN_COMPANION_3D_RAM_MB} MB) — keeping 2D companion.",
        )
    }
    return Companion3dDecision(
        allowed = true,
        reason = "Ready for Experimental 3D Companion (~${config.estimatedActiveRamMb} MB).",
    )
}

/**
 * Evaluates the MemoryBudgetManager transition when opening the 3D Companion experiment.
 * Keeps Gemma 4 E2B loaded alongside the 3D companion whenever free RAM is at or above
 * [MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB] (800 MB), unloading Gemma only below 800 MB.
 */
fun planCompanion3dActivation(
    currentConsumer: HeavyConsumer,
    availableRamMb: Long,
    totalRamMb: Long = 0L,
): MemoryTransitionPlan {
    return MemoryBudgetManager.planTransition(
        current = currentConsumer,
        requested = HeavyConsumer.COMPANION_3D,
        availableRamMb = availableRamMb,
        totalRamMb = totalRamMb,
        companion3dActive = false,
    )
}

/**
 * Pure-Kotlin 3D orbit projection (yaw around Y, pitch around X, gentle perspective)
 * for lightweight Compose Canvas rendering without external 3D runtime dependencies.
 */
fun projectOrbitPoint(
    x: Float,
    y: Float,
    z: Float,
    yawRad: Float,
    pitchRad: Float,
): ProjectedPoint {
    val safeX = if (x.isFinite()) x else 0f
    val safeY = if (y.isFinite()) y else 0f
    val safeZ = if (z.isFinite()) z else 0f
    val safeYaw = if (yawRad.isFinite()) yawRad else 0f
    val safePitch = if (pitchRad.isFinite()) pitchRad else 0f

    val cosYaw = cos(safeYaw)
    val sinYaw = sin(safeYaw)
    val x1 = safeX * cosYaw + safeZ * sinYaw
    val z1 = -safeX * sinYaw + safeZ * cosYaw

    val cosPitch = cos(safePitch)
    val sinPitch = sin(safePitch)
    val y2 = safeY * cosPitch - z1 * sinPitch
    val z2 = safeY * sinPitch + z1 * cosPitch

    val cameraDistance = 2.8f
    val denom = (cameraDistance - z2).coerceAtLeast(0.6f)
    val perspective = cameraDistance / denom

    return ProjectedPoint(
        x = x1 * perspective,
        y = y2 * perspective,
        z = z2,
        scale = perspective,
    )
}
