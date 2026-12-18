package au.iris.local.life

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

enum class ShoppingAisle(val label: String) {
    PRODUCE("Fresh produce"),
    DAIRY_FRIDGE("Dairy & fridge"),
    MEAT_DELI("Meat & deli"),
    PANTRY("Pantry"),
    BAKERY("Bakery"),
    HOUSEHOLD("Household"),
    OTHER("Other"),
}

data class ShoppingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: String = "",
    val aisle: ShoppingAisle = classifyAisle(name),
    val checked: Boolean = false,
)

data class MealPlanEntry(
    val id: String = UUID.randomUUID().toString(),
    val dayOfWeek: String,
    val mealTitle: String,
    val applianceTag: String,
    val ingredients: List<String>,
    val gutFriendlyNote: String,
)

/**
 * Pure-Kotlin aisle classifier for Australian supermarket items.
 */
fun classifyAisle(itemName: String): ShoppingAisle {
    val lower = itemName.trim().lowercase(Locale.ROOT)
    if (lower.isBlank()) return ShoppingAisle.OTHER

    val produceKeywords = listOf(
        "apple", "banana", "carrot", "potato", "onion", "tomato", "spinach", "lettuce",
        "broccoli", "zucchini", "pumpkin", "celery", "garlic", "ginger", "lemon",
        "avocado", "capsicum", "cucumber", "mushroom", "herb", "parsley", "coriander",
        "berry", "blueberr", "strawberr", "orange", "mandarin", "pear", "grape",
        "sweet potato", "bok choy", "kale", "spring onion", "chilli", "kiwi",
    )
    if (produceKeywords.any { lower.contains(it) }) return ShoppingAisle.PRODUCE

    val dairyKeywords = listOf(
        "milk", "yoghurt", "yogurt", "cheese", "butter", "cream", "egg", "kefir",
        "tofu", "hummus", "dip", "margarine", "sour cream", "ricotta", "feta", "cheddar",
        "lactose free", "oat milk", "almond milk", "soy milk",
    )
    if (dairyKeywords.any { lower.contains(it) }) return ShoppingAisle.DAIRY_FRIDGE

    val meatKeywords = listOf(
        "chicken", "beef", "lamb", "pork", "mince", "salmon", "fish", "tuna",
        "prawn", "turkey", "sausage", "bacon", "ham", "steak", "fillet", "drumstick",
        "thigh", "breast", "deli",
    )
    if (meatKeywords.any { lower.contains(it) }) return ShoppingAisle.MEAT_DELI

    val bakeryKeywords = listOf(
        "bread", "sourdough", "roll", "wrap", "pita", "bagel", "muffin", "croissant",
        "loaf", "crumpet", "tortilla", "naan",
    )
    if (bakeryKeywords.any { lower.contains(it) }) return ShoppingAisle.BAKERY

    val householdKeywords = listOf(
        "toilet paper", "tissue", "paper towel", "detergent", "dishwashing", "soap",
        "shampoo", "toothpaste", "sponge", "foil", "cling wrap", "bin liner", "garbage bag",
        "laundry", "bleach", "cleaner", "disinfectant", "deodorant",
    )
    if (householdKeywords.any { lower.contains(it) }) return ShoppingAisle.HOUSEHOLD

    val pantryKeywords = listOf(
        "rice", "pasta", "oat", "flour", "sugar", "salt", "pepper", "oil", "olive oil",
        "vinegar", "sauce", "stock", "broth", "lentil", "chickpea", "bean", "tin",
        "can ", "cereal", "tea", "coffee", "honey", "jam", "peanut butter", "nut",
        "seed", "chia", "spice", "cumin", "turmeric", "cinnamon", "noodle", "quinoa",
        "polenta", "cornflour", "soy sauce", "tamari", "coconut milk", "miso",
    )
    if (pantryKeywords.any { lower.contains(it) }) return ShoppingAisle.PANTRY

    return ShoppingAisle.OTHER
}

/**
 * Groups shopping items by aisle in supermarket walking order, preserving unchecked items first.
 */
fun groupShoppingByAisle(items: List<ShoppingItem>): Map<ShoppingAisle, List<ShoppingItem>> {
    if (items.isEmpty()) return emptyMap()
    val grouped = linkedMapOf<ShoppingAisle, List<ShoppingItem>>()
    for (aisle in ShoppingAisle.entries) {
        val matching = items.filter { it.aisle == aisle }
            .sortedWith(compareBy<ShoppingItem> { it.checked }.thenBy { it.name.lowercase(Locale.ROOT) })
        if (matching.isNotEmpty()) {
            grouped[aisle] = matching
        }
    }
    return grouped
}

/**
 * Merges meal-plan ingredients into an existing shopping list without duplicating items
 * (case-insensitive match by name; unchecks existing items if needed? keeps existing state).
 */
fun mergeIngredientsIntoShoppingList(
    existing: List<ShoppingItem>,
    ingredients: List<String>,
): List<ShoppingItem> {
    val result = existing.toMutableList()
    val seenNames = existing.map { it.name.trim().lowercase(Locale.ROOT) }.toMutableSet()
    for (raw in ingredients) {
        val clean = raw.trim()
        if (clean.isEmpty()) continue
        val key = clean.lowercase(Locale.ROOT)
        if (seenNames.add(key)) {
            result.add(
                ShoppingItem(
                    name = clean,
                    quantity = "",
                    aisle = classifyAisle(clean),
                    checked = false,
                )
            )
        }
    }
    return result
}

/**
 * Parses free-form lines (e.g. from a receipt or pasted text) into ShoppingItems.
 */
fun parseShoppingLines(rawText: String): List<ShoppingItem> {
    return rawText
        .lineSequence()
        .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
        .filter { it.isNotBlank() }
        .map { line ->
            ShoppingItem(
                name = line,
                quantity = "",
                aisle = classifyAisle(line),
                checked = false,
            )
        }
        .toList()
}

fun defaultGutFriendlyStarterMeals(): List<MealPlanEntry> = listOf(
    MealPlanEntry(
        id = "starter-mon",
        dayOfWeek = "Monday",
        mealTitle = "Gentle Chicken & Rice Congee",
        applianceTag = "Multicooker",
        ingredients = listOf("Chicken thigh", "White rice", "Fresh ginger", "Spring onion", "Low-salt chicken stock"),
        gutFriendlyNote = "Soft slow-simmered rice and ginger are easy to digest and budget-friendly.",
    ),
    MealPlanEntry(
        id = "starter-tue",
        dayOfWeek = "Tuesday",
        mealTitle = "Crispy Air-Fryer Salmon & Zucchini",
        applianceTag = "Air Fryer",
        ingredients = listOf("Salmon fillet", "Zucchini", "Carrot", "Olive oil", "Lemon"),
        gutFriendlyNote = "Lightly seasoned omega-rich fish with low-FODMAP roasted vegetables.",
    ),
    MealPlanEntry(
        id = "starter-wed",
        dayOfWeek = "Wednesday",
        mealTitle = "Slow-Cooked Pumpkin & Red Lentil Soup",
        applianceTag = "Slow Cooker",
        ingredients = listOf("Pumpkin", "Red lentils", "Carrot", "Cumin", "Vegetable stock", "Sourdough bread"),
        gutFriendlyNote = "Warming, fibre-balanced soup; rinse lentils well for gentler digestion.",
    ),
    MealPlanEntry(
        id = "starter-thu",
        dayOfWeek = "Thursday",
        mealTitle = "Air-Fryer Crispy Tofu & Bok Choy Bowl",
        applianceTag = "Air Fryer",
        ingredients = listOf("Firm tofu", "Bok choy", "White rice", "Tamari", "Sesame oil"),
        gutFriendlyNote = "Low-cost plant protein with gentle steamed greens and wheat-free tamari.",
    ),
    MealPlanEntry(
        id = "starter-fri",
        dayOfWeek = "Friday",
        mealTitle = "Multicooker Lemon Herb Chicken & Potatoes",
        applianceTag = "Multicooker",
        ingredients = listOf("Chicken drumstick", "Potato", "Green beans", "Olive oil", "Parsley", "Lemon"),
        gutFriendlyNote = "One-pot comfort meal with simple whole foods and minimal washing up.",
    ),
)

class ShoppingAndMealStore(context: Context) {
    private val shoppingFile = File(context.applicationContext.filesDir, SHOPPING_FILE_NAME)
    private val mealPlanFile = File(context.applicationContext.filesDir, MEAL_PLAN_FILE_NAME)

    fun loadShoppingList(): List<ShoppingItem> {
        if (!shoppingFile.exists()) return emptyList()
        return runCatching {
            decodeShoppingItems(shoppingFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun saveShoppingList(items: List<ShoppingItem>) {
        shoppingFile.writeText(encodeShoppingItems(items), Charsets.UTF_8)
    }

    fun addItem(name: String, quantity: String = ""): List<ShoppingItem> {
        val clean = name.trim()
        if (clean.isEmpty()) return loadShoppingList()
        val updated = loadShoppingList() + ShoppingItem(
            name = clean,
            quantity = quantity.trim(),
            aisle = classifyAisle(clean),
            checked = false,
        )
        saveShoppingList(updated)
        return updated
    }

    fun toggleItemChecked(itemId: String): List<ShoppingItem> {
        val updated = loadShoppingList().map { item ->
            if (item.id == itemId) item.copy(checked = !item.checked) else item
        }
        saveShoppingList(updated)
        return updated
    }

    fun clearChecked(): List<ShoppingItem> {
        val updated = loadShoppingList().filterNot { it.checked }
        saveShoppingList(updated)
        return updated
    }

    fun importFromLines(rawText: String): List<ShoppingItem> {
        val parsed = parseShoppingLines(rawText)
        if (parsed.isEmpty()) return loadShoppingList()
        val existing = loadShoppingList()
        val seen = existing.map { it.name.trim().lowercase(Locale.ROOT) }.toMutableSet()
        val merged = existing.toMutableList()
        for (item in parsed) {
            val key = item.name.trim().lowercase(Locale.ROOT)
            if (seen.add(key)) {
                merged.add(item)
            }
        }
        saveShoppingList(merged)
        return merged
    }

    fun loadMealPlan(): List<MealPlanEntry> {
        if (!mealPlanFile.exists()) {
            val starter = defaultGutFriendlyStarterMeals()
            saveMealPlan(starter)
            return starter
        }
        return runCatching {
            val decoded = decodeMealPlan(mealPlanFile.readText(Charsets.UTF_8))
            if (decoded.isEmpty()) defaultGutFriendlyStarterMeals() else decoded
        }.getOrDefault(defaultGutFriendlyStarterMeals())
    }

    fun saveMealPlan(entries: List<MealPlanEntry>) {
        mealPlanFile.writeText(encodeMealPlan(entries), Charsets.UTF_8)
    }

    fun addMealEntry(
        dayOfWeek: String,
        mealTitle: String,
        applianceTag: String,
        ingredients: List<String>,
        gutFriendlyNote: String,
    ): List<MealPlanEntry> {
        val title = mealTitle.trim()
        if (title.isEmpty()) return loadMealPlan()
        val updated = loadMealPlan() + MealPlanEntry(
            dayOfWeek = dayOfWeek.trim().ifBlank { "Any day" },
            mealTitle = title,
            applianceTag = applianceTag.trim().ifBlank { "Multicooker" },
            ingredients = ingredients.map { it.trim() }.filter { it.isNotEmpty() },
            gutFriendlyNote = gutFriendlyNote.trim(),
        )
        saveMealPlan(updated)
        return updated
    }

    fun addIngredientsToShoppingList(ingredients: List<String>): List<ShoppingItem> {
        val updated = mergeIngredientsIntoShoppingList(loadShoppingList(), ingredients)
        saveShoppingList(updated)
        return updated
    }

    companion object {
        private const val SHOPPING_FILE_NAME = "iris_shopping_list.json"
        private const val MEAL_PLAN_FILE_NAME = "iris_meal_plan.json"

        fun encodeShoppingItems(items: List<ShoppingItem>): String {
            val arr = JSONArray()
            for (item in items) {
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("quantity", item.quantity)
                        put("aisle", item.aisle.name)
                        put("checked", item.checked)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeShoppingItems(json: String): List<ShoppingItem> {
            val arr = JSONArray(json)
            val result = ArrayList<ShoppingItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val aisleName = obj.optString("aisle", "")
                val aisle = runCatching { ShoppingAisle.valueOf(aisleName) }
                    .getOrElse { classifyAisle(name) }
                result.add(
                    ShoppingItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = name,
                        quantity = obj.optString("quantity", ""),
                        aisle = aisle,
                        checked = obj.optBoolean("checked", false),
                    )
                )
            }
            return result
        }

        fun encodeMealPlan(entries: List<MealPlanEntry>): String {
            val arr = JSONArray()
            for (entry in entries) {
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("dayOfWeek", entry.dayOfWeek)
                        put("mealTitle", entry.mealTitle)
                        put("applianceTag", entry.applianceTag)
                        put("ingredients", JSONArray(entry.ingredients))
                        put("gutFriendlyNote", entry.gutFriendlyNote)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeMealPlan(json: String): List<MealPlanEntry> {
            val arr = JSONArray(json)
            val result = ArrayList<MealPlanEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("mealTitle", "").trim()
                if (title.isEmpty()) continue
                val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
                val ingredients = ArrayList<String>(ingArr.length())
                for (j in 0 until ingArr.length()) {
                    val ing = ingArr.optString(j, "").trim()
                    if (ing.isNotEmpty()) ingredients.add(ing)
                }
                result.add(
                    MealPlanEntry(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        dayOfWeek = obj.optString("dayOfWeek", "Any day"),
                        mealTitle = title,
                        applianceTag = obj.optString("applianceTag", "Multicooker"),
                        ingredients = ingredients,
                        gutFriendlyNote = obj.optString("gutFriendlyNote", ""),
                    )
                )
            }
            return result
        }
    }
}
