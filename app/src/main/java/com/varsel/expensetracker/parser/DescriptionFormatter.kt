package com.varsel.expensetracker.parser

import java.util.Locale

/**
 * Fully offline description formatter shared by HDFC, ICICI, and Indian Bank parsers.
 * Uses Title Case + standard banking acronyms + a tiny generic-boilerplate list (no brand dictionary).
 */
object DescriptionFormatter {

    val BANKING_ACRONYMS = setOf(
        "UPI", "IMPS", "NEFT", "RTGS", "ATM", "POS", "EMI",
        "IFSC", "RRN", "UTR", "VPA", "ACH", "ECS", "NACH",
        "FT", "CHQ", "NWD", "ATW", "IB", "INR", "SBI",
        "HDFC", "ICICI", "CC", "ITR", "GST", "TDS", "PNB",
        "BOB", "IDBI", "ISP", "RVSL"
    )

    private val CONNECTOR_WORDS = setOf(
        "for", "till", "and", "to", "of", "at", "in", "on"
    )

    private val GENERIC_EXACT_NOTES = setOf(
        "na", "n/a", "nil", "none", "ok",
        "upi", "imps", "neft", "rtgs", "ach", "ecs",
        "pay", "payment", "transfer", "fund transfer", "upi transfer",
        "billpay", "bill", "personal", "self", "collect", "intent",
        "autopay", "monthly autopay", "verified", "req", "txn",
        "transaction", "success", "successful", "completed",
        "dr", "cr", "netbank", "p2a", "p2p", "p2u"
    )

    private val GENERIC_NOTE_PREFIXES = listOf(
        "sent using upi",
        "paid via upi",
        "paid via gpay",
        "paid via cred",
        "sent from phonepe",
        "payment from phonepe",
        "payment on cred",
        "pay to bharatpe",
        "pay for intent",
        "monthly autopay"
    )

    private val VPA_NOISE_SUFFIXES = setOf(
        "online", "pay", "rzp", "ind", "india", "upi", "merch", "merchant", "biz"
    )

    private val cardEndingRegex = Regex("""\(?\s*(?:for\s+)?card\s+ending\s+\d+\s*\)?""", RegexOption.IGNORE_CASE)
    private val acctEndingRegex = Regex("""\(?\s*(?:for\s+)?ac(?:count)?\s+ending\s+\d+\s*\)?""", RegexOption.IGNORE_CASE)
    private val endingDigitsRegex = Regex("""\bending\s+\d+\b""", RegexOption.IGNORE_CASE)
    private val consecutiveMaskRegex = Regex("""[Xx*]{2,}""")
    private val singleMaskDigitsRegex = Regex("""^[Xx*]+\d{3,}$|^\d+[Xx*]+\d*$""")
    private val trailingPunctRegex = Regex("""^[.,:;/_-]+|[.,:;/_-]+$""")
    private val tenDigitPhoneRegex = Regex("""^\d{10}$""")
    private val gpayNumericRegex = Regex("""^gpay[-_.]?\d+$""", RegexOption.IGNORE_CASE)

    /**
     * Strict masked-identifier check that strips real masked card/account tokens
     * (e.g. "XXXX", "XXXXXX1234", "416021XXXXXX1234", "****5678") without dropping
     * ordinary words containing the letter "X" (e.g. "Netflix", "Axis", "Express", "Max").
     */
    fun isMaskedIdentifier(token: String): Boolean {
        val cleaned = token.trim().replace(trailingPunctRegex, "")
        if (cleaned.isBlank()) return false
        if (consecutiveMaskRegex.containsMatchIn(cleaned)) return true
        return singleMaskDigitsRegex.matches(cleaned)
    }

    /**
     * Returns true when a parsed note/purpose is blank, pure symbols/digits,
     * or matches the tiny offline list of generic banking/UPI boilerplate phrases.
     */
    fun isGenericNote(note: String?): Boolean {
        val cleaned = note
            ?.trim()
            ?.replace(Regex("""\.+$"""), "")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            .orEmpty()
        if (cleaned.isBlank()) return true
        if (cleaned.matches(Regex("""^[\d\W]+$"""))) return true
        if (isMaskedIdentifier(cleaned)) return true

        val lower = cleaned.lowercase(Locale.ENGLISH)
        if (lower in GENERIC_EXACT_NOTES) return true
        return GENERIC_NOTE_PREFIXES.any { lower.startsWith(it) }
    }

    /**
     * Attempts to rescue a readable merchant or phone UPI label from a VPA handle.
     * Returns null when the VPA is opaque (e.g. IFSC routing handle or gpay numeric ID).
     */
    fun extractMerchantFromVpa(vpa: String?): String? {
        val raw = vpa?.trim().orEmpty()
        if (!raw.contains("@")) return null

        val lower = raw.lowercase(Locale.ENGLISH)
        if (lower.contains(".ifsc.npci")) return null

        val userPart = raw.substringBefore("@").trim()
        if (userPart.isBlank()) return null

        if (tenDigitPhoneRegex.matches(userPart)) {
            return "UPI: $userPart"
        }

        if (gpayNumericRegex.matches(userPart)) {
            return null
        }

        val tokens = userPart.split(Regex("""[._-]+"""))
            .map { it.trim() }
            .filter { token ->
                token.length >= 2 &&
                    token.any { it.isLetter() } &&
                    !isMaskedIdentifier(token) &&
                    token.lowercase(Locale.ENGLISH) !in VPA_NOISE_SUFFIXES
            }

        if (tokens.isEmpty()) return null
        return formatTitleCase(tokens.joinToString(" "))
    }

    /**
     * Cleans mask/card-ending artifacts and formats text into consistent Title Case
     * with lowercase non-leading connectors and uppercase banking acronyms.
     */
    fun formatTitleCase(raw: String): String {
        var text = raw
            .replace(cardEndingRegex, " ")
            .replace(acctEndingRegex, " ")
            .replace(endingDigitsRegex, " ")
            .replace(Regex("""[/\\_]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (text.isBlank()) return ""

        val filteredWords = text.split(" ")
            .map { it.trim() }
            .filter { word ->
                word.isNotBlank() && !isMaskedIdentifier(word)
            }

        if (filteredWords.isEmpty()) return ""

        return filteredWords.mapIndexed { index, word ->
            val upper = word.uppercase(Locale.ENGLISH)
            val lower = word.lowercase(Locale.ENGLISH)
            when {
                upper in BANKING_ACRONYMS -> upper
                index > 0 && lower in CONNECTOR_WORDS -> lower
                else -> lower.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ENGLISH) else ch.toString()
                }
            }
        }.joinToString(" ").trim()
    }

    /**
     * Removes masked tokens from free-form text without harming words containing single 'X'.
     */
    fun stripMaskedTokens(text: String): String {
        return text
            .replace(cardEndingRegex, " ")
            .replace(acctEndingRegex, " ")
            .replace(endingDigitsRegex, " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() && !isMaskedIdentifier(it) }
            .joinToString(" ")
            .trim()
    }
}
