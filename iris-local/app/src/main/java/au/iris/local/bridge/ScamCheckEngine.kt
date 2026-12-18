package au.iris.local.bridge

enum class ScamRiskLevel(val label: String) {
    LOW("Low risk"),
    CAUTION("Caution"),
    HIGH("High risk"),
}

data class ScamCheckResult(
    val riskLevel: ScamRiskLevel,
    val score: Int,
    val reasons: List<String>,
    val advice: String,
)

/**
 * Pure-Kotlin analyser scoring emails, SMS, and pasted messages for urgency pressure,
 * shortened/mismatched URLs, gift-card/crypto/PIN requests, and Australian brand impersonation
 * (myGov, AusPost, Linkt, ATO, Medicare, major banks).
 */
object ScamCheckEngine {
    private val URGENCY_PATTERNS = listOf(
        "urgent",
        "immediately",
        "final notice",
        "suspended",
        "account locked",
        "within 24 hours",
        "legal action",
        "warrant",
        "overdue toll",
        "unclaimed refund",
        "click below now",
    )

    private val SHORTENED_URL_DOMAINS = listOf(
        "bit.ly/",
        "tinyurl.com/",
        "t.co/",
        "rb.gy/",
        "cutt.ly/",
        "is.gd/",
        "shorturl.at/",
        "ow.ly/",
    )

    private val CREDENTIAL_OR_PAYMENT_PATTERNS = listOf(
        "gift card",
        "itunes card",
        "google play card",
        "bitcoin",
        "crypto",
        "wallet address",
        "bank pin",
        "bsb and account",
        "verify your pin",
        "security code",
        "otp code",
        "passcode",
        "remote access",
        "anydesk",
        "teamviewer",
    )

    private val IMPERSONATED_BRANDS = listOf(
        "mygov" to listOf("my.gov.au"),
        "auspost" to listOf("auspost.com.au"),
        "australia post" to listOf("auspost.com.au"),
        "linkt" to listOf("linkt.com.au"),
        "ato" to listOf("ato.gov.au"),
        "medicare" to listOf("servicesaustralia.gov.au", "my.gov.au"),
        "commbank" to listOf("commbank.com.au"),
        "westpac" to listOf("westpac.com.au"),
        "anz" to listOf("anz.com.au"),
        "nab" to listOf("nab.com.au"),
    )

    private val URL_REGEX = Regex("""https?://([^\s/]+)[^\s]*""", RegexOption.IGNORE_CASE)
    private val IP_HOST_REGEX = Regex("""^\d{1,3}(?:\.\d{1,3}){3}(?::\d+)?$""")

    fun analyse(text: String): ScamCheckResult {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return ScamCheckResult(
                riskLevel = ScamRiskLevel.LOW,
                score = 0,
                reasons = emptyList(),
                advice = "Paste an email, SMS, or message above to check for common scam signs.",
            )
        }

        val lower = cleaned.lowercase()
        val reasons = mutableListOf<String>()
        var score = 0

        val urgencyHits = URGENCY_PATTERNS.filter { lower.contains(it) }
        if (urgencyHits.isNotEmpty()) {
            score += 25
            reasons.add("Uses urgent pressure language (${urgencyHits.take(2).joinToString(", ")}).")
        }

        val paymentHits = CREDENTIAL_OR_PAYMENT_PATTERNS.filter { lower.contains(it) }
        if (paymentHits.isNotEmpty()) {
            score += 45
            reasons.add("Asks for sensitive codes, PINs, gift cards, or crypto (${paymentHits.take(2).joinToString(", ")}).")
        }

        val urls = URL_REGEX.findAll(cleaned).toList()
        val hasShortenedUrl = SHORTENED_URL_DOMAINS.any { lower.contains(it) }
        if (hasShortenedUrl) {
            score += 35
            reasons.add("Contains a shortened link that hides the real website address.")
        }

        val hasIpUrl = urls.any { match ->
            val host = match.groupValues.getOrNull(1).orEmpty()
            IP_HOST_REGEX.matches(host)
        }
        if (hasIpUrl) {
            score += 40
            reasons.add("Links directly to a raw IP address instead of a real domain.")
        }

        for ((brand, officialDomains) in IMPERSONATED_BRANDS) {
            if (lower.contains(brand) && urls.isNotEmpty()) {
                val hosts = urls.mapNotNull { it.groupValues.getOrNull(1)?.lowercase() }
                val matchesOfficial = hosts.any { host ->
                    officialDomains.any { official ->
                        host == official || host.endsWith(".$official")
                    }
                }
                if (!matchesOfficial) {
                    score += 40
                    reasons.add("Mentions '$brand' but links to an unverified website (${hosts.firstOrNull().orEmpty()}).")
                    break
                }
            }
        }

        val riskLevel = when {
            score >= 55 -> ScamRiskLevel.HIGH
            score >= 25 -> ScamRiskLevel.CAUTION
            else -> ScamRiskLevel.LOW
        }

        val advice = when (riskLevel) {
            ScamRiskLevel.HIGH ->
                "Do not tap any links or reply. Contact the organisation directly using their official app or phone number."
            ScamRiskLevel.CAUTION ->
                "Take a moment before acting. Double-check the sender and visit the official website yourself rather than using the link."
            ScamRiskLevel.LOW ->
                "No common scam signs detected. Still take care with unexpected links or payment requests."
        }

        return ScamCheckResult(
            riskLevel = riskLevel,
            score = score.coerceAtMost(100),
            reasons = reasons,
            advice = advice,
        )
    }
}
