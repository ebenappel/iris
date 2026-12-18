package au.iris.local.memory

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import au.iris.local.system.HeavyConsumer
import au.iris.local.system.MemoryBudgetManager
import java.util.concurrent.TimeUnit

data class ReindexStatus(
    val lastTimestampMs: Long,
    val lastItemCount: Int,
    val activeBackendLabel: String,
)

/**
 * Pure-Kotlin gate ensuring background re-indexing runs ONLY when charging,
 * battery is not low, and neither Camera nor Studio ML is active.
 */
fun canRunBackgroundReindex(
    isCharging: Boolean,
    isBatteryLow: Boolean,
    activeHeavyConsumer: HeavyConsumer,
): Boolean {
    return isCharging &&
        !isBatteryLow &&
        activeHeavyConsumer != HeavyConsumer.CAMERA &&
        activeHeavyConsumer != HeavyConsumer.STUDIO_ML
}

/**
 * WorkManager worker that re-indexes [UnifiedMemoryIndex] embeddings while charging.
 * Evaluates [MemoryBudgetManager] for [HeavyConsumer.EMBEDDINGS_REINDEX] before running.
 */
class BackgroundReindexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val batteryStatus = applicationContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        )
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100f) / scale else 100f
        val isBatteryLow = batteryPct < 20f

        if (!canRunBackgroundReindex(isCharging, isBatteryLow, HeavyConsumer.NONE)) {
            return Result.retry()
        }

        val outcome = BackgroundReindexScheduler.runReindexNow(applicationContext)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}

object BackgroundReindexScheduler {
    private const val PREFS_NAME = "iris_memory_reindex_prefs"
    private const val KEY_LAST_REINDEX_TS = "last_reindex_timestamp"
    private const val KEY_LAST_REINDEX_COUNT = "last_reindex_item_count"
    private const val UNIQUE_PERIODIC_WORK = "iris_charging_memory_reindex"
    private const val UNIQUE_IMMEDIATE_WORK = "iris_immediate_memory_reindex"

    fun scheduleChargingOnlyReindex(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(true)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<BackgroundReindexWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun enqueueChargingReindexOnce(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(true)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = OneTimeWorkRequestBuilder<BackgroundReindexWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun runReindexNow(
        context: Context,
        currentHeavyConsumer: HeavyConsumer = HeavyConsumer.NONE,
        onUnloadGemma: (() -> Unit)? = null,
    ): kotlin.Result<ReindexStatus> = runCatching {
        val appContext = context.applicationContext
        val availMb = MemoryBudgetManager.readAvailableRamMb(appContext)
        val plan = MemoryBudgetManager.evaluateMemoryTransition(
            current = currentHeavyConsumer,
            requested = HeavyConsumer.EMBEDDINGS_REINDEX,
            availableRamMb = availMb,
        )
        if (plan.shouldUnloadGemma) {
            onUnloadGemma?.invoke()
        }

        val engine = EmbeddingGemma2Engine(appContext)
        val index = UnifiedMemoryIndex(appContext, engine)
        val count = index.reindexAll()
        val now = System.currentTimeMillis()
        prefs(appContext).edit()
            .putLong(KEY_LAST_REINDEX_TS, now)
            .putInt(KEY_LAST_REINDEX_COUNT, count)
            .apply()

        ReindexStatus(
            lastTimestampMs = now,
            lastItemCount = count,
            activeBackendLabel = engine.activeBackend().label,
        )
    }

    fun getLastReindexStatus(context: Context): ReindexStatus {
        val appContext = context.applicationContext
        val p = prefs(appContext)
        val engine = EmbeddingGemma2Engine(appContext)
        return ReindexStatus(
            lastTimestampMs = p.getLong(KEY_LAST_REINDEX_TS, 0L),
            lastItemCount = p.getInt(KEY_LAST_REINDEX_COUNT, 0),
            activeBackendLabel = engine.activeBackend().label,
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
