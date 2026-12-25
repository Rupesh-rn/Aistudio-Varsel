package com.varsel.expensetracker.parser

import javax.inject.Inject

class DescriptionCleaner @Inject constructor() {

    fun clean(description: String): String {
        var text = description

        // Remove IFSC-like bank codes (case-insensitive)
        text = text.replace(
            Regex("""\b[A-Za-z]{4}0[A-Za-z0-9]{6}\b"""),
            " "
        )

        // Remove card ending / account ending phrases and masked tokens safely
        // (preserves real words containing a single 'X' such as Netflix, Axis, Express)
        text = DescriptionFormatter.stripMaskedTokens(text)

        // Remove UPI / IMPS / RRN reference numeric IDs
        text = text.replace(
            Regex("""\b\d{8,20}\b"""),
            " "
        )

        // Replace UPI handles with a readable merchant name when possible; otherwise drop
        text = text.replace(
            Regex("""\b[A-Za-z0-9._-]+@[A-Za-z0-9._-]+\b""", RegexOption.IGNORE_CASE)
        ) { match ->
            DescriptionFormatter.extractMerchantFromVpa(match.value) ?: " "
        }

        // Remove common Indian banking noise prefixes (escaped safely)
        val noisePrefixes = listOf(
            "UPI/", "UPI-", "UPI ", "IMPS-", "IMPS/", "NEFT-", "NEFT/", "RTGS-", "RTGS/",
            "NACH/", "NACH-", "ACH/", "ACH-", "POS ", "POS/", "E-COM/", "BIL/ONL/", "BIL/",
            "IN/", "REV-", "DR-", "CR-", "PAY TO ", "PAID TO ", "TRANSFER TO ", "COLLECT FROM ",
            "BY TRANSFER-", "TO TRANSFER-", "WDL TFR ", "VPS/", "IPS/"
        )
        for (prefix in noisePrefixes) {
            text = text.replace(Regex("""(?i)(?:^|\b)${Regex.escape(prefix)}"""), " ")
        }

        // Remove standalone INR currency token without corrupting words containing "inr"
        text = text.replace(Regex("""\bINR\b""", RegexOption.IGNORE_CASE), " ")

        // Remove separators
        text = text.replace("/", " ")
        text = text.replace("-", " ")
        text = text.replace(":", " ")
        text = text.replace("_", " ")

        // Remove repeated spaces
        text = text.replace(
            Regex("""\s+"""),
            " "
        )

        return text.trim()
    }
}
