package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.domain.model.loan.LoanAccount
import com.varsel.expensetracker.domain.model.loan.LoanPayment
import com.varsel.expensetracker.domain.model.loan.LoanStatus
import com.varsel.expensetracker.domain.model.loan.LoanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LoanPaymentMatcherEngineTest {

    private val engine = LoanPaymentMatcherEngine()
    private val zoneId = ZoneId.systemDefault()

    private fun dateMs(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zoneId).toInstant().toEpochMilli()

    private fun sampleLoan(
        id: Long = 1L,
        name: String = "Home Loan",
        lenderName: String? = "HDFC Bank",
        loanAccountNumber: String? = "HL987654",
        linkedBankAccountId: String? = "acc_1",
        bankAccountLast4: String? = "1234",
        emiAmount: Double = 35000.0,
        matchKeywords: String? = "HDFCLTD, HOMELOAN",
        autoLinkEnabled: Boolean = true
    ) = LoanAccount(
        id = id,
        name = name,
        loanType = LoanType.HOME_LOAN,
        principal = 3000000.0,
        annualInterestRate = 8.5,
        emiAmount = emiAmount,
        totalTenureMonths = 240,
        startDateTimestamp = dateMs(2024, 1, 5),
        status = LoanStatus.ACTIVE,
        linkedBankAccountId = linkedBankAccountId,
        bankAccountLast4 = bankAccountLast4,
        lenderName = lenderName,
        loanAccountNumber = loanAccountNumber,
        matchKeywords = matchKeywords,
        autoLinkEnabled = autoLinkEnabled
    )

    private fun sampleTx(
        id: Long = 10L,
        description: String = "NACH DEBIT HDFCLTD EMI 987654321",
        amount: Double = 35000.0,
        type: TransactionType = TransactionType.EXPENSE,
        dateTimestamp: Long = dateMs(2026, 12, 5),
        accountId: String? = "acc_1",
        accountLast4: String? = "1234",
        transferLinkId: String? = null
    ) = Transaction(
        id = id,
        amount = amount,
        type = type,
        description = description,
        category = "Loans",
        dateTimestamp = dateTimestamp,
        accountId = accountId,
        accountLast4 = accountLast4,
        transferLinkId = transferLinkId
    )

    @Test
    fun `extractStableKeywords strips banking noise words and reference IDs`() {
        val keywords = engine.extractStableKeywords(
            description = "UPI/NEFT AUTO DEBIT HDFCLTD HOMELOAN 1234567890 REF998877",
            rawDescription = null
        )
        assertTrue(keywords.contains("HDFCLTD"))
        assertTrue(keywords.contains("HOMELOAN"))
        assertFalse(keywords.contains("UPI"))
        assertFalse(keywords.contains("NEFT"))
        assertFalse(keywords.contains("AUTO"))
        assertFalse(keywords.contains("DEBIT"))
        assertFalse(keywords.any { it == "1234567890" })
        assertFalse(keywords.any { it == "REF998877" })
    }

    @Test
    fun `mergeLearnedKeywords avoids duplicates and enforces cap`() {
        val existing = "ALPHA, BRAVO, CHARLIE, DELTA, ECHO, FOXTROT, GOLF"
        val (merged, added) = engine.mergeLearnedKeywords(
            existingCsv = existing,
            description = "AUTO DEBIT ALPHA HOTEL INDIA JULIET",
            rawDescription = null
        )
        val parsed = engine.parseKeywords(merged)
        assertEquals(LoanPaymentMatcherEngine.MAX_KEYWORDS, parsed.size)
        assertEquals(1, added.size)
        assertFalse(added.contains("ALPHA"))
    }

    @Test
    fun `findBestMatch returns HIGH confidence for learned keyword exact EMI and linked account`() {
        val loan = sampleLoan()
        val tx = sampleTx(dateTimestamp = dateMs(2026, 12, 2)) // Start of month

        val match = engine.findBestMatchForTransaction(
            transaction = tx,
            activeLoans = listOf(loan),
            allPayments = emptyList(),
            alreadyLinkedTxIds = emptySet()
        )

        assertNotNull(match)
        assertEquals(LoanMatchConfidence.HIGH, match!!.confidence)
        assertEquals(loan.id, match.loan.id)
    }

    @Test
    fun `findBestMatch matches end-of-month deduction to same-month unlinked payment`() {
        val loan = sampleLoan(matchKeywords = null, loanAccountNumber = null)
        val unlinkedPayment = LoanPayment(
            id = 55L,
            loanId = loan.id,
            paymentDateTimestamp = dateMs(2026, 12, 1),
            amount = 35000.0,
            principalComponent = 15000.0,
            interestComponent = 20000.0,
            linkedTransactionId = null
        )
        // Debit deducted on the 29th of the same month
        val tx = sampleTx(
            description = "ACH DEBIT MISCELLANEOUS",
            amount = 35000.0,
            dateTimestamp = dateMs(2026, 12, 29),
            accountId = null,
            accountLast4 = null
        )

        val match = engine.findBestMatchForTransaction(
            transaction = tx,
            activeLoans = listOf(loan),
            allPayments = listOf(unlinkedPayment),
            alreadyLinkedTxIds = emptySet()
        )

        assertNotNull(match)
        assertEquals(LoanMatchConfidence.MEDIUM, match!!.confidence)
        assertEquals(55L, match.matchedUnlinkedPayment?.id)
    }

    @Test
    fun `findBestMatch rejects different bank account even with matching keyword and amount`() {
        val loan = sampleLoan(linkedBankAccountId = "acc_1", bankAccountLast4 = "1234")
        val tx = sampleTx(accountId = "acc_99", accountLast4 = "9999")

        val match = engine.findBestMatchForTransaction(
            transaction = tx,
            activeLoans = listOf(loan),
            allPayments = emptyList(),
            alreadyLinkedTxIds = emptySet()
        )

        assertNull(match)
    }

    @Test
    fun `findBestMatch excludes already linked transactions credits transfers and disabled autoLink`() {
        val loan = sampleLoan()
        val tx = sampleTx(id = 42L)

        assertNull(
            engine.findBestMatchForTransaction(
                transaction = tx,
                activeLoans = listOf(loan),
                allPayments = emptyList(),
                alreadyLinkedTxIds = setOf(42L)
            )
        )
        assertNull(
            engine.findBestMatchForTransaction(
                transaction = tx.copy(type = TransactionType.INCOME),
                activeLoans = listOf(loan),
                allPayments = emptyList(),
                alreadyLinkedTxIds = emptySet()
            )
        )
        assertNull(
            engine.findBestMatchForTransaction(
                transaction = tx.copy(transferLinkId = "xfer_1"),
                activeLoans = listOf(loan),
                allPayments = emptyList(),
                alreadyLinkedTxIds = emptySet()
            )
        )
        assertNull(
            engine.findBestMatchForTransaction(
                transaction = tx,
                activeLoans = listOf(loan.copy(autoLinkEnabled = false)),
                allPayments = emptyList(),
                alreadyLinkedTxIds = emptySet()
            )
        )
    }

    @Test
    fun `findBestMatch classifies near-EMI loan account number match as HIGH`() {
        val loan = sampleLoan(matchKeywords = null, loanAccountNumber = "HL987654", emiAmount = 35000.0)
        val tx = sampleTx(
            description = "NACH DEBIT REF HL-987654",
            amount = 35200.0, // within 2%
            accountId = null,
            accountLast4 = null
        )

        val match = engine.findBestMatchForTransaction(
            transaction = tx,
            activeLoans = listOf(loan),
            allPayments = emptyList(),
            alreadyLinkedTxIds = emptySet()
        )

        assertNotNull(match)
        assertEquals(LoanMatchConfidence.HIGH, match!!.confidence)
    }

    @Test
    fun `rankCandidateTransactions orders best match first`() {
        val loan = sampleLoan()
        val lowTx = sampleTx(id = 1L, description = "GROCERY STORE", amount = 450.0, dateTimestamp = dateMs(2026, 12, 20))
        val bestTx = sampleTx(id = 2L, description = "NACH HDFCLTD HOMELOAN", amount = 35000.0, dateTimestamp = dateMs(2026, 12, 5))

        val ranked = engine.rankCandidateTransactions(
            loan = loan,
            transactions = listOf(lowTx, bestTx),
            alreadyLinkedTxIds = emptySet()
        )

        assertEquals(2, ranked.size)
        assertEquals(2L, ranked.first().transaction.id)
        assertEquals(LoanMatchConfidence.HIGH, ranked.first().confidence)
        assertNull(ranked.last().confidence)
    }
}
