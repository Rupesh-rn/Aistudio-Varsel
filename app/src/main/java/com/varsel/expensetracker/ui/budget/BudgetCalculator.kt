package com.varsel.expensetracker.ui.budget

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import com.varsel.expensetracker.category.CategoryIconCatalog
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.ui.budget.model.BudgetAdjustmentPlan
import com.varsel.expensetracker.ui.budget.model.BudgetGroupUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetHistoryUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetMatchPreview
import com.varsel.expensetracker.ui.budget.model.BudgetPastPeriodUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetTrendPoint
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import com.varsel.expensetracker.ui.budget.model.DailySpendingPoint
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

object BudgetCalculator {

    fun formatCurrency(amount: Double, round: Boolean = false): String {
        return com.varsel.expensetracker.util.CurrencyFormatter.format(amount, includeDecimals = !round)
    }

    fun parseMatchKeywords(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(',', '\n')
            .map { it.trim().lowercase(Locale.getDefault()) }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun normalizeMatchKeywords(csv: String?): String? {
        val parsed = parseMatchKeywords(csv)
        return if (parsed.isEmpty()) null else parsed.joinToString(", ")
    }

    fun isTargeted(budget: BudgetEntity): Boolean {
        return parseMatchKeywords(budget.matchKeywords).isNotEmpty()
    }

    private fun isAllCategoriesName(categoryName: String): Boolean {
        return categoryName.equals("ALL", ignoreCase = true) ||
            categoryName.equals("All Expenses", ignoreCase = true) ||
            categoryName.equals("All Savings", ignoreCase = true) ||
            categoryName.equals("Total Savings", ignoreCase = true)
    }

    fun matchesKeyword(text: String, keyword: String): Boolean {
        val normalizedKeyword = keyword.trim()
        if (normalizedKeyword.isEmpty() || text.isBlank()) return false
        val useWordBoundary = normalizedKeyword.length <= 4 && normalizedKeyword.all { it.isLetterOrDigit() }
        return if (useWordBoundary) {
            Regex("(?<![A-Za-z0-9])${Regex.escape(normalizedKeyword)}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
                .containsMatchIn(text)
        } else {
            text.contains(normalizedKeyword, ignoreCase = true)
        }
    }

    fun matchesTransactionText(
        description: String,
        rawDescription: String?,
        keywords: List<String>,
        notes: String? = null
    ): Boolean {
        if (keywords.isEmpty()) return true
        return keywords.any { kw ->
            matchesKeyword(description, kw) ||
                (!rawDescription.isNullOrBlank() && matchesKeyword(rawDescription, kw)) ||
                (!notes.isNullOrBlank() && matchesKeyword(notes, kw))
        }
    }

    fun periodShortLabel(period: String): String = when (period.uppercase(Locale.getDefault())) {
        "WEEKLY" -> "wk"
        "YEARLY" -> "yr"
        else -> "mo"
    }

    fun toMonthlyEquivalent(amount: Double, period: String): Double = when (period.uppercase(Locale.getDefault())) {
        "WEEKLY" -> (amount * 52.0) / 12.0
        "YEARLY" -> amount / 12.0
        else -> amount
    }

    fun fromMonthlyEquivalent(monthlyAmount: Double, period: String): Double = when (period.uppercase(Locale.getDefault())) {
        "WEEKLY" -> (monthlyAmount * 12.0) / 52.0
        "YEARLY" -> monthlyAmount * 12.0
        else -> monthlyAmount
    }

    /**
     * Reconciles parent category budget vs. child targeted budget limits in either direction.
     * - Parent created/edited lower than an existing child target -> raises parent amount to fit.
     * - Child created/edited higher than its existing parent -> raises parent amount to accommodate child.
     * Compares normalized monthly equivalents when periods differ, preserving exact numbers when periods match.
     */
    fun computeBudgetLimitAdjustment(
        name: String,
        categoryName: String,
        amount: Double,
        period: String,
        budgetType: String,
        matchKeywords: String?,
        existingBudgets: List<BudgetEntity>,
        editingBudgetId: Long? = null
    ): BudgetAdjustmentPlan {
        if (!budgetType.equals("EXPENSE", ignoreCase = true) || amount <= 0.0 || categoryName.isBlank()) {
            return BudgetAdjustmentPlan(effectiveAmount = amount)
        }

        val normalizedCategory = categoryName.trim()
        val isTarget = parseMatchKeywords(matchKeywords).isNotEmpty()
        val others = existingBudgets.filter { b ->
            (editingBudgetId == null || b.id != editingBudgetId) &&
                b.budgetType.equals("EXPENSE", ignoreCase = true) &&
                b.categoryName.trim().equals(normalizedCategory, ignoreCase = true)
        }

        val enteredMonthly = toMonthlyEquivalent(amount, period)
        val displayName = name.trim().ifBlank { normalizedCategory }
        val thisPeriodLabel = periodShortLabel(period)

        if (!isTarget) {
            val childTargets = others.filter { isTargeted(it) }
            val largestChild = childTargets.maxByOrNull { toMonthlyEquivalent(it.amount, it.period) }
                ?: return BudgetAdjustmentPlan(effectiveAmount = amount)
            val largestChildMonthly = toMonthlyEquivalent(largestChild.amount, largestChild.period)

            if (largestChildMonthly > enteredMonthly + 0.01) {
                val samePeriod = largestChild.period.equals(period, ignoreCase = true)
                val adjustedParentAmount = if (samePeriod) {
                    largestChild.amount
                } else {
                    ceil(fromMonthlyEquivalent(largestChildMonthly, period))
                }
                val childPeriodLabel = periodShortLabel(largestChild.period)
                val childDisplay = "${formatCurrency(largestChild.amount, round = true)}/$childPeriodLabel" +
                    if (!samePeriod) " (≈ ${formatCurrency(largestChildMonthly, round = true)}/mo)" else ""
                val warning = "Targeted budget '${largestChild.name}' ($childDisplay) is higher than " +
                    "${formatCurrency(amount, round = true)}/$thisPeriodLabel. Saving will raise " +
                    "'$displayName' to ${formatCurrency(adjustedParentAmount, round = true)}/$thisPeriodLabel."
                val confirmation = "Raised '$displayName' budget to " +
                    "${formatCurrency(adjustedParentAmount, round = true)}/$thisPeriodLabel to fit '${largestChild.name}'."
                return BudgetAdjustmentPlan(
                    effectiveAmount = adjustedParentAmount,
                    warningMessage = warning,
                    confirmationMessage = confirmation
                )
            }
        } else {
            val parent = others.firstOrNull { !isTargeted(it) }
                ?: return BudgetAdjustmentPlan(effectiveAmount = amount)
            val parentMonthly = toMonthlyEquivalent(parent.amount, parent.period)

            if (enteredMonthly > parentMonthly + 0.01) {
                val samePeriod = parent.period.equals(period, ignoreCase = true)
                val adjustedParentAmount = if (samePeriod) {
                    amount
                } else {
                    ceil(fromMonthlyEquivalent(enteredMonthly, parent.period))
                }
                val parentPeriodLabel = periodShortLabel(parent.period)
                val warning = "Parent budget '${parent.name}' is currently " +
                    "${formatCurrency(parent.amount, round = true)}/$parentPeriodLabel. Saving will raise " +
                    "'${parent.name}' to ${formatCurrency(adjustedParentAmount, round = true)}/$parentPeriodLabel " +
                    "to accommodate '$displayName'."
                val confirmation = "Raised '${parent.name}' budget to " +
                    "${formatCurrency(adjustedParentAmount, round = true)}/$parentPeriodLabel to accommodate '$displayName'."
                return BudgetAdjustmentPlan(
                    effectiveAmount = amount,
                    parentToRaise = parent,
                    raisedParentAmount = adjustedParentAmount,
                    warningMessage = warning,
                    confirmationMessage = confirmation
                )
            }
        }

        return BudgetAdjustmentPlan(effectiveAmount = amount)
    }

    fun computeMatchPreview(
        categoryName: String,
        keywordsCsv: String?,
        period: String,
        startDayOfMonth: Int,
        transactions: List<Transaction>,
        referenceTime: Long = System.currentTimeMillis()
    ): BudgetMatchPreview {
        val keywords = parseMatchKeywords(keywordsCsv)
        if (keywords.isEmpty()) return BudgetMatchPreview(matchCount = 0, totalAmount = 0.0)
        val bounds = calculatePeriodBounds(
            period = period,
            startDayOfMonth = startDayOfMonth,
            referenceTime = referenceTime
        )
        val isAll = isAllCategoriesName(categoryName)
        val matched = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                !tx.isTransfer &&
                tx.dateTimestamp in bounds.startMillis..bounds.endMillis &&
                (isAll || tx.category.equals(categoryName, ignoreCase = true)) &&
                matchesTransactionText(tx.description, tx.rawDescription, keywords, tx.notes)
        }
        return BudgetMatchPreview(
            matchCount = matched.size,
            totalAmount = matched.sumOf { it.amount }
        )
    }

    fun groupBudgets(budgets: List<BudgetUiModel>): List<BudgetGroupUiModel> {
        val parents = budgets.filter { !it.isTargeted }
        val targets = budgets.filter { it.isTargeted }

        val parentKeyToId = mutableMapOf<Pair<String, String>, Long>()
        for (parent in parents) {
            val key = parent.budget.budgetType.uppercase(Locale.getDefault()) to
                parent.budget.categoryName.trim().lowercase(Locale.getDefault())
            if (key !in parentKeyToId) {
                parentKeyToId[key] = parent.budget.id
            }
        }

        val targetsByParentId = mutableMapOf<Long, MutableList<BudgetUiModel>>()
        val orphanedTargetIds = mutableSetOf<Long>()

        for (target in targets) {
            val key = target.budget.budgetType.uppercase(Locale.getDefault()) to
                target.budget.categoryName.trim().lowercase(Locale.getDefault())
            val parentId = parentKeyToId[key]
            if (parentId != null) {
                targetsByParentId.getOrPut(parentId) { mutableListOf() }.add(target)
            } else {
                orphanedTargetIds.add(target.budget.id)
            }
        }

        val groups = mutableListOf<BudgetGroupUiModel>()
        for (model in budgets) {
            if (!model.isTargeted) {
                groups.add(
                    BudgetGroupUiModel(
                        parent = model,
                        nestedTargets = targetsByParentId[model.budget.id].orEmpty()
                    )
                )
            } else if (model.budget.id in orphanedTargetIds) {
                groups.add(BudgetGroupUiModel(parent = model, nestedTargets = emptyList()))
            }
        }
        return groups
    }

    fun computeTopLevelTotals(budgets: List<BudgetUiModel>): Triple<Double, Double, Double> {
        val topLevel = groupBudgets(budgets).map { it.parent }
        val totalLimit = topLevel.sumOf { it.budget.amount }
        val totalSpent = topLevel.sumOf { it.amountSpent }
        val totalLeft = (totalLimit - totalSpent).coerceAtLeast(0.0)
        return Triple(totalLimit, totalSpent, totalLeft)
    }

    data class PeriodBounds(
        val startMillis: Long,
        val endMillis: Long,
        val totalDays: Int,
        val daysPassed: Int,
        val daysRemaining: Int,
        val startFormatted: String,
        val endFormatted: String,
        val startFull: String,
        val endFull: String
    )

    fun calculatePeriodBounds(
        period: String,
        startDayOfMonth: Int,
        referenceTime: Long = System.currentTimeMillis()
    ): PeriodBounds {
        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceTime
        }

        when (period.uppercase()) {
            "WEEKLY" -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis

                cal.add(Calendar.DAY_OF_WEEK, 6)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis

                val totalDays = 7
                val daysPassed = (((referenceTime - start).coerceAtLeast(0L)) / TimeUnit.DAYS.toMillis(1)).toInt() + 1
                val daysRemaining = (totalDays - daysPassed).coerceAtLeast(0)

                val shortDf = SimpleDateFormat("MMM d", Locale.getDefault())
                val fullDf = SimpleDateFormat("MMMM d", Locale.getDefault())

                return PeriodBounds(
                    startMillis = start,
                    endMillis = end,
                    totalDays = totalDays,
                    daysPassed = daysPassed.coerceIn(1, totalDays),
                    daysRemaining = daysRemaining,
                    startFormatted = shortDf.format(start),
                    endFormatted = shortDf.format(end),
                    startFull = fullDf.format(start),
                    endFull = fullDf.format(end)
                )
            }
            "YEARLY" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis

                val totalDays = cal.getActualMaximum(Calendar.DAY_OF_YEAR)
                cal.set(Calendar.DAY_OF_YEAR, totalDays)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis

                val daysPassed = (((referenceTime - start).coerceAtLeast(0L)) / TimeUnit.DAYS.toMillis(1)).toInt() + 1
                val daysRemaining = (totalDays - daysPassed).coerceAtLeast(0)

                val shortDf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                val fullDf = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())

                return PeriodBounds(
                    startMillis = start,
                    endMillis = end,
                    totalDays = totalDays,
                    daysPassed = daysPassed.coerceIn(1, totalDays),
                    daysRemaining = daysRemaining,
                    startFormatted = shortDf.format(start),
                    endFormatted = shortDf.format(end),
                    startFull = fullDf.format(start),
                    endFull = fullDf.format(end)
                )
            }
            else -> {
                // Monthly
                val safeStartDay = startDayOfMonth.coerceIn(1, 28)
                val currentDay = cal.get(Calendar.DAY_OF_MONTH)

                val startCal = Calendar.getInstance().apply {
                    timeInMillis = referenceTime
                    if (currentDay < safeStartDay) {
                        add(Calendar.MONTH, -1)
                    }
                    set(Calendar.DAY_OF_MONTH, safeStartDay)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }

                val start = startCal.timeInMillis
                val end = endCal.timeInMillis

                val totalDays = ((end - start) / TimeUnit.DAYS.toMillis(1)).toInt() + 1
                val daysPassed = (((referenceTime - start).coerceAtLeast(0L)) / TimeUnit.DAYS.toMillis(1)).toInt() + 1
                val daysRemaining = (totalDays - daysPassed).coerceAtLeast(0)

                val shortDf = SimpleDateFormat("MMM d", Locale.getDefault())
                val fullDf = SimpleDateFormat("MMMM d", Locale.getDefault())

                return PeriodBounds(
                    startMillis = start,
                    endMillis = end,
                    totalDays = totalDays,
                    daysPassed = daysPassed.coerceIn(1, totalDays),
                    daysRemaining = daysRemaining,
                    startFormatted = shortDf.format(start),
                    endFormatted = shortDf.format(end),
                    startFull = fullDf.format(start),
                    endFull = fullDf.format(end)
                )
            }
        }
    }

    fun computeBudgetUiModel(
        budget: BudgetEntity,
        transactions: List<Transaction>,
        referenceTime: Long = System.currentTimeMillis()
    ): BudgetUiModel {
        val bounds = calculatePeriodBounds(
            period = budget.period,
            startDayOfMonth = budget.startDayOfMonth,
            referenceTime = referenceTime
        )

        // Filter contributing transactions
        val isSavings = budget.budgetType.equals("SAVINGS", ignoreCase = true)
        val isAllCategories = isAllCategoriesName(budget.categoryName)
        val keywords = parseMatchKeywords(budget.matchKeywords)
        val isTargeted = keywords.isNotEmpty()

        val contributingTransactions = transactions.filter { tx ->
            val matchesType = if (isSavings) {
                tx.type == TransactionType.INCOME || tx.category.contains("Saving", ignoreCase = true) || tx.category.contains("Investment", ignoreCase = true)
            } else {
                tx.type == TransactionType.EXPENSE
            }
            matchesType &&
                    !tx.isTransfer &&
                    tx.dateTimestamp in bounds.startMillis..bounds.endMillis &&
                    (isAllCategories || tx.category.equals(budget.categoryName, ignoreCase = true)) &&
                    matchesTransactionText(tx.description, tx.rawDescription, keywords, tx.notes)
        }.sortedByDescending { it.dateTimestamp }

        val amountSpent = contributingTransactions.sumOf { it.amount }
        val amountLeft = (budget.amount - amountSpent).coerceAtLeast(0.0)
        val isOverBudget = if (isSavings) false else (amountSpent > budget.amount)
        val overBudgetAmount = if (isOverBudget) amountSpent - budget.amount else 0.0

        val percentSpent = if (budget.amount > 0) {
            ((amountSpent / budget.amount) * 100).toInt()
        } else 0

        val spentRatio = if (budget.amount > 0) {
            (amountSpent / budget.amount).toFloat()
        } else 0f

        val todayRatio = if (bounds.totalDays > 0) {
            (bounds.daysPassed.toFloat() / bounds.totalDays.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val dailyAllowance = if (bounds.daysRemaining > 0) {
            amountLeft / bounds.daysRemaining
        } else 0.0

        val targetDailyAllowance = if (bounds.totalDays > 0) {
            budget.amount / bounds.totalDays
        } else 0.0

        val dailyAllowanceText = if (isSavings) {
            when {
                amountSpent >= budget.amount -> "Savings goal reached! 🎉"
                bounds.daysRemaining == 0 -> "Last day of period"
                else -> "Save ${formatCurrency(dailyAllowance, round = true)}/day for ${bounds.daysRemaining} more days"
            }
        } else {
            when {
                isOverBudget -> "Over budget by ${formatCurrency(overBudgetAmount, round = true)}"
                bounds.daysRemaining == 0 -> "Last day of period"
                else -> "You can spend ${formatCurrency(dailyAllowance, round = true)}/day for ${bounds.daysRemaining} more days"
            }
        }

        // Daily spending points for trend
        val dailyMap = mutableMapOf<Int, Double>()
        val cal = Calendar.getInstance()
        contributingTransactions.forEach { tx ->
            cal.timeInMillis = tx.dateTimestamp
            val day = cal.get(Calendar.DAY_OF_MONTH)
            dailyMap[day] = (dailyMap[day] ?: 0.0) + tx.amount
        }

        val dailyPoints = (1..bounds.daysPassed).map { day ->
            DailySpendingPoint(
                dayNumber = day,
                dayLabel = "Day $day",
                amount = dailyMap[day] ?: 0.0
            )
        }

        val categoryIconKey = budget.iconName
            ?: CategoryIconCatalog.iconKeyForCategory(budget.categoryName)
        val categoryIcon = CategoryIconCatalog.iconFor(categoryIconKey)
        val categoryColorHex = budget.colorHex
            ?: CategoryIconCatalog.getCategory(budget.categoryName)?.colorHex
            ?: "#3F51B5"

        return BudgetUiModel(
            budget = budget,
            amountSpent = amountSpent,
            amountLeft = amountLeft,
            percentSpent = percentSpent,
            spentRatio = spentRatio,
            periodLabel = "${bounds.startFormatted} - ${bounds.endFormatted}",
            periodStartFormatted = bounds.startFormatted,
            periodEndFormatted = bounds.endFormatted,
            periodStartFull = bounds.startFull,
            periodEndFull = bounds.endFull,
            todayRatio = todayRatio,
            daysRemaining = bounds.daysRemaining,
            totalDaysInPeriod = bounds.totalDays,
            dailyAllowance = dailyAllowance,
            dailyAllowanceText = dailyAllowanceText,
            isOverBudget = isOverBudget,
            overBudgetAmount = overBudgetAmount,
            categoryIcon = categoryIcon,
            categoryColorHex = categoryColorHex,
            transactions = contributingTransactions,
            dailySpending = dailyPoints,
            targetDailyAllowance = targetDailyAllowance,
            keywords = keywords,
            isTargeted = isTargeted
        )
    }

    fun computeBudgetHistory(
        budget: BudgetEntity,
        transactions: List<Transaction>,
        referenceTime: Long = System.currentTimeMillis(),
        monthsCount: Int = 12
    ): BudgetHistoryUiModel {
        val isSavings = budget.budgetType.equals("SAVINGS", ignoreCase = true)
        val isAllCategories = isAllCategoriesName(budget.categoryName)
        val keywords = parseMatchKeywords(budget.matchKeywords)
        val isTargeted = keywords.isNotEmpty()

        val allCategoryExpenses = transactions.filter { tx ->
            val matchesType = if (isSavings) {
                tx.type == TransactionType.INCOME || tx.category.contains("Saving", ignoreCase = true) || tx.category.contains("Investment", ignoreCase = true)
            } else {
                tx.type == TransactionType.EXPENSE
            }
            matchesType &&
                    !tx.isTransfer &&
                    (isAllCategories || tx.category.equals(budget.categoryName, ignoreCase = true)) &&
                    matchesTransactionText(tx.description, tx.rawDescription, keywords, tx.notes)
        }

        val totalAllTimeSpent = allCategoryExpenses.sumOf { it.amount }

        // Compute past monthly periods
        val pastPeriods = mutableListOf<BudgetPastPeriodUiModel>()
        val trendPoints = mutableListOf<BudgetTrendPoint>()

        val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        val fullMonthFormat = SimpleDateFormat("MMMM 1", Locale.getDefault())
        val rangeFormat = SimpleDateFormat("MMM d", Locale.getDefault())

        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceTime
        }

        val count = monthsCount.coerceAtLeast(1)
        for (i in (count - 1) downTo 0) {
            val monthCal = (cal.clone() as Calendar).apply {
                add(Calendar.MONTH, -i)
            }
            val ref = monthCal.timeInMillis
            val bounds = calculatePeriodBounds(
                period = "MONTHLY",
                startDayOfMonth = budget.startDayOfMonth,
                referenceTime = ref
            )

            val monthExpenses = allCategoryExpenses.filter {
                it.dateTimestamp in bounds.startMillis..bounds.endMillis
            }
            val spent = monthExpenses.sumOf { it.amount }
            val left = (budget.amount - spent).coerceAtLeast(0.0)
            val percent = if (budget.amount > 0) ((spent / budget.amount) * 100).toInt() else 0
            val ratio = if (budget.amount > 0) (spent / budget.amount).toFloat() else 0f
            val isOver = spent > budget.amount

            val title = if (i == 0) "Current Period" else fullMonthFormat.format(bounds.startMillis)
            val range = "${rangeFormat.format(bounds.startMillis)} - ${rangeFormat.format(bounds.endMillis)}"

            val periodModel = BudgetPastPeriodUiModel(
                periodTitle = title,
                dateRangeFormatted = range,
                amountSpent = spent,
                budgetLimit = budget.amount,
                amountLeft = left,
                percentSpent = percent,
                spentRatio = ratio,
                isOverBudget = isOver,
                referenceTimestamp = bounds.startMillis
            )
            pastPeriods.add(periodModel)

            trendPoints.add(
                BudgetTrendPoint(
                    monthLabel = monthFormat.format(bounds.startMillis),
                    amount = spent
                )
            )
        }

        // Reverse pastPeriods so most recent is at the top
        val sortedPastPeriods = pastPeriods.reversed()

        val avgSpent = if (trendPoints.isNotEmpty()) {
            trendPoints.map { it.amount }.average()
        } else 0.0

        val categoryIconKey = budget.iconName
            ?: CategoryIconCatalog.iconKeyForCategory(budget.categoryName)
        val categoryIcon = CategoryIconCatalog.iconFor(categoryIconKey)
        val categoryColorHex = budget.colorHex
            ?: CategoryIconCatalog.getCategory(budget.categoryName)?.colorHex
            ?: "#3F51B5"

        return BudgetHistoryUiModel(
            budget = budget,
            categoryAverageSpent = avgSpent,
            totalAllTimeSpent = totalAllTimeSpent,
            pastPeriods = sortedPastPeriods,
            trendPoints = trendPoints,
            categoryIcon = categoryIcon,
            categoryColorHex = categoryColorHex,
            keywords = keywords,
            isTargeted = isTargeted
        )
    }
}
