package au.iris.local

import au.iris.local.theme.IrisThemeId
import au.iris.local.ui.theme.isKitLook
import au.iris.local.ui.theme.kitButtonHorizontalPaddingDp
import au.iris.local.ui.theme.shouldStackKitButtonRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisSquishyButtonTest {

    @Test
    fun birchReturns30() {
        assertEquals(30, kitButtonHorizontalPaddingDp("birch"))
    }

    @Test
    fun woodAndFrostReturn22() {
        assertEquals(22, kitButtonHorizontalPaddingDp("wood"))
        assertEquals(22, kitButtonHorizontalPaddingDp("frost"))
    }

    @Test
    fun nullAndOtherReturn22() {
        assertEquals(22, kitButtonHorizontalPaddingDp(null))
        assertEquals(22, kitButtonHorizontalPaddingDp("other"))
    }

    @Test
    fun iconOnlyReturns8AcrossAllKits() {
        assertEquals(8, kitButtonHorizontalPaddingDp("birch", isIconOnly = true))
        assertEquals(8, kitButtonHorizontalPaddingDp("wood", isIconOnly = true))
        assertEquals(8, kitButtonHorizontalPaddingDp("frost", isIconOnly = true))
        assertEquals(8, kitButtonHorizontalPaddingDp(null, isIconOnly = true))
    }

    @Test
    fun topBarReturns26ForBirchAnd22ForWoodAndFrost() {
        assertEquals(26, kitButtonHorizontalPaddingDp("birch", isTopBar = true))
        assertEquals(22, kitButtonHorizontalPaddingDp("wood", isTopBar = true))
        assertEquals(22, kitButtonHorizontalPaddingDp("frost", isTopBar = true))
    }

    @Test
    fun stackingRuleMatchesKitLook() {
        assertTrue(shouldStackKitButtonRow(true))
        assertFalse(shouldStackKitButtonRow(false))
        assertTrue(isKitLook(IrisThemeId.LITTLE_VIKING, 0))
        assertTrue(isKitLook(IrisThemeId.LITTLE_VIKING, 1))
        assertTrue(isKitLook(IrisThemeId.LITTLE_VIKING, 2))
        assertFalse(isKitLook(IrisThemeId.CALM, 0))
        assertFalse(isKitLook(IrisThemeId.PIXAR_POP, 0))
        assertFalse(isKitLook(IrisThemeId.FANTASY_CREATURES, 0))
    }
}
