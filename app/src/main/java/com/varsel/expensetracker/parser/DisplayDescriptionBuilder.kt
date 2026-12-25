package com.varsel.expensetracker.parser

import javax.inject.Inject

class DisplayDescriptionBuilder @Inject constructor() {

    fun build(
        fields: TransactionFields,
        fallback: String
    ): String {

        val merchant = fields.merchant
            ?.trim()
            ?.takeIf { it.isNotBlank() && !DescriptionFormatter.isMaskedIdentifier(it) }

        val purpose = fields.purpose
            ?.trim()
            ?.takeIf { it.isNotBlank() && !DescriptionFormatter.isMaskedIdentifier(it) }

        //----------------------------------------------------
        // 1. Prefer a meaningful (non-generic) note / purpose
        //----------------------------------------------------
        if (purpose != null && !DescriptionFormatter.isGenericNote(purpose)) {
            val stripped = DescriptionFormatter.stripPayToPrefix(
                purpose.replace(Regex("""\.+$"""), "").trim()
            )
            val cleaned = DescriptionFormatter.formatTitleCase(stripped)
            if (cleaned.isNotBlank()) return cleaned
        }

        //----------------------------------------------------
        // 2. Fallback to merchant / payee name
        //----------------------------------------------------
        if (merchant != null && !DescriptionFormatter.isGenericNote(merchant)) {
            val cleaned = DescriptionFormatter.formatTitleCase(merchant)
            if (cleaned.isNotBlank()) return cleaned
        }

        //----------------------------------------------------
        // 3. Fallback to readable merchant rescued from UPI VPA
        //----------------------------------------------------
        val vpaMerchant = DescriptionFormatter.extractMerchantFromVpa(fields.upiId)
        if (!vpaMerchant.isNullOrBlank()) {
            return vpaMerchant
        }

        //----------------------------------------------------
        // 4. Fallback to formatted cleaned narration
        //----------------------------------------------------
        val cleanedFallback = DescriptionFormatter.formatTitleCase(fallback)
        if (cleanedFallback.isNotBlank()) return cleanedFallback

        if (merchant != null) {
            return DescriptionFormatter.formatTitleCase(merchant)
        }
        if (purpose != null) {
            return DescriptionFormatter.formatTitleCase(purpose)
        }
        return "Indian Bank Transaction"
    }
}
