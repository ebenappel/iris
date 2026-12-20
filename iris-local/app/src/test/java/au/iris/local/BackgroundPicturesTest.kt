package au.iris.local

import au.iris.local.theme.IrisBackgroundPictures
import au.iris.local.theme.IrisSceneryType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPicturesTest {

    private fun assetsDir(): File? = listOf(
        "src/main/assets",
        "app/src/main/assets",
        "iris-local/app/src/main/assets",
    ).map { File(it, IrisBackgroundPictures.FOLDER) }.firstOrNull { it.isDirectory }

    @Test
    fun everyFullSkinHasThreePictures() {
        assertEquals(3, IrisBackgroundPictures.filesFor(IrisSceneryType.CANDY_PATH).size)
        assertEquals(3, IrisBackgroundPictures.filesFor(IrisSceneryType.VIKING_FJORDS).size)
        assertEquals(3, IrisBackgroundPictures.filesFor(IrisSceneryType.ENCHANTED_GLADE).size)
        assertEquals(0, IrisBackgroundPictures.filesFor(IrisSceneryType.NONE).size)
    }

    @Test
    fun allNinePictureFilesExistInAssets() {
        val dir = assetsDir()
        assertTrue("assets/backgrounds folder not found", dir != null)
        val missing = IrisBackgroundPictures.all().filter { !File(dir, it).isFile }
        assertTrue("Missing background pictures: $missing", missing.isEmpty())
    }
}
