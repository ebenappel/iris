package au.iris.local.audio

enum class VoiceConfirmationDecision {
    CONFIRMED,
    CANCELLED,
    AMBIGUOUS,
}

object VoiceConfirmationParser {
    private val confirmPhrases = setOf(
        "yes",
        "yeah",
        "yep",
        "yup",
        "sure",
        "ok",
        "okay",
        "confirm",
        "confirmed",
        "go ahead",
        "proceed",
        "do it",
        "please do",
        "affirmative",
        "correct",
        "right",
    )

    private val cancelPhrases = setOf(
        "no",
        "nope",
        "nah",
        "cancel",
        "stop",
        "abort",
        "don't",
        "do not",
        "never mind",
        "nevermind",
        "wait",
        "hold on",
        "negative",
        "decline",
    )

    private val negatedConfirmRegex = Regex(
        "\\b(?:don't|do not|never)\\s+(?:do it|go ahead|proceed|confirm|please do)\\b",
    )

    fun parse(spokenText: String?): VoiceConfirmationDecision {
        val rawNormalised = spokenText
            ?.lowercase()
            ?.replace(Regex("[^a-z0-9'\\s]"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            .orEmpty()

        if (rawNormalised.isEmpty()) return VoiceConfirmationDecision.AMBIGUOUS

        val normalised = negatedConfirmRegex.replace(rawNormalised, "cancel")

        if (normalised in confirmPhrases) return VoiceConfirmationDecision.CONFIRMED
        if (normalised in cancelPhrases) return VoiceConfirmationDecision.CANCELLED

        val hasConfirm = confirmPhrases.any { phrase ->
            Regex("\\b${Regex.escape(phrase)}\\b").containsMatchIn(normalised)
        }
        val hasCancel = cancelPhrases.any { phrase ->
            Regex("\\b${Regex.escape(phrase)}\\b").containsMatchIn(normalised)
        }

        return when {
            hasConfirm && !hasCancel -> VoiceConfirmationDecision.CONFIRMED
            hasCancel && !hasConfirm -> VoiceConfirmationDecision.CANCELLED
            else -> VoiceConfirmationDecision.AMBIGUOUS
        }
    }
}
