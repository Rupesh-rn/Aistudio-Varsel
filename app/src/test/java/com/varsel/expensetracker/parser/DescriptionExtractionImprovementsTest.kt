package com.varsel.expensetracker.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionExtractionImprovementsTest {

    @Test
    fun `smart line joiner rejoins hyphenated wraps, masks, refs, and split branch metadata`() {
        assertEquals(
            "UPI/gpay-90000000001@okdemo",
            SmartLineJoiner.join(listOf("UPI/gpay-", "90000000001@okdemo"))
        )
        assertEquals(
            "IMPS-111122223333-DEMO SERVICE-TEST-XXXXXXXXXXXX0001-DEBT",
            SmartLineJoiner.join(listOf("IMPS-111122223333-DEMO SERVICE-TEST-XXXX", "XXXXXXXX0001-DEBT"))
        )
        assertEquals(
            "SALARY CR AUG-25-99990000111-DEMO00",
            SmartLineJoiner.join(listOf("SALARY CR AUG-", "25-99990000111-DEMO00"))
        )
        assertEquals(
            "ATTN//INB-0000000123456789-DEMO0000T",
            SmartLineJoiner.join(listOf("ATTN//INB-", "0000000123456789-DEMO0000T"))
        )
        assertEquals(
            "UPI RVSL/11112222333344555/BRANCH : ATM SERVICE BRANCH",
            SmartLineJoiner.join(listOf("UPI RVSL/11112222333344", "555 /BRANCH : ATM", "SERVICE BRANCH"))
        )
        assertEquals(
            "Sample Railways /UPI/BRANCH : ATM SERVICE BRANCH",
            SmartLineJoiner.join(listOf("Sample", "Railways /UPI/BR", "ANCH : ATM SERVICE", "BRANCH"))
        )
        // Normal word wraps remain space-separated
        assertEquals(
            "For home expens",
            SmartLineJoiner.join(listOf("For home", "expens"))
        )
        // Distinct alphanumeric and long standalone numeric tokens must remain separated
        assertEquals(
            "REFX10200 12000000001",
            SmartLineJoiner.join(listOf("REFX10200", "12000000001"))
        )
    }

    @Test
    fun `description formatter strictly distinguishes masks from words containing X`() {
        assertFalse(DescriptionFormatter.isMaskedIdentifier("Netflix"))
        assertFalse(DescriptionFormatter.isMaskedIdentifier("Axis"))
        assertFalse(DescriptionFormatter.isMaskedIdentifier("Express"))
        assertFalse(DescriptionFormatter.isMaskedIdentifier("Max"))
        assertFalse(DescriptionFormatter.isMaskedIdentifier("Xerox"))

        assertTrue(DescriptionFormatter.isMaskedIdentifier("XXXX"))
        assertTrue(DescriptionFormatter.isMaskedIdentifier("XXXXXX1234"))
        assertTrue(DescriptionFormatter.isMaskedIdentifier("411111XXXXXX1111"))
        assertTrue(DescriptionFormatter.isMaskedIdentifier("****5678"))
        assertTrue(DescriptionFormatter.isMaskedIdentifier("xxxxx00001"))
    }

    @Test
    fun `description formatter handles title case, acronyms, boilerplate, and VPA fallback offline`() {
        assertEquals("Room Rent Eb Bi", DescriptionFormatter.formatTitleCase("Room rent eb bi"))
        assertEquals("EMI Payment for CC", DescriptionFormatter.formatTitleCase("emi payment for cc"))
        assertEquals("StaticQR", DescriptionFormatter.formatTitleCase("StaticQR"))
        assertEquals("4E Settlement", DescriptionFormatter.formatTitleCase("4E settlement"))
        assertEquals("ACH HDFC Bank Ltd", DescriptionFormatter.formatTitleCase("ACH Hdfc Bank Ltd"))
        assertEquals("Gold Loan IB", DescriptionFormatter.formatTitleCase("Gold Loan Ib"))
        assertEquals("Alice Doe", DescriptionFormatter.stripPayToPrefix("Pay to Alice Doe"))
        assertEquals("Bob Demo", DescriptionFormatter.stripPayToPrefix("Paid to Bob Demo"))
        assertEquals("Swiggy", DescriptionFormatter.extractMerchantFromVpa("swiggy@icici"))
        assertEquals("UPI: 9000000001", DescriptionFormatter.extractMerchantFromVpa("9000000001@UPI"))
        assertNull(DescriptionFormatter.extractMerchantFromVpa("gpay-90000000001@okdemo"))
        assertNull(DescriptionFormatter.extractMerchantFromVpa("100000000001.ifsc.npci"))

        assertTrue(DescriptionFormatter.isGenericNote("Pay to BharatPe Merc"))
        assertTrue(DescriptionFormatter.isGenericNote("Sent using UPI"))
        assertTrue(DescriptionFormatter.isGenericNote("UPI"))
        assertTrue(DescriptionFormatter.isGenericNote("NA"))
        assertTrue(DescriptionFormatter.isGenericNote("Payment for 1a2b3c4d"))
        assertTrue(DescriptionFormatter.isGenericNote("Payment for UPI Auto"))
        assertTrue(DescriptionFormatter.isGenericNote("Payment for order 99"))
        assertTrue(DescriptionFormatter.isGenericNote("Upiintent"))
        assertTrue(DescriptionFormatter.isGenericNote("Transfer to"))
        assertTrue(DescriptionFormatter.isGenericNote("IMPS Transac"))
        assertTrue(DescriptionFormatter.isGenericNote("Pay to UPI"))
        assertFalse(DescriptionFormatter.isGenericNote("Payment for dinner"))
        assertFalse(DescriptionFormatter.isGenericNote("Pay to Alice Doe"))
        assertFalse(DescriptionFormatter.isGenericNote("Shawarma"))
        assertFalse(DescriptionFormatter.isGenericNote("For min bal"))
    }

    @Test
    fun `description cleaner preserves words containing inr and rescues readable VPA names`() {
        val cleaner = DescriptionCleaner()
        assertFalse(cleaner.clean("INR 500.00 Trainride").contains("INR"))
        assertTrue(cleaner.clean("INR 500.00 Trainride").contains("Trainride"))
        assertTrue(cleaner.clean("UPI/swiggy@icici").contains("Swiggy"))
        assertTrue(cleaner.clean("POS 411111XXXXXX1111 NETFLIX").contains("NETFLIX"))
    }
}
