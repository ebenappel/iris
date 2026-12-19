package au.iris.local.system

/** Pure helper (JVM-testable): one calm sentence about whether reminders can work properly. */
fun reminderReadinessMessage(notificationsOn: Boolean, exactAlarmsAllowed: Boolean): String = when {
    notificationsOn && exactAlarmsAllowed ->
        "Reminders are ready: notifications are on and exact timing is allowed."
    !notificationsOn && !exactAlarmsAllowed ->
        "Notifications are off and exact timing is not allowed, so reminders may not show up on time."
    !notificationsOn ->
        "Notifications are off, so reminders cannot show up."
    else ->
        "Exact timing is not allowed, so reminders may arrive a little late."
}
