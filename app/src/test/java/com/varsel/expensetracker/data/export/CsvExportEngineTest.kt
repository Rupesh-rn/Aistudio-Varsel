package com.varsel.expensetracker.data.export

import com.varsel.expensetracker.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CsvExportEngineTest {

    private val engine = CsvExportEngine()

    @Test
    fun neutralizesFormulaInjectionPrefixes() {
        assertEquals("'=SUM(A1:A2)", engine.escape("=SUM(A1:A2)"))
        assertEquals("'+1+2", engine.escape("+1+2"))
        assertEquals("'-100", engine.escape("-100"))
        assertEquals("'@cmd", engine.escape("@cmd"))
        assertEquals("\"'@HYPERLINK(\"\"http://example.com\"\")\"", engine.escape("@HYPERLINK(\"http://example.com\")"))
        assertEquals("'\tcmd", engine.escape("\tcmd"))
        assertEquals("\"'=cmd,extra\"", engine.escape("=cmd,extra"))
        assertEquals("Coffee Shop", engine.escape("Coffee Shop"))
        assertEquals("\"Cafe, \"\"Bistro\"\"\"", engine.escape("Cafe, \"Bistro\""))
    }

    @Test
    fun generatesValidCsvWithNumericAmountUnprefixed() {
        val originalTz = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            val timestamp = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.JANUARY, 15, 14, 30, 5)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val tx = TransactionEntity(
                id = 7L,
                amount = 1234.5,
                type = "EXPENSE",
                description = "=CMD|' /C calc'!A0",
                category = "Food",
                dateTimestamp = timestamp,
                bankName = "HDFC Bank",
                accountLast4 = "1234",
                role = "NORMAL"
            )

            val csv = engine.generateCsvString(listOf(tx))
            val lines = csv.trimEnd('\n').split('\n')
            assertEquals(2, lines.size)
            assertTrue(lines[1].startsWith("7,2026-01-15,14:30:05,'=CMD|' /C calc'!A0,Food,EXPENSE,1234.50,HDFC Bank,1234,"))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
