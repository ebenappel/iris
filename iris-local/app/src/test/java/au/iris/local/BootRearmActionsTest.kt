package au.iris.local

import au.iris.local.tools.isRearmAction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootRearmActionsTest {

    @Test
    fun rebootUpdateAndExactAlarmChangesRearm() {
        assertTrue(isRearmAction("android.intent.action.BOOT_COMPLETED"))
        assertTrue(isRearmAction("android.intent.action.MY_PACKAGE_REPLACED"))
        assertTrue(isRearmAction("android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"))
    }

    @Test
    fun clockAndTimeZoneChangesRearm() {
        assertTrue(isRearmAction("android.intent.action.TIME_SET"))
        assertTrue(isRearmAction("android.intent.action.TIMEZONE_CHANGED"))
    }

    @Test
    fun otherEventsAreIgnored() {
        assertFalse(isRearmAction(null))
        assertFalse(isRearmAction(""))
        assertFalse(isRearmAction("android.intent.action.SCREEN_ON"))
    }
}
