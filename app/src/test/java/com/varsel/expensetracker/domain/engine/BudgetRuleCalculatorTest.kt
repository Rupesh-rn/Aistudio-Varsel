package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.SpendingBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetRuleCalculatorTest {

    @Test
    fun resolve_prefersExplicitOverrideOverSmartDefaults() {
        // Dining & Food defaults to WANT, but explicit NEED override wins.
        assertEquals(
            SpendingBucket.NEED,
            SpendingBucket.resolve(explicitBucket = "NEED", categoryName = "Dining & Food")
        )
        assertEquals(
            SpendingBucket.WANT,
            SpendingBucket.resolve(explicitBucket = null, categoryName = "Dining & Food")
        )
        assertEquals(
            SpendingBucket.NEED,
            SpendingBucket.resolve(explicitBucket = null, categoryName = "Housing & Rent")
        )
        assertEquals(
            SpendingBucket.SAVINGS,
            SpendingBucket.resolve(explicitBucket = null, categoryName = "Mutual Fund SIP")
        )
        assertNull(SpendingBucket.resolve(explicitBucket = null, categoryName = "Uncategorized"))
        assertNull(SpendingBucket.resolve(explicitBucket = null, categoryName = "Custom XYZ"))
    }

    @Test
    fun calculate_balancedIncome_matches50_30_20() {
        val summary = BudgetRuleCalculator.calculate(
            actualIncome = 100_000.0,
            expenseCategories = listOf(
                CategoryExpenseInput("Housing & Rent", 35_000.0, "NEED"),
                CategoryExpenseInput("Groceries", 15_000.0, "NEED"),
                CategoryExpenseInput("Dining & Food", 15_000.0, "WANT"),
                CategoryExpenseInput("Shopping", 15_000.0, "WANT"),
                CategoryExpenseInput("SIP", 10_000.0, "SAVINGS")
            )
        )

        assertTrue(summary.hasData)
        assertEquals(InsightsDenominatorMode.INCOME, summary.denominatorMode)
        assertEquals(InsightsHealthStatus.BALANCED, summary.healthStatus)
        assertEquals(50.0, summary.needsPct, 0.01)
        assertEquals(30.0, summary.wantsPct, 0.01)
        // Tagged SIP (10k) + Unspent surplus (10k) = 20k (20%) with zero double counting
        assertEquals(10_000.0, summary.taggedSavingsAmount, 0.01)
        assertEquals(10_000.0, summary.unspentSurplusAmount, 0.01)
        assertEquals(20_000.0, summary.savingsAmount, 0.01)
        assertEquals(20.0, summary.savingsPct, 0.01)
        assertEquals(0.0, summary.deficitAmount, 0.01)
    }

    @Test
    fun calculate_overspentDeficit_reportsShortfallAndZeroSavings() {
        val summary = BudgetRuleCalculator.calculate(
            actualIncome = 50_000.0,
            expenseCategories = listOf(
                CategoryExpenseInput("Housing & Rent", 35_000.0, "NEED"),
                CategoryExpenseInput("Dining & Food", 25_000.0, "WANT")
            )
        )

        assertEquals(InsightsHealthStatus.OVERSPENT, summary.healthStatus)
        assertEquals(10_000.0, summary.deficitAmount, 0.01)
        assertEquals(0.0, summary.savingsAmount, 0.01)
        assertEquals(70.0, summary.needsPct, 0.01)
        assertEquals(50.0, summary.wantsPct, 0.01)
    }

    @Test
    fun calculate_zeroIncome_fallsBackToOutflowOnlySplit() {
        val summary = BudgetRuleCalculator.calculate(
            actualIncome = 0.0,
            expenseCategories = listOf(
                CategoryExpenseInput("Groceries", 6_000.0, null),
                CategoryExpenseInput("Entertainment", 4_000.0, null)
            )
        )

        assertEquals(InsightsDenominatorMode.OUTFLOW_ONLY, summary.denominatorMode)
        assertEquals(InsightsHealthStatus.OUTFLOW_SPLIT, summary.healthStatus)
        assertEquals(60.0, summary.needsPct, 0.01)
        assertEquals(40.0, summary.wantsPct, 0.01)
        assertEquals(0.0, summary.savingsAmount, 0.01)
    }

    @Test
    fun calculate_surfacesUnclassifiedCategoriesWithoutMislabeling() {
        val summary = BudgetRuleCalculator.calculate(
            actualIncome = 40_000.0,
            expenseCategories = listOf(
                CategoryExpenseInput("Utilities", 10_000.0, "NEED"),
                CategoryExpenseInput("Uncategorized", 5_000.0, null)
            )
        )

        assertEquals(1, summary.unclassifiedCategories.size)
        assertEquals("Uncategorized", summary.unclassifiedCategories[0].categoryName)
        assertEquals(5_000.0, summary.unclassifiedAmount, 0.01)
        assertEquals(12.5, summary.unclassifiedPct, 0.01)
        assertEquals(25_000.0, summary.unspentSurplusAmount, 0.01)
    }

    @Test
    fun calculate_emptyPeriod_returnsNoData() {
        val summary = BudgetRuleCalculator.calculate(0.0, emptyList())
        assertFalse(summary.hasData)
        assertEquals(InsightsHealthStatus.NO_DATA, summary.healthStatus)
    }
}
