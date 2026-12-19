package au.iris.local

import au.iris.local.system.SamsungBatteryGuide
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungBatteryGuideTest {

    @Test
    fun guideIsShortAndEachStepIsOneLine() {
        assertTrue(SamsungBatteryGuide.STEPS.size in 3..8)
        SamsungBatteryGuide.STEPS.forEach { step ->
            assertTrue(step.isNotBlank())
            assertTrue(step.length <= 100)
            assertFalse(step.contains('\n'))
        }
    }

    @Test
    fun guideNamesTheUnrestrictedSetting() {
        assertTrue(SamsungBatteryGuide.STEPS.any { it.contains("Unrestricted") })
    }

    @Test
    fun freeTierNoteIsHonestAndHedged() {
        assertTrue(SamsungBatteryGuide.GEMINI_FREE_TIER_NOTE.contains("may"))
    }
}
