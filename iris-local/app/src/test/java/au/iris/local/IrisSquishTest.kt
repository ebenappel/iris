package au.iris.local

import au.iris.local.ui.theme.squishScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisSquishTest {

    @Test
    fun smallButtonShrinksByTheDepth() {
        assertEquals(0.95f, squishScale(100f, 0.05f, 6f), 0.0001f)
    }

    @Test
    fun wideCardShrinksByNoMoreThanTheCap() {
        val scale = squishScale(1000f, 0.06f, 6f)
        assertEquals(0.994f, scale, 0.0001f)
        assertTrue(scale > 0.99f)
    }

    @Test
    fun emptySizeIsLeftAlone() {
        assertEquals(1f, squishScale(0f, 0.06f, 6f), 0.0001f)
    }

    @Test
    fun zeroDepthNeverShrinks() {
        assertEquals(1f, squishScale(200f, 0f, 6f), 0.0001f)
    }
}
