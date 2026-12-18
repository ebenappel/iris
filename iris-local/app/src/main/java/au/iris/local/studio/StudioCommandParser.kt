package au.iris.local.studio

import java.util.Locale

sealed class StudioVoiceCommand {
    data object AutoEnhance : StudioVoiceCommand()
    data class ApplyPreset(
        val preset: StudioFilterPreset,
        val strength: StyleStrength = StyleStrength.MEDIUM,
    ) : StudioVoiceCommand()
    data object BlurBackground : StudioVoiceCommand()
    data object RemoveBackground : StudioVoiceCommand()
    data object Undo : StudioVoiceCommand()
    data object Redo : StudioVoiceCommand()
    data object ResetToOriginal : StudioVoiceCommand()
    data class SavePhoto(val stripLocationData: Boolean = true) : StudioVoiceCommand()
}

object StudioCommandParser {
    fun parse(input: String): StudioVoiceCommand? {
        val normalized = input
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return null

        val strength = extractStrength(normalized)

        return when {
            normalized == "undo" || normalized.contains("undo ") || normalized == "go back" ->
                StudioVoiceCommand.Undo

            normalized == "redo" || normalized.contains("redo ") ->
                StudioVoiceCommand.Redo

            normalized.contains("back to original") ||
                normalized == "reset" ||
                normalized.contains("reset photo") ||
                normalized.contains("revert") ->
                StudioVoiceCommand.ResetToOriginal

            normalized.contains("without location") ||
                normalized.contains("no location") ||
                normalized.contains("strip location") ||
                normalized.contains("remove location") ->
                StudioVoiceCommand.SavePhoto(stripLocationData = true)

            normalized.contains("save with location") ||
                normalized.contains("keep location") ->
                StudioVoiceCommand.SavePhoto(stripLocationData = false)

            normalized == "save" ||
                normalized.contains("save photo") ||
                normalized.contains("save image") ||
                normalized.contains("save to studio") ||
                normalized.contains("save to gallery") ->
                StudioVoiceCommand.SavePhoto(stripLocationData = true)

            normalized.contains("blur background") ||
                normalized.contains("blur the background") ||
                normalized.contains("soften background") ||
                normalized.contains("portrait blur") ->
                StudioVoiceCommand.BlurBackground

            normalized.contains("remove background") ||
                normalized.contains("remove the background") ||
                normalized.contains("cut out") ||
                normalized.contains("cutout") ||
                normalized.contains("isolate subject") ->
                StudioVoiceCommand.RemoveBackground

            normalized.contains("auto enhance") ||
                normalized.contains("auto-enhance") ||
                normalized.contains("fix this photo") ||
                normalized.contains("fix photo") ||
                normalized.contains("brighten") ||
                normalized == "enhance" ->
                StudioVoiceCommand.AutoEnhance

            normalized.contains("warm film") || normalized.contains("35mm") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.WARM_FILM_35MM, strength)

            normalized.contains("polaroid") || normalized.contains("instant film") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.POLAROID, strength)

            normalized.contains("noir") ||
                normalized.contains("black and white") ||
                normalized.contains("b&w") ||
                normalized.contains("monochrome") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.NOIR_BW, strength)

            normalized.contains("sepia") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.SEPIA, strength)

            normalized.contains("crisp") || normalized.contains("hdr") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.CRISP_HDR, strength)

            normalized.contains("gentle natural") || normalized.contains("natural") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.GENTLE_NATURAL, strength)

            else -> null
        }
    }

    private fun extractStrength(normalized: String): StyleStrength = when {
        normalized.contains("a little") ||
            normalized.contains("slightly") ||
            normalized.contains("subtle") ||
            normalized.contains("light") -> StyleStrength.A_LITTLE

        normalized.contains("a lot") ||
            normalized.contains("strong") ||
            normalized.contains("heavy") ||
            normalized.contains("full") -> StyleStrength.A_LOT

        else -> StyleStrength.MEDIUM
    }
}
