package com.varsel.expensetracker.ui.budget.model

import androidx.compose.ui.graphics.vector.ImageVector
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.domain.model.Transaction

data class DailySpendingPoint(
    val dayNumber: Int,
    val dayLabel: String,
    val amount: Double
)

data class GoalContributionUiModel(
    val allocationId: Long,
    val goalId: Long,
    val transaction: Transaction,
    val allocatedAmount: Double,
    val createdAt: Long
) {
    val transactionAmount: Double get() = kotlin.math.abs(transaction.amount)
    val isPartial: Boolean get() = allocatedAmount + 0.01 < transactionAmount
}

data class GoalTransactionAllocationSummary(
    val totalTransactionAmount: Double,
    val allocatedOnThisTransaction: Double,
    val allocatedOnPairedTransferLeg: Double,
    val pairedTransferTransaction: Transaction?,
    val remainingAvailable: Double
) {
    val hasPairedTransferAllocations: Boolean
        get() = pairedTransferTransaction != null && allocatedOnPairedTransferLeg > 0.0
}

data class BudgetUiModel(
    val budget: BudgetEntity,
    val amountSpent: Double,
    val amountLeft: Double,
    val percentSpent: Int,
    val spentRatio: Float,
    val periodLabel: String,
    val periodStartFormatted: String,
    val periodEndFormatted: String,
    val periodStartFull: String,
    val periodEndFull: String,
    val todayRatio: Float,
    val daysRemaining: Int,
    val totalDaysInPeriod: Int,
    val dailyAllowance: Double,
    val dailyAllowanceText: String,
    val isOverBudget: Boolean,
    val overBudgetAmount: Double,
    val categoryIcon: ImageVector,
    val categoryColorHex: String,
    val transactions: List<Transaction>,
    val dailySpending: List<DailySpendingPoint>,
    val targetDailyAllowance: Double,
    val keywords: List<String> = emptyList(),
    val isTargeted: Boolean = false,
    val isGoal: Boolean = false,
    val isCumulativeGoal: Boolean = false,
    val targetDateFormatted: String? = null,
    val goalContributions: List<GoalContributionUiModel> = emptyList()
)

data class BudgetGroupUiModel(
    val parent: BudgetUiModel,
    val nestedTargets: List<BudgetUiModel> = emptyList()
)

data class BudgetMatchPreview(
    val matchCount: Int,
    val totalAmount: Double
)

data class BudgetAdjustmentPlan(
    val effectiveAmount: Double,
    val parentToRaise: BudgetEntity? = null,
    val raisedParentAmount: Double? = null,
    val warningMessage: String? = null,
    val confirmationMessage: String? = null
)

data class BudgetTrendPoint(
    val monthLabel: String,
    val amount: Double
)

data class BudgetPastPeriodUiModel(
    val periodTitle: String,
    val dateRangeFormatted: String,
    val amountSpent: Double,
    val budgetLimit: Double,
    val amountLeft: Double,
    val percentSpent: Int,
    val spentRatio: Float,
    val isOverBudget: Boolean,
    val referenceTimestamp: Long = 0L
)

data class BudgetHistoryUiModel(
    val budget: BudgetEntity,
    val categoryAverageSpent: Double,
    val totalAllTimeSpent: Double,
    val pastPeriods: List<BudgetPastPeriodUiModel>,
    val trendPoints: List<BudgetTrendPoint>,
    val categoryIcon: ImageVector,
    val categoryColorHex: String,
    val keywords: List<String> = emptyList(),
    val isTargeted: Boolean = false,
    val isGoal: Boolean = false
)
