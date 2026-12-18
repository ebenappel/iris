package au.iris.local.online

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

object FreeTierProvider {
    const val GEMINI_API = "GEMINI_API"
    const val HF_ZEROGPU = "HF_ZEROGPU"
    const val POLLINATIONS = "POLLINATIONS"
    const val GITHUB_API = "GITHUB_API"
    const val WEB_RESEARCH = "WEB_RESEARCH"

    val DEFAULT_PRIORITY = listOf(GEMINI_API, HF_ZEROGPU, POLLINATIONS, GITHUB_API, WEB_RESEARCH)

    val DEFAULT_DAILY_LIMITS = mapOf(
        GEMINI_API to 250,
        HF_ZEROGPU to 25,
        POLLINATIONS to 100,
        GITHUB_API to 60,
        WEB_RESEARCH to 120,
    )
}

data class DailyUsageSnapshot(
    val dateYmd: String,
    val counts: Map<String, Int>,
)

enum class ProposalStatus {
    PENDING,
    APPROVED,
    DISMISSED,
}

data class ImprovementProposal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val rationale: String,
    val status: ProposalStatus = ProposalStatus.PENDING,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin provider fallback selector: skips any provider whose usage >= limit
 * and returns the first available provider in priorityOrder, or null if all are capped.
 */
fun selectNextAvailableProvider(
    usage: Map<String, Int>,
    limits: Map<String, Int>,
    priorityOrder: List<String>,
): String? {
    for (provider in priorityOrder) {
        val used = usage[provider] ?: 0
        val cap = limits[provider] ?: Int.MAX_VALUE
        if (used < cap) {
            return provider
        }
    }
    return null
}

/**
 * Tracks daily free-tier API call counts in context.filesDir/iris_usage_stats.json,
 * automatically resetting when the local YYYY-MM-DD date changes.
 */
class FreeTierUsageTracker(context: Context) {
    private val file = File(context.applicationContext.filesDir, USAGE_FILE_NAME)

    fun loadSnapshot(todayYmd: String = currentYmd()): DailyUsageSnapshot {
        if (!file.exists()) {
            return DailyUsageSnapshot(dateYmd = todayYmd, counts = emptyMap())
        }
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val savedDate = root.optString("date", "")
            if (savedDate != todayYmd) {
                val reset = DailyUsageSnapshot(dateYmd = todayYmd, counts = emptyMap())
                saveSnapshot(reset)
                return reset
            }
            val countsObj = root.optJSONObject("counts") ?: JSONObject()
            val map = linkedMapOf<String, Int>()
            val keys = countsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = countsObj.optInt(k, 0)
            }
            DailyUsageSnapshot(dateYmd = todayYmd, counts = map)
        }.getOrDefault(DailyUsageSnapshot(dateYmd = todayYmd, counts = emptyMap()))
    }

    fun recordCall(provider: String, todayYmd: String = currentYmd()): DailyUsageSnapshot {
        val current = loadSnapshot(todayYmd)
        val updatedCounts = current.counts.toMutableMap()
        updatedCounts[provider] = (updatedCounts[provider] ?: 0) + 1
        val updated = DailyUsageSnapshot(dateYmd = todayYmd, counts = updatedCounts)
        saveSnapshot(updated)
        return updated
    }

    private fun saveSnapshot(snapshot: DailyUsageSnapshot) {
        val countsObj = JSONObject()
        for ((k, v) in snapshot.counts) {
            countsObj.put(k, v)
        }
        val root = JSONObject().apply {
            put("date", snapshot.dateYmd)
            put("counts", countsObj)
        }
        file.writeText(root.toString(), Charsets.UTF_8)
    }

    private fun currentYmd(): String = LocalDate.now(ZoneId.systemDefault()).toString()

    companion object {
        private const val USAGE_FILE_NAME = "iris_usage_stats.json"
    }
}

/**
 * Sandboxed self-improvement proposal log (strictly read/log only; never self-modifying code).
 */
class ImprovementProposalStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, PROPOSALS_FILE_NAME)

    fun loadAll(): List<ImprovementProposal> {
        if (!file.exists()) {
            val starter = defaultStarterProposals()
            saveAll(starter)
            return starter
        }
        return runCatching {
            decodeProposals(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun addProposal(title: String, rationale: String): List<ImprovementProposal> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return loadAll()
        val updated = loadAll() + ImprovementProposal(
            title = cleanTitle,
            rationale = rationale.trim(),
            status = ProposalStatus.PENDING,
        )
        saveAll(updated)
        return updated
    }

    fun updateStatus(id: String, status: ProposalStatus): List<ImprovementProposal> {
        val updated = loadAll().map { item ->
            if (item.id == id) item.copy(status = status) else item
        }
        saveAll(updated)
        return updated
    }

    private fun saveAll(proposals: List<ImprovementProposal>) {
        file.writeText(encodeProposals(proposals), Charsets.UTF_8)
    }

    private fun defaultStarterProposals(): List<ImprovementProposal> = listOf(
        ImprovementProposal(
            id = "starter-aisle-sync",
            title = "Auto-sort weekly meal ingredients into supermarket aisles",
            rationale = "Keeps Woolworths/Coles trips shorter by grouping fresh produce, fridge items, and pantry staples together.",
            status = ProposalStatus.PENDING,
        ),
        ImprovementProposal(
            id = "starter-quiet-digest",
            title = "Evening quiet-hours summary of unread SMS & GitHub PRs",
            rationale = "Bundles non-urgent notifications into one calm check-in before 8:00 pm.",
            status = ProposalStatus.PENDING,
        ),
    )

    companion object {
        private const val PROPOSALS_FILE_NAME = "iris_proposals.json"

        fun encodeProposals(proposals: List<ImprovementProposal>): String {
            val arr = JSONArray()
            for (p in proposals) {
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("rationale", p.rationale)
                        put("status", p.status.name)
                        put("createdAtMs", p.createdAtMs)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeProposals(json: String): List<ImprovementProposal> {
            val arr = JSONArray(json)
            val result = ArrayList<ImprovementProposal>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val status = runCatching {
                    ProposalStatus.valueOf(obj.optString("status", ProposalStatus.PENDING.name))
                }.getOrDefault(ProposalStatus.PENDING)
                result.add(
                    ImprovementProposal(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = title,
                        rationale = obj.optString("rationale", ""),
                        status = status,
                        createdAtMs = obj.optLong("createdAtMs", 0L),
                    )
                )
            }
            return result
        }
    }
}
