package au.iris.local.companion

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SpikeDiagnosticsStoreTest {

    @Before
    fun setUp() {
        SpikeDiagnosticsStore.clearAll()
    }

    @After
    fun tearDown() {
        SpikeDiagnosticsStore.clearAll()
    }

    private fun sampleDiagnostics(
        loadTimeMs: Long = 620L,
        fps: Float = 60f,
        gesture: String = "Ambient Drift",
    ) = SpikeDiagnostics(
        totalRamMb = 7072L,
        availRamMb = 1450L,
        pssMb = 340L,
        nativePssMb = 130L,
        nativeHeapMb = 90L,
        graphicsMb = 52L,
        baselinePssMb = 290L,
        baselineGraphicsMb = 30L,
        loadTimeMs = loadTimeMs,
        fps = fps,
        activeGesture = gesture,
    )

    @Test
    fun latestIsNullByDefault() {
        assertNull(SpikeDiagnosticsStore.current)
        assertNull(SpikeDiagnosticsStore.latest.value)
    }

    @Test
    fun updateSetsLatestAndCurrentDiagnostics() {
        val sample = sampleDiagnostics(loadTimeMs = 740L, fps = 58.4f, gesture = "Look Up")

        SpikeDiagnosticsStore.update(sample, sourceId = "header")

        assertEquals(sample, SpikeDiagnosticsStore.current)
        assertEquals(sample, SpikeDiagnosticsStore.latest.value)
    }

    @Test
    fun clearOnFallbackResetsLatestToNull() {
        val sample = sampleDiagnostics()
        SpikeDiagnosticsStore.update(sample, sourceId = "preview")
        assertEquals(sample, SpikeDiagnosticsStore.current)

        SpikeDiagnosticsStore.clearOnFallback(sourceId = "preview")

        assertNull(SpikeDiagnosticsStore.current)
        assertNull(SpikeDiagnosticsStore.latest.value)
    }

    @Test
    fun stoppingOneSourceRetainsOtherRunningSourceUntilAllStop() {
        val headerSample = sampleDiagnostics(loadTimeMs = 500L, fps = 60f, gesture = "Ambient Drift")
        val previewSample = sampleDiagnostics(loadTimeMs = 810L, fps = 55f, gesture = "Head Tilt")

        SpikeDiagnosticsStore.update(headerSample, sourceId = "header")
        SpikeDiagnosticsStore.update(previewSample, sourceId = "preview")
        assertEquals(previewSample, SpikeDiagnosticsStore.current)

        SpikeDiagnosticsStore.clearSource(sourceId = "preview")
        assertEquals(headerSample, SpikeDiagnosticsStore.current)

        SpikeDiagnosticsStore.clearOnFallback(sourceId = "header")
        assertNull(SpikeDiagnosticsStore.current)
        assertNull(SpikeDiagnosticsStore.latest.value)
    }
}
