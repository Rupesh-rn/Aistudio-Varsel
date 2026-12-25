package com.varsel.expensetracker.parser

import com.varsel.expensetracker.category.Category
import com.varsel.expensetracker.category.CategoryRuleEngine
import com.varsel.expensetracker.category.CustomRuleEngine
import com.varsel.expensetracker.category.DescriptionNormalizer
import com.varsel.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IciciBankParserTest {

    private lateinit var iciciBankParser: IciciBankParser

    @Before
    fun setup() {
        val descriptionNormalizer = DescriptionNormalizer()
        val customRuleEngine = CustomRuleEngine(descriptionNormalizer)
        val categoryRuleEngine = CategoryRuleEngine(customRuleEngine)
        val descriptionCleaner = DescriptionCleaner()

        iciciBankParser = IciciBankParser(
            categoryRuleEngine = categoryRuleEngine,
            descriptionCleaner = descriptionCleaner,
            descriptionNormalizer = descriptionNormalizer
        )
    }

    @Test
    fun `test canParse detects ICICI Bank statements`() {
        val sampleStatement = """
            ICICI Bank
            Statement of Transactions in Saving Account no. 123456789012 in INR for the period August 25, 2025 - August 25, 2026
            Your Base Branch: ICICI BANK LIMITED
        """.trimIndent()

        assertTrue(iciciBankParser.canParse(sampleStatement))
    }

    @Test
    fun `test parse ignores bold header line and extracts exact remark note`() {
        val testStatement = """
            ICICI Bank
            Statement of Transactions in Saving Account no. 123456789012 in INR for the period August 25, 2025 - August 25, 2026
            S No. Transaction Date Cheque Number Transaction Remarks Withdrawal Amount (INR) Deposit Amount (INR) Balance (INR)
            1 25.08.2025 Rupesh Kum
            MMT/IMPS/611234567895/Room rent eb bi/Rupesh Kum/BINB001234 12500.00 45000.00
        """.trimIndent()

        val transactions = iciciBankParser.parse(testStatement)
        assertEquals(1, transactions.size)
        assertEquals("Room Rent Eb Bi", transactions[0].description)
        assertEquals("611234567895", transactions[0].referenceNumber)
        assertEquals(12500.00, transactions[0].amount, 0.01)
    }

    @Test
    fun `test multi-page statement continues until end of document`() {
        val multiPageStatement = """
            ICICI Bank
            Statement of Transactions in Saving Account no. 123456789012
            S No. Transaction Date Cheque Number Transaction Remarks Withdrawal Amount (INR) Deposit Amount (INR) Balance (INR)
            1 25.08.2025 Person One
            MMT/IMPS/523700123471/For ticket/Krishnan/IDIB0001234 2000.00 34521.01
            Page 1 of 3

            ICICI Bank Limited
            Statement of Transactions in Saving Account
            S No. Transaction Date Cheque Number Transaction Remarks Withdrawal Amount (INR) Deposit Amount (INR) Balance (INR)
            2 26.08.2025 Person Two
            MMT/IMPS/523700123472/Groceries/Store/IDIB0001234 1500.00 33021.01
            Page 2 of 3

            ICICI Bank Limited
            Statement of Transactions in Saving Account
            S No. Transaction Date Cheque Number Transaction Remarks Withdrawal Amount (INR) Deposit Amount (INR) Balance (INR)
            3 27.08.2025 Person Three
            MMT/IMPS/523700123473/Internet bill/ISP/IDIB0001234 999.00 32022.01
            Page 3 of 3

            Sincerely,
            Team ICICI Bank
            This is a system generated statement. Hence, it does not require any signature.
            Legends for transactions in your Account Statement
        """.trimIndent()

        val transactions = iciciBankParser.parse(multiPageStatement)
        assertEquals(3, transactions.size)
        assertEquals("For Ticket", transactions[0].description)
        assertEquals("Groceries", transactions[1].description)
        assertEquals("Internet Bill", transactions[2].description)

        val summary = iciciBankParser.extractSummary(multiPageStatement, transactions)
        org.junit.Assert.assertNotNull(summary)
        // Earliest row balance is 34521.01 (after 2000 expense -> opening was 36521.01)
        assertEquals(36521.01, summary?.openingBalance ?: 0.0, 0.01)
        // Latest row balance is 32022.01 (available ending balance)
        assertEquals(32022.01, summary?.endingBalance ?: 0.0, 0.01)
        assertEquals(4499.00, summary?.totalDebits ?: 0.0, 0.01)
    }

    @Test
    fun `test Indian Bank statement with payee ICICI ref is not misidentified`() {
        val indianBankText = """
            INDIAN BANK
            STATEMENT OF ACCOUNT
            ACCOUNT ACTIVITY
            DATE TRANSACTION DETAILS DEBITS CREDITS BALANCE
            28 Jul 2026 UPI/123456789/transfer/user@icici - INR 500.00 INR 10000.00
        """.trimIndent()

        // ICICI Bank parser shouldn't claim Indian Bank statements
        // Even if narration contains "@icici"
        val isIcici = iciciBankParser.canParse(indianBankText)
        org.junit.Assert.assertFalse(isIcici)
    }

    @Test
    fun `test parse handles NEFT Salary, Tax Refund with embedded hyphens, and wrapped IMPS notes`() {
        val statement = """
            ICICI Bank
            Statement of Transactions in Saving Account no. 123456789012 in INR for the period January 1, 2026 - January 31, 2026
            S No. Transaction Date Cheque Number Transaction Remarks Withdrawal Amount (INR) Deposit Amount (INR) Balance (INR)
            1 02.01.2026 Person One
            MMT/IMPS/111122223333/For home
            expens/Person One/DEMO0001001 5000.00 25000.00
            2 03.01.2026 NEFT trxn
            NEFT-DEMO000000000001-INCOME TAX
            REFUND 2025-26 REF001//ATTN//INB-
            0000000123456789-DEMO0000T 4000.00 29000.00
            3 04.01.2026 ACME TECHNOLOGY SERVICES INDIA
            NEFT-DEMO000000000002-ACME
            TECHNOLOGY SERVICES INDIA-SALARY CR AUG-
            25-99990000111-DEMO00 50000.00 79000.00
            4 05.01.2026 Trainer Name
            MMT/IMPS/444455556666/NA/Trainer Name/DEMO0002002 1000.00 78000.00
            5 06.01.2026 Self
            BIL/ONL/777788889999/CC Billpay-9999/Self 900.00 77100.00
        """.trimIndent()

        val transactions = iciciBankParser.parse(statement)
        assertEquals(5, transactions.size)

        assertEquals("For Home Expens", transactions[0].description)
        assertEquals("Tax Refund", transactions[1].description)
        assertEquals("Acme Technology Services India Salary Cr Aug 25", transactions[2].description)
        assertEquals(Category.SALARY, transactions[2].category)
        assertEquals("Trainer Name", transactions[3].description)
        assertEquals("CC Billpay-9999", transactions[4].description)
    }
}
