package au.iris.local.memory

import kotlin.math.sqrt

/**
 * Pure-Kotlin 256-dim local dense vector embedder using signed feature hashing
 * over word tokens and character 3-grams, L2-normalised into a fixed-length vector.
 *
 * Works 100% offline with zero native or network dependencies, while remaining
 * drop-in compatible with [EmbeddingProvider] (e.g. a future EmbeddingGemma 2 model).
 */
class LocalSubwordVectorEmbedder(
    override val dimensions: Int = 256,
) : EmbeddingProvider {

    override fun embed(text: String): FloatArray? {
        if (dimensions <= 0) return null
        val cleaned = text.lowercase().replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return null

        val vector = FloatArray(dimensions)
        val tokens = cleaned
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }

        for (token in tokens) {
            // Whole word feature (higher weight for exact lexical match)
            accumulateFeature(vector, "w:$token", weight = 1.6f)

            // Character 3-grams with boundary markers for morphological/subword recall
            val padded = "#$token#"
            if (padded.length >= 3) {
                for (i in 0..(padded.length - 3)) {
                    val trigram = padded.substring(i, i + 3)
                    accumulateFeature(vector, "g:$trigram", weight = 1.0f)
                }
            }
        }

        // Also include bigrams of adjacent words for short phrase similarity
        for (i in 0 until (tokens.size - 1)) {
            accumulateFeature(vector, "b:${tokens[i]}_${tokens[i + 1]}", weight = 1.2f)
        }

        l2NormaliseInPlace(vector)
        return vector
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float =
        Companion.cosineSimilarity(a, b)

    private fun accumulateFeature(vector: FloatArray, feature: String, weight: Float) {
        val h1 = fnv1a32(feature)
        val index = (h1 and 0x7FFFFFFF) % dimensions
        val sign = if ((fnv1a32("s:$feature") and 1) == 0) 1f else -1f
        vector[index] += sign * weight
    }

    private fun l2NormaliseInPlace(vector: FloatArray) {
        var sumSq = 0.0
        for (v in vector) {
            sumSq += (v * v).toDouble()
        }
        val norm = sqrt(sumSq).toFloat()
        if (norm > 0f) {
            for (i in vector.indices) {
                vector[i] /= norm
            }
        }
    }

    private fun fnv1a32(input: String): Int {
        var hash = -0x7ee3623b // 0x811c9dc5
        for (i in input.indices) {
            hash = hash xor input[i].code
            hash *= 0x01000193
        }
        return hash
    }

    companion object {
        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            if (a.isEmpty() || a.size != b.size) return 0f
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in a.indices) {
                val va = a[i].toDouble()
                val vb = b[i].toDouble()
                dot += va * vb
                normA += va * va
                normB += vb * vb
            }
            val denom = sqrt(normA) * sqrt(normB)
            return if (denom > 0.0) (dot / denom).toFloat() else 0f
        }
    }
}
