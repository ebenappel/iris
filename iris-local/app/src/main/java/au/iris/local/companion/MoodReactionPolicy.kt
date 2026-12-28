package au.iris.local.companion

/**
 * Gentle, brief reaction types the 3D Little Viking companion can show in response
 * to Iris's reply tone or local task completion events.
 */
enum class MoodReactionKind(val displayName: String) {
    NONE("None"),
    SYMPATHETIC("Sympathetic"),
    TASK_COMPLETE("Task Complete"),
}

/**
 * Local app events that can trigger a brief positive reaction without inspecting chat text.
 */
enum class CompanionTaskEvent {
    NONE,
    REMINDER_SAVED,
    REMINDER_COMPLETED,
    ROUTINE_COMPLETED,
}

/**
 * Comfort and renderer eligibility gate for companion mood reactions.
 * Reactions are suppressed whenever the companion is hidden, silenced, animations are off,
 * Low-Energy mode is active, or the 2D fallback is active.
 */
data class MoodReactionComfortGate(
    val companionVisible: Boolean = true,
    val companionSilenced: Boolean = false,
    val animationsEnabled: Boolean = true,
    val isLowEnergyMode: Boolean = false,
    val is3dActive: Boolean = true,
) {
    val allowsReactions: Boolean
        get() = companionVisible &&
            !companionSilenced &&
            animationsEnabled &&
            !isLowEnergyMode &&
            is3dActive
}

/**
 * Output of [MoodReactionPolicy.evaluate]. Contains only the reaction category and timing;
 * never carries or stores reply text.
 */
data class MoodReactionDecision(
    val kind: MoodReactionKind,
    val durationMs: Long,
    val triggerCelebrateState: Boolean,
) {
    val hasReaction: Boolean
        get() = kind != MoodReactionKind.NONE && durationMs > 0L

    companion object {
        val NONE = MoodReactionDecision(
            kind = MoodReactionKind.NONE,
            durationMs = 0L,
            triggerCelebrateState = false,
        )
    }
}

/**
 * Ephemeral reaction signal passed from ViewModel to the 3D companion host.
 * Identified only by a monotonic [id] nonce, [kind], and brief [durationMs].
 */
data class ActiveMoodReaction(
    val id: Long,
    val kind: MoodReactionKind,
    val durationMs: Long,
)

/**
 * Pure-Kotlin, strictly offline policy that maps Iris reply tone and local task events
 * to brief, gentle 3D Little Viking reactions.
 *
 * Privacy and calm-design invariants:
 * - Zero Android dependencies, zero network calls, zero logging, zero storage of reply text.
 * - Conservative local phrase matching: when unsure or mixed, emits [MoodReactionKind.NONE].
 * - All reactions stay under 2 seconds and enforce a cooldown so they never repeat back-to-back.
 */
object MoodReactionPolicy {

    const val SYMPATHETIC_DURATION_MS = 1_800L
    const val TASK_COMPLETE_DURATION_MS = 1_700L
    const val MAX_REACTION_DURATION_MS = 1_900L
    const val DEFAULT_COOLDOWN_MS = 6_000L

    private val sympatheticPhrases = listOf(
        "i'm sorry you",
        "i am sorry you",
        "sorry to hear",
        "that sounds really hard",
        "that sounds hard",
        "that sounds tough",
        "that sounds overwhelming",
        "that sounds exhausting",
        "that sounds heavy",
        "take a breath",
        "take a slow breath",
        "one step at a time",
        "be gentle with yourself",
        "you're not alone",
        "you are not alone",
        "here beside you",
        "i'm here with you",
        "i am here with you",
        "it's okay to rest",
        "it is okay to rest",
        "no rush",
        "take your time",
        "you don't have to carry",
        "you do not have to carry",
        "sending warmth",
        "that's completely understandable",
        "that is completely understandable",
    )

    private val upbeatOrConflictingPhrases = listOf(
        "congratulations",
        "well done",
        "all done",
        "great job",
        "awesome",
        "hooray",
        "celebrate",
    )

    private val technicalOrClarificationCues = listOf(
        "error",
        "failed",
        "could not",
        "unable to",
        "didn't catch",
        "did not catch",
        "what did you mean",
        "please clarify",
        "retry",
        "exception",
        "timeout",
    )

    /**
     * Classifies a reply string conservatively using local phrase rules.
     * Returns [MoodReactionKind.SYMPATHETIC] only for clear supportive/sympathetic replies;
     * returns [MoodReactionKind.NONE] for neutral, technical, or ambiguous replies.
     */
    fun classifyReplyTone(replyText: String?): MoodReactionKind {
        if (replyText.isNullOrBlank()) return MoodReactionKind.NONE
        val normalized = replyText
            .lowercase()
            .replace('\u2019', '\'')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.length < 8) return MoodReactionKind.NONE

        if (technicalOrClarificationCues.any { normalized.contains(it) }) {
            return MoodReactionKind.NONE
        }

        val hasSympathetic = sympatheticPhrases.any { normalized.contains(it) }
        if (!hasSympathetic) return MoodReactionKind.NONE

        // Mixed sympathetic + upbeat/celebratory cues are ambiguous -> stay neutral.
        val hasConflictingUpbeat = upbeatOrConflictingPhrases.any { normalized.contains(it) }
        if (hasConflictingUpbeat) return MoodReactionKind.NONE

        return MoodReactionKind.SYMPATHETIC
    }

    /**
     * Evaluates whether a brief reaction should play right now given optional [replyText],
     * optional [taskEvent], [comfort] settings, and cooldown timing.
     */
    fun evaluate(
        replyText: String? = null,
        taskEvent: CompanionTaskEvent = CompanionTaskEvent.NONE,
        comfort: MoodReactionComfortGate,
        nowMs: Long,
        lastReactionAtMs: Long = Long.MIN_VALUE,
        cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    ): MoodReactionDecision {
        if (!comfort.allowsReactions) return MoodReactionDecision.NONE

        val safeCooldown = cooldownMs.coerceAtLeast(0L)
        if (lastReactionAtMs != Long.MIN_VALUE) {
            val elapsed = nowMs - lastReactionAtMs
            if (elapsed < 0L || elapsed < safeCooldown) {
                return MoodReactionDecision.NONE
            }
        }

        val candidate = when (taskEvent) {
            CompanionTaskEvent.REMINDER_SAVED,
            CompanionTaskEvent.REMINDER_COMPLETED,
            CompanionTaskEvent.ROUTINE_COMPLETED,
            -> MoodReactionKind.TASK_COMPLETE

            CompanionTaskEvent.NONE -> classifyReplyTone(replyText)
        }

        return when (candidate) {
            MoodReactionKind.SYMPATHETIC -> MoodReactionDecision(
                kind = MoodReactionKind.SYMPATHETIC,
                durationMs = SYMPATHETIC_DURATION_MS.coerceAtMost(MAX_REACTION_DURATION_MS),
                triggerCelebrateState = false,
            )

            MoodReactionKind.TASK_COMPLETE -> MoodReactionDecision(
                kind = MoodReactionKind.TASK_COMPLETE,
                durationMs = TASK_COMPLETE_DURATION_MS.coerceAtMost(MAX_REACTION_DURATION_MS),
                triggerCelebrateState = true,
            )

            MoodReactionKind.NONE -> MoodReactionDecision.NONE
        }
    }
}
