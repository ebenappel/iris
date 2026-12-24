package au.iris.local

import au.iris.local.ui.theme.kitButtonHorizontalPaddingDp
import org.junit.Assert.assertEquals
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
}
