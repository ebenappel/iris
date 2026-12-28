package au.iris.local.companion

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline privacy verification gate for Phase V-B (VB07).
 *
 * Guarantees that the Viking 3D companion renderer, procedural micro-gesture engine,
 * speech lip-sync tracker, and all companion package sources contain zero network
 * imports or HTTP client references, ensuring strictly offline local operation.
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
        )

        for ((relativePath, expectedDeclaration) in requiredTargets) {
            val file = File(root, relativePath)
            assertTrue("Expected companion source file at ${file.path}", file.isFile)
            val content = file.readText()
            assertTrue(
                "Expected '$expectedDeclaration' in $relativePath",
                content.contains(expectedDeclaration),
            )
            assertNoNetworkImports(relativePath, content)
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
            assertNoNetworkImports(relativePath, file.readText())
        }
    }

    @Test
    fun moodReactionPolicyIsPureKotlinWithNoLoggingOrPersistence() {
        val file = File(companionSourceRoot(), "MoodReactionPolicy.kt")
        assertTrue("Expected MoodReactionPolicy.kt at ${file.path}", file.isFile)
        val content = file.readText()
        assertNoNetworkImports("MoodReactionPolicy.kt", content)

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
                "Forbidden pattern '$pattern' found in MoodReactionPolicy.kt",
                !content.contains(pattern),
            )
        }
    }

    private fun assertNoNetworkImports(relativePath: String, content: String) {
        val importLines = content.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("import ") }
            .toList()

        for (pattern in forbiddenNetworkPatterns) {
            val offendingImport = importLines.firstOrNull { it.contains(pattern, ignoreCase = true) }
            assertTrue(
                "Forbidden network import '$pattern' found in $relativePath: $offendingImport",
                offendingImport == null,
            )
            val hasCodeReference = content.contains(pattern, ignoreCase = true)
            assertTrue(
                "Forbidden network reference '$pattern' found in $relativePath",
                !hasCodeReference,
            )
        }
    }
}
