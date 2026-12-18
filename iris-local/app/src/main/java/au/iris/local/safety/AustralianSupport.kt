package au.iris.local.safety

import android.content.Context
import android.content.Intent
import android.net.Uri

data class SupportContact(
    val id: String,
    val name: String,
    val numberDisplay: String,
    val dialNumber: String,
    val availability: String,
    val description: String,
)

object AustralianSupport {
    val contacts: List<SupportContact> = listOf(
        SupportContact(
            id = "emergency",
            name = "Emergency (Triple Zero)",
            numberDisplay = "000",
            dialNumber = "000",
            availability = "24/7 Australia-wide",
            description = "Police, Fire, or Ambulance when someone is in immediate danger.",
        ),
        SupportContact(
            id = "lifeline",
            name = "Lifeline Australia",
            numberDisplay = "13 11 14",
            dialNumber = "131114",
            availability = "24/7 crisis support",
            description = "Free, confidential crisis support and suicide prevention.",
        ),
        SupportContact(
            id = "beyond-blue",
            name = "Beyond Blue",
            numberDisplay = "1300 22 4636",
            dialNumber = "1300224636",
            availability = "24/7 mental wellbeing",
            description = "Support for anxiety, depression, and feeling overwhelmed.",
        ),
        SupportContact(
            id = "suicide-callback",
            name = "Suicide Call Back Service",
            numberDisplay = "1300 659 467",
            dialNumber = "1300659467",
            availability = "24/7 telephone & online",
            description = "Free nationwide counselling for anyone affected by suicide.",
        ),
        SupportContact(
            id = "13yarn",
            name = "13YARN",
            numberDisplay = "13 92 76",
            dialNumber = "139276",
            availability = "24/7 Aboriginal & Torres Strait Islander",
            description = "Culturally safe crisis support run by Aboriginal and Torres Strait Islander people.",
        ),
        SupportContact(
            id = "healthdirect",
            name = "Healthdirect",
            numberDisplay = "1800 022 222",
            dialNumber = "1800022222",
            availability = "24/7 health advice",
            description = "Speak with a registered nurse for non-urgent health questions.",
        ),
    )

    const val CRISIS_CHECK_INTERVAL_MS = 90L * 86_400_000L
    private const val PREFS_NAME = "iris_crisis_verification"
    private const val KEY_LAST_CHECKED_MS = "last_crisis_checked_ms"

    fun isCrisisCheckDue(lastCheckedMs: Long, nowMs: Long): Boolean {
        if (lastCheckedMs <= 0L) return true
        return (nowMs - lastCheckedMs) >= CRISIS_CHECK_INTERVAL_MS
    }

    fun readLastCheckedMs(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECKED_MS, 0L)
    }

    fun markVerifiedNow(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECKED_MS, nowMs)
            .apply()
        return nowMs
    }

    fun createDialIntent(contact: SupportContact): Intent {
        return Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:${contact.dialNumber}")
        }
    }

    fun openDialer(context: Context, contact: SupportContact): Boolean {
        return try {
            val intent = createDialIntent(contact)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
