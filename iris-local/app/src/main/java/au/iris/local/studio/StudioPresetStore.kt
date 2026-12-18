package au.iris.local.studio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StudioSavedPreset(
    val id: String,
    val name: String,
    val filterPreset: StudioFilterPreset,
    val strength: StyleStrength,
)

object StudioPresetStore {
    private const val PRESETS_FILE = "iris_studio_presets.json"

    fun encodePresets(presets: List<StudioSavedPreset>): String {
        val arr = JSONArray()
        for (item in presets) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("filterPreset", item.filterPreset.name)
                    put("strength", item.strength.name)
                },
            )
        }
        return arr.toString(2)
    }

    fun decodePresets(rawJson: String): List<StudioSavedPreset> {
        val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<StudioSavedPreset>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            val filter = runCatching {
                StudioFilterPreset.valueOf(obj.optString("filterPreset"))
            }.getOrNull()
            val strength = runCatching {
                StyleStrength.valueOf(obj.optString("strength"))
            }.getOrDefault(StyleStrength.MEDIUM)
            if (id.isNotEmpty() && name.isNotEmpty() && filter != null) {
                list.add(
                    StudioSavedPreset(
                        id = id,
                        name = name,
                        filterPreset = filter,
                        strength = strength,
                    ),
                )
            }
        }
        return list
    }

    fun loadPresets(context: Context): List<StudioSavedPreset> {
        val file = File(context.applicationContext.filesDir, PRESETS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching { decodePresets(file.readText()) }.getOrDefault(emptyList())
    }

    fun savePresets(context: Context, presets: List<StudioSavedPreset>) {
        runCatching {
            val file = File(context.applicationContext.filesDir, PRESETS_FILE)
            file.writeText(encodePresets(presets))
        }
    }
}
