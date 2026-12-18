package au.iris.local.companion

enum class AutonomyTier(val label: String) {
    TIER_A_AUTO("Tier A · Auto"),
    TIER_B_CONFIRM_OR_ALWAYS("Tier B · Confirm or Always Allow"),
    TIER_C_ALWAYS_CONFIRM("Tier C · Always Confirm"),
}

enum class AutonomyDecision {
    RUN_IMMEDIATELY,
    REQUIRE_CONFIRMATION,
    BLOCKED_PAUSED,
}

object AutonomyActionKeys {
    const val DEVICE_TORCH = "device_torch"
    const val DEVICE_VOLUME = "device_volume"
    const val DEVICE_BRIGHTNESS = "device_brightness"
    const val DEVICE_DND = "device_dnd"
    const val DEVICE_MAPS = "device_maps"
    const val DEVICE_DIAL = "device_dial"
    const val VOICE_MACRO = "voice_macro"
    const val ACTIVITY_LOG = "activity_log"
    const val LOCAL_ALARM = "local_alarm"
    const val LOCAL_TIMER = "local_timer"
    const val LOCAL_CALENDAR = "local_calendar"
    const val LOCAL_NOTE = "local_note"
    const val LOCAL_REMINDER = "local_reminder"
    const val LOCAL_OPEN_APP = "local_open_app"

    val tierBToggleOptions: List<Pair<String, String>> = listOf(
        DEVICE_DND to "Do Not Disturb",
        DEVICE_MAPS to "Maps Navigation",
        VOICE_MACRO to "Voice Macros",
    )
}

object AutonomyEngine {
    fun evaluate(
        tier: AutonomyTier,
        actionKey: String,
        isPaused: Boolean,
        alwaysAllowKeys: Set<String>,
    ): AutonomyDecision {
        if (isPaused) {
            return AutonomyDecision.BLOCKED_PAUSED
        }
        return when (tier) {
            AutonomyTier.TIER_A_AUTO -> AutonomyDecision.RUN_IMMEDIATELY
            AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS -> {
                if (actionKey in alwaysAllowKeys) {
                    AutonomyDecision.RUN_IMMEDIATELY
                } else {
                    AutonomyDecision.REQUIRE_CONFIRMATION
                }
            }
            AutonomyTier.TIER_C_ALWAYS_CONFIRM -> AutonomyDecision.REQUIRE_CONFIRMATION
        }
    }
}
