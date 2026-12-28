package au.iris.local.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryPlannerPolicyTest {

    @Test
    fun unknownOrSmallTotalRamUsesSingleHeavyTier() {
        assertEquals(MemoryTier.SINGLE_HEAVY, MemoryBudgetManager.tierFor(0L))
        assertEquals(MemoryTier.SINGLE_HEAVY, MemoryBudgetManager.tierFor(7072L))
        assertEquals(MemoryTier.ROOMY, MemoryBudgetManager.tierFor(11_500L))
    }

    @Test
    fun eightGbPhonePausesThe3dCompanionWhenGemmaIsRequested() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 1800L,
            totalRamMb = 7072L,
            companion3dActive = true,
        )
        assertTrue(plan.shouldReleaseCompanion3d)
        assertTrue(plan.resumeCompanion3dAfterGemma)
        assertFalse(plan.shouldUnloadGemma)
    }

    @Test
    fun roomyPhoneKeepsBothWhenFreeRamStaysAboveThreshold() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 4500L,
            totalRamMb = 11_500L,
            companion3dActive = true,
        )
        assertFalse(plan.shouldReleaseCompanion3d)
        assertFalse(plan.resumeCompanion3dAfterGemma)
    }

    @Test
    fun roomyPhoneStillPausesThe3dCompanionWhenFreeRamIsTight() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 3000L,
            totalRamMb = 11_500L,
            companion3dActive = true,
        )
        assertTrue(plan.shouldReleaseCompanion3d)
    }

    @Test
    fun opening3dWithGemmaLoadedCountsTheRamGemmaWillFree() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.COMPANION_3D,
            availableRamMb = 700L,
            totalRamMb = 7072L,
            companion3dActive = false,
        )
        assertTrue(plan.shouldUnloadGemma)
        assertEquals(700L + MemoryBudgetManager.GEMMA_RELEASE_CREDIT_MB, plan.projectedAvailableRamMb)
        assertTrue(plan.projectedAvailableRamMb >= 1800L)
    }

    @Test
    fun roomyPhoneKeepsGemmaWhenOpening3dWithPlentyOfFreeRam() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.COMPANION_3D,
            availableRamMb = 3000L,
            totalRamMb = 11_500L,
            companion3dActive = false,
        )
        assertFalse(plan.shouldUnloadGemma)
    }

    @Test
    fun originalPlannerBehaviourIsUnchanged() {
        val plan = MemoryBudgetManager.evaluateMemoryTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.CAMERA,
            availableRamMb = 3000L,
        )
        assertTrue(plan.shouldUnloadGemma)
        assertFalse(plan.shouldReleaseCompanion3d)
    }

    @Test
    fun gemmaReleaseDescriptionShowsMeasuredFreeRam() {
        assertEquals(
            "Gemma released: free RAM 640 MB to 2310 MB",
            MemoryBudgetManager.describeGemmaRelease(640L, 2310L),
        )
        assertEquals("Gemma released", MemoryBudgetManager.describeGemmaRelease(-1L, 2310L))
    }

    @Test
    fun header3dCompanionActivePausesWhenGemmaLoadsOnEightGbPhone() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 2200L,
            totalRamMb = 7072L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertTrue(plan.shouldReleaseCompanion3d)
        assertTrue(plan.resumeCompanion3dAfterGemma)
        assertFalse(plan.shouldUnloadGemma)
    }

    @Test
    fun header3dCompanionActivePausesOnRoomyPhoneWhenFreeRamIsTight() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 3000L,
            totalRamMb = 11_500L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertTrue(plan.shouldReleaseCompanion3d)
        assertTrue(plan.resumeCompanion3dAfterGemma)
        assertFalse(plan.shouldUnloadGemma)
    }

    @Test
    fun header3dCompanionActiveCoexistsOnRoomyPhoneWhenFreeRamIsAmple() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 4500L,
            totalRamMb = 11_500L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertFalse(plan.shouldReleaseCompanion3d)
        assertFalse(plan.resumeCompanion3dAfterGemma)
    }
}
