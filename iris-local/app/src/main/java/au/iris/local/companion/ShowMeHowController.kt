package au.iris.local.companion

enum class ShowMeHowTarget(val label: String) {
    MIC_BUTTON("Speak to Iris Mic"),
    TODAY_CARD("Today's Calm Step"),
    THEME_SWITCHER("Themes & Companion"),
    BACKUP_BUTTON("Encrypted Backup"),
}

data class ShowMeHowStep(
    val id: String,
    val target: ShowMeHowTarget,
    val title: String,
    val instruction: String,
)

/**
 * Pure-Kotlin state machine for the "Show me how" guided pointer.
 * Points calmly at one target control at a time and waits for the user
 * to tap or say "Done" before moving to the next step.
 */
data class ShowMeHowGuide(
    val steps: List<ShowMeHowStep>,
    val currentStepIndex: Int = 0,
    val isActive: Boolean = steps.isNotEmpty(),
) {
    val currentStep: ShowMeHowStep?
        get() = if (isActive && currentStepIndex in steps.indices) steps[currentStepIndex] else null

    val isCompleted: Boolean
        get() = !isActive && currentStepIndex >= steps.size

    fun advanceOnDone(): ShowMeHowGuide {
        if (!isActive || steps.isEmpty()) return copy(isActive = false)
        val nextIndex = currentStepIndex + 1
        return if (nextIndex >= steps.size) {
            copy(currentStepIndex = steps.size, isActive = false)
        } else {
            copy(currentStepIndex = nextIndex, isActive = true)
        }
    }

    fun dismiss(): ShowMeHowGuide = copy(isActive = false)

    companion object {
        fun matchesVoiceDone(spokenText: String): Boolean {
            val normalized = spokenText.trim().lowercase()
            return normalized == "done" ||
                normalized == "next" ||
                normalized == "got it" ||
                normalized.startsWith("done ") ||
                normalized.endsWith(" done")
        }

        fun defaultTour(): ShowMeHowGuide = ShowMeHowGuide(
            steps = listOf(
                ShowMeHowStep(
                    id = "mic",
                    target = ShowMeHowTarget.MIC_BUTTON,
                    title = "1 of 4 · Tap to Speak",
                    instruction = "Tap the 56 dp Mic button at the bottom anytime to talk to Iris offline. Tap Done when ready.",
                ),
                ShowMeHowStep(
                    id = "today",
                    target = ShowMeHowTarget.TODAY_CARD,
                    title = "2 of 4 · One Calm Step",
                    instruction = "Today's card shows just one next action at a time so things stay simple. Tap Done to continue.",
                ),
                ShowMeHowStep(
                    id = "theme",
                    target = ShowMeHowTarget.THEME_SWITCHER,
                    title = "3 of 4 · Themes & Comfort",
                    instruction = "Open Themes & Companion anytime to switch between Calm and cartoon packs or turn animations Off.",
                ),
                ShowMeHowStep(
                    id = "backup",
                    target = ShowMeHowTarget.BACKUP_BUTTON,
                    title = "4 of 4 · Safe Local Backups",
                    instruction = "In Settings, save an encrypted .irisvault backup once a week to keep your notes and themes safe.",
                ),
            ),
            currentStepIndex = 0,
            isActive = true,
        )
    }
}
