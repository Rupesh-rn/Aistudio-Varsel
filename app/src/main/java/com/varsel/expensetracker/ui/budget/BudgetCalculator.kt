package com.varsel.expensetracker.ui.budget

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import com.varsel.expensetracker.category.CategoryIconCatalog
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionRole
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.ui.budget.model.BudgetAdjustmentPlan
import com.varsel.expensetracker.ui.budget.model.BudgetGroupUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetHistoryUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetMatchPreview
import com.varsel.expensetracker.ui.budget.model.BudgetPastPeriodUiModel
import com.varsel.expensetracker.ui.budget.model.BudgetTrendPoint
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import com.varsel.expensetracker.ui.budget.model.DailySpendingPoint
import com.varsel.expensetracker.ui.budget.model.GoalContributionUiModel
import com.varsel.expensetracker.ui.budget.model.GoalTransactionAllocationSummary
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

    fun isGoal(budget: BudgetEntity): Boolean {
        return budget.budgetType.equals("SAVINGS", ignoreCase = true)
    }

    fun isCumulativeGoal(budget: BudgetEntity): Boolean {
        return isGoal(budget) && !budget.goalTrackingMode.equals("REPEATING", ignoreCase = true)
    }

    fun isGoalEligibleTransaction(tx: Transaction): Boolean {
        return tx.type == TransactionType.INCOME ||
            tx.type == TransactionType.CREDIT ||
            tx.role == TransactionRole.TRANSFER_IN ||
            tx.role == TransactionRole.TRANSFER_OUT
    }

    fun findPairedTransferLeg(
        transaction: Transaction,
        allTransactions: List<Transaction>
    ): Transaction? {
        val linkId = transaction.transferLinkId?.takeIf { it.isNotBlank() } ?: return null
        return allTransactions.firstOrNull { other ->
            other.id != transaction.id && other.transferLinkId == linkId
        }
    }

    fun computeGoalAllocationSummary(
        transaction: Transaction,
        allTransactions: List<Transaction>,
        allAllocations: List<GoalAllocationEntity>
    ): GoalTransactionAllocationSummary {
        val totalAmount = kotlin.math.abs(transaction.amount)
        val allocatedHere = allAllocations
            .filter { it.transactionId == transaction.id }
            .sumOf { it.allocatedAmount }
        val pairedLeg = findPairedTransferLeg(transaction, allTransactions)
        val allocatedOnPaired = if (pairedLeg != null) {
            allAllocations
                .filter { it.transactionId == pairedLeg.id }
                .sumOf { it.allocatedAmount }
        } else {
            0.0
        }
        val remaining = (totalAmount - allocatedHere - allocatedOnPaired).coerceAtLeast(0.0)
        return GoalTransactionAllocationSummary(
            totalTransactionAmount = totalAmount,
            allocatedOnThisTransaction = allocatedHere,
            allocatedOnPairedTransferLeg = allocatedOnPaired,
            pairedTransferTransaction = pairedLeg,
            remainingAvailable = remaining
        )
    }

    fun validateGoalAllocationAmount(
        transaction: Transaction,
        goalId: Long,
        requestedAmount: Double,
        allTransactions: List<Transaction>,
        allAllocations: List<GoalAllocationEntity>
    ): String? {
        if (!isGoalEligibleTransaction(transaction)) {
            return "Only Income, Transfer Out, or Transfer In transactions can fund Goals."
        }
        if (requestedAmount <= 0.0 || requestedAmount.isNaN()) {
            return "Enter an allocation amount greater than zero."
        }
        val summary = computeGoalAllocationSummary(transaction, allTransactions, allAllocations)
        val existingForThisGoal = allAllocations
            .firstOrNull { it.transactionId == transaction.id && it.goalId == goalId }
            ?.allocatedAmount ?: 0.0
        val maxAllowedForThisGoal = summary.remainingAvailable + existingForThisGoal
        if (requestedAmount > maxAllowedForThisGoal + 0.01) {
            return if (summary.hasPairedTransferAllocations) {
                "Exceeds remaining ${formatCurrency(maxAllowedForThisGoal)} (paired transfer leg already allocates ${formatCurrency(summary.allocatedOnPairedTransferLeg)})."
            } else {
                "Cannot exceed remaining unallocated amount (${formatCurrency(maxAllowedForThisGoal)})."
            }
        }
        return null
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
        val expenseOnly = budgets.filter { !it.isGoal }
        val topLevel = groupBudgets(expenseOnly).map { it.parent }
        val totalLimit = topLevel.sumOf { it.budget.amount }
        val totalSpent = topLevel.sumOf { it.amountSpent }
        val totalLeft = (totalLimit - totalSpent).coerceAtLeast(0.0)
        return Triple(totalLimit, totalSpent, totalLeft)
    }

    fun computeGoalTotals(goals: List<BudgetUiModel>): Triple<Double, Double, Double> {
        val goalOnly = goals.filter { it.isGoal }
        val totalTarget = goalOnly.sumOf { it.budget.amount }
        val totalAllocated = goalOnly.sumOf { it.amountSpent }
        val totalRemaining = (totalTarget - totalAllocated).coerceAtLeast(0.0)
        return Triple(totalTarget, totalAllocated, totalRemaining)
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
        referenceTime: Long = System.currentTimeMillis(),
        goalAllocations: List<GoalAllocationEntity> = emptyList()
    ): BudgetUiModel {
        val bounds = calculatePeriodBounds(
            period = budget.period,
            startDayOfMonth = budget.startDayOfMonth,
            referenceTime = referenceTime
        )

        val isGoal = isGoal(budget)
        val isCumulative = isCumulativeGoal(budget)
        val isAllCategories = isAllCategoriesName(budget.categoryName)
        val keywords = parseMatchKeywords(budget.matchKeywords)
        val isTargeted = !isGoal && keywords.isNotEmpty()

        val txById = if (isGoal) transactions.associateBy { it.id } else emptyMap()
        val goalContributions: List<GoalContributionUiModel>
        val contributingTransactions: List<Transaction>
        val amountSpent: Double

        if (isGoal) {
            goalContributions = goalAllocations
                .filter { it.goalId == budget.id }
                .mapNotNull { alloc ->
                    val tx = txById[alloc.transactionId] ?: return@mapNotNull null
                    if (!isGoalEligibleTransaction(tx)) return@mapNotNull null
                    if (!isCumulative && tx.dateTimestamp !in bounds.startMillis..bounds.endMillis) {
                        return@mapNotNull null
                    }
                    GoalContributionUiModel(
                        allocationId = alloc.id,
                        goalId = alloc.goalId,
                        transaction = tx,
                        allocatedAmount = alloc.allocatedAmount,
                        createdAt = alloc.createdAt
                    )
                }
                .sortedByDescending { it.transaction.dateTimestamp }

            contributingTransactions = goalContributions.map { it.transaction }
            amountSpent = goalContributions.sumOf { it.allocatedAmount }
        } else {
            goalContributions = emptyList()
            contributingTransactions = transactions.filter { tx ->
                tx.type == TransactionType.EXPENSE &&
                    !tx.isTransfer &&
                    tx.dateTimestamp in bounds.startMillis..bounds.endMillis &&
                    (isAllCategories || tx.category.equals(budget.categoryName, ignoreCase = true)) &&
                    matchesTransactionText(tx.description, tx.rawDescription, keywords, tx.notes)
            }.sortedByDescending { it.dateTimestamp }
            amountSpent = contributingTransactions.sumOf { it.amount }
        }

        val amountLeft = (budget.amount - amountSpent).coerceAtLeast(0.0)
        val isOverBudget = if (isGoal) false else (amountSpent > budget.amount)
        val overBudgetAmount = if (isOverBudget) amountSpent - budget.amount else 0.0

        val percentSpent = if (budget.amount > 0) {
            ((amountSpent / budget.amount) * 100).toInt()
        } else 0

        val spentRatio = if (budget.amount > 0) {
            (amountSpent / budget.amount).toFloat()
        } else 0f

        val targetDateMillis = budget.targetDateMillis
        val targetDateFormatted = if (isGoal && isCumulative && targetDateMillis != null) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(targetDateMillis)
        } else null

        val daysUntilTarget = if (isGoal && isCumulative && targetDateMillis != null) {
            val diffMillis = targetDateMillis - referenceTime
            ceil(diffMillis.toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt().coerceAtLeast(0)
        } else null

        val todayRatio = if (isGoal && isCumulative) {
            if (targetDateMillis != null && targetDateMillis > budget.createdAt) {
                val totalSpan = (targetDateMillis - budget.createdAt).toFloat().coerceAtLeast(1f)
                ((referenceTime - budget.createdAt).toFloat() / totalSpan).coerceIn(0f, 1f)
            } else 0f
        } else if (bounds.totalDays > 0) {
            (bounds.daysPassed.toFloat() / bounds.totalDays.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val effectiveDaysRemaining = if (isGoal && isCumulative) {
            daysUntilTarget ?: 0
        } else {
            bounds.daysRemaining
        }

        val dailyAllowance = if (effectiveDaysRemaining > 0) {
            amountLeft / effectiveDaysRemaining
        } else 0.0

        val targetDailyAllowance = if (bounds.totalDays > 0) {
            budget.amount / bounds.totalDays
        } else 0.0

        val dailyAllowanceText = if (isGoal) {
            when {
                amountSpent >= budget.amount -> "Goal reached! 🎉"
                isCumulative && targetDateMillis == null -> {
                    if (amountSpent <= 0.0) "Allocate Income or Transfers to start"
                    else "${formatCurrency(amountLeft, round = true)} left to reach target"
                }
                isCumulative && daysUntilTarget != null && daysUntilTarget == 0 -> "Target date is today"
                isCumulative && daysUntilTarget != null -> {
                    if (daysUntilTarget >= 60) {
                        val monthsLeft = (daysUntilTarget / 30.0).coerceAtLeast(1.0)
                        "Save ${formatCurrency(amountLeft / monthsLeft, round = true)}/mo by $targetDateFormatted"
                    } else {
                        "Save ${formatCurrency(dailyAllowance, round = true)}/day for $daysUntilTarget more days"
                    }
                }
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

        // Daily spending / allocation points for trend
        val dailyMap = mutableMapOf<Int, Double>()
        val cal = Calendar.getInstance()
        if (isGoal) {
            goalContributions.forEach { contrib ->
                cal.timeInMillis = contrib.transaction.dateTimestamp
                val day = cal.get(Calendar.DAY_OF_MONTH)
                dailyMap[day] = (dailyMap[day] ?: 0.0) + contrib.allocatedAmount
            }
        } else {
            contributingTransactions.forEach { tx ->
                cal.timeInMillis = tx.dateTimestamp
                val day = cal.get(Calendar.DAY_OF_MONTH)
                dailyMap[day] = (dailyMap[day] ?: 0.0) + tx.amount
            }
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

        val displayPeriodLabel = if (isGoal && isCumulative) {
            if (targetDateFormatted != null) "Cumulative • Due $targetDateFormatted" else "Cumulative Goal"
        } else {
            "${bounds.startFormatted} - ${bounds.endFormatted}"
        }

        return BudgetUiModel(
            budget = budget,
            amountSpent = amountSpent,
            amountLeft = amountLeft,
            percentSpent = percentSpent,
            spentRatio = spentRatio,
            periodLabel = displayPeriodLabel,
            periodStartFormatted = bounds.startFormatted,
            periodEndFormatted = if (isGoal && isCumulative) (targetDateFormatted ?: "Ongoing") else bounds.endFormatted,
            periodStartFull = bounds.startFull,
            periodEndFull = if (isGoal && isCumulative) (targetDateFormatted ?: "No deadline") else bounds.endFull,
            todayRatio = todayRatio,
            daysRemaining = effectiveDaysRemaining,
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
            isTargeted = isTargeted,
            isGoal = isGoal,
            isCumulativeGoal = isCumulative,
            targetDateFormatted = targetDateFormatted,
            goalContributions = goalContributions
        )
    }

    fun computeBudgetHistory(
        budget: BudgetEntity,
        transactions: List<Transaction>,
        referenceTime: Long = System.currentTimeMillis(),
        monthsCount: Int = 12,
        goalAllocations: List<GoalAllocationEntity> = emptyList()
    ): BudgetHistoryUiModel {
        val isGoal = isGoal(budget)
        val isAllCategories = isAllCategoriesName(budget.categoryName)
        val keywords = parseMatchKeywords(budget.matchKeywords)
        val isTargeted = !isGoal && keywords.isNotEmpty()

        val txById = if (isGoal) transactions.associateBy { it.id } else emptyMap()
        val timedAmounts: List<Pair<Long, Double>> = if (isGoal) {
            goalAllocations
                .filter { it.goalId == budget.id }
                .mapNotNull { alloc ->
                    val tx = txById[alloc.transactionId] ?: return@mapNotNull null
                    if (!isGoalEligibleTransaction(tx)) return@mapNotNull null
                    tx.dateTimestamp to alloc.allocatedAmount
                }
        } else {
            transactions.filter { tx ->
                tx.type == TransactionType.EXPENSE &&
                    !tx.isTransfer &&
                    (isAllCategories || tx.category.equals(budget.categoryName, ignoreCase = true)) &&
                    matchesTransactionText(tx.description, tx.rawDescription, keywords, tx.notes)
            }.map { it.dateTimestamp to it.amount }
        }

        val totalAllTimeSpent = timedAmounts.sumOf { it.second }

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

            val spent = timedAmounts
                .filter { it.first in bounds.startMillis..bounds.endMillis }
                .sumOf { it.second }
            val left = (budget.amount - spent).coerceAtLeast(0.0)
            val percent = if (budget.amount > 0) ((spent / budget.amount) * 100).toInt() else 0
            val ratio = if (budget.amount > 0) (spent / budget.amount).toFloat() else 0f
            val isOver = if (isGoal) false else spent > budget.amount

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
            isTargeted = isTargeted,
            isGoal = isGoal
        )
    }
}
