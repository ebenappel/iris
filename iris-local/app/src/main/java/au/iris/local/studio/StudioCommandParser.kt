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
    data class MagicEraser(
        val region: NormalizedRect,
        val regionLabel: String,
    ) : StudioVoiceCommand()
    data object DescribePhoto : StudioVoiceCommand()
    data object SuggestEdit : StudioVoiceCommand()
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

            normalized.contains("watercolour") || normalized.contains("watercolor") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.WATERCOLOUR, strength)

            normalized.contains("pencil sketch") || normalized.contains("sketch") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.PENCIL_SKETCH, strength)

            normalized.contains("ink line") || normalized.contains("line art") || normalized.contains("ink drawing") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.INK_LINE_ART, strength)

            normalized.contains("oil paint") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.OIL_PAINT, strength)

            normalized.contains("cartoon") ->
                StudioVoiceCommand.ApplyPreset(StudioFilterPreset.CARTOONIFY, strength)

            normalized.contains("describe this photo") ||
                normalized.contains("describe photo") ||
                normalized.contains("describe aloud") ||
                normalized == "describe" ->
                StudioVoiceCommand.DescribePhoto

            normalized.contains("suggest an edit") ||
                normalized.contains("suggest edit") ||
                normalized.contains("smart suggestion") ||
                normalized.contains("what should i edit") ->
                StudioVoiceCommand.SuggestEdit

            isMagicEraserPhrase(normalized) -> {
                val (region, label) = extractEraserRegion(normalized)
                StudioVoiceCommand.MagicEraser(region = region, regionLabel = label)
            }

            else -> null
        }
    }

    private fun isMagicEraserPhrase(normalized: String): Boolean {
        if (normalized.contains("magic eraser")) return true
        val hasAction = normalized.contains("remove") ||
            normalized.contains("erase") ||
            normalized.contains("clean up") ||
            normalized.contains("tidy up") ||
            (normalized.contains("take ") && normalized.contains(" out"))
        return hasAction
    }

    private fun extractEraserRegion(normalized: String): Pair<NormalizedRect, String> = when {
        normalized.contains("top left") || normalized.contains("top-left") ->
            NormalizedRect(0.04f, 0.04f, 0.40f, 0.40f) to "top-left corner"

        normalized.contains("top right") || normalized.contains("top-right") ->
            NormalizedRect(0.60f, 0.04f, 0.96f, 0.40f) to "top-right corner"

        normalized.contains("bottom left") || normalized.contains("bottom-left") ->
            NormalizedRect(0.04f, 0.60f, 0.40f, 0.96f) to "bottom-left corner"

        normalized.contains("bottom right") || normalized.contains("bottom-right") ->
            NormalizedRect(0.60f, 0.60f, 0.96f, 0.96f) to "bottom-right corner"

        normalized.contains("top corner") ->
            NormalizedRect(0.60f, 0.04f, 0.96f, 0.40f) to "top corner"

        normalized.contains("bottom corner") ->
            NormalizedRect(0.60f, 0.60f, 0.96f, 0.96f) to "bottom corner"

        normalized.contains("left") ->
            NormalizedRect(0.05f, 0.20f, 0.42f, 0.85f) to "left side"

        normalized.contains("right") ->
            NormalizedRect(0.58f, 0.20f, 0.95f, 0.85f) to "right side"

        normalized.contains("top") ->
            NormalizedRect(0.25f, 0.04f, 0.75f, 0.38f) to "top area"

        normalized.contains("bottom") ->
            NormalizedRect(0.25f, 0.62f, 0.75f, 0.96f) to "bottom area"

        normalized.contains("centre") || normalized.contains("center") || normalized.contains("middle") ->
            NormalizedRect(0.30f, 0.30f, 0.70f, 0.70f) to "centre"

        else ->
            NormalizedRect(0.32f, 0.32f, 0.68f, 0.68f) to "centre"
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
