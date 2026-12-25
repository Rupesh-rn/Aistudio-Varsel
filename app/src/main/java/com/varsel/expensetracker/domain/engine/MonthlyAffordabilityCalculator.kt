package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.budget.MonthlyAffordabilitySummary
import com.varsel.expensetracker.domain.model.loan.LoanSummary
import com.varsel.expensetracker.domain.model.recurring.RecurringFrequency
import com.varsel.expensetracker.domain.model.recurring.RecurringItem
import com.varsel.expensetracker.domain.model.recurring.RecurringType
import com.varsel.expensetracker.ui.budget.BudgetCalculator
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import java.util.Calendar
import java.util.Locale

object MonthlyAffordabilityCalculator {

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun endOfCurrentMonthExclusive(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun compute(
        availableBalance: Double,
        allBudgets: List<BudgetUiModel>,
        loans: List<LoanSummary>,
        recurringItems: List<RecurringItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): MonthlyAffordabilitySummary {
        val monthEndExclusive = endOfCurrentMonthExclusive(nowMillis)

        // Use top-level monthly expense budgets so nested targeted sub-budgets aren't double-counted.
        val monthlyExpenseBudgets = allBudgets.filter {
            !it.isGoal && it.budget.period.equals("MONTHLY", ignoreCase = true)
        }
        val grouped = BudgetCalculator.groupBudgets(monthlyExpenseBudgets)
        val remainingMonthlyBudget = grouped.sumOf { group ->
            (group.parent.budget.amount - group.parent.amountSpent).coerceAtLeast(0.0)
        }

        // Active loans whose next unpaid EMI falls before the end of this calendar month (including overdue).
        var unpaidEmisDue = 0.0
        var unpaidEmiCount = 0
        for (loan in loans) {
            val dueAt = loan.nextEmiDueDateTimestamp ?: continue
            if (loan.currentOutstandingBalance > 0.01 &&
                loan.nextEmiAmount > 0.0 &&
                dueAt < monthEndExclusive
            ) {
                unpaidEmisDue += loan.nextEmiAmount
                unpaidEmiCount++
            }
        }

        // Active expense/subscription recurring obligations with occurrences remaining in this month.
        var unpaidRecurringDue = 0.0
        var unpaidRecurringCount = 0
        for (item in recurringItems) {
            if (!item.isActive || item.type == RecurringType.INCOME || item.amount <= 0.0) {
                continue
            }
            val dueCount = countRemainingOccurrences(
                item = item,
                monthEndExclusive = monthEndExclusive
            )
            if (dueCount > 0) {
                unpaidRecurringDue += item.amount * dueCount
                unpaidRecurringCount++
            }
        }

        return MonthlyAffordabilitySummary(
            availableBalance = availableBalance,
            remainingMonthlyBudget = remainingMonthlyBudget,
            unpaidEmisDue = unpaidEmisDue,
            unpaidRecurringDue = unpaidRecurringDue,
            activeMonthlyBudgetCount = grouped.size,
            unpaidEmiCount = unpaidEmiCount,
            unpaidRecurringCount = unpaidRecurringCount
        )
    }

    private fun countRemainingOccurrences(
        item: RecurringItem,
        monthEndExclusive: Long
    ): Int {
        var next = item.nextOccurrenceTimestamp
        val endLimit = item.endDateTimestamp?.let { minOf(it + 1L, monthEndExclusive) } ?: monthEndExclusive
        if (next >= endLimit) return 0

        var count = 0
        val maxIterations = 62 // safety guard for daily schedules
        val cal = Calendar.getInstance()
        while (next < endLimit && count < maxIterations) {
            count++
            cal.timeInMillis = next
            when (item.frequency) {
                RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
                RecurringFrequency.QUARTERLY -> cal.add(Calendar.MONTH, 3)
                RecurringFrequency.SEMI_ANNUALLY -> cal.add(Calendar.MONTH, 6)
                RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
            }
            val advanced = cal.timeInMillis
            if (advanced <= next) break
            next = advanced
        }
        return count
    }
}
