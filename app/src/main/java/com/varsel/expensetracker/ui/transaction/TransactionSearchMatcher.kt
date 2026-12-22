package com.varsel.expensetracker.ui.transaction

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.util.BankInfoHelper
import kotlin.math.abs

/**
 * Centralized search predicate for the Transactions screen.
 * Matches description, category, reference number, amount, and resolved bank names
 * (raw bank name, snapshot-mapped bank name, homepage short abbreviation, and full official name).
 */
internal object TransactionSearchMatcher {

    fun matches(
        transaction: Transaction,
        rawQuery: String,
        accountBankMap: Map<String, String> = emptyMap()
    ): Boolean {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return true

        val cleanAmountQuery = query.replace("₹", "").replace(",", "").trim()
        val amountDouble = cleanAmountQuery.toDoubleOrNull()
        val amountFormatted = "%.2f".format(transaction.amount)
        val amountIntStr = transaction.amount.toLong().toString()
        val amountStr = transaction.amount.toString()

        if (transaction.description.lowercase().contains(query)) return true
        if (transaction.category.lowercase().contains(query)) return true
        if (transaction.notes?.lowercase()?.contains(query) == true) return true
        if (transaction.referenceNumber?.lowercase()?.contains(query) == true) return true

        if (cleanAmountQuery.isNotEmpty() && (
                amountFormatted.contains(cleanAmountQuery) ||
                    amountIntStr.contains(cleanAmountQuery) ||
                    amountStr.contains(cleanAmountQuery) ||
                    (amountDouble != null && abs(transaction.amount - amountDouble) < 0.01)
                )
        ) {
            return true
        }

        // Bank name matching: raw value, snapshot-resolved short abbreviation, and full official name
        val explicitBank = transaction.bankName?.trim().orEmpty()
        val hasRealExplicitBank = explicitBank.isNotBlank() &&
            !explicitBank.equals("Bank Account", ignoreCase = true) &&
            !explicitBank.equals("Bank Statement", ignoreCase = true)

        if (hasRealExplicitBank && explicitBank.lowercase().contains(query)) {
            return true
        }

        val resolvedShort = BankInfoHelper.resolveBankShortName(transaction, accountBankMap)
        val hasResolvedBank = resolvedShort.isNotBlank() && !resolvedShort.equals("Bank", ignoreCase = true)

        if (hasResolvedBank) {
            if (resolvedShort.lowercase().contains(query)) return true

            val resolvedFull = BankInfoHelper.getBankFullName(resolvedShort)
            if (resolvedFull.lowercase().contains(query)) return true
        }

        if (hasRealExplicitBank) {
            val explicitFull = BankInfoHelper.getBankFullName(explicitBank)
            if (explicitFull.lowercase().contains(query)) return true
        }

        return false
    }

    /**
     * Merges bank names from explicit account snapshots with any bank names already
     * recorded on transactions for the same accountId / accountLast4.
     */
    fun enrichAccountBankMap(
        baseMap: Map<String, String>,
        transactions: List<Transaction>
    ): Map<String, String> {
        val merged = mutableMapOf<String, String>()
        merged.putAll(baseMap)
        transactions.forEach { tx ->
            val bank = tx.bankName?.trim()?.takeIf {
                it.isNotBlank() &&
                    !it.equals("Bank Account", ignoreCase = true) &&
                    !it.equals("Bank Statement", ignoreCase = true)
            }
            if (bank != null) {
                tx.accountId?.takeIf { it.isNotBlank() }?.let { merged.putIfAbsent(it, bank) }
                tx.accountLast4?.takeIf { it.isNotBlank() }?.let { merged.putIfAbsent(it, bank) }
            }
        }
        return merged
    }
}
