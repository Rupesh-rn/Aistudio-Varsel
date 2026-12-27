package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.Transaction
import java.util.Locale

enum class PayeeType {
    MERCHANT,
    PERSON,
    UNRECOGNIZED
}

enum class PayeeFilter(val label: String) {
    ALL("All"),
    MERCHANTS("Merchants"),
    PEOPLE("People")
}

data class ExtractedPayee(
    val displayName: String,
    val normalizedKey: String,
    val unmaskedVpa: String?,
    val type: PayeeType,
    val isStructured: Boolean
)

data class PayeeSummary(
    val key: String,
    val displayName: String,
    val primaryCategory: String,
    val type: PayeeType,
    val totalAmount: Double,
    val transactionCount: Int,
    val averageAmount: Double,
    val sharePercent: Double,
    val transactionIds: List<Long>,
    val unmaskedVpa: String? = null
)

data class PayeeBreakdownResult(
    val payees: List<PayeeSummary> = emptyList(),
    val unrecognized: PayeeSummary? = null,
    val totalAmount: Double = 0.0
)

/**
 * Pure offline extractor and clusterer for turning noisy Indian bank/UPI narrations
 * (Indian Bank slash-delimited, ICICI slash-delimited, generic UPI/POS) into clean,
 * grouped Merchant & Payee summaries without requiring database schema changes.
 */
object MerchantPayeeEngine {

    private val ifscRegex = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val branchPrefixRegex = Regex("^BRANCH\\s*:", RegexOption.IGNORE_CASE)
    private val maskedIdRegex = Regex("^[A-Za-z0-9]*[Xx*]{2,}[A-Za-z0-9]*$")
    private val longNumericOrHexIdRegex = Regex("^(?:\\d{8,}|(?=[A-Za-z0-9]*\\d)[A-Za-z0-9]{16,42})$")
    private val upiVpaRegex = Regex("^[A-Za-z0-9._-]+@[A-Za-z0-9._-]+$")
    private val qrVpaPrefixRegex = Regex("^q\\d+@", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("\\s+")
    private val nonAlphaNumSpaceRegex = Regex("[^a-z0-9 ]")
    private val longNumberInTextRegex = Regex("\\b\\d{5,}\\b")
    private val leadingRailPrefixRegex = Regex("^(?:UPI|IMPS|NEFT|RTGS|POS|ATM|INB|ACH|ECS)[-/\\s]+", RegexOption.IGNORE_CASE)
    private val cardMaskRegex = Regex("\\b\\d{4}[xX*]{4,}\\d{0,4}\\b")

    private val genericWords = setOf(
        "upi", "imps", "neft", "rtgs", "ach", "achcr", "achdr", "ecs",
        "pos", "atm", "inb", "trf", "txn", "ref", "utr", "rrn",
        "pay", "paid", "payment", "transfer", "sent", "received",
        "dr", "cr", "debit", "credit", "p2a", "p2p", "p2u", "to", "from",
        "recharge", "lunch", "dinner", "breakfast", "snacks", "coffee", "tea",
        "gpay", "googlepay", "phonepe", "paytm", "bhim", "misc", "other", "na"
    )

    private val bankNoiseTokens = setOf(
        "indianban", "indianbank", "hdfcbank", "hdfc", "icicibank", "icici",
        "statebank", "sbi", "sbin", "axisbank", "axis", "utib", "kotakbank",
        "kotak", "yesbank", "yesb", "scbl", "idib", "barodampay", "pnb",
        "canara", "unionbank", "federal", "indusind", "okaxis", "okhdfcbank",
        "oksbi", "okicici", "ybl", "ibl", "axl", "ptyes", "ptaxis", "pthdfc",
        "ptsbi", "indian", "bank"
    )

    private val merchantIfscMarkers = listOf("MERUPI", "YBLUPI", "MABUPI", "PYTMUPI", "PAYTM")

    private val merchantVpaMarkers = listOf(
        "paytmqr", "gpay-", "bharatpe", "bdpg", "rzp", "razorpay", "payu",
        "cashfree", "ccav", "ccavenue", "billdesk", "okbiz", ".ir@", "paytm@",
        "merchant", "store", "shop", "pos", "swiggy", "zomato", "amazon",
        "flipkart", "zepto", "blinkit", "instamart", "bigbasket", "uber", "ola"
    )

    private val businessKeywords = setOf(
        "limited", "ltd", "pvt", "private", "llp", "inc", "corp",
        "cafe", "coffee", "restaurant", "hotel", "bakery", "kitchen", "foods", "bistro",
        "mart", "supermarket", "store", "stores", "market", "bazaar", "mall",
        "pharmacy", "medical", "hospital", "clinic", "diagnostics", "lab", "labs",
        "petrol", "fuel", "diesel", "hpcl", "bpcl", "iocl", "shell", "motors", "auto",
        "railways", "railway", "irctc", "airlines", "airways", "indigo", "travels",
        "telecom", "broadband", "airtel", "jio", "vodafone", "bsnl", "electricity",
        "technologies", "technology", "solutions", "enterprises", "services", "agency",
        "traders", "distributors", "electronics", "mobiles", "salon", "gym", "fitness",
        "studio", "cinema", "cinemas", "theatre", "books", "optics", "optical"
    )

    private val knownBrands: List<Pair<Regex, String>> = listOf(
        Regex("\\bswiggy\\s+instamart\\b", RegexOption.IGNORE_CASE) to "Swiggy Instamart",
        Regex("\\bswiggy\\b", RegexOption.IGNORE_CASE) to "Swiggy",
        Regex("\\bzomato\\b", RegexOption.IGNORE_CASE) to "Zomato",
        Regex("\\bzepto\\b", RegexOption.IGNORE_CASE) to "Zepto",
        Regex("\\bblinkit\\b", RegexOption.IGNORE_CASE) to "Blinkit",
        Regex("\\bbigbasket\\b", RegexOption.IGNORE_CASE) to "BigBasket",
        Regex("\\bd\\s*mart\\b", RegexOption.IGNORE_CASE) to "DMart",
        Regex("\\bamazon\\b", RegexOption.IGNORE_CASE) to "Amazon",
        Regex("\\bflipkart\\b", RegexOption.IGNORE_CASE) to "Flipkart",
        Regex("\\bmyntra\\b", RegexOption.IGNORE_CASE) to "Myntra",
        Regex("\\buber\\b", RegexOption.IGNORE_CASE) to "Uber",
        Regex("\\bola\\b", RegexOption.IGNORE_CASE) to "Ola",
        Regex("\\brapido\\b", RegexOption.IGNORE_CASE) to "Rapido",
        Regex("\\bstarbucks\\b", RegexOption.IGNORE_CASE) to "Starbucks",
        Regex("\\bmcdonald'?s?\\b", RegexOption.IGNORE_CASE) to "McDonald's",
        Regex("\\bnetflix\\b", RegexOption.IGNORE_CASE) to "Netflix",
        Regex("\\bspotify\\b", RegexOption.IGNORE_CASE) to "Spotify",
        Regex("\\byoutube\\b", RegexOption.IGNORE_CASE) to "YouTube",
        Regex("\\bapple\\b", RegexOption.IGNORE_CASE) to "Apple",
        Regex("\\bgoogle\\b", RegexOption.IGNORE_CASE) to "Google",
        Regex("\\bairtel\\b", RegexOption.IGNORE_CASE) to "Bharti Airtel Limited",
        Regex("\\bjio\\b", RegexOption.IGNORE_CASE) to "Jio",
        Regex("\\bindian\\s+railways?\\b", RegexOption.IGNORE_CASE) to "Indian Railways",
        Regex("\\birctc\\b", RegexOption.IGNORE_CASE) to "IRCTC"
    )

    fun extract(transaction: Transaction): ExtractedPayee {
        return extractFromText(
            description = transaction.description,
            rawDescription = transaction.rawDescription
        )
    }

    fun extractFromText(
        description: String,
        rawDescription: String?
    ): ExtractedPayee {
        val raw = rawDescription?.trim().orEmpty()
        val desc = description.trim()

        val structured = if (raw.contains('/')) {
            parseSlashSeparated(raw)
        } else {
            null
        }

        // Respect clean user-edited descriptions (manual rename that isn't a raw bank string)
        val userEditedClean = desc.isNotBlank() &&
            !desc.equals(raw, ignoreCase = true) &&
            !looksNoisy(desc) &&
            (structured == null || !isGenericOrBankNoise(desc))

        if (structured != null) {
            val chosenName = when {
                userEditedClean && structured.displayName.isNotBlank() &&
                    normalizeKey(desc) != structured.normalizedKey -> {
                    // User may have renamed the transaction — keep clean edited title
                    // only if it looks like a real override rather than a parser snippet.
                    if (raw.isNotBlank() && !raw.contains(desc, ignoreCase = true)) {
                        formatDisplayName(desc)
                    } else {
                        structured.displayName
                    }
                }
                structured.displayName.isNotBlank() -> structured.displayName
                userEditedClean -> formatDisplayName(desc)
                else -> ""
            }

            val key = normalizeKey(chosenName)
            if (key.isNotBlank() && !isLowSignalKey(key)) {
                val brand = matchKnownBrand(chosenName) ?: matchKnownBrand(structured.unmaskedVpa.orEmpty())
                val finalDisplay = brand ?: chosenName
                val finalKey = normalizeKey(finalDisplay)
                val type = classifyType(
                    name = finalDisplay,
                    ifsc = structured.ifsc,
                    vpa = structured.rawVpa,
                    matchedBrand = brand != null
                )
                return ExtractedPayee(
                    displayName = finalDisplay,
                    normalizedKey = finalKey,
                    unmaskedVpa = structured.unmaskedVpa,
                    type = type,
                    isStructured = true
                )
            }
        }

        // Fallback: non-slash or manual/hyphenated descriptions
        val candidateSource = when {
            desc.isNotBlank() -> desc
            raw.isNotBlank() -> raw
            else -> return unrecognized()
        }

        // Known brand match catches HDFC/Axis/SBI/POS variations reliably
        val brand = matchKnownBrand(candidateSource) ?: matchKnownBrand(raw)
        if (brand != null) {
            val vpa = extractUnmaskedVpaFromText(raw.ifBlank { candidateSource })
            return ExtractedPayee(
                displayName = brand,
                normalizedKey = normalizeKey(brand),
                unmaskedVpa = vpa,
                type = PayeeType.MERCHANT,
                isStructured = false
            )
        }

        val cleanedCandidate = cleanFallbackDescription(candidateSource)
        val key = normalizeKey(cleanedCandidate)
        if (key.isBlank() || isLowSignalKey(key)) {
            return unrecognized()
        }

        val display = formatDisplayName(cleanedCandidate)
        val vpa = extractUnmaskedVpaFromText(raw.ifBlank { candidateSource })
        val rawVpa = extractAnyVpaFromText(raw.ifBlank { candidateSource })
        val type = classifyType(
            name = display,
            ifsc = null,
            vpa = rawVpa,
            matchedBrand = false
        )
        return ExtractedPayee(
            displayName = display,
            normalizedKey = key,
            unmaskedVpa = vpa,
            type = type,
            isStructured = false
        )
    }

    /**
     * Groups transactions into ranked Merchant/Payee summaries using union-find
     * over two safe keys:
     * 1. Exact unmasked UPI VPA (e.g. `q12345678@ybl`, `airtel1paytm@hdfcbank`)
     * 2. Normalized payee key (e.g. `indian railways`, `cafe global mummy tower b`)
     *
     * Masked VPAs (like ICICI's `XX0123@indianb`) are intentionally excluded as
     * standalone merge keys so two distinct people never collide.
     */
    fun summarize(
        transactions: List<Transaction>
    ): PayeeBreakdownResult {
        val eligible = transactions.filter { !it.isTransfer && it.amount > 0.0 }
        if (eligible.isEmpty()) {
            return PayeeBreakdownResult()
        }

        val totalAmount = eligible.sumOf { it.amount }
        val extractedList = eligible.map { it to extract(it) }

        val recognized = extractedList.filter { it.second.type != PayeeType.UNRECOGNIZED }
        val unrecognizedItems = extractedList.filter { it.second.type == PayeeType.UNRECOGNIZED }

        val summaries = if (recognized.isEmpty()) {
            emptyList()
        } else {
            val n = recognized.size
            val parent = IntArray(n) { it }

            fun find(x: Int): Int {
                var curr = x
                while (parent[curr] != curr) {
                    parent[curr] = parent[parent[curr]]
                    curr = parent[curr]
                }
                return curr
            }

            fun union(a: Int, b: Int) {
                val ra = find(a)
                val rb = find(b)
                if (ra != rb) parent[rb] = ra
            }

            val firstByVpa = mutableMapOf<String, Int>()
            val firstByName = mutableMapOf<String, Int>()

            for (i in 0 until n) {
                val info = recognized[i].second
                val vpa = info.unmaskedVpa?.lowercase(Locale.ENGLISH)
                if (!vpa.isNullOrBlank()) {
                    val prev = firstByVpa.putIfAbsent(vpa, i)
                    if (prev != null) union(prev, i)
                }
                if (info.normalizedKey.isNotBlank()) {
                    val prev = firstByName.putIfAbsent(info.normalizedKey, i)
                    if (prev != null) union(prev, i)
                }
            }

            val clusters = (0 until n).groupBy { find(it) }.values

            clusters.map { indices ->
                val entries = indices.map { recognized[it] }
                val amountSum = entries.sumOf { it.first.amount }
                val count = entries.size
                val avg = if (count > 0) amountSum / count else 0.0
                val share = if (totalAmount > 0.0) (amountSum / totalAmount) * 100.0 else 0.0

                // Prefer the cleanest, most common display name (structured / brand names win)
                val bestDisplay = entries
                    .groupingBy { it.second.displayName }
                    .eachCount()
                    .entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, Int>> { it.value }
                            .thenByDescending { e -> entries.any { it.second.displayName == e.key && it.second.isStructured } }
                            .thenByDescending { it.key.length }
                    )
                    .first().key

                val clusterType = if (entries.any { it.second.type == PayeeType.MERCHANT }) {
                    PayeeType.MERCHANT
                } else {
                    PayeeType.PERSON
                }

                val primaryCategory = entries
                    .groupingBy { it.first.category.ifBlank { "Uncategorized" } }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: "Uncategorized"

                val unmaskedVpa = entries.firstNotNullOfOrNull { it.second.unmaskedVpa }
                val canonicalKey = unmaskedVpa?.lowercase(Locale.ENGLISH)
                    ?: entries.first().second.normalizedKey

                PayeeSummary(
                    key = canonicalKey,
                    displayName = bestDisplay,
                    primaryCategory = primaryCategory,
                    type = clusterType,
                    totalAmount = amountSum,
                    transactionCount = count,
                    averageAmount = avg,
                    sharePercent = share,
                    transactionIds = entries.map { it.first.id },
                    unmaskedVpa = unmaskedVpa
                )
            }.sortedWith(
                compareByDescending<PayeeSummary> { it.totalAmount }
                    .thenByDescending { it.transactionCount }
                    .thenBy { it.displayName }
            )
        }

        val unrecognizedSummary = if (unrecognizedItems.isNotEmpty()) {
            val amountSum = unrecognizedItems.sumOf { it.first.amount }
            val count = unrecognizedItems.size
            PayeeSummary(
                key = "__unrecognized__",
                displayName = "Other / Unrecognized",
                primaryCategory = "Mixed",
                type = PayeeType.UNRECOGNIZED,
                totalAmount = amountSum,
                transactionCount = count,
                averageAmount = amountSum / count,
                sharePercent = if (totalAmount > 0.0) (amountSum / totalAmount) * 100.0 else 0.0,
                transactionIds = unrecognizedItems.map { it.first.id }
            )
        } else {
            null
        }

        return PayeeBreakdownResult(
            payees = summaries,
            unrecognized = unrecognizedSummary,
            totalAmount = totalAmount
        )
    }

    private data class ParsedSlashData(
        val ifsc: String?,
        val displayName: String,
        val normalizedKey: String,
        val rawVpa: String?,
        val unmaskedVpa: String?
    )

    private fun parseSlashSeparated(raw: String): ParsedSlashData? {
        val parts = raw.split('/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2) return null

        val firstUpper = parts[0].uppercase(Locale.ENGLISH)
        val isIndianBankStyle = ifscRegex.matches(firstUpper)
        val isIciciUpiStyle = firstUpper == "UPI" && parts.size >= 3

        val ifsc = if (isIndianBankStyle) firstUpper else null
        val rawVpa = parts.firstOrNull { isVpa(it) }?.lowercase(Locale.ENGLISH)
        val unmaskedVpa = rawVpa?.takeIf { !isMaskedVpa(it) }

        val candidateName = when {
            isIndianBankStyle -> {
                parts.getOrNull(1)?.takeIf { isValidPayeeSegment(it) }
            }
            isIciciUpiStyle -> {
                parts.getOrNull(1)?.takeIf { isValidPayeeSegment(it) }
            }
            else -> {
                parts.firstOrNull { isValidPayeeSegment(it) }
            }
        }

        val finalRawName = candidateName ?: parts.firstOrNull { isValidPayeeSegment(it) }.orEmpty()
        val display = if (finalRawName.isNotBlank()) formatDisplayName(finalRawName) else ""
        return ParsedSlashData(
            ifsc = ifsc,
            displayName = display,
            normalizedKey = normalizeKey(display),
            rawVpa = rawVpa,
            unmaskedVpa = unmaskedVpa
        )
    }

    private fun isValidPayeeSegment(segment: String): Boolean {
        val trimmed = segment.trim()
        if (trimmed.isBlank()) return false
        val upper = trimmed.uppercase(Locale.ENGLISH)
        val lower = trimmed.lowercase(Locale.ENGLISH)
        if (ifscRegex.matches(upper)) return false
        if (branchPrefixRegex.containsMatchIn(upper)) return false
        if (maskedIdRegex.matches(trimmed)) return false
        if (isVpa(trimmed)) return false
        if (longNumericOrHexIdRegex.matches(trimmed)) return false
        if (lower in genericWords || lower in bankNoiseTokens) return false
        if (trimmed.all { !it.isLetter() }) return false
        return true
    }

    private fun isVpa(text: String): Boolean = upiVpaRegex.matches(text.trim())

    private fun isMaskedVpa(vpa: String): Boolean {
        val local = vpa.substringBefore('@')
        return local.contains("xx", ignoreCase = true) || local.contains('*')
    }

    private fun extractAnyVpaFromText(text: String): String? {
        return Regex("[A-Za-z0-9._-]+@[A-Za-z0-9._-]+")
            .find(text)
            ?.value
            ?.lowercase(Locale.ENGLISH)
    }

    private fun extractUnmaskedVpaFromText(text: String): String? {
        return extractAnyVpaFromText(text)?.takeIf { !isMaskedVpa(it) }
    }

    private fun classifyType(
        name: String,
        ifsc: String?,
        vpa: String?,
        matchedBrand: Boolean
    ): PayeeType {
        if (matchedBrand) return PayeeType.MERCHANT

        val upperIfsc = ifsc?.uppercase(Locale.ENGLISH).orEmpty()
        if (merchantIfscMarkers.any { upperIfsc.contains(it) }) {
            return PayeeType.MERCHANT
        }

        val lowerVpa = vpa?.lowercase(Locale.ENGLISH).orEmpty()
        if (lowerVpa.isNotBlank()) {
            if (qrVpaPrefixRegex.containsMatchIn(lowerVpa)) return PayeeType.MERCHANT
            if (merchantVpaMarkers.any { lowerVpa.contains(it) }) return PayeeType.MERCHANT
        }

        val tokens = normalizeKey(name).split(whitespaceRegex).filter { it.isNotBlank() }
        if (tokens.any { it in businessKeywords }) {
            return PayeeType.MERCHANT
        }

        return PayeeType.PERSON
    }

    private fun matchKnownBrand(text: String): String? {
        if (text.isBlank()) return null
        return knownBrands.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.second
    }

    private fun cleanFallbackDescription(text: String): String {
        var result = text.trim()
        // Handle HDFC-style hyphenated UPI lines: UPI-NAME-vpa@bank-...
        if (result.startsWith("UPI-", ignoreCase = true)) {
            val segments = result.split('-').map { it.trim() }.filter { it.isNotEmpty() }
            val candidate = segments.drop(1).firstOrNull { isValidPayeeSegment(it) }
            if (!candidate.isNullOrBlank()) {
                return candidate
            }
        }
        result = result
            .replace(leadingRailPrefixRegex, " ")
            .replace(cardMaskRegex, " ")
            .replace(Regex("[A-Za-z0-9._-]+@[A-Za-z0-9._-]+"), " ")
            .replace(longNumberInTextRegex, " ")
            .replace(Regex("[^A-Za-z0-9'& ]"), " ")
            .replace(whitespaceRegex, " ")
            .trim()
        return result
    }

    private fun looksNoisy(text: String): Boolean {
        return text.contains('/') ||
            text.contains('@') ||
            text.startsWith("UPI-", ignoreCase = true) ||
            branchPrefixRegex.containsMatchIn(text) ||
            longNumericOrHexIdRegex.matches(text.trim()) ||
            Regex("\\d{8,}").containsMatchIn(text)
    }

    private fun isGenericOrBankNoise(text: String): Boolean {
        val tokens = normalizeKey(text).split(whitespaceRegex).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        return tokens.all { it in genericWords || it in bankNoiseTokens }
    }

    private fun isLowSignalKey(key: String): Boolean {
        val tokens = key.split(whitespaceRegex).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val meaningful = tokens.filter { it.length >= 2 && it !in genericWords && it !in bankNoiseTokens && it.any { c -> c.isLetter() } }
        return meaningful.isEmpty()
    }

    fun normalizeKey(text: String): String {
        return text
            .lowercase(Locale.ENGLISH)
            .replace(nonAlphaNumSpaceRegex, " ")
            .replace(longNumberInTextRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun formatDisplayName(raw: String): String {
        val cleaned = raw.replace(whitespaceRegex, " ").trim()
        if (cleaned.isBlank()) return ""
        val letters = cleaned.filter { it.isLetter() }
        val isAllUpper = letters.isNotEmpty() && letters.all { it.isUpperCase() }
        return if (isAllUpper) {
            cleaned.split(' ').joinToString(" ") { word ->
                if (word.length <= 2 && word.all { it.isLetter() } && word !in setOf("OF", "AT", "IN", "TO", "BY", "ON")) {
                    word
                } else {
                    word.lowercase(Locale.ENGLISH).replaceFirstChar { c ->
                        if (c.isLowerCase()) c.titlecase(Locale.ENGLISH) else c.toString()
                    }
                }
            }
        } else {
            cleaned
        }
    }

    private fun unrecognized(): ExtractedPayee = ExtractedPayee(
        displayName = "Other / Unrecognized",
        normalizedKey = "",
        unmaskedVpa = null,
        type = PayeeType.UNRECOGNIZED,
        isStructured = false
    )
}
