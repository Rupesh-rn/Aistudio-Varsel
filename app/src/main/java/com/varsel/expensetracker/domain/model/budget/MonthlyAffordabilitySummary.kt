package com.varsel.expensetracker.domain.model.budget

data class MonthlyAffordabilitySummary(
    val availableBalance: Double = 0.0,
    val remainingMonthlyBudget: Double = 0.0,
    val unpaidEmisDue: Double = 0.0,
    val unpaidRecurringDue: Double = 0.0,
    val activeMonthlyBudgetCount: Int = 0,
    val unpaidEmiCount: Int = 0,
    val unpaidRecurringCount: Int = 0
) {
    val totalCommitments: Double
        get() = remainingMonthlyBudget + unpaidEmisDue + unpaidRecurringDue

    val netBalanceAfterCommitments: Double
        get() = availableBalance - totalCommitments

    val shortfallAmount: Double
        get() = (-netBalanceAfterCommitments).coerceAtLeast(0.0)

    val hasActiveMonthlyBudget: Boolean
        get() = activeMonthlyBudgetCount > 0

    val isShortfall: Boolean
        get() = hasActiveMonthlyBudget && netBalanceAfterCommitments < -0.5

    val coverageRatio: Float
        get() = if (availableBalance <= 0.0) {
            if (totalCommitments > 0.0) 1f else 0f
        } else {
            (totalCommitments / availableBalance).toFloat().coerceIn(0f, 1f)
        }
}
