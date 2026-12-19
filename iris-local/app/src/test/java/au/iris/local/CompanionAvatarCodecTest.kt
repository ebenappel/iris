package au.iris.local

import au.iris.local.companion.CompanionAvatarCodec
import au.iris.local.companion.CompanionAvatarId
import au.iris.local.theme.IrisThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionAvatarCodecTest {

    @Test
    fun matchThemeIsSavedAndLoadedAsNull() {
        assertEquals("MATCH_THEME", CompanionAvatarCodec.encode(null))
        assertNull(CompanionAvatarCodec.decode("MATCH_THEME"))
    }

    @Test
    fun everyCharacterRoundTrips() {
        for (id in CompanionAvatarId.entries) {
            assertEquals(id, CompanionAvatarCodec.decode(CompanionAvatarCodec.encode(id)))
        }
        assertEquals(
            CompanionAvatarId.TURTLE_BUDDY,
            CompanionAvatarCodec.decode("  TURTLE_BUDDY\n"),
        )
    }

    @Test
    fun missingOrBadDataFallsBackToMatchTheme() {
        assertNull(CompanionAvatarCodec.decode(null))
        assertNull(CompanionAvatarCodec.decode(""))
        assertNull(CompanionAvatarCodec.decode("   "))
        assertNull(CompanionAvatarCodec.decode("WOMBAT"))
        assertNull(CompanionAvatarCodec.decode("calm_orb"))
    }

    @Test
    fun charactersCoverEveryThemeDrawingExactlyOnce() {
        val drawn = CompanionAvatarId.entries.map { it.drawingTheme }
        assertEquals(IrisThemeId.entries.size, drawn.size)
        assertEquals(IrisThemeId.entries.toSet(), drawn.toSet())
    }

    @Test
    fun characterLabelsAreUniqueAndNotBlank() {
        val labels = CompanionAvatarId.entries.map { it.label }
        assertTrue(labels.all { it.isNotBlank() })
        assertEquals(labels.size, labels.toSet().size)
    }
}
