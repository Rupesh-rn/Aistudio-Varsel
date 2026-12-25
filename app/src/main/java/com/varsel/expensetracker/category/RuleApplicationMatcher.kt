package com.varsel.expensetracker.category

import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity

/**
 * Pure helper for matching Smart Rules against existing transactions
 * and producing safe batch updates that only touch description and category.
 */
object RuleApplicationMatcher {

    data class RuleUpdatePlan(
        val allUpdates: List<TransactionEntity>,
        val uncategorizedOnlyUpdates: List<TransactionEntity>
    )

    fun matches(transaction: TransactionEntity, rule: CustomRuleEntity): Boolean {
        val pattern = rule.pattern.trim().uppercase()
        if (pattern.isBlank()) return false

        val descUpper = transaction.description.uppercase()
        val rawUpper = transaction.rawDescription?.uppercase().orEmpty()

        // Use alphanumeric boundaries so punctuation and underscores delimit words,
        // while preventing partial substring matches (e.g. "EGG" will not match "VEGGIES" or "EGGS").
        val regex = Regex("(?<![A-Z0-9])${Regex.escape(pattern)}(?![A-Z0-9])")
        return regex.containsMatchIn(descUpper) ||
            (rawUpper.isNotBlank() && regex.containsMatchIn(rawUpper))
    }

    fun isUncategorized(category: String): Boolean {
        val normalized = category.trim()
        return normalized.isBlank() ||
            normalized.equals("Uncategorized", ignoreCase = true) ||
            normalized.equals("Uncategorised", ignoreCase = true)
    }

    fun buildUpdatePlan(
        transactions: List<TransactionEntity>,
        rules: List<CustomRuleEntity>,
        updateDescriptions: Boolean = false
    ): RuleUpdatePlan {
        if (transactions.isEmpty() || rules.isEmpty()) {
            return RuleUpdatePlan(emptyList(), emptyList())
        }

        val allUpdates = mutableListOf<TransactionEntity>()
        val uncategorizedOnly = mutableListOf<TransactionEntity>()

        for (tx in transactions) {
            val matchedRule = rules.firstOrNull { matches(tx, it) } ?: continue
            val targetCategory = matchedRule.categoryName.trim().ifBlank { tx.category }
            val targetDescription = if (updateDescriptions) {
                matchedRule.displayDescription.trim().ifBlank { tx.description }
            } else {
                tx.description
            }

            val needsUpdate = !tx.category.equals(targetCategory, ignoreCase = true) ||
                (updateDescriptions && tx.description != targetDescription)
            if (!needsUpdate) continue

            val updated = tx.copy(
                description = targetDescription,
                category = targetCategory
            )
            allUpdates.add(updated)
            if (isUncategorized(tx.category)) {
                uncategorizedOnly.add(updated)
            }
        }

        return RuleUpdatePlan(
            allUpdates = allUpdates,
            uncategorizedOnlyUpdates = uncategorizedOnly
        )
    }
}
