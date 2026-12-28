package au.iris.local.system

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import au.iris.local.companion.SpikeDiagnostics
import au.iris.local.llm.EngineState
import au.iris.local.theme.AnimationLevel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val DIAGNOSTICS_EVENT_LOG_CAP = 15
private const val BYTES_PER_MB = 1024L * 1024L

data class DiagnosticsEvent(
    val timestampMs: Long,
    val message: String,
)

data class DeviceDiagnosticsSample(
    val totalRamMb: Long,
    val availRamMb: Long,
    val systemLowMemory: Boolean,
    val pssMb: Long,
    val nativePssMb: Long,
    val nativeHeapMb: Long,
    val graphicsMb: Long,
    val thermalStatusLabel: String,
    val sampledAtMs: Long,
)

data class DiagnosticsFloorStatus(
    val totalRamMb: Long,
    val availRamMb: Long,
    val floorMb: Long,
    val headroomMb: Long,
    val isAboveFloor: Boolean,
) {
    val marker: String
        get() = if (isAboveFloor) "ABOVE" else "BELOW"
}

data class DiagnosticsReadoutInput(
    val gemmaStateLabel: String,
    val activeConsumerLabel: String,
    val lastUnloadedConsumer: String?,
    val sample: DeviceDiagnosticsSample,
    val spike: SpikeDiagnostics?,
    val lowestFreeRamMb: Long?,
    val animationLevel: AnimationLevel,
    val lowEnergyMode: Boolean,
    val safeMode: Boolean,
    val buildLabel: String,
    val events: List<DiagnosticsEvent>,
    val generatedAtMs: Long,
)

fun computeDiagnosticsFloorStatus(
    totalRamMb: Long,
    availRamMb: Long,
    floorMb: Long = MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB,
): DiagnosticsFloorStatus {
    val headroomMb = availRamMb - floorMb
    return DiagnosticsFloorStatus(
        totalRamMb = totalRamMb,
        availRamMb = availRamMb,
        floorMb = floorMb,
        headroomMb = headroomMb,
        isAboveFloor = availRamMb >= floorMb,
    )
}

fun updateLowestFreeRamMb(currentLowestMb: Long?, sampleAvailRamMb: Long): Long? {
    if (sampleAvailRamMb < 0L) return currentLowestMb
    return if (currentLowestMb == null || sampleAvailRamMb < currentLowestMb) {
        sampleAvailRamMb
    } else {
        currentLowestMb
    }
}

fun appendDiagnosticsEvent(
    existing: List<DiagnosticsEvent>,
    message: String,
    timestampMs: Long,
    maxEntries: Int = DIAGNOSTICS_EVENT_LOG_CAP,
): List<DiagnosticsEvent> {
    val trimmed = message.trim()
    if (trimmed.isEmpty() || maxEntries <= 0) return existing.take(maxEntries.coerceAtLeast(0))
    return (listOf(DiagnosticsEvent(timestampMs = timestampMs, message = trimmed)) + existing)
        .take(maxEntries)
}

fun formatGemmaStateLabel(engineState: EngineState): String =
    when (engineState) {
        is EngineState.Idle -> "Unloaded"
        is EngineState.Loading -> "Loading"
        is EngineState.Ready -> "Loaded (${engineState.backendLabel})"
        is EngineState.Error -> "Unloaded (Error: ${engineState.message})"
    }

fun formatDiagnosticsTime(
    timestampMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)
    .withZone(zoneId)
    .format(Instant.ofEpochMilli(timestampMs))

fun formatDiagnosticsTimestamp(
    timestampMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    .withZone(zoneId)
    .format(Instant.ofEpochMilli(timestampMs))

fun formatDiagnosticsReadout(
    input: DiagnosticsReadoutInput,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val floor = computeDiagnosticsFloorStatus(
        totalRamMb = input.sample.totalRamMb,
        availRamMb = input.sample.availRamMb,
        floorMb = MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB,
    )
    val headroomStr = if (floor.headroomMb >= 0L) "+${floor.headroomMb}" else "${floor.headroomMb}"
    val graphicsStr = if (input.sample.graphicsMb >= 0L) "${input.sample.graphicsMb} MB" else "n/a"
    val lowestStr = input.lowestFreeRamMb?.let { "$it MB" } ?: "n/a"
    val spike = input.spike
    val filamentStr = if (spike != null) "Running" else "Not running"
    val loadStr = when {
        spike == null -> "Filament not running"
        spike.loadTimeMs > 0L -> "${spike.loadTimeMs} ms"
        else -> "loading"
    }
    val fpsStr = if (spike != null) String.format(Locale.US, "%.0f FPS", spike.fps) else "Filament not running"
    val gestureStr = spike?.activeGesture ?: "Filament not running"

    val sb = StringBuilder()
    sb.appendLine("Iris Local Diagnostics (${formatDiagnosticsTimestamp(input.generatedAtMs, zoneId)})")
    sb.appendLine("Build: ${input.buildLabel}")
    sb.appendLine("Gemma: ${input.gemmaStateLabel}")
    sb.appendLine("Active consumer: ${input.activeConsumerLabel}")
    sb.appendLine("Last unloaded by planner: ${input.lastUnloadedConsumer ?: "None"}")
    sb.appendLine(
        "RAM floor: Device ${floor.totalRamMb} MB · Free ${floor.availRamMb} MB · " +
            "Floor ${floor.floorMb} MB · Headroom $headroomStr MB [${floor.marker}]",
    )
    sb.appendLine("Lowest free RAM (since opened): $lowestStr")
    sb.appendLine(
        "Memory: Iris PSS ${input.sample.pssMb} MB · Native ${input.sample.nativePssMb} MB · " +
            "Native heap ${input.sample.nativeHeapMb} MB · Graphics $graphicsStr",
    )
    sb.appendLine("3D Companion: Filament $filamentStr · Load $loadStr · FPS $fpsStr · Gesture $gestureStr")
    sb.appendLine(
        "Modes & thermal: Animation ${input.animationLevel.name} · " +
            "Low-Energy ${if (input.lowEnergyMode) "On" else "Off"} · " +
            "Safe Mode ${if (input.safeMode) "On" else "Off"} · " +
            "Thermal ${input.sample.thermalStatusLabel} · " +
            "Low-memory flag ${if (input.sample.systemLowMemory) "Yes" else "No"}",
    )
    sb.appendLine("Events (last ${DIAGNOSTICS_EVENT_LOG_CAP}):")
    if (input.events.isEmpty()) {
        sb.append("  None")
    } else {
        input.events.forEachIndexed { idx, ev ->
            val line = "  [${formatDiagnosticsTime(ev.timestampMs, zoneId)}] ${ev.message}"
            if (idx == input.events.lastIndex) sb.append(line) else sb.appendLine(line)
        }
    }
    return sb.toString()
}

fun sampleDeviceDiagnostics(
    context: Context,
    nowMs: Long = System.currentTimeMillis(),
): DeviceDiagnosticsSample {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(mi)

    val dbg = Debug.MemoryInfo()
    Debug.getMemoryInfo(dbg)
    val graphicsKb = dbg.getMemoryStat("summary.graphics")?.toLongOrNull() ?: -1L
    val graphicsMb = if (graphicsKb >= 0L) graphicsKb / 1024L else -1L

    return DeviceDiagnosticsSample(
        totalRamMb = mi.totalMem / BYTES_PER_MB,
        availRamMb = mi.availMem / BYTES_PER_MB,
        systemLowMemory = mi.lowMemory,
        pssMb = dbg.totalPss / 1024L,
        nativePssMb = dbg.nativePss / 1024L,
        nativeHeapMb = Debug.getNativeHeapAllocatedSize() / BYTES_PER_MB,
        graphicsMb = graphicsMb,
        thermalStatusLabel = readThermalStatusLabel(context),
        sampledAtMs = nowMs,
    )
}

fun readThermalStatusLabel(context: Context): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Unavailable"
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "Unavailable"
    return when (pm.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "None"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> "Unknown"
    }
}
