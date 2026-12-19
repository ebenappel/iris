package au.iris.local

import au.iris.local.tools.ReminderTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderTimingTest {
    private val zone = ZoneId.of("Australia/Sydney")

    // Saturday 19 December 2026, 10:00 PM in Sydney.
    private val now = ms(2026, 12, 19, 22, 0)
    private val today = LocalDate.of(2026, 12, 19)

    private fun ms(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun timing(date: String, time: String, lead: Int = 60) =
        ReminderTiming.appointmentTiming(date, time, now, zone, lead)

    @Test
    fun parseTimeHandlesMeridiemAndTwentyFourHour() {
        assertEquals(LocalTime.of(10, 30), ReminderTiming.parseTime("10:30 AM"))
        assertEquals(LocalTime.of(8, 0), ReminderTiming.parseTime("8 am"))
        assertEquals(LocalTime.of(0, 0), ReminderTiming.parseTime("12:00 AM"))
        assertEquals(LocalTime.of(12, 0), ReminderTiming.parseTime("12 pm"))
        assertEquals(LocalTime.of(14, 30), ReminderTiming.parseTime("14:30"))
        assertEquals(LocalTime.of(18, 5), ReminderTiming.parseTime("6:05pm"))
    }

    @Test
    fun parseTimeRejectsAmbiguousAndPlaceholderText() {
        assertNull(ReminderTiming.parseTime("Time to confirm"))
        assertNull(ReminderTiming.parseTime("10:30"))
        assertNull(ReminderTiming.parseTime("10"))
        assertNull(ReminderTiming.parseTime("13 pm"))
        assertNull(ReminderTiming.parseTime("9:75 am"))
    }

    @Test
    fun parseDateHandlesNamedNumericAndRelativeDates() {
        val expected = LocalDate.of(2026, 12, 24)
        assertEquals(expected, ReminderTiming.parseDate("24 Dec 2026", today))
        assertEquals(expected, ReminderTiming.parseDate("24 December 2026", today))
        assertEquals(expected, ReminderTiming.parseDate("24/12/26", today))
        assertEquals(expected, ReminderTiming.parseDate("24-12-2026", today))
        assertEquals(LocalDate.of(2026, 12, 20), ReminderTiming.parseDate("tomorrow", today))
        assertEquals(LocalDate.of(2027, 9, 5), ReminderTiming.parseDate("5 sept 2027", today))
    }

    @Test
    fun parseDateWithoutYearUsesNextOccurrence() {
        assertEquals(LocalDate.of(2027, 1, 5), ReminderTiming.parseDate("5 Jan", today))
        assertEquals(LocalDate.of(2027, 12, 15), ReminderTiming.parseDate("15 Dec", today))
        assertEquals(LocalDate.of(2026, 12, 19), ReminderTiming.parseDate("19 Dec", today))
    }

    @Test
    fun parseDateRejectsInvalidAndPlaceholderText() {
        assertNull(ReminderTiming.parseDate("Upcoming", today))
        assertNull(ReminderTiming.parseDate("31 Feb 2027", today))
        assertNull(ReminderTiming.parseDate("32 Jan 2027", today))
        assertNull(ReminderTiming.parseDate("5 foo 2027", today))
    }

    @Test
    fun appointmentTimingUsesExtractedDateAndLeadTime() {
        val result = timing("24 Dec 2026", "10:30 AM")
        assertNotNull(result)
        assertEquals(ms(2026, 12, 24, 10, 30), result!!.appointmentAtMillis)
        assertEquals(ms(2026, 12, 24, 9, 30), result.triggerAtMillis)

        val shortLead = timing("24 Dec 2026", "10:30 AM", lead = 15)
        assertEquals(ms(2026, 12, 24, 10, 15), shortLead!!.triggerAtMillis)
    }

    @Test
    fun appointmentTimingHandlesTomorrowAndWeekdays() {
        val tomorrow = timing("tomorrow", "8am")
        assertEquals(ms(2026, 12, 20, 8, 0), tomorrow!!.appointmentAtMillis)
        assertEquals(ms(2026, 12, 20, 7, 0), tomorrow.triggerAtMillis)

        val monday = timing("Monday", "9:00 am")
        assertEquals(ms(2026, 12, 21, 9, 0), monday!!.appointmentAtMillis)

        val laterToday = timing("Saturday", "11:30 pm")
        assertEquals(ms(2026, 12, 19, 23, 30), laterToday!!.appointmentAtMillis)

        val passedToday = timing("Saturday", "9 am")
        assertEquals(ms(2026, 12, 26, 9, 0), passedToday!!.appointmentAtMillis)
    }

    @Test
    fun appointmentTimingNeverFiresInThePastOrAfterTheAppointment() {
        val soon = timing("19 Dec 2026", "10:20 PM")
        assertEquals(ms(2026, 12, 19, 22, 20), soon!!.appointmentAtMillis)
        assertEquals(now + 60_000L, soon.triggerAtMillis)

        val almostNow = timing("19 Dec 2026", "10:01 PM")
        assertEquals(now + 60_000L, almostNow!!.appointmentAtMillis)
        assertEquals(now + 60_000L, almostNow.triggerAtMillis)
    }

    @Test
    fun appointmentTimingReturnsNullWhenUnreadableOrPast() {
        assertNull(timing("19 Dec 2026", "10:00 PM"))
        assertNull(timing("1 Jan 2026", "9 am"))
        assertNull(timing("Upcoming", "9 am"))
        assertNull(timing("24 Dec 2026", "Time to confirm"))
        assertNull(timing("24 Dec 2026", "10:30"))
    }
}
