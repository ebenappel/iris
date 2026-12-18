package au.iris.local.life

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.UUID

enum class TravelMode(val code: String, val label: String) {
    DRIVING("d", "Drive"),
    WALKING("w", "Walk"),
    TRANSIT("r", "Transit"),
}

data class SavedPlace(
    val id: String,
    val label: String,
    val addressOrQuery: String,
    val category: String,
    val preferredMode: TravelMode = TravelMode.DRIVING,
)

/**
 * Pure-Kotlin Google Maps navigation URI builder (`google.navigation:q=...&mode=...`).
 */
fun buildMapsNavigationUri(query: String, modeCode: String): String {
    val cleanQuery = query.trim()
    val encoded = URLEncoder.encode(cleanQuery, "UTF-8").replace("+", "%20")
    val safeMode = when (modeCode.trim().lowercase()) {
        "w" -> "w"
        "r" -> "r"
        else -> "d"
    }
    return "google.navigation:q=$encoded&mode=$safeMode"
}

/**
 * Pure-Kotlin Google Maps nearby search URI builder (`geo:0,0?q=...`).
 */
fun buildMapsNearbySearchUri(category: String): String {
    val cleanCategory = category.trim()
    val encoded = URLEncoder.encode(cleanCategory, "UTF-8").replace("+", "%20")
    return "geo:0,0?q=$encoded"
}

/**
 * Stores calm, offline-first saved places in `filesDir/iris_saved_places.json`.
 */
class SavedPlacesStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    fun loadAll(): List<SavedPlace> {
        if (!file.exists()) {
            val defaults = starterCanberraPlaces()
            saveAll(defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(file.readText())
            decodePlacesJson(arr)
        }.getOrElse { starterCanberraPlaces() }
    }

    fun addPlace(
        label: String,
        addressOrQuery: String,
        category: String = "Personal",
        preferredMode: TravelMode = TravelMode.DRIVING,
    ): List<SavedPlace> {
        val cleanLabel = label.trim()
        val cleanQuery = addressOrQuery.trim()
        if (cleanLabel.isEmpty() || cleanQuery.isEmpty()) return loadAll()
        val updated = loadAll() + SavedPlace(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            addressOrQuery = cleanQuery,
            category = category.trim().ifEmpty { "Personal" },
            preferredMode = preferredMode,
        )
        saveAll(updated)
        return updated
    }

    fun deletePlace(id: String): List<SavedPlace> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    fun importFromVault(places: List<SavedPlace>) {
        if (places.isNotEmpty()) {
            saveAll(places)
        }
    }

    private fun saveAll(places: List<SavedPlace>) {
        runCatching {
            file.writeText(encodePlacesJson(places).toString())
        }
    }

    companion object {
        private const val FILE_NAME = "iris_saved_places.json"

        val nearbyCategories: List<String> = listOf(
            "Pharmacy",
            "Petrol",
            "Groceries",
            "Cafe",
        )

        fun starterCanberraPlaces(): List<SavedPlace> = listOf(
            SavedPlace(
                id = "place_home",
                label = "Home",
                addressOrQuery = "Canberra ACT",
                category = "Home",
                preferredMode = TravelMode.DRIVING,
            ),
            SavedPlace(
                id = "place_medical",
                label = "Medical Centre",
                addressOrQuery = "Canberra Hospital, Garran ACT",
                category = "Medical",
                preferredMode = TravelMode.DRIVING,
            ),
            SavedPlace(
                id = "place_groceries",
                label = "Groceries",
                addressOrQuery = "Woolworths Canberra",
                category = "Groceries",
                preferredMode = TravelMode.DRIVING,
            ),
            SavedPlace(
                id = "place_family",
                label = "Family",
                addressOrQuery = "Belconnen ACT",
                category = "Family",
                preferredMode = TravelMode.DRIVING,
            ),
        )

        fun encodePlacesJson(places: List<SavedPlace>): JSONArray {
            val arr = JSONArray()
            for (place in places) {
                arr.put(
                    JSONObject().apply {
                        put("id", place.id)
                        put("label", place.label)
                        put("addressOrQuery", place.addressOrQuery)
                        put("category", place.category)
                        put("preferredMode", place.preferredMode.name)
                    }
                )
            }
            return arr
        }

        fun decodePlacesJson(arr: JSONArray): List<SavedPlace> {
            val out = mutableListOf<SavedPlace>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val label = obj.optString("label", "").trim()
                val query = obj.optString("addressOrQuery", "").trim()
                if (id.isEmpty() || label.isEmpty() || query.isEmpty()) continue
                val modeName = obj.optString("preferredMode", TravelMode.DRIVING.name)
                val mode = runCatching { TravelMode.valueOf(modeName) }.getOrDefault(TravelMode.DRIVING)
                out.add(
                    SavedPlace(
                        id = id,
                        label = label,
                        addressOrQuery = query,
                        category = obj.optString("category", "Personal").ifBlank { "Personal" },
                        preferredMode = mode,
                    )
                )
            }
            return out
        }
    }
}
