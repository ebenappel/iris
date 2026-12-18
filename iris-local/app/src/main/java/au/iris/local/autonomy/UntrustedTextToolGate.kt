package au.iris.local.autonomy

import au.iris.local.companion.AutonomyDecision
import au.iris.local.companion.AutonomyEngine
import au.iris.local.companion.AutonomyTier

enum class InputTrustSource(val label: String) {
    USER_DIRECT("Direct user input"),
    UNTRUSTED_WEB("Untrusted web page"),
    UNTRUSTED_EMAIL("Untrusted email"),
    UNTRUSTED_SMS("Untrusted SMS"),
    UNTRUSTED_DOCUMENT("Untrusted document"),
}

data class ToolGateDecision(
    val allowed: Boolean,
    val requiresConfirmation: Boolean,
    val reason: String,
    val autonomyDecision: AutonomyDecision,
)

/**
 * Structural untrusted-text tool gate.
 * Any tool call originating from an UNTRUSTED_* source is blocked by default
 * unless the user has explicitly confirmed it, Iris is not paused, and
 * AutonomyEngine tier rules are satisfied. Independent of regex filtering.
 */
object UntrustedTextToolGate {
    fun evaluateToolDispatch(
        source: InputTrustSource,
        toolTier: AutonomyTier,
        userExplicitlyConfirmed: Boolean,
        isIrisPaused: Boolean,
        actionKey: String = "",
        alwaysAllowKeys: Set<String> = emptySet(),
    ): ToolGateDecision {
        if (isIrisPaused) {
            return ToolGateDecision(
                allowed = false,
                requiresConfirmation = false,
                reason = "Iris is paused — all tool actions are blocked.",
                autonomyDecision = AutonomyDecision.BLOCKED_PAUSED,
            )
        }

        val autonomyDecision = AutonomyEngine.evaluate(
            tier = toolTier,
            actionKey = actionKey,
            isPaused = isIrisPaused,
            alwaysAllowKeys = alwaysAllowKeys,
        )

        if (source != InputTrustSource.USER_DIRECT) {
            if (!userExplicitlyConfirmed) {
                return ToolGateDecision(
                    allowed = false,
                    requiresConfirmation = true,
                    reason = "Blocked tool request from ${source.label}: explicit user confirmation required.",
                    autonomyDecision = AutonomyDecision.REQUIRE_CONFIRMATION,
                )
            }
            return when (autonomyDecision) {
                AutonomyDecision.BLOCKED_PAUSED -> ToolGateDecision(
                    allowed = false,
                    requiresConfirmation = false,
                    reason = "Iris is paused.",
                    autonomyDecision = autonomyDecision,
                )
                AutonomyDecision.REQUIRE_CONFIRMATION,
                AutonomyDecision.RUN_IMMEDIATELY -> ToolGateDecision(
                    allowed = true,
                    requiresConfirmation = false,
                    reason = "User explicitly confirmed tool dispatch from ${source.label}.",
                    autonomyDecision = autonomyDecision,
                )
            }
        }

        return when (autonomyDecision) {
            AutonomyDecision.RUN_IMMEDIATELY -> ToolGateDecision(
                allowed = true,
                requiresConfirmation = false,
                reason = "Allowed by ${toolTier.label}.",
                autonomyDecision = autonomyDecision,
            )
            AutonomyDecision.REQUIRE_CONFIRMATION -> {
                if (userExplicitlyConfirmed) {
                    ToolGateDecision(
                        allowed = true,
                        requiresConfirmation = false,
                        reason = "User explicitly confirmed ${toolTier.label} action.",
                        autonomyDecision = autonomyDecision,
                    )
                } else {
                    ToolGateDecision(
                        allowed = false,
                        requiresConfirmation = true,
                        reason = "${toolTier.label} requires user confirmation.",
                        autonomyDecision = autonomyDecision,
                    )
                }
            }
            AutonomyDecision.BLOCKED_PAUSED -> ToolGateDecision(
                allowed = false,
                requiresConfirmation = false,
                reason = "Iris is paused.",
                autonomyDecision = autonomyDecision,
            )
        }
    }
}
