package au.iris.local.briefing

import au.iris.local.companion.AutonomyActionKeys
import au.iris.local.companion.AutonomyTier
import au.iris.local.tools.LocalReminder
import java.util.UUID

data class RoutineStep(
    val index: Int,
    val title: String,
    val appSource: String,
    val detail: String,
    val autonomyTier: AutonomyTier,
    val actionKey: String,
)

data class CrossAppRoutinePlan(
    val goal: String,
    val summary: String,
    val steps: List<RoutineStep>,
    val requiresTierCConfirmation: Boolean,
)

data class ActHelperLink(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
)

data class ActRenewalTemplate(
    val id: String,
    val title: String,
    val description: String,
    val reminderMessage: String,
    val defaultDaysAhead: Int,
)

object CrossAppRoutineEngine {
    fun planCrossAppRoutine(goal: String): CrossAppRoutinePlan {
        val cleanGoal = goal.trim().ifBlank { "Organise my day calmly" }
        val lower = cleanGoal.lowercase()

        val steps = when {
            lower.contains("specialist") ||
                (lower.contains("email") && (lower.contains("calendar") || lower.contains("clash") || lower.contains("event"))) ||
                lower.contains("doctor") ||
                lower.contains("gp") -> listOf(
                RoutineStep(
                    index = 1,
                    title = "Find specialist email & referral details",
                    appSource = "Gmail & Saved Notes",
                    detail = "Search recent messages and local notes for clinic name, date, and location.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.ACTIVITY_LOG,
                ),
                RoutineStep(
                    index = 2,
                    title = "Check calendar clashes & 30 min buffer",
                    appSource = "Calendar",
                    detail = "Compare proposed appointment time against existing events and travel buffer.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.LOCAL_CALENDAR,
                ),
                RoutineStep(
                    index = 3,
                    title = "Add appointment event to calendar",
                    appSource = "Calendar",
                    detail = "Create the calendar entry only after your explicit Tier C confirmation.",
                    autonomyTier = AutonomyTier.TIER_C_ALWAYS_CONFIRM,
                    actionKey = AutonomyActionKeys.LOCAL_CALENDAR,
                ),
                RoutineStep(
                    index = 4,
                    title = "Set departure & prep reminder",
                    appSource = "Offline Reminders",
                    detail = "Schedule a gentle reminder with your referral note attached.",
                    autonomyTier = AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS,
                    actionKey = AutonomyActionKeys.LOCAL_REMINDER,
                ),
            )

            lower.contains("prepare") || lower.contains("prep") || lower.contains("appointment") -> listOf(
                RoutineStep(
                    index = 1,
                    title = "Gather matching notes & questions",
                    appSource = "Saved Notes & Memory",
                    detail = "Pull relevant notes, scripts, and recent check-ins for the appointment.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.LOCAL_NOTE,
                ),
                RoutineStep(
                    index = 2,
                    title = "Check Canberra weather & travel buffer",
                    appSource = "Weather & Calendar",
                    detail = "Confirm 30 min travel/rest buffer and local Greenway/Canberra conditions.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.LOCAL_CALENDAR,
                ),
                RoutineStep(
                    index = 3,
                    title = "Set leave-home reminder",
                    appSource = "Offline Reminders",
                    detail = "Schedule an offline alarm/reminder before you need to head out.",
                    autonomyTier = AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS,
                    actionKey = AutonomyActionKeys.LOCAL_REMINDER,
                ),
            )

            lower.contains("bill") || lower.contains("shopping") || lower.contains("weekly") || lower.contains("grocer") -> listOf(
                RoutineStep(
                    index = 1,
                    title = "Review extracted bills & due dates",
                    appSource = "Bills & Receipts",
                    detail = "Summarise upcoming due dates and amounts without modifying accounts.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.ACTIVITY_LOG,
                ),
                RoutineStep(
                    index = 2,
                    title = "Group shopping list by supermarket aisle",
                    appSource = "Life & Web Hub",
                    detail = "Sort groceries into Produce, Bakery, Dairy, Pantry, and Freezer.",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.LOCAL_NOTE,
                ),
                RoutineStep(
                    index = 3,
                    title = "Set bill payment reminder",
                    appSource = "Offline Reminders",
                    detail = "Create a local reminder two days before the earliest due date.",
                    autonomyTier = AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS,
                    actionKey = AutonomyActionKeys.LOCAL_REMINDER,
                ),
            )

            else -> listOf(
                RoutineStep(
                    index = 1,
                    title = "Search local notes & calendar context",
                    appSource = "Notes, Memory & Calendar",
                    detail = "Gather read-only context relevant to \"$cleanGoal\".",
                    autonomyTier = AutonomyTier.TIER_A_AUTO,
                    actionKey = AutonomyActionKeys.LOCAL_NOTE,
                ),
                RoutineStep(
                    index = 2,
                    title = "Draft a calm local reminder",
                    appSource = "Offline Reminders",
                    detail = "Offer a single small next step as an offline reminder.",
                    autonomyTier = AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS,
                    actionKey = AutonomyActionKeys.LOCAL_REMINDER,
                ),
                RoutineStep(
                    index = 3,
                    title = "Confirm any external calendar or message action",
                    appSource = "Workspace Bridge",
                    detail = "Pause and ask for explicit Tier C approval before any external write.",
                    autonomyTier = AutonomyTier.TIER_C_ALWAYS_CONFIRM,
                    actionKey = AutonomyActionKeys.LOCAL_CALENDAR,
                ),
            )
        }

        val hasTierC = steps.any { it.autonomyTier == AutonomyTier.TIER_C_ALWAYS_CONFIRM }
        val summary = "${steps.size} steps planned · " + if (hasTierC) {
            "Includes Tier C confirmation before any external write."
        } else {
            "Read-only & local steps only (respects Pause Iris)."
        }

        return CrossAppRoutinePlan(
            goal = cleanGoal,
            summary = summary,
            steps = steps,
            requiresTierCConfirmation = hasTierC,
        )
    }

    fun actLocalHelpers(): List<ActHelperLink> = listOf(
        ActHelperLink(
            id = "transport_canberra",
            title = "Transport Canberra Journey Planner",
            subtitle = "Plan bus and light rail trips across Canberra & Tuggeranong",
            url = "https://www.transport.act.gov.au/",
        ),
        ActHelperLink(
            id = "access_canberra",
            title = "Access Canberra Services",
            subtitle = "ACT licences, rego, concessions, and local service centres",
            url = "https://www.accesscanberra.act.gov.au/",
        ),
    )

    fun actRenewalTemplates(): List<ActRenewalTemplate> = listOf(
        ActRenewalTemplate(
            id = "myway_concession",
            title = "MyWay / Seniors / Concession Card",
            description = "Check concession card expiry and MyWay travel balance.",
            reminderMessage = "Check MyWay / Seniors / Concession Card renewal",
            defaultDaysAhead = 30,
        ),
        ActRenewalTemplate(
            id = "act_rego",
            title = "Vehicle Registration (ACT)",
            description = "Review ACT rego renewal notice, CTP, and roadworthy status.",
            reminderMessage = "Check ACT Vehicle Registration renewal",
            defaultDaysAhead = 14,
        ),
        ActRenewalTemplate(
            id = "medicare_ndis",
            title = "Medicare / NDIS Review",
            description = "Prepare notes and receipts ahead of Medicare or NDIS plan review.",
            reminderMessage = "Prepare notes for Medicare / NDIS review",
            defaultDaysAhead = 21,
        ),
    )

    fun buildRenewalReminder(
        template: ActRenewalTemplate,
        nowMs: Long = System.currentTimeMillis(),
    ): LocalReminder {
        val triggerMs = nowMs + template.defaultDaysAhead.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        return LocalReminder(
            id = UUID.randomUUID().toString(),
            message = template.reminderMessage,
            triggerAtMillis = triggerMs,
            isDone = false,
        )
    }
}
