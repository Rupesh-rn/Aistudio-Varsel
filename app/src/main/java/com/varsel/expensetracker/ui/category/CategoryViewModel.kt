package com.varsel.expensetracker.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.category.RuleApplicationMatcher
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.dao.CustomRuleDao
import com.varsel.expensetracker.data.local.dao.TransactionDao
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import com.varsel.expensetracker.data.repository.CustomRuleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CategoryTab {
    EXPENSES,
    INCOME,
    RULES;

    companion object {
        fun fromRouteArg(raw: String?): CategoryTab {
            return when (raw?.trim()?.lowercase()) {
                "income" -> INCOME
                "rules", "learning_rules" -> RULES
                else -> EXPENSES
            }
        }
    }
}

data class RuleApplyPreviewState(
    val targetRule: CustomRuleEntity? = null,
    val isAllRules: Boolean = false,
    val isScanning: Boolean = false,
    val isApplying: Boolean = false,
    val uncategorizedOnly: Boolean = true,
    val updateDescriptions: Boolean = false,
    val allUpdates: List<TransactionEntity> = emptyList(),
    val uncategorizedUpdates: List<TransactionEntity> = emptyList(),
    val allUpdatesWithRename: List<TransactionEntity> = emptyList(),
    val uncategorizedUpdatesWithRename: List<TransactionEntity> = emptyList()
) {
    val currentAllUpdates: List<TransactionEntity>
        get() = if (updateDescriptions) allUpdatesWithRename else allUpdates

    val currentUncategorizedUpdates: List<TransactionEntity>
        get() = if (updateDescriptions) uncategorizedUpdatesWithRename else uncategorizedUpdates

    val activeUpdates: List<TransactionEntity>
        get() = if (uncategorizedOnly) currentUncategorizedUpdates else currentAllUpdates

    val hasAnyUpdates: Boolean
        get() = allUpdates.isNotEmpty() || allUpdatesWithRename.isNotEmpty()
}

data class CategoryUiState(
    val allCategories: List<CategoryEntity> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
    val customRules: List<CustomRuleEntity> = emptyList(),
    val totalExpenseCount: Int = 0,
    val totalIncomeCount: Int = 0,
    val totalRuleCount: Int = 0,
    val selectedTab: CategoryTab = CategoryTab.EXPENSES,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val applyPreview: RuleApplyPreviewState? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val categoryDao: CategoryDao,
    private val customRuleDao: CustomRuleDao,
    private val customRuleRepository: CustomRuleRepository,
    private val transactionDao: TransactionDao
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(CategoryTab.EXPENSES)
    private val _searchQuery = MutableStateFlow("")
    private val _applyPreview = MutableStateFlow<RuleApplyPreviewState?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private data class ExtraUiState(
        val selectedTab: CategoryTab,
        val searchQuery: String,
        val applyPreview: RuleApplyPreviewState?,
        val feedbackMessage: String?
    )

    val uiState: StateFlow<CategoryUiState> = combine(
        categoryDao.getAllCategories(),
        customRuleDao.getAllRules(),
        combine(_selectedTab, _searchQuery, _applyPreview, _feedbackMessage, ::ExtraUiState)
    ) { categories, rules, extra ->
        val query = extra.searchQuery.trim().lowercase()

        val allExpenses = categories.filter {
            it.type.equals("EXPENSE", ignoreCase = true) || it.type.equals("BOTH", ignoreCase = true)
        }
        val allIncome = categories.filter {
            it.type.equals("INCOME", ignoreCase = true) || it.type.equals("BOTH", ignoreCase = true)
        }

        val filteredExpenses = if (query.isBlank()) {
            allExpenses
        } else {
            allExpenses.filter {
                it.name.lowercase().contains(query) || it.keywords.lowercase().contains(query)
            }
        }

        val filteredIncome = if (query.isBlank()) {
            allIncome
        } else {
            allIncome.filter {
                it.name.lowercase().contains(query) || it.keywords.lowercase().contains(query)
            }
        }

        val filteredRules = if (query.isBlank()) {
            rules
        } else {
            rules.filter {
                it.pattern.lowercase().contains(query) ||
                    it.displayDescription.lowercase().contains(query) ||
                    it.categoryName.lowercase().contains(query)
            }
        }

        CategoryUiState(
            allCategories = categories,
            expenseCategories = filteredExpenses,
            incomeCategories = filteredIncome,
            customRules = filteredRules,
            totalExpenseCount = allExpenses.size,
            totalIncomeCount = allIncome.size,
            totalRuleCount = rules.size,
            selectedTab = extra.selectedTab,
            searchQuery = extra.searchQuery,
            isLoading = false,
            applyPreview = extra.applyPreview,
            feedbackMessage = extra.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CategoryUiState(isLoading = true)
    )

    fun selectTab(tab: CategoryTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun consumeFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun saveCategory(
        id: Long = 0L,
        name: String,
        type: String = "EXPENSE",
        colorHex: String,
        iconName: String,
        budgetLimit: Double = 0.0,
        keywords: String = "",
        spendingBucket: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedBucket = if (type.equals("INCOME", ignoreCase = true)) {
                null
            } else {
                spendingBucket?.trim()?.uppercase()?.ifBlank { null }
            }
            val category = CategoryEntity(
                id = id,
                name = name.trim(),
                type = type.uppercase().trim(),
                colorHex = colorHex.trim(),
                iconName = iconName.trim(),
                budgetLimit = budgetLimit,
                keywords = keywords.trim(),
                spendingBucket = normalizedBucket
            )
            if (id == 0L) {
                categoryDao.insertCategory(category)
            } else {
                categoryDao.updateCategory(category)
            }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            categoryDao.deleteCategory(category)
        }
    }

    fun saveCustomRule(
        id: Long = 0L,
        merchantPattern: String,
        displayDescription: String,
        categoryName: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedPattern = CustomRuleRepository.normalizePattern(merchantPattern)
            if (normalizedPattern.isBlank()) return@launch
            val cleanedDisplay = displayDescription.trim().ifBlank { merchantPattern.trim() }
            val cleanedCategory = categoryName.trim()

            if (id == 0L) {
                val existed = customRuleRepository.findRule(normalizedPattern) != null
                customRuleRepository.saveRule(
                    pattern = normalizedPattern,
                    displayDescription = cleanedDisplay,
                    categoryName = cleanedCategory
                )
                _feedbackMessage.value = if (existed) {
                    "Updated existing rule for \"$normalizedPattern\""
                } else {
                    "Smart rule saved for \"$normalizedPattern\""
                }
            } else {
                val conflict = customRuleDao.findRuleByPattern(normalizedPattern)
                if (conflict != null && conflict.id != id) {
                    customRuleDao.deleteRule(
                        CustomRuleEntity(
                            id = id,
                            pattern = "",
                            displayDescription = "",
                            categoryName = ""
                        )
                    )
                    customRuleDao.updateRule(
                        conflict.copy(
                            pattern = normalizedPattern,
                            displayDescription = cleanedDisplay,
                            categoryName = cleanedCategory
                        )
                    )
                    _feedbackMessage.value = "Merged rule into existing pattern \"$normalizedPattern\""
                } else {
                    customRuleDao.updateRule(
                        CustomRuleEntity(
                            id = id,
                            pattern = normalizedPattern,
                            displayDescription = cleanedDisplay,
                            categoryName = cleanedCategory
                        )
                    )
                    _feedbackMessage.value = "Smart rule updated for \"$normalizedPattern\""
                }
            }
        }
    }

    fun deleteCustomRule(rule: CustomRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            customRuleDao.deleteRule(rule)
            _feedbackMessage.value = "Deleted rule for \"${rule.pattern}\""
        }
    }

    fun previewApplyRule(rule: CustomRuleEntity) {
        _applyPreview.value = RuleApplyPreviewState(
            targetRule = rule,
            isAllRules = false,
            isScanning = true,
            uncategorizedOnly = true,
            updateDescriptions = false
        )
        viewModelScope.launch(Dispatchers.IO) {
            val transactions = transactionDao.getAllTransactionsList()
            val categoryOnlyPlan = RuleApplicationMatcher.buildUpdatePlan(
                transactions = transactions,
                rules = listOf(rule),
                updateDescriptions = false
            )
            val renamePlan = RuleApplicationMatcher.buildUpdatePlan(
                transactions = transactions,
                rules = listOf(rule),
                updateDescriptions = true
            )
            _applyPreview.value = _applyPreview.value?.copy(
                isScanning = false,
                allUpdates = categoryOnlyPlan.allUpdates,
                uncategorizedUpdates = categoryOnlyPlan.uncategorizedOnlyUpdates,
                allUpdatesWithRename = renamePlan.allUpdates,
                uncategorizedUpdatesWithRename = renamePlan.uncategorizedOnlyUpdates,
                uncategorizedOnly = categoryOnlyPlan.uncategorizedOnlyUpdates.isNotEmpty() ||
                    categoryOnlyPlan.allUpdates.isEmpty()
            )
        }
    }

    fun previewApplyAllRules() {
        _applyPreview.value = RuleApplyPreviewState(
            targetRule = null,
            isAllRules = true,
            isScanning = true,
            uncategorizedOnly = true,
            updateDescriptions = false
        )
        viewModelScope.launch(Dispatchers.IO) {
            val rules = customRuleDao.getAllRulesList()
            val transactions = transactionDao.getAllTransactionsList()
            val categoryOnlyPlan = RuleApplicationMatcher.buildUpdatePlan(
                transactions = transactions,
                rules = rules,
                updateDescriptions = false
            )
            val renamePlan = RuleApplicationMatcher.buildUpdatePlan(
                transactions = transactions,
                rules = rules,
                updateDescriptions = true
            )
            _applyPreview.value = _applyPreview.value?.copy(
                isScanning = false,
                allUpdates = categoryOnlyPlan.allUpdates,
                uncategorizedUpdates = categoryOnlyPlan.uncategorizedOnlyUpdates,
                allUpdatesWithRename = renamePlan.allUpdates,
                uncategorizedUpdatesWithRename = renamePlan.uncategorizedOnlyUpdates,
                uncategorizedOnly = categoryOnlyPlan.uncategorizedOnlyUpdates.isNotEmpty() ||
                    categoryOnlyPlan.allUpdates.isEmpty()
            )
        }
    }

    fun setApplyUncategorizedOnly(only: Boolean) {
        _applyPreview.value = _applyPreview.value?.copy(uncategorizedOnly = only)
    }

    fun setApplyUpdateDescriptions(updateDescriptions: Boolean) {
        _applyPreview.value = _applyPreview.value?.copy(updateDescriptions = updateDescriptions)
    }

    fun dismissApplyDialog() {
        _applyPreview.value = null
    }

    fun confirmApplyRules() {
        val current = _applyPreview.value ?: return
        val updates = current.activeUpdates
        if (updates.isEmpty() || current.isApplying) {
            _applyPreview.value = null
            return
        }
        _applyPreview.value = current.copy(isApplying = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                transactionDao.updateTransactions(updates)
                val count = updates.size
                _feedbackMessage.value = if (count == 1) {
                    "Updated 1 transaction"
                } else {
                    "Updated $count transactions"
                }
            } catch (e: Exception) {
                _feedbackMessage.value = "Couldn't apply rules: ${e.message ?: "unexpected error"}"
            } finally {
                _applyPreview.value = null
            }
        }
    }
}
