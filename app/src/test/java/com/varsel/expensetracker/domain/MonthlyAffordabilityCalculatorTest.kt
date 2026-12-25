package com.varsel.expensetracker.domain

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.domain.engine.MonthlyAffordabilityCalculator
import com.varsel.expensetracker.domain.model.loan.LoanAccount
import com.varsel.expensetracker.domain.model.loan.LoanSummary
import com.varsel.expensetracker.domain.model.loan.LoanType
import com.varsel.expensetracker.domain.model.recurring.RecurringFrequency
import com.varsel.expensetracker.domain.model.recurring.RecurringItem
import com.varsel.expensetracker.domain.model.recurring.RecurringType
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MonthlyAffordabilityCalculatorTest {

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, day, 10, 0, 0)
        }.timeInMillis
    }

    private fun monthlyBudget(
        id: Long,
        name: String,
        category: String,
        limit: Double,
        spent: Double,
        isGoal: Boolean = false,
        matchKeywords: String? = null
    ): BudgetUiModel {
        val entity = BudgetEntity(
            id = id,
            name = name,
            categoryName = category,
            amount = limit,
            period = "MONTHLY",
            budgetType = if (isGoal) "SAVINGS" else "EXPENSE",
            matchKeywords = matchKeywords
        )
        val left = (limit - spent).coerceAtLeast(0.0)
        return BudgetUiModel(
            budget = entity,
            amountSpent = spent,
            amountLeft = left,
            percentSpent = if (limit > 0) ((spent / limit) * 100).toInt() else 0,
            spentRatio = if (limit > 0) (spent / limit).toFloat() else 0f,
            periodLabel = "Dec 2026",
            periodStartFormatted = "Dec 1",
            periodEndFormatted = "Dec 31",
            periodStartFull = "Dec 1, 2026",
            periodEndFull = "Dec 31, 2026",
            todayRatio = 0.5f,
            daysRemaining = 15,
            totalDaysInPeriod = 31,
            dailyAllowance = left / 15.0,
            dailyAllowanceText = "₹0/day",
            isOverBudget = spent > limit,
            overBudgetAmount = (spent - limit).coerceAtLeast(0.0),
            categoryIcon = Icons.Outlined.Category,
            categoryColorHex = "#0D9488",
            transactions = emptyList(),
            dailySpending = emptyList(),
            targetDailyAllowance = limit / 31.0,
            keywords = if (matchKeywords.isNullOrBlank()) emptyList() else listOf(matchKeywords),
            isGoal = isGoal,
            isTargeted = !matchKeywords.isNullOrBlank()
        )
    }

    private fun loanDue(id: Long, nextDueMillis: Long, nextEmiAmount: Double, outstanding: Double = 100000.0): LoanSummary {
        return LoanSummary(
            loan = LoanAccount(
                id = id,
                name = "Home Loan",
                loanType = LoanType.HOME_LOAN,
                principal = 500000.0,
                annualInterestRate = 8.5,
                emiAmount = nextEmiAmount,
                totalTenureMonths = 60,
                startDateTimestamp = dateMillis(2025, Calendar.JANUARY, 5),
                lenderName = "HDFC"
            ),
            currentOutstandingBalance = outstanding,
            totalPrincipalPaid = 0.0,
            totalInterestPaid = 0.0,
            totalProjectedInterest = 0.0,
            totalRemainingInterest = 0.0,
            completedTenureMonths = 0,
            remainingTenureMonths = 60,
            nextEmiDueDateTimestamp = nextDueMillis,
            nextEmiAmount = nextEmiAmount,
            progressPercentage = 0f,
            paymentsCount = 0,
            prepaymentsTotal = 0.0
        )
    }

    @Test
    fun `detects shortfall across remaining budget unpaid EMIs and subscriptions`() {
        val now = dateMillis(2026, Calendar.DECEMBER, 2)
        val budgets = listOf(
            monthlyBudget(1L, "Food", "Food", limit = 15000.0, spent = 5000.0),
            monthlyBudget(2L, "Shopping", "Shopping", limit = 10000.0, spent = 2000.0),
            monthlyBudget(3L, "Goal", "Emergency", limit = 50000.0, spent = 10000.0, isGoal = true)
        )
        val loans = listOf(
            loanDue(1L, dateMillis(2026, Calendar.DECEMBER, 10), nextEmiAmount = 12000.0),
            // Next month EMI — already covered for December
            loanDue(2L, dateMillis(2027, Calendar.JANUARY, 5), nextEmiAmount = 8000.0)
        )
        val recurring = listOf(
            RecurringItem(
                id = 1L,
                title = "Netflix",
                amount = 649.0,
                type = RecurringType.SUBSCRIPTION,
                frequency = RecurringFrequency.MONTHLY,
                startDateTimestamp = dateMillis(2026, Calendar.JANUARY, 15),
                nextOccurrenceTimestamp = dateMillis(2026, Calendar.DECEMBER, 15),
                isActive = true
            ),
            RecurringItem(
                id = 2L,
                title = "Salary",
                amount = 70000.0,
                type = RecurringType.INCOME,
                frequency = RecurringFrequency.MONTHLY,
                startDateTimestamp = dateMillis(2026, Calendar.JANUARY, 1),
                nextOccurrenceTimestamp = dateMillis(2026, Calendar.DECEMBER, 31),
                isActive = true
            )
        )

        val summary = MonthlyAffordabilityCalculator.compute(
            availableBalance = 25000.0,
            allBudgets = budgets,
            loans = loans,
            recurringItems = recurring,
            nowMillis = now
        )

        // remainingBudget = 10000 + 8000 = 18000 (goal excluded)
        // unpaidEmis = 12000 (Jan EMI excluded)
        // unpaidRecurring = 649 (income excluded)
        assertEquals(18000.0, summary.remainingMonthlyBudget, 0.01)
        assertEquals(12000.0, summary.unpaidEmisDue, 0.01)
        assertEquals(649.0, summary.unpaidRecurringDue, 0.01)
        assertEquals(30649.0, summary.totalCommitments, 0.01)
        assertEquals(5649.0, summary.shortfallAmount, 0.01)
        assertTrue(summary.isShortfall)
    }

    @Test
    fun `does not warn when no active monthly budget exists`() {
        val now = dateMillis(2026, Calendar.DECEMBER, 2)
        val loans = listOf(
            loanDue(1L, dateMillis(2026, Calendar.DECEMBER, 10), nextEmiAmount = 12000.0)
        )
        val summary = MonthlyAffordabilityCalculator.compute(
            availableBalance = 5000.0,
            allBudgets = emptyList(),
            loans = loans,
            recurringItems = emptyList(),
            nowMillis = now
        )

        assertFalse(summary.hasActiveMonthlyBudget)
        assertFalse(summary.isShortfall)
    }

    @Test
    fun `does not double count nested targeted sub-budget against parent`() {
        val now = dateMillis(2026, Calendar.DECEMBER, 2)
        val budgets = listOf(
            monthlyBudget(1L, "Food", "Food", limit = 10000.0, spent = 2000.0),
            monthlyBudget(2L, "Coffee", "Food", limit = 2000.0, spent = 500.0, matchKeywords = "starbucks")
        )
        val summary = MonthlyAffordabilityCalculator.compute(
            availableBalance = 12000.0,
            allBudgets = budgets,
            loans = emptyList(),
            recurringItems = emptyList(),
            nowMillis = now
        )

        assertEquals(8000.0, summary.remainingMonthlyBudget, 0.01)
        assertFalse(summary.isShortfall)
    }
}
