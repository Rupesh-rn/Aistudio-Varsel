package com.varsel.expensetracker.ui.reports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseCategorySelectionStateTest {

    private val sampleCategories = listOf(
        ReportsExpenseCategory(category = "Food", totalAmount = 3000.0),
        ReportsExpenseCategory(category = "Travel", totalAmount = 2000.0),
        ReportsExpenseCategory(category = "Rent", totalAmount = 5000.0)
    )

    @Test
    fun noSelection_returnsZeroTotalAndPercentage() {
        val state = ReportsUiState(expenseCategories = sampleCategories)

        assertTrue(state.activeExpenseCategorySelection.isEmpty())
        assertEquals(0.0, state.selectedExpenseTotal, 0.001)
        assertEquals(0.0, state.selectedExpensePercentage, 0.001)
        assertEquals(10000.0, state.totalExpenseBreakdownAmount, 0.001)
    }

    @Test
    fun singleCategorySelection_calculatesExactTotalAndShare() {
        val state = ReportsUiState(
            expenseCategories = sampleCategories,
            isExpenseSelectionMode = true,
            selectedExpenseCategories = setOf("Food")
        )

        assertEquals(setOf("Food"), state.activeExpenseCategorySelection)
        assertEquals(1, state.selectedExpenseCategoryModels.size)
        assertEquals(3000.0, state.selectedExpenseTotal, 0.001)
        assertEquals(30.0, state.selectedExpensePercentage, 0.001)
    }

    @Test
    fun multipleCategorySelection_sumsOnlySelectedCategories() {
        val state = ReportsUiState(
            expenseCategories = sampleCategories,
            isExpenseSelectionMode = true,
            selectedExpenseCategories = setOf("Food", "Travel")
        )

        assertEquals(setOf("Food", "Travel"), state.activeExpenseCategorySelection)
        assertEquals(2, state.selectedExpenseCategoryModels.size)
        assertEquals(5000.0, state.selectedExpenseTotal, 0.001)
        assertEquals(50.0, state.selectedExpensePercentage, 0.001)
    }

    @Test
    fun missingCategoryInPeriod_ignoresMissingSafely() {
        val state = ReportsUiState(
            expenseCategories = sampleCategories,
            isExpenseSelectionMode = true,
            selectedExpenseCategories = setOf("Food", "Shopping")
        )

        assertEquals(1, state.selectedExpenseCategoryModels.size)
        assertEquals(3000.0, state.selectedExpenseTotal, 0.001)
        assertEquals(30.0, state.selectedExpensePercentage, 0.001)
    }

    @Test
    fun zeroTotalExpenses_avoidsDivisionByZero() {
        val state = ReportsUiState(
            expenseCategories = emptyList(),
            isExpenseSelectionMode = true,
            selectedExpenseCategories = setOf("Food")
        )

        assertEquals(0.0, state.selectedExpenseTotal, 0.001)
        assertEquals(0.0, state.selectedExpensePercentage, 0.001)
    }
}
