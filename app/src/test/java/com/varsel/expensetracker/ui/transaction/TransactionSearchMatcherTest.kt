package com.varsel.expensetracker.ui.transaction

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSearchMatcherTest {

    private fun sampleTx(
        description: String = "UPI Coffee Shop",
        category: String = "Dining & Food",
        amount: Double = 450.50,
        referenceNumber: String? = "UTR123456",
        bankName: String? = null,
        accountId: String? = null,
        accountLast4: String? = null
    ) = Transaction(
        id = 1L,
        amount = amount,
        type = TransactionType.EXPENSE,
        description = description,
        category = category,
        dateTimestamp = 1700000000000L,
        referenceNumber = referenceNumber,
        bankName = bankName,
        accountId = accountId,
        accountLast4 = accountLast4
    )

    @Test
    fun `matches explicit full bank name and homepage short abbreviation`() {
        val indianBankTx = sampleTx(bankName = "Indian Bank")
        assertTrue(TransactionSearchMatcher.matches(indianBankTx, "indian bank"))
        assertTrue(TransactionSearchMatcher.matches(indianBankTx, "Indian"))
        assertTrue(TransactionSearchMatcher.matches(indianBankTx, "IB"))
        assertTrue(TransactionSearchMatcher.matches(indianBankTx, "ib"))
        assertFalse(TransactionSearchMatcher.matches(indianBankTx, "HDFC"))

        val hdfcTx = sampleTx(bankName = "HDFC")
        assertTrue(TransactionSearchMatcher.matches(hdfcTx, "hdfc bank"))
        assertTrue(TransactionSearchMatcher.matches(hdfcTx, "HDFC"))
    }

    @Test
    fun `matches bank name and short form resolved via accountBankMap`() {
        val txWithoutBank = sampleTx(accountId = "acc_sbi_01", accountLast4 = "4321")
        val accountMap = mapOf("acc_sbi_01" to "State Bank of India")

        assertTrue(TransactionSearchMatcher.matches(txWithoutBank, "SBI", accountMap))
        assertTrue(TransactionSearchMatcher.matches(txWithoutBank, "State Bank", accountMap))
        assertFalse(TransactionSearchMatcher.matches(txWithoutBank, "ICICI", accountMap))
    }

    @Test
    fun `enrichAccountBankMap learns bank names from sibling transactions`() {
        val known = sampleTx(bankName = "ICICI Bank", accountId = "acc_icici", accountLast4 = "9988")
        val missing = sampleTx(accountId = "acc_icici", accountLast4 = "9988")

        val enriched = TransactionSearchMatcher.enrichAccountBankMap(emptyMap(), listOf(known, missing))
        assertTrue(TransactionSearchMatcher.matches(missing, "ICICI", enriched))
        assertTrue(TransactionSearchMatcher.matches(missing, "icici bank", enriched))
    }

    @Test
    fun `does not falsely match generic bank query when transaction has no bank`() {
        val manualTx = sampleTx(description = "Cash Lunch", category = "Dining & Food", bankName = null)
        assertFalse(TransactionSearchMatcher.matches(manualTx, "bank"))
        assertTrue(TransactionSearchMatcher.matches(manualTx, "lunch"))
        assertTrue(TransactionSearchMatcher.matches(manualTx, "450.50"))
        assertTrue(TransactionSearchMatcher.matches(manualTx, "dining"))
        assertTrue(TransactionSearchMatcher.matches(manualTx, "utr123"))
    }
}
