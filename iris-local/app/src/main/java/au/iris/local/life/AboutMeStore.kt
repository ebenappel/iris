package au.iris.local.life

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class AboutMeProfile(
    val preferredName: String = "",
    val dietaryNotes: String = "",
    val dailyRoutines: String = "",
    val communicationStyle: String = "Calm, clear, Australian English",
)

data class PersonNote(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val relationship: String = "",
    val birthday: String = "",
    val notes: String = "",
)

data class AboutMeData(
    val profile: AboutMeProfile = AboutMeProfile(),
    val people: List<PersonNote> = emptyList(),
)

/**
 * Persists personal preferences ("About Me") and trusted people notes in
 * context.filesDir/iris_about_me.json, with pure-Kotlin JSON helpers for .irisvault backup/restore.
 */
class AboutMeStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    fun load(): AboutMeData {
        if (!file.exists()) return AboutMeData()
        return runCatching {
            decodeAboutMeData(file.readText(Charsets.UTF_8))
        }.getOrDefault(AboutMeData())
    }

    fun save(data: AboutMeData) {
        file.writeText(encodeAboutMeData(data), Charsets.UTF_8)
    }

    fun updateProfile(profile: AboutMeProfile): AboutMeData {
        val current = load()
        val updated = current.copy(profile = profile)
        save(updated)
        return updated
    }

    fun addOrUpdatePerson(person: PersonNote): AboutMeData {
        val cleanName = person.name.trim()
        if (cleanName.isEmpty()) return load()
        val current = load()
        val filtered = current.people.filterNot { it.id == person.id }
        val updated = current.copy(people = filtered + person.copy(name = cleanName))
        save(updated)
        return updated
    }

    fun removePerson(personId: String): AboutMeData {
        val current = load()
        val updated = current.copy(people = current.people.filterNot { it.id == personId })
        save(updated)
        return updated
    }

    fun importFromVault(imported: AboutMeData) {
        val current = load()
        val mergedProfile = AboutMeProfile(
            preferredName = imported.profile.preferredName.ifBlank { current.profile.preferredName },
            dietaryNotes = imported.profile.dietaryNotes.ifBlank { current.profile.dietaryNotes },
            dailyRoutines = imported.profile.dailyRoutines.ifBlank { current.profile.dailyRoutines },
            communicationStyle = imported.profile.communicationStyle.ifBlank { current.profile.communicationStyle },
        )
        val existingIds = current.people.map { it.id }.toSet()
        val mergedPeople = current.people + imported.people.filter { it.id !in existingIds }
        save(AboutMeData(profile = mergedProfile, people = mergedPeople))
    }

    companion object {
        private const val FILE_NAME = "iris_about_me.json"

        fun encodeAboutMeData(data: AboutMeData): String {
            return encodeAboutMeJson(data).toString()
        }

        fun encodeAboutMeJson(data: AboutMeData): JSONObject {
            val profileObj = JSONObject().apply {
                put("preferredName", data.profile.preferredName)
                put("dietaryNotes", data.profile.dietaryNotes)
                put("dailyRoutines", data.profile.dailyRoutines)
                put("communicationStyle", data.profile.communicationStyle)
            }
            val peopleArr = JSONArray()
            for (person in data.people) {
                peopleArr.put(
                    JSONObject().apply {
                        put("id", person.id)
                        put("name", person.name)
                        put("relationship", person.relationship)
                        put("birthday", person.birthday)
                        put("notes", person.notes)
                    }
                )
            }
            return JSONObject().apply {
                put("profile", profileObj)
                put("people", peopleArr)
            }
        }

        fun decodeAboutMeData(json: String): AboutMeData {
            val root = JSONObject(json)
            return decodeAboutMeJson(root)
        }

        fun decodeAboutMeJson(root: JSONObject): AboutMeData {
            val profileObj = root.optJSONObject("profile")
            val profile = if (profileObj != null) {
                AboutMeProfile(
                    preferredName = profileObj.optString("preferredName", ""),
                    dietaryNotes = profileObj.optString("dietaryNotes", ""),
                    dailyRoutines = profileObj.optString("dailyRoutines", ""),
                    communicationStyle = profileObj.optString(
                        "communicationStyle",
                        "Calm, clear, Australian English",
                    ),
                )
            } else {
                AboutMeProfile()
            }

            val peopleArr = root.optJSONArray("people") ?: JSONArray()
            val people = ArrayList<PersonNote>(peopleArr.length())
            for (i in 0 until peopleArr.length()) {
                val obj = peopleArr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                people.add(
                    PersonNote(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = name,
                        relationship = obj.optString("relationship", ""),
                        birthday = obj.optString("birthday", ""),
                        notes = obj.optString("notes", ""),
                    )
                )
            }
            return AboutMeData(profile = profile, people = people)
        }
    }
}
