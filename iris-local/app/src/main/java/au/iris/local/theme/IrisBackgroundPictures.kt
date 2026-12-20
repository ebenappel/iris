package au.iris.local.theme

/** The nine background pictures supplied by the user, in the assets/backgrounds folder. */
object IrisBackgroundPictures {
    const val FOLDER = "backgrounds"

    private val pixarPop = listOf(
        "01_pixar_pop_background.jpg",
        "02_pixar_pop_backgound.jpg",
        "03_pixar_pop_backgound.jpg",
    )

    private val littleViking = listOf(
        "01_viking_background.jpg",
        "02_viking_background.jpg",
        "03_viking_background.jpg",
    )

    private val fantasyCreatures = listOf(
        "01_fantasy_creatures_background.jpg",
        "02_fantasy_creatures_background.jpg",
        "03_fantasy_creatures_background.jpg",
    )

    fun filesFor(scenery: IrisSceneryType): List<String> = when (scenery) {
        IrisSceneryType.CANDY_PATH -> pixarPop
        IrisSceneryType.VIKING_FJORDS -> littleViking
        IrisSceneryType.ENCHANTED_GLADE -> fantasyCreatures
        else -> emptyList()
    }

    fun all(): List<String> = pixarPop + littleViking + fantasyCreatures
}
