package com.varsel.expensetracker.ui

import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.ui.budget.BudgetCalculator
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class BudgetCalculatorTest {

    @Test
    fun testCalculateMonthlyBounds() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 4, 12, 0, 0)
        }
        val bounds = BudgetCalculator.calculatePeriodBounds("MONTHLY", 1, cal.timeInMillis)

        assertEquals(30, bounds.totalDays)
        assertEquals(4, bounds.daysPassed)
        assertEquals(26, bounds.daysRemaining)
    }

    @Test
    fun testComputeBudgetUiModel_WithinBudget() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 4, 12, 0, 0)
        }
        val refTime = cal.timeInMillis

        val budget = BudgetEntity(
            id = 1L,
            name = "Food",
            categoryName = "Dining & Food",
            amount = 3000.0,
            period = "MONTHLY",
            startDayOfMonth = 1
        )

        // Add 1 transaction for 427.0 on Sep 2
        val txCal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 2, 10, 0, 0)
        }
        val transactions = listOf(
            Transaction(
                id = 101L,
                amount = 427.0,
                type = TransactionType.EXPENSE,
                category = "Dining & Food",
                dateTimestamp = txCal.timeInMillis,
                description = "Restaurant dinner"
            ),
            Transaction(
                id = 102L,
                amount = 1500.0,
                type = TransactionType.EXPENSE,
                category = "Groceries", // Different category
                dateTimestamp = txCal.timeInMillis,
                description = "Supermarket"
            )
        )

        val uiModel = BudgetCalculator.computeBudgetUiModel(budget, transactions, refTime)

        assertEquals(427.0, uiModel.amountSpent, 0.01)
        assertEquals(2573.0, uiModel.amountLeft, 0.01)
        assertEquals(14, uiModel.percentSpent)
        assertFalse(uiModel.isOverBudget)
        assertEquals(26, uiModel.daysRemaining)
        assertTrue(uiModel.dailyAllowanceText.contains("26 more days"))
        assertTrue(uiModel.dailyAllowanceText.contains("₹99") || uiModel.dailyAllowanceText.contains("₹98"))
    }

    @Test
    fun testComputeBudgetUiModel_OverBudget() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 4, 12, 0, 0)
        }
        val refTime = cal.timeInMillis

        val budget = BudgetEntity(
            id = 2L,
            name = "Entertainment",
            categoryName = "Entertainment",
            amount = 130.0,
            period = "MONTHLY",
            startDayOfMonth = 1
        )

        val txCal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 3, 14, 0, 0)
        }
        val transactions = listOf(
            Transaction(
                id = 201L,
                amount = 180.0,
                type = TransactionType.EXPENSE,
                category = "Entertainment",
                dateTimestamp = txCal.timeInMillis,
                description = "Cinema Tickets"
            )
        )

        val uiModel = BudgetCalculator.computeBudgetUiModel(budget, transactions, refTime)

        assertTrue(uiModel.isOverBudget)
        assertEquals(50.0, uiModel.overBudgetAmount, 0.01)
        assertEquals(0.0, uiModel.amountLeft, 0.01)
        assertTrue(uiModel.dailyAllowanceText.contains("Over budget by ₹50"))
    }

    @Test
    fun testComputeBudgetHistory() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 4, 12, 0, 0)
        }
        val refTime = cal.timeInMillis

        val budget = BudgetEntity(
            id = 1L,
            name = "Food",
            categoryName = "Dining & Food",
            amount = 3000.0,
            period = "MONTHLY",
            startDayOfMonth = 1
        )

        val history = BudgetCalculator.computeBudgetHistory(budget, emptyList(), refTime)

        assertEquals(12, history.trendPoints.size)
        assertEquals(12, history.pastPeriods.size)
        assertEquals("Current Period", history.pastPeriods.first().periodTitle)

        val historyCustom = BudgetCalculator.computeBudgetHistory(budget, emptyList(), refTime, monthsCount = 5)
        assertEquals(5, historyCustom.trendPoints.size)
        assertEquals(5, historyCustom.pastPeriods.size)
    }

    @Test
    fun testParseAndNormalizeMatchKeywords() {
        assertEquals(listOf("tea", "chai", "irani"), BudgetCalculator.parseMatchKeywords("Tea, chai\nIRANI, tea , "))
        assertEquals("tea, chai, irani", BudgetCalculator.normalizeMatchKeywords("Tea, chai\nIRANI, tea , "))
        assertNull(BudgetCalculator.normalizeMatchKeywords("  , \n  "))
        assertTrue(BudgetCalculator.parseMatchKeywords(null).isEmpty())
    }

    @Test
    fun testTargetedBudget_WordBoundaryAndRawDescriptionMatching() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 10, 12, 0, 0)
        }
        val refTime = cal.timeInMillis

        val txTime = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 5, 9, 0, 0)
        }.timeInMillis

        val parentFood = BudgetEntity(
            id = 1L,
            name = "Dining & Food",
            categoryName = "Dining & Food",
            amount = 3000.0,
            period = "MONTHLY",
            startDayOfMonth = 1
        )
        val teaTarget = BudgetEntity(
            id = 2L,
            name = "Tea",
            categoryName = "Dining & Food",
            amount = 500.0,
            period = "MONTHLY",
            startDayOfMonth = 1,
            matchKeywords = "tea, chai, chaipoint"
        )

        val transactions = listOf(
            Transaction(id = 1, amount = 40.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Irani Tea Stall"),
            Transaction(id = 2, amount = 60.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Vendor 101", rawDescription = "UPI/CHAIPOINT*BLR/123"),
            Transaction(id = 3, amount = 250.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Steak House"), // must NOT match 'tea'
            Transaction(id = 4, amount = 150.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Steam Momos"), // must NOT match 'tea'
            Transaction(id = 5, amount = 80.0, type = TransactionType.EXPENSE, category = "Groceries", dateTimestamp = txTime, description = "Tata Tea Gold") // wrong category
        )

        val parentModel = BudgetCalculator.computeBudgetUiModel(parentFood, transactions, refTime)
        val teaModel = BudgetCalculator.computeBudgetUiModel(teaTarget, transactions, refTime)

        // Tea matches id 1 (40) + id 2 (60 via rawDescription) = 100
        assertTrue(teaModel.isTargeted)
        assertEquals(listOf("tea", "chai", "chaipoint"), teaModel.keywords)
        assertEquals(100.0, teaModel.amountSpent, 0.01)
        assertEquals(2, teaModel.transactions.size)

        // Parent Food still counts ALL Dining & Food expenses including Tea (40 + 60 + 250 + 150 = 500)
        assertFalse(parentModel.isTargeted)
        assertEquals(500.0, parentModel.amountSpent, 0.01)
        assertEquals(4, parentModel.transactions.size)

        // Live preview matches same 2 transactions
        val preview = BudgetCalculator.computeMatchPreview(
            categoryName = "Dining & Food",
            keywordsCsv = "tea, chai, chaipoint",
            period = "MONTHLY",
            startDayOfMonth = 1,
            transactions = transactions,
            referenceTime = refTime
        )
        assertEquals(2, preview.matchCount)
        assertEquals(100.0, preview.totalAmount, 0.01)

        // History respects keyword filter
        val teaHistory = BudgetCalculator.computeBudgetHistory(teaTarget, transactions, refTime, monthsCount = 3)
        assertTrue(teaHistory.isTargeted)
        assertEquals(100.0, teaHistory.totalAllTimeSpent, 0.01)
        assertEquals(100.0, teaHistory.pastPeriods.first().amountSpent, 0.01)
    }

    @Test
    fun testGroupBudgetsAndTopLevelTotals_AvoidsDoubleCountingAndHandlesOrphans() {
        val refTime = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 10, 12, 0, 0)
        }.timeInMillis
        val txTime = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 5, 9, 0, 0)
        }.timeInMillis

        val food = BudgetEntity(id = 1L, name = "Food", categoryName = "Dining & Food", amount = 3000.0)
        val tea = BudgetEntity(id = 2L, name = "Tea", categoryName = "Dining & Food", amount = 500.0, matchKeywords = "tea")
        val parking = BudgetEntity(id = 3L, name = "Parking", categoryName = "Fuel & Transport", amount = 400.0, matchKeywords = "parking")

        val txs = listOf(
            Transaction(id = 1, amount = 100.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Tea"),
            Transaction(id = 2, amount = 400.0, type = TransactionType.EXPENSE, category = "Dining & Food", dateTimestamp = txTime, description = "Lunch"),
            Transaction(id = 3, amount = 50.0, type = TransactionType.EXPENSE, category = "Fuel & Transport", dateTimestamp = txTime, description = "Mall Parking")
        )

        val models = listOf(food, tea, parking).map {
            BudgetCalculator.computeBudgetUiModel(it, txs, refTime)
        }

        val groups = BudgetCalculator.groupBudgets(models)
        assertEquals(2, groups.size) // Food (with nested Tea) + orphaned Parking
        assertEquals(1L, groups[0].parent.budget.id)
        assertEquals(listOf(2L), groups[0].nestedTargets.map { it.budget.id })
        assertEquals(3L, groups[1].parent.budget.id)
        assertTrue(groups[1].nestedTargets.isEmpty())

        // Totals include Food (3000 limit, 500 spent) + orphaned Parking (400 limit, 50 spent), NOT nested Tea
        val (totalLimit, totalSpent, totalLeft) = BudgetCalculator.computeTopLevelTotals(models)
        assertEquals(3400.0, totalLimit, 0.01)
        assertEquals(550.0, totalSpent, 0.01)
        assertEquals(2850.0, totalLeft, 0.01)
    }

    @Test
    fun testComputeBudgetLimitAdjustment_ParentBelowChild_RaisesParent() {
        val existingMovie = BudgetEntity(
            id = 10L,
            name = "Movie",
            categoryName = "Entertainment",
            amount = 60.0,
            period = "MONTHLY",
            budgetType = "EXPENSE",
            matchKeywords = "movie"
        )

        val plan = BudgetCalculator.computeBudgetLimitAdjustment(
            name = "Entertainment",
            categoryName = "Entertainment",
            amount = 50.0,
            period = "MONTHLY",
            budgetType = "EXPENSE",
            matchKeywords = null,
            existingBudgets = listOf(existingMovie)
        )

        assertEquals(60.0, plan.effectiveAmount, 0.01)
        assertNull(plan.parentToRaise)
        assertNotNull(plan.warningMessage)
        assertNotNull(plan.confirmationMessage)
        assertTrue(plan.warningMessage!!.contains("Movie"))
    }

    @Test
    fun testComputeBudgetLimitAdjustment_ChildAboveParent_RaisesParent() {
        val existingParent = BudgetEntity(
            id = 1L,
            name = "Entertainment",
            categoryName = "Entertainment",
            amount = 50.0,
            period = "MONTHLY",
            budgetType = "EXPENSE",
            matchKeywords = null
        )

        val plan = BudgetCalculator.computeBudgetLimitAdjustment(
            name = "Movie",
            categoryName = "Entertainment",
            amount = 80.0,
            period = "MONTHLY",
            budgetType = "EXPENSE",
            matchKeywords = "movie",
            existingBudgets = listOf(existingParent)
        )

        assertEquals(80.0, plan.effectiveAmount, 0.01)
        assertEquals(1L, plan.parentToRaise?.id)
        assertEquals(80.0, plan.raisedParentAmount!!, 0.01)
        assertNotNull(plan.warningMessage)
        assertNotNull(plan.confirmationMessage)
        assertTrue(plan.warningMessage!!.contains("Entertainment"))
    }

    @Test
    fun testComputeBudgetLimitAdjustment_CrossPeriodWeeklyChildInMonthlyParent() {
        val weeklyTarget = BudgetEntity(
            id = 11L,
            name = "Coffee",
            categoryName = "Dining & Food",
            amount = 300.0,
            period = "WEEKLY", // 300 * 52 / 12 = 1300/mo
            budgetType = "EXPENSE",
            matchKeywords = "coffee"
        )

        val plan = BudgetCalculator.computeBudgetLimitAdjustment(
            name = "Dining & Food",
            categoryName = "Dining & Food",
            amount = 1000.0,
            period = "MONTHLY",
            budgetType = "EXPENSE",
            matchKeywords = null,
            existingBudgets = listOf(weeklyTarget)
        )

        assertEquals(1300.0, plan.effectiveAmount, 0.01)
        assertNotNull(plan.warningMessage)
    }

    @Test
    fun testNotesMatching_IsStrictlyCategoryScoped() {
        val refTime = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 10, 12, 0, 0)
        }.timeInMillis
        val txTime = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 5, 18, 0, 0)
        }.timeInMillis

        val entertainment = BudgetEntity(id = 1L, name = "Entertainment", categoryName = "Entertainment", amount = 1000.0)
        val movieTarget = BudgetEntity(id = 2L, name = "Movie", categoryName = "Entertainment", amount = 500.0, matchKeywords = "movie")
        val teaTarget = BudgetEntity(id = 3L, name = "Tea", categoryName = "Dining & Food", amount = 300.0, matchKeywords = "tea")

        // Transaction in Entertainment whose notes mention BOTH "movie" and "tea"
        val movieNightTx = Transaction(
            id = 50L,
            amount = 400.0,
            type = TransactionType.EXPENSE,
            category = "Entertainment",
            dateTimestamp = txTime,
            description = "PVR Cinemas",
            notes = "movie and tea with friends"
        )

        val entModel = BudgetCalculator.computeBudgetUiModel(entertainment, listOf(movieNightTx), refTime)
        val movieModel = BudgetCalculator.computeBudgetUiModel(movieTarget, listOf(movieNightTx), refTime)
        val teaModel = BudgetCalculator.computeBudgetUiModel(teaTarget, listOf(movieNightTx), refTime)

        assertEquals(400.0, entModel.amountSpent, 0.01)
        assertEquals(400.0, movieModel.amountSpent, 0.01) // matched via notes inside Entertainment
        assertEquals(0.0, teaModel.amountSpent, 0.01) // MUST NOT match Tea (Dining & Food)
    }
}
