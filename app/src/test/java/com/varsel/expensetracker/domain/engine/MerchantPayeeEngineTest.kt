package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionRole
import com.varsel.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantPayeeEngineTest {

    private fun tx(
        id: Long,
        amount: Double,
        description: String,
        rawDescription: String? = description,
        category: String = "Food & Dining",
        type: TransactionType = TransactionType.EXPENSE,
        role: TransactionRole = TransactionRole.NORMAL,
        bankName: String? = null
    ): Transaction = Transaction(
        id = id,
        amount = amount,
        type = type,
        description = description,
        rawDescription = rawDescription,
        category = category,
        dateTimestamp = 1_700_000_000_000L + id * 10_000L,
        role = role,
        bankName = bankName
    )

    @Test
    fun indianBank_merupi_extractsAirtelAsMerchant() {
        val raw = "HDFC0MERUPI/Bharti Airtel Limited/XXXXX12345/airtel1paytm@hdfcbank/UPI/123456789012/recharge /BRANCH :ATM SERVICE BRANCH"
        val extracted = MerchantPayeeEngine.extract(tx(1, 299.0, raw, raw, "Bills & Utilities"))

        assertEquals("Bharti Airtel Limited", extracted.displayName)
        assertEquals("airtel1paytm@hdfcbank", extracted.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, extracted.type)
        assertTrue(extracted.isStructured)
    }

    @Test
    fun indianBank_phonePeQr_extractsCafeAsMerchant() {
        val raw = "YESB0YBLUPI/CAFE GLOBAL MUMMY TOWER B/XXXXX/q12345678@ybl/UPI/660123456789/lunch/BRANCH : ATM SERVICE BRANCH"
        val extracted = MerchantPayeeEngine.extract(tx(2, 180.0, raw, raw, "Food & Dining"))

        assertEquals("Cafe Global Mummy Tower B", extracted.displayName)
        assertEquals("q12345678@ybl", extracted.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, extracted.type)
    }

    @Test
    fun indianBank_plainIfscWithGateway_extractsIndianRailwaysAsMerchant() {
        val raw = "SBIN0016209/Indian Railways /XXXXX /bdpg2.ir@sbi/UPI/080040412345/Pay/BRANCH : ATM SERVICE BRANCH"
        val extracted = MerchantPayeeEngine.extract(tx(3, 645.0, raw, raw, "Fuel & Transport"))

        assertEquals("Indian Railways", extracted.displayName)
        assertEquals("bdpg2.ir@sbi", extracted.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, extracted.type)
    }

    @Test
    fun indianBank_personToPerson_classifiesAsPerson() {
        val raw = "SCBL0036046/DUMMY NAME/XXXXX99339/dummyhandlername@ybl/UPI/120942512345/UPI/BRANCH : ATMSERVICE BRANCH"
        val extracted = MerchantPayeeEngine.extract(tx(4, 1500.0, raw, raw, "Other"))

        assertEquals("Dummy Name", extracted.displayName)
        assertEquals("dummyhandlername@ybl", extracted.unmaskedVpa)
        assertEquals(PayeeType.PERSON, extracted.type)
    }

    @Test
    fun icici_upi_extractsPayeeAndIgnoresMaskedVpaForClustering() {
        val raw1 = "UPI/SRI THIRUM/XX0123@indianb/breakfast/INDIANBAN/111235112345/ICI5d0a2b9bdb1234d5b123d11123452c3e"
        val raw2 = "UPI/RAVI KUMAR/XX0123@indianb/coffee/INDIANBAN/111235999999/ICI9a0b2c9bdb1234d5b123d11123452c99"

        val ext1 = MerchantPayeeEngine.extract(tx(5, 60.0, raw1, raw1))
        val ext2 = MerchantPayeeEngine.extract(tx(6, 50.0, raw2, raw2))

        assertEquals("Sri Thirum", ext1.displayName)
        assertNull(ext1.unmaskedVpa)
        assertEquals("Ravi Kumar", ext2.displayName)
        assertNull(ext2.unmaskedVpa)

        val result = MerchantPayeeEngine.summarize(
            listOf(tx(5, 60.0, raw1, raw1), tx(6, 50.0, raw2, raw2))
        )
        // Must NOT merge distinct payees just because both share masked XX0123@indianb
        assertEquals(2, result.payees.size)
    }

    @Test
    fun summarize_mergesSameVpaAndSameNormalizedNameAcrossGateways() {
        val cafe1 = tx(1, 200.0, "Cafe Global", "YESB0YBLUPI/CAFE GLOBAL MUMMY TOWER B/XXXXX/q12345678@ybl/UPI/111111111111/lunch/BRANCH : ATM SERVICE BRANCH")
        val cafe2 = tx(2, 100.0, "Cafe Global", "YESB0YBLUPI/CAFE GLOBAL TOWER B/XXXXX/q12345678@ybl/UPI/222222222222/coffee/BRANCH : ATM SERVICE BRANCH")
        val ir1 = tx(3, 500.0, "Indian Railways", "SBIN0016209/Indian Railways /XXXXX /bdpg2.ir@sbi/UPI/333333333333/Pay/BRANCH : ATM SERVICE BRANCH")
        val ir2 = tx(4, 300.0, "Indian Railways", "HDFC0MERUPI/Indian Railways/XXXXX/irctc.rzp@hdfcbank/UPI/444444444444/Pay/BRANCH : ATM SERVICE BRANCH")
        val transfer = tx(5, 9999.0, "Self Transfer", "TRANSFER TO XXXXX", role = TransactionRole.TRANSFER_OUT)

        val result = MerchantPayeeEngine.summarize(listOf(cafe1, cafe2, ir1, ir2, transfer))

        assertEquals(2, result.payees.size)
        assertEquals(1100.0, result.totalAmount, 0.001)
        assertEquals("Indian Railways", result.payees[0].displayName)
        assertEquals(800.0, result.payees[0].totalAmount, 0.001)
        assertEquals(2, result.payees[0].transactionCount)
        assertEquals(300.0, result.payees[1].totalAmount, 0.001)
        assertEquals(2, result.payees[1].transactionCount)
    }

    @Test
    fun summarize_routesPureNoiseToUnrecognizedBucket() {
        val noisy = tx(1, 450.0, "IMPS/123456789012/REF", "IMPS/123456789012/REF")
        val swiggy = tx(2, 350.0, "UPI-SWIGGY-swiggy@icici-123456789012", "UPI-SWIGGY-swiggy@icici-123456789012")

        val result = MerchantPayeeEngine.summarize(listOf(noisy, swiggy))

        assertEquals(1, result.payees.size)
        assertEquals("Swiggy", result.payees[0].displayName)
        assertEquals(PayeeType.MERCHANT, result.payees[0].type)
        assertNotNull(result.unrecognized)
        assertEquals(450.0, result.unrecognized!!.totalAmount, 0.001)
    }

    @Test
    fun extract_respectsBranchWordInsideRealMerchantName() {
        val raw = "HDFC0MERUPI/Cafe Branch Express/XXXXX/cafebranch@hdfcbank/UPI/123456789012/coffee/BRANCH : ATM SERVICE BRANCH"
        val extracted = MerchantPayeeEngine.extract(tx(10, 220.0, raw, raw))
        assertEquals("Cafe Branch Express", extracted.displayName)
        assertEquals(PayeeType.MERCHANT, extracted.type)
    }

    @Test
    fun summarize_appliesRenameAndMergeOverrides() {
        val tx1 = tx(1, 180.0, "Cafe Global", "YESB0YBLUPI/CAFE GLOBAL MUMMY TOWER B/XXXXX/q12345678@ybl/UPI/111111111111/lunch/BRANCH : ATM SERVICE BRANCH")
        val tx2 = tx(2, 120.0, "Cafe B", "YESB0YBLUPI/CAFE GLOBAL B2/XXXXX/q99999999@ybl/UPI/222222222222/coffee/BRANCH : ATM SERVICE BRANCH")

        val overrides = PayeeOverrides(
            displayNameAliases = mapOf(
                "q12345678@ybl" to "Cafe Global",
                "q99999999@ybl" to "Cafe Global"
            )
        )

        val result = MerchantPayeeEngine.summarize(listOf(tx1, tx2), overrides)

        assertEquals(1, result.payees.size)
        assertEquals("Cafe Global", result.payees[0].displayName)
        assertEquals(300.0, result.payees[0].totalAmount, 0.001)
        assertEquals(2, result.payees[0].transactionCount)
        assertTrue(result.payees[0].isRenamedOrMerged)
    }

    @Test
    fun summarize_appliesTypeOverrideMerchantAndPerson() {
        val personLookalike = tx(1, 500.0, "Sri Thirum", "UPI/SRI THIRUM/XX0123@indianb/breakfast/INDIANBAN/111235112345/ICI5d0a2b9bdb1234d5b123d11123452c3e")
        val merchantLookalike = tx(2, 900.0, "Airtel", "HDFC0MERUPI/Bharti Airtel Limited/XXXXX12345/airtel1paytm@hdfcbank/UPI/123456789012/recharge /BRANCH :ATM SERVICE BRANCH")

        val overrides = PayeeOverrides(
            typeOverrides = mapOf(
                "sri thirum" to PayeeType.MERCHANT,
                "airtel1paytm@hdfcbank" to PayeeType.PERSON
            )
        )

        val result = MerchantPayeeEngine.summarize(listOf(personLookalike, merchantLookalike), overrides)
        val byName = result.payees.associateBy { it.displayName }

        assertEquals(PayeeType.MERCHANT, byName["Sri Thirum"]?.type)
        assertTrue(byName["Sri Thirum"]?.isTypeOverridden == true)
        assertEquals(PayeeType.PERSON, byName["Bharti Airtel Limited"]?.type)
        assertTrue(byName["Bharti Airtel Limited"]?.isTypeOverridden == true)
    }

    @Test
    fun summarize_rescuesUnrecognizedTransactionsWhenAliasedByRawPattern() {
        val noisy = tx(1, 450.0, "IMPS/123456789012/REF", "IMPS/123456789012/REF")
        val normalizedRaw = MerchantPayeeEngine.normalizeKey("IMPS/123456789012/REF")

        val overrides = PayeeOverrides(
            displayNameAliases = mapOf(normalizedRaw to "Local Tea Stall"),
            typeOverrides = mapOf(normalizedRaw to PayeeType.MERCHANT)
        )

        val result = MerchantPayeeEngine.summarize(listOf(noisy), overrides)

        assertNull(result.unrecognized)
        assertEquals(1, result.payees.size)
        assertEquals("Local Tea Stall", result.payees[0].displayName)
        assertEquals(PayeeType.MERCHANT, result.payees[0].type)
        assertTrue(result.payees[0].isRenamedOrMerged)
        assertTrue(result.payees[0].isTypeOverridden)
    }

    @Test
    fun indianBank_userModifiedDescription_stillBucketsByStructuredMerchant() {
        val raw = "HDFC0MERUPI/Bharti Airtel Limited/XXXXX12345/airtel1paytm@hdfcbank/UPI/123456789012/recharge /BRANCH :ATM SERVICE BRANCH"
        val editedTx = tx(
            id = 20,
            amount = 299.0,
            description = "Mom Phone Bill",
            rawDescription = raw,
            category = "Bills & Utilities",
            bankName = "Indian Bank"
        )

        val extracted = MerchantPayeeEngine.extract(editedTx)
        assertEquals("Bharti Airtel Limited", extracted.displayName)
        assertEquals("airtel1paytm@hdfcbank", extracted.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, extracted.type)
        assertTrue(extracted.isStructured)
    }

    @Test
    fun indianBank_merchantBetweenSecondAndThirdSlash_extractsMerchantIgnoringEditedDescription() {
        val prefixedIfscRaw = "WDL TFR/SBIN0016209/Indian Railways/XXXXX/bdpg2.ir@sbi/UPI/080040412345/Pay/BRANCH : ATM SERVICE BRANCH"
        val leadingSlashRaw = "/YESB0YBLUPI/CAFE EXPRESS/XXXXX/q12345678@ybl/UPI/123456789012/lunch"
        val nonIfscIbRaw = "UPI/P2M/SRI MURUGAN STORES/upi@okaxis/note"

        val ext1 = MerchantPayeeEngine.extract(
            tx(21, 645.0, "Weekend Trip", prefixedIfscRaw, "Fuel & Transport", bankName = "Indian Bank")
        )
        assertEquals("Indian Railways", ext1.displayName)
        assertEquals("bdpg2.ir@sbi", ext1.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, ext1.type)

        val ext2 = MerchantPayeeEngine.extract(
            tx(22, 180.0, "Team Lunch", leadingSlashRaw, "Food & Dining", bankName = "Indian Bank")
        )
        assertEquals("Cafe Express", ext2.displayName)
        assertEquals("q12345678@ybl", ext2.unmaskedVpa)
        assertEquals(PayeeType.MERCHANT, ext2.type)

        val ext3 = MerchantPayeeEngine.extract(
            tx(23, 320.0, "Weekly Groceries", nonIfscIbRaw, "Groceries", bankName = "Indian Bank")
        )
        assertEquals("Sri Murugan Stores", ext3.displayName)
        assertEquals("upi@okaxis", ext3.unmaskedVpa)
    }

    @Test
    fun manualTransaction_usesUserDescription() {
        val manual = tx(
            id = 24,
            amount = 150.0,
            description = "Corner Tea Stall",
            rawDescription = null,
            category = "Food & Dining"
        )
        val extracted = MerchantPayeeEngine.extract(manual)
        assertEquals("Corner Tea Stall", extracted.displayName)
    }

    @Test
    fun summarize_userModifiedDescription_doesNotCollideWithUnrelatedPayeeAliasOrType() {
        val airtel = tx(
            id = 25,
            amount = 299.0,
            description = "John",
            rawDescription = "HDFC0MERUPI/Bharti Airtel Limited/XXXXX12345/airtel1paytm@hdfcbank/UPI/123456789012/recharge",
            category = "Bills & Utilities",
            bankName = "Indian Bank"
        )
        val overrides = PayeeOverrides(
            displayNameAliases = mapOf("john" to "John Doe"),
            typeOverrides = mapOf("john" to PayeeType.PERSON)
        )

        val result = MerchantPayeeEngine.summarize(listOf(airtel), overrides)
        assertEquals(1, result.payees.size)
        assertEquals("Bharti Airtel Limited", result.payees[0].displayName)
        assertEquals(PayeeType.MERCHANT, result.payees[0].type)
    }

    @Test
    fun formatDisplayName_removesHyphensCleanly() {
        assertEquals("Sri Murugan Stores", MerchantPayeeEngine.formatDisplayName("SRI-MURUGAN STORES"))
        assertEquals("Cafe Express", MerchantPayeeEngine.formatDisplayName("Cafe - Express"))
        assertEquals("Tata Cliq", MerchantPayeeEngine.formatDisplayName("TATA-CLIQ-"))

        val raw = "HDFC0MERUPI/SRI-MURUGAN STORES/XXXXX12345/srimurugan@hdfcbank/UPI/123456789012/pay"
        val extracted = MerchantPayeeEngine.extract(tx(26, 450.0, raw, raw, bankName = "Indian Bank"))
        assertEquals("Sri Murugan Stores", extracted.displayName)
    }

    @Test
    fun extract_preservesSpecificSubBrandsOverParentBrands() {
        val prime = MerchantPayeeEngine.extract(
            tx(27, 299.0, "Amazon Prime Video", "HDFC0MERUPI/AMAZON PRIME VIDEO/XXXXX/primevideo@hdfcbank/UPI/123456789012/sub")
        )
        assertEquals("Prime Video", prime.displayName)
        assertEquals(PayeeType.MERCHANT, prime.type)

        val appleMusic = MerchantPayeeEngine.extract(
            tx(28, 99.0, "Apple Music", "HDFC0MERUPI/APPLE MUSIC/XXXXX/applemusic@hdfcbank/UPI/123456789012/sub")
        )
        assertEquals("Apple Music", appleMusic.displayName)
        assertEquals(PayeeType.MERCHANT, appleMusic.type)

        val claude = MerchantPayeeEngine.extract(
            tx(29, 1700.0, "ANTHROPIC", "POS/ANTHROPIC/123456789012")
        )
        assertEquals("Claude", claude.displayName)
        assertEquals(PayeeType.MERCHANT, claude.type)

        val spacelessVpa = MerchantPayeeEngine.extract(
            tx(30, 149.0, "UPI", "HDFC0MERUPI/SUBSCRIPTION/XXXXX/primevideo@hdfcbank/UPI/123456789012/pay")
        )
        assertEquals("Prime Video", spacelessVpa.displayName)
    }
}
