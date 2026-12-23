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

        val regex = Regex("\\b${Regex.escape(pattern)}\\b")
        return regex.containsMatchIn(descUpper) ||
            (rawUpper.isNotBlank() && regex.containsMatchIn(rawUpper)) ||
            descUpper.contains(pattern) ||
            (rawUpper.isNotBlank() && rawUpper.contains(pattern))
    }

    fun isUncategorized(category: String): Boolean {
        val normalized = category.trim()
        return normalized.isBlank() ||
            normalized.equals("Uncategorized", ignoreCase = true) ||
            normalized.equals("Uncategorised", ignoreCase = true)
    }

    fun buildUpdatePlan(
        transactions: List<TransactionEntity>,
        rules: List<CustomRuleEntity>
    ): RuleUpdatePlan {
        if (transactions.isEmpty() || rules.isEmpty()) {
            return RuleUpdatePlan(emptyList(), emptyList())
        }

        val allUpdates = mutableListOf<TransactionEntity>()
        val uncategorizedOnly = mutableListOf<TransactionEntity>()

        for (tx in transactions) {
            val matchedRule = rules.firstOrNull { matches(tx, it) } ?: continue
            val targetCategory = matchedRule.categoryName.trim().ifBlank { tx.category }
            val targetDescription = matchedRule.displayDescription.trim().ifBlank { tx.description }

            val needsUpdate = !tx.category.equals(targetCategory, ignoreCase = true) ||
                tx.description != targetDescription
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
