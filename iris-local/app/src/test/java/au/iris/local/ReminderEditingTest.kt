package au.iris.local

import au.iris.local.tools.ReminderEditing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderEditingTest {

    @Test
    fun shiftMovesByWholeMinutes() {
        assertEquals(1_000_000L + 15 * 60_000L, ReminderEditing.shift(1_000_000L, 15))
        assertEquals(1_000_000L - 60 * 60_000L, ReminderEditing.shift(1_000_000L, -60))
        assertEquals(1_000_000L + 1440 * 60_000L, ReminderEditing.shift(1_000_000L, 1440))
    }

    @Test
    fun startingPointKeepsFutureTimesAndMovesPastOnesAnHourOn() {
        assertEquals(5_000_000L, ReminderEditing.startingPoint(5_000_000L, 1_000_000L))
        assertEquals(1_000_000L + 60 * 60_000L, ReminderEditing.startingPoint(500_000L, 1_000_000L))
    }

    @Test
    fun saveNeedsTextAndAFutureTime() {
        assertTrue(ReminderEditing.isValid("Call GP", 2_000L, 1_000L))
        assertFalse(ReminderEditing.isValid("   ", 2_000L, 1_000L))
        assertFalse(ReminderEditing.isValid("Call GP", 1_000L, 1_000L))
        assertFalse(ReminderEditing.isValid("Call GP", 500L, 1_000L))
    }

    @Test
    fun labelsAreCalmAndLiteral() {
        assertEquals("15 min later", ReminderEditing.stepLabel(15))
        assertEquals("15 min earlier", ReminderEditing.stepLabel(-15))
        assertEquals("1 hour earlier", ReminderEditing.stepLabel(-60))
        assertEquals("1 hour later", ReminderEditing.stepLabel(60))
        assertEquals("1 day later", ReminderEditing.stepLabel(1440))
    }
}
