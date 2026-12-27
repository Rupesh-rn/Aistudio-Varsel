package com.varsel.expensetracker.parser

import javax.inject.Inject

class FieldInterpreter @Inject constructor() {

    private val ifscRegex =
        Regex("^[A-Za-z]{4}0[A-Za-z0-9]{6}$")

    private val maskedAccountRegex =
        Regex("^[A-Za-z0-9]*[Xx*]{2,}[A-Za-z0-9]*$")

    private val upiRegex =
        Regex(".+@.+", RegexOption.IGNORE_CASE)

    private val referenceRegex =
        Regex("^(?:\\d{10,18}|(?=[A-Za-z0-9]*\\d)[A-Za-z0-9]{10,40})$")

    private val paymentChannels = setOf(
        "UPI",
        "IMPS",
        "NEFT",
        "RTGS",
        "ACH",
        "ECS",
        "ATM",
        "POS",
        "CARD",
        "P2A",
        "P2P",
        "P2U"
    )

    private val genericWords = setOf(
        "PAY",
        "TO",
        "PAYMENT",
        "TRANSFER",
        "UPI",
        "IMPS",
        "NEFT",
        "RTGS",
        "ACH",
        "ECS",
        "P2A",
        "P2P",
        "P2U",
        "CR",
        "DR"
    )

    fun interpret(
        fields: List<String>
    ): TransactionFields {

        var ifsc: String? = null
        var account: String? = null
        var upiId: String? = null
        var reference: String? = null
        var channel: String? = null

        val remaining = mutableListOf<String>()

        for (raw in fields) {

            val field = raw.trim()

            if (field.isBlank())
                continue

            when {

                ifsc == null &&
                    ifscRegex.matches(field) -> {

                    ifsc = field.uppercase()
                }

                account == null &&
                    (maskedAccountRegex.matches(field) || DescriptionFormatter.isMaskedIdentifier(field)) -> {

                    account = field
                }

                upiId == null &&
                    upiRegex.matches(field) -> {

                    upiId = field
                }

                reference == null &&
                    referenceRegex.matches(field) -> {

                    reference = field
                }

                field.uppercase() in paymentChannels -> {

                    channel = field.uppercase()
                }

                isNoise(field) || isStatementMetadata(field) -> {
                    // Ignore OCR / branch / metadata garbage
                }

                else -> {

                    remaining.add(field)
                }
            }
        }

        //--------------------------------------------------------
        // Merchant (first non-generic meaningful token)
        //--------------------------------------------------------

        val merchant = remaining.firstOrNull {
            val upper = it.uppercase()
            upper !in genericWords &&
                !isNoise(it) &&
                !isStatementMetadata(it)
        }

        //--------------------------------------------------------
        // Purpose (Indian Bank puts UPI / payment notes in the last token)
        //--------------------------------------------------------

        var purpose: String? = null

        for (i in remaining.indices.reversed()) {
            val value = remaining[i]

            if (isNoise(value)) continue
            if (isStatementMetadata(value)) continue
            if (!value.any { ch -> ch.isLetter() }) continue

            purpose = value
            break
        }

        return TransactionFields(
            ifsc = ifsc,
            account = account,
            upiId = upiId,
            reference = reference,
            channel = channel,
            merchant = merchant,
            purpose = purpose,
            unknown = remaining
        )
    }

    //--------------------------------------------------------
    // OCR / Banking Noise Detector
    //--------------------------------------------------------

    private fun isNoise(
        value: String
    ): Boolean {

        val text = value.trim()

        if (text.isBlank())
            return true

        // Small numeric fragments
        if (text.matches(Regex("^\\d{1,7}$")))
            return true

        // Only punctuation
        if (text.matches(Regex("^[^A-Za-z0-9]+$")))
            return true

        // Strict masked account/card detection (preserves names with single 'X')
        if (DescriptionFormatter.isMaskedIdentifier(text))
            return true

        // Card ending or account ending artifacts
        if (Regex("""(?i)^(?:for\s+)?(?:card|account|ac)?\s*ending\s*\d+$""").matches(text))
            return true

        // Trailing IFSC routing suffix without @ (e.g. "02.ifsc.npci")
        if (text.lowercase().contains(".ifsc.npci"))
            return true

        // Bare Indian Bank transfer prefixes
        val upper = text.uppercase()
        if (upper.startsWith("TRANSFER FROM") || upper.startsWith("TRANSFER TO")) {
            val remainder = upper.removePrefix("TRANSFER FROM").removePrefix("TRANSFER TO").trim()
            if (remainder.isBlank() || remainder.matches(Regex("""[\dX*\s]+"""))) {
                return true
            }
        }

        return false
    }

    private fun isStatementMetadata(
        value: String
    ): Boolean {
        val text = value.uppercase().trim()

        if (Regex("^BRANCH\\s*:").containsMatchIn(text)) {
            return true
        }

        val metadata = listOf(
            "ATM SERVICE BRANCH",
            "ATMSERVICE BRANCH",
            "ACCOUNT NO",
            "ACCOUNT NUMBER",
            "CUSTOMER ID",
            "IFSC",
            "MICR",
            "AVAILABLE BALANCE",
            "CLOSING BALANCE",
            "OPENING BALANCE",
            "STATEMENT",
            "PAGE"
        )

        return metadata.any {
            text.contains(it)
        }
    }
}
