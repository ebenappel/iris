package au.iris.local.bridge

data class ExtractedBillOrReceipt(
    val merchant: String,
    val totalAud: String?,
    val dueDate: String?,
    val category: String,
    val rawExcerpt: String,
)

/**
 * Pure-Kotlin helper extracting Australian merchants (Woolworths, Coles, ACTEWAGL, Origin,
 * Medicare, etc.), AUD totals ($xx.xx), and due dates from email summaries or scanned receipts.
 */
object BillAndReceiptExtractor {
    private val KNOWN_MERCHANTS = listOf(
        "Woolworths" to "Groceries",
        "Coles" to "Groceries",
        "Aldi" to "Groceries",
        "IGA" to "Groceries",
        "ACTEWAGL" to "Utilities",
        "ActewAGL" to "Utilities",
        "Origin Energy" to "Utilities",
        "Origin" to "Utilities",
        "AGL" to "Utilities",
        "EnergyAustralia" to "Utilities",
        "Icon Water" to "Utilities",
        "Medicare" to "Healthcare",
        "Services Australia" to "Government",
        "Telstra" to "Telecom",
        "Optus" to "Telecom",
        "Vodafone" to "Telecom",
        "Chemist Warehouse" to "Pharmacy",
        "Bunnings" to "Hardware",
        "Kmart" to "Retail",
    )

    private val TOTAL_LINE_REGEX = Regex(
        """(?i)(?:total|amount\s+due|balance\s+due|subtotal|paid|aud)\s*:?\s*\$?\s*(\d{1,5}(?:,\d{3})*(?:\.\d{2}))"""
    )
    private val GENERIC_DOLLAR_REGEX = Regex("""\$\s*(\d{1,5}(?:,\d{3})*(?:\.\d{2}))""")
    private val DUE_DATE_REGEX = Regex(
        """(?i)(?:due(?:\s+by|\s+date)?|pay\s+by|payment\s+due)\s*:?\s*([0-3]?\d\s+[A-Za-z]{3,9}(?:\s+\d{4})?|\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}-\d{2}-\d{2})"""
    )

    fun extract(text: String): ExtractedBillOrReceipt? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null

        val lower = cleaned.lowercase()
        val matchedMerchant = KNOWN_MERCHANTS.firstOrNull { (name, _) ->
            lower.contains(name.lowercase())
        }

        val totalMatch = TOTAL_LINE_REGEX.find(cleaned)
            ?: GENERIC_DOLLAR_REGEX.findAll(cleaned).lastOrNull()
        val totalAud = totalMatch?.groupValues?.getOrNull(1)?.let { "$$it" }

        val dueDate = DUE_DATE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim()

        if (matchedMerchant == null && totalAud == null && dueDate == null) {
            return null
        }

        return ExtractedBillOrReceipt(
            merchant = matchedMerchant?.first ?: "Other Merchant",
            totalAud = totalAud,
            dueDate = dueDate,
            category = matchedMerchant?.second ?: "General",
            rawExcerpt = cleaned.replace(Regex("\\s+"), " ").take(180),
        )
    }

    fun extractFromGmailSummaries(summaries: List<GmailSummaryItem>): List<ExtractedBillOrReceipt> {
        return summaries.mapNotNull { item ->
            val combined = "${item.from} ${item.subject} ${item.snippet}"
            extract(combined)
        }
    }
}
