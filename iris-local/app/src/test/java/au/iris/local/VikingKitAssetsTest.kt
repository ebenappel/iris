package au.iris.local

import androidx.compose.ui.graphics.Color
import au.iris.local.theme.IrisThemeId
import au.iris.local.ui.theme.IrisKitAssets
import au.iris.local.ui.theme.IrisLooks
import au.iris.local.ui.theme.contrastRatio
import au.iris.local.ui.theme.ensureContrast
import au.iris.local.ui.theme.kitContentInsets
import au.iris.local.ui.theme.modulateColor
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VikingKitAssetsTest {

    private fun kitDir(): File? = listOf(
        "src/main/assets/viking_kit",
        "app/src/main/assets/viking_kit",
        "iris-local/app/src/main/assets/viking_kit",
    ).map(::File).firstOrNull { it.isDirectory }

    @Test
    fun everyStretchMarginKeyHasExistingPngAndValidBounds() {
        val dir = kitDir()
        assertTrue("assets/viking_kit folder not found", dir != null)
        val marginsFile = File(dir!!, "stretch_margins.json")
        assertTrue("stretch_margins.json not found", marginsFile.isFile)

        val margins = IrisKitAssets.parseMarginsJson(marginsFile.readText())
        assertTrue("stretch_margins.json is empty", margins.isNotEmpty())

        margins.forEach { (key, m) ->
            val png = File(dir, "$key.png")
            assertTrue("Missing PNG for key $key at ${png.path}", png.isFile)
            assertTrue("$key: w=${m.w} must be > 0", m.w > 0)
            assertTrue("$key: h=${m.h} must be > 0", m.h > 0)
            assertTrue("$key: l+r exceeds w", m.l >= 0 && m.r >= 0 && m.l + m.r <= m.w)
            assertTrue("$key: t+b exceeds h", m.t >= 0 && m.b >= 0 && m.t + m.b <= m.h)
            m.x.forEach { (start, end) ->
                assertTrue("$key: x range [$start,$end] out of 0..${m.w}", start in 0..end && end <= m.w)
            }
            m.y.forEach { (start, end) ->
                assertTrue("$key: y range [$start,$end] out of 0..${m.h}", start in 0..end && end <= m.h)
            }
        }
    }

    @Test
    fun littleVikingLooksMapToExpectedKits() {
        assertEquals("wood", IrisLooks.lookFor(IrisThemeId.LITTLE_VIKING, 0)?.kit)
        assertEquals("frost", IrisLooks.lookFor(IrisThemeId.LITTLE_VIKING, 1)?.kit)
        assertEquals("birch", IrisLooks.lookFor(IrisThemeId.LITTLE_VIKING, 2)?.kit)

        for (i in 0..2) {
            assertNull(IrisLooks.lookFor(IrisThemeId.PIXAR_POP, i)?.kit)
            assertNull(IrisLooks.lookFor(IrisThemeId.FANTASY_CREATURES, i)?.kit)
        }
        assertNull(IrisLooks.lookFor(IrisThemeId.CALM, 0))
    }

    @Test
    fun computeSegmentsKeepsFixedNotchAndFillsDestination() {
        // wood/nav: w=954, x=[[120,415],[527,834]], fixed notch is 415..527 (112px)
        val segs = IrisKitAssets.computeSegments(
            srcTotal = 954,
            dstTotal = 1200,
            stretchRanges = listOf(120 to 415, 527 to 834),
        )
        assertEquals(5, segs.size)
        assertEquals(1200, segs.sumOf { it.dstLen })
        assertEquals(120, segs[0].dstLen)
        assertEquals(112, segs[2].dstLen)
        assertEquals(120, segs[4].dstLen)
    }

    @Test
    fun kitContentInsetsReturnsExpectedValuesAndNullForNull() {
        assertNull(kitContentInsets(null))
        for (kit in listOf("wood", "birch", "frost")) {
            val insets = kitContentInsets(kit)
            assertTrue("$kit insets should not be null", insets != null)
            assertTrue("$kit start must be > 0", insets!!.start > 0)
            assertTrue("$kit end must be > 0", insets.end > 0)
            assertTrue("$kit top must be > 0", insets.top > 0)
            assertTrue("$kit bottom must be > 0", insets.bottom > 0)
        }
        val birch = kitContentInsets("birch")!!
        assertTrue("birch start must be >= 36", birch.start >= 36)
        assertTrue("birch end must be >= 36", birch.end >= 36)
    }

    @Test
    fun modulateColorMultipliesChannelsCorrectly() {
        val role = Color(0.8f, 0.4f, 0.2f, 1.0f)
        val whiteResult = modulateColor(role, Color.White)
        assertEquals(role.red, whiteResult.red, 1e-4f)
        assertEquals(role.green, whiteResult.green, 1e-4f)
        assertEquals(role.blue, whiteResult.blue, 1e-4f)

        val midGrey = Color(0.5f, 0.5f, 0.5f, 1.0f)
        val greyResult = modulateColor(role, midGrey)
        assertEquals(0.4f, greyResult.red, 0.005f)
        assertEquals(0.2f, greyResult.green, 0.005f)
        assertEquals(0.1f, greyResult.blue, 0.005f)
    }

    @Test
    fun ensureContrastChoosesReadableTextAndKeepsPassingPreferred() {
        val darkTeal = Color(0xFF1F5F5B)
        val midBrown = Color(0xFF6B4423)
        val darkPreferred = Color(0xFF181410)

        val onTeal = ensureContrast(darkPreferred, darkTeal)
        assertTrue("Expected >= 4.5 contrast on dark teal", contrastRatio(onTeal, darkTeal) >= 4.5)

        val onBrown = ensureContrast(darkPreferred, midBrown)
        assertTrue("Expected >= 4.5 contrast on mid brown", contrastRatio(onBrown, midBrown) >= 4.5)

        val kept = ensureContrast(Color.White, darkTeal)
        assertEquals(Color.White, kept)
    }
}
