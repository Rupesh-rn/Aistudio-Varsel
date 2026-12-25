package com.varsel.expensetracker.parser

import com.varsel.expensetracker.category.CategoryRuleEngine
import com.varsel.expensetracker.category.CustomRuleEngine
import com.varsel.expensetracker.category.DescriptionNormalizer
import com.varsel.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IndianBankParserTest {

    private lateinit var indianBankParser: IndianBankParser

    @Before
    fun setup() {
        val statementEndDetector = StatementEndDetector()
        val blockBuilder = TransactionBlockBuilder(statementEndDetector)
        val merchantExtractor = MerchantExtractor()
        val descriptionCleaner = DescriptionCleaner()
        val slashTokenizer = SlashTokenizer()
        val tokenNormalizer = TokenNormalizer()
        val fieldInterpreter = FieldInterpreter()
        val amountInterpreter = AmountInterpreter()
        val parserRuleEngine = ParserRuleEngine()
        val parserConfidenceEngine = ParserConfidenceEngine(parserRuleEngine)
        val displayDescriptionBuilder = DisplayDescriptionBuilder()
        val descriptionNormalizer = DescriptionNormalizer()
        val customRuleEngine = CustomRuleEngine(descriptionNormalizer)
        val categoryRuleEngine = CategoryRuleEngine(customRuleEngine)

        indianBankParser = IndianBankParser(
            blockBuilder = blockBuilder,
            merchantExtractor = merchantExtractor,
            descriptionCleaner = descriptionCleaner,
            slashTokenizer = slashTokenizer,
            tokenNormalizer = tokenNormalizer,
            fieldInterpreter = fieldInterpreter,
            amountInterpreter = amountInterpreter,
            parserConfidenceEngine = parserConfidenceEngine,
            displayDescriptionBuilder = displayDescriptionBuilder,
            categoryRuleEngine = categoryRuleEngine
        )
    }

    @Test
    fun `test canParse detects modern Indian Bank statement`() {
        val modernStatement = """
            INDIAN BANK
            ACCOUNT STATEMENT
            ACCOUNT ACTIVITY
            DATE TRANSACTION DETAILS DEBITS CREDITS BALANCE
            28 Jul 2026 UPI/123456789012/Grocery Store INR 550.00 - INR 12500.00
        """.trimIndent()

        assertTrue(indianBankParser.canParse(modernStatement))
    }

    @Test
    fun `test canParse detects legacy Indian Bank statement with numeric dates`() {
        val legacyStatement = """
            INDIAN BANK
            STATEMENT OF ACCOUNT
            Branch: CHENNAI MAIN (IDIB000M001)
            DATE PARTICULARS WITHDRAWAL DEPOSIT BALANCE
            12/04/2024 ELECTRICITY BILL PAYMENT 1200.00 45000.00
        """.trimIndent()

        assertTrue(indianBankParser.canParse(legacyStatement))
    }

    @Test
    fun `test canParse strictly rejects competitor bank statements`() {
        val sbiStatement = """
            STATE BANK OF INDIA
            ACCOUNT STATEMENT
            DATE PARTICULARS WITHDRAWAL DEPOSIT BALANCE
            12/04/2024 UPI/TRANSFER 500.00 10000.00
        """.trimIndent()

        assertFalse(indianBankParser.canParse(sbiStatement))

        val iciciStatement = """
            ICICI BANK
            Statement of Transactions
            DATE TRANSACTION REMARKS WITHDRAWAL AMOUNT (INR) DEPOSIT AMOUNT (INR) BALANCE (INR)
            12/04/2024 UPI/TRANSFER 500.00 10000.00
        """.trimIndent()

        assertFalse(indianBankParser.canParse(iciciStatement))
    }

    @Test
    fun `test parse extracts transactions from legacy Indian Bank statement`() {
        val legacyStatement = """
            INDIAN BANK
            STATEMENT OF ACCOUNT
            Branch: CHENNAI MAIN (IDIB000M001)
            DATE PARTICULARS WITHDRAWAL DEPOSIT BALANCE
            12/04/2024 ELECTRICITY BILL PAYMENT 1200.00 45000.00
            15/04/2024 SALARY CREDIT 35000.00 80000.00 CR
        """.trimIndent()

        val transactions = indianBankParser.parse(legacyStatement)
        assertEquals(2, transactions.size)

        assertEquals(1200.00, transactions[0].amount, 0.01)
        assertEquals(TransactionType.EXPENSE, transactions[0].type)
        assertEquals("Indian Bank", transactions[0].bankName)

        assertEquals(35000.00, transactions[1].amount, 0.01)
        assertEquals(TransactionType.INCOME, transactions[1].type)
        assertEquals("Indian Bank", transactions[1].bankName)
    }

    @Test
    fun `test parse extracts dummy Indian Bank statement layouts and wrapped lines accurately`() {
        val statement = """
            INDIAN BANK
            ACCOUNT STATEMENT
            ACCOUNT ACTIVITY
            DATE TRANSACTION DETAILS DEBITS CREDITS BALANCE
            01 Jan 2026 UPI - INR 500.00 INR 10,000.00
            RVSL/11112222333344
            555 /BRANCH : ATM
            SERVICE BRANCH
            02 Jan 2026 DEMO0001001/ALICE INR 100.00 - INR 9,900.00
            VENDOR
            /XXXXX00001/merchant.00
            00000001/222233334444/Pay to
            BharatPe Merc /BRANCH :
            ATM SERVICE BRANCH
            03 Jan 2026 TEST0002002/Demo INR 750.00 - INR 9,150.00
            Railways /XXXXX
            /demo@sbi/333344445555/UPI/BRANCH : ATM
            SERVICE BRANCH
            04 Jan 2026 TRANSFER FROM - INR 1,000.00 INR 10,150.00
            90000000099
            /IMPS/P2A/444455556666/
            /For min bal/BOB
            SAMPLE/BR
            ANCH : ATM SERVICE BRANCH
            05 Jan 2026 DEMO0003003/SNACK CORNER INR 150.00 - INR 10,000.00
            /XXXXX00001/demo1@okdemo/UPI/555566
            667777/snacks
            /BRANCH : ATM SERVICE
            BRANCH
        """.trimIndent()

        val transactions = indianBankParser.parse(statement)
        assertEquals(5, transactions.size)

        // 1. UPI RVSL reversal
        assertEquals("UPI Reversal", transactions[0].description)
        assertEquals("11112222333344555", transactions[0].referenceNumber)

        // 2. Generic "Pay to BharatPe Merc" falls back to payee name
        assertEquals("Alice Vendor", transactions[1].description)

        // 3. Generic "UPI" falls back to "Demo Railways"
        assertEquals("Demo Railways", transactions[2].description)

        // 4. IMPS/P2A middle note before sender name
        assertEquals("For Min Bal", transactions[3].description)
        assertEquals("444455556666", transactions[3].referenceNumber)

        // 5. UPI last-token meaningful note with wrapped BRANCH stripped
        assertEquals("Snacks", transactions[4].description)
    }

    @Test
    fun `test parse guards against boilerplate notes overwriting merchant or sender names`() {
        val statement = """
            INDIAN BANK
            ACCOUNT STATEMENT
            ACCOUNT ACTIVITY
            DATE TRANSACTION DETAILS DEBITS CREDITS BALANCE
            01 Feb 2026 DEMO0004004/SnackHub INR 210.00 - INR 9,790.00
            /XXXXX00002/snackhub@okdemo/UPI/100000000001/Payment for 1a2b3c4d/BRANCH : ATM SERVICE BRANCH
            02 Feb 2026 DEMO0004005/TelcoCo INR 99.00 - INR 9,691.00
            /XXXXX00002/telco@okdemo/UPI/100000000002/Payment for UPI Auto/BRANCH : ATM SERVICE BRANCH
            03 Feb 2026 DEMO0004006/BROADBAND CORP INR 499.00 - INR 9,192.00
            /XXXXX00002/isp@okdemo/UPI/100000000003/Upiintent/BRANCH : ATM SERVICE BRANCH
            04 Feb 2026 DEMO0004007/ALICE SAMPLE - INR 500.00 INR 9,692.00
            /XXXXX00002/alice@okdemo/UPI/100000000004/Transfer to/BRANCH : ATM SERVICE BRANCH
            05 Feb 2026 TRANSFER FROM 90000000088 - INR 1,000.00 INR 10,692.00
            /IMPS/P2A/100000000005//IMPS Transac/DAVID SAMPLE/BRANCH : ATM SERVICE BRANCH
            06 Feb 2026 DEMO0004008/CAROL DEMO INR 30.00 - INR 10,662.00
            /XXXXX00002/carol@okdemo/UPI/100000000006/Pay to Carol Demo/BRANCH : ATM SERVICE BRANCH
        """.trimIndent()

        val transactions = indianBankParser.parse(statement)
        assertEquals(6, transactions.size)

        assertEquals("SnackHub", transactions[0].description)
        assertEquals("TelcoCo", transactions[1].description)
        assertEquals("Broadband Corp", transactions[2].description)
        assertEquals("Alice Sample", transactions[3].description)
        assertEquals("David Sample", transactions[4].description)
        assertEquals("Carol Demo", transactions[5].description)
    }
}
