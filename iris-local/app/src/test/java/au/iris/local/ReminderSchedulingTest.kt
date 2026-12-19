package au.iris.local

import au.iris.local.tools.ReminderScheduling
import au.iris.local.tools.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulingTest {
    @Test
    fun exactAlarmWithNotificationsOnHasNoWarning() {
        assertNull(ReminderScheduling.describeOutcome(ScheduleMode.EXACT, notificationsAllowed = true))
    }

    @Test
    fun inexactAlarmWarnsAboutPossibleDelay() {
        val warning = ReminderScheduling.describeOutcome(ScheduleMode.INEXACT, notificationsAllowed = true)
        assertNotNull(warning)
        assertTrue(warning!!.contains("a few minutes late"))
    }

    @Test
    fun deniedNotificationsAreReportedBeforeAnythingElse() {
        val exact = ReminderScheduling.describeOutcome(ScheduleMode.EXACT, notificationsAllowed = false)
        val inexact = ReminderScheduling.describeOutcome(ScheduleMode.INEXACT, notificationsAllowed = false)
        assertTrue(exact!!.contains("Notifications are off"))
        assertEquals(exact, inexact)
    }

    @Test
    fun unavailableAlarmServiceAndFailedSaveAreReported() {
        val unavailable = ReminderScheduling.describeOutcome(ScheduleMode.UNAVAILABLE, notificationsAllowed = true)
        assertTrue(unavailable!!.contains("may not alert you"))
        assertEquals(
            "Could not save that reminder.",
            ReminderScheduling.describeOutcome(ScheduleMode.NOT_SAVED, notificationsAllowed = true),
        )
    }

    @Test
    fun renewalMessageStatesItIsACheckInNotTheExpiryDate() {
        assertEquals(
            "Check ACT Vehicle Registration renewal (check-in set for 14 days from now)",
            ReminderScheduling.renewalCheckInMessage("Check ACT Vehicle Registration renewal", 14),
        )
        assertEquals(
            "Prepare notes (check-in set for 1 day from now)",
            ReminderScheduling.renewalCheckInMessage(" Prepare notes ", 0),
        )
    }
}
