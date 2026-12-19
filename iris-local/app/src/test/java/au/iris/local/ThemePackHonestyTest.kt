package au.iris.local

import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.ThemePackLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePackHonestyTest {

    @Test
    fun labelsDoNotClaimSizesVerificationOrInstalls() {
        ThemePackLabels.all.forEach { label ->
            val lower = label.lowercase()
            assertFalse("size claim in: $label", lower.contains(" mb"))
            assertFalse("verification claim in: $label", lower.contains("verified"))
            assertFalse("install claim in: $label", lower.contains("install"))
        }
    }

    @Test
    fun onlyTheNoteMentionsDownloadsAndItDeniesThem() {
        val withDownload = ThemePackLabels.all.filter { it.lowercase().contains("download") }
        assertEquals(listOf(ThemePackLabels.EXTRA_THEMES_NOTE), withDownload)
        assertTrue(ThemePackLabels.EXTRA_THEMES_NOTE.contains("Nothing is downloaded"))
    }

    @Test
    fun everyOptionalThemeIsListedAndFlaggedOptional() {
        val optional = IrisThemeId.entries.filter { it.isOptionalPack }
        assertEquals(optional.toSet(), IrisThemeCatalog.optionalPacks.toSet())
        assertEquals(optional.size, IrisThemeCatalog.optionalPacks.size)
    }

    @Test
    fun calmHasZeroGlossAndIsNotOptional() {
        val calm = IrisThemeCatalog.specFor(IrisThemeId.CALM)
        assertEquals(0f, calm.defaultCartoonGloss, 0f)
        assertFalse(calm.isOptionalPack)
    }
}
