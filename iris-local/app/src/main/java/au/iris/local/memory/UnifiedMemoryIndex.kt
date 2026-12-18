package au.iris.local.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import au.iris.local.bridge.ExtractedBillOrReceipt
import au.iris.local.tools.LocalReminder
import au.iris.local.tools.QuickNote
import au.iris.local.ui.ArchivedChat
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.sqrt

enum class MemorySource(val label: String) {
    CHAT("Chat"),
    NOTE("Saved Note"),
    REMINDER("Reminder"),
    BILL("Bill / Receipt"),
    DOCUMENT("Document"),
}

data class MemoryRecord(
    val id: String,
    val source: MemorySource,
    val title: String,
    val body: String,
    val updatedAtMs: Long,
    val embedding: FloatArray? = null,
)

data class RankedMemoryResult(
    val record: MemoryRecord,
    val score: Double,
    val snippet: String,
)

/**
 * Interface ready for on-device EmbeddingGemma 2 (256-dim) or future vector providers.
 */
interface EmbeddingProvider {
    val dimensions: Int get() = 256
    fun embed(text: String): FloatArray?
}

fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
    if (a.isEmpty() || a.size != b.size) return 0.0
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
    return if (denom > 0.0) dot / denom else 0.0
}

/**
 * Pure-Kotlin hybrid search scorer combining exact keyword/phrase hits
 * with token-overlap cosine similarity (and optional dense embedding cosine similarity).
 */
fun rankMemoryResults(
    query: String,
    records: List<MemoryRecord>,
    queryEmbedding: FloatArray? = null,
    limit: Int = 10,
): List<RankedMemoryResult> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()

    val lowerQuery = trimmed.lowercase()
    val queryTokens = tokeniseMemoryText(lowerQuery)
    if (queryTokens.isEmpty()) return emptyList()

    val scored = mutableListOf<RankedMemoryResult>()
    for (record in records) {
        val hay = "${record.title} ${record.body}".lowercase()
        val docTokens = tokeniseMemoryText(hay)
        if (docTokens.isEmpty()) continue

        // 1. Exact phrase & title hit boost
        var keywordScore = 0.0
        if (record.title.lowercase().contains(lowerQuery)) keywordScore += 0.55
        if (record.body.lowercase().contains(lowerQuery)) keywordScore += 0.30

        val exactTokenHits = queryTokens.count { qt -> docTokens.contains(qt) }
        val tokenHitRatio = exactTokenHits.toDouble() / queryTokens.size.toDouble()
        keywordScore += tokenHitRatio * 0.45

        // 2. Token-overlap cosine similarity: |Q ∩ D| / sqrt(|Q| * |D|)
        val overlapCount = queryTokens.intersect(docTokens).size.toDouble()
        val tokenCosine = overlapCount / sqrt((queryTokens.size * docTokens.size).toDouble())

        // 3. Optional dense embedding cosine similarity (e.g. EmbeddingGemma 2 256-dim)
        val denseCosine = if (queryEmbedding != null && record.embedding != null) {
            cosineSimilarity(queryEmbedding, record.embedding).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        val combinedScore = if (queryEmbedding != null && record.embedding != null) {
            keywordScore * 0.45 + tokenCosine * 0.25 + denseCosine * 0.30
        } else {
            keywordScore * 0.65 + tokenCosine * 0.35
        }

        if (combinedScore > 0.05) {
            val snippet = buildMemorySnippet(record.body, queryTokens)
            scored.add(RankedMemoryResult(record = record, score = combinedScore, snippet = snippet))
        }
    }

    return scored
        .sortedWith(compareByDescending<RankedMemoryResult> { it.score }.thenByDescending { it.record.updatedAtMs })
        .take(limit.coerceAtLeast(1))
}

private fun tokeniseMemoryText(text: String): Set<String> {
    return text
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 2 }
        .toSet()
}

private fun buildMemorySnippet(body: String, queryTokens: Set<String>): String {
    val compact = body.replace(Regex("\\s+"), " ").trim()
    if (compact.length <= 160) return compact
    val lower = compact.lowercase()
    val hitIndex = queryTokens.mapNotNull { token ->
        val idx = lower.indexOf(token)
        if (idx >= 0) idx else null
    }.minOrNull() ?: 0
    val start = (hitIndex - 40).coerceAtLeast(0)
    val end = (start + 160).coerceAtMost(compact.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < compact.length) "…" else ""
    return prefix + compact.substring(start, end).trim() + suffix
}

/**
 * Local SQLite index with AES-256-GCM encrypted payload storage via Android Keystore.
 */
class UnifiedMemoryIndex(
    context: Context,
    private val embeddingProvider: EmbeddingProvider? = LocalSubwordVectorEmbedder(),
) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ENTRIES (
                id TEXT PRIMARY KEY,
                source TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                encrypted_payload TEXT NOT NULL,
                embedding_blob BLOB
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations go here without dropping user memory.
    }

    fun upsert(
        id: String,
        source: MemorySource,
        title: String,
        body: String,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        val payloadJson = JSONObject().apply {
            put("title", title)
            put("body", body)
        }.toString()
        val encrypted = encryptPayload(payloadJson)
        val embedding = embeddingProvider?.embed("$title\n$body")
        val blob = embedding?.let { encodeFloatArray(it) }

        val values = ContentValues().apply {
            put("id", id)
            put("source", source.name)
            put("updated_at", updatedAtMs)
            put("encrypted_payload", encrypted)
            if (blob != null) {
                put("embedding_blob", blob)
            } else {
                putNull("embedding_blob")
            }
        }
        writableDatabase.insertWithOnConflict(TABLE_ENTRIES, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun syncFromStores(
        chats: List<ArchivedChat>,
        notes: List<QuickNote>,
        reminders: List<LocalReminder>,
        bills: List<ExtractedBillOrReceipt> = emptyList(),
    ) {
        for (chat in chats) {
            val body = chat.messages.joinToString("\n") { "${it.role.name}: ${it.text}" }
            upsert(
                id = "chat_${chat.summary.id}",
                source = MemorySource.CHAT,
                title = chat.summary.title,
                body = body,
                updatedAtMs = chat.summary.updatedAt,
            )
        }
        for (note in notes) {
            val noteTitle = note.text.lineSequence().firstOrNull()?.trim()?.take(60).orEmpty().ifBlank { "Saved Note" }
            upsert(
                id = "note_${note.id}",
                source = MemorySource.NOTE,
                title = noteTitle,
                body = note.text,
                updatedAtMs = note.createdAt,
            )
        }
        for (rem in reminders) {
            upsert(
                id = "rem_${rem.id}",
                source = MemorySource.REMINDER,
                title = rem.message,
                body = "Reminder at ${rem.triggerAtMillis}",
                updatedAtMs = rem.triggerAtMillis,
            )
        }
        bills.forEachIndexed { idx, bill ->
            val details = listOfNotNull(
                bill.totalAud?.let { "Total: $it" },
                bill.dueDate?.let { "Due: $it" },
                bill.rawExcerpt,
            ).joinToString(" • ")
            upsert(
                id = "bill_${bill.merchant.lowercase()}_$idx",
                source = MemorySource.BILL,
                title = "${bill.merchant} (${bill.category})",
                body = details,
            )
        }
    }

    fun loadAllRecords(): List<MemoryRecord> {
        val out = mutableListOf<MemoryRecord>()
        readableDatabase.query(
            TABLE_ENTRIES,
            arrayOf("id", "source", "updated_at", "encrypted_payload", "embedding_blob"),
            null,
            null,
            null,
            null,
            "updated_at DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val sourceName = cursor.getString(1)
                val updatedAt = cursor.getLong(2)
                val encrypted = cursor.getString(3)
                val blob = cursor.getBlob(4)
                val source = runCatching { MemorySource.valueOf(sourceName) }.getOrDefault(MemorySource.NOTE)
                val decrypted = decryptPayload(encrypted) ?: continue
                val json = runCatching { JSONObject(decrypted) }.getOrNull() ?: continue
                val title = json.optString("title", "")
                val body = json.optString("body", "")
                val embedding = blob?.let { decodeFloatArray(it) }
                    ?: embeddingProvider?.embed("$title\n$body")
                out.add(
                    MemoryRecord(
                        id = id,
                        source = source,
                        title = title,
                        body = body,
                        updatedAtMs = updatedAt,
                        embedding = embedding,
                    )
                )
            }
        }
        return out
    }

    fun search(query: String, limit: Int = 10): List<RankedMemoryResult> {
        val queryEmbedding = embeddingProvider?.embed(query)
        return rankMemoryResults(
            query = query,
            records = loadAllRecords(),
            queryEmbedding = queryEmbedding,
            limit = limit,
        )
    }

    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_ENTRIES", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun reindexAll(): Int {
        val records = loadAllRecords()
        var updated = 0
        for (record in records) {
            val freshEmbedding = embeddingProvider?.embed("${record.title}\n${record.body}") ?: continue
            val values = ContentValues().apply {
                put("embedding_blob", encodeFloatArray(freshEmbedding))
            }
            writableDatabase.update(
                TABLE_ENTRIES,
                values,
                "id = ?",
                arrayOf(record.id),
            )
            updated++
        }
        return updated
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptPayload(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val enc = Base64.getEncoder()
        return "${enc.encodeToString(iv)}:${enc.encodeToString(ciphertext)}"
    }

    private fun decryptPayload(encoded: String): String? {
        val parts = encoded.split(':', limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val dec = Base64.getDecoder()
            val iv = dec.decode(parts[0])
            val ciphertext = dec.decode(parts[1])
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun encodeFloatArray(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4)
        for (v in values) buffer.putFloat(v)
        return buffer.array()
    }

    private fun decodeFloatArray(bytes: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(bytes)
        val out = FloatArray(bytes.size / 4)
        for (i in out.indices) out[i] = buffer.float
        return out
    }

    companion object {
        private const val DB_NAME = "iris_unified_memory.db"
        private const val DB_VERSION = 1
        private const val TABLE_ENTRIES = "memory_entries"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "iris_unified_memory_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
