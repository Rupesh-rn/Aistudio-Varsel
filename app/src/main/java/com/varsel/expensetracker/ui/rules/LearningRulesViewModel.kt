package com.varsel.expensetracker.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.category.RuleApplicationMatcher
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.dao.CustomRuleDao
import com.varsel.expensetracker.data.local.dao.PayeeRuleDao
import com.varsel.expensetracker.data.local.dao.TransactionDao
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity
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
import java.util.Locale
import javax.inject.Inject

enum class LearningRulesTab {
    TRANSACTION_RULES,
    PAYEE_RULES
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

data class LearningRulesUiState(
    val selectedTab: LearningRulesTab = LearningRulesTab.TRANSACTION_RULES,
    val allCategories: List<CategoryEntity> = emptyList(),
    val customRules: List<CustomRuleEntity> = emptyList(),
    val payeeRules: List<PayeeRuleEntity> = emptyList(),
    val totalRuleCount: Int = 0,
    val totalPayeeRuleCount: Int = 0,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val applyPreview: RuleApplyPreviewState? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class LearningRulesViewModel @Inject constructor(
    private val categoryDao: CategoryDao,
    private val customRuleDao: CustomRuleDao,
    private val customRuleRepository: CustomRuleRepository,
    private val payeeRuleDao: PayeeRuleDao,
    private val transactionDao: TransactionDao
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(LearningRulesTab.TRANSACTION_RULES)
    private val _searchQuery = MutableStateFlow("")
    private val _applyPreview = MutableStateFlow<RuleApplyPreviewState?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private data class ExtraUiState(
        val selectedTab: LearningRulesTab,
        val searchQuery: String,
        val applyPreview: RuleApplyPreviewState?,
        val feedbackMessage: String?
    )

    val uiState: StateFlow<LearningRulesUiState> = combine(
        categoryDao.getAllCategories(),
        customRuleDao.getAllRules(),
        payeeRuleDao.getAllRules(),
        combine(_selectedTab, _searchQuery, _applyPreview, _feedbackMessage, ::ExtraUiState)
    ) { categories, rules, payeeRules, extra ->
        val query = extra.searchQuery.trim().lowercase(Locale.ENGLISH)
        val filteredRules = if (query.isBlank()) {
            rules
        } else {
            rules.filter {
                it.pattern.lowercase(Locale.ENGLISH).contains(query) ||
                    it.displayDescription.lowercase(Locale.ENGLISH).contains(query) ||
                    it.categoryName.lowercase(Locale.ENGLISH).contains(query)
            }
        }
        val filteredPayeeRules = if (query.isBlank()) {
            payeeRules
        } else {
            payeeRules.filter {
                it.patternKey.lowercase(Locale.ENGLISH).contains(query) ||
                    it.displayName.orEmpty().lowercase(Locale.ENGLISH).contains(query) ||
                    it.payeeType.orEmpty().lowercase(Locale.ENGLISH).contains(query)
            }
        }

        LearningRulesUiState(
            selectedTab = extra.selectedTab,
            allCategories = categories,
            customRules = filteredRules,
            payeeRules = filteredPayeeRules,
            totalRuleCount = rules.size,
            totalPayeeRuleCount = payeeRules.size,
            searchQuery = extra.searchQuery,
            isLoading = false,
            applyPreview = extra.applyPreview,
            feedbackMessage = extra.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LearningRulesUiState(isLoading = true)
    )

    fun selectTab(tab: LearningRulesTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun consumeFeedbackMessage() {
        _feedbackMessage.value = null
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
                    "Updated existing transaction rule for \"$normalizedPattern\""
                } else {
                    "Transaction rule saved for \"$normalizedPattern\""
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
                    _feedbackMessage.value = "Merged transaction rule into \"$normalizedPattern\""
                } else {
                    customRuleDao.updateRule(
                        CustomRuleEntity(
                            id = id,
                            pattern = normalizedPattern,
                            displayDescription = cleanedDisplay,
                            categoryName = cleanedCategory
                        )
                    )
                    _feedbackMessage.value = "Transaction rule updated for \"$normalizedPattern\""
                }
            }
        }
    }

    fun deleteCustomRule(rule: CustomRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            customRuleDao.deleteRule(rule)
            _feedbackMessage.value = "Deleted transaction rule for \"${rule.pattern}\""
        }
    }

    fun savePayeeRule(
        originalKey: String?,
        patternKey: String,
        displayName: String?,
        payeeType: String?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanKey = patternKey.trim().lowercase(Locale.ENGLISH)
            if (cleanKey.isBlank() || cleanKey == "__unrecognized__") return@launch
            val cleanDisplay = displayName?.trim()?.takeIf { it.isNotBlank() }
            val cleanType = payeeType?.trim()?.uppercase(Locale.ENGLISH)
                ?.takeIf { it == "MERCHANT" || it == "PERSON" }
            if (cleanDisplay == null && cleanType == null) {
                _feedbackMessage.value = "Set a display name or choose Merchant/Person"
                return@launch
            }

            val prevKey = originalKey?.trim()?.lowercase(Locale.ENGLISH)
            if (!prevKey.isNullOrBlank() && prevKey != cleanKey) {
                payeeRuleDao.deleteByKeys(setOf(prevKey))
            }
            payeeRuleDao.upsertRule(
                PayeeRuleEntity(
                    patternKey = cleanKey,
                    displayName = cleanDisplay,
                    payeeType = cleanType,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _feedbackMessage.value = if (originalKey == null) {
                "Payee rule saved for \"$cleanKey\""
            } else {
                "Payee rule updated for \"$cleanKey\""
            }
        }
    }

    fun deletePayeeRule(rule: PayeeRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            payeeRuleDao.deleteByKeys(setOf(rule.patternKey))
            _feedbackMessage.value = "Deleted payee rule for \"${rule.patternKey}\""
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
