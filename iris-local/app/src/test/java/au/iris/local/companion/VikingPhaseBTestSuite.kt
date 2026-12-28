package au.iris.local.companion

import au.iris.local.companion.gaze.VikingMicroGestureEngineTest
import au.iris.local.companion.gaze.VikingMicroGestureGroundingTest
import au.iris.local.system.MemoryPlannerPolicyTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

/**
 * Consolidated Phase V-B / V-C release verification suite (VB07 / VC02 / VC03 / VC04).
 *
 * Groups the Viking 3D companion unit test classes:
 * - [VikingMicroGestureEngineTest]: procedural gaze, blinking, and tap reactions (VB05)
 * - [VikingMicroGestureGroundingTest]: grounding 0.125 Hz breathing cadence, saccade suppression, and low-energy pacing (VC04)
 * - [VikingLightingScheduleTest]: dynamic time-of-day lighting slots, boundaries, and intensity clamping (VC03)
 * - [FilamentCompanionFallbackTest]: main renderer opt-in, comfort controls, and RAM fallback (VB06)
 * - [SpeechMouthModelTest]: offline text-driven lip-sync model and TTS tracker (VB04)
 * - [MoodReactionPolicyTest]: conservative offline reply/event mood reactions and comfort gating (VC02)
 * - [MemoryPlannerPolicyTest]: MemoryBudgetManager tiering and transition policies (VB03/VB06)
 * - [VikingOfflinePrivacyTest]: offline-only network isolation guard (VB07)
 */
@RunWith(Suite::class)
@Suite.SuiteClasses(
    VikingMicroGestureEngineTest::class,
    VikingMicroGestureGroundingTest::class,
    VikingLightingScheduleTest::class,
    FilamentCompanionFallbackTest::class,
    SpeechMouthModelTest::class,
    MoodReactionPolicyTest::class,
    MemoryPlannerPolicyTest::class,
    VikingOfflinePrivacyTest::class,
)
class VikingPhaseBTestSuite
