package au.iris.local.companion.guide

import au.iris.local.companion.CompanionState

/** Real app events that advance guided walkthrough steps (never timers). */
enum class WalkthroughEvent {
    TALK_OPENED,
    GROUNDING_STARTED,
    THEMES_OPENED,
    LOW_ENERGY_TOGGLED,
    HELP_OPENED,
    REMINDERS_OPENED,
}

enum class WalkthroughStatus {
    IDLE,
    ACTIVE,
    PAUSED,
    COMPLETED,
    CANCELLED,
}

data class WalkthroughStep(
    val id: String,
    val targetId: GuideTargetId,
    val expectedEvent: WalkthroughEvent,
    val title: String,
    val caption: String,
)

data class WalkthroughProgress(
    val walkthroughId: String,
    val stepIndex: Int,
    val status: WalkthroughStatus,
    val completedStepIds: Set<String> = emptySet(),
)

/**
 * Pure-Kotlin plain-text codec for saving walkthrough progress in local preferences.
 */
object WalkthroughProgressCodec {
    fun encode(progress: WalkthroughProgress?): String {
        if (progress == null) return ""
        val completed = progress.completedStepIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .sorted()
            .joinToString(",")
        return "${progress.walkthroughId}|${progress.stepIndex}|${progress.status.name}|$completed"
    }

    fun decode(raw: String?): WalkthroughProgress? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val parts = text.split("|")
        if (parts.size < 3) return null
        val id = parts[0].trim()
        val index = parts[1].trim().toIntOrNull() ?: return null
        val status = runCatching { WalkthroughStatus.valueOf(parts[2].trim()) }.getOrNull() ?: return null
        if (id.isEmpty() || index < 0) return null
        val completed = parts.getOrNull(3)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
        return WalkthroughProgress(
            walkthroughId = id,
            stepIndex = index,
            status = status,
            completedStepIds = completed,
        )
    }
}

/**
 * Calm Australian English walkthrough definitions (VE03).
 * One idea per step, no guilt language, no streaks, no health claims.
 */
object WalkthroughCatalog {
    const val FIRST_TOUR_ID = "first_tour_v1"

    fun firstTourSteps(): List<WalkthroughStep> = listOf(
        WalkthroughStep(
            id = "talk",
            targetId = GuideTargetId.TALK,
            expectedEvent = WalkthroughEvent.TALK_OPENED,
            title = "Talk",
            caption = "Tap Talk at the bottom whenever you would like to chat with Iris offline.",
        ),
        WalkthroughStep(
            id = "grounding",
            targetId = GuideTargetId.GROUNDING,
            expectedEvent = WalkthroughEvent.GROUNDING_STARTED,
            title = "Grounding",
            caption = "Tap Grounding at the top right for a quiet breathing or sensory pause.",
        ),
        WalkthroughStep(
            id = "themes",
            targetId = GuideTargetId.THEMES,
            expectedEvent = WalkthroughEvent.THEMES_OPENED,
            title = "Themes",
            caption = "Tap Themes to pick a calm colour palette or adjust companion comfort.",
        ),
        WalkthroughStep(
            id = "low_energy",
            targetId = GuideTargetId.LOW_ENERGY,
            expectedEvent = WalkthroughEvent.LOW_ENERGY_TOGGLED,
            title = "Low-Energy",
            caption = "Tap Low-Energy at the top left for shorter replies and a quieter screen.",
        ),
        WalkthroughStep(
            id = "help",
            targetId = GuideTargetId.HELP,
            expectedEvent = WalkthroughEvent.HELP_OPENED,
            title = "Help",
            caption = "Tap Help anytime to revisit this walkthrough or read a short screen guide.",
        ),
    )
}

/**
 * Pure-Kotlin pausable walkthrough step engine (VE03).
 * Advances only on matching real app events or explicit user Skip, never on a timer.
 */
data class WalkthroughState(
    val walkthroughId: String = WalkthroughCatalog.FIRST_TOUR_ID,
    val steps: List<WalkthroughStep> = WalkthroughCatalog.firstTourSteps(),
    val currentIndex: Int = 0,
    val status: WalkthroughStatus = WalkthroughStatus.IDLE,
    val completedStepIds: Set<String> = emptySet(),
    val repeatNonce: Int = 0,
) {
    val uniqueSteps: List<WalkthroughStep>
        get() = steps.distinctBy { it.id }

    val totalSteps: Int
        get() = uniqueSteps.size

    val currentStep: WalkthroughStep?
        get() = if ((status == WalkthroughStatus.ACTIVE || status == WalkthroughStatus.PAUSED) &&
            currentIndex in uniqueSteps.indices
        ) {
            uniqueSteps[currentIndex]
        } else {
            null
        }

    val isActive: Boolean
        get() = status == WalkthroughStatus.ACTIVE

    val isPaused: Boolean
        get() = status == WalkthroughStatus.PAUSED

    val canResume: Boolean
        get() = status == WalkthroughStatus.PAUSED && currentIndex in uniqueSteps.indices

    fun start(): WalkthroughState {
        val deduped = uniqueSteps
        if (deduped.isEmpty()) {
            return copy(
                steps = emptyList(),
                currentIndex = 0,
                status = WalkthroughStatus.COMPLETED,
                completedStepIds = emptySet(),
            )
        }
        return copy(
            steps = deduped,
            currentIndex = 0,
            status = WalkthroughStatus.ACTIVE,
            completedStepIds = emptySet(),
            repeatNonce = 0,
        )
    }

    fun onEvent(event: WalkthroughEvent): WalkthroughState {
        if (status != WalkthroughStatus.ACTIVE) return this
        val deduped = uniqueSteps
        if (currentIndex !in deduped.indices) return copy(steps = deduped, status = WalkthroughStatus.COMPLETED)
        val step = deduped[currentIndex]
        if (step.expectedEvent != event) return this
        val updatedCompleted = completedStepIds + step.id
        return advancePast(deduped, currentIndex, updatedCompleted)
    }

    fun skip(): WalkthroughState {
        if (status != WalkthroughStatus.ACTIVE && status != WalkthroughStatus.PAUSED) return this
        val deduped = uniqueSteps
        if (currentIndex !in deduped.indices) return copy(steps = deduped, status = WalkthroughStatus.COMPLETED)
        val step = deduped[currentIndex]
        return advancePast(deduped, currentIndex, completedStepIds + step.id)
    }

    fun pause(): WalkthroughState {
        if (status != WalkthroughStatus.ACTIVE) return this
        return copy(status = WalkthroughStatus.PAUSED)
    }

    fun resume(): WalkthroughState {
        if (status != WalkthroughStatus.PAUSED) return this
        val deduped = uniqueSteps
        return if (currentIndex in deduped.indices) {
            copy(steps = deduped, status = WalkthroughStatus.ACTIVE)
        } else {
            copy(steps = deduped, status = WalkthroughStatus.COMPLETED)
        }
    }

    fun repeat(): WalkthroughState {
        if (status != WalkthroughStatus.ACTIVE && status != WalkthroughStatus.PAUSED) return this
        val deduped = uniqueSteps
        if (currentIndex !in deduped.indices) return copy(steps = deduped, status = WalkthroughStatus.COMPLETED)
        return copy(
            steps = deduped,
            status = WalkthroughStatus.ACTIVE,
            repeatNonce = repeatNonce + 1,
        )
    }

    fun cancel(): WalkthroughState {
        if (status != WalkthroughStatus.ACTIVE && status != WalkthroughStatus.PAUSED) return this
        return copy(status = WalkthroughStatus.CANCELLED)
    }

    fun toProgress(): WalkthroughProgress = WalkthroughProgress(
        walkthroughId = walkthroughId,
        stepIndex = currentIndex.coerceAtLeast(0),
        status = status,
        completedStepIds = completedStepIds,
    )

    private fun advancePast(
        deduped: List<WalkthroughStep>,
        fromIndex: Int,
        completed: Set<String>,
    ): WalkthroughState {
        var nextIndex = fromIndex + 1
        while (nextIndex < deduped.size && deduped[nextIndex].id in completed) {
            nextIndex++
        }
        return if (nextIndex >= deduped.size) {
            copy(
                steps = deduped,
                currentIndex = deduped.size,
                status = WalkthroughStatus.COMPLETED,
                completedStepIds = completed,
            )
        } else {
            copy(
                steps = deduped,
                currentIndex = nextIndex,
                status = WalkthroughStatus.ACTIVE,
                completedStepIds = completed,
            )
        }
    }

    companion object {
        /**
         * Restores saved progress without ever auto-starting on launch.
         * Any previously ACTIVE session is restored as PAUSED until the user chooses Resume from Help.
         */
        fun restore(
            steps: List<WalkthroughStep> = WalkthroughCatalog.firstTourSteps(),
            progress: WalkthroughProgress?,
            walkthroughId: String = WalkthroughCatalog.FIRST_TOUR_ID,
        ): WalkthroughState {
            val deduped = steps.distinctBy { it.id }
            if (progress == null || progress.walkthroughId != walkthroughId) {
                return WalkthroughState(
                    walkthroughId = walkthroughId,
                    steps = deduped,
                    currentIndex = 0,
                    status = WalkthroughStatus.IDLE,
                )
            }
            val safeStatus = when (progress.status) {
                WalkthroughStatus.ACTIVE -> WalkthroughStatus.PAUSED
                else -> progress.status
            }
            val safeIndex = progress.stepIndex.coerceIn(0, deduped.size)
            val resolvedStatus = if (safeStatus == WalkthroughStatus.PAUSED && safeIndex >= deduped.size) {
                WalkthroughStatus.COMPLETED
            } else {
                safeStatus
            }
            return WalkthroughState(
                walkthroughId = walkthroughId,
                steps = deduped,
                currentIndex = safeIndex,
                status = resolvedStatus,
                completedStepIds = progress.completedStepIds,
            )
        }
    }
}

/**
 * Resolves whether the 3D companion may play `present_left` or `present_right` as
 * supplementary guidance. Talking and listening always take priority, and Low-Energy,
 * Safe Mode, Animations Off, or hidden companion suppress procedural guide gestures.
 */
fun resolveGuideGestureDirection(
    walkthroughActive: Boolean,
    companionVisible: Boolean,
    companionState: CompanionState,
    isSpeaking: Boolean,
    isLowEnergyMode: Boolean,
    isSafeMode: Boolean,
    animationsEnabled: Boolean,
    targetDirection: GuidePresentDirection,
): GuidePresentDirection {
    if (!walkthroughActive || !companionVisible || !animationsEnabled) return GuidePresentDirection.NONE
    if (isLowEnergyMode || isSafeMode) return GuidePresentDirection.NONE
    if (isSpeaking || companionState == CompanionState.TALKING || companionState == CompanionState.LISTENING) {
        return GuidePresentDirection.NONE
    }
    return targetDirection
}

/**
 * Pure-Kotlin clip name resolver for Filament 3D companion playback.
 * Talking and listening always take priority over `present_left` / `present_right`.
 */
fun resolveVikingClipName(
    state: CompanionState,
    isSpeaking: Boolean,
    guideDirection: GuidePresentDirection,
    suppressGuideMotion: Boolean,
): String {
    if (isSpeaking || state == CompanionState.TALKING) return "talk"
    if (state == CompanionState.LISTENING) return "listen"
    if (!suppressGuideMotion) {
        when (guideDirection) {
            GuidePresentDirection.LEFT -> return "present_left"
            GuidePresentDirection.RIGHT -> return "present_right"
            GuidePresentDirection.NONE -> Unit
        }
    }
    return when (state) {
        CompanionState.IDLE -> "idle"
        CompanionState.LISTENING -> "listen"
        CompanionState.THINKING -> "think"
        CompanionState.TALKING -> "talk"
        CompanionState.CELEBRATING -> "celebrate"
        CompanionState.SLEEPY -> "sleep"
    }
}
