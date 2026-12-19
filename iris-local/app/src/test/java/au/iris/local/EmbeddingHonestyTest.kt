package au.iris.local

import au.iris.local.memory.EMBEDDING_GEMMA_INFERENCE_AVAILABLE
import au.iris.local.memory.EmbeddingBackend
import au.iris.local.memory.resolveEmbeddingBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingHonestyTest {

    @Test
    fun modelFilePresentWithoutInferenceStillReportsBuiltIn() {
        assertEquals(EmbeddingBackend.LOCAL_SUBWORD_256, resolveEmbeddingBackend(true, false, false))
        assertEquals(EmbeddingBackend.LOCAL_SUBWORD_256, resolveEmbeddingBackend(false, true, false))
        assertEquals(EmbeddingBackend.LOCAL_SUBWORD_256, resolveEmbeddingBackend(true, true, false))
        assertEquals(EmbeddingBackend.LOCAL_SUBWORD_256, resolveEmbeddingBackend(false, false, false))
    }

    @Test
    fun neuralBackendNeedsBothInferenceAndAModelFile() {
        assertEquals(EmbeddingBackend.EMBEDDING_GEMMA_2_256, resolveEmbeddingBackend(true, false, true))
        assertEquals(EmbeddingBackend.EMBEDDING_GEMMA_2_256, resolveEmbeddingBackend(false, true, true))
        assertEquals(EmbeddingBackend.LOCAL_SUBWORD_256, resolveEmbeddingBackend(false, false, true))
    }

    @Test
    fun inferenceFlagIsOffUntilRealInferenceExists() {
        assertFalse(EMBEDDING_GEMMA_INFERENCE_AVAILABLE)
    }

    @Test
    fun builtInLabelSaysTheNeuralModelIsNotUsedYet() {
        val label = EmbeddingBackend.LOCAL_SUBWORD_256.label.lowercase()
        assertTrue(label.contains("built-in"))
        assertTrue(label.contains("not used yet"))
    }
}
