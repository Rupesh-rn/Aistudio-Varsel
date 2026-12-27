package com.varsel.expensetracker.ui.reports

import com.varsel.expensetracker.domain.engine.InsightsSummary
import com.varsel.expensetracker.domain.engine.MonthlySplitTrendPoint
import com.varsel.expensetracker.domain.engine.PayeeBreakdownResult
import com.varsel.expensetracker.domain.engine.PayeeFilter
import com.varsel.expensetracker.domain.engine.PayeeOverrides
import com.varsel.expensetracker.domain.model.FinancialEventStatusFilter
import com.varsel.expensetracker.domain.model.FinancialEventStatusSummary
import com.varsel.expensetracker.util.AppError
import java.time.YearMonth
import java.time.LocalDate

/**
 * Complete UI state for the Reports feature.
 *
 * Rendering belongs in ReportsScreen and its smaller UI components.
 * Business calculations belong in ReportsViewModel.
 */
data class ReportsUiState(

    val isLoading: Boolean = true,

    val errorMessage: String? = null,
    val error: AppError? = null,

    /**
 * Current user-selected reporting period.
 */
val periodFilter: PeriodFilter = PeriodFilter.THIS_MONTH,

/**
 * Custom range start date.
 *
 * Used only when periodFilter == CUSTOM.
 */
val customStartDate: LocalDate = LocalDate.now()
    .withDayOfMonth(1),

/**
 * Custom range end date.
 *
 * Used only when periodFilter == CUSTOM.
 */
val customEndDate: LocalDate = LocalDate.now(),

    /**
     * Currently selected reporting period.
     */
    val period: ReportPeriod = ReportPeriod.MONTH,

    /**
     * Currently selected month (or anchor month for 3M/6M).
     */
    val selectedMonth: YearMonth = YearMonth.now(),

    /**
     * Start month when period == CUSTOM.
     */
    val customStartMonth: YearMonth = YearMonth.now().minusMonths(2),

    /**
     * End month when period == CUSTOM.
     */
    val customEndMonth: YearMonth = YearMonth.now(),

    /**
     * Currently selected account IDs.
     *
     * Empty means "All Accounts".
     *
     * A Set is used intentionally because the filter can later
     * support selecting multiple accounts.
     */
    val selectedAccountIds: Set<String> = emptySet(),

    /**
     * Accounts available to the Reports filter.
     */
    val accounts: List<ReportsAccount> = emptyList(),

    /**
     * Currently selected top-level money-flow view.
     */
    val selectedFlow: ReportsFlow = ReportsFlow.EXPENSES,

    /**
     * Selected expense category.
     *
     * null means Overall.
     */
    val selectedExpenseCategory: String? = null,

    /**
     * Whether inline multi-category selection mode is active
     * in the Expenses Breakdown section.
     */
    val isExpenseSelectionMode: Boolean = false,

    /**
     * Set of expense categories selected for combined total calculation
     * right on the Reports page.
     */
    val selectedExpenseCategories: Set<String> = emptySet(),

    /**
     * Selected income category.
     *
     * null means Overall.
     */
    val selectedIncomeCategory: String? = null,

    /**
     * Monthly cash-flow summary.
     */
    val cashFlow: ReportsCashFlow = ReportsCashFlow(),

    /**
     * Expense categories for the selected period/filter.
     */
    val expenseCategories: List<ReportsExpenseCategory> = emptyList(),

    /**
     * Income categories for the selected period/filter.
     */
    val incomeCategories: List<ReportsIncomeCategory> = emptyList(),

    /**
     * Financial Events for the selected period/filter.
     */
    val financialEvents: List<ReportsFinancialEvent> = emptyList(),

    /**
     * Active status filter for the Reports Financial Events card.
     */
    val selectedEventStatusFilter: FinancialEventStatusFilter = FinancialEventStatusFilter.ALL,

    /**
     * Detailed category drill-down state.
     */
    val drillDownState: CategoryDrillDownState = CategoryDrillDownState(),

    /**
     * Active tab on the Reports screen (Overview vs Compare/Trends).
     */
    val currentTab: ReportsTab = ReportsTab.OVERVIEW,

    /**
     * Time window for month-over-month category comparisons.
     */
    val comparisonWindow: ComparisonWindow = ComparisonWindow.THREE_MONTHS,

    /**
     * Selected flow for the comparison view (Expenses vs Income).
     */
    val comparisonFlow: ReportsFlow = ReportsFlow.EXPENSES,

    /**
     * Selected metric mode for the comparison view (Expenses vs Income vs Net).
     */
    val comparisonMode: ComparisonMode = ComparisonMode.EXPENSES,

    /**
     * Active sorting option for category comparison cards.
     */
    val comparisonSort: ComparisonSortOption = ComparisonSortOption.HIGHEST,

    /**
     * Active status filter for category comparison cards.
     */
    val comparisonFilter: ComparisonFilterOption = ComparisonFilterOption.ALL,

    /**
     * List of category comparison items with multi-month data and sparklines.
     */
    val comparisonItems: List<CategoryComparisonItem> = emptyList(),

    /**
     * Overall summary of trends across all categories in the comparison window.
     */
    val comparisonSummary: ComparisonOverviewSummary? = null,

    /**
     * 50/30/20 Needs vs. Wants vs. Savings summary for the active period.
     */
    val insightsSummary: InsightsSummary = InsightsSummary(),

    /**
     * Selected history window (3M / 6M) for the Insights stacked split trend card.
     */
    val insightsTrendWindow: ComparisonWindow = ComparisonWindow.THREE_MONTHS,

    /**
     * Multi-month 50/30/20 split history points for the Insights trend chart.
     */
    val insightsTrendPoints: List<MonthlySplitTrendPoint> = emptyList(),

    /**
     * One-shot snackbar feedback (with optional Undo payload) after quick reclassification.
     */
    val insightsFeedback: InsightsFeedback? = null,

    /**
     * Switchable lens inside the Overview Breakdown card (Categories vs. Payees).
     */
    val breakdownLens: BreakdownLens = BreakdownLens.CATEGORIES,

    /**
     * Filter for the Payees lens inside the Overview Breakdown card.
     */
    val selectedPayeeFilter: PayeeFilter = PayeeFilter.ALL,

    /**
     * Grouped Top Merchants & Payees for Expenses in the active period/account filter.
     */
    val expensePayeeBreakdown: PayeeBreakdownResult = PayeeBreakdownResult(),

    /**
     * Grouped Top Payers / Sources for Income in the active period/account filter.
     */
    val incomePayeeBreakdown: PayeeBreakdownResult = PayeeBreakdownResult(),

    /**
     * One-shot snackbar feedback (with optional Undo snapshot) after payee edits.
     */
    val payeeFeedback: PayeeFeedback? = null
) {

    /**
     * Category comparison items after applying the active Compare filter and sort order.
     */
    val displayedComparisonItems: List<CategoryComparisonItem>
        get() = filterAndSortComparisonItems(
            items = comparisonItems,
            filter = comparisonFilter,
            sort = comparisonSort
        )

    /**
     * True when the report represents all accounts.
     */
    val isAllAccountsSelected: Boolean
        get() = selectedAccountIds.isEmpty()

    /**
     * Financial Events matching the selected status filter.
     */
    val filteredFinancialEvents: List<ReportsFinancialEvent>
        get() = financialEvents.filter { event ->
            selectedEventStatusFilter.matches(event.statusSummary.status)
        }

    /**
     * Total remaining reimbursements expected across open Financial Events in this period.
     */
    val totalPendingEventDues: Double
        get() = financialEvents.sumOf { it.statusSummary.remainingDue }

    /**
     * Selected expense category model.
     */
    val selectedExpenseCategoryModel: ReportsExpenseCategory?
        get() = selectedExpenseCategory?.let { category ->
            expenseCategories.firstOrNull {
                it.category == category
            }
        }

    /**
     * Expense categories currently highlighted in the chart/list.
     * Uses multi-selection when active, otherwise falls back to single drill-down selection.
     */
    val activeExpenseCategorySelection: Set<String>
        get() = if (selectedExpenseCategories.isNotEmpty()) {
            selectedExpenseCategories
        } else {
            setOfNotNull(selectedExpenseCategory)
        }

    /**
     * Matching expense category models for the active selection.
     */
    val selectedExpenseCategoryModels: List<ReportsExpenseCategory>
        get() = expenseCategories.filter { it.category in activeExpenseCategorySelection }

    /**
     * Total expense across all categories in the current report period.
     */
    val totalExpenseBreakdownAmount: Double
        get() = expenseCategories.sumOf { it.totalAmount }

    /**
     * Combined total expense of the selected categories only.
     */
    val selectedExpenseTotal: Double
        get() = selectedExpenseCategoryModels.sumOf { it.totalAmount }

    /**
     * Percentage share of total expenses represented by the selected categories.
     */
    val selectedExpensePercentage: Double
        get() = if (totalExpenseBreakdownAmount > 0.0) {
            (selectedExpenseTotal / totalExpenseBreakdownAmount) * 100.0
        } else {
            0.0
        }

    /**
     * Selected income category model.
     */
    val selectedIncomeCategoryModel: ReportsIncomeCategory?
        get() = selectedIncomeCategory?.let { category ->
            incomeCategories.firstOrNull {
                it.category == category
            }
        }

    /**
     * User-facing account filter label.
     */
    val accountFilterLabel: String
        get() {
            if (selectedAccountIds.isEmpty()) {
                return "All Accounts"
            }

            if (selectedAccountIds.size == 1) {
                val account = accounts.firstOrNull {
                    it.accountId == selectedAccountIds.first()
                }

                return account?.displayName
                    ?: if (selectedAccountIds.first() == ReportsAccount.CASH_ID) "Cash" else "1 Account"
            }

            return "${selectedAccountIds.size} Accounts"
        }

    /**
     * Formatted string for the current reporting period.
     * When in COMPARE tab, dynamically reflects the selected 3M / 6M comparison window.
     */
    val formattedPeriodLabel: String
        get() {
            val monthYearFormatter = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)
            val fullMonthYearFormatter = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH)
            val dateFormatter = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)

            if (currentTab == ReportsTab.COMPARE) {
                val monthsCount = comparisonWindow.monthsCount
                val startMonth = selectedMonth.minusMonths((monthsCount - 1).toLong())
                return "${startMonth.format(monthYearFormatter)} – ${selectedMonth.format(monthYearFormatter)}"
            }

            return when (periodFilter) {
                PeriodFilter.THIS_MONTH -> {
                    selectedMonth.format(fullMonthYearFormatter)
                }
                PeriodFilter.LAST_3_MONTHS -> {
                    val startMonth = selectedMonth.minusMonths(2)
                    "${startMonth.format(monthYearFormatter)} – ${selectedMonth.format(monthYearFormatter)}"
                }
                PeriodFilter.LAST_6_MONTHS -> {
                    val startMonth = selectedMonth.minusMonths(5)
                    "${startMonth.format(monthYearFormatter)} – ${selectedMonth.format(monthYearFormatter)}"
                }
                PeriodFilter.YEAR_TO_DATE -> {
                    val startMonth = selectedMonth.withMonth(1)
                    if (selectedMonth.monthValue == 1) {
                        startMonth.format(fullMonthYearFormatter)
                    } else {
                        "${startMonth.format(monthYearFormatter)} – ${selectedMonth.format(monthYearFormatter)}"
                    }
                }
                PeriodFilter.CUSTOM -> {
                    "${customStartDate.format(dateFormatter)} – ${customEndDate.format(dateFormatter)}"
                }
            }
        }

    val isPreviousPeriodEnabled: Boolean
        get() {
            if (currentTab == ReportsTab.COMPARE) return true
            return periodFilter != PeriodFilter.CUSTOM
        }

    val isNextPeriodEnabled: Boolean
        get() {
            if (currentTab == ReportsTab.COMPARE) return true
            if (periodFilter == PeriodFilter.CUSTOM) return false
            val currentMonth = YearMonth.now()
            if (periodFilter == PeriodFilter.YEAR_TO_DATE) {
                return selectedMonth < currentMonth
            }
            return true
        }

    /**
     * Actual inclusive date range represented by the report.
     */
    val dateRange: ReportDateRange
    get() {

        return when (periodFilter) {

            PeriodFilter.THIS_MONTH -> {

                ReportDateRange(
                    startDate =
                        selectedMonth
                            .atDay(1),

                    endDate =
                        selectedMonth
                            .atEndOfMonth()
                )
            }

            PeriodFilter.LAST_3_MONTHS -> {

                val startMonth =
                    selectedMonth
                        .minusMonths(2)

                ReportDateRange(
                    startDate =
                        startMonth.atDay(1),

                    endDate =
                        selectedMonth.atEndOfMonth()
                )
            }

            PeriodFilter.LAST_6_MONTHS -> {

                val startMonth =
                    selectedMonth
                        .minusMonths(5)

                ReportDateRange(
                    startDate =
                        startMonth.atDay(1),

                    endDate =
                        selectedMonth.atEndOfMonth()
                )
            }

            PeriodFilter.YEAR_TO_DATE -> {

                ReportDateRange(
                    startDate =
                        selectedMonth
                            .withMonth(1)
                            .atDay(1),

                    endDate =
                        selectedMonth
                            .atEndOfMonth()
                )
            }

            PeriodFilter.CUSTOM -> {

                ReportDateRange(
                    startDate =
                        customStartDate,

                    endDate =
                        customEndDate
                )
            }
        }
    }
}

/**
 * Reporting period.
 *
 * MONTH is the only active period at this stage.
 *
 * WEEK / QUARTER / YEAR / CUSTOM are included now so that
 * future report filtering can be added without changing
 * the architecture.
 */
enum class ReportPeriod {
    WEEK,
    MONTH,
    QUARTER,
    YEAR,
    CUSTOM
}

/**
 * Account displayed by the Reports filter.
 *
 * The full account number is never stored/displayed here.
 */
data class ReportsAccount(

    /**
     * Stable internal account identifier.
     */
    val accountId: String,

    /**
     * Last four digits for safe display.
     */
    val accountLast4: String?,

    /**
     * Bank name if available.
     */
    val bankName: String? = null
) {

    companion object {
        const val CASH_ID = "ACCOUNT_CASH"
    }

    val displayName: String
        get() = when {
            accountId == CASH_ID -> "Cash"
            !bankName.isNullOrBlank() && !accountLast4.isNullOrBlank() -> "$bankName (•••• $accountLast4)"
            !bankName.isNullOrBlank() -> bankName
            !accountLast4.isNullOrBlank() -> "Account ••••$accountLast4"
            else -> "Account"
        }
}

/**
 * Top-level money-flow section.
 */
enum class ReportsFlow {
    EXPENSES,
    INCOME
}

enum class BreakdownLens {
    CATEGORIES,
    PAYEES
}

/**
 * Monthly cash-flow totals.
 */
data class ReportsCashFlow(

    /**
     * Actual income after excluding reimbursements
     * and account transfers.
     */
    val actualIncome: Double = 0.0,

    /**
     * Effective expense after excluding transfers
     * and subtracting reimbursements.
     */
    val effectiveExpense: Double = 0.0,

    /**
     * actualIncome - effectiveExpense.
     */
    val netCashFlow: Double = 0.0
)

/**
 * Expense category summary.
 */
data class ReportsExpenseCategory(

    val category: String,

    val totalAmount: Double = 0.0,

    val normalAmount: Double = 0.0,

    val financialEventAmount: Double = 0.0,

    val reimbursedAmount: Double = 0.0,

    val effectiveFinancialEventAmount: Double = 0.0
)

/**
 * Income category summary.
 */
data class ReportsIncomeCategory(

    val category: String,

    val totalAmount: Double = 0.0
)

/**
 * Financial Event summary used by Reports.
 */
data class ReportsFinancialEvent(

    val transactionLinkId: String,

    val groupName: String,

    val category: String,

    val expenseAmount: Double = 0.0,

    val reimbursedAmount: Double = 0.0,

    val effectiveCost: Double = 0.0,

    val totalEventExpense: Double = 0.0,

    val totalEventReimbursement: Double = 0.0,

    val isFinalMonth: Boolean = true,

    val coveredMonths: List<YearMonth> = emptyList(),

    val statusSummary: FinancialEventStatusSummary = FinancialEventStatusSummary(),

    val isManuallySettled: Boolean = false,

    val expectedReimbursement: Double? = null
)

/**
 * Feedback emitted after reclassifying a category's 50/30/20 bucket from Reports → Insights.
 */
data class InsightsFeedback(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val categoryName: String? = null,
    val previousExplicitBucket: String? = null,
    val createdCategoryId: Long? = null
)

/**
 * Feedback emitted after renaming, merging, reclassifying, or naming an unrecognized payee.
 */
data class PayeeFeedback(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val previousOverrides: PayeeOverrides? = null,
    val updatedTransactionId: Long? = null,
    val previousTransactionDescription: String? = null
)

