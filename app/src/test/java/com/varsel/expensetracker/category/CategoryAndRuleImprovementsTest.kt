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
import org.junit.Assert.assertFalse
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

        // Default safe mode: category-only, descriptions preserved
        val categoryOnlyPlan = RuleApplicationMatcher.buildUpdatePlan(
            transactions = listOf(uncatTx, alreadyCategorizedOther, alreadyUpToDate),
            rules = listOf(rule)
        )

        assertEquals(2, categoryOnlyPlan.allUpdates.size)
        assertEquals(1, categoryOnlyPlan.uncategorizedOnlyUpdates.size)
        val updatedUncatSafe = categoryOnlyPlan.uncategorizedOnlyUpdates.first()
        assertEquals(1L, updatedUncatSafe.id)
        assertEquals("UPI-SWIGGY-ORDER", updatedUncatSafe.description)
        assertEquals("Dining & Food", updatedUncatSafe.category)
        assertEquals(320.0, updatedUncatSafe.amount, 0.0)
        assertEquals("late dinner", updatedUncatSafe.notes)
        assertEquals("evt_1", updatedUncatSafe.transactionLinkId)

        // Opt-in rename mode: updates both category and description while preserving non-rule fields
        val renamePlan = RuleApplicationMatcher.buildUpdatePlan(
            transactions = listOf(uncatTx, alreadyCategorizedOther, alreadyUpToDate),
            rules = listOf(rule),
            updateDescriptions = true
        )

        assertEquals(2, renamePlan.allUpdates.size)
        assertEquals(1, renamePlan.uncategorizedOnlyUpdates.size)
        val updatedUncatRenamed = renamePlan.uncategorizedOnlyUpdates.first()
        assertEquals(1L, updatedUncatRenamed.id)
        assertEquals("Swiggy", updatedUncatRenamed.description)
        assertEquals("Dining & Food", updatedUncatRenamed.category)
        assertEquals(320.0, updatedUncatRenamed.amount, 0.0)
        assertEquals("late dinner", updatedUncatRenamed.notes)
        assertEquals("evt_1", updatedUncatRenamed.transactionLinkId)
    }

    @Test
    fun `similar transaction matcher avoids substring and partial-word false positives`() {
        // Exact reported regression scenario: "Chicken and Egg" must NOT match "Egg", "Eggs", or "Veggies"
        assertFalse(SimilarTransactionMatcher.matches("Chicken and Egg", "Egg"))
        assertFalse(SimilarTransactionMatcher.matches("Chicken and Egg", "Eggs"))
        assertFalse(SimilarTransactionMatcher.matches("Chicken and Egg", "Veggies"))
        assertFalse(SimilarTransactionMatcher.matches("Chicken and Egg", "Chicken Curry"))

        // Legitimate matches for "Chicken and Egg"
        assertTrue(SimilarTransactionMatcher.matches("Chicken and Egg", "Chicken and Egg"))
        assertTrue(SimilarTransactionMatcher.matches("Chicken and Egg", "  chicken and egg  "))
        assertTrue(SimilarTransactionMatcher.matches("Chicken and Egg", "Egg and Chicken"))
        assertTrue(SimilarTransactionMatcher.matches("Chicken and Egg", "UPI-CHICKEN-EGG-98765"))

        // Single-word source matches whole word only (not substring inside Veggies or plural Eggs)
        assertTrue(SimilarTransactionMatcher.matches("Egg", "Egg"))
        assertTrue(SimilarTransactionMatcher.matches("Egg", "Fresh Egg"))
        assertFalse(SimilarTransactionMatcher.matches("Egg", "Eggs"))
        assertFalse(SimilarTransactionMatcher.matches("Egg", "Veggies"))

        // Noise-only source falls back to exact / exact normalized match only
        assertTrue(SimilarTransactionMatcher.matches("UPI TRF", "UPI TRF"))
        assertFalse(SimilarTransactionMatcher.matches("UPI TRF", "UPI TRF AMAZON"))
    }

    @Test
    fun `rule application matcher enforces whole-word boundaries without substring fallback`() {
        val eggRule = CustomRuleEntity(
            id = 20L,
            pattern = "EGG",
            displayDescription = "Chicken and Egg",
            categoryName = "Groceries"
        )
        val eggTx = TransactionEntity(
            id = 1L, amount = 60.0, type = "EXPENSE", description = "Egg",
            category = "Food", dateTimestamp = 1700000000000L, role = "NORMAL"
        )
        val eggsTx = TransactionEntity(
            id = 2L, amount = 90.0, type = "EXPENSE", description = "Eggs",
            category = "Food", dateTimestamp = 1700000001000L, role = "NORMAL"
        )
        val veggiesTx = TransactionEntity(
            id = 3L, amount = 120.0, type = "EXPENSE", description = "Veggies",
            category = "Groceries", dateTimestamp = 1700000002000L, role = "NORMAL"
        )
        val underscoreSwiggyTx = TransactionEntity(
            id = 4L, amount = 250.0, type = "EXPENSE", description = "UPI_SWIGGY_12345",
            category = "Uncategorized", dateTimestamp = 1700000003000L, role = "NORMAL"
        )
        val swiggyRule = CustomRuleEntity(
            id = 21L, pattern = "SWIGGY", displayDescription = "Swiggy", categoryName = "Dining & Food"
        )

        assertTrue(RuleApplicationMatcher.matches(eggTx, eggRule))
        assertFalse(RuleApplicationMatcher.matches(eggsTx, eggRule))
        assertFalse(RuleApplicationMatcher.matches(veggiesTx, eggRule))
        assertTrue(RuleApplicationMatcher.matches(underscoreSwiggyTx, swiggyRule))

        val plan = RuleApplicationMatcher.buildUpdatePlan(
            transactions = listOf(eggTx, eggsTx, veggiesTx),
            rules = listOf(eggRule),
            updateDescriptions = false
        )
        assertEquals(listOf(1L), plan.allUpdates.map { it.id })
        assertEquals("Egg", plan.allUpdates.first().description)
        assertEquals("Groceries", plan.allUpdates.first().category)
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
