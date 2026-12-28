package com.varsel.expensetracker.ui.reports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varsel.expensetracker.domain.engine.PayeeFilter
import com.varsel.expensetracker.domain.engine.PayeeSummary
import com.varsel.expensetracker.domain.model.FinancialEventStatusFilter
import com.varsel.expensetracker.ui.navigation.LocalFloatingNavPadding
import com.varsel.expensetracker.ui.reports.components.CategoryComparisonView
import com.varsel.expensetracker.ui.reports.components.CategoryDrillDownBottomSheet
import com.varsel.expensetracker.ui.reports.components.ExpenseCategoryChart
import com.varsel.expensetracker.ui.reports.components.ExpenseCategoryList
import com.varsel.expensetracker.ui.reports.components.ExpenseCategorySelectionSummary
import com.varsel.expensetracker.ui.reports.components.FinancialEventsCard
import com.varsel.expensetracker.ui.reports.components.IncomeCategoryChart
import com.varsel.expensetracker.ui.reports.components.IncomeCategoryList
import com.varsel.expensetracker.ui.reports.components.MoneyFlowCard
import com.varsel.expensetracker.ui.reports.components.NetCashFlowCard
import com.varsel.expensetracker.ui.reports.components.PayeeBreakdownSection
import com.varsel.expensetracker.ui.reports.components.ReportFilterSheet
import com.varsel.expensetracker.ui.reports.components.ReportsHeader
import com.varsel.expensetracker.ui.reports.components.ReportsStickyControls
import com.varsel.expensetracker.ui.reports.components.ReportsTabSelector
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import com.varsel.expensetracker.domain.model.SpendingBucket
import com.varsel.expensetracker.ui.components.InlineErrorView
import com.varsel.expensetracker.ui.reports.components.ReportsInsightsView
import com.varsel.expensetracker.util.AppError
import kotlinx.coroutines.launch

/**
 * Production Reports screen.
 *
 * The complete report page uses one vertical scroll container.
 *
 * This is intentional:
 * - Header
 * - Net Cash Flow
 * - Money Flow
 * - Donut chart
 * - Category list
 * - Financial Events
 *
 * all belong to the same report page and should scroll together.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel = hiltViewModel(),
    onBackClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onTransactionClick: (Long) -> Unit = {},
    onFinancialEventClick: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var filterSheetVisible by remember {
        mutableStateOf(false)
    }

    val filterSheetState =
        androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        )

    val drillDownSheetState =
        androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        )

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()

    var reopenDrillDownAfterNav by rememberSaveable { mutableStateOf(false) }
    var hasPausedDrillDownForNav by rememberSaveable { mutableStateOf(false) }
    var isClosingDrillDownForNav by remember { mutableStateOf(false) }

    LaunchedEffect(reopenDrillDownAfterNav, lifecycleState) {
        if (!reopenDrillDownAfterNav) return@LaunchedEffect
        if (!lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
            hasPausedDrillDownForNav = true
        } else if (hasPausedDrillDownForNav) {
            reopenDrillDownAfterNav = false
            hasPausedDrillDownForNav = false
        }
    }

    val navigateFromDrillDown: (() -> Unit) -> Unit = { action ->
        if (!isClosingDrillDownForNav) {
            isClosingDrillDownForNav = true
            scope.launch {
                try {
                    drillDownSheetState.hide()
                    reopenDrillDownAfterNav = true
                    hasPausedDrillDownForNav = false
                    action()
                } finally {
                    isClosingDrillDownForNav = false
                }
            }
        }
    }

    val insightsFeedback = uiState.insightsFeedback
    LaunchedEffect(insightsFeedback?.id) {
        if (insightsFeedback != null) {
            val result = snackbarHostState.showSnackbar(
                message = insightsFeedback.message,
                actionLabel = if (insightsFeedback.categoryName != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && insightsFeedback.categoryName != null) {
                viewModel.undoInsightsFeedback(insightsFeedback)
            } else {
                viewModel.consumeInsightsFeedback()
            }
        }
    }

    val payeeFeedback = uiState.payeeFeedback
    LaunchedEffect(payeeFeedback?.id) {
        if (payeeFeedback != null) {
            val canUndo = payeeFeedback.previousOverrides != null
            val result = snackbarHostState.showSnackbar(
                message = payeeFeedback.message,
                actionLabel = if (canUndo) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && canUndo) {
                viewModel.undoPayeeFeedback(payeeFeedback)
            } else {
                viewModel.consumePayeeFeedback()
            }
        }
    }

    ReportsScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onExportClick = onExportClick,

        onPreviousMonth =
            viewModel::previousMonth,

        onNextMonth =
            viewModel::nextMonth,

        onSelectMonth =
            viewModel::selectMonth,

        onFilterClick = {
            filterSheetVisible = true
        },

        onTabSelected =
            viewModel::selectReportsTab,

        onComparisonWindowSelected =
            viewModel::selectComparisonWindow,

        onComparisonFlowSelected =
            viewModel::selectComparisonFlow,

        onComparisonModeSelected =
            viewModel::selectComparisonMode,

        onComparisonSortSelected =
            viewModel::selectComparisonSort,

        onComparisonFilterSelected =
            viewModel::selectComparisonFilter,

        onComparisonCategoryClick = { category ->
            viewModel.openComparisonCategoryDrillDown(category)
        },

        onFlowSelected =
            viewModel::selectFlow,

        onExpenseCategorySelected = {
            if (it == null) {
                viewModel.clearCategorySelection()
            } else {
                viewModel.selectExpenseCategory(it)
            }
        },

        onToggleExpenseSelectionMode =
            viewModel::toggleExpenseSelectionMode,

        onExpenseCategoryLongPress =
            viewModel::enterExpenseSelectionModeWith,

        onRemoveSelectedExpenseCategory =
            viewModel::toggleExpenseCategorySelection,

        onSelectAllExpenseCategories =
            viewModel::selectAllExpenseCategories,

        onClearExpenseCategorySelection =
            viewModel::clearExpenseCategorySelection,

        onInspectExpenseCategory = { category ->
            viewModel.openCategoryDrillDown(category, ReportsFlow.EXPENSES)
        },

        onIncomeCategorySelected = {
            if (it == null) {
                viewModel.clearCategorySelection()
            } else {
                viewModel.selectIncomeCategory(it)
            }
        },

        onFinancialEventClick =
            onFinancialEventClick,

        onEventStatusFilterSelected =
            viewModel::selectEventStatusFilter,

        onInsightsTrendWindowSelected =
            viewModel::selectInsightsTrendWindow,

        onReassignCategoryBucket =
            viewModel::reassignCategoryBucket,

        onBreakdownLensSelected =
            viewModel::selectBreakdownLens,

        onPayeeFilterSelected =
            viewModel::selectPayeeFilter,

        onPayeeClick = { payee ->
            viewModel.openPayeeDrillDown(payee, uiState.selectedFlow)
        },

        onRetry =
            viewModel::retry
    )

    if (filterSheetVisible) {

        ReportFilterSheet(
            accounts =
                uiState.accounts,

            selectedAccountIds =
                uiState.selectedAccountIds,

                selectedPeriod =
        uiState.periodFilter,

    customStartDate =
        uiState.customStartDate,

    customEndDate =
        uiState.customEndDate,

    onPeriodSelected =
        viewModel::selectPeriod,

    onCustomDateRangeSelected =
        viewModel::setCustomDateRange,

            sheetState =
                filterSheetState,

            onDismiss = {
                filterSheetVisible = false
            },

            onApply = { selectedAccounts ->

                viewModel.setSelectedAccounts(
                    selectedAccounts
                )

                scope.launch {
                    filterSheetState.hide()
                    filterSheetVisible = false
                }
            }
        )
    }

    if (uiState.drillDownState.isVisible && !reopenDrillDownAfterNav) {
        val activeMergeCandidates = if (uiState.drillDownState.flow == ReportsFlow.EXPENSES) {
            uiState.expensePayeeBreakdown.payees
        } else {
            uiState.incomePayeeBreakdown.payees
        }
        CategoryDrillDownBottomSheet(
            state = uiState.drillDownState,
            sheetState = drillDownSheetState,
            onDismiss = {
                scope.launch {
                    drillDownSheetState.hide()
                    reopenDrillDownAfterNav = false
                    hasPausedDrillDownForNav = false
                    viewModel.dismissCategoryDrillDown()
                }
            },
            onSearchQueryChange = viewModel::updateDrillDownSearch,
            onSelectMonthFilter = viewModel::selectDrillDownMonthFilter,
            onTransactionClick = { transactionId ->
                navigateFromDrillDown { onTransactionClick(transactionId) }
            },
            onFinancialEventClick = { eventLinkId ->
                navigateFromDrillDown { onFinancialEventClick(eventLinkId) }
            },
            mergeCandidates = activeMergeCandidates,
            onRenamePayee = viewModel::renameActivePayee,
            onMergePayeeInto = viewModel::mergeActivePayeeInto,
            onSetPayeeType = viewModel::setActivePayeeType,
            onResetPayee = viewModel::resetActivePayeeOverrides,
            onAssignUnrecognizedPayee = viewModel::assignUnrecognizedTransactionPayee
        )
    }
}

@Composable
private fun ReportsScreenContent(
    uiState: ReportsUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onExportClick: () -> Unit = {},
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMonth: (java.time.YearMonth) -> Unit,
    onFilterClick: () -> Unit,
    onTabSelected: (ReportsTab) -> Unit,
    onComparisonWindowSelected: (ComparisonWindow) -> Unit,
    onComparisonFlowSelected: (ReportsFlow) -> Unit,
    onComparisonModeSelected: (ComparisonMode) -> Unit,
    onComparisonSortSelected: (ComparisonSortOption) -> Unit,
    onComparisonFilterSelected: (ComparisonFilterOption) -> Unit,
    onComparisonCategoryClick: (String) -> Unit,
    onFlowSelected: (ReportsFlow) -> Unit,
    onExpenseCategorySelected: (String?) -> Unit,
    onToggleExpenseSelectionMode: () -> Unit,
    onExpenseCategoryLongPress: (String) -> Unit,
    onRemoveSelectedExpenseCategory: (String) -> Unit,
    onSelectAllExpenseCategories: () -> Unit,
    onClearExpenseCategorySelection: () -> Unit,
    onInspectExpenseCategory: (String) -> Unit,
    onIncomeCategorySelected: (String?) -> Unit,
    onFinancialEventClick: (String) -> Unit,
    onEventStatusFilterSelected: (FinancialEventStatusFilter) -> Unit,
    onInsightsTrendWindowSelected: (ComparisonWindow) -> Unit,
    onReassignCategoryBucket: (String, SpendingBucket) -> Unit,
    onBreakdownLensSelected: (BreakdownLens) -> Unit,
    onPayeeFilterSelected: (PayeeFilter) -> Unit,
    onPayeeClick: (PayeeSummary) -> Unit,
    onRetry: () -> Unit = {}
) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        when {

            uiState.isLoading -> {

                CircularProgressIndicator(
                    modifier =
                        Modifier.align(
                            Alignment.Center
                        )
                )
            }

            uiState.error != null || uiState.errorMessage != null -> {

                InlineErrorView(
                    error = uiState.error ?: AppError.Unknown(uiState.errorMessage ?: "Unable to prepare report"),
                    onRetry = onRetry,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            }

            else -> {
                val scrollState = rememberScrollState()

                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Pinned Header Section (Date navigation + 3M/6M window selector + filter)
                    ReportsHeader(
                        periodLabel = uiState.formattedPeriodLabel,
                        isPreviousEnabled = uiState.isPreviousPeriodEnabled,
                        isNextEnabled = uiState.isNextPeriodEnabled,
                        accountFilterLabel = uiState.accountFilterLabel,
                        hasActiveAccountFilter = !uiState.isAllAccountsSelected,
                        showComparisonWindowSelector = uiState.currentTab == ReportsTab.COMPARE,
                        selectedComparisonWindow = uiState.comparisonWindow,
                        onComparisonWindowSelected = onComparisonWindowSelected,
                        onPreviousPeriod = onPreviousMonth,
                        onNextPeriod = onNextMonth,
                        selectedMonth = uiState.selectedMonth,
                        disableFutureMonths = uiState.periodFilter == PeriodFilter.YEAR_TO_DATE,
                        onSelectMonth = onSelectMonth,
                        onFilterClick = onFilterClick,
                        onBackClick = onBackClick,
                        onExportClick = onExportClick,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                    )

                    // Sticky Segment Controls (Overview vs Compare & Expenses vs Income)
                    // Remains pinned during scroll to prevent context loss
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.background,
                        shadowElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ReportsStickyControls(
                                selectedTab = uiState.currentTab,
                                onTabSelected = onTabSelected,
                                selectedFlow = if (uiState.currentTab == ReportsTab.COMPARE) uiState.comparisonFlow else uiState.selectedFlow,
                                onFlowSelected = { flow ->
                                    if (uiState.currentTab == ReportsTab.COMPARE) {
                                        onComparisonFlowSelected(flow)
                                    } else {
                                        onFlowSelected(flow)
                                    }
                                },
                                showNetOption = true,
                                selectedComparisonMode = uiState.comparisonMode,
                                onComparisonModeSelected = onComparisonModeSelected,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            if (scrollState.value > 0) {
                                androidx.compose.material3.HorizontalDivider(
                                    thickness = 0.6.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }

                    // Scrollable Report Body
                    val floatingNavPadding = LocalFloatingNavPadding.current
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 16.dp + floatingNavPadding
                            ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (uiState.currentTab) {
                            ReportsTab.OVERVIEW -> {
                                NetCashFlowCard(
                                    actualIncome = uiState.cashFlow.actualIncome,
                                    effectiveExpense = uiState.cashFlow.effectiveExpense,
                                    netCashFlow = uiState.cashFlow.netCashFlow
                                )

                                MoneyFlowCard(
                                    selectedFlow = uiState.selectedFlow,
                                    onFlowSelected = onFlowSelected,
                                    selectedLens = uiState.breakdownLens,
                                    onLensSelected = onBreakdownLensSelected
                                ) {
                                    AnimatedContent(
                                        targetState = uiState.breakdownLens to uiState.selectedFlow,
                                        transitionSpec = {
                                            fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                                        },
                                        label = "breakdown_lens_content"
                                    ) { (lens, flow) ->
                                        when {
                                            lens == BreakdownLens.PAYEES -> {
                                                PayeeBreakdownSection(
                                                    breakdown = if (flow == ReportsFlow.EXPENSES) {
                                                        uiState.expensePayeeBreakdown
                                                    } else {
                                                        uiState.incomePayeeBreakdown
                                                    },
                                                    selectedFilter = uiState.selectedPayeeFilter,
                                                    onFilterSelected = onPayeeFilterSelected,
                                                    onPayeeClick = onPayeeClick,
                                                    isIncome = flow == ReportsFlow.INCOME
                                                )
                                            }

                                            flow == ReportsFlow.EXPENSES -> {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                                ) {
                                                    ExpenseCategoryChart(
                                                        categories = uiState.expenseCategories,
                                                        selectedCategory = uiState.selectedExpenseCategory,
                                                        selectedCategories = uiState.selectedExpenseCategories,
                                                        isSelectionMode = uiState.isExpenseSelectionMode,
                                                        onCategoryClick = onExpenseCategorySelected,
                                                        onClearSelection = onClearExpenseCategorySelection
                                                    )

                                                    ExpenseCategorySelectionSummary(
                                                        isVisible = uiState.isExpenseSelectionMode,
                                                        selectedCategories = uiState.selectedExpenseCategories,
                                                        totalCategoriesCount = uiState.expenseCategories.count { it.totalAmount > 0.0 },
                                                        onRemoveCategory = onRemoveSelectedExpenseCategory,
                                                        onSelectAll = onSelectAllExpenseCategories,
                                                        onClearAll = onClearExpenseCategorySelection
                                                    )

                                                    ExpenseCategoryList(
                                                        categories = uiState.expenseCategories,
                                                        selectedCategory = uiState.selectedExpenseCategory,
                                                        selectedCategories = uiState.selectedExpenseCategories,
                                                        isSelectionMode = uiState.isExpenseSelectionMode,
                                                        onToggleSelectionMode = onToggleExpenseSelectionMode,
                                                        onCategorySelected = onExpenseCategorySelected,
                                                        onCategoryLongPress = onExpenseCategoryLongPress
                                                    )
                                                }
                                            }

                                            else -> {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                                ) {
                                                    IncomeCategoryChart(
                                                        categories = uiState.incomeCategories,
                                                        selectedCategory = uiState.selectedIncomeCategory,
                                                        onCategoryClick = onIncomeCategorySelected
                                                    )

                                                    IncomeCategoryList(
                                                        categories = uiState.incomeCategories,
                                                        selectedCategory = uiState.selectedIncomeCategory,
                                                        onCategorySelected = onIncomeCategorySelected
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                FinancialEventsCard(
                                    financialEvents = uiState.financialEvents,
                                    selectedStatusFilter = uiState.selectedEventStatusFilter,
                                    onStatusFilterSelected = onEventStatusFilterSelected,
                                    onFinancialEventClick = onFinancialEventClick
                                )
                            }

                            ReportsTab.COMPARE -> {
                                CategoryComparisonView(
                                    items = uiState.displayedComparisonItems,
                                    summary = uiState.comparisonSummary,
                                    selectedWindow = uiState.comparisonWindow,
                                    onCategoryClick = onComparisonCategoryClick,
                                    comparisonMode = uiState.comparisonMode,
                                    selectedSort = uiState.comparisonSort,
                                    onSortSelected = onComparisonSortSelected,
                                    selectedFilter = uiState.comparisonFilter,
                                    onFilterSelected = onComparisonFilterSelected,
                                    totalCategoryCount = uiState.comparisonItems.size
                                )
                            }

                            ReportsTab.INSIGHTS -> {
                                ReportsInsightsView(
                                    summary = uiState.insightsSummary,
                                    trendWindow = uiState.insightsTrendWindow,
                                    trendPoints = uiState.insightsTrendPoints,
                                    onTrendWindowSelected = onInsightsTrendWindowSelected,
                                    onReassignBucket = onReassignCategoryBucket,
                                    onInspectCategory = onInspectExpenseCategory
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    horizontal = 16.dp,
                    vertical = 12.dp + LocalFloatingNavPadding.current
                )
        )
    }
}
