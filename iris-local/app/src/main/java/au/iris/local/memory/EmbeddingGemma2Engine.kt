package au.iris.local.memory

import android.content.Context
import au.iris.local.packs.OptionalMlPackId
import au.iris.local.packs.OptionalMlPackManager
import java.io.File
import kotlin.math.min
import kotlin.math.sqrt

enum class EmbeddingBackend(val label: String) {
    LOCAL_SUBWORD_256("Built-in 256-dim subword (EmbeddingGemma 2 not used yet)"),
    EMBEDDING_GEMMA_2_256("EmbeddingGemma 2 (256-dim MRL)"),
}

/**
 * Flip to true only when a real on-device EmbeddingGemma 2 inference session exists in
 * [EmbeddingGemma2Engine]. Until then every embedding comes from the built-in subword embedder.
 */
const val EMBEDDING_GEMMA_INFERENCE_AVAILABLE = false

/**
 * Pure-Kotlin backend resolver (reusable in JVM unit tests). A model file being present is not
 * enough: the neural backend is reported only when real inference is available.
 */
fun resolveEmbeddingBackend(
    packVerified: Boolean,
    customFilePresent: Boolean,
    inferenceAvailable: Boolean,
): EmbeddingBackend {
    return if (inferenceAvailable && (packVerified || customFilePresent)) {
        EmbeddingBackend.EMBEDDING_GEMMA_2_256
    } else {
        EmbeddingBackend.LOCAL_SUBWORD_256
    }
}

/**
 * Pure-Kotlin sanitiser replacing any NaN or Infinite float values with 0f
 * to guard against FP16 precision issues.
 */
fun sanitizeEmbeddingValues(vector: FloatArray): FloatArray {
    val out = FloatArray(vector.size)
    for (i in vector.indices) {
        val v = vector[i]
        out[i] = if (v.isFinite()) v else 0f
    }
    return out
}

/**
 * Pure-Kotlin Matryoshka Representation Learning (MRL) helper:
 * sanitises values, truncates (or zero-pads) to 256 dimensions, and L2-normalises.
 */
fun truncateAndNormaliseMrl256(vector: FloatArray): FloatArray {
    val targetDims = 256
    val out = FloatArray(targetDims)
    val sanitised = sanitizeEmbeddingValues(vector)
    val copyCount = min(sanitised.size, targetDims)
    var sumSq = 0.0
    for (i in 0 until copyCount) {
        val v = sanitised[i]
        out[i] = v
        sumSq += (v * v).toDouble()
    }
    val norm = sqrt(sumSq).toFloat()
    if (norm > 0f) {
        for (i in 0 until targetDims) {
            out[i] /= norm
        }
    }
    return out
}

/**
 * Adapter implementing [EmbeddingProvider] for [UnifiedMemoryIndex].
 * Falls back to the built-in 0 MB [LocalSubwordVectorEmbedder] and reports that honestly
 * until real EmbeddingGemma 2 inference exists ([EMBEDDING_GEMMA_INFERENCE_AVAILABLE]).
 */
class EmbeddingGemma2Engine(
    context: Context,
    private val packManager: OptionalMlPackManager = OptionalMlPackManager(context),
    private val fallbackEmbedder: LocalSubwordVectorEmbedder = LocalSubwordVectorEmbedder(256),
    private val customModelPathProvider: () -> String = { "" },
) : EmbeddingProvider {

    override val dimensions: Int = 256

    fun activeBackend(): EmbeddingBackend {
        val customPath = customModelPathProvider().trim()
        val customPresent = customPath.isNotEmpty() &&
            File(customPath).let { it.exists() && it.isFile && it.length() > 0L }
        return resolveEmbeddingBackend(
            packVerified = packManager.isPackInstalledAndVerified(OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT),
            customFilePresent = customPresent,
            inferenceAvailable = EMBEDDING_GEMMA_INFERENCE_AVAILABLE,
        )
    }

    override fun embed(text: String): FloatArray? {
        if (text.isBlank()) return null
        if (activeBackend() == EmbeddingBackend.EMBEDDING_GEMMA_2_256) {
            val modelFile = resolveModelFile()
            if (modelFile != null) {
                val inferred = runCatching { inferWithOptionalModel(modelFile, text) }.getOrNull()
                if (inferred != null) {
                    return truncateAndNormaliseMrl256(inferred)
                }
            }
        }
        val fallback = fallbackEmbedder.embed(text) ?: return null
        return truncateAndNormaliseMrl256(fallback)
    }

    private fun resolveModelFile(): File? {
        val packFile = packManager.packFileFor(OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT)
        if (packManager.isPackInstalledAndVerified(OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT)) {
            return packFile
        }
        val customPath = customModelPathProvider().trim()
        if (customPath.isNotEmpty()) {
            val customFile = File(customPath)
            if (customFile.exists() && customFile.isFile && customFile.length() > 0L) {
                return customFile
            }
        }
        return null
    }

    /**
     * Hook for on-device EmbeddingGemma 2 runtime inference once a LiteRT session is wired in.
     * Returns null today, so the caller always uses the built-in embedder.
     */
    private fun inferWithOptionalModel(modelFile: File, text: String): FloatArray? {
        if (!modelFile.exists() || text.isBlank()) return null
        return null
    }
}
