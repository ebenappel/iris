package au.iris.local.bridge

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class QueuedBridgeAction(
    val id: String = UUID.randomUUID().toString(),
    val action: String,
    val payloadJson: String,
    val summary: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Persists pending Calendar/Task/Draft actions to context.filesDir/iris_bridge_queue.json
 * when offline, and flushes them automatically when Wattle Bridge is reachable.
 */
class OfflineBridgeQueue(context: Context) {
    private val queueFile = File(context.applicationContext.filesDir, QUEUE_FILE_NAME)

    @Synchronized
    fun loadAll(): List<QueuedBridgeAction> {
        if (!queueFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(queueFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val action = o.optString("action", "")
                    val payloadJson = o.optString("payloadJson", "{}")
                    if (id.isNotBlank() && action.isNotBlank()) {
                        add(
                            QueuedBridgeAction(
                                id = id,
                                action = action,
                                payloadJson = payloadJson,
                                summary = o.optString("summary", action),
                                createdAtMs = o.optLong("createdAtMs", 0L),
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun enqueue(action: String, payload: JSONObject, summary: String): QueuedBridgeAction {
        val item = QueuedBridgeAction(
            action = action,
            payloadJson = payload.toString(),
            summary = summary,
        )
        val current = loadAll().toMutableList()
        current.add(item)
        saveAll(current)
        return item
    }

    @Synchronized
    fun removeById(id: String) {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
    }

    suspend fun flush(
        bridgeClient: BridgeClient,
        bridgeUrl: String,
        bridgeToken: String,
    ): Int {
        if (bridgeUrl.isBlank() || bridgeToken.isBlank()) return 0
        val pending = loadAll()
        if (pending.isEmpty()) return 0
        var flushedCount = 0
        for (item in pending) {
            val payloadObj = runCatching { JSONObject(item.payloadJson) }.getOrDefault(JSONObject())
            val res = bridgeClient.postAction(
                bridgeUrl = bridgeUrl,
                bridgeToken = bridgeToken,
                action = item.action,
                payload = payloadObj,
            )
            if (res.isSuccess) {
                removeById(item.id)
                flushedCount++
            } else {
                break
            }
        }
        return flushedCount
    }

    private fun saveAll(items: List<QueuedBridgeAction>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("action", item.action)
                    put("payloadJson", item.payloadJson)
                    put("summary", item.summary)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        queueFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    companion object {
        private const val QUEUE_FILE_NAME = "iris_bridge_queue.json"
    }
}
