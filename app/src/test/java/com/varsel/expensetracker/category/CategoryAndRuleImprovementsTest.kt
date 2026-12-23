package com.varsel.expensetracker.category

import com.varsel.expensetracker.data.local.dao.CustomRuleDao
import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import com.varsel.expensetracker.data.repository.CustomRuleRepository
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.ui.category.CategoryTab
import com.varsel.expensetracker.util.SmartCategorizerEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryAndRuleImprovementsTest {

    @Test
    fun `category icon catalog has at least 60 unique non-blank options and distinct salary utilities icons`() {
        val icons = CategoryIconCatalog.availableIcons
        assertTrue("Expected at least 60 icons, got ${icons.size}", icons.size >= 60)

        val keys = icons.map { it.key.lowercase() }
        assertEquals("Duplicate icon keys found", keys.size, keys.toSet().size)
        assertTrue(icons.all { it.key.isNotBlank() && it.label.isNotBlank() })

        assertNotEquals(
            "Utilities (ic_lightning) should not duplicate Cash/Income (ic_paid)",
            CategoryIconCatalog.iconFor("ic_paid"),
            CategoryIconCatalog.iconFor("ic_lightning")
        )
        assertNotEquals(
            "Salary (ic_salary) should not duplicate Work/Freelance (ic_work)",
            CategoryIconCatalog.iconFor("ic_work"),
            CategoryIconCatalog.iconFor("ic_salary")
        )

        assertEquals("ic_wifi", CategoryIconCatalog.iconKeyForCategory("Home WiFi"))
        assertEquals("ic_pharmacy", CategoryIconCatalog.iconKeyForCategory("Pharmacy"))
        assertEquals("ic_pets", CategoryIconCatalog.iconKeyForCategory("Pet Care"))
        assertEquals("ic_savings", CategoryIconCatalog.iconKeyForCategory("Emergency Savings"))
        assertEquals("ic_insurance", CategoryIconCatalog.iconKeyForCategory("Health Insurance"))
        assertEquals("ic_lightning", CategoryIconCatalog.iconKeyForCategory("Electricity Bill"))
    }

    @Test
    fun `smart categorizer preserves custom displayDescription from CustomRuleEntity`() = runBlocking {
        val fakeDao = object : CustomRuleDao {
            private val rules = listOf(
                CustomRuleEntity(
                    id = 1L,
                    pattern = "SWIGGY",
                    displayDescription = "Swiggy Food Delivery",
                    categoryName = "Dining & Food"
                )
            )
            override fun getAllRules(): Flow<List<CustomRuleEntity>> = flowOf(rules)
            override suspend fun getAllRulesList(): List<CustomRuleEntity> = rules
            override suspend fun findRuleByPattern(pattern: String): CustomRuleEntity? =
                rules.firstOrNull { it.pattern == pattern }
            override suspend fun insertCustomRule(rule: CustomRuleEntity) = Unit
            override suspend fun insertCustomRules(rules: List<CustomRuleEntity>) = Unit
            override suspend fun updateRule(rule: CustomRuleEntity) = Unit
            override suspend fun deleteRule(rule: CustomRuleEntity) = Unit
        }

        val engine = SmartCategorizerEngine(fakeDao)
        val details = engine.getSmartDetails("UPI/12345/SWIGGY INSTAMART", TransactionType.EXPENSE)

        assertEquals("Swiggy Food Delivery", details.displayName)
        assertEquals("Dining & Food", details.category)
    }

    @Test
    fun `rule pattern normalization trims and uppercases consistently`() {
        assertEquals("SWIGGY", CustomRuleRepository.normalizePattern("  swiggy  "))
        assertEquals("HDFC EMI", CustomRuleRepository.normalizePattern("Hdfc Emi"))
    }

    @Test
    fun `retroactive rule matcher separates uncategorized-only updates and preserves non-rule fields`() {
        val rule = CustomRuleEntity(
            id = 10L,
            pattern = "SWIGGY",
            displayDescription = "Swiggy",
            categoryName = "Dining & Food"
        )
        val uncatTx = TransactionEntity(
            id = 1L,
            amount = 320.0,
            type = "EXPENSE",
            description = "UPI-SWIGGY-ORDER",
            category = "Uncategorized",
            dateTimestamp = 1700000000000L,
            role = "NORMAL",
            notes = "late dinner",
            transactionLinkId = "evt_1"
        )
        val alreadyCategorizedOther = TransactionEntity(
            id = 2L,
            amount = 150.0,
            type = "EXPENSE",
            description = "Lunch",
            rawDescription = "POS SWIGGY BUNDL",
            category = "Groceries",
            dateTimestamp = 1700000001000L,
            role = "NORMAL"
        )
        val alreadyUpToDate = TransactionEntity(
            id = 3L,
            amount = 200.0,
            type = "EXPENSE",
            description = "Swiggy",
            category = "Dining & Food",
            dateTimestamp = 1700000002000L,
            role = "NORMAL"
        )

        val plan = RuleApplicationMatcher.buildUpdatePlan(
            transactions = listOf(uncatTx, alreadyCategorizedOther, alreadyUpToDate),
            rules = listOf(rule)
        )

        assertEquals(2, plan.allUpdates.size)
        assertEquals(1, plan.uncategorizedOnlyUpdates.size)
        val updatedUncat = plan.uncategorizedOnlyUpdates.first()
        assertEquals(1L, updatedUncat.id)
        assertEquals("Swiggy", updatedUncat.description)
        assertEquals("Dining & Food", updatedUncat.category)
        assertEquals(320.0, updatedUncat.amount, 0.0)
        assertEquals("late dinner", updatedUncat.notes)
        assertEquals("evt_1", updatedUncat.transactionLinkId)
    }

    @Test
    fun `category tab route argument maps learning_rules and rules to RULES tab`() {
        assertEquals(CategoryTab.RULES, CategoryTab.fromRouteArg("rules"))
        assertEquals(CategoryTab.RULES, CategoryTab.fromRouteArg("learning_rules"))
        assertEquals(CategoryTab.INCOME, CategoryTab.fromRouteArg("income"))
        assertEquals(CategoryTab.EXPENSES, CategoryTab.fromRouteArg(null))
        assertEquals(CategoryTab.EXPENSES, CategoryTab.fromRouteArg("expenses"))
    }
}
