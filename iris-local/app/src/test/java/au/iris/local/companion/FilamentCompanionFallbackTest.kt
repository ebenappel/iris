package au.iris.local.companion

import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FilamentCompanionFallbackTest {

    @Test
    fun animationLevelOffTriggersFallbackTo2d() {
        val decision = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.OFF,
            availableRamMb = 2400L,
            isLowEnergyMode = false,
            companionVisible = true,
            companionSilenced = false,
            filamentOptInEnabled = true,
        )
        assertFalse(decision.useFilament3d)
        assertNotNull(decision.fallbackReason)
        assertTrue(decision.fallbackReason!!.contains("OFF", ignoreCase = true))
    }

    @Test
    fun lowMemoryBudgetTriggersFallbackTo2d() {
        val justBelowThreshold = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = MIN_MAIN_FILAMENT_RAM_MB - 1L,
            isLowEnergyMode = false,
            companionVisible = true,
            companionSilenced = false,
            filamentOptInEnabled = true,
        )
        assertFalse(justBelowThreshold.useFilament3d)
        assertNotNull(justBelowThreshold.fallbackReason)
        assertTrue(justBelowThreshold.fallbackReason!!.contains("RAM", ignoreCase = true))

        val criticallyLow = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.FULL,
            availableRamMb = 512L,
        )
        assertFalse(criticallyLow.useFilament3d)
        assertNotNull(criticallyLow.fallbackReason)
    }

    @Test
    fun lowEnergyModeTriggersFallbackTo2d() {
        val decision = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            isLowEnergyMode = true,
        )
        assertFalse(decision.useFilament3d)
        assertNotNull(decision.fallbackReason)
        assertTrue(decision.fallbackReason!!.contains("Low-Energy", ignoreCase = true))
    }

    @Test
    fun hiddenOrSilencedCompanionTriggersFallbackTo2d() {
        val hiddenDecision = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            companionVisible = false,
        )
        assertFalse(hiddenDecision.useFilament3d)
        assertNotNull(hiddenDecision.fallbackReason)

        val silencedDecision = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = 2400L,
            companionSilenced = true,
        )
        assertFalse(silencedDecision.useFilament3d)
        assertNotNull(silencedDecision.fallbackReason)
    }

    @Test
    fun sufficientMemoryAndEnabledComfortControlsAllowFilament3d() {
        val atThreshold = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.GENTLE,
            availableRamMb = MIN_MAIN_FILAMENT_RAM_MB,
            isLowEnergyMode = false,
            companionVisible = true,
            companionSilenced = false,
            filamentOptInEnabled = true,
        )
        assertTrue(atThreshold.useFilament3d)
        assertNull(atThreshold.fallbackReason)

        val ampleRam = evaluateFilamentMainCompanion(
            themeId = IrisThemeId.LITTLE_VIKING,
            effectiveAnimationLevel = AnimationLevel.FULL,
            availableRamMb = 3200L,
        )
        assertTrue(ampleRam.useFilament3d)
        assertNull(ampleRam.fallbackReason)
    }

    @Test
    fun themeCatalogWiresFilamentRendererOnlyForLittleVikingWhenOptedIn() {
        val viking3d = IrisThemeCatalog.companionRendererFor(
            themeId = IrisThemeId.LITTLE_VIKING,
            companion3dConfig = Companion3dConfig(enabled = true),
        )
        assertTrue(viking3d is Filament3dCompanionRenderer)

        val viking2d = IrisThemeCatalog.companionRendererFor(
            themeId = IrisThemeId.LITTLE_VIKING,
            companion3dConfig = Companion3dConfig(enabled = false),
        )
        assertSame(ComposeLayeredCompanionRenderer, viking2d)

        val calmRenderer = IrisThemeCatalog.companionRendererFor(
            themeId = IrisThemeId.CALM,
            companion3dConfig = Companion3dConfig(enabled = true),
        )
        assertSame(ComposeLayeredCompanionRenderer, calmRenderer)
    }

    @Test
    fun vikingLightingAndExposureConstantsAreBalanced() {
        assertTrue(VIKING_KEY_LIGHT_INTENSITY > 95_000f)
        assertTrue(VIKING_FILL_LIGHT_INTENSITY in 20_000f..VIKING_KEY_LIGHT_INTENSITY)
        assertTrue(VIKING_AMBIENT_INTENSITY in 10_000f..60_000f)
        assertTrue(VIKING_EXPOSURE_BOOST in 1.05f..1.6f)
    }
}
