package au.iris.local.companion

import au.iris.local.tools.DeviceControlExecutor
import java.util.Locale

sealed class VoiceMacroStep(val previewLabel: String) {
    data class Torch(val enabled: Boolean) :
        VoiceMacroStep(if (enabled) "Turn on torch" else "Turn off torch")

    data class DoNotDisturb(val enabled: Boolean) :
        VoiceMacroStep(if (enabled) "Turn on Do Not Disturb" else "Turn off Do Not Disturb")

    data class MediaVolume(val levelPercent: Int) :
        VoiceMacroStep(if (levelPercent == 0) "Mute media volume" else "Set media volume to $levelPercent%")

    data class ScreenBrightness(val levelPercent: Int) :
        VoiceMacroStep("Dim screen to $levelPercent%")

    data object OfferGroundingPrompt :
        VoiceMacroStep("Offer a calm breathing & grounding prompt")

    data object ShowTodaysReminders :
        VoiceMacroStep("Show today's active reminders")

    data object OpenSavedNotes :
        VoiceMacroStep("Open Saved Notes for appointment prep")
}

data class VoiceMacro(
    val id: String,
    val title: String,
    val subtitle: String,
    val tier: AutonomyTier = AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS,
    val actionKey: String = AutonomyActionKeys.VOICE_MACRO,
    val steps: List<VoiceMacroStep>,
) {
    fun previewSummary(): String = steps.joinToString(" · ") { it.previewLabel }
}

data class VoiceMacroExecutionReport(
    val executed: Boolean,
    val decision: AutonomyDecision,
    val summaryMessage: String,
    val openGroundingPrompt: Boolean = false,
    val showReminders: Boolean = false,
    val openSavedNotes: Boolean = false,
)

object VoiceMacroEngine {
    val builtInMacros: List<VoiceMacro> = listOf(
        VoiceMacro(
            id = "bedtime",
            title = "Bedtime / Sleep Wind-Down",
            subtitle = "Quiet notifications, dim screen, mute media, and open a gentle grounding cue.",
            steps = listOf(
                VoiceMacroStep.DoNotDisturb(enabled = true),
                VoiceMacroStep.ScreenBrightness(levelPercent = 20),
                VoiceMacroStep.MediaVolume(levelPercent = 0),
                VoiceMacroStep.OfferGroundingPrompt,
            ),
        ),
        VoiceMacro(
            id = "leaving_house",
            title = "Leaving the House",
            subtitle = "Switch off torch, restore sound & notifications, and check today's reminders.",
            steps = listOf(
                VoiceMacroStep.Torch(enabled = false),
                VoiceMacroStep.DoNotDisturb(enabled = false),
                VoiceMacroStep.MediaVolume(levelPercent = 50),
                VoiceMacroStep.ShowTodaysReminders,
            ),
        ),
        VoiceMacro(
            id = "appointment",
            title = "Appointment Mode",
            subtitle = "Silence alerts, set quiet media volume, and open Saved Notes for prep.",
            steps = listOf(
                VoiceMacroStep.DoNotDisturb(enabled = true),
                VoiceMacroStep.MediaVolume(levelPercent = 25),
                VoiceMacroStep.OpenSavedNotes,
            ),
        ),
    )

    fun matchMacro(input: String): VoiceMacro? {
        val lower = input.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return null
        return when {
            lower.contains("bedtime") ||
                lower.contains("sleep wind-down") ||
                lower.contains("sleep wind down") ||
                lower.contains("wind down") ||
                lower.contains("going to sleep") -> builtInMacros[0]

            lower.contains("leaving the house") ||
                lower.contains("leaving home") ||
                lower.contains("heading out") ||
                lower.contains("leave the house") -> builtInMacros[1]

            lower.contains("appointment mode") ||
                lower.contains("at my appointment") ||
                lower.contains("going to an appointment") -> builtInMacros[2]

            else -> null
        }
    }

    fun executeMacro(
        macro: VoiceMacro,
        isPaused: Boolean,
        alwaysAllowKeys: Set<String>,
        deviceControlExecutor: DeviceControlExecutor,
        activityLogStore: ActivityLogStore?,
        bypassConfirmation: Boolean = false,
    ): VoiceMacroExecutionReport {
        val decision = AutonomyEngine.evaluate(
            tier = macro.tier,
            actionKey = macro.actionKey,
            isPaused = isPaused,
            alwaysAllowKeys = alwaysAllowKeys,
        )
        if (decision == AutonomyDecision.BLOCKED_PAUSED) {
            activityLogStore?.record(
                actionTitle = macro.title,
                plainDetail = "Paused by master kill switch",
                tierLabel = macro.tier.label,
                status = "Paused",
            )
            return VoiceMacroExecutionReport(
                executed = false,
                decision = decision,
                summaryMessage = "Iris automations are paused. Unpause Iris in Companion & Controls to run ${macro.title}.",
            )
        }
        if (decision == AutonomyDecision.REQUIRE_CONFIRMATION && !bypassConfirmation) {
            return VoiceMacroExecutionReport(
                executed = false,
                decision = decision,
                summaryMessage = "Ready to run ${macro.title}: ${macro.previewSummary()}",
            )
        }

        val stepResults = mutableListOf<String>()
        var openGrounding = false
        var showReminders = false
        var openNotes = false

        for (step in macro.steps) {
            when (step) {
                is VoiceMacroStep.Torch -> {
                    val res = deviceControlExecutor.setTorch(step.enabled)
                    stepResults += res.message
                }
                is VoiceMacroStep.DoNotDisturb -> {
                    val res = deviceControlExecutor.setDoNotDisturb(step.enabled)
                    stepResults += res.message
                }
                is VoiceMacroStep.MediaVolume -> {
                    val res = deviceControlExecutor.setMediaVolume(step.levelPercent)
                    stepResults += res.message
                }
                is VoiceMacroStep.ScreenBrightness -> {
                    val res = deviceControlExecutor.setScreenBrightness(step.levelPercent)
                    stepResults += res.message
                }
                VoiceMacroStep.OfferGroundingPrompt -> {
                    openGrounding = true
                    stepResults += "Grounding prompt ready."
                }
                VoiceMacroStep.ShowTodaysReminders -> {
                    showReminders = true
                    stepResults += "Showing today's reminders."
                }
                VoiceMacroStep.OpenSavedNotes -> {
                    openNotes = true
                    stepResults += "Opening Saved Notes."
                }
            }
        }

        val summary = stepResults.joinToString(" ")
        activityLogStore?.record(
            actionTitle = macro.title,
            plainDetail = summary,
            tierLabel = macro.tier.label,
            status = "Completed",
        )
        return VoiceMacroExecutionReport(
            executed = true,
            decision = AutonomyDecision.RUN_IMMEDIATELY,
            summaryMessage = "${macro.title}: $summary",
            openGroundingPrompt = openGrounding,
            showReminders = showReminders,
            openSavedNotes = openNotes,
        )
    }
}
