package com.varsel.expensetracker.parser

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

object DateParserUtils {

    private val isoPatterns = listOf(
        "yyyy/MM/dd",
        "yyyy/MMM/dd"
    )

    private val slashDatePatterns = listOf(
        "dd/MM/yyyy",
        "dd/MMM/yyyy"
    )

    private val fallbackPatterns = listOf(
        "dd MMM yyyy",
        "dd/MMM/yyyy",
        "dd/MM/yyyy",
        "yyyy/MM/dd"
    )

    fun parseDate(dateStr: String): Long? {
        val normalized = normalizeDateString(dateStr)
        if (normalized.isEmpty()) return null

        val parts = normalized.split("/")
        val patterns = when {
            parts.size == 3 && parts[0].length == 4 && parts[0].all { it.isDigit() } -> isoPatterns
            parts.size == 3 -> slashDatePatterns
            else -> fallbackPatterns
        }

        for (pattern in patterns) {
            val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                isLenient = false
            }
            val pos = ParsePosition(0)
            val parsed = fmt.parse(normalized, pos)
            if (parsed != null && pos.index == normalized.length) {
                return parsed.time
            }
        }
        return null
    }

    private fun normalizeDateString(dateStr: String): String {
        val clean = dateStr.trim()
            .replace(".", "/")
            .replace("-", "/")

        val parts = clean.split("/").map { it.trim() }
        if (parts.size == 3) {
            val p1 = parts[0]
            val p2 = parts[1]
            val p3 = parts[2]

            // Case: ISO date (e.g. 2026-01-15 -> 2026/01/15) — never expand the 2-digit day!
            if (p1.length == 4 && p1.all { it.isDigit() }) {
                return "$p1/$p2/$p3"
            }

            // Case: dd/MM/yy or dd.MM.yy or dd/MMM/yy (e.g. HDFC 01/07/26, ICICI 01.07.26 -> 01/07/2026)
            if (p1.length <= 2 && p3.length == 2 && p3.all { it.isDigit() }) {
                val fullYear = "20$p3"
                return "$p1/$p2/$fullYear"
            }

            return "$p1/$p2/$p3"
        }

        return clean
    }
}
