package au.iris.local

import au.iris.local.theme.IrisThemeId
import au.iris.local.ui.theme.IrisKitAssets
import au.iris.local.ui.theme.IrisLooks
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
}
