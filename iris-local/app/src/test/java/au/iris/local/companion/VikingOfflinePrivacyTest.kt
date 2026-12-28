package au.iris.local.companion

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline privacy verification gate for Phase V-B / V-C (VB07 / VC05).
 *
 * Guarantees that the Viking 3D companion renderer, procedural micro-gesture engine,
 * speech lip-sync tracker, lighting schedule, mood reaction policy, and all companion
 * package sources contain zero network, telemetry, or cloud imports/references,
 * ensuring strictly offline local operation.
 */
class VikingOfflinePrivacyTest {

    private val forbiddenNetworkPatterns = listOf(
        "java.net.URL",
        "java.net.URI",
        "java.net.HttpURLConnection",
        "java.net.Socket",
        "java.net.http.",
        "javax.net.",
        "okhttp3",
        "retrofit2",
        "retrofit",
        "io.ktor.client",
        "org.apache.http",
    )

    private val forbiddenTelemetryPatterns = listOf(
        "com.google.firebase.analytics",
        "com.google.firebase.crashlytics",
        "com.google.firebase.perf",
        "com.google.android.gms.analytics",
        "com.google.android.gms.measurement",
        "io.sentry",
        "com.datadog",
        "com.amplitude",
        "com.mixpanel",
        "com.segment",
        "com.bugsnag",
        "com.newrelic",
        "com.microsoft.appcenter",
        "io.opentelemetry",
    )

    private val forbiddenCloudPatterns = listOf(
        "com.google.firebase",
        "com.google.cloud",
        "com.google.api.services",
        "com.google.ai.client",
        "com.amazonaws",
        "software.amazon.awssdk",
        "com.azure",
        "ai.openai",
        "com.anthropic",
    )

    private fun companionSourceRoot(): File = listOf(
        "src/main/java/au/iris/local/companion",
        "app/src/main/java/au/iris/local/companion",
        "iris-local/app/src/main/java/au/iris/local/companion",
    ).map(::File).firstOrNull { it.isDirectory }
        ?: error("Could not locate au.iris.local.companion source directory from ${File(".").absolutePath}")

    @Test
    fun coreVikingCompanionClassesContainZeroNetworkImports() {
        val root = companionSourceRoot()
        val requiredTargets = listOf(
            "gaze/VikingMicroGestureEngine.kt" to "class VikingMicroGestureEngine",
            "FilamentCompanionSpikeView.kt" to "fun FilamentCompanionSpikeHost",
            "IrisCompanionRenderer.kt" to "class Filament3dCompanionRenderer",
            "SpeechMouthModel.kt" to "object SpeechMouthTracker",
            "MoodReactionPolicy.kt" to "object MoodReactionPolicy",
            "VikingLightingSchedule.kt" to "object VikingLightingSchedule",
            "guide/CompanionCaptionState.kt" to "data class CompanionCaptionState",
            "guide/GuideTargetRegistry.kt" to "class GuideTargetRegistry",
            "guide/WalkthroughEngine.kt" to "data class WalkthroughState",
            "guide/CompanionCaptionBar.kt" to "fun CompanionCaptionBar",
            "guide/GuideOverlay.kt" to "fun GuideHighlightOverlay",
        )

        for ((relativePath, expectedDeclaration) in requiredTargets) {
            val file = File(root, relativePath)
            assertTrue("Expected companion source file at ${file.path}", file.isFile)
            val content = file.readText()
            assertTrue(
                "Expected '$expectedDeclaration' in $relativePath",
                content.contains(expectedDeclaration),
            )
            assertNoForbiddenPatterns(relativePath, content, "network", forbiddenNetworkPatterns)
            assertNoForbiddenPatterns(relativePath, content, "telemetry", forbiddenTelemetryPatterns)
            assertNoForbiddenPatterns(relativePath, content, "cloud", forbiddenCloudPatterns)
        }
    }

    @Test
    fun allCompanionPackageFilesContainZeroNetworkImports() {
        val root = companionSourceRoot()
        val kotlinFiles = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()

        assertTrue("Expected companion Kotlin sources under ${root.path}", kotlinFiles.isNotEmpty())
        for (file in kotlinFiles) {
            val relativePath = file.relativeTo(root).path.replace('\\', '/')
            assertNoForbiddenPatterns(relativePath, file.readText(), "network", forbiddenNetworkPatterns)
        }
    }

    @Test
    fun allCompanionPackageFilesContainZeroTelemetryOrCloudImports() {
        val root = companionSourceRoot()
        val kotlinFiles = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()

        assertTrue("Expected companion Kotlin sources under ${root.path}", kotlinFiles.isNotEmpty())
        val scannedPaths = mutableSetOf<String>()
        for (file in kotlinFiles) {
            val relativePath = file.relativeTo(root).path.replace('\\', '/')
            scannedPaths += relativePath
            val content = file.readText()
            assertNoForbiddenPatterns(relativePath, content, "telemetry", forbiddenTelemetryPatterns)
            assertNoForbiddenPatterns(relativePath, content, "cloud", forbiddenCloudPatterns)
        }

        assertTrue("Expected VikingLightingSchedule.kt in scan", "VikingLightingSchedule.kt" in scannedPaths)
        assertTrue("Expected MoodReactionPolicy.kt in scan", "MoodReactionPolicy.kt" in scannedPaths)
        assertTrue("Expected gaze/VikingMicroGestureEngine.kt in scan", "gaze/VikingMicroGestureEngine.kt" in scannedPaths)
        assertTrue("Expected guide/CompanionCaptionState.kt in scan", "guide/CompanionCaptionState.kt" in scannedPaths)
        assertTrue("Expected guide/GuideTargetRegistry.kt in scan", "guide/GuideTargetRegistry.kt" in scannedPaths)
        assertTrue("Expected guide/WalkthroughEngine.kt in scan", "guide/WalkthroughEngine.kt" in scannedPaths)
        assertTrue("Expected guide/CompanionCaptionBar.kt in scan", "guide/CompanionCaptionBar.kt" in scannedPaths)
        assertTrue("Expected guide/GuideOverlay.kt in scan", "guide/GuideOverlay.kt" in scannedPaths)
    }

    @Test
    fun phaseVePureKotlinGuideFilesContainNoAndroidLoggingOrPersistence() {
        assertPureOfflinePolicyFile("guide/CompanionCaptionState.kt")
        assertPureOfflinePolicyFile("guide/GuideTargetRegistry.kt")
        assertPureOfflinePolicyFile("guide/WalkthroughEngine.kt")
    }

    @Test
    fun moodReactionPolicyIsPureKotlinWithNoLoggingOrPersistence() {
        assertPureOfflinePolicyFile("MoodReactionPolicy.kt")
    }

    @Test
    fun vikingLightingScheduleIsPureKotlinWithNoLoggingOrPersistence() {
        assertPureOfflinePolicyFile("VikingLightingSchedule.kt")
    }

    @Test
    fun speechMouthModelIsPureKotlinWithNoLoggingOrPersistence() {
        assertPureOfflinePolicyFile("SpeechMouthModel.kt")
    }

    private fun assertPureOfflinePolicyFile(relativePath: String) {
        val file = File(companionSourceRoot(), relativePath)
        assertTrue("Expected $relativePath at ${file.path}", file.isFile)
        val content = file.readText()
        assertNoForbiddenPatterns(relativePath, content, "network", forbiddenNetworkPatterns)
        assertNoForbiddenPatterns(relativePath, content, "telemetry", forbiddenTelemetryPatterns)
        assertNoForbiddenPatterns(relativePath, content, "cloud", forbiddenCloudPatterns)

        val forbiddenPatterns = listOf(
            "import android.",
            "android.util.Log",
            "Log.d(",
            "Log.i(",
            "Log.w(",
            "Log.e(",
            "println(",
            "java.io.File",
            "SharedPreferences",
            "FileOutputStream",
            "openFileOutput",
        )
        for (pattern in forbiddenPatterns) {
            assertTrue(
                "Forbidden pattern '$pattern' found in $relativePath",
                !content.contains(pattern),
            )
        }
    }

    private fun assertNoForbiddenPatterns(
        relativePath: String,
        content: String,
        category: String,
        patterns: List<String>,
    ) {
        val importLines = content.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("import ") }
            .toList()

        for (pattern in patterns) {
            val offendingImport = importLines.firstOrNull { it.contains(pattern, ignoreCase = true) }
            assertTrue(
                "Forbidden $category import '$pattern' found in $relativePath: $offendingImport",
                offendingImport == null,
            )
            val hasCodeReference = content.contains(pattern, ignoreCase = true)
            assertTrue(
                "Forbidden $category reference '$pattern' found in $relativePath",
                !hasCodeReference,
            )
        }
    }
}
