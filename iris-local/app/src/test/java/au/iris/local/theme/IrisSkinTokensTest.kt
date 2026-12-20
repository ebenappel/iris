package au.iris.local.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisSkinTokensTest {

    private val fullSkinSpecs: List<IrisThemeSpec> = listOf(
        IrisThemeCatalog.specFor(IrisThemeId.PIXAR_POP),
        IrisThemeCatalog.specFor(IrisThemeId.LITTLE_VIKING, littleVikingAuroraNight = false),
        IrisThemeCatalog.specFor(IrisThemeId.LITTLE_VIKING, littleVikingAuroraNight = true),
        IrisThemeCatalog.specFor(IrisThemeId.FANTASY_CREATURES),
    )

    @Test
    fun calmStaysPlain() {
        val tokens = IrisSkinCatalog.tokensFor(IrisThemeCatalog.specFor(IrisThemeId.CALM))
        assertFalse(tokens.isFullSkin)
        assertEquals(0f, tokens.decorationMaxAlpha, 0f)
        assertEquals(0f, tokens.scrimAlpha, 0f)
        assertEquals(IrisSceneryType.NONE, tokens.scenery)
    }

    @Test
    fun otherThemesAreNotFullSkins() {
        val others = listOf(
            IrisThemeId.STORYBOOK,
            IrisThemeId.COMIC_POP,
            IrisThemeId.NIGHT_SKY,
            IrisThemeId.NATURE,
        )
        others.forEach { id ->
            assertFalse(id.name, IrisSkinCatalog.tokensFor(IrisThemeCatalog.specFor(id)).isFullSkin)
        }
    }

    @Test
    fun threeThemesBecomeFullSkins() {
        fullSkinSpecs.forEach { spec ->
            val tokens = IrisSkinCatalog.tokensFor(spec)
            assertTrue(spec.displayName, tokens.isFullSkin)
            assertTrue(spec.displayName, tokens.scenery != IrisSceneryType.NONE)
            assertTrue(spec.displayName, tokens.mediumCornerDp >= tokens.smallCornerDp)
            assertTrue(spec.displayName, tokens.largeCornerDp >= tokens.mediumCornerDp)
        }
    }

    @Test
    fun backdropKeepsBodyTextReadable() {
        fullSkinSpecs.forEach { spec ->
            val tokens = IrisSkinCatalog.tokensFor(spec)
            assertTrue(spec.displayName, verifySkinBackdropContrast(spec, tokens))
        }
    }

    @Test
    fun chatBubblesStayReadable() {
        fullSkinSpecs.forEach { spec ->
            assertTrue(spec.displayName, verifySkinBubbleContrast(spec))
        }
    }

    @Test
    fun backgroundDetailRunsFromOffToFull() {
        assertEquals(0f, BackgroundDetail.OFF.decorationAlpha, 0f)
        assertEquals(1f, BackgroundDetail.FULL.decorationAlpha, 0f)
        val alphas = BackgroundDetail.entries.map { it.decorationAlpha }
        assertEquals(alphas.sorted(), alphas)
    }

    @Test
    fun backgroundDetailFallsBackToMedium() {
        assertEquals(BackgroundDetail.MEDIUM, BackgroundDetail.fromName(null))
        assertEquals(BackgroundDetail.MEDIUM, BackgroundDetail.fromName("nonsense"))
        assertEquals(BackgroundDetail.FULL, BackgroundDetail.fromName("FULL"))
    }

    @Test
    fun blendEndpointsAreExact() {
        assertEquals(0xFF000000L, blendArgb(0xFF000000L, 0xFFFFFFFFL, 0f))
        assertEquals(0xFFFFFFFFL, blendArgb(0xFF000000L, 0xFFFFFFFFL, 1f))
    }
}
