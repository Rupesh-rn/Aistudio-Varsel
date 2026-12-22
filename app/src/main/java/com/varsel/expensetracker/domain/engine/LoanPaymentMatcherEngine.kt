package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.domain.model.loan.LoanAccount
import com.varsel.expensetracker.domain.model.loan.LoanPayment
import com.varsel.expensetracker.domain.model.loan.LoanStatus
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max

enum class LoanMatchConfidence {
    HIGH,
    MEDIUM
}

data class LoanTransactionMatch(
    val loan: LoanAccount,
    val matchedUnlinkedPayment: LoanPayment? = null,
    val confidence: LoanMatchConfidence,
    val score: Int,
    val reason: String
)

data class LoanCandidateTransaction(
    val transaction: Transaction,
    val confidence: LoanMatchConfidence? = null,
    val score: Int = 0,
    val reason: String? = null
)

@Singleton
class LoanPaymentMatcherEngine @Inject constructor() {

    private val zoneId: ZoneId = ZoneId.systemDefault()

    private val noiseWords = setOf(
        "UPI", "NEFT", "IMPS", "RTGS", "DEBIT", "CREDIT", "POS", "ATM",
        "REF", "TXN", "TRN", "PAYMENT", "PAID", "FROM", "BANK", "ACCOUNT",
        "ACCT", "ACC", "TRANSFER", "AUTO", "MANDATE", "THE", "AND", "FOR",
        "WITH", "INWARD", "OUTWARD", "VALUE", "DATE", "MONTH", "YEAR",
        "HTTP", "HTTPS", "WWW", "COM", "INR", "MOB", "NET", "ONLINE",
        "BILL", "PAY", "TRF", "DEP", "WDL", "CHQ", "CASH", "SELF"
    )

    private val loanHintTerms = listOf(
        "EMI", "ACH", "NACH", "ECS", "LOAN", "INSTALLMENT", "INSTALMENT", "EQUATED"
    )

    fun parseKeywords(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(',', ';', '\n')
            .map { it.trim().uppercase() }
            .filter { it.length >= 2 }
            .distinct()
    }

    fun formatKeywords(keywords: List<String>): String? {
        val cleaned = keywords
            .map { it.trim().uppercase() }
            .filter { it.length >= 2 }
            .distinct()
            .take(MAX_KEYWORDS)
        return cleaned.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    /**
     * Extracts stable lender/merchant identifier tokens from a transaction description,
     * stripping generic banking prefixes and changing reference numbers.
     */
    fun extractStableKeywords(
        description: String?,
        rawDescription: String? = null
    ): List<String> {
        val combined = listOfNotNull(description, rawDescription)
            .joinToString(" ")
            .uppercase()

        if (combined.isBlank()) return emptyList()

        val tokens = combined
            .split(Regex("[^A-Z0-9]+"))
            .map { it.trim() }
            .filter { token ->
                if (token.length < 3) return@filter false
                if (token in noiseWords) return@filter false
                if (token.length > 18) return@filter false
                val digitCount = token.count { it.isDigit() }
                // Exclude pure numbers or transaction reference IDs dominated by digits
                if (digitCount.toDouble() / token.length > 0.45) return@filter false
                true
            }
            .distinct()

        return tokens
            .sortedWith(
                compareByDescending<String> { it.length in 4..14 }
                    .thenByDescending { token -> token.all { it.isLetter() } }
            )
            .take(MAX_LEARNED_PER_TX)
    }

    /**
     * Merges newly learned keywords into an existing CSV string.
     * Returns pair of (mergedCsvOrNull, newlyAddedKeywords).
     */
    fun mergeLearnedKeywords(
        existingCsv: String?,
        description: String?,
        rawDescription: String? = null
    ): Pair<String?, List<String>> {
        val existing = parseKeywords(existingCsv)
        val extracted = extractStableKeywords(description, rawDescription)
        val newlyAdded = extracted.filter { candidate ->
            existing.none { it.equals(candidate, ignoreCase = true) }
        }
        val merged = (existing + newlyAdded).take(MAX_KEYWORDS)
        return formatKeywords(merged) to newlyAdded.take((MAX_KEYWORDS - existing.size).coerceAtLeast(0))
    }

    /**
     * Finds the best active loan match for a debit transaction (used during statement import).
     * Matches start, mid, or end-of-month deductions within the same calendar month cycle.
     */
    fun findBestMatchForTransaction(
        transaction: Transaction,
        activeLoans: List<LoanAccount>,
        allPayments: List<LoanPayment>,
        alreadyLinkedTxIds: Set<Long>,
        ignoreAutoLinkFlag: Boolean = false
    ): LoanTransactionMatch? {
        if (transaction.type != TransactionType.EXPENSE && transaction.type != TransactionType.DEBIT) {
            return null
        }
        if (transaction.transferLinkId != null) return null
        if (transaction.id > 0L && transaction.id in alreadyLinkedTxIds) return null

        val txYearMonth = toYearMonth(transaction.dateTimestamp)
        val normalizedDesc = normalize(
            listOfNotNull(transaction.description, transaction.rawDescription).joinToString(" ")
        )

        var bestMatch: LoanTransactionMatch? = null

        for (loan in activeLoans) {
            if (loan.status != LoanStatus.ACTIVE) continue
            if (!ignoreAutoLinkFlag && !loan.autoLinkEnabled) continue

            val unlinkedSameMonthPayment = allPayments.firstOrNull { pay ->
                pay.loanId == loan.id &&
                    pay.linkedTransactionId == null &&
                    toYearMonth(pay.paymentDateTimestamp) == txYearMonth
            }

            val evaluation = evaluateMatch(
                loan = loan,
                transaction = transaction,
                normalizedDesc = normalizedDesc,
                targetAmount = unlinkedSameMonthPayment?.amount ?: loan.emiAmount,
                unlinkedSameMonthPayment = unlinkedSameMonthPayment
            ) ?: continue

            if (bestMatch == null || evaluation.score > bestMatch.score) {
                bestMatch = evaluation
            }
        }

        return bestMatch
    }

    /**
     * Ranks unlinked debit transactions as candidates for manual linking to a loan or payment.
     */
    fun rankCandidateTransactions(
        loan: LoanAccount,
        transactions: List<Transaction>,
        alreadyLinkedTxIds: Set<Long>,
        targetAmount: Double? = null,
        targetDateTimestamp: Long? = null
    ): List<LoanCandidateTransaction> {
        val targetYm = targetDateTimestamp?.let { toYearMonth(it) }
        val amountToMatch = targetAmount?.takeIf { it > 0.0 } ?: loan.emiAmount

        return transactions
            .asSequence()
            .filter { tx ->
                (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.DEBIT) &&
                    tx.transferLinkId == null &&
                    tx.id !in alreadyLinkedTxIds
            }
            .map { tx ->
                val normalizedDesc = normalize(
                    listOfNotNull(tx.description, tx.rawDescription).joinToString(" ")
                )
                val dummyPayment = if (targetYm != null && toYearMonth(tx.dateTimestamp) == targetYm) {
                    LoanPayment(
                        loanId = loan.id,
                        paymentDateTimestamp = targetDateTimestamp,
                        amount = amountToMatch,
                        principalComponent = 0.0,
                        interestComponent = 0.0
                    )
                } else null

                val match = evaluateMatch(
                    loan = loan,
                    transaction = tx,
                    normalizedDesc = normalizedDesc,
                    targetAmount = amountToMatch,
                    unlinkedSameMonthPayment = dummyPayment
                )

                val sameMonthBoost = if (targetYm != null && toYearMonth(tx.dateTimestamp) == targetYm) 8 else 0

                LoanCandidateTransaction(
                    transaction = tx,
                    confidence = match?.confidence,
                    score = (match?.score ?: 0) + sameMonthBoost,
                    reason = match?.reason
                )
            }
            .sortedWith(
                compareByDescending<LoanCandidateTransaction> { it.score }
                    .thenByDescending { it.transaction.dateTimestamp }
            )
            .toList()
    }

    private fun evaluateMatch(
        loan: LoanAccount,
        transaction: Transaction,
        normalizedDesc: String,
        targetAmount: Double,
        unlinkedSameMonthPayment: LoanPayment?
    ): LoanTransactionMatch? {
        if (targetAmount <= 0.0) return null

        // 1. Account compatibility check
        val hasLoanAccountInfo = !loan.linkedBankAccountId.isNullOrBlank() || !loan.bankAccountLast4.isNullOrBlank()
        val hasTxAccountInfo = !transaction.accountId.isNullOrBlank() || !transaction.accountLast4.isNullOrBlank()
        var accountMatched = false

        if (hasLoanAccountInfo && hasTxAccountInfo) {
            val idMatch = !loan.linkedBankAccountId.isNullOrBlank() &&
                !transaction.accountId.isNullOrBlank() &&
                loan.linkedBankAccountId == transaction.accountId
            val last4Match = !loan.bankAccountLast4.isNullOrBlank() &&
                !transaction.accountLast4.isNullOrBlank() &&
                loan.bankAccountLast4 == transaction.accountLast4
            if (!idMatch && !last4Match) {
                return null
            }
            accountMatched = true
        }

        // 2. Keyword / Identifier matching
        val learnedKeywords = parseKeywords(loan.matchKeywords)
        val matchedLearnedKeyword = learnedKeywords.firstOrNull { kw ->
            normalizedDesc.contains(normalize(kw))
        }

        val cleanedLoanAcctNo = loan.loanAccountNumber
            ?.uppercase()
            ?.replace(Regex("[^A-Z0-9]"), "")
            ?.takeIf { it.length >= 4 }
        val normalizedDescCompact = normalizedDesc.replace(" ", "")
        val matchedLoanAccountNo = cleanedLoanAcctNo != null && normalizedDescCompact.contains(cleanedLoanAcctNo)

        val lenderTokens = extractTokensForComparison(loan.lenderName)
        val nameTokens = extractTokensForComparison(loan.name)
        val matchedLenderOrName = (lenderTokens + nameTokens).firstOrNull { tok ->
            normalizedDesc.contains(tok)
        }

        val matchedLoanHint = loanHintTerms.firstOrNull { hint ->
            normalizedDesc.contains(hint)
        }

        // 3. Amount matching
        val amountDiff = abs(transaction.amount - targetAmount)
        val isExactAmount = amountDiff < 0.01
        val nearTolerance = max(10.0, targetAmount * 0.02)
        val isNearAmount = amountDiff <= nearTolerance

        val hasStrongKeywordMatch = matchedLearnedKeyword != null || matchedLoanAccountNo
        val hasSoftTextMatch = matchedLenderOrName != null

        var score = 0
        val reasons = mutableListOf<String>()

        if (matchedLoanAccountNo) {
            score += 50
            reasons.add("Loan # match")
        } else if (matchedLearnedKeyword != null) {
            score += 45
            reasons.add("Keyword '$matchedLearnedKeyword'")
        } else if (matchedLenderOrName != null) {
            score += 25
            reasons.add("Matched '$matchedLenderOrName'")
        }

        if (matchedLoanHint != null) {
            score += 10
            if (reasons.isEmpty()) reasons.add("Loan hint '$matchedLoanHint'")
        }

        when {
            isExactAmount -> {
                score += 35
                reasons.add("Exact EMI")
            }
            isNearAmount -> {
                score += 25
                reasons.add("Near EMI")
            }
        }

        if (accountMatched) {
            score += 20
            val acctLabel = transaction.accountLast4?.let { "Acct ••••$it" } ?: "Linked account"
            reasons.add(acctLabel)
        }

        if (unlinkedSameMonthPayment != null) {
            score += 15
        }

        val confidence = when {
            matchedLoanAccountNo && isNearAmount -> LoanMatchConfidence.HIGH
            (hasStrongKeywordMatch || (hasSoftTextMatch && accountMatched)) && isNearAmount && score >= 65 -> LoanMatchConfidence.HIGH
            isNearAmount && (accountMatched || matchedLoanHint != null || unlinkedSameMonthPayment != null) && score >= 45 -> LoanMatchConfidence.MEDIUM
            hasStrongKeywordMatch && score >= 45 -> LoanMatchConfidence.MEDIUM
            else -> return null
        }

        return LoanTransactionMatch(
            loan = loan,
            matchedUnlinkedPayment = unlinkedSameMonthPayment,
            confidence = confidence,
            score = score,
            reason = reasons.distinct().joinToString(" • ").ifBlank { "Possible loan payment" }
        )
    }

    private fun extractTokensForComparison(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return value.uppercase()
            .split(Regex("[^A-Z0-9]+"))
            .filter { it.length >= 3 && it !in noiseWords }
            .distinct()
    }

    private fun normalize(text: String): String {
        return text.uppercase()
            .replace(Regex("[^A-Z0-9]+"), " ")
            .trim()
    }

    private fun toYearMonth(timestamp: Long): YearMonth {
        return Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate().let {
            YearMonth.of(it.year, it.month)
        }
    }

    companion object {
        const val MAX_KEYWORDS = 8
        const val MAX_LEARNED_PER_TX = 3
    }
}
