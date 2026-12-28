package au.iris.local.system

import au.iris.local.companion.SpikeDiagnostics
import au.iris.local.llm.EngineState
import au.iris.local.theme.AnimationLevel
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsSupportTest {

    @Test
    fun floorStatusUsesCompanion3dRamFloorAndMarksAboveOrBelow() {
        val floor = MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB

        val atFloor = computeDiagnosticsFloorStatus(totalRamMb = 7072L, availRamMb = floor)
        assertEquals(floor, atFloor.floorMb)
        assertEquals(0L, atFloor.headroomMb)
        assertTrue(atFloor.isAboveFloor)
        assertEquals("ABOVE", atFloor.marker)

        val aboveFloor = computeDiagnosticsFloorStatus(totalRamMb = 7072L, availRamMb = floor + 450L)
        assertEquals(450L, aboveFloor.headroomMb)
        assertTrue(aboveFloor.isAboveFloor)
        assertEquals("ABOVE", aboveFloor.marker)

        val belowFloor = computeDiagnosticsFloorStatus(totalRamMb = 7072L, availRamMb = floor - 125L)
        assertEquals(-125L, belowFloor.headroomMb)
        assertFalse(belowFloor.isAboveFloor)
        assertEquals("BELOW", belowFloor.marker)
    }

    @Test
    fun lowestFreeRamTracksMinimumAndIgnoresNegativeSamples() {
        var low: Long? = null
        assertNull(updateLowestFreeRamMb(low, -1L))

        low = updateLowestFreeRamMb(low, 1800L)
        assertEquals(1800L, low)

        low = updateLowestFreeRamMb(low, 2100L)
        assertEquals(1800L, low)

        low = updateLowestFreeRamMb(low, 950L)
        assertEquals(950L, low)

        low = updateLowestFreeRamMb(low, -5L)
        assertEquals(950L, low)
    }

    @Test
    fun eventLogCapsAtFifteenMostRecentAndIgnoresBlankMessages() {
        var events = emptyList<DiagnosticsEvent>()
        events = appendDiagnosticsEvent(events, "   ", timestampMs = 1_000L)
        assertTrue(events.isEmpty())

        for (i in 1..20) {
            events = appendDiagnosticsEvent(
                existing = events,
                message = "Event $i",
                timestampMs = i * 1_000L,
            )
        }

        assertEquals(DIAGNOSTICS_EVENT_LOG_CAP, events.size)
        assertEquals("Event 20", events.first().message)
        assertEquals("Event 6", events.last().message)
    }

    @Test
    fun formatGemmaStateLabelReflectsAllEngineStates() {
        assertEquals("Unloaded", formatGemmaStateLabel(EngineState.Idle))
        assertEquals("Loading", formatGemmaStateLabel(EngineState.Loading("Loading...")))
        assertEquals("Loaded (GPU)", formatGemmaStateLabel(EngineState.Ready("/path/model.litertlm", "GPU")))
        assertEquals("Unloaded (Error: OOM)", formatGemmaStateLabel(EngineState.Error("OOM")))
    }

    @Test
    fun formatDiagnosticsReadoutIncludesAllSectionsAndHandlesInactive3d() {
        val sample = DeviceDiagnosticsSample(
            totalRamMb = 7072L,
            availRamMb = 1400L,
            systemLowMemory = false,
            pssMb = 310L,
            nativePssMb = 120L,
            nativeHeapMb = 95L,
            graphicsMb = 44L,
            thermalStatusLabel = "Light",
            sampledAtMs = 1_700_000_000_000L,
        )
        val events = listOf(
            DiagnosticsEvent(timestampMs = 1_700_000_000_000L, message = "Gemma unloaded (planner: Camera)"),
        )
        val readout = formatDiagnosticsReadout(
            input = DiagnosticsReadoutInput(
                gemmaStateLabel = "Unloaded",
                activeConsumerLabel = "Idle",
                lastUnloadedConsumer = "Gemma LLM",
                sample = sample,
                spike = null,
                lowestFreeRamMb = 1200L,
                animationLevel = AnimationLevel.GENTLE,
                lowEnergyMode = true,
                safeMode = false,
                buildLabel = "Iris Local v1.0.0-beta9 (abc1234 · 2026-12-29 00:00 UTC)",
                events = events,
                generatedAtMs = 1_700_000_005_000L,
            ),
            zoneId = ZoneOffset.UTC,
        )

        assertTrue(readout.contains("Iris Local Diagnostics ("))
        assertTrue(readout.contains("Build: Iris Local v1.0.0-beta9 (abc1234 · 2026-12-29 00:00 UTC)"))
        assertTrue(readout.contains("Gemma: Unloaded"))
        assertTrue(readout.contains("Last unloaded by planner: Gemma LLM"))
        assertTrue(readout.contains("Floor ${MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB} MB"))
        assertTrue(readout.contains("[ABOVE]"))
        assertTrue(readout.contains("Lowest free RAM (since opened): 1200 MB"))
        assertTrue(readout.contains("Iris PSS 310 MB"))
        assertTrue(readout.contains("3D Companion: Filament Not running · Load Filament not running · FPS Filament not running · Gesture Filament not running"))
        assertTrue(readout.contains("Animation GENTLE · Low-Energy On · Safe Mode Off · Thermal Light · Low-memory flag No"))
        assertTrue(readout.contains("Gemma unloaded (planner: Camera)"))
    }

    @Test
    fun formatDiagnosticsReadoutIncludesActive3dMetricsWhenSpikePresent() {
        val sample = DeviceDiagnosticsSample(
            totalRamMb = 7072L,
            availRamMb = 750L,
            systemLowMemory = true,
            pssMb = 480L,
            nativePssMb = 200L,
            nativeHeapMb = 160L,
            graphicsMb = -1L,
            thermalStatusLabel = "Moderate",
            sampledAtMs = 1_700_000_000_000L,
        )
        val spike = SpikeDiagnostics(
            totalRamMb = 7072L,
            availRamMb = 750L,
            pssMb = 480L,
            nativePssMb = 200L,
            nativeHeapMb = 160L,
            graphicsMb = -1L,
            baselinePssMb = 300L,
            baselineGraphicsMb = -1L,
            loadTimeMs = 840L,
            fps = 58.6f,
            activeGesture = "Gaze Drift",
        )
        val readout = formatDiagnosticsReadout(
            input = DiagnosticsReadoutInput(
                gemmaStateLabel = "Loaded (CPU)",
                activeConsumerLabel = "3D Companion",
                lastUnloadedConsumer = null,
                sample = sample,
                spike = spike,
                lowestFreeRamMb = 750L,
                animationLevel = AnimationLevel.FULL,
                lowEnergyMode = false,
                safeMode = true,
                buildLabel = "Iris Local v1.0.0-beta9 (abc1234 · 2026-12-29 00:00 UTC)",
                events = emptyList(),
                generatedAtMs = 1_700_000_005_000L,
            ),
            zoneId = ZoneOffset.UTC,
        )

        assertTrue(readout.contains("[BELOW]"))
        assertTrue(readout.contains("Graphics n/a"))
        assertTrue(readout.contains("3D Companion: Filament Running · Load 840 ms · FPS 59 FPS · Gesture Gaze Drift"))
        assertTrue(readout.contains("Safe Mode On · Thermal Moderate · Low-memory flag Yes"))
        assertTrue(readout.contains("  None"))
    }
}
