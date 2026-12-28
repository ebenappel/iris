package au.iris.local.companion

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Asset contract test for the bundled Viking-R1-M4.glb (slowed palm-up alternating talk gestures + VE04c morphs).
 * Parses the GLB JSON chunk directly on the JVM and verifies exact file size,
 * morph target names, and animation clip names.
 */
class VikingCompanionAssetContractTest {

    private fun bundledVikingGlb(): File = listOf(
        "src/main/assets/viking_companion.glb",
        "app/src/main/assets/viking_companion.glb",
        "iris-local/app/src/main/assets/viking_companion.glb",
    ).map(::File).firstOrNull { it.isFile }
        ?: error("Could not locate viking_companion.glb from ${File(".").absolutePath}")

    private fun parseGlbJsonChunk(file: File): JSONObject {
        val bytes = file.readBytes()
        assertTrue("GLB file too small: ${bytes.size}", bytes.size >= 20)
        val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
        val magic = header.int
        val version = header.int
        val declaredLength = header.int
        val chunkLength = header.int
        val chunkType = header.int

        assertEquals("GLB magic must be 'glTF'", GLB_MAGIC, magic)
        assertEquals("GLB version must be 2", 2, version)
        assertEquals("GLB header length must match file size", bytes.size, declaredLength)
        assertEquals("First GLB chunk must be JSON", GLB_CHUNK_TYPE_JSON, chunkType)
        assertTrue("Invalid JSON chunk length $chunkLength", chunkLength > 0 && 20 + chunkLength <= bytes.size)

        val jsonText = String(bytes, 20, chunkLength, StandardCharsets.UTF_8)
        return JSONObject(jsonText)
    }

    @Test
    fun bundledVikingGlbMatchesExactSizeMorphsAndClips() {
        val glb = bundledVikingGlb()
        assertEquals(EXPECTED_FILE_SIZE_BYTES, glb.length())

        val json = parseGlbJsonChunk(glb)

        val meshes = json.getJSONArray("meshes")
        val foundMorphLists = mutableListOf<List<String>>()
        for (i in 0 until meshes.length()) {
            val targetNames = meshes.getJSONObject(i)
                .optJSONObject("extras")
                ?.optJSONArray("targetNames")
            if (targetNames != null) {
                val names = (0 until targetNames.length()).map { idx -> targetNames.getString(idx) }
                foundMorphLists.add(names)
            }
        }
        assertEquals("Expected exactly one morph-bearing mesh", 1, foundMorphLists.size)
        assertEquals(EXPECTED_MORPH_NAMES, foundMorphLists.single())

        val animations = json.getJSONArray("animations")
        val clipNames = (0 until animations.length()).map { i ->
            animations.getJSONObject(i).getString("name")
        }
        assertEquals("Expected 9 animation clips", EXPECTED_CLIP_NAMES.size, clipNames.size)
        assertEquals(EXPECTED_CLIP_NAMES, clipNames.toSet())
    }

    companion object {
        private const val GLB_MAGIC = 0x46546C67 // "glTF"
        private const val GLB_CHUNK_TYPE_JSON = 0x4E4F534A // "JSON"
        private const val EXPECTED_FILE_SIZE_BYTES = 13_357_024L

        private val EXPECTED_MORPH_NAMES = listOf(
            "jawOpen",
            "mouthSmile",
            "eyeBlinkLeft",
            "eyeBlinkRight",
            "browUp",
            "mouthClose",
            "mouthRound",
            "mouthWide",
        )

        private val EXPECTED_CLIP_NAMES = setOf(
            "celebrate",
            "idle",
            "listen",
            "present_left",
            "present_right",
            "sleep",
            "talk",
            "think",
            "wave",
        )
    }
}
