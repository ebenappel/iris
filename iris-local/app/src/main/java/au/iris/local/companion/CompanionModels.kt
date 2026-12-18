package au.iris.local.companion

import java.util.UUID

data class MoodCheckIn(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val levelLabel: String,
    val note: String = "",
)

data class SupportServiceEntry(
    val id: String,
    val name: String,
    val numberDisplay: String,
    val dialNumber: String,
    val smsNumber: String? = null,
    val availability: String,
    val description: String,
)

object CompanionSupportCatalog {
    val services: List<SupportServiceEntry> = listOf(
        SupportServiceEntry(
            id = "emergency",
            name = "Emergency (Immediate danger)",
            numberDisplay = "000",
            dialNumber = "000",
            availability = "24/7 Australia-wide",
            description = "Police, Fire, or Ambulance when someone is in immediate danger.",
        ),
        SupportServiceEntry(
            id = "lifeline",
            name = "Lifeline",
            numberDisplay = "13 11 14",
            dialNumber = "131114",
            smsNumber = "0477131114",
            availability = "24/7 crisis support · SMS 0477 13 11 14",
            description = "Free, confidential crisis support and suicide prevention.",
        ),
        SupportServiceEntry(
            id = "beyond-blue",
            name = "Beyond Blue",
            numberDisplay = "1300 22 4636",
            dialNumber = "1300224636",
            availability = "24/7 mental wellbeing",
            description = "Support for anxiety, low mood, and feeling overwhelmed.",
        ),
        SupportServiceEntry(
            id = "suicide-callback",
            name = "Suicide Call Back Service",
            numberDisplay = "1300 659 467",
            dialNumber = "1300659467",
            availability = "24/7 phone & online counselling",
            description = "Free 24/7 counselling if you are feeling unsafe or supporting someone else.",
        ),
        SupportServiceEntry(
            id = "13yarn",
            name = "13YARN",
            numberDisplay = "13 92 76",
            dialNumber = "139276",
            availability = "24/7 Aboriginal & Torres Strait Islander support",
            description = "Confidential, culturally safe yarn with an Aboriginal or Torres Strait Islander Crisis Supporter.",
        ),
    )

    val moodPresets: List<String> = listOf(
        "Steady",
        "Tired",
        "Overwhelmed",
        "Low",
        "Anxious",
    )

    val gentleGroundingSteps: List<String> = listOf(
        "1. Put both feet flat on the floor and let your shoulders drop.",
        "2. Breathe in gently for 4 seconds, then breathe out slowly for 6 seconds.",
        "3. Name 3 ordinary things you can see around you right now.",
        "4. You do not have to solve everything tonight — reaching out is enough.",
    )
}

fun isWithinQuietHours(currentHour: Int, startHour: Int, endHour: Int): Boolean {
    val hour = ((currentHour % 24) + 24) % 24
    val start = ((startHour % 24) + 24) % 24
    val end = ((endHour % 24) + 24) % 24
    if (start == end) return false
    return if (start < end) {
        hour in start until end
    } else {
        hour >= start || hour < end
    }
}
