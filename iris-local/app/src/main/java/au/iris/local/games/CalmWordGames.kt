package au.iris.local.games

import kotlin.random.Random

enum class LetterMatch {
    EXACT,
    PRESENT,
    ABSENT,
}

data class WordPuzzleEntry(
    val word: String,
    val hint: String,
)

object CalmWordGames {
    val fiveLetterWords: List<String> = listOf(
        "KOALA",
        "CREEK",
        "CLOUD",
        "QUIET",
        "PEACE",
        "LIGHT",
        "RIVER",
        "BLOOM",
        "GULLY",
        "FERNS",
        "BIRDS",
        "WARMS",
    )

    val unscrambleBank: List<WordPuzzleEntry> = listOf(
        WordPuzzleEntry("KOALA", "Sleepy Australian tree marsupial"),
        WordPuzzleEntry("WATTLE", "Golden Australian native blossom"),
        WordPuzzleEntry("CREEK", "Gentle small stream"),
        WordPuzzleEntry("CLOUD", "Soft shape drifting in the sky"),
        WordPuzzleEntry("QUIET", "Calm and peaceful"),
        WordPuzzleEntry("PEACE", "Stillness and ease"),
        WordPuzzleEntry("LIGHT", "Warm morning glow"),
        WordPuzzleEntry("RIVER", "Flowing water"),
        WordPuzzleEntry("BLOOM", "Open flower"),
        WordPuzzleEntry("GUMTREE", "Iconic Australian eucalyptus"),
        WordPuzzleEntry("CANBERRA", "Australia's bush capital"),
    )

    fun pickFiveLetterWord(seed: Int): String {
        val index = ((seed % fiveLetterWords.size) + fiveLetterWords.size) % fiveLetterWords.size
        return fiveLetterWords[index]
    }

    fun pickUnscrambleEntry(seed: Int): WordPuzzleEntry {
        val index = ((seed % unscrambleBank.size) + unscrambleBank.size) % unscrambleBank.size
        return unscrambleBank[index]
    }

    fun evaluateWordGuess(target: String, guess: String): List<LetterMatch> {
        val cleanTarget = target.trim().uppercase()
        val cleanGuess = guess.trim().uppercase()
        if (cleanGuess.isEmpty()) return emptyList()

        val result = MutableList(cleanGuess.length) { LetterMatch.ABSENT }
        val remainingCounts = HashMap<Char, Int>()

        val minLen = minOf(cleanTarget.length, cleanGuess.length)
        for (i in 0 until cleanTarget.length) {
            val tChar = cleanTarget[i]
            if (i < minLen && cleanGuess[i] == tChar) {
                result[i] = LetterMatch.EXACT
            } else {
                remainingCounts[tChar] = (remainingCounts[tChar] ?: 0) + 1
            }
        }

        for (i in 0 until cleanGuess.length) {
            if (result[i] == LetterMatch.EXACT) continue
            val gChar = cleanGuess[i]
            val avail = remainingCounts[gChar] ?: 0
            if (avail > 0) {
                result[i] = LetterMatch.PRESENT
                remainingCounts[gChar] = avail - 1
            }
        }
        return result
    }

    fun scrambleWord(word: String, seed: Int): String {
        val clean = word.trim().uppercase()
        if (clean.length <= 1 || clean.toSet().size <= 1) return clean

        val rng = Random(seed)
        val chars = clean.toMutableList()
        repeat(5) {
            for (i in chars.lastIndex downTo 1) {
                val j = rng.nextInt(i + 1)
                val tmp = chars[i]
                chars[i] = chars[j]
                chars[j] = tmp
            }
            val candidate = chars.joinToString("")
            if (candidate != clean) return candidate
        }
        return chars.reversed().joinToString("")
    }
}
