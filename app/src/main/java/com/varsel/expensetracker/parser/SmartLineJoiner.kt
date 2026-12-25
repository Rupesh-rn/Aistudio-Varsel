package com.varsel.expensetracker.parser

/**
 * Joins wrapped PDF statement lines without breaking hyphenated tokens,
 * masked account runs, split numeric references, or wrapped trailer metadata,
 * while preserving spaces between normal multi-word wraps.
 */
object SmartLineJoiner {

    private val dateSuffixRegex = Regex("""\b\d{1,2}[./-](?:\d{1,2}|[A-Za-z]{3})[./-]\d{2,4}$""")
    private val trailingDigitsRegex = Regex("""(\d+)$""")
    private val leadingDigitsRegex = Regex("""^(\d+)""")
    private val trailingMaskRegex = Regex("""[Xx*]{2,}$""")
    private val leadingMaskRegex = Regex("""^[Xx*]+""")
    private val splitBranchRegex = Regex(
        """(?i)(/\s*)?B\s*R\s*A\s*N\s*C\s*H(\s*:?\s*ATM\s+S\s*E\s*R\s*V\s*I\s*C\s*E\s+B\s*R\s*A\s*N\s*C\s*H)"""
    )
    private val splitServiceBranchRegex = Regex(
        """(?i)ATM\s+S\s*E\s*R\s*V\s*I\s*C\s*E\s+B\s*R\s*A\s*N\s*C\s*H"""
    )

    fun joinText(text: String): String = join(text.lines())

    fun join(lines: List<String>): String {
        val cleaned = lines.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return ""
        if (cleaned.size == 1) return repairSplitMetadata(cleaned.first())

        val sb = StringBuilder(cleaned.first())
        for (i in 1 until cleaned.size) {
            val prev = sb.toString()
            val next = cleaned[i]
            val separator = if (shouldJoinWithoutSpace(prev, next)) "" else " "
            sb.append(separator).append(next)
        }

        return repairSplitMetadata(
            sb.toString().replace(Regex("""\s+"""), " ").trim()
        )
    }

    private fun shouldJoinWithoutSpace(prev: String, next: String): Boolean {
        if (prev.isEmpty() || next.isEmpty()) return false

        // 1. Hyphen-terminated wrap (e.g. "gpay-\n11266...", "AUG-\n25", "INB-\n0000...")
        //    Skip standalone column dashes like "INR 500.00 -"
        if (prev.endsWith("-") && prev.length >= 2 && !prev[prev.length - 2].isWhitespace()) {
            val nextStart = next.first()
            if (nextStart.isLetterOrDigit()) return true
        }

        // 2. Slash boundary wrap (e.g. "MMT/IMPS/123/\nFor ticket", "snacks\n/BRANCH")
        if (prev.endsWith("/") || next.startsWith("/")) {
            return true
        }

        // 3. Wrapped masked account/card run (e.g. "DEMO-XXXX\nXXXXXXXX0001-DEBT")
        if (trailingMaskRegex.containsMatchIn(prev) && leadingMaskRegex.containsMatchIn(next)) {
            return true
        }

        // 4. Split numeric reference/RRN across wrap (e.g. "11112222333344\n555")
        if (!dateSuffixRegex.containsMatchIn(prev)) {
            val prevDigits = trailingDigitsRegex.find(prev)
            val nextDigits = leadingDigitsRegex.find(next)
            if (prevDigits != null && nextDigits != null) {
                val startIdx = prevDigits.range.first
                val precededByDecimal = startIdx > 0 && prev[startIdx - 1] == '.'
                val precededByLetter = startIdx > 0 && prev[startIdx - 1].isLetter()
                val combinedLen = prevDigits.value.length + nextDigits.value.length
                if (!precededByDecimal && !precededByLetter &&
                    prevDigits.value.length >= 4 &&
                    nextDigits.value.length <= 8 &&
                    combinedLen >= 10
                ) {
                    return true
                }
            }
        }

        return false
    }

    private fun repairSplitMetadata(text: String): String {
        var result = text
        result = splitBranchRegex.replace(result) { match ->
            val slash = match.groupValues[1].trim()
            val tail = match.groupValues[2]
            val normalizedTail = tail.replace(Regex("""\s+"""), " ")
                .replace(Regex("""(?i)S\s*E\s*R\s*V\s*I\s*C\s*E"""), "SERVICE")
                .replace(Regex("""(?i)B\s*R\s*A\s*N\s*C\s*H"""), "BRANCH")
            "${slash}BRANCH$normalizedTail"
        }
        result = splitServiceBranchRegex.replace(result, "ATM SERVICE BRANCH")
        // Clean stray spaces around slashes introduced by PDF wrap next to metadata (e.g. " /BRANCH")
        result = result.replace(Regex("""\s+/BRANCH\b""", RegexOption.IGNORE_CASE), "/BRANCH")
        return result.replace(Regex("""\s+"""), " ").trim()
    }
}
