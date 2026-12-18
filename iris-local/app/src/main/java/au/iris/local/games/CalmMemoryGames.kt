package au.iris.local.games

import kotlin.random.Random

data class MemoryCardTheme(
    val id: String,
    val label: String,
    val emoji: String,
)

data class MemoryCard(
    val index: Int,
    val pairId: String,
    val label: String,
    val emoji: String,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false,
)

enum class SequenceTile(
    val label: String,
    val colorHex: Long,
) {
    SAGE("Sage", 0xFF84A98C),
    OCHRE("Ochre", 0xFFD4A373),
    SLATE("Slate", 0xFF6B8E9B),
    EUCALYPTUS("Eucalyptus", 0xFF52796F),
}

data class SequenceCheckResult(
    val isComplete: Boolean,
    val isCorrectSoFar: Boolean,
    val matchedLength: Int,
    val message: String,
)

object CalmMemoryGames {
    val natureThemes: List<MemoryCardTheme> = listOf(
        MemoryCardTheme("koala", "Koala", "🐨"),
        MemoryCardTheme("wattle", "Wattle", "🌼"),
        MemoryCardTheme("leaf", "Leaf", "🌿"),
        MemoryCardTheme("cuppa", "Cuppa", "☕"),
        MemoryCardTheme("cloud", "Cloud", "☁️"),
        MemoryCardTheme("wave", "Wave", "🌊"),
        MemoryCardTheme("star", "Star", "⭐"),
        MemoryCardTheme("book", "Book", "📖"),
    )

    fun createMemoryDeck(pairCount: Int, seed: Int): List<MemoryCard> {
        val safePairs = pairCount.coerceIn(2, natureThemes.size)
        val chosen = natureThemes.take(safePairs)
        val doubled = (chosen + chosen).toMutableList()
        val rng = Random(seed)
        for (i in doubled.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = doubled[i]
            doubled[i] = doubled[j]
            doubled[j] = tmp
        }
        return doubled.mapIndexed { idx, theme ->
            MemoryCard(
                index = idx,
                pairId = theme.id,
                label = theme.label,
                emoji = theme.emoji,
            )
        }
    }

    fun flipCard(deck: List<MemoryCard>, cardIndex: Int): List<MemoryCard> {
        if (cardIndex !in deck.indices) return deck
        val target = deck[cardIndex]
        if (target.isMatched || target.isFaceUp) return deck

        val openUnmatched = deck.filter { it.isFaceUp && !it.isMatched }
        return when (openUnmatched.size) {
            0 -> deck.map { if (it.index == cardIndex) it.copy(isFaceUp = true) else it }
            1 -> {
                val first = openUnmatched.first()
                val matched = first.pairId == target.pairId
                deck.map { card ->
                    when (card.index) {
                        cardIndex -> card.copy(isFaceUp = true, isMatched = matched)
                        first.index -> if (matched) card.copy(isMatched = true) else card
                        else -> card
                    }
                }
            }
            else -> deck.map { card ->
                when {
                    card.index == cardIndex -> card.copy(isFaceUp = true)
                    card.isFaceUp && !card.isMatched -> card.copy(isFaceUp = false)
                    else -> card
                }
            }
        }
    }

    fun isBoardSolved(deck: List<MemoryCard>): Boolean {
        return deck.isNotEmpty() && deck.all { it.isMatched }
    }

    fun generateNextSequence(current: List<SequenceTile>, seed: Int): List<SequenceTile> {
        val tiles = SequenceTile.entries
        val rng = Random(seed + current.size * 31)
        val nextTile = tiles[rng.nextInt(tiles.size)]
        return current + nextTile
    }

    fun checkSequenceInput(
        target: List<SequenceTile>,
        input: List<SequenceTile>,
    ): SequenceCheckResult {
        if (target.isEmpty()) {
            return SequenceCheckResult(
                isComplete = false,
                isCorrectSoFar = true,
                matchedLength = 0,
                message = "Tap Replay Sequence to begin.",
            )
        }
        val checkLen = minOf(target.size, input.size)
        for (i in 0 until checkLen) {
            if (target[i] != input[i]) {
                return SequenceCheckResult(
                    isComplete = false,
                    isCorrectSoFar = false,
                    matchedLength = i,
                    message = "Almost — tap Replay Sequence whenever you'd like to try again.",
                )
            }
        }
        val complete = input.size == target.size
        val message = if (complete) {
            "Gentle match! ${target.size} steps recalled."
        } else {
            "${input.size} of ${target.size} steps — take your time."
        }
        return SequenceCheckResult(
            isComplete = complete,
            isCorrectSoFar = true,
            matchedLength = input.size,
            message = message,
        )
    }

    fun generateNumberSpan(length: Int, seed: Int): String {
        val safeLen = length.coerceIn(3, 10)
        val rng = Random(seed + safeLen * 17)
        return buildString(safeLen) {
            repeat(safeLen) {
                append(rng.nextInt(0, 10))
            }
        }
    }

    fun checkNumberSpan(target: String, attempt: String): Boolean {
        val cleanTarget = target.trim()
        val cleanAttempt = attempt.trim()
        return cleanTarget.isNotEmpty() && cleanTarget == cleanAttempt
    }
}
