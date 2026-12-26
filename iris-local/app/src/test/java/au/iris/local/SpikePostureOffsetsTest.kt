package au.iris.local

import au.iris.local.companion.CompanionState
import au.iris.local.companion.computeSpikePostureOffsets
import org.junit.Assert.assertTrue
import org.junit.Test

class SpikePostureOffsetsTest {
    @Test
    fun everyStateHasDistinctBoldPosture() {
        val poses = CompanionState.values().associateWith { computeSpikePostureOffsets(it, 1.3f) }
        poses.values.forEach { assertTrue(it.isNotEmpty()) }
        val celebrate = poses.getValue(CompanionState.CELEBRATING)
        assertTrue(kotlin.math.abs(celebrate.getValue("LeftUpperArm").zDeg) > 45f)
        assertTrue(poses.getValue(CompanionState.SLEEPY).getValue("Head").xDeg > 10f)
        assertTrue(computeSpikePostureOffsets(CompanionState.IDLE, Float.NaN).isEmpty())
    }
}
