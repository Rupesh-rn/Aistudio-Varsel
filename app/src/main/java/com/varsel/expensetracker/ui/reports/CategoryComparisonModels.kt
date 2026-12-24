package com.varsel.expensetracker.ui.reports

import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

/**
 * Top-level view mode on the Reports screen.
 */
enum class ReportsTab {
    OVERVIEW,
    COMPARE,
    INSIGHTS
}

/**
 * Compare tab metric selector. Kept separate from Overview's [ReportsFlow]
 * so Net Cash Flow / Savings Rate comparison works without affecting Overview charts.
 */
enum class ComparisonMode(val label: String) {
    EXPENSES("Expenses"),
    INCOME("Income"),
    NET("Net");

    fun toReportsFlowOrDefault(): ReportsFlow = when (this) {
        INCOME -> ReportsFlow.INCOME
        else -> ReportsFlow.EXPENSES
    }

    companion object {
        fun fromReportsFlow(flow: ReportsFlow): ComparisonMode = when (flow) {
            ReportsFlow.INCOME -> INCOME
            ReportsFlow.EXPENSES -> EXPENSES
        }
    }
}

/**
 * Sorting choices for category comparison cards.
 */
enum class ComparisonSortOption(val label: String) {
    HIGHEST("Highest"),
    BIGGEST_INCREASE("Biggest ↑"),
    BIGGEST_DROP("Biggest ↓"),
    PERCENT_CHANGE("% Change")
}

/**
 * Quick status filters for category comparison cards.
 */
enum class ComparisonFilterOption(val label: String) {
    ALL("All"),
    INCREASED("Increased"),
    DECREASED("Decreased"),
    NEW_ITEMS("New"),
    STOPPED("Stopped")
}

/**
 * Time window for month-over-month category comparisons.
 */
enum class ComparisonWindow(
    val monthsCount: Int,
    val label: String
) {
    THREE_MONTHS(3, "3 Months"),
    SIX_MONTHS(6, "6 Months")
}

/**
 * Total spent or earned in a specific month for a category.
 */
data class CategoryMonthTotal(
    val month: YearMonth,
    val amount: Double,
    val formattedAmount: String
)

/**
 * Monthly Income vs Expense vs Net summary for the Net comparison mode.
 */
data class NetMonthSummary(
    val month: YearMonth,
    val income: Double,
    val expense: Double,
    val net: Double,
    val savingsRatePct: Double
)

/**
 * Category comparison model containing multi-month history,
 * sparkline data points, window averages, and delta metrics.
 */
data class CategoryComparisonItem(
    val category: String,
    val flow: ReportsFlow = ReportsFlow.EXPENSES,
    val monthlyTotals: List<CategoryMonthTotal> = emptyList(),
    val baselineMonth: YearMonth,
    val targetMonth: YearMonth,
    val baselineAmount: Double = 0.0,
    val targetAmount: Double = 0.0,
    val changeAmount: Double = 0.0,
    val percentageChange: Double = 0.0,
    val isNew: Boolean = false,
    val isEliminated: Boolean = false,
    val peakAmount: Double = 0.0,
    val lowestAmount: Double = 0.0,
    val averageAmount: Double = 0.0,
    val changeFromAverageAmount: Double = 0.0,
    val percentageFromAverage: Double = 0.0
) {
    /**
     * Normalized values between 0.0 and 1.0 for rendering the sparkline.
     * If all amounts are equal or 0, returns mid-line (0.5).
     */
    val sparklinePoints: List<Float>
        get() {
            if (monthlyTotals.isEmpty()) return emptyList()
            val amounts = monthlyTotals.map { it.amount }
            val max = amounts.maxOrNull() ?: 0.0
            val min = amounts.minOrNull() ?: 0.0
            val range = max - min

            if (range <= 0.0001) {
                return amounts.map { if (it > 0.0) 0.5f else 0.0f }
            }

            return amounts.map { ((it - min) / range).toFloat() }
        }
}

/**
 * High-level summary of total spending, income, or net cash flow across the comparison window.
 */
data class ComparisonOverviewSummary(
    val flow: ReportsFlow = ReportsFlow.EXPENSES,
    val comparisonMode: ComparisonMode = ComparisonMode.EXPENSES,
    val months: List<YearMonth> = emptyList(),
    val totalMonthlyTotals: List<CategoryMonthTotal> = emptyList(),
    val totalBaselineAmount: Double = 0.0,
    val totalTargetAmount: Double = 0.0,
    val totalChangeAmount: Double = 0.0,
    val totalPercentageChange: Double = 0.0,
    val topIncreasedCategory: String? = null,
    val topIncreasedAmount: Double = 0.0,
    val topDecreasedCategory: String? = null,
    val topDecreasedAmount: Double = 0.0,
    val averageMonthlyAmount: Double = 0.0,
    val changeFromAverageAmount: Double = 0.0,
    val percentageFromAverage: Double = 0.0,
    val isTargetMonthInProgress: Boolean = false,
    val targetElapsedDays: Int = 0,
    val targetTotalDays: Int = 0,
    val projectedTargetAmount: Double? = null,
    val baselineSameDayAmount: Double? = null,
    val netMonthlySummaries: List<NetMonthSummary> = emptyList(),
    val currentSavingsRatePct: Double? = null,
    val baselineSavingsRatePct: Double? = null,
    val averageSavingsRatePct: Double? = null
) {
    val sparklinePoints: List<Float>
        get() {
            if (totalMonthlyTotals.isEmpty()) return emptyList()
            val amounts = totalMonthlyTotals.map { it.amount }
            val max = amounts.maxOrNull() ?: 0.0
            val min = amounts.minOrNull() ?: 0.0
            val range = max - min

            if (range <= 0.0001) {
                return amounts.map { if (it > 0.0) 0.5f else 0.0f }
            }

            return amounts.map { ((it - min) / range).toFloat() }
        }
}

/**
 * Compact INR formatting helpers so 6-month charts and delta badges stay legible on narrow phones.
 */
object ComparisonFormatters {
    fun formatCompactInr(amount: Double): String {
        val sign = if (amount < -0.005) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 10_000_000.0 -> "${sign}₹${trimZero(absVal / 10_000_000.0)}Cr"
            absVal >= 100_000.0 -> "${sign}₹${trimZero(absVal / 100_000.0)}L"
            absVal >= 1_000.0 -> "${sign}₹${trimZero(absVal / 1_000.0)}k"
            absVal < 0.005 -> "₹0"
            else -> "${sign}₹${Math.round(absVal)}"
        }
    }

    fun formatSignedCompactInr(amount: Double): String {
        if (abs(amount) < 0.005) return "₹0"
        val prefix = if (amount > 0) "+" else "-"
        return "$prefix${formatCompactInr(abs(amount))}"
    }

    private fun trimZero(value: Double): String {
        val formatted = String.format(Locale.ENGLISH, "%.1f", value)
        return if (formatted.endsWith(".0")) formatted.dropLast(2) else formatted
    }
}

/**
 * Pure filter + sort pipeline for Compare tab category cards.
 */
fun filterAndSortComparisonItems(
    items: List<CategoryComparisonItem>,
    filter: ComparisonFilterOption,
    sort: ComparisonSortOption
): List<CategoryComparisonItem> {
    val filtered = when (filter) {
        ComparisonFilterOption.ALL -> items
        ComparisonFilterOption.INCREASED -> items.filter { it.changeAmount > 0.005 }
        ComparisonFilterOption.DECREASED -> items.filter { it.changeAmount < -0.005 }
        ComparisonFilterOption.NEW_ITEMS -> items.filter { it.isNew }
        ComparisonFilterOption.STOPPED -> items.filter { it.isEliminated }
    }

    return when (sort) {
        ComparisonSortOption.HIGHEST -> filtered.sortedWith(
            compareByDescending<CategoryComparisonItem> { it.targetAmount }
                .thenByDescending { abs(it.changeAmount) }
        )
        ComparisonSortOption.BIGGEST_INCREASE -> filtered.sortedWith(
            compareByDescending<CategoryComparisonItem> { it.changeAmount }
                .thenByDescending { it.targetAmount }
        )
        ComparisonSortOption.BIGGEST_DROP -> filtered.sortedWith(
            compareBy<CategoryComparisonItem> { it.changeAmount }
                .thenByDescending { it.baselineAmount }
        )
        ComparisonSortOption.PERCENT_CHANGE -> filtered.sortedWith(
            compareByDescending<CategoryComparisonItem> { abs(it.percentageChange) }
                .thenByDescending { abs(it.changeAmount) }
        )
    }
}
