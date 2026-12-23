package com.varsel.expensetracker.ui.reports

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class ComparisonModelsTest {

    @Test
    fun formatCompactInr_formatsZeroHundredsThousandsLakhsAndCrores() {
        assertEquals("₹0", ComparisonFormatters.formatCompactInr(0.0))
        assertEquals("₹0", ComparisonFormatters.formatCompactInr(0.001))
        assertEquals("₹450", ComparisonFormatters.formatCompactInr(450.0))
        assertEquals("₹1k", ComparisonFormatters.formatCompactInr(1_000.0))
        assertEquals("₹12.3k", ComparisonFormatters.formatCompactInr(12_345.0))
        assertEquals("₹1.5L", ComparisonFormatters.formatCompactInr(150_000.0))
        assertEquals("₹1.2Cr", ComparisonFormatters.formatCompactInr(12_000_000.0))
        assertEquals("-₹2.5k", ComparisonFormatters.formatCompactInr(-2_500.0))
    }

    @Test
    fun formatSignedCompactInr_addsSignForNonZeroOnly() {
        assertEquals("₹0", ComparisonFormatters.formatSignedCompactInr(0.0))
        assertEquals("+₹40", ComparisonFormatters.formatSignedCompactInr(40.0))
        assertEquals("-₹1.2k", ComparisonFormatters.formatSignedCompactInr(-1_200.0))
        assertEquals("+₹2L", ComparisonFormatters.formatSignedCompactInr(200_000.0))
    }

    @Test
    fun comparisonMode_mapsToReportsFlowSafely() {
        assertEquals(ReportsFlow.EXPENSES, ComparisonMode.EXPENSES.toReportsFlowOrDefault())
        assertEquals(ReportsFlow.INCOME, ComparisonMode.INCOME.toReportsFlowOrDefault())
        assertEquals(ReportsFlow.EXPENSES, ComparisonMode.NET.toReportsFlowOrDefault())

        assertEquals(ComparisonMode.EXPENSES, ComparisonMode.fromReportsFlow(ReportsFlow.EXPENSES))
        assertEquals(ComparisonMode.INCOME, ComparisonMode.fromReportsFlow(ReportsFlow.INCOME))
    }

    @Test
    fun filterAndSortComparisonItems_filtersCorrectly() {
        val items = sampleItems()

        assertEquals(
            listOf("Rent", "Food", "Travel", "Coffee", "Gym"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.ALL, ComparisonSortOption.HIGHEST)
                .map { it.category }
        )
        assertEquals(
            listOf("Food", "Travel"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.INCREASED, ComparisonSortOption.BIGGEST_INCREASE)
                .map { it.category }
        )
        assertEquals(
            listOf("Gym", "Coffee"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.DECREASED, ComparisonSortOption.BIGGEST_DROP)
                .map { it.category }
        )
        assertEquals(
            listOf("Travel"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.NEW_ITEMS, ComparisonSortOption.HIGHEST)
                .map { it.category }
        )
        assertEquals(
            listOf("Gym"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.STOPPED, ComparisonSortOption.HIGHEST)
                .map { it.category }
        )
    }

    @Test
    fun filterAndSortComparisonItems_sortsByAllOptions() {
        val items = sampleItems()

        assertEquals(
            listOf("Rent", "Food", "Travel", "Coffee", "Gym"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.ALL, ComparisonSortOption.HIGHEST)
                .map { it.category }
        )
        assertEquals(
            listOf("Food", "Travel", "Rent", "Coffee", "Gym"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.ALL, ComparisonSortOption.BIGGEST_INCREASE)
                .map { it.category }
        )
        assertEquals(
            listOf("Gym", "Coffee", "Rent", "Travel", "Food"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.ALL, ComparisonSortOption.BIGGEST_DROP)
                .map { it.category }
        )
        assertEquals(
            listOf("Food", "Travel", "Gym", "Coffee", "Rent"),
            filterAndSortComparisonItems(items, ComparisonFilterOption.ALL, ComparisonSortOption.PERCENT_CHANGE)
                .map { it.category }
        )
    }

    private fun sampleItems(): List<CategoryComparisonItem> {
        val baseline = YearMonth.of(2026, 10)
        val target = YearMonth.of(2026, 11)
        return listOf(
            CategoryComparisonItem(
                category = "Rent",
                baselineMonth = baseline,
                targetMonth = target,
                baselineAmount = 15_000.0,
                targetAmount = 15_000.0,
                changeAmount = 0.0,
                percentageChange = 0.0
            ),
            CategoryComparisonItem(
                category = "Food",
                baselineMonth = baseline,
                targetMonth = target,
                baselineAmount = 1_000.0,
                targetAmount = 4_000.0,
                changeAmount = 3_000.0,
                percentageChange = 300.0
            ),
            CategoryComparisonItem(
                category = "Travel",
                baselineMonth = baseline,
                targetMonth = target,
                baselineAmount = 0.0,
                targetAmount = 2_000.0,
                changeAmount = 2_000.0,
                percentageChange = 100.0,
                isNew = true
            ),
            CategoryComparisonItem(
                category = "Coffee",
                baselineMonth = baseline,
                targetMonth = target,
                baselineAmount = 1_000.0,
                targetAmount = 500.0,
                changeAmount = -500.0,
                percentageChange = -50.0
            ),
            CategoryComparisonItem(
                category = "Gym",
                baselineMonth = baseline,
                targetMonth = target,
                baselineAmount = 1_200.0,
                targetAmount = 0.0,
                changeAmount = -1_200.0,
                percentageChange = -100.0,
                isEliminated = true
            )
        )
    }
}
