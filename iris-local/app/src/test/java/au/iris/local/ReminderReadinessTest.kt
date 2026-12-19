package au.iris.local

import au.iris.local.system.reminderReadinessMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderReadinessTest {

    @Test
    fun allGoodSaysReady() {
        assertTrue(reminderReadinessMessage(true, true).startsWith("Reminders are ready"))
    }

    @Test
    fun eachProblemHasItsOwnMessage() {
        val both = reminderReadinessMessage(false, false)
        val notifOnly = reminderReadinessMessage(false, true)
        val exactOnly = reminderReadinessMessage(true, false)
        assertEquals(3, setOf(both, notifOnly, exactOnly).size)
        assertNotEquals(reminderReadinessMessage(true, true), exactOnly)
    }
}
