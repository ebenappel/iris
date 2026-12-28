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
    fun companion3dRamFloorIs800Mb() {
        assertEquals(800L, MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB)
    }

    @Test
    fun eightGbPhoneCoexistsWith3dCompanionWhenFreeRamIsAtOrAbove800Mb() {
        val atFloor = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 800L,
            totalRamMb = 7072L,
            companion3dActive = true,
        )
        assertFalse(atFloor.shouldReleaseCompanion3d)
        assertFalse(atFloor.resumeCompanion3dAfterGemma)
        assertFalse(atFloor.shouldUnloadGemma)

        val aboveFloor = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 1800L,
            totalRamMb = 7072L,
            companion3dActive = true,
        )
        assertFalse(aboveFloor.shouldReleaseCompanion3d)
        assertFalse(aboveFloor.resumeCompanion3dAfterGemma)
        assertFalse(aboveFloor.shouldUnloadGemma)
    }

    @Test
    fun roomyPhoneKeepsBothWhenFreeRamIsAtOrAbove800Mb() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 4500L,
            totalRamMb = 11_500L,
            companion3dActive = true,
        )
        assertFalse(plan.shouldReleaseCompanion3d)
        assertFalse(plan.resumeCompanion3dAfterGemma)
        assertFalse(plan.shouldUnloadGemma)
    }

    @Test
    fun companion3dPausesOnlyWhenFreeRamDropsStrictlyBelow800Mb() {
        val eightGbTight = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 799L,
            totalRamMb = 7072L,
            companion3dActive = true,
        )
        assertTrue(eightGbTight.shouldReleaseCompanion3d)
        assertTrue(eightGbTight.resumeCompanion3dAfterGemma)
        assertFalse(eightGbTight.shouldUnloadGemma)

        val roomyTight = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.COMPANION_3D,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 799L,
            totalRamMb = 11_500L,
            companion3dActive = true,
        )
        assertTrue(roomyTight.shouldReleaseCompanion3d)
        assertTrue(roomyTight.resumeCompanion3dAfterGemma)
        assertFalse(roomyTight.shouldUnloadGemma)
    }

    @Test
    fun opening3dWithGemmaLoadedCountsTheRamGemmaWillFreeWhenBelow800Mb() {
        val plan = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.COMPANION_3D,
            availableRamMb = 700L,
            totalRamMb = 7072L,
            companion3dActive = false,
        )
        assertTrue(plan.shouldUnloadGemma)
        assertEquals(700L + MemoryBudgetManager.GEMMA_RELEASE_CREDIT_MB, plan.projectedAvailableRamMb)
        assertTrue(plan.projectedAvailableRamMb >= MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB)
    }

    @Test
    fun opening3dWithGemmaLoadedKeepsGemmaWhenFreeRamIsAtOrAbove800Mb() {
        val eightGbAtFloor = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.COMPANION_3D,
            availableRamMb = 800L,
            totalRamMb = 7072L,
            companion3dActive = false,
        )
        assertFalse(eightGbAtFloor.shouldUnloadGemma)
        assertEquals(800L, eightGbAtFloor.projectedAvailableRamMb)

        val roomyAmple = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.GEMMA_LLM,
            requested = HeavyConsumer.COMPANION_3D,
            availableRamMb = 3000L,
            totalRamMb = 11_500L,
            companion3dActive = false,
        )
        assertFalse(roomyAmple.shouldUnloadGemma)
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
    fun header3dCompanionCoexistsWithGemmaWhenFreeRamIsAtOrAbove800Mb() {
        val atFloorEightGb = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 800L,
            totalRamMb = 7072L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertFalse(atFloorEightGb.shouldReleaseCompanion3d)
        assertFalse(atFloorEightGb.resumeCompanion3dAfterGemma)
        assertFalse(atFloorEightGb.shouldUnloadGemma)

        val midRamEightGb = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 2200L,
            totalRamMb = 7072L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertFalse(midRamEightGb.shouldReleaseCompanion3d)
        assertFalse(midRamEightGb.resumeCompanion3dAfterGemma)
        assertFalse(midRamEightGb.shouldUnloadGemma)

        val roomyPhone = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 3000L,
            totalRamMb = 11_500L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertFalse(roomyPhone.shouldReleaseCompanion3d)
        assertFalse(roomyPhone.resumeCompanion3dAfterGemma)
        assertFalse(roomyPhone.shouldUnloadGemma)
    }

    @Test
    fun header3dCompanionFallsBackTo2dOnlyWhenFreeRamDropsStrictlyBelow800Mb() {
        val justBelowFloor = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 799L,
            totalRamMb = 7072L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertTrue(justBelowFloor.shouldReleaseCompanion3d)
        assertTrue(justBelowFloor.resumeCompanion3dAfterGemma)
        assertFalse(justBelowFloor.shouldUnloadGemma)

        val criticallyLowRoomy = MemoryBudgetManager.planTransition(
            current = HeavyConsumer.NONE,
            requested = HeavyConsumer.GEMMA_LLM,
            availableRamMb = 512L,
            totalRamMb = 11_500L,
            companion3dActive = false,
            headerCompanion3dActive = true,
        )
        assertTrue(criticallyLowRoomy.shouldReleaseCompanion3d)
        assertTrue(criticallyLowRoomy.resumeCompanion3dAfterGemma)
        assertFalse(criticallyLowRoomy.shouldUnloadGemma)
    }
}
