package com.varsel.expensetracker.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class DateParserUtilsTest {

    private fun assertParsedDate(expectedYear: Int, expectedMonth1Based: Int, expectedDay: Int, input: String) {
        val millis = DateParserUtils.parseDate(input)
        assertNotNull("Expected '$input' to parse successfully", millis)
        val cal = Calendar.getInstance().apply { timeInMillis = millis!! }
        assertEquals("Year mismatch for '$input'", expectedYear, cal.get(Calendar.YEAR))
        assertEquals("Month mismatch for '$input'", expectedMonth1Based - 1, cal.get(Calendar.MONTH))
        assertEquals("Day mismatch for '$input'", expectedDay, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun parsesHdfcDdMmYyAndDdMmYyyyFormats() {
        assertParsedDate(2026, 3, 5, "05/03/26")
        assertParsedDate(2025, 12, 31, "31/12/25")
        assertParsedDate(2026, 7, 1, "01/07/2026")
        assertParsedDate(2026, 3, 5, "5/3/26")
        assertParsedDate(2026, 3, 5, "05 / 03 / 26")
    }

    @Test
    fun parsesIciciDdDotMmDotYyAndFullYearFormats() {
        assertParsedDate(2026, 1, 19, "19.01.26")
        assertParsedDate(2026, 3, 5, "05.03.26")
        assertParsedDate(2026, 11, 28, "28.11.2026")
    }

    @Test
    fun parsesNamedMonthAndDashFormats() {
        assertParsedDate(2026, 6, 15, "15-JUN-26")
        assertParsedDate(2026, 6, 15, "15-JUN-2026")
        assertParsedDate(2026, 6, 15, "15/JUN/26")
        assertParsedDate(2026, 6, 15, "15 Jun 2026")
        assertParsedDate(2026, 1, 9, "09-01-2026")
    }

    @Test
    fun parsesIsoDatesWithoutExpandingDayOrCorruptingYear() {
        assertParsedDate(2026, 1, 15, "2026-01-15")
        assertParsedDate(2026, 1, 15, "2026/01/15")
        assertParsedDate(2025, 12, 5, "2025-12-05")
        assertParsedDate(2026, 6, 15, "2026-JUN-15")
    }

    @Test
    fun rejectsInvalidOrTrailingGarbageDates() {
        assertNull(DateParserUtils.parseDate(""))
        assertNull(DateParserUtils.parseDate("   "))
        assertNull(DateParserUtils.parseDate("32/01/2026"))
        assertNull(DateParserUtils.parseDate("01/13/2026"))
        assertNull(DateParserUtils.parseDate("29/02/2025"))
        assertParsedDate(2024, 2, 29, "29/02/2024")
        assertNull(DateParserUtils.parseDate("2026-01-15 extra"))
        assertNull(DateParserUtils.parseDate("not-a-date"))
    }

    @Test
    fun parsesConcurrentlyAcrossThreadsWithoutCorruption() {
        val pool = Executors.newFixedThreadPool(8)
        try {
            val inputs = listOf(
                Triple("2026-01-15", Triple(2026, 1, 15), 0),
                Triple("05/03/26", Triple(2026, 3, 5), 1),
                Triple("19.01.26", Triple(2026, 1, 19), 2),
                Triple("15-JUN-26", Triple(2026, 6, 15), 3)
            )
            val tasks = (1..8).map {
                Callable {
                    repeat(250) { i ->
                        val (raw, expected) = inputs[i % inputs.size]
                        assertParsedDate(expected.first, expected.second, expected.third, raw)
                    }
                }
            }
            val futures = pool.invokeAll(tasks)
            for (future in futures) {
                future.get(10, TimeUnit.SECONDS)
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
