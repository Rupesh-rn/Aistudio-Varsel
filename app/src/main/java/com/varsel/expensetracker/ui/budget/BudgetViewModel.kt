package com.varsel.expensetracker.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import com.varsel.expensetracker.data.preference.BudgetDisplayConfig
import com.varsel.expensetracker.data.preference.BudgetDisplayRepository
import com.varsel.expensetracker.domain.engine.MonthlyAffordabilityCalculator
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.budget.MonthlyAffordabilitySummary
import com.varsel.expensetracker.domain.model.loan.LoanSummary
import com.varsel.expensetracker.domain.model.recurring.RecurringItem
import com.varsel.expensetracker.domain.repository.BudgetRepository
import com.varsel.expensetracker.domain.repository.GoalAllocationRepository
import com.varsel.expensetracker.domain.repository.LoanRepository
import com.varsel.expensetracker.domain.repository.RecurringRepository
import com.varsel.expensetracker.domain.repository.StatementSnapshotRepository
import com.varsel.expensetracker.domain.repository.TransactionRepository
import com.varsel.expensetracker.ui.budget.model.BudgetGroupUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetHistoryUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import com.varsel.expensetracker.ui.mapper.DashboardUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BudgetScreenState(
    val budgets: List<BudgetUiModel> = emptyList(),
    val budgetGroups: List<BudgetGroupUiModel> = emptyList(),
    val expenseBudgetGroups: List<BudgetGroupUiModel> = emptyList(),
    val goalModels: List<BudgetUiModel> = emptyList(),
    val allBudgets: List<BudgetUiModel> = emptyList(),
    val allTransactions: List<Transaction> = emptyList(),
    val allGoalAllocations: List<GoalAllocationEntity> = emptyList(),
    val hiddenBudgetIds: Set<Long> = emptySet(),
    val totalBudgetLimit: Double = 0.0,
    val totalAmountSpent: Double = 0.0,
    val totalAmountLeft: Double = 0.0,
    val totalGoalTarget: Double = 0.0,
    val totalGoalAllocated: Double = 0.0,
    val totalGoalRemaining: Double = 0.0,
    val affordabilitySummary: MonthlyAffordabilitySummary? = null,
    val isLoading: Boolean = false,
    val availableCategories: List<CategoryEntity> = emptyList()
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val goalAllocationRepository: GoalAllocationRepository,
    private val categoryDao: CategoryDao,
    private val budgetDisplayRepository: BudgetDisplayRepository,
    private val statementSnapshotRepository: StatementSnapshotRepository,
    private val loanRepository: LoanRepository,
    private val recurringRepository: RecurringRepository,
    private val dashboardUiMapper: DashboardUiMapper
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val uiState: StateFlow<BudgetScreenState> = combine(
        budgetRepository.getAllBudgets(),
        transactionRepository.getAllTransactions(),
        goalAllocationRepository.getAllAllocations(),
        categoryDao.getAllCategories(),
        budgetDisplayRepository.config,
        statementSnapshotRepository.observeAllSnapshots(),
        loanRepository.getAllLoansSummary(),
        recurringRepository.getActiveRecurringItems()
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val rawBudgets = args[0] as List<BudgetEntity>
        @Suppress("UNCHECKED_CAST")
        val transactions = args[1] as List<Transaction>
        @Suppress("UNCHECKED_CAST")
        val goalAllocations = args[2] as List<GoalAllocationEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = args[3] as List<CategoryEntity>
        val displayConfig = args[4] as BudgetDisplayConfig
        @Suppress("UNCHECKED_CAST")
        val snapshots = args[5] as List<com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity>
        @Suppress("UNCHECKED_CAST")
        val loans = args[6] as List<LoanSummary>
        @Suppress("UNCHECKED_CAST")
        val activeRecurring = args[7] as List<RecurringItem>

        val orderMap = displayConfig.orderedBudgetIds.mapIndexed { idx, id -> id to idx }.toMap()
        val sortedRaw = rawBudgets.sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }

        val allBudgetUiModels = sortedRaw.map { budget ->
            BudgetCalculator.computeBudgetUiModel(
                budget = budget,
                transactions = transactions,
                goalAllocations = goalAllocations
            )
        }

        val totalBalance = dashboardUiMapper.map(
            transactions = transactions,
            snapshots = snapshots
        ).balanceSummary.totalBalance

        val affordability = MonthlyAffordabilityCalculator.compute(
            availableBalance = totalBalance,
            allBudgets = allBudgetUiModels,
            loans = loans,
            recurringItems = activeRecurring
        )

        val visibleBudgets = allBudgetUiModels.filter { it.budget.id !in displayConfig.hiddenBudgetIds }
        val visibleExpenses = visibleBudgets.filter { !it.isGoal }
        val visibleGoals = visibleBudgets.filter { it.isGoal }
        val budgetGroups = BudgetCalculator.groupBudgets(visibleBudgets)
        val expenseBudgetGroups = BudgetCalculator.groupBudgets(visibleExpenses)
        val (totalLimit, totalSpent, totalLeft) = BudgetCalculator.computeTopLevelTotals(visibleExpenses)
        val (totalGoalTarget, totalGoalAllocated, totalGoalRemaining) = BudgetCalculator.computeGoalTotals(visibleGoals)

        BudgetScreenState(
            budgets = visibleBudgets,
            budgetGroups = budgetGroups,
            expenseBudgetGroups = expenseBudgetGroups,
            goalModels = visibleGoals,
            allBudgets = allBudgetUiModels,
            allTransactions = transactions,
            allGoalAllocations = goalAllocations,
            hiddenBudgetIds = displayConfig.hiddenBudgetIds,
            totalBudgetLimit = totalLimit,
            totalAmountSpent = totalSpent,
            totalAmountLeft = totalLeft,
            totalGoalTarget = totalGoalTarget,
            totalGoalAllocated = totalGoalAllocated,
            totalGoalRemaining = totalGoalRemaining,
            affordabilitySummary = affordability,
            isLoading = false,
            availableCategories = categories
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BudgetScreenState(isLoading = true)
    )

    private val detailFlows = mutableMapOf<Pair<Long, Long>, StateFlow<BudgetUiModel?>>()
    private val historyFlows = mutableMapOf<Long, StateFlow<BudgetHistoryUiModel?>>()

    fun getBudgetDetail(budgetId: Long, referenceTime: Long = System.currentTimeMillis()): StateFlow<BudgetUiModel?> {
        val key = Pair(budgetId, referenceTime)
        return detailFlows.getOrPut(key) {
            combine(
                budgetRepository.getBudgetById(budgetId),
                transactionRepository.getAllTransactions(),
                goalAllocationRepository.getAllAllocations()
            ) { budget, transactions, goalAllocations ->
                if (budget != null) {
                    BudgetCalculator.computeBudgetUiModel(
                        budget = budget,
                        transactions = transactions,
                        referenceTime = referenceTime,
                        goalAllocations = goalAllocations
                    )
                } else null
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null
            )
        }
    }

    fun getBudgetHistory(budgetId: Long): StateFlow<BudgetHistoryUiModel?> {
        return historyFlows.getOrPut(budgetId) {
            combine(
                budgetRepository.getBudgetById(budgetId),
                transactionRepository.getAllTransactions(),
                goalAllocationRepository.getAllAllocations()
            ) { budget, transactions, goalAllocations ->
                if (budget != null) {
                    BudgetCalculator.computeBudgetHistory(
                        budget = budget,
                        transactions = transactions,
                        goalAllocations = goalAllocations
                    )
                } else null
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null
            )
        }
    }

    fun createBudget(
        name: String,
        categoryName: String,
        amount: Double,
        period: String = "MONTHLY",
        startDayOfMonth: Int = 1,
        limitTotalType: String = "CONTRIBUTED",
        spendingLimitType: String = "FIXED",
        budgetType: String = "EXPENSE",
        colorHex: String? = null,
        iconName: String? = null,
        matchKeywords: String? = null,
        goalTrackingMode: String? = null,
        targetDateMillis: Long? = null
    ) {
        viewModelScope.launch {
            val isGoal = budgetType.equals("SAVINGS", ignoreCase = true)
            val normalizedKeywords = if (isGoal) null else BudgetCalculator.normalizeMatchKeywords(matchKeywords)
            val resolvedName = name.ifBlank { if (isGoal) "New Goal" else categoryName }
            val resolvedTrackingMode = if (isGoal) {
                if (goalTrackingMode.equals("REPEATING", ignoreCase = true)) "REPEATING" else "CUMULATIVE"
            } else null
            val resolvedTargetDate = if (isGoal && resolvedTrackingMode == "CUMULATIVE") targetDateMillis else null

            val effectiveAmount = if (isGoal) {
                amount
            } else {
                val existingBudgets = budgetRepository.getAllBudgets().first()
                val plan = BudgetCalculator.computeBudgetLimitAdjustment(
                    name = resolvedName,
                    categoryName = categoryName,
                    amount = amount,
                    period = period,
                    budgetType = budgetType,
                    matchKeywords = normalizedKeywords,
                    existingBudgets = existingBudgets
                )
                if (plan.parentToRaise != null && plan.raisedParentAmount != null) {
                    budgetRepository.updateBudget(plan.parentToRaise.copy(amount = plan.raisedParentAmount))
                }
                plan.confirmationMessage?.let { _messages.send(it) }
                plan.effectiveAmount
            }

            val budget = BudgetEntity(
                name = resolvedName,
                categoryName = categoryName,
                amount = effectiveAmount,
                period = period,
                startDayOfMonth = startDayOfMonth,
                limitTotalType = limitTotalType,
                spendingLimitType = spendingLimitType,
                budgetType = budgetType,
                colorHex = colorHex,
                iconName = iconName,
                matchKeywords = normalizedKeywords,
                goalTrackingMode = resolvedTrackingMode,
                targetDateMillis = resolvedTargetDate
            )
            budgetRepository.insertBudget(budget)
        }
    }

    fun updateBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            val isGoal = BudgetCalculator.isGoal(budget)
            if (isGoal) {
                val resolvedTrackingMode = if (budget.goalTrackingMode.equals("REPEATING", ignoreCase = true)) {
                    "REPEATING"
                } else {
                    "CUMULATIVE"
                }
                val resolvedTargetDate = if (resolvedTrackingMode == "CUMULATIVE") budget.targetDateMillis else null
                budgetRepository.updateBudget(
                    budget.copy(
                        matchKeywords = null,
                        goalTrackingMode = resolvedTrackingMode,
                        targetDateMillis = resolvedTargetDate
                    )
                )
            } else {
                val normalizedKeywords = BudgetCalculator.normalizeMatchKeywords(budget.matchKeywords)
                val existingBudgets = budgetRepository.getAllBudgets().first()
                val plan = BudgetCalculator.computeBudgetLimitAdjustment(
                    name = budget.name,
                    categoryName = budget.categoryName,
                    amount = budget.amount,
                    period = budget.period,
                    budgetType = budget.budgetType,
                    matchKeywords = normalizedKeywords,
                    existingBudgets = existingBudgets,
                    editingBudgetId = budget.id
                )
                if (plan.parentToRaise != null && plan.raisedParentAmount != null) {
                    budgetRepository.updateBudget(plan.parentToRaise.copy(amount = plan.raisedParentAmount))
                }
                budgetRepository.updateBudget(
                    budget.copy(
                        amount = plan.effectiveAmount,
                        matchKeywords = normalizedKeywords
                    )
                )
                plan.confirmationMessage?.let { _messages.send(it) }
            }
        }
    }

    fun upsertGoalAllocation(
        goalId: Long,
        transactionId: Long,
        amount: Double,
        onError: ((String) -> Unit)? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val allTransactions = transactionRepository.getAllTransactions().first()
            val transaction = allTransactions.firstOrNull { it.id == transactionId }
            if (transaction == null) {
                val msg = "Transaction not found."
                onError?.invoke(msg)
                _messages.send(msg)
                return@launch
            }
            val allAllocations = goalAllocationRepository.getAllAllocations().first()
            val validationError = BudgetCalculator.validateGoalAllocationAmount(
                transaction = transaction,
                goalId = goalId,
                requestedAmount = amount,
                allTransactions = allTransactions,
                allAllocations = allAllocations
            )
            if (validationError != null) {
                onError?.invoke(validationError)
                _messages.send(validationError)
                return@launch
            }
            goalAllocationRepository.upsertAllocation(goalId, transactionId, amount)
            onSuccess?.invoke()
            _messages.send("Allocated ${BudgetCalculator.formatCurrency(amount)} to Goal.")
        }
    }

    fun deleteGoalAllocation(goalId: Long, transactionId: Long) {
        viewModelScope.launch {
            goalAllocationRepository.deleteAllocation(goalId, transactionId)
            _messages.send("Contribution removed from Goal.")
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            budgetRepository.deleteBudgetById(budgetId)
        }
    }

    fun toggleHideBudget(budgetId: Long) {
        viewModelScope.launch {
            budgetDisplayRepository.toggleHideBudget(budgetId)
        }
    }

    fun moveBudgetUp(budgetId: Long) {
        val currentOrder = uiState.value.allBudgets.map { it.budget.id }.toMutableList()
        val index = currentOrder.indexOf(budgetId)
        if (index > 0) {
            currentOrder.removeAt(index)
            currentOrder.add(index - 1, budgetId)
            viewModelScope.launch {
                budgetDisplayRepository.saveOrder(currentOrder)
            }
        }
    }

    fun moveBudgetDown(budgetId: Long) {
        val currentOrder = uiState.value.allBudgets.map { it.budget.id }.toMutableList()
        val index = currentOrder.indexOf(budgetId)
        if (index in 0 until currentOrder.size - 1) {
            currentOrder.removeAt(index)
            currentOrder.add(index + 1, budgetId)
            viewModelScope.launch {
                budgetDisplayRepository.saveOrder(currentOrder)
            }
        }
    }
}
