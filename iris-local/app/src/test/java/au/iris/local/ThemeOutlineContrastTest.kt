package au.iris.local

import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.computeContrastRatio
import au.iris.local.theme.verifyThemeOutlineContrast
import au.iris.local.theme.verifyThemeWcagContrast
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeOutlineContrastTest {

    private fun allVariants() = IrisThemeCatalog.allSpecs() +
        IrisThemeCatalog.specFor(IrisThemeId.LITTLE_VIKING, littleVikingAuroraNight = true)

    @Test
    fun everyOutlineReachesThreeToOneOnSurfaceAndSurfaceVariant() {
        for (spec in allVariants()) {
            val onSurface = computeContrastRatio(spec.outline, spec.surface)
            val onVariant = computeContrastRatio(spec.outline, spec.surfaceVariant)
            assertTrue("${spec.displayName} outline on surface: $onSurface", onSurface >= 3.0)
            assertTrue("${spec.displayName} outline on surfaceVariant: $onVariant", onVariant >= 3.0)
            assertTrue("${spec.displayName} failed outline check", verifyThemeOutlineContrast(spec))
        }
    }

    @Test
    fun existingTextAndButtonContrastStillPasses() {
        for (spec in allVariants()) {
            assertTrue("${spec.displayName} text/button contrast", verifyThemeWcagContrast(spec))
        }
    }
}
