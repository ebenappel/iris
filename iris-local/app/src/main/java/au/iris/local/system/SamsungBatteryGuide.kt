package au.iris.local.system

/**
 * Plain-text help for keeping reminders and nightly backups reliable on a Samsung phone.
 * Pure Kotlin (JVM-testable). Menu names can differ a little between One UI versions.
 */
object SamsungBatteryGuide {
    const val TITLE = "Keep reminders reliable on your Samsung"

    const val WHY =
        "Samsung can put apps to sleep to save battery. That can delay a reminder or a nightly backup."

    val STEPS: List<String> = listOf(
        "Open Settings.",
        "Tap Apps, then tap Iris.",
        "Tap Battery.",
        "Choose Unrestricted.",
        "Go back to Settings and tap Battery.",
        "Tap Background usage limits.",
        "Turn off Put unused apps to sleep, or open Never auto sleeping apps and add Iris.",
    )

    const val MENU_NAMES_NOTE =
        "Menu names can differ slightly between One UI versions."

    const val GEMINI_FREE_TIER_NOTE =
        "On the free Gemini plan, Google may use what you send to improve its products. " +
            "Keep private details for on-device Iris."
}
