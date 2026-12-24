package com.varsel.expensetracker.domain.model

/**
 * 50/30/20 budgeting framework buckets used by the Reports → Insights tab.
 *
 * Categories store an optional explicit override in `categories.spendingBucket`.
 * When null, [resolve] infers a sensible default from the category name and keywords
 * while leaving "Uncategorized" (and unknown custom categories) unassigned so the user
 * is prompted to classify them cleanly.
 */
enum class SpendingBucket(
    val label: String,
    val singularLabel: String,
    val targetPct: Double,
    val shortHint: String
) {
    NEED(
        label = "Needs",
        singularLabel = "Need",
        targetPct = 50.0,
        shortHint = "Essentials: rent, groceries, bills, health"
    ),
    WANT(
        label = "Wants",
        singularLabel = "Want",
        targetPct = 30.0,
        shortHint = "Lifestyle: dining, shopping, travel, fun"
    ),
    SAVINGS(
        label = "Savings",
        singularLabel = "Savings",
        targetPct = 20.0,
        shortHint = "SIPs, investments, emergency fund, surplus"
    );

    companion object {
        fun fromStorage(raw: String?): SpendingBucket? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }

        /**
         * Resolves the effective [SpendingBucket] for a category, returning `null`
         * when it has no explicit tag and cannot be inferred safely.
         */
        fun resolve(
            explicitBucket: String?,
            categoryName: String,
            keywords: String = ""
        ): SpendingBucket? {
            fromStorage(explicitBucket)?.let { return it }
            return inferDefault(categoryName = categoryName, keywords = keywords)
        }

        fun inferDefault(
            categoryName: String,
            keywords: String = ""
        ): SpendingBucket? {
            val nameNorm = categoryName.trim().lowercase()
            if (nameNorm.isBlank() || nameNorm == "uncategorized" || nameNorm == "unassigned") {
                return null
            }

            inferFromText(nameNorm)?.let { return it }

            val keywordsNorm = keywords.trim().lowercase()
            if (keywordsNorm.isNotBlank()) {
                inferFromText(keywordsNorm)?.let { return it }
            }

            return null
        }

        private fun inferFromText(text: String): SpendingBucket? {
            if (SAVINGS_TOKENS.any { text.contains(it) }) return SAVINGS
            if (NEED_TOKENS.any { text.contains(it) }) return NEED
            if (WANT_TOKENS.any { text.contains(it) }) return WANT
            return null
        }

        private val SAVINGS_TOKENS = listOf(
            "saving", "sip", "mutual fund", "invest", "ppf", "epf", "nps",
            "fixed deposit", "recurring deposit", "emergency fund", "wealth",
            "equity", "stock", "elss", "bond", "retirement", "goal", "fd", "rd",
            "zerodha", "groww", "gold"
        )

        private val NEED_TOKENS = listOf(
            "housing", "rent", "lease", "maintenance", "society",
            "grocer", "supermarket", "dmart", "bigbasket", "produce", "milk",
            "utilit", "electric", "water", "gas bill", "broadband", "wifi", "internet",
            "mobile", "phone", "recharge", "bill", "airtel", "jio",
            "fuel", "petrol", "diesel", "transport", "commute", "metro", "toll", "parking",
            "health", "medical", "medicine", "pharmacy", "hospital", "clinic", "doctor", "apollo",
            "insurance", "emi", "loan", "education", "school", "tuition", "college",
            "tax", "childcare", "maid", "domestic"
        )

        private val WANT_TOKENS = listOf(
            "dining", "food", "restaurant", "cafe", "coffee", "tea", "swiggy", "zomato", "bakery", "pizza",
            "shopping", "amazon", "flipkart", "cloth", "apparel", "fashion", "footwear", "mall", "gadget",
            "entertain", "movie", "cinema", "theatre", "netflix", "spotify", "ott", "steam", "game", "subscription",
            "travel", "trip", "vacation", "holiday", "flight", "hotel", "resort",
            "gift", "hobby", "gym", "fitness", "salon", "spa", "beauty", "personal care",
            "party", "bar", "pub", "luxury", "misc", "other"
        )
    }
}
