package au.iris.local

import au.iris.local.packs.OptionalMlPackCatalog
import au.iris.local.packs.OptionalMlPackId
import au.iris.local.packs.PLACEHOLDER_SHA256_HEX
import au.iris.local.packs.PackAvailability
import au.iris.local.packs.isPlaceholderSha256
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackHonestyTest {

    @Test
    fun emptyFileZeroAndMalformedHashesAreTreatedAsPlaceholders() {
        assertTrue(isPlaceholderSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"))
        assertTrue(isPlaceholderSha256(PLACEHOLDER_SHA256_HEX))
        assertTrue(isPlaceholderSha256("0".repeat(64)))
        assertTrue(isPlaceholderSha256("abc123"))
        assertTrue(isPlaceholderSha256("   "))
        assertFalse(isPlaceholderSha256("1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc"))
    }

    @Test
    fun noPackIsInstallableUntilItHasARealVerifiedHash() {
        assertEquals(4, OptionalMlPackCatalog.specs.size)
        for (spec in OptionalMlPackCatalog.specs) {
            assertEquals(PackAvailability.COMING_LATER, spec.availability)
            assertTrue(isPlaceholderSha256(spec.expectedSha256Hex))
            assertTrue(spec.downloadUrl.startsWith("https://"))
        }
    }

    @Test
    fun embeddingGemmaEntryDescribesTheV2TextModel() {
        val spec = OptionalMlPackCatalog.specFor(OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT)
        assertEquals(165, spec.approxDownloadMb)
        assertTrue(spec.downloadUrl.contains("embeddinggemma-2-text-270m"))
        assertTrue(spec.description.startsWith("Coming later"))
    }
}
