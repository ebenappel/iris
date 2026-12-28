package au.iris.local.companion

import au.iris.local.companion.gaze.VikingMicroGestureEngineTest
import au.iris.local.system.MemoryPlannerPolicyTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

/**
 * Consolidated Phase V-B release verification suite (VB07).
 *
 * Groups the Viking 3D companion unit test classes:
 * - [VikingMicroGestureEngineTest]: procedural gaze, blinking, and tap reactions (VB05)
 * - [FilamentCompanionFallbackTest]: main renderer opt-in, comfort controls, and RAM fallback (VB06)
 * - [SpeechMouthModelTest]: offline text-driven lip-sync model and TTS tracker (VB04)
 * - [MoodReactionPolicyTest]: conservative offline reply/event mood reactions and comfort gating (VC02)
 * - [MemoryPlannerPolicyTest]: MemoryBudgetManager tiering and transition policies (VB03/VB06)
 * - [VikingOfflinePrivacyTest]: offline-only network isolation guard (VB07)
 */
@RunWith(Suite::class)
@Suite.SuiteClasses(
    VikingMicroGestureEngineTest::class,
    FilamentCompanionFallbackTest::class,
    SpeechMouthModelTest::class,
    MoodReactionPolicyTest::class,
    MemoryPlannerPolicyTest::class,
    VikingOfflinePrivacyTest::class,
)
class VikingPhaseBTestSuite
