package au.iris.local.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VikingLightingScheduleTest {

    @Test
    fun baseIntensitiesMatchAcceptedVc01Constants() {
        assertEquals(VIKING_KEY_LIGHT_INTENSITY, VikingLightingSchedule.BASE_KEY_INTENSITY, 0.01f)
        assertEquals(VIKING_FILL_LIGHT_INTENSITY, VikingLightingSchedule.BASE_FILL_INTENSITY, 0.01f)
        assertEquals(VIKING_AMBIENT_INTENSITY, VikingLightingSchedule.BASE_AMBIENT_INTENSITY, 0.01f)
        assertEquals(107_500f, VikingLightingSchedule.BASE_KEY_INTENSITY, 0.01f)
        assertEquals(22_500f, VikingLightingSchedule.BASE_FILL_INTENSITY, 0.01f)
        assertEquals(17_500f, VikingLightingSchedule.BASE_AMBIENT_INTENSITY, 0.01f)
    }

    @Test
    fun slotTransitionsAtExactBoundaryHours() {
        // NIGHT -> MORNING boundary (05:xx -> 06:00)
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(5))
        assertEquals(VikingLightingSlot.MORNING, VikingLightingSchedule.slotForHour(6))

        // MORNING -> DAY boundary (10:xx -> 11:00)
        assertEquals(VikingLightingSlot.MORNING, VikingLightingSchedule.slotForHour(10))
        assertEquals(VikingLightingSlot.DAY, VikingLightingSchedule.slotForHour(11))

        // DAY -> EVENING boundary (16:xx -> 17:00)
        assertEquals(VikingLightingSlot.DAY, VikingLightingSchedule.slotForHour(16))
        assertEquals(VikingLightingSlot.EVENING, VikingLightingSchedule.slotForHour(17))

        // EVENING -> NIGHT boundary (20:xx -> 21:00)
        assertEquals(VikingLightingSlot.EVENING, VikingLightingSchedule.slotForHour(20))
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(21))

        // Midnight wrap-around
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(23))
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(0))
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(24))
        assertEquals(VikingLightingSlot.NIGHT, VikingLightingSchedule.slotForHour(-1))
    }

    @Test
    fun morningAndDayUseFullBaselineWithoutOverExposure() {
        val morning = VikingLightingSchedule.presetForHour(8)
        assertEquals(VikingLightingSlot.MORNING, morning.slot)
        assertEquals(1.0f, morning.keyMultiplier, 0.001f)
        assertEquals(1.0f, morning.fillMultiplier, 0.001f)
        assertEquals(1.0f, morning.ambientMultiplier, 0.001f)
        assertEquals(107_500f, morning.keyIntensity, 0.1f)
        assertTrue("Morning should have subtle warm tint (r > b)", morning.keyColor.r > morning.keyColor.b)

        val day = VikingLightingSchedule.presetForHour(13)
        assertEquals(VikingLightingSlot.DAY, day.slot)
        assertEquals(1.0f, day.keyMultiplier, 0.001f)
        assertEquals(1.0f, day.fillMultiplier, 0.001f)
        assertEquals(1.0f, day.ambientMultiplier, 0.001f)
        assertEquals(107_500f, day.keyIntensity, 0.1f)
        assertTrue("Day should be more neutral than Morning (higher blue channel)", day.keyColor.b > morning.keyColor.b)
    }

    @Test
    fun eveningAppliesWarmAmberTintAndReducedKeyLight() {
        val day = VikingLightingSchedule.presetForHour(14)
        val evening = VikingLightingSchedule.presetForHour(19)

        assertEquals(VikingLightingSlot.EVENING, evening.slot)
        assertEquals(0.88f, evening.keyMultiplier, 0.001f)
        assertEquals(107_500f * 0.88f, evening.keyIntensity, 0.1f)
        assertTrue("Evening key should be warmer than day (lower blue)", evening.keyColor.b < day.keyColor.b)
        assertTrue("Evening fill should be warmer than day (lower blue)", evening.fillColor.b < day.fillColor.b)
    }

    @Test
    fun nightAppliesDimmedTwilightAndOptionalAuroraBorealHue() {
        val standardNight = VikingLightingSchedule.presetForHour(23, auroraNight = false)
        val auroraNight = VikingLightingSchedule.presetForHour(23, auroraNight = true)

        assertEquals(VikingLightingSlot.NIGHT, standardNight.slot)
        assertFalse(standardNight.auroraNight)
        assertEquals(0.65f, standardNight.keyMultiplier, 0.001f)
        assertEquals(107_500f * 0.65f, standardNight.keyIntensity, 0.1f)
        assertTrue(
            "Night should have higher ambient-to-key ratio than day",
            (standardNight.ambientMultiplier / standardNight.keyMultiplier) > 1.3f,
        )

        assertEquals(VikingLightingSlot.NIGHT, auroraNight.slot)
        assertTrue(auroraNight.auroraNight)
        assertEquals(0.65f, auroraNight.keyMultiplier, 0.001f)
        assertNotEquals(standardNight.keyColor, auroraNight.keyColor)
        assertTrue(
            "Aurora night should carry subtle boreal green/teal hue (g > r)",
            auroraNight.keyColor.g > auroraNight.keyColor.r && auroraNight.ambientColor.g > auroraNight.ambientColor.r,
        )

        // Aurora flag has no effect during daytime
        val dayWithAuroraFlag = VikingLightingSchedule.presetForHour(12, auroraNight = true)
        assertFalse(dayWithAuroraFlag.auroraNight)
    }

    @Test
    fun allScheduleHoursAndCustomMultipliersClampStrictlyAtOrBelowOne() {
        for (hour in 0..23) {
            for (aurora in listOf(false, true)) {
                val preset = VikingLightingSchedule.presetForHour(hour, auroraNight = aurora)
                assertTrue("keyMultiplier > 1.0 at hour $hour", preset.keyMultiplier in 0f..1.0f)
                assertTrue("fillMultiplier > 1.0 at hour $hour", preset.fillMultiplier in 0f..1.0f)
                assertTrue("ambientMultiplier > 1.0 at hour $hour", preset.ambientMultiplier in 0f..1.0f)
                assertTrue("keyIntensity over baseline at hour $hour", preset.keyIntensity <= VikingLightingSchedule.BASE_KEY_INTENSITY)
                assertTrue("fillIntensity over baseline at hour $hour", preset.fillIntensity <= VikingLightingSchedule.BASE_FILL_INTENSITY)
                assertTrue("ambientIntensity over baseline at hour $hour", preset.ambientIntensity <= VikingLightingSchedule.BASE_AMBIENT_INTENSITY)
            }
        }

        // Direct clamp verification against extreme / invalid values
        assertEquals(1.0f, VikingLightingSchedule.clampMultiplier(1.5f), 0f)
        assertEquals(1.0f, VikingLightingSchedule.clampMultiplier(10.0f), 0f)
        assertEquals(0.0f, VikingLightingSchedule.clampMultiplier(-0.4f), 0f)
        assertEquals(0.0f, VikingLightingSchedule.clampMultiplier(Float.NaN), 0f)
        assertEquals(0.0f, VikingLightingSchedule.clampMultiplier(Float.POSITIVE_INFINITY), 0f)

        val clampedPreset = VikingLightingSchedule.buildPreset(
            slot = VikingLightingSlot.DAY,
            auroraNight = false,
            keyColor = VikingLightRgb(1.4f, 1.0f, -0.2f),
            fillColor = VikingLightRgb(1.0f, 1.0f, 1.0f),
            ambientColor = VikingLightRgb(1.0f, 1.0f, 1.0f),
            keyMultiplier = 2.0f,
            fillMultiplier = 1.3f,
            ambientMultiplier = 1.25f,
        )
        assertEquals(1.0f, clampedPreset.keyMultiplier, 0f)
        assertEquals(1.0f, clampedPreset.fillMultiplier, 0f)
        assertEquals(1.0f, clampedPreset.ambientMultiplier, 0f)
        assertEquals(VikingLightingSchedule.BASE_KEY_INTENSITY, clampedPreset.keyIntensity, 0.01f)
        assertEquals(1.0f, clampedPreset.keyColor.r, 0f)
        assertEquals(0.0f, clampedPreset.keyColor.b, 0f)
    }
}
