package com.varsel.expensetracker.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.entity.CategoryEntity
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
    INCOME;

    companion object {
        fun fromRouteArg(raw: String?): CategoryTab {
            return when (raw?.trim()?.lowercase()) {
                "income" -> INCOME
                else -> EXPENSES
            }
        }
    }
}

data class CategoryUiState(
    val allCategories: List<CategoryEntity> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
    val totalExpenseCount: Int = 0,
    val totalIncomeCount: Int = 0,
    val selectedTab: CategoryTab = CategoryTab.EXPENSES,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val categoryDao: CategoryDao
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(CategoryTab.EXPENSES)
    private val _searchQuery = MutableStateFlow("")

    val uiState: StateFlow<CategoryUiState> = combine(
        categoryDao.getAllCategories(),
        _selectedTab,
        _searchQuery
    ) { categories, selectedTab, searchQuery ->
        val query = searchQuery.trim().lowercase()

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

        CategoryUiState(
            allCategories = categories,
            expenseCategories = filteredExpenses,
            incomeCategories = filteredIncome,
            totalExpenseCount = allExpenses.size,
            totalIncomeCount = allIncome.size,
            selectedTab = selectedTab,
            searchQuery = searchQuery,
            isLoading = false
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
}
