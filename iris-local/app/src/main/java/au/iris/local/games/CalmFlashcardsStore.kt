package au.iris.local.games

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Flashcard(
    val id: String,
    val front: String,
    val back: String,
    val boxLevel: Int = 1,
    val lastReviewedMs: Long = 0L,
)

data class FlashcardDeck(
    val id: String,
    val title: String,
    val cards: List<Flashcard>,
)

/**
 * Pure-Kotlin Leitner spaced-repetition update:
 * - On [gotIt] = true, increments `boxLevel` up to 5.
 * - On [gotIt] = false, resets `boxLevel` back to 1.
 */
fun recordCardReview(
    card: Flashcard,
    gotIt: Boolean,
    nowMs: Long = System.currentTimeMillis(),
): Flashcard {
    val nextBox = if (gotIt) {
        (card.boxLevel + 1).coerceIn(1, 5)
    } else {
        1
    }
    return card.copy(
        boxLevel = nextBox,
        lastReviewedMs = nowMs,
    )
}

/**
 * Pure-Kotlin Leitner card selector: prioritises lower `boxLevel` cards first,
 * breaking ties by oldest `lastReviewedMs` so unreviewed or missed cards surface gently.
 */
fun selectNextDueCards(cards: List<Flashcard>): List<Flashcard> {
    return cards.sortedWith(
        compareBy<Flashcard> { it.boxLevel.coerceIn(1, 5) }
            .thenBy { it.lastReviewedMs },
    )
}

/**
 * Persists calm, timer-free flashcard decks in `filesDir/iris_flashcards.json`.
 */
class CalmFlashcardsStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    fun loadDecks(): List<FlashcardDeck> {
        if (!file.exists()) {
            val defaults = starterDecks()
            saveDecks(defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(file.readText())
            val decoded = decodeDecksJson(arr)
            if (decoded.isEmpty()) starterDecks() else decoded
        }.getOrElse { starterDecks() }
    }

    fun addDeck(title: String): List<FlashcardDeck> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return loadDecks()
        val updated = loadDecks() + FlashcardDeck(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            cards = emptyList(),
        )
        saveDecks(updated)
        return updated
    }

    fun addCard(deckId: String, front: String, back: String): List<FlashcardDeck> {
        val cleanFront = front.trim()
        val cleanBack = back.trim()
        if (cleanFront.isEmpty() || cleanBack.isEmpty()) return loadDecks()
        val newCard = Flashcard(
            id = UUID.randomUUID().toString(),
            front = cleanFront,
            back = cleanBack,
            boxLevel = 1,
            lastReviewedMs = 0L,
        )
        val updated = loadDecks().map { deck ->
            if (deck.id == deckId) deck.copy(cards = deck.cards + newCard) else deck
        }
        saveDecks(updated)
        return updated
    }

    fun reviewCard(
        deckId: String,
        cardId: String,
        gotIt: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): List<FlashcardDeck> {
        val updated = loadDecks().map { deck ->
            if (deck.id != deckId) {
                deck
            } else {
                deck.copy(
                    cards = deck.cards.map { card ->
                        if (card.id == cardId) recordCardReview(card, gotIt, nowMs) else card
                    },
                )
            }
        }
        saveDecks(updated)
        return updated
    }

    fun importFromVault(decks: List<FlashcardDeck>) {
        if (decks.isNotEmpty()) {
            saveDecks(decks)
        }
    }

    private fun saveDecks(decks: List<FlashcardDeck>) {
        runCatching {
            file.writeText(encodeDecksJson(decks).toString())
        }
    }

    companion object {
        private const val FILE_NAME = "iris_flashcards.json"

        fun starterDecks(): List<FlashcardDeck> = listOf(
            FlashcardDeck(
                id = "deck_grounding",
                title = "Everyday Grounding & Calm Prompts",
                cards = listOf(
                    Flashcard(
                        id = "card_g1",
                        front = "What is the 4-7-8 calm breath?",
                        back = "Breathe in gently for 4 seconds, hold softly for 7 seconds, and breathe out slowly for 8 seconds.",
                        boxLevel = 1,
                    ),
                    Flashcard(
                        id = "card_g2",
                        front = "5-4-3-2-1 Grounding Check",
                        back = "Notice 5 things you can see, 4 you can touch, 3 you can hear, 2 you can smell, and 1 you can taste.",
                        boxLevel = 1,
                    ),
                    Flashcard(
                        id = "card_g3",
                        front = "Overwhelmed by a big task?",
                        back = "Pick just one tiny 2-minute step. You do not have to finish everything today.",
                        boxLevel = 1,
                    ),
                ),
            ),
            FlashcardDeck(
                id = "deck_au_shortcuts",
                title = "Quick Australian & Tech Shortcuts",
                cards = listOf(
                    Flashcard(
                        id = "card_au1",
                        front = "Australian emergency number",
                        back = "000 (Triple Zero) for Police, Fire, or Ambulance. 112 also works on mobile phones.",
                        boxLevel = 1,
                    ),
                    Flashcard(
                        id = "card_au2",
                        front = "24/7 free crisis & mental health support in Australia",
                        back = "Lifeline: 13 11 14 • Beyond Blue: 1300 22 4636 • Healthdirect: 1800 022 222.",
                        boxLevel = 1,
                    ),
                ),
            ),
        )

        fun encodeDecksJson(decks: List<FlashcardDeck>): JSONArray {
            val arr = JSONArray()
            for (deck in decks) {
                val cardsArr = JSONArray()
                for (card in deck.cards) {
                    cardsArr.put(
                        JSONObject().apply {
                            put("id", card.id)
                            put("front", card.front)
                            put("back", card.back)
                            put("boxLevel", card.boxLevel.coerceIn(1, 5))
                            put("lastReviewedMs", card.lastReviewedMs)
                        }
                    )
                }
                arr.put(
                    JSONObject().apply {
                        put("id", deck.id)
                        put("title", deck.title)
                        put("cards", cardsArr)
                    }
                )
            }
            return arr
        }

        fun decodeDecksJson(arr: JSONArray): List<FlashcardDeck> {
            val out = mutableListOf<FlashcardDeck>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                if (id.isEmpty() || title.isEmpty()) continue
                val cardsArr = obj.optJSONArray("cards") ?: JSONArray()
                val cards = mutableListOf<Flashcard>()
                for (j in 0 until cardsArr.length()) {
                    val cObj = cardsArr.optJSONObject(j) ?: continue
                    val cId = cObj.optString("id", "").trim()
                    val front = cObj.optString("front", "").trim()
                    val back = cObj.optString("back", "").trim()
                    if (cId.isEmpty() || front.isEmpty() || back.isEmpty()) continue
                    cards.add(
                        Flashcard(
                            id = cId,
                            front = front,
                            back = back,
                            boxLevel = cObj.optInt("boxLevel", 1).coerceIn(1, 5),
                            lastReviewedMs = cObj.optLong("lastReviewedMs", 0L),
                        )
                    )
                }
                out.add(FlashcardDeck(id = id, title = title, cards = cards))
            }
            return out
        }
    }
}
