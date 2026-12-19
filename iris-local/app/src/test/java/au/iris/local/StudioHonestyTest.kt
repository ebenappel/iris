package au.iris.local

import au.iris.local.studio.STUDIO_BUILT_IN_ONLY_HEADLINE
import au.iris.local.studio.studioBuiltInNote
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioHonestyTest {

    private val overclaims = listOf("active", "ready", "verified", "installed", "richer")

    @Test
    fun benchmarkHeadlineDoesNotClaimMlWasUsed() {
        val headline = STUDIO_BUILT_IN_ONLY_HEADLINE.lowercase()
        assertTrue(headline.contains("built-in"))
        assertTrue(headline.contains("no ml pack"))
        assertFalse(headline.contains("slower"))
        assertFalse(headline.contains("faster"))
    }

    @Test
    fun builtInNotesNeverOverclaim() {
        val notes = listOf(
            studioBuiltInNote("Magic Eraser", "MI-GAN", "Patch blend."),
            studioBuiltInNote("Upscale", "MobileSR", "Planned 4 tiles."),
            studioBuiltInNote("Style filter", "CartoonGAN", "Colour matrix."),
        )
        for (note in notes) {
            val lower = note.lowercase()
            assertTrue(lower.contains("built-in"))
            assertTrue(lower.contains("not used yet"))
            for (word in overclaims) assertFalse("$note contains $word", lower.contains(word))
        }
    }
}
