package au.iris.local

import au.iris.local.theme.IrisButtonStyle
import au.iris.local.theme.IrisSceneryType
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCalmFlatTest {

    @Test
    fun calmStaysFlatAndLowGlare() {
        val calm = IrisThemeCatalog.specFor(IrisThemeId.CALM)
        assertEquals(0f, calm.defaultCartoonGloss, 0f)
        assertEquals(IrisButtonStyle.FLAT_CALM, calm.buttonStyle)
        assertEquals(IrisSceneryType.NONE, calm.sceneryType)
        assertFalse(calm.isDark)
        assertFalse(calm.isOptionalPack)
    }

    @Test
    fun themeTextHasNoSizeOrDownloadWording() {
        val sizeWording = Regex("\\bMB\\b")
        val specs = IrisThemeCatalog.allSpecs() +
            IrisThemeCatalog.specFor(IrisThemeId.LITTLE_VIKING, littleVikingAuroraNight = true)
        for (spec in specs) {
            val text = "${spec.displayName} ${spec.description} ${spec.id.subtitle}"
            assertFalse("Size wording in ${spec.id.name}: $text", sizeWording.containsMatchIn(text))
            assertFalse(
                "Download wording in ${spec.id.name}: $text",
                text.contains("download", ignoreCase = true),
            )
        }
    }

    @Test
    fun mainAndExtraThemesCoverEveryThemeExactlyOnce() {
        val grouped = IrisThemeCatalog.mainThemes + IrisThemeCatalog.optionalPacks
        assertEquals(IrisThemeId.entries.size, grouped.size)
        assertEquals(IrisThemeId.entries.toSet(), grouped.toSet())
        assertTrue(IrisThemeCatalog.mainThemes.none { it.isOptionalPack })
        assertTrue(IrisThemeCatalog.optionalPacks.all { it.isOptionalPack })
    }
}
