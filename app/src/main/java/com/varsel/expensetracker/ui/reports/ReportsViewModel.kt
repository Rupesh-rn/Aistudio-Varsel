package com.varsel.expensetracker.ui.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.FinancialEventAllocationEntity
import com.varsel.expensetracker.data.preference.PayeeOverrideStore
import com.varsel.expensetracker.data.repository.CustomRuleRepository
import com.varsel.expensetracker.data.repository.FinancialEventAllocationRepository
import com.varsel.expensetracker.domain.engine.BudgetRuleCalculator
import com.varsel.expensetracker.domain.engine.CategoryExpenseInput
import com.varsel.expensetracker.domain.engine.FinancialEventStatusCalculator
import com.varsel.expensetracker.domain.engine.InsightsSummary
import com.varsel.expensetracker.domain.engine.MerchantPayeeEngine
import com.varsel.expensetracker.domain.engine.MonthlySplitTrendPoint
import com.varsel.expensetracker.domain.engine.PayeeFilter
import com.varsel.expensetracker.domain.engine.PayeeOverrides
import com.varsel.expensetracker.domain.engine.PayeeSummary
import com.varsel.expensetracker.domain.engine.PayeeType
import com.varsel.expensetracker.domain.model.FinancialEventStatusFilter
import com.varsel.expensetracker.domain.model.SpendingBucket
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionLinkGroup
import com.varsel.expensetracker.domain.model.TransactionRole
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.domain.repository.TransactionLinkGroupRepository
import com.varsel.expensetracker.domain.repository.TransactionRepository
import com.varsel.expensetracker.util.AppError
import com.varsel.expensetracker.util.AppErrorMessageMapper
import com.varsel.expensetracker.util.SafeErrorHandler
import com.varsel.expensetracker.util.SafeLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.text.NumberFormat
import java.util.Locale

/**
 * ViewModel for the production Reports feature.
 *
 * Responsibilities:
 *
 * - Observe transactions.
 * - Observe Financial Event groups.
 * - Build the available account list.
 * - Apply period filtering.
 * - Apply account filtering.
 * - Calculate cash flow.
 * - Calculate category reports.
 * - Calculate Financial Events.
 * - Manage report selections.
 *
 * IMPORTANT REPORTING RULE:
 *
 * A transaction linked to a Financial Event must NOT appear
 * inside its original transaction category.
 *
 * Instead:
 *
 *     linked expense transactions
 *                 +
 *     linked reimbursement transactions
 *                 ↓
 *          Financial Event
 *                 ↓
 *        effective cost
 *                 ↓
 *       Financial Event category
 *
 * Example:
 *
 *     Food transaction       ₹1,000
 *     Travel transaction     ₹1,500
 *     Uncategorized         ₹500
 *     Reimbursement        -₹2,000
 *     --------------------------------
 *     Financial Event        ₹1,000
 *
 * If the Financial Event category is Travel, only ₹1,000
 * is added to Travel.
 *
 * The original Food / Travel / Uncategorized transactions
 * disappear from normal category reporting.
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val transactionRepository: TransactionRepository,
    private val transactionLinkGroupRepository: TransactionLinkGroupRepository,
    private val financialEventAllocationRepository: FinancialEventAllocationRepository,
    private val categoryDao: CategoryDao,
    private val payeePreferences: PayeeOverrideStore,
    private val customRuleRepository: CustomRuleRepository
) : ViewModel() {

    companion object {
        const val KEY_PERIOD_FILTER = "reports_period_filter"
        const val KEY_REPORT_PERIOD = "reports_report_period"
        const val KEY_SELECTED_MONTH = "reports_selected_month"
        const val KEY_CUSTOM_START_DATE = "reports_custom_start_date"
        const val KEY_CUSTOM_END_DATE = "reports_custom_end_date"
        const val KEY_SELECTED_ACCOUNT_IDS = "reports_selected_account_ids"
        const val KEY_CURRENT_TAB = "reports_current_tab"
        const val KEY_SELECTED_FLOW = "reports_selected_flow"
        const val KEY_COMPARISON_WINDOW = "reports_comparison_window"
        const val KEY_COMPARISON_FLOW = "reports_comparison_flow"
        const val KEY_COMPARISON_MODE = "reports_comparison_mode"
        const val KEY_EVENT_STATUS_FILTER = "reports_event_status_filter"
        const val KEY_INSIGHTS_TREND_WINDOW = "reports_insights_trend_window"
        const val KEY_BREAKDOWN_LENS = "reports_breakdown_lens"
        const val KEY_PAYEE_FILTER = "reports_payee_filter"
    }

    private val initialPeriodFilter: PeriodFilter =
        savedStateHandle.get<String>(KEY_PERIOD_FILTER)?.let { name ->
            runCatching { PeriodFilter.valueOf(name) }.getOrNull()
        } ?: PeriodFilter.THIS_MONTH

    private val initialReportPeriod: ReportPeriod =
        savedStateHandle.get<String>(KEY_REPORT_PERIOD)?.let { name ->
            runCatching { ReportPeriod.valueOf(name) }.getOrNull()
        } ?: when (initialPeriodFilter) {
            PeriodFilter.THIS_MONTH, PeriodFilter.LAST_3_MONTHS, PeriodFilter.LAST_6_MONTHS -> ReportPeriod.MONTH
            PeriodFilter.YEAR_TO_DATE -> ReportPeriod.YEAR
            PeriodFilter.CUSTOM -> ReportPeriod.CUSTOM
        }

    private val initialSelectedMonth: YearMonth =
        savedStateHandle.get<String>(KEY_SELECTED_MONTH)?.let { str ->
            runCatching { YearMonth.parse(str) }.getOrNull()
        } ?: YearMonth.now()

    private val initialCustomStartDate: LocalDate =
        savedStateHandle.get<String>(KEY_CUSTOM_START_DATE)?.let { str ->
            runCatching { LocalDate.parse(str) }.getOrNull()
        } ?: LocalDate.now().withDayOfMonth(1)

    private val initialCustomEndDate: LocalDate =
        savedStateHandle.get<String>(KEY_CUSTOM_END_DATE)?.let { str ->
            runCatching { LocalDate.parse(str) }.getOrNull()
        } ?: LocalDate.now()

    private val initialSelectedAccountIds: Set<String> = when {
        savedStateHandle.contains(KEY_SELECTED_ACCOUNT_IDS) -> {
            val list = savedStateHandle.get<List<String>>(KEY_SELECTED_ACCOUNT_IDS)
            list?.toSet() ?: emptySet()
        }
        savedStateHandle.contains("accountId") -> {
            val singleId = savedStateHandle.get<String>("accountId")
            if (!singleId.isNullOrBlank()) setOf(singleId) else emptySet()
        }
        else -> emptySet()
    }

    private val initialCurrentTab: ReportsTab =
        savedStateHandle.get<String>(KEY_CURRENT_TAB)?.let { name ->
            runCatching { ReportsTab.valueOf(name) }.getOrNull()
        } ?: ReportsTab.OVERVIEW

    private val initialSelectedFlow: ReportsFlow =
        savedStateHandle.get<String>(KEY_SELECTED_FLOW)?.let { name ->
            runCatching { ReportsFlow.valueOf(name) }.getOrNull()
        } ?: ReportsFlow.EXPENSES

    private val initialComparisonWindow: ComparisonWindow =
        savedStateHandle.get<String>(KEY_COMPARISON_WINDOW)?.let { name ->
            runCatching { ComparisonWindow.valueOf(name) }.getOrNull()
        } ?: ComparisonWindow.THREE_MONTHS

    private val initialComparisonFlow: ReportsFlow =
        savedStateHandle.get<String>(KEY_COMPARISON_FLOW)?.let { name ->
            runCatching { ReportsFlow.valueOf(name) }.getOrNull()
        } ?: ReportsFlow.EXPENSES

    private val initialComparisonMode: ComparisonMode =
        savedStateHandle.get<String>(KEY_COMPARISON_MODE)?.let { name ->
            runCatching { ComparisonMode.valueOf(name) }.getOrNull()
        } ?: ComparisonMode.fromReportsFlow(initialComparisonFlow)

    private val initialEventStatusFilter: FinancialEventStatusFilter =
        savedStateHandle.get<String>(KEY_EVENT_STATUS_FILTER)?.let { name ->
            runCatching { FinancialEventStatusFilter.valueOf(name) }.getOrNull()
        } ?: FinancialEventStatusFilter.ALL

    private val initialInsightsTrendWindow: ComparisonWindow =
        savedStateHandle.get<String>(KEY_INSIGHTS_TREND_WINDOW)?.let { name ->
            runCatching { ComparisonWindow.valueOf(name) }.getOrNull()
        } ?: ComparisonWindow.THREE_MONTHS

    private val initialBreakdownLens: BreakdownLens =
        savedStateHandle.get<String>(KEY_BREAKDOWN_LENS)?.let { name ->
            runCatching { BreakdownLens.valueOf(name) }.getOrNull()
        } ?: BreakdownLens.CATEGORIES

    private val initialPayeeFilter: PayeeFilter =
        savedStateHandle.get<String>(KEY_PAYEE_FILTER)?.let { name ->
            runCatching { PayeeFilter.valueOf(name) }.getOrNull()
        } ?: PayeeFilter.ALL

    private val _uiState = MutableStateFlow(
        ReportsUiState(
            isLoading = true,
            periodFilter = initialPeriodFilter,
            period = initialReportPeriod,
            selectedMonth = initialSelectedMonth,
            customStartDate = initialCustomStartDate,
            customEndDate = initialCustomEndDate,
            selectedAccountIds = initialSelectedAccountIds,
            currentTab = initialCurrentTab,
            selectedFlow = initialSelectedFlow,
            comparisonWindow = initialComparisonWindow,
            comparisonFlow = initialComparisonFlow,
            comparisonMode = initialComparisonMode,
            selectedEventStatusFilter = initialEventStatusFilter,
            insightsTrendWindow = initialInsightsTrendWindow,
            breakdownLens = initialBreakdownLens,
            selectedPayeeFilter = initialPayeeFilter
        )
    )

    val uiState: StateFlow<ReportsUiState> =
        _uiState.asStateFlow()

    private val zoneId: ZoneId =
        ZoneId.systemDefault()

    private var latestTransactions: List<Transaction> =
        emptyList()

    private var latestGroups: List<TransactionLinkGroup> =
        emptyList()

    private var latestAllocations:
    List<FinancialEventAllocationEntity> =
    emptyList()

    private var latestCategories: List<CategoryEntity> =
        emptyList()

    private var latestPayeeOverrides: PayeeOverrides =
        PayeeOverrides()

    init {
        observeReportData()
    }

    // ------------------------------------------------------------------------
    // Tab & Comparison Actions
    // ------------------------------------------------------------------------

    fun selectReportsTab(tab: ReportsTab) {
        savedStateHandle[KEY_CURRENT_TAB] = tab.name
        _uiState.value = _uiState.value.copy(currentTab = tab)
    }

    fun selectEventStatusFilter(filter: FinancialEventStatusFilter) {
        savedStateHandle[KEY_EVENT_STATUS_FILTER] = filter.name
        _uiState.value = _uiState.value.copy(selectedEventStatusFilter = filter)
    }

    fun selectBreakdownLens(lens: BreakdownLens) {
        savedStateHandle[KEY_BREAKDOWN_LENS] = lens.name
        _uiState.value = _uiState.value.copy(breakdownLens = lens)
    }

    fun selectPayeeFilter(filter: PayeeFilter) {
        savedStateHandle[KEY_PAYEE_FILTER] = filter.name
        _uiState.value = _uiState.value.copy(selectedPayeeFilter = filter)
    }

    fun openPayeeDrillDown(
        payee: PayeeSummary,
        flow: ReportsFlow = _uiState.value.selectedFlow
    ) {
        val state = _uiState.value
        val idSet = payee.transactionIds.toSet()
        val matchingItems = latestTransactions
            .filter { it.id in idSet }
            .sortedByDescending { it.dateTimestamp }
            .map { tx ->
                CategoryDrillDownItem(
                    transactionId = tx.id,
                    description = tx.description,
                    category = tx.category,
                    dateTimestamp = tx.dateTimestamp,
                    amount = tx.amount,
                    isExpense = flow == ReportsFlow.EXPENSES,
                    accountLast4 = tx.accountLast4,
                    month = Instant.ofEpochMilli(tx.dateTimestamp).atZone(zoneId).let { YearMonth.from(it) },
                    rawDescription = tx.rawDescription
                )
            }

        _uiState.value = state.copy(
            drillDownState = CategoryDrillDownState(
                isVisible = true,
                categoryName = payee.displayName,
                flow = flow,
                totalCategoryAmount = payee.totalAmount,
                percentOfTotal = payee.sharePercent,
                periodLabel = state.formattedPeriodLabel,
                month = state.selectedMonth,
                items = matchingItems,
                trendText = payee.unmaskedVpa ?: "${payee.transactionCount} transaction${if (payee.transactionCount == 1) "" else "s"}",
                isPayeeMode = true,
                isUnrecognizedPayee = payee.type == PayeeType.UNRECOGNIZED,
                payeeKey = payee.key,
                payeeSourceKeys = payee.sourceKeys,
                payeeType = payee.type,
                payeeUnmaskedVpa = payee.unmaskedVpa,
                isPayeeCustomized = payee.isRenamedOrMerged || payee.isTypeOverridden
            )
        )
    }

    fun renameActivePayee(
        newDisplayName: String,
        saveRule: Boolean = true
    ) {
        val drill = _uiState.value.drillDownState
        if (!drill.isPayeeMode || drill.isUnrecognizedPayee) return
        val cleaned = newDisplayName.trim()
        if (cleaned.isBlank()) return

        val previousSnapshot = latestPayeeOverrides
        val oldName = drill.categoryName
        val sourceKeys = drill.payeeSourceKeys + drill.payeeKey
        val primaryPattern = drill.payeeUnmaskedVpa ?: oldName
        val primaryCategory = drill.items
            .groupingBy { it.category.ifBlank { "Uncategorized" } }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: "Uncategorized"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                payeePreferences.renamePayee(
                    sourceKeys = sourceKeys,
                    oldDisplayName = oldName,
                    newDisplayName = cleaned
                )
                if (saveRule && primaryPattern.isNotBlank()) {
                    customRuleRepository.saveRule(
                        pattern = primaryPattern,
                        displayDescription = cleaned,
                        categoryName = primaryCategory
                    )
                }
                _uiState.value = _uiState.value.copy(
                    drillDownState = _uiState.value.drillDownState.copy(
                        categoryName = cleaned,
                        isPayeeCustomized = true
                    ),
                    payeeFeedback = PayeeFeedback(
                        message = "Renamed \"$oldName\" to \"$cleaned\"",
                        previousOverrides = previousSnapshot
                    )
                )
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Rename Payee")
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(message = "Couldn't rename \"$oldName\"")
                )
            }
        }
    }

    fun mergeActivePayeeInto(target: PayeeSummary) {
        val drill = _uiState.value.drillDownState
        if (!drill.isPayeeMode || drill.isUnrecognizedPayee) return
        if (target.key == drill.payeeKey && target.displayName.equals(drill.categoryName, ignoreCase = true)) return

        val previousSnapshot = latestPayeeOverrides
        val sourceName = drill.categoryName
        val sourceKeys = drill.payeeSourceKeys + drill.payeeKey
        val targetKeys = target.sourceKeys + target.key
        val primaryPattern = drill.payeeUnmaskedVpa ?: sourceName

        viewModelScope.launch(Dispatchers.IO) {
            try {
                payeePreferences.mergePayees(
                    sourceKeys = sourceKeys,
                    sourceDisplayName = sourceName,
                    targetDisplayName = target.displayName,
                    targetKeys = targetKeys
                )
                if (primaryPattern.isNotBlank()) {
                    customRuleRepository.saveRule(
                        pattern = primaryPattern,
                        displayDescription = target.displayName,
                        categoryName = target.primaryCategory
                    )
                }
                _uiState.value = _uiState.value.copy(
                    drillDownState = _uiState.value.drillDownState.copy(
                        categoryName = target.displayName,
                        payeeKey = target.key,
                        payeeSourceKeys = sourceKeys + targetKeys,
                        payeeType = target.type,
                        payeeUnmaskedVpa = target.unmaskedVpa ?: drill.payeeUnmaskedVpa,
                        isPayeeCustomized = true
                    ),
                    payeeFeedback = PayeeFeedback(
                        message = "Merged \"$sourceName\" into \"${target.displayName}\"",
                        previousOverrides = previousSnapshot
                    )
                )
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Merge Payees")
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(message = "Couldn't merge \"$sourceName\"")
                )
            }
        }
    }

    fun setActivePayeeType(type: PayeeType) {
        val drill = _uiState.value.drillDownState
        if (!drill.isPayeeMode || drill.isUnrecognizedPayee) return
        if (type != PayeeType.MERCHANT && type != PayeeType.PERSON) return
        if (drill.payeeType == type) return

        val previousSnapshot = latestPayeeOverrides
        val keys = drill.payeeSourceKeys + drill.payeeKey
        val label = if (type == PayeeType.MERCHANT) "Merchant" else "Person"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                payeePreferences.setPayeeTypeOverride(
                    keys = keys,
                    displayName = drill.categoryName,
                    type = type
                )
                _uiState.value = _uiState.value.copy(
                    drillDownState = _uiState.value.drillDownState.copy(
                        payeeType = type,
                        isPayeeCustomized = true
                    ),
                    payeeFeedback = PayeeFeedback(
                        message = "Marked \"${drill.categoryName}\" as $label",
                        previousOverrides = previousSnapshot
                    )
                )
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Override Payee Type")
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(message = "Couldn't update payee type")
                )
            }
        }
    }

    fun resetActivePayeeOverrides() {
        val drill = _uiState.value.drillDownState
        if (!drill.isPayeeMode || drill.isUnrecognizedPayee) return

        val previousSnapshot = latestPayeeOverrides
        val keys = drill.payeeSourceKeys + drill.payeeKey

        viewModelScope.launch(Dispatchers.IO) {
            try {
                payeePreferences.clearPayeeOverrides(
                    keys = keys,
                    displayName = drill.categoryName
                )
                _uiState.value = _uiState.value.copy(
                    drillDownState = _uiState.value.drillDownState.copy(isVisible = false),
                    payeeFeedback = PayeeFeedback(
                        message = "Reset overrides for \"${drill.categoryName}\"",
                        previousOverrides = previousSnapshot
                    )
                )
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Reset Payee Overrides")
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(message = "Couldn't reset payee")
                )
            }
        }
    }

    fun assignUnrecognizedTransactionPayee(
        transactionId: Long,
        payeeName: String,
        type: PayeeType,
        saveRule: Boolean
    ) {
        val cleanedName = payeeName.trim()
        if (cleanedName.isBlank()) return
        val resolvedType = if (type == PayeeType.PERSON) PayeeType.PERSON else PayeeType.MERCHANT
        val previousSnapshot = latestPayeeOverrides

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val tx = latestTransactions.firstOrNull { it.id == transactionId }
                    ?: transactionRepository.getTransactionById(transactionId)
                    ?: return@launch
                val previousDescription = tx.description

                val rawPattern = tx.rawDescription?.trim().orEmpty().ifBlank { tx.description.trim() }
                val normalizedPatterns = buildSet {
                    MerchantPayeeEngine.normalizeKey(rawPattern).takeIf { it.isNotBlank() }?.let { add(it) }
                    MerchantPayeeEngine.normalizeKey(tx.description).takeIf { it.isNotBlank() }?.let { add(it) }
                }

                // Persist alias + type so matching raw/noisy entries immediately leave Other / Unrecognized.
                if (normalizedPatterns.isNotEmpty()) {
                    payeePreferences.assignPayeeAliasAndType(
                        patterns = normalizedPatterns,
                        displayName = cleanedName,
                        type = resolvedType
                    )
                }

                // Also update this transaction's clean description for Transactions list & search.
                transactionRepository.updateTransaction(
                    tx.copy(description = cleanedName)
                )

                // Save learning rule so future statement imports automatically apply the name.
                if (saveRule && rawPattern.isNotBlank()) {
                    customRuleRepository.saveRule(
                        pattern = rawPattern,
                        displayDescription = cleanedName,
                        categoryName = tx.category.ifBlank { "Uncategorized" }
                    )
                }

                val message = if (saveRule) {
                    "Named \"$cleanedName\" and saved rule"
                } else {
                    "Named \"$cleanedName\""
                }
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(
                        message = message,
                        previousOverrides = previousSnapshot,
                        updatedTransactionId = tx.id,
                        previousTransactionDescription = previousDescription
                    )
                )
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Assign Unrecognized Payee")
                _uiState.value = _uiState.value.copy(
                    payeeFeedback = PayeeFeedback(message = "Couldn't save payee name")
                )
            }
        }
    }

    fun undoPayeeFeedback(feedback: PayeeFeedback) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                feedback.previousOverrides?.let { snapshot ->
                    payeePreferences.restoreSnapshot(snapshot)
                }
                val txId = feedback.updatedTransactionId
                val prevDesc = feedback.previousTransactionDescription
                if (txId != null && prevDesc != null) {
                    val tx = transactionRepository.getTransactionById(txId)
                    if (tx != null) {
                        transactionRepository.updateTransaction(tx.copy(description = prevDesc))
                    }
                }
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Undo Payee Change")
            } finally {
                _uiState.value = _uiState.value.copy(payeeFeedback = null)
            }
        }
    }

    fun consumePayeeFeedback() {
        _uiState.value = _uiState.value.copy(payeeFeedback = null)
    }

    fun selectComparisonWindow(window: ComparisonWindow) {
        savedStateHandle[KEY_COMPARISON_WINDOW] = window.name
        _uiState.value = _uiState.value.copy(
            comparisonWindow = window,
            isLoading = true
        )
        rebuildReport()
    }

    fun selectComparisonFlow(flow: ReportsFlow) {
        val mode = ComparisonMode.fromReportsFlow(flow)
        savedStateHandle[KEY_COMPARISON_FLOW] = flow.name
        savedStateHandle[KEY_COMPARISON_MODE] = mode.name
        _uiState.value = _uiState.value.copy(
            comparisonFlow = flow,
            comparisonMode = mode,
            isLoading = true
        )
        rebuildReport()
    }

    fun selectComparisonMode(mode: ComparisonMode) {
        savedStateHandle[KEY_COMPARISON_MODE] = mode.name
        val syncedFlow = if (mode == ComparisonMode.NET) {
            _uiState.value.comparisonFlow
        } else {
            mode.toReportsFlowOrDefault().also { savedStateHandle[KEY_COMPARISON_FLOW] = it.name }
        }
        _uiState.value = _uiState.value.copy(
            comparisonMode = mode,
            comparisonFlow = syncedFlow,
            isLoading = true
        )
        rebuildReport()
    }

    fun selectComparisonSort(sort: ComparisonSortOption) {
        _uiState.value = _uiState.value.copy(comparisonSort = sort)
    }

    fun selectComparisonFilter(filter: ComparisonFilterOption) {
        _uiState.value = _uiState.value.copy(comparisonFilter = filter)
    }

    fun selectInsightsTrendWindow(window: ComparisonWindow) {
        savedStateHandle[KEY_INSIGHTS_TREND_WINDOW] = window.name
        _uiState.value = _uiState.value.copy(insightsTrendWindow = window)
        rebuildReport()
    }

    fun reassignCategoryBucket(
        categoryName: String,
        targetBucket: SpendingBucket
    ) {
        val trimmed = categoryName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val existing = categoryDao.getCategoryByName(trimmed)
                    ?: latestCategories.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }

                if (existing != null) {
                    val previousBucket = existing.spendingBucket
                    categoryDao.updateCategory(existing.copy(spendingBucket = targetBucket.name))
                    _uiState.value = _uiState.value.copy(
                        insightsFeedback = InsightsFeedback(
                            message = "Moved \"$trimmed\" to ${targetBucket.label}",
                            categoryName = existing.name,
                            previousExplicitBucket = previousBucket
                        )
                    )
                } else {
                    val newId = categoryDao.insertCategory(
                        CategoryEntity(
                            name = trimmed,
                            colorHex = "#607D8B",
                            iconName = "ic_category",
                            type = "EXPENSE",
                            spendingBucket = targetBucket.name
                        )
                    )
                    _uiState.value = _uiState.value.copy(
                        insightsFeedback = InsightsFeedback(
                            message = "Moved \"$trimmed\" to ${targetBucket.label}",
                            categoryName = trimmed,
                            previousExplicitBucket = null,
                            createdCategoryId = newId.takeIf { it > 0L }
                        )
                    )
                }
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Reassign Category Bucket")
                _uiState.value = _uiState.value.copy(
                    insightsFeedback = InsightsFeedback(
                        message = "Couldn't update \"$trimmed\""
                    )
                )
            }
        }
    }

    fun undoInsightsFeedback(feedback: InsightsFeedback) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val createdId = feedback.createdCategoryId
                val name = feedback.categoryName
                if (createdId != null && name != null) {
                    val created = categoryDao.getCategoryByName(name)
                    if (created != null && created.id == createdId) {
                        categoryDao.deleteCategory(created)
                    }
                } else if (name != null) {
                    val existing = categoryDao.getCategoryByName(name)
                    if (existing != null) {
                        categoryDao.updateCategory(existing.copy(spendingBucket = feedback.previousExplicitBucket))
                    }
                }
            } catch (e: Exception) {
                SafeErrorHandler.handle("ReportsViewModel", e, "Undo Category Bucket Change")
            } finally {
                _uiState.value = _uiState.value.copy(insightsFeedback = null)
            }
        }
    }

    fun consumeInsightsFeedback() {
        _uiState.value = _uiState.value.copy(insightsFeedback = null)
    }

    // ------------------------------------------------------------------------
    // Period actions
    // ------------------------------------------------------------------------

/**
 * Select one of the predefined reporting periods.
 */
fun selectPeriod(
    periodFilter: PeriodFilter
) {
    val newPeriod = when (periodFilter) {
        PeriodFilter.THIS_MONTH ->
            ReportPeriod.MONTH

        PeriodFilter.LAST_3_MONTHS ->
            ReportPeriod.MONTH

        PeriodFilter.LAST_6_MONTHS ->
            ReportPeriod.MONTH

        PeriodFilter.YEAR_TO_DATE ->
            ReportPeriod.YEAR

        PeriodFilter.CUSTOM ->
            ReportPeriod.CUSTOM
    }
    val currentNow = YearMonth.now()

    savedStateHandle[KEY_PERIOD_FILTER] = periodFilter.name
    savedStateHandle[KEY_REPORT_PERIOD] = newPeriod.name
    savedStateHandle[KEY_SELECTED_MONTH] = currentNow.toString()

    _uiState.value =
        _uiState.value.copy(
            periodFilter = periodFilter,
            selectedMonth = currentNow,
            period = newPeriod,
            selectedExpenseCategory = null,
            selectedIncomeCategory = null,
            drillDownState =
                CategoryDrillDownState(),

            errorMessage = null,
            isLoading = true
        )

    rebuildReport()
}

/**
 * Set an exact custom date range.
 */
fun setCustomDateRange(
    startDate: LocalDate,
    endDate: LocalDate
) {

    if (endDate.isBefore(startDate)) {
        return
    }

    savedStateHandle[KEY_PERIOD_FILTER] = PeriodFilter.CUSTOM.name
    savedStateHandle[KEY_REPORT_PERIOD] = ReportPeriod.CUSTOM.name
    savedStateHandle[KEY_CUSTOM_START_DATE] = startDate.toString()
    savedStateHandle[KEY_CUSTOM_END_DATE] = endDate.toString()

    _uiState.value =
        _uiState.value.copy(
            periodFilter =
                PeriodFilter.CUSTOM,

            period =
                ReportPeriod.CUSTOM,

            customStartDate =
                startDate,

            customEndDate =
                endDate,

            selectedExpenseCategory = null,
            selectedIncomeCategory = null,
            drillDownState =
                CategoryDrillDownState(),

            errorMessage = null,
            isLoading = true
        )

    rebuildReport()
}

    fun previousPeriod() {
        if (_uiState.value.periodFilter == PeriodFilter.CUSTOM) return
        navigatePeriod(_uiState.value.selectedMonth.minusMonths(1))
    }

    fun nextPeriod() {
        val state = _uiState.value
        if (state.periodFilter == PeriodFilter.CUSTOM) return
        if (state.periodFilter == PeriodFilter.YEAR_TO_DATE && state.selectedMonth >= YearMonth.now()) {
            return
        }
        navigatePeriod(state.selectedMonth.plusMonths(1))
    }

    fun previousMonth() {
        previousPeriod()
    }

    fun nextMonth() {
        nextPeriod()
    }

    fun selectMonth(
        month: YearMonth
    ) {
        updateSelectedMonth(month)
    }

    private fun navigatePeriod(
        month: YearMonth
    ) {
        savedStateHandle[KEY_SELECTED_MONTH] = month.toString()

        _uiState.value =
            _uiState.value.copy(
                selectedMonth = month,
                selectedExpenseCategory = null,
                selectedIncomeCategory = null,
                drillDownState = CategoryDrillDownState(),
                errorMessage = null,
                isLoading = true
            )

        rebuildReport()
    }

private fun updateSelectedMonth(
    month: YearMonth
) {
    savedStateHandle[KEY_PERIOD_FILTER] = PeriodFilter.THIS_MONTH.name
    savedStateHandle[KEY_REPORT_PERIOD] = ReportPeriod.MONTH.name
    savedStateHandle[KEY_SELECTED_MONTH] = month.toString()

    _uiState.value =
        _uiState.value.copy(

            periodFilter =
                PeriodFilter.THIS_MONTH,

            period =
                ReportPeriod.MONTH,

            selectedMonth =
                month,

            selectedExpenseCategory =
                null,

            selectedIncomeCategory =
                null,

            drillDownState =
                CategoryDrillDownState(),

            errorMessage =
                null,

            isLoading =
                true
        )

    rebuildReport()
}

    // ------------------------------------------------------------------------
    // Account filter
    // ------------------------------------------------------------------------

    /**
     * Select or deselect an account.
     *
     * Empty selection means All Accounts.
     */
    fun toggleAccount(
        accountId: String
    ) {
        val current =
            _uiState.value.selectedAccountIds

        val updated =
            if (accountId in current) {
                current - accountId
            } else {
                current + accountId
            }

        applyAccountSelection(updated)
    }

    /**
     * Select a single account.
     */
    fun selectAccount(
        accountId: String
    ) {
        applyAccountSelection(
            setOf(accountId)
        )
    }

    /**
     * Show all accounts.
     */
    fun selectAllAccounts() {
        applyAccountSelection(
            emptySet()
        )
    }

    /**
     * Replace the complete account selection.
     */
    fun setSelectedAccounts(
        accountIds: Set<String>
    ) {
        applyAccountSelection(accountIds)
    }

    private fun applyAccountSelection(
        accountIds: Set<String>
    ) {
        savedStateHandle[KEY_SELECTED_ACCOUNT_IDS] = ArrayList(accountIds)

        _uiState.value =
            _uiState.value.copy(
                selectedAccountIds = accountIds,
                selectedExpenseCategory = null,
                selectedIncomeCategory = null,
                errorMessage = null,
                isLoading = true
            )

        rebuildReport()
    }

    // ------------------------------------------------------------------------
    // Money Flow
    // ------------------------------------------------------------------------

    fun selectFlow(
        flow: ReportsFlow
    ) {
        savedStateHandle[KEY_SELECTED_FLOW] = flow.name
        _uiState.value =
            _uiState.value.copy(
                selectedFlow = flow,
                selectedExpenseCategory = null,
                isExpenseSelectionMode = false,
                selectedExpenseCategories = emptySet(),
                selectedIncomeCategory = null,
                drillDownState = CategoryDrillDownState()
            )
    }

    fun toggleExpenseSelectionMode() {
        val current = _uiState.value
        val nextMode = !current.isExpenseSelectionMode
        _uiState.value = current.copy(
            isExpenseSelectionMode = nextMode,
            selectedExpenseCategory = null,
            selectedExpenseCategories = if (nextMode) current.selectedExpenseCategories else emptySet()
        )
    }

    fun enterExpenseSelectionModeWith(category: String) {
        val current = _uiState.value
        _uiState.value = current.copy(
            isExpenseSelectionMode = true,
            selectedExpenseCategory = null,
            selectedExpenseCategories = current.selectedExpenseCategories + category
        )
    }

    fun toggleExpenseCategorySelection(category: String) {
        val current = _uiState.value
        val updated = if (category in current.selectedExpenseCategories) {
            current.selectedExpenseCategories - category
        } else {
            current.selectedExpenseCategories + category
        }
        _uiState.value = current.copy(
            isExpenseSelectionMode = true,
            selectedExpenseCategory = null,
            selectedExpenseCategories = updated
        )
    }

    fun selectAllExpenseCategories() {
        val current = _uiState.value
        val allCategories = current.expenseCategories
            .filter { it.totalAmount > 0.0 }
            .map { it.category }
            .toSet()
        _uiState.value = current.copy(
            isExpenseSelectionMode = true,
            selectedExpenseCategory = null,
            selectedExpenseCategories = allCategories
        )
    }

    fun clearExpenseCategorySelection() {
        _uiState.value = _uiState.value.copy(
            selectedExpenseCategory = null,
            selectedExpenseCategories = emptySet()
        )
    }

    fun selectExpenseCategory(
        category: String?
    ) {
        val current = _uiState.value
        if (current.isExpenseSelectionMode) {
            if (category == null) {
                clearExpenseCategorySelection()
            } else {
                toggleExpenseCategorySelection(category)
            }
            return
        }

        _uiState.value =
            current.copy(
                selectedExpenseCategory = category
            )
        if (category != null) {
            openCategoryDrillDown(category, ReportsFlow.EXPENSES)
        }
    }

    fun selectIncomeCategory(
        category: String?
    ) {
        _uiState.value =
            _uiState.value.copy(
                selectedIncomeCategory = category
            )
        if (category != null) {
            openCategoryDrillDown(category, ReportsFlow.INCOME)
        }
    }

    fun openCategoryDrillDown(
        categoryName: String,
        flow: ReportsFlow = _uiState.value.selectedFlow,
        isComparison: Boolean = (_uiState.value.currentTab == ReportsTab.COMPARE)
    ) {
        val state = _uiState.value

        val (reportRange, comparisonMonths, periodLabel, totalCategoryAmount, totalFlowAmount, trendText) = if (isComparison) {
            val count = state.comparisonWindow.monthsCount
            val months = (count - 1 downTo 0).map { offset ->
                state.selectedMonth.minusMonths(offset.toLong())
            }
            val range = ReportDateRange(months.first().atDay(1), months.last().atEndOfMonth())
            val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy")
            val pLabel = "${months.first().format(monthFmt)} – ${months.last().format(monthFmt)} (${state.comparisonWindow.label})"

            val compItem = state.comparisonItems.firstOrNull { it.category.equals(categoryName, ignoreCase = true) }
            val catTotal = compItem?.monthlyTotals?.sumOf { it.amount }
            val flowTotal = state.comparisonItems.sumOf { item -> item.monthlyTotals.sumOf { m -> m.amount } }

            val trend = compItem?.let { item ->
                if (item.isNew) {
                    "New"
                } else if (item.isEliminated) {
                    "Eliminated"
                } else {
                    val sign = if (item.percentageChange >= 0) "+" else ""
                    "${sign}${item.percentageChange.toInt()}% vs ${item.baselineMonth.format(monthFmt)}"
                }
            }

            ComparisonDrillDownConfig(
                range = range,
                comparisonMonths = months,
                periodLabel = pLabel,
                totalCategoryAmount = catTotal,
                totalFlowAmount = flowTotal,
                trendText = trend
            )
        } else {
            val catTotal = when (flow) {
                ReportsFlow.EXPENSES -> {
                    state.expenseCategories.firstOrNull { it.category.equals(categoryName, ignoreCase = true) }?.totalAmount
                }
                ReportsFlow.INCOME -> {
                    state.incomeCategories.firstOrNull { it.category.equals(categoryName, ignoreCase = true) }?.totalAmount
                }
            }

            val flowTotal = when (flow) {
                ReportsFlow.EXPENSES -> state.cashFlow.effectiveExpense
                ReportsFlow.INCOME -> state.cashFlow.actualIncome
            }

            ComparisonDrillDownConfig(
                range = state.dateRange,
                comparisonMonths = emptyList(),
                periodLabel = state.formattedPeriodLabel,
                totalCategoryAmount = catTotal,
                totalFlowAmount = flowTotal,
                trendText = null
            )
        }

        val items = buildCategoryDrillDownItems(
            categoryName = categoryName,
            flow = flow,
            reportRange = reportRange,
            selectedAccountIds = state.selectedAccountIds
        )

        val finalCategoryTotal = totalCategoryAmount ?: items.sumOf { it.amount }
        val percent = if (totalFlowAmount > 0.0) {
            (finalCategoryTotal / totalFlowAmount) * 100.0
        } else {
            0.0
        }

        _uiState.value = _uiState.value.copy(
            drillDownState = CategoryDrillDownState(
                isVisible = true,
                categoryName = categoryName,
                flow = flow,
                totalCategoryAmount = finalCategoryTotal,
                percentOfTotal = percent,
                periodLabel = periodLabel,
                month = state.selectedMonth,
                items = items,
                searchQuery = "",
                isComparisonMode = isComparison,
                selectedMonthFilter = null,
                comparisonMonths = comparisonMonths,
                trendText = trendText
            )
        )
    }

    fun openComparisonCategoryDrillDown(
        categoryName: String
    ) {
        val flow = _uiState.value.comparisonFlow
        if (flow == ReportsFlow.EXPENSES) {
            _uiState.value = _uiState.value.copy(selectedExpenseCategory = categoryName)
        } else {
            _uiState.value = _uiState.value.copy(selectedIncomeCategory = categoryName)
        }
        openCategoryDrillDown(categoryName, flow, isComparison = true)
    }

    fun selectDrillDownMonthFilter(month: YearMonth?) {
        _uiState.value = _uiState.value.copy(
            drillDownState = _uiState.value.drillDownState.copy(selectedMonthFilter = month)
        )
    }

    fun updateDrillDownSearch(query: String) {
        _uiState.value = _uiState.value.copy(
            drillDownState = _uiState.value.drillDownState.copy(searchQuery = query)
        )
    }

    fun dismissCategoryDrillDown() {
        val current = _uiState.value
        _uiState.value = current.copy(
            selectedExpenseCategory = if (current.isExpenseSelectionMode) current.selectedExpenseCategory else null,
            selectedIncomeCategory = null,
            drillDownState = current.drillDownState.copy(isVisible = false)
        )
    }

    private data class ComparisonDrillDownConfig(
        val range: ReportDateRange,
        val comparisonMonths: List<YearMonth>,
        val periodLabel: String,
        val totalCategoryAmount: Double?,
        val totalFlowAmount: Double,
        val trendText: String?
    )

    private fun buildCategoryDrillDownItems(
        categoryName: String,
        flow: ReportsFlow,
        reportRange: ReportDateRange,
        selectedAccountIds: Set<String>
    ): List<CategoryDrillDownItem> {
        val periodTransactions = latestTransactions.filter { transaction ->
            transaction.belongsToDateRange(reportRange)
        }
        val filteredTransactions = filterByAccounts(periodTransactions, selectedAccountIds)
        val allFilteredTransactions = filterByAccounts(latestTransactions, selectedAccountIds)
        val resolvedEvents = resolveFinancialEvents(allFilteredTransactions, latestGroups, latestAllocations)

        val result = mutableListOf<CategoryDrillDownItem>()

        if (flow == ReportsFlow.EXPENSES) {
            // 1. Regular expense transactions
            filteredTransactions
                .filter { tx ->
                    (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.DEBIT) &&
                        tx.role == TransactionRole.NORMAL &&
                        tx.transferLinkId == null &&
                        tx.category.equals(categoryName, ignoreCase = true)
                }
                .forEach { tx ->
                    val unallocated = getUnallocatedAmount(tx, latestAllocations)
                    if (unallocated > 0.0) {
                        val txMonth = Instant.ofEpochMilli(tx.dateTimestamp)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .let { YearMonth.of(it.year, it.month) }

                        result.add(
                            CategoryDrillDownItem(
                                transactionId = tx.id,
                                description = tx.description,
                                category = tx.category,
                                dateTimestamp = tx.dateTimestamp,
                                amount = unallocated,
                                isExpense = true,
                                accountLast4 = tx.accountLast4,
                                isEventAllocation = false,
                                month = txMonth
                            )
                        )
                    }
                }

            // 2. Financial event net expenses if final month falls within report range
            resolvedEvents.forEach { event ->
                if (event.group.category.equals(categoryName, ignoreCase = true) &&
                    event.finalMonth != null &&
                    reportRange.contains(event.finalMonth.atDay(1)) &&
                    event.netCost > 0.0
                ) {
                    val primaryTx = event.eventTransactions.firstOrNull()
                    val evDate = primaryTx?.dateTimestamp
                        ?: event.finalMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

                    result.add(
                        CategoryDrillDownItem(
                            transactionId = primaryTx?.id ?: 0L,
                            description = event.group.groupName,
                            category = event.group.category,
                            dateTimestamp = evDate,
                            amount = event.netCost,
                            isExpense = true,
                            accountLast4 = primaryTx?.accountLast4,
                            isEventAllocation = true,
                            eventName = event.group.groupName,
                            eventLinkId = event.group.transactionLinkId,
                            month = event.finalMonth
                        )
                    )
                }
            }
        } else {
            // Income
            filteredTransactions
                .filter { tx ->
                    tx.type == TransactionType.INCOME &&
                        tx.role == TransactionRole.NORMAL &&
                        tx.transferLinkId == null &&
                        tx.category.equals(categoryName, ignoreCase = true)
                }
                .forEach { tx ->
                    val unallocated = getUnallocatedAmount(tx, latestAllocations)
                    if (unallocated > 0.0) {
                        val txMonth = Instant.ofEpochMilli(tx.dateTimestamp)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .let { YearMonth.of(it.year, it.month) }

                        result.add(
                            CategoryDrillDownItem(
                                transactionId = tx.id,
                                description = tx.description,
                                category = tx.category,
                                dateTimestamp = tx.dateTimestamp,
                                amount = unallocated,
                                isExpense = false,
                                accountLast4 = tx.accountLast4,
                                isEventAllocation = false,
                                month = txMonth
                            )
                        )
                    }
                }

            // Surplus events
            resolvedEvents.forEach { event ->
                if (event.group.category.equals(categoryName, ignoreCase = true) &&
                    event.finalMonth != null &&
                    reportRange.contains(event.finalMonth.atDay(1)) &&
                    event.netCost < 0.0
                ) {
                    val primaryTx = event.eventTransactions.firstOrNull()
                    val evDate = primaryTx?.dateTimestamp
                        ?: event.finalMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

                    result.add(
                        CategoryDrillDownItem(
                            transactionId = primaryTx?.id ?: 0L,
                            description = event.group.groupName + " (Surplus)",
                            category = event.group.category,
                            dateTimestamp = evDate,
                            amount = kotlin.math.abs(event.netCost),
                            isExpense = false,
                            accountLast4 = primaryTx?.accountLast4,
                            isEventAllocation = true,
                            eventName = event.group.groupName,
                            eventLinkId = event.group.transactionLinkId,
                            month = event.finalMonth
                        )
                    )
                }
            }
        }

        return result.sortedByDescending { it.dateTimestamp }
    }

    fun clearCategorySelection() {
        _uiState.value =
            _uiState.value.copy(
                selectedExpenseCategory = null,
                isExpenseSelectionMode = false,
                selectedExpenseCategories = emptySet(),
                selectedIncomeCategory = null,
                drillDownState = CategoryDrillDownState()
            )
    }

    fun retry() {
        rebuildReport()
    }

    // ------------------------------------------------------------------------
    // Repository observation
    // ------------------------------------------------------------------------

private fun observeReportData() {
    viewModelScope.launch(Dispatchers.IO) {
        combine(
            transactionRepository.getAllTransactions(),
            transactionLinkGroupRepository.getAllGroups(),
            financialEventAllocationRepository.observeAllAllocations(),
            categoryDao.getAllCategories(),
            payeePreferences.overridesFlow
        ) { transactions, groups, allocations, categories, payeeOverrides ->
            ReportSourceData(
                transactions = transactions,
                groups = groups,
                allocations = allocations,
                categories = categories,
                payeeOverrides = payeeOverrides
            )
        }
        .catch { exception ->
            val appError = SafeErrorHandler.handle("ReportsViewModel", exception, "Observe Report Data")
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = appError,
                errorMessage = AppErrorMessageMapper.getUserMessage(appError)
            )
        }
        .collect { sourceData ->
            latestTransactions =
                sourceData.transactions

            latestGroups =
                sourceData.groups

            latestAllocations =
                sourceData.allocations

            latestCategories =
                sourceData.categories

            latestPayeeOverrides =
                sourceData.payeeOverrides

            val hasSavedMonth = savedStateHandle.contains(KEY_SELECTED_MONTH)
            val currentSelected = _uiState.value.selectedMonth
            if (!hasSavedMonth &&
                currentSelected == YearMonth.now() &&
                latestTransactions.isNotEmpty() &&
                latestTransactions.none { transactionYearMonth(it.dateTimestamp) == currentSelected }
            ) {
                val latestMonth = latestTransactions.maxOfOrNull { it.dateTimestamp }?.let { transactionYearMonth(it) }
                if (latestMonth != null) {
                    savedStateHandle[KEY_SELECTED_MONTH] = latestMonth.toString()
                    _uiState.value = _uiState.value.copy(selectedMonth = latestMonth)
                }
            }

            rebuildReport()
        }
    }
}

    // ------------------------------------------------------------------------
    // Report rebuilding
    // ------------------------------------------------------------------------

    private fun rebuildReport() {
        try {
            val state =
                _uiState.value

            /*
             * Step 1:
             *
             * Filter transactions by the selected reporting
             * period.
             */
val reportRange =
    state.dateRange

val periodTransactions =
    latestTransactions.filter { transaction ->

        transaction.belongsToDateRange(
            reportRange
        )
    }

            /*
             * Step 2:
             *
             * Apply account filter.
             *
             * Empty Set means All Accounts.
             */
            val filteredTransactions =
                filterByAccounts(
                    transactions = periodTransactions,
                    selectedAccountIds =
                        state.selectedAccountIds
                )

            /*
             * Account-filtered transactions across the complete
             * transaction history.
             *
             * This is NOT period filtered.
             *
             * It is used to resolve multi-month financial events
             * and overall event balances.
             */
            val accountFilteredAllTransactions =
                filterByAccounts(
                    transactions = latestTransactions,
                    selectedAccountIds =
                        state.selectedAccountIds
                )

            /*
             * Step 3:
             *
             * Resolve all Financial Events across history.
             */
            val resolvedEvents =
                resolveFinancialEvents(
                    allAccountTransactions =
                        accountFilteredAllTransactions,
                    groups =
                        latestGroups,
                    allocations =
                        latestAllocations
                )

            /*
             * Step 4:
             *
             * Build report sections.
             */
val expenseCategories =
    buildExpenseCategories(
        transactions =
            filteredTransactions,

        reportRange =
            reportRange,

        resolvedEvents =
            resolvedEvents,

        allocations =
            latestAllocations
    )

val incomeCategories =
    buildIncomeCategories(
        transactions =
            filteredTransactions,

        reportRange =
            reportRange,

        resolvedEvents =
            resolvedEvents,

        allocations =
            latestAllocations
    )

            val cashFlow =
                buildCashFlow(
                    expenseCategories =
                        expenseCategories,
                    incomeCategories =
                        incomeCategories
                )

val financialEvents =
    buildFinancialEvents(
        reportRange =
            reportRange,

        transactions =
            filteredTransactions,

        resolvedEvents =
            resolvedEvents
    )

            /*
             * Account list comes from the complete transaction
             * history so accounts remain available to the filter
             * even if they have no transaction in the current
             * month.
             */
            val accounts =
                buildAccounts(
                    latestTransactions
                )

            /*
             * Step 5:
             *
             * Build Month-over-Month Category Comparison data
             * with multi-month sparkline sequences.
             */
            val (comparisonItems, comparisonSummary) =
                buildComparisonData(
                    anchorMonth =
                        state.selectedMonth,
                    window =
                        state.comparisonWindow,
                    flow =
                        state.comparisonFlow,
                    comparisonMode =
                        state.comparisonMode,
                    accountFilteredAllTransactions =
                        accountFilteredAllTransactions,
                    resolvedEvents =
                        resolvedEvents,
                    allocations =
                        latestAllocations
                )

            /*
             * Step 6:
             *
             * Build 50/30/20 Insights summary and multi-month split trend.
             */
            val categoryByName = latestCategories.associateBy { it.name.trim().lowercase() }
            val insightsSummary = buildInsightsSummary(
                actualIncome = cashFlow.actualIncome,
                expenseCategories = expenseCategories,
                categoryByName = categoryByName
            )
            val insightsTrendPoints = buildInsightsTrendPoints(
                anchorMonth = state.selectedMonth,
                window = state.insightsTrendWindow,
                accountFilteredAllTransactions = accountFilteredAllTransactions,
                resolvedEvents = resolvedEvents,
                allocations = latestAllocations,
                categoryByName = categoryByName
            )

            val expensePayeeBreakdown = MerchantPayeeEngine.summarize(
                transactions = filteredTransactions.filter { it.type == TransactionType.EXPENSE },
                overrides = latestPayeeOverrides
            )
            val incomePayeeBreakdown = MerchantPayeeEngine.summarize(
                transactions = filteredTransactions.filter { it.type == TransactionType.INCOME },
                overrides = latestPayeeOverrides
            )

            // Keep an open payee drill-down sheet live-synced after renames, merges, type toggles, or rule assignment.
            val refreshedDrillDown = syncPayeeDrillDownState(
                current = state.drillDownState,
                expenseBreakdown = expensePayeeBreakdown,
                incomeBreakdown = incomePayeeBreakdown,
                periodLabel = state.formattedPeriodLabel
            )

            _uiState.value =
                state.copy(
                    isLoading = false,
                    errorMessage = null,
                    accounts = accounts,
                    cashFlow = cashFlow,
                    expenseCategories =
                        expenseCategories,
                    incomeCategories =
                        incomeCategories,
                    financialEvents =
                        financialEvents,
                    drillDownState =
                        refreshedDrillDown,
                    comparisonItems =
                        comparisonItems,
                    comparisonSummary =
                        comparisonSummary,
                    insightsSummary =
                        insightsSummary,
                    insightsTrendPoints =
                        insightsTrendPoints,
                    expensePayeeBreakdown =
                        expensePayeeBreakdown,
                    incomePayeeBreakdown =
                        incomePayeeBreakdown
                )

        } catch (c: CancellationException) {
            throw c
        } catch (exception: Exception) {
            val appError = SafeErrorHandler.handle("ReportsViewModel", exception, "Generate Report")
            _uiState.value =
                _uiState.value.copy(
                    isLoading = false,
                    error = appError,
                    errorMessage = AppErrorMessageMapper.getUserMessage(appError)
                )
        }
    }

    // ------------------------------------------------------------------------
    // Account filtering
    // ------------------------------------------------------------------------

    private fun filterByAccounts(
        transactions: List<Transaction>,
        selectedAccountIds: Set<String>
    ): List<Transaction> {

        /*
         * Empty means All Accounts.
         */
        if (selectedAccountIds.isEmpty()) {
            return transactions
        }

        val hasCashSelected = ReportsAccount.CASH_ID in selectedAccountIds

        return transactions.filter { transaction ->
            val isCashTx = transaction.accountId.isNullOrBlank() ||
                transaction.accountId == ReportsAccount.CASH_ID ||
                transaction.bankName?.equals("Cash", ignoreCase = true) == true

            if (isCashTx) {
                hasCashSelected
            } else {
                transaction.accountId != null &&
                    transaction.accountId in selectedAccountIds
            }
        }
    }

    /**
     * Builds the account list from the complete transaction
     * history. Cash is always included so users can isolate cash transactions.
     */
    private fun buildAccounts(
        transactions: List<Transaction>
    ): List<ReportsAccount> {

        val bankAccounts = transactions
            .asSequence()
            .mapNotNull { tx ->
                val accountId = tx.accountId?.takeIf { it.isNotBlank() && it != ReportsAccount.CASH_ID }
                    ?: return@mapNotNull null
                accountId to tx
            }
            .groupBy({ it.first }, { it.second })
            .map { (accountId, accountTransactions) ->

                val last4 =
                    accountTransactions
                        .mapNotNull {
                            it.accountLast4
                        }
                        .firstOrNull()

                val bankName =
                    accountTransactions
                        .mapNotNull {
                            it.bankName
                        }
                        .firstOrNull()

                ReportsAccount(
                    accountId = accountId,
                    accountLast4 = last4,
                    bankName = bankName
                )
            }
            .sortedBy {
                it.accountLast4 ?: it.bankName ?: ""
            }
            .toList()

        val cashAccount = ReportsAccount(
            accountId = ReportsAccount.CASH_ID,
            accountLast4 = null,
            bankName = "Cash"
        )

        return listOf(cashAccount) + bankAccounts
    }

    // ------------------------------------------------------------------------
    // Month-over-Month Category Comparison
    // ------------------------------------------------------------------------

    private fun buildComparisonData(
        anchorMonth: YearMonth,
        window: ComparisonWindow,
        flow: ReportsFlow,
        comparisonMode: ComparisonMode,
        accountFilteredAllTransactions: List<Transaction>,
        resolvedEvents: List<ResolvedFinancialEvent>,
        allocations: List<FinancialEventAllocationEntity>
    ): Pair<List<CategoryComparisonItem>, ComparisonOverviewSummary?> {
        val count = window.monthsCount
        val months = (count - 1 downTo 0).map { offset ->
            anchorMonth.minusMonths(offset.toLong())
        }

        val currencyFormatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        val monthCategoryAmounts = mutableMapOf<YearMonth, Map<String, Double>>()
        val monthTotalAmounts = mutableMapOf<YearMonth, Double>()
        val netMonthlySummaries = mutableListOf<NetMonthSummary>()

        months.forEach { month ->
            val range = ReportDateRange(month.atDay(1), month.atEndOfMonth())
            val monthTxs = accountFilteredAllTransactions.filter { it.belongsToDateRange(range) }

            val expCategories = buildExpenseCategories(
                transactions = monthTxs,
                reportRange = range,
                resolvedEvents = resolvedEvents,
                allocations = allocations
            )
            val incCategories = buildIncomeCategories(
                transactions = monthTxs,
                reportRange = range,
                resolvedEvents = resolvedEvents,
                allocations = allocations
            )
            val monthCashFlow = buildCashFlow(expCategories, incCategories)
            val savingsRate = if (monthCashFlow.actualIncome > 0.0) {
                (monthCashFlow.netCashFlow / monthCashFlow.actualIncome) * 100.0
            } else {
                0.0
            }
            netMonthlySummaries.add(
                NetMonthSummary(
                    month = month,
                    income = monthCashFlow.actualIncome,
                    expense = monthCashFlow.effectiveExpense,
                    net = monthCashFlow.netCashFlow,
                    savingsRatePct = savingsRate
                )
            )

            when (comparisonMode) {
                ComparisonMode.EXPENSES -> {
                    val catMap = expCategories.associate { it.category to it.totalAmount }
                    monthCategoryAmounts[month] = catMap
                    monthTotalAmounts[month] = expCategories.sumOf { it.totalAmount }
                }
                ComparisonMode.INCOME -> {
                    val catMap = incCategories.associate { it.category to it.totalAmount }
                    monthCategoryAmounts[month] = catMap
                    monthTotalAmounts[month] = incCategories.sumOf { it.totalAmount }
                }
                ComparisonMode.NET -> {
                    monthCategoryAmounts[month] = emptyMap()
                    monthTotalAmounts[month] = monthCashFlow.netCashFlow
                }
            }
        }

        val allCategories = monthCategoryAmounts.values
            .flatMap { it.keys }
            .distinct()
            .filter { it.isNotBlank() }

        val baselineMonth = if (months.size >= 2) months[months.size - 2] else months.first()
        val targetMonth = months.last()

        val comparisonItems = if (comparisonMode == ComparisonMode.NET) {
            emptyList()
        } else {
            allCategories.map { category ->
                val monthlyTotals = months.map { m ->
                    val amt = monthCategoryAmounts[m]?.get(category) ?: 0.0
                    CategoryMonthTotal(
                        month = m,
                        amount = amt,
                        formattedAmount = currencyFormatter.format(amt)
                    )
                }

                val baseAmt = monthCategoryAmounts[baselineMonth]?.get(category) ?: 0.0
                val targetAmt = monthCategoryAmounts[targetMonth]?.get(category) ?: 0.0
                val changeAmt = targetAmt - baseAmt
                val pctChange = if (baseAmt > 0.0) {
                    (changeAmt / baseAmt) * 100.0
                } else if (targetAmt > 0.0) {
                    100.0
                } else {
                    0.0
                }

                val isNew = baseAmt == 0.0 && targetAmt > 0.0
                val isElim = baseAmt > 0.0 && targetAmt == 0.0
                val peak = monthlyTotals.maxOfOrNull { it.amount } ?: 0.0
                val lowest = monthlyTotals.minOfOrNull { it.amount } ?: 0.0
                val avg = if (monthlyTotals.isNotEmpty()) monthlyTotals.sumOf { it.amount } / monthlyTotals.size else 0.0
                val changeFromAvg = targetAmt - avg
                val pctFromAvg = if (avg > 0.0) (changeFromAvg / avg) * 100.0 else 0.0

                CategoryComparisonItem(
                    category = category,
                    flow = comparisonMode.toReportsFlowOrDefault(),
                    monthlyTotals = monthlyTotals,
                    baselineMonth = baselineMonth,
                    targetMonth = targetMonth,
                    baselineAmount = baseAmt,
                    targetAmount = targetAmt,
                    changeAmount = changeAmt,
                    percentageChange = pctChange,
                    isNew = isNew,
                    isEliminated = isElim,
                    peakAmount = peak,
                    lowestAmount = lowest,
                    averageAmount = avg,
                    changeFromAverageAmount = changeFromAvg,
                    percentageFromAverage = pctFromAvg
                )
            }.filter { item ->
                item.monthlyTotals.any { it.amount > 0.0 }
            }.sortedWith(
                compareByDescending<CategoryComparisonItem> { it.targetAmount }
                    .thenByDescending { kotlin.math.abs(it.changeAmount) }
            )
        }

        val totalMonthlyTotals = months.map { m ->
            val amt = monthTotalAmounts[m] ?: 0.0
            CategoryMonthTotal(
                month = m,
                amount = amt,
                formattedAmount = currencyFormatter.format(amt)
            )
        }

        val totalBase = monthTotalAmounts[baselineMonth] ?: 0.0
        val totalTarget = monthTotalAmounts[targetMonth] ?: 0.0
        val totalChange = totalTarget - totalBase
        val totalPctChange = if (kotlin.math.abs(totalBase) > 0.005) {
            (totalChange / kotlin.math.abs(totalBase)) * 100.0
        } else if (kotlin.math.abs(totalTarget) > 0.005) {
            100.0
        } else {
            0.0
        }

        val topIncreased = comparisonItems
            .filter { it.changeAmount > 0.0 }
            .maxByOrNull { it.changeAmount }

        val topDecreased = comparisonItems
            .filter { it.changeAmount < 0.0 }
            .minByOrNull { it.changeAmount }

        val avgMonthly = if (months.isNotEmpty()) totalMonthlyTotals.sumOf { it.amount } / months.size else 0.0
        val changeFromAvg = totalTarget - avgMonthly
        val pctFromAvg = if (kotlin.math.abs(avgMonthly) > 0.005) {
            (changeFromAvg / kotlin.math.abs(avgMonthly)) * 100.0
        } else {
            0.0
        }

        // Partial-month pacing awareness when viewing the current calendar month mid-month
        val today = LocalDate.now()
        val isInProgress = targetMonth == YearMonth.now() && today.dayOfMonth < targetMonth.lengthOfMonth()
        val elapsedDays = if (isInProgress) today.dayOfMonth else targetMonth.lengthOfMonth()
        val totalDays = targetMonth.lengthOfMonth()
        val projectedTarget = if (isInProgress && elapsedDays > 0 && comparisonMode != ComparisonMode.INCOME) {
            (totalTarget / elapsedDays.toDouble()) * totalDays.toDouble()
        } else {
            null
        }
        val baselineSameDayAmount = if (isInProgress && months.size >= 2) {
            val clampedDay = elapsedDays.coerceAtMost(baselineMonth.lengthOfMonth())
            val sameDayRange = ReportDateRange(baselineMonth.atDay(1), baselineMonth.atDay(clampedDay))
            val sameDayTxs = accountFilteredAllTransactions.filter { it.belongsToDateRange(sameDayRange) }
            val sameDayExp = buildExpenseCategories(sameDayTxs, sameDayRange, resolvedEvents, allocations)
            val sameDayInc = buildIncomeCategories(sameDayTxs, sameDayRange, resolvedEvents, allocations)
            when (comparisonMode) {
                ComparisonMode.EXPENSES -> sameDayExp.sumOf { it.totalAmount }
                ComparisonMode.INCOME -> sameDayInc.sumOf { it.totalAmount }
                ComparisonMode.NET -> buildCashFlow(sameDayExp, sameDayInc).netCashFlow
            }
        } else {
            null
        }

        val currentNetSummary = netMonthlySummaries.lastOrNull()
        val baselineNetSummary = if (netMonthlySummaries.size >= 2) netMonthlySummaries[netMonthlySummaries.size - 2] else null
        val avgSavingsRate = if (netMonthlySummaries.any { it.income > 0.0 }) {
            val valid = netMonthlySummaries.filter { it.income > 0.0 }
            valid.sumOf { it.savingsRatePct } / valid.size
        } else {
            null
        }

        val summary = ComparisonOverviewSummary(
            flow = if (comparisonMode == ComparisonMode.NET) flow else comparisonMode.toReportsFlowOrDefault(),
            comparisonMode = comparisonMode,
            months = months,
            totalMonthlyTotals = totalMonthlyTotals,
            totalBaselineAmount = totalBase,
            totalTargetAmount = totalTarget,
            totalChangeAmount = totalChange,
            totalPercentageChange = totalPctChange,
            topIncreasedCategory = topIncreased?.category,
            topIncreasedAmount = topIncreased?.changeAmount ?: 0.0,
            topDecreasedCategory = topDecreased?.category,
            topDecreasedAmount = topDecreased?.changeAmount ?: 0.0,
            averageMonthlyAmount = avgMonthly,
            changeFromAverageAmount = changeFromAvg,
            percentageFromAverage = pctFromAvg,
            isTargetMonthInProgress = isInProgress,
            targetElapsedDays = elapsedDays,
            targetTotalDays = totalDays,
            projectedTargetAmount = projectedTarget,
            baselineSameDayAmount = baselineSameDayAmount,
            netMonthlySummaries = netMonthlySummaries,
            currentSavingsRatePct = currentNetSummary?.takeIf { it.income > 0.0 }?.savingsRatePct,
            baselineSavingsRatePct = baselineNetSummary?.takeIf { it.income > 0.0 }?.savingsRatePct,
            averageSavingsRatePct = avgSavingsRate
        )

        return Pair(comparisonItems, summary)
    }

    // ------------------------------------------------------------------------
    // Financial Event Resolution
    // ------------------------------------------------------------------------

    private data class ResolvedFinancialEvent(
        val group: TransactionLinkGroup,
        val eventTransactions: List<Transaction>,
        val allocationMap: Map<Long, Double>,
        val coveredMonths: List<YearMonth>,
        val finalMonth: YearMonth?,
        val totalExpense: Double,
        val totalReimbursement: Double,
        val netCost: Double
    )

    private fun resolveFinancialEvents(
        allAccountTransactions: List<Transaction>,
        groups: List<TransactionLinkGroup>,
        allocations: List<FinancialEventAllocationEntity>
    ): List<ResolvedFinancialEvent> {

        val allocationsByGroup =
            allocations.groupBy {
                it.transactionLinkId
            }

        return groups.mapNotNull { group ->

            val groupAllocations =
                allocationsByGroup[group.transactionLinkId].orEmpty()

            val allocationByTxId =
                groupAllocations
                    .groupBy { it.transactionId }
                    .mapValues { (_, rows) ->
                        rows.sumOf { it.allocatedAmount }
                    }

            /*
             * A transaction belongs to this event if:
             * 1. It has an allocation record for this event, OR
             * 2. It has transactionLinkId matching this event
             */
            val eventTransactions =
                allAccountTransactions.filter { tx ->
                    tx.transactionLinkId == group.transactionLinkId ||
                        tx.id in allocationByTxId.keys
                }

            if (eventTransactions.isEmpty() && groupAllocations.isEmpty()) {
                return@mapNotNull null
            }

            val txAmounts =
                eventTransactions.associate { tx ->
                    val allocAmt =
                        allocationByTxId[tx.id]

                    val amt =
                        if (allocAmt != null && allocAmt > 0.0) {
                            allocAmt
                        } else {
                            kotlin.math.abs(tx.amount)
                        }

                    tx.id to amt
                }

            val coveredMonths =
                eventTransactions
                    .map {
                        transactionYearMonth(it.dateTimestamp)
                    }
                    .distinct()
                    .sorted()

            val finalMonth =
                coveredMonths.maxOrNull()

            val totalExpense =
                eventTransactions
                    .asSequence()
                    .filter { tx ->
                        (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.DEBIT) &&
                            tx.role != TransactionRole.TRANSFER_OUT &&
                            tx.role != TransactionRole.REIMBURSEMENT
                    }
                    .sumOf { tx ->
                        txAmounts[tx.id] ?: 0.0
                    }

            val totalReimbursement =
                eventTransactions
                    .asSequence()
                    .filter { tx ->
                        tx.role == TransactionRole.REIMBURSEMENT ||
                            (tx.type == TransactionType.INCOME &&
                                tx.role != TransactionRole.TRANSFER_IN &&
                                tx.role != TransactionRole.TRANSFER_OUT)
                    }
                    .sumOf { tx ->
                        txAmounts[tx.id] ?: 0.0
                    }

            val netCost =
                totalExpense - totalReimbursement

            ResolvedFinancialEvent(
                group = group,
                eventTransactions = eventTransactions,
                allocationMap = txAmounts,
                coveredMonths = coveredMonths,
                finalMonth = finalMonth,
                totalExpense = totalExpense,
                totalReimbursement = totalReimbursement,
                netCost = netCost
            )
        }
    }

    private fun getUnallocatedAmount(
        transaction: Transaction,
        allocations: List<FinancialEventAllocationEntity>
    ): Double {
        val totalAllocated =
            allocations
                .filter { it.transactionId == transaction.id }
                .sumOf { it.allocatedAmount }

        val effectiveAllocated =
            if (totalAllocated > 0.0) {
                totalAllocated
            } else if (transaction.transactionLinkId != null) {
                kotlin.math.abs(transaction.amount)
            } else {
                0.0
            }

        return (kotlin.math.abs(transaction.amount) - effectiveAllocated)
            .coerceAtLeast(0.0)
    }

    // ------------------------------------------------------------------------
    // Cash Flow
    // ------------------------------------------------------------------------

    private fun buildCashFlow(
        expenseCategories: List<ReportsExpenseCategory>,
        incomeCategories: List<ReportsIncomeCategory>
    ): ReportsCashFlow {

        val actualIncome =
            incomeCategories.sumOf {
                it.totalAmount
            }

        val effectiveExpense =
            expenseCategories.sumOf {
                it.totalAmount
            }

        return ReportsCashFlow(
            actualIncome = actualIncome,
            effectiveExpense = effectiveExpense,
            netCashFlow = actualIncome - effectiveExpense
        )
    }

    // ------------------------------------------------------------------------
    // Expense Categories
    // ------------------------------------------------------------------------

private fun buildExpenseCategories(
    transactions: List<Transaction>,
    reportRange: ReportDateRange,
    resolvedEvents: List<ResolvedFinancialEvent>,
    allocations: List<FinancialEventAllocationEntity>
): List<ReportsExpenseCategory> {

        /*
         * --------------------------------------------------------
         * Ordinary expense categories
         * --------------------------------------------------------
         *
         * Only the unallocated remainder remains in the original
         * transaction category.
         */
        val normalAmountsByCategory =
            transactions
                .asSequence()
                .filter { transaction ->
                    (transaction.type == TransactionType.EXPENSE || transaction.type == TransactionType.DEBIT) &&
                        transaction.role == TransactionRole.NORMAL &&
                        transaction.transferLinkId == null
                }
                .mapNotNull { transaction ->
                    val remainingAmount =
                        getUnallocatedAmount(
                            transaction = transaction,
                            allocations = allocations
                        )

                    if (remainingAmount <= 0.0) {
                        null
                    } else {
                        transaction.category to remainingAmount
                    }
                }
                .groupBy(
                    keySelector = { it.first },
                    valueTransform = { it.second }
                )
                .mapValues { (_, amounts) ->
                    amounts.sum()
                }

        /*
         * --------------------------------------------------------
         * Financial Event category amounts
         * --------------------------------------------------------
         *
         * Multi-month rule:
         *
         * If an event spans multiple months (e.g. Jun & Jul),
         * it is mapped into the pie chart ONLY in its FINAL month.
         * In interim months, 0 is added to categories/pie chart.
         */
        val eventAmountsByCategory =
            mutableMapOf<String, Double>()

        val eventGrossByCategory =
            mutableMapOf<String, Double>()

        val eventReimbursementByCategory =
            mutableMapOf<String, Double>()

        resolvedEvents.forEach { event ->
            val category =
                event.group.category.trim()

            if (category.isBlank()) {
                return@forEach
            }

            // Only map to pie chart in the event's final month
            if (
    event.finalMonth != null &&
    reportRange.contains(
        event.finalMonth.atDay(1)
    )
) {
                if (event.netCost > 0.0) {
                    eventAmountsByCategory[category] =
                        (eventAmountsByCategory[category] ?: 0.0) + event.netCost

                    eventGrossByCategory[category] =
                        (eventGrossByCategory[category] ?: 0.0) + event.totalExpense

                    eventReimbursementByCategory[category] =
                        (eventReimbursementByCategory[category] ?: 0.0) + event.totalReimbursement
                }
            }
        }

        /*
         * Combine ordinary categories + Financial Event category
         */
        val allCategories =
            (normalAmountsByCategory.keys + eventAmountsByCategory.keys)
                .filter { it.isNotBlank() }
                .distinct()

        return allCategories
            .map { category ->
                val normalAmount =
                    normalAmountsByCategory[category] ?: 0.0

                val eventAmount =
                    eventAmountsByCategory[category] ?: 0.0

                val reimbursementAmount =
                    eventReimbursementByCategory[category] ?: 0.0

                ReportsExpenseCategory(
                    category = category,
                    totalAmount = normalAmount + eventAmount,
                    normalAmount = normalAmount,
                    financialEventAmount = eventAmount,
                    reimbursedAmount = reimbursementAmount,
                    effectiveFinancialEventAmount = eventAmount
                )
            }
            .filter {
                it.totalAmount > 0.0
            }
            .sortedByDescending {
                it.totalAmount
            }
    }

    // ------------------------------------------------------------------------
    // Income Categories
    // ------------------------------------------------------------------------

private fun buildIncomeCategories(
    transactions: List<Transaction>,
    reportRange: ReportDateRange,
    resolvedEvents: List<ResolvedFinancialEvent>,
    allocations: List<FinancialEventAllocationEntity>
): List<ReportsIncomeCategory> {

        val normalAmountsByCategory =
            transactions
                .asSequence()
                .filter { transaction ->
                    transaction.type == TransactionType.INCOME &&
                        transaction.role == TransactionRole.NORMAL &&
                        transaction.transferLinkId == null
                }
                .mapNotNull { transaction ->
                    val remainingAmount =
                        getUnallocatedAmount(
                            transaction = transaction,
                            allocations = allocations
                        )

                    if (remainingAmount <= 0.0) {
                        null
                    } else {
                        transaction.category to remainingAmount
                    }
                }
                .groupBy(
                    keySelector = { it.first },
                    valueTransform = { it.second }
                )
                .mapValues { (_, amounts) ->
                    amounts.sum()
                }

        val eventSurplusByCategory =
            mutableMapOf<String, Double>()

        resolvedEvents.forEach { event ->
            val category =
                event.group.category.trim()

            if (category.isBlank()) {
                return@forEach
            }

            // If an event resulted in a net surplus (reimbursements > expenses),
            // report the net surplus as income in its final month
            if (
    event.finalMonth != null &&
    reportRange.contains(
        event.finalMonth.atDay(1)
    ) &&
    event.netCost < 0.0
) {
                val surplus =
                    kotlin.math.abs(event.netCost)

                eventSurplusByCategory[category] =
                    (eventSurplusByCategory[category] ?: 0.0) + surplus
            }
        }

        val allCategories =
            (normalAmountsByCategory.keys + eventSurplusByCategory.keys)
                .filter { it.isNotBlank() }
                .distinct()

        return allCategories
            .map { category ->
                val normalAmount =
                    normalAmountsByCategory[category] ?: 0.0

                val surplusAmount =
                    eventSurplusByCategory[category] ?: 0.0

                ReportsIncomeCategory(
                    category = category,
                    totalAmount = normalAmount + surplusAmount
                )
            }
            .filter {
                it.totalAmount > 0.0
            }
            .sortedByDescending {
                it.totalAmount
            }
    }

    /**
     * Builds Financial Event summaries.
     */
private fun buildFinancialEvents(
    reportRange: ReportDateRange,
    transactions: List<Transaction>,
    resolvedEvents: List<ResolvedFinancialEvent>
): List<ReportsFinancialEvent> {

        val selectedPeriodTransactionIds =
            transactions
                .map { it.id }
                .toSet()

        return resolvedEvents
            .mapNotNull { event ->
val hasActivityInSelectedRange =
    event.coveredMonths.any { month ->

        val monthStart =
            month.atDay(1)

        val monthEnd =
            month.atEndOfMonth()

        !monthEnd.isBefore(
            reportRange.startDate
        ) &&
            !monthStart.isAfter(
                reportRange.endDate
            )
    }

val isFinalMonth =
    event.finalMonth != null &&
        reportRange.contains(
            event.finalMonth.atDay(1)
        )

                // Show event if it has transactions in this month or concludes in this month
                if (
    !hasActivityInSelectedRange &&
    !isFinalMonth
) {
                    return@mapNotNull null
                }

                val selectedPeriodTransactions =
                    event.eventTransactions.filter {
                        it.id in selectedPeriodTransactionIds
                    }

                val selectedPeriodExpense =
                    selectedPeriodTransactions
                        .asSequence()
                        .filter { transaction ->
                            (transaction.type == TransactionType.EXPENSE || transaction.type == TransactionType.DEBIT) &&
                                transaction.role != TransactionRole.TRANSFER_OUT &&
                                transaction.role != TransactionRole.REIMBURSEMENT
                        }
                        .sumOf { transaction ->
                            event.allocationMap[transaction.id] ?: 0.0
                        }

                val selectedPeriodReimbursement =
                    selectedPeriodTransactions
                        .asSequence()
                        .filter { transaction ->
                            transaction.role == TransactionRole.REIMBURSEMENT ||
                                (transaction.type == TransactionType.INCOME &&
                                    transaction.role != TransactionRole.TRANSFER_IN &&
                                    transaction.role != TransactionRole.TRANSFER_OUT)
                        }
                        .sumOf { transaction ->
                            event.allocationMap[transaction.id] ?: 0.0
                        }

                val statusSummary = FinancialEventStatusCalculator.calculate(
                    totalExpense = event.totalExpense,
                    totalReimbursement = event.totalReimbursement,
                    expectedReimbursement = event.group.expectedReimbursement,
                    isManuallySettled = event.group.isManuallySettled
                )

                ReportsFinancialEvent(
                    transactionLinkId = event.group.transactionLinkId,
                    groupName = event.group.groupName,
                    category = event.group.category,
                    expenseAmount = selectedPeriodExpense,
                    reimbursedAmount = selectedPeriodReimbursement,
                    effectiveCost = event.netCost,
                    totalEventExpense = event.totalExpense,
                    totalEventReimbursement = event.totalReimbursement,
                    isFinalMonth = isFinalMonth,
                    coveredMonths = event.coveredMonths,
                    statusSummary = statusSummary,
                    isManuallySettled = event.group.isManuallySettled,
                    expectedReimbursement = event.group.expectedReimbursement
                )
            }
            .filter {
                it.expenseAmount != 0.0 ||
                    it.reimbursedAmount != 0.0 ||
                    it.effectiveCost != 0.0 ||
                    it.coveredMonths.any { month ->

    val monthStart =
        month.atDay(1)

    val monthEnd =
        month.atEndOfMonth()

    !monthEnd.isBefore(
        reportRange.startDate
    ) &&
        !monthStart.isAfter(
            reportRange.endDate
        )
}
            }
            .sortedByDescending {
                kotlin.math.abs(it.effectiveCost)
            }
    }

    // ------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------

    private fun buildInsightsSummary(
        actualIncome: Double,
        expenseCategories: List<ReportsExpenseCategory>,
        categoryByName: Map<String, CategoryEntity>
    ): InsightsSummary {
        val inputs = expenseCategories.map { item ->
            val entity = categoryByName[item.category.trim().lowercase()]
            CategoryExpenseInput(
                categoryName = item.category,
                effectiveAmount = item.totalAmount,
                explicitBucket = entity?.spendingBucket,
                keywords = entity?.keywords.orEmpty()
            )
        }
        return BudgetRuleCalculator.calculate(
            actualIncome = actualIncome,
            expenseCategories = inputs
        )
    }

    private fun buildInsightsTrendPoints(
        anchorMonth: YearMonth,
        window: ComparisonWindow,
        accountFilteredAllTransactions: List<Transaction>,
        resolvedEvents: List<ResolvedFinancialEvent>,
        allocations: List<FinancialEventAllocationEntity>,
        categoryByName: Map<String, CategoryEntity>
    ): List<MonthlySplitTrendPoint> {
        val months = (window.monthsCount - 1 downTo 0).map { anchorMonth.minusMonths(it.toLong()) }
        return months.map { month ->
            val range = ReportDateRange(
                startDate = month.atDay(1),
                endDate = month.atEndOfMonth()
            )
            val monthTxs = accountFilteredAllTransactions.filter { it.belongsToDateRange(range) }
            val monthExpenses = buildExpenseCategories(
                transactions = monthTxs,
                reportRange = range,
                resolvedEvents = resolvedEvents,
                allocations = allocations
            )
            val monthIncome = buildIncomeCategories(
                transactions = monthTxs,
                reportRange = range,
                resolvedEvents = resolvedEvents,
                allocations = allocations
            )
            val monthCashFlow = buildCashFlow(
                expenseCategories = monthExpenses,
                incomeCategories = monthIncome
            )
            val monthSummary = buildInsightsSummary(
                actualIncome = monthCashFlow.actualIncome,
                expenseCategories = monthExpenses,
                categoryByName = categoryByName
            )
            BudgetRuleCalculator.toTrendPoint(month = month, summary = monthSummary)
        }
    }

    private fun syncPayeeDrillDownState(
        current: CategoryDrillDownState,
        expenseBreakdown: com.varsel.expensetracker.domain.engine.PayeeBreakdownResult,
        incomeBreakdown: com.varsel.expensetracker.domain.engine.PayeeBreakdownResult,
        periodLabel: String
    ): CategoryDrillDownState {
        if (!current.isVisible || !current.isPayeeMode) return current
        val breakdown = if (current.flow == ReportsFlow.EXPENSES) expenseBreakdown else incomeBreakdown
        val matched = if (current.isUnrecognizedPayee) {
            breakdown.unrecognized
        } else {
            breakdown.payees.firstOrNull {
                it.key == current.payeeKey ||
                    it.displayName.equals(current.categoryName, ignoreCase = true) ||
                    it.sourceKeys.any { k -> k in current.payeeSourceKeys }
            }
        }
        if (matched == null) {
            return if (current.isUnrecognizedPayee) {
                current.copy(isVisible = false, items = emptyList())
            } else {
                current
            }
        }
        val idSet = matched.transactionIds.toSet()
        val updatedItems = latestTransactions
            .filter { it.id in idSet }
            .sortedByDescending { it.dateTimestamp }
            .map { tx ->
                CategoryDrillDownItem(
                    transactionId = tx.id,
                    description = tx.description,
                    category = tx.category,
                    dateTimestamp = tx.dateTimestamp,
                    amount = tx.amount,
                    isExpense = current.flow == ReportsFlow.EXPENSES,
                    accountLast4 = tx.accountLast4,
                    month = Instant.ofEpochMilli(tx.dateTimestamp).atZone(zoneId).let { YearMonth.from(it) },
                    rawDescription = tx.rawDescription
                )
            }
        return current.copy(
            categoryName = matched.displayName,
            totalCategoryAmount = matched.totalAmount,
            percentOfTotal = matched.sharePercent,
            periodLabel = periodLabel,
            items = updatedItems,
            trendText = matched.unmaskedVpa ?: "${matched.transactionCount} transaction${if (matched.transactionCount == 1) "" else "s"}",
            payeeKey = matched.key,
            payeeSourceKeys = matched.sourceKeys,
            payeeType = matched.type,
            payeeUnmaskedVpa = matched.unmaskedVpa,
            isPayeeCustomized = matched.isRenamedOrMerged || matched.isTypeOverridden
        )
    }

    private data class ReportSourceData(
        val transactions: List<Transaction>,
        val groups: List<TransactionLinkGroup>,
        val allocations: List<FinancialEventAllocationEntity>,
        val categories: List<CategoryEntity>,
        val payeeOverrides: PayeeOverrides
    )

    private fun transactionYearMonth(
    dateTimestamp: Long
): YearMonth {

    return Instant
        .ofEpochMilli(dateTimestamp)
        .atZone(zoneId)
        .let {
            YearMonth.from(
                it.toLocalDate()
            )
        }
}
private fun Transaction.belongsToDateRange(
    range: ReportDateRange
): Boolean {

    val localDate =
        Instant
            .ofEpochMilli(dateTimestamp)
            .atZone(zoneId)
            .toLocalDate()

    return range.contains(
        localDate
    )
}
}
