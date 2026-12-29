package com.varsel.expensetracker.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppDatabaseMigrationTest {

    private lateinit var context: Context
    private val testDbNames = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        testDbNames.forEach { dbName ->
            context.deleteDatabase(dbName)
        }
    }

    private fun createVersionedDatabase(
        dbName: String,
        startVersion: Int,
        onCreateSql: (SupportSQLiteDatabase) -> Unit
    ) {
        testDbNames.add(dbName)
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(startVersion) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    onCreateSql(db)
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
            helper.writableDatabase.close()
        }
    }

    @Test
    fun `exported Room schema exists and matches current DATABASE_VERSION`() {
        val schemaRelative = "schemas/com.varsel.expensetracker.data.local.AppDatabase/${AppDatabase.DATABASE_VERSION}.json"
        val schemaFile = listOf(
            File(schemaRelative),
            File("app/$schemaRelative")
        ).firstOrNull { it.exists() }

        assertNotNull("Expected exported Room schema file at $schemaRelative", schemaFile)

        val root = JSONObject(schemaFile!!.readText())
        val dbObj = root.getJSONObject("database")
        assertEquals(AppDatabase.DATABASE_VERSION, dbObj.getInt("version"))

        val entities = dbObj.getJSONArray("entities")
        val tableNames = (0 until entities.length()).map { idx ->
            entities.getJSONObject(idx).getString("tableName")
        }.toSet()

        assertTrue(tableNames.contains("transactions"))
        assertTrue(tableNames.contains("categories"))
        assertTrue(tableNames.contains("custom_rules"))
        assertTrue(tableNames.contains("statement_snapshots"))
        assertTrue(tableNames.contains("transaction_link_groups"))
        assertTrue(tableNames.contains("financial_event_allocations"))
        assertTrue(tableNames.contains("loan_accounts"))
        assertTrue(tableNames.contains("loan_payments"))
        assertTrue(tableNames.contains("budgets"))
        assertTrue(tableNames.contains("goal_allocations"))
        assertTrue(tableNames.contains("recurring_items"))
    }

    @Test
    fun `migrate full chain from v1 to latest preserves existing transactions and categories`() = runBlocking {
        val dbName = "migration_v1_to_latest.db"
        createVersionedDatabase(dbName, startVersion = 1) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    amount REAL NOT NULL,
                    type TEXT NOT NULL,
                    description TEXT NOT NULL,
                    category TEXT NOT NULL,
                    dateTimestamp INTEGER NOT NULL,
                    referenceNumber TEXT,
                    transactionFingerprint TEXT
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    colorHex TEXT NOT NULL,
                    iconName TEXT NOT NULL,
                    budgetLimit REAL NOT NULL,
                    keywords TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO transactions (id, amount, type, description, category, dateTimestamp, referenceNumber, transactionFingerprint)
                VALUES (101, 2450.75, 'EXPENSE', 'Groceries Market', 'Groceries', 1700000000000, 'REF101', 'fp_101')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO categories (id, name, colorHex, iconName, budgetLimit, keywords)
                VALUES (1, 'Groceries', '#4CAF50', 'ic_cart', 8000.0, 'MARKET,GROCERY')
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val txs = migratedDb.transactionDao().getAllTransactionsList()
            assertEquals(1, txs.size)
            assertEquals(101L, txs[0].id)
            assertEquals(2450.75, txs[0].amount, 0.001)
            assertEquals("Groceries Market", txs[0].description)
            assertEquals("NORMAL", txs[0].role)

            val categories = migratedDb.categoryDao().getAllCategoriesSnapshot()
            assertTrue(categories.any { it.name == "Groceries" && it.budgetLimit == 8000.0 })
            assertTrue(categories.any { it.name == "Salary" && it.type == "INCOME" })
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v15 through v21 handles budgetType guard and retains loans and events`() = runBlocking {
        val dbName = "migration_v15_to_latest.db"
        createVersionedDatabase(dbName, startVersion = 15) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    amount REAL NOT NULL,
                    type TEXT NOT NULL,
                    description TEXT NOT NULL,
                    category TEXT NOT NULL,
                    dateTimestamp INTEGER NOT NULL,
                    referenceNumber TEXT,
                    transactionFingerprint TEXT,
                    accountId TEXT,
                    accountLast4 TEXT,
                    role TEXT NOT NULL DEFAULT 'NORMAL',
                    transactionLinkId TEXT,
                    transferLinkId TEXT,
                    bankName TEXT,
                    rawDescription TEXT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_amount ON transactions(amount)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transferLinkId ON transactions(transferLinkId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_dateTimestamp ON transactions(dateTimestamp)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_referenceNumber ON transactions(referenceNumber)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    colorHex TEXT NOT NULL,
                    iconName TEXT NOT NULL,
                    budgetLimit REAL NOT NULL,
                    keywords TEXT NOT NULL,
                    type TEXT NOT NULL DEFAULT 'EXPENSE'
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS custom_rules (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    pattern TEXT NOT NULL,
                    displayDescription TEXT NOT NULL,
                    categoryName TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_custom_rules_pattern ON custom_rules(pattern)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS statement_snapshots (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    openingBalance REAL,
                    endingBalance REAL,
                    totalDebits REAL,
                    totalCredits REAL,
                    importedAt INTEGER NOT NULL,
                    statementStartDate INTEGER,
                    statementEndDate INTEGER,
                    accountId TEXT,
                    accountLast4 TEXT,
                    bankName TEXT,
                    ifscCode TEXT
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS transaction_link_groups (
                    transactionLinkId TEXT NOT NULL,
                    groupName TEXT NOT NULL,
                    category TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    PRIMARY KEY(transactionLinkId)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS financial_event_allocations (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    transactionId INTEGER NOT NULL,
                    transactionLinkId TEXT NOT NULL,
                    allocatedAmount REAL NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_event_allocations_transactionId ON financial_event_allocations(transactionId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_event_allocations_transactionLinkId ON financial_event_allocations(transactionLinkId)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_financial_event_allocations_transactionId_transactionLinkId ON financial_event_allocations(transactionId, transactionLinkId)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS loan_accounts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    loanType TEXT NOT NULL,
                    principal REAL NOT NULL,
                    annualInterestRate REAL NOT NULL,
                    emiAmount REAL NOT NULL,
                    totalTenureMonths INTEGER NOT NULL,
                    startDateTimestamp INTEGER NOT NULL,
                    collateralOrNotes TEXT,
                    status TEXT NOT NULL DEFAULT 'ACTIVE',
                    linkedBankAccountId TEXT,
                    bankAccountLast4 TEXT,
                    lenderName TEXT,
                    loanAccountNumber TEXT,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS loan_payments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    loanId INTEGER NOT NULL,
                    paymentDateTimestamp INTEGER NOT NULL,
                    amount REAL NOT NULL,
                    principalComponent REAL NOT NULL,
                    interestComponent REAL NOT NULL,
                    paymentType TEXT NOT NULL DEFAULT 'REGULAR_EMI',
                    linkedTransactionId INTEGER,
                    notes TEXT,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_payments_loanId ON loan_payments(loanId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_payments_linkedTransactionId ON loan_payments(linkedTransactionId)")

            // v15 budgets table ALREADY contains budgetType, exercising MIGRATION_15_16's idempotent guard
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS budgets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    categoryName TEXT NOT NULL,
                    amount REAL NOT NULL,
                    period TEXT NOT NULL DEFAULT 'MONTHLY',
                    startDayOfMonth INTEGER NOT NULL DEFAULT 1,
                    limitTotalType TEXT NOT NULL DEFAULT 'CONTRIBUTED',
                    spendingLimitType TEXT NOT NULL DEFAULT 'FIXED',
                    budgetType TEXT NOT NULL DEFAULT 'EXPENSE',
                    colorHex TEXT,
                    iconName TEXT,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                INSERT INTO budgets (id, name, categoryName, amount, period, startDayOfMonth, limitTotalType, spendingLimitType, budgetType, createdAt)
                VALUES (1, 'Monthly Food', 'Dining & Food', 12000.0, 'MONTHLY', 1, 'CONTRIBUTED', 'FIXED', 'EXPENSE', 1700000000000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO loan_accounts (id, name, loanType, principal, annualInterestRate, emiAmount, totalTenureMonths, startDateTimestamp, status, createdAt)
                VALUES (7, 'Car Loan', 'CAR_LOAN', 650000.0, 9.1, 14500.0, 60, 1690000000000, 'ACTIVE', 1690000000000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO transaction_link_groups (transactionLinkId, groupName, category, createdAt)
                VALUES ('trip_goa', 'Goa Trip', 'Travel', 1700000000000)
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val budgets = migratedDb.budgetDao().getAllBudgetsList()
            assertEquals(1, budgets.size)
            assertEquals("Monthly Food", budgets[0].name)
            assertEquals("EXPENSE", budgets[0].budgetType)

            val loans = migratedDb.loanAccountDao().getAllLoanAccountsList()
            assertEquals(1, loans.size)
            assertEquals("Car Loan", loans[0].name)
            assertEquals("FIXED", loans[0].interestType)
            assertEquals("MONTHLY_EMI", loans[0].repaymentType)
            assertEquals(null, loans[0].matchKeywords)
            assertEquals(true, loans[0].autoLinkEnabled)

            val groups = migratedDb.transactionLinkGroupDao().getAllGroupsList()
            assertEquals(1, groups.size)
            assertEquals("Goa Trip", groups[0].groupName)
            assertEquals(false, groups[0].isManuallySettled)
            assertEquals(null, groups[0].expectedReimbursement)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v21 to v22 adds matchKeywords and defaults autoLinkEnabled to true`() = runBlocking {
        val dbName = "migration_v21_to_v22.db"
        val schemaRelative = "schemas/com.varsel.expensetracker.data.local.AppDatabase/21.json"
        val schemaFile = listOf(
            File(schemaRelative),
            File("app/$schemaRelative")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected exported Room schema file at $schemaRelative", schemaFile)

        val root = JSONObject(schemaFile!!.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")

        createVersionedDatabase(dbName, startVersion = 21) { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                val createSql = entity.getString("createSql").replace("${'$'}{TABLE_NAME}", tableName)
                db.execSQL(createSql)
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (j in 0 until indices.length()) {
                        val indexSql = indices.getJSONObject(j).getString("createSql")
                            .replace("${'$'}{TABLE_NAME}", tableName)
                        db.execSQL(indexSql)
                    }
                }
            }
            db.execSQL(
                """
                INSERT INTO loan_accounts (id, name, loanType, principal, annualInterestRate, emiAmount, totalTenureMonths, startDateTimestamp, status, interestType, repaymentType, createdAt)
                VALUES (11, 'Home Loan HDFC', 'HOME_LOAN', 3200000.0, 8.65, 29500.0, 240, 1700000000000, 'ACTIVE', 'FLOATING', 'MONTHLY_EMI', 1700000000000)
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val loans = migratedDb.loanAccountDao().getAllLoanAccountsList()
            assertEquals(1, loans.size)
            assertEquals(11L, loans[0].id)
            assertEquals("Home Loan HDFC", loans[0].name)
            assertEquals("FLOATING", loans[0].interestType)
            assertEquals(null, loans[0].matchKeywords)
            assertEquals(true, loans[0].autoLinkEnabled)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v22 to v23 adds nullable matchKeywords on budgets and preserves existing rows`() = runBlocking {
        val dbName = "migration_v22_to_v23.db"
        val schemaRelative = "schemas/com.varsel.expensetracker.data.local.AppDatabase/22.json"
        val schemaFile = listOf(
            File(schemaRelative),
            File("app/$schemaRelative")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected exported Room schema file at $schemaRelative", schemaFile)

        val root = JSONObject(schemaFile!!.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")

        createVersionedDatabase(dbName, startVersion = 22) { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                val createSql = entity.getString("createSql").replace("${'$'}{TABLE_NAME}", tableName)
                db.execSQL(createSql)
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (j in 0 until indices.length()) {
                        val indexSql = indices.getJSONObject(j).getString("createSql")
                            .replace("${'$'}{TABLE_NAME}", tableName)
                        db.execSQL(indexSql)
                    }
                }
            }
            db.execSQL(
                """
                INSERT INTO budgets (id, name, categoryName, amount, period, startDayOfMonth, limitTotalType, spendingLimitType, budgetType, createdAt)
                VALUES (5, 'Dining & Food', 'Dining & Food', 4000.0, 'MONTHLY', 1, 'CONTRIBUTED', 'FIXED', 'EXPENSE', 1700000000000)
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val budgets = migratedDb.budgetDao().getAllBudgetsList()
            assertEquals(1, budgets.size)
            assertEquals(5L, budgets[0].id)
            assertEquals("Dining & Food", budgets[0].name)
            assertEquals(null, budgets[0].matchKeywords)

            val insertedId = migratedDb.budgetDao().insertBudget(
                com.varsel.expensetracker.data.local.entity.BudgetEntity(
                    name = "Tea",
                    categoryName = "Dining & Food",
                    amount = 500.0,
                    matchKeywords = "tea, chai"
                )
            )
            val savedTarget = migratedDb.budgetDao().getBudgetByIdSnapshot(insertedId)
            assertNotNull(savedTarget)
            assertEquals("tea, chai", savedTarget?.matchKeywords)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v23 to v24 adds nullable notes on transactions and preserves existing rows`() = runBlocking {
        val dbName = "migration_v23_to_v24.db"
        val schemaRelative = "schemas/com.varsel.expensetracker.data.local.AppDatabase/23.json"
        val schemaFile = listOf(
            File(schemaRelative),
            File("app/$schemaRelative")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected exported Room schema file at $schemaRelative", schemaFile)

        val root = JSONObject(schemaFile!!.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")

        createVersionedDatabase(dbName, startVersion = 23) { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                val createSql = entity.getString("createSql").replace("${'$'}{TABLE_NAME}", tableName)
                db.execSQL(createSql)
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (j in 0 until indices.length()) {
                        val indexSql = indices.getJSONObject(j).getString("createSql")
                            .replace("${'$'}{TABLE_NAME}", tableName)
                        db.execSQL(indexSql)
                    }
                }
            }
            db.execSQL(
                """
                INSERT INTO transactions (id, amount, type, description, category, dateTimestamp, role)
                VALUES (77, 450.0, 'EXPENSE', 'PVR Cinemas', 'Entertainment', 1700000000000, 'NORMAL')
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val txs = migratedDb.transactionDao().getAllTransactionsList()
            assertEquals(1, txs.size)
            assertEquals(77L, txs[0].id)
            assertEquals("PVR Cinemas", txs[0].description)
            assertEquals(null, txs[0].notes)

            migratedDb.transactionDao().updateTransaction(txs[0].copy(notes = "movie and tea"))
            val updated = migratedDb.transactionDao().getTransactionById(77L)
            assertEquals("movie and tea", updated?.notes)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v24 to v25 backfills legacy savings goals and creates goal_allocations with cascade`() = runBlocking {
        val dbName = "migration_v24_to_25.db"
        val schemaRelative = "schemas/com.varsel.expensetracker.data.local.AppDatabase/24.json"
        val schemaFile = listOf(
            File(schemaRelative),
            File("app/$schemaRelative")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected exported Room schema file at $schemaRelative", schemaFile)

        val root = JSONObject(schemaFile!!.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")

        createVersionedDatabase(dbName, startVersion = 24) { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                val createSql = entity.getString("createSql").replace("${'$'}{TABLE_NAME}", tableName)
                db.execSQL(createSql)
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (j in 0 until indices.length()) {
                        val indexSql = indices.getJSONObject(j).getString("createSql")
                            .replace("${'$'}{TABLE_NAME}", tableName)
                        db.execSQL(indexSql)
                    }
                }
            }
            db.execSQL(
                """
                INSERT INTO budgets (id, name, categoryName, amount, period, startDayOfMonth, limitTotalType, spendingLimitType, budgetType, createdAt)
                VALUES (5, 'Emergency Fund', 'ALL', 50000.0, 'MONTHLY', 1, 'CONTRIBUTED', 'FIXED', 'SAVINGS', 1700000000000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO budgets (id, name, categoryName, amount, period, startDayOfMonth, limitTotalType, spendingLimitType, budgetType, createdAt)
                VALUES (6, 'Groceries', 'Groceries', 8000.0, 'MONTHLY', 1, 'CONTRIBUTED', 'FIXED', 'EXPENSE', 1700000000000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO transactions (id, amount, type, description, category, dateTimestamp, role, notes)
                VALUES (91, 20000.0, 'INCOME', 'Salary Bonus', 'Salary', 1700000000000, 'NORMAL', 'annual bonus')
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val goal = migratedDb.budgetDao().getBudgetByIdSnapshot(5L)
            assertNotNull(goal)
            assertEquals("REPEATING", goal?.goalTrackingMode)
            assertEquals(null, goal?.targetDateMillis)

            val expense = migratedDb.budgetDao().getBudgetByIdSnapshot(6L)
            assertNotNull(expense)
            assertEquals(null, expense?.goalTrackingMode)

            val tx = migratedDb.transactionDao().getTransactionById(91L)
            assertEquals("annual bonus", tx?.notes)

            migratedDb.goalAllocationDao().insertAllocation(
                com.varsel.expensetracker.data.local.entity.GoalAllocationEntity(
                    goalId = 5L,
                    transactionId = 91L,
                    allocatedAmount = 12000.0
                )
            )
            assertEquals(1, migratedDb.goalAllocationDao().getAllAllocationsList().size)

            migratedDb.budgetDao().deleteBudgetById(5L)
            assertEquals(0, migratedDb.goalAllocationDao().getAllAllocationsList().size)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v25 to v26 adds nullable spendingBucket on categories and preserves existing rows`() = runBlocking {
        val dbName = "migration_v25_to_26.db"

        createVersionedDatabase(dbName, startVersion = 25) { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `dateTimestamp` INTEGER NOT NULL, `referenceNumber` TEXT, `transactionFingerprint` TEXT, `accountId` TEXT, `accountLast4` TEXT, `recurringItemId` INTEGER, `transactionLinkId` TEXT, `transferLinkId` TEXT, `role` TEXT NOT NULL, `bankName` TEXT, `rawDescription` TEXT, `notes` TEXT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_amount` ON `transactions` (`amount`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferLinkId` ON `transactions` (`transferLinkId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_dateTimestamp` ON `transactions` (`dateTimestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_referenceNumber` ON `transactions` (`referenceNumber`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_recurringItemId` ON `transactions` (`recurringItemId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `iconName` TEXT NOT NULL, `budgetLimit` REAL NOT NULL, `keywords` TEXT NOT NULL, `type` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `custom_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `pattern` TEXT NOT NULL, `displayDescription` TEXT NOT NULL, `categoryName` TEXT NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_rules_pattern` ON `custom_rules` (`pattern`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `statement_snapshots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` TEXT, `accountLast4` TEXT, `statementStartDate` INTEGER, `statementEndDate` INTEGER, `openingBalance` REAL, `totalCredits` REAL, `totalDebits` REAL, `endingBalance` REAL, `importedAt` INTEGER NOT NULL, `bankName` TEXT, `ifscCode` TEXT)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `transaction_link_groups` (`transactionLinkId` TEXT NOT NULL, `groupName` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isManuallySettled` INTEGER NOT NULL, `expectedReimbursement` REAL, PRIMARY KEY(`transactionLinkId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `financial_event_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `transactionId` INTEGER NOT NULL, `transactionLinkId` TEXT NOT NULL, `allocatedAmount` REAL NOT NULL, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionId` ON `financial_event_allocations` (`transactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionLinkId` ON `financial_event_allocations` (`transactionLinkId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionId_transactionLinkId` ON `financial_event_allocations` (`transactionId`, `transactionLinkId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `loan_accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `loanType` TEXT NOT NULL, `principal` REAL NOT NULL, `annualInterestRate` REAL NOT NULL, `emiAmount` REAL NOT NULL, `totalTenureMonths` INTEGER NOT NULL, `startDateTimestamp` INTEGER NOT NULL, `collateralOrNotes` TEXT, `status` TEXT NOT NULL, `linkedBankAccountId` TEXT, `bankAccountLast4` TEXT, `lenderName` TEXT, `loanAccountNumber` TEXT, `interestType` TEXT NOT NULL, `repaymentType` TEXT NOT NULL, `benchmarkRate` REAL, `spreadRate` REAL, `matchKeywords` TEXT, `autoLinkEnabled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `loan_payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `loanId` INTEGER NOT NULL, `paymentDateTimestamp` INTEGER NOT NULL, `amount` REAL NOT NULL, `principalComponent` REAL NOT NULL, `interestComponent` REAL NOT NULL, `paymentType` TEXT NOT NULL, `linkedTransactionId` INTEGER, `notes` TEXT, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_linkedTransactionId` ON `loan_payments` (`linkedTransactionId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `amount` REAL NOT NULL, `period` TEXT NOT NULL, `startDayOfMonth` INTEGER NOT NULL, `limitTotalType` TEXT NOT NULL, `spendingLimitType` TEXT NOT NULL, `budgetType` TEXT NOT NULL, `colorHex` TEXT, `iconName` TEXT, `createdAt` INTEGER NOT NULL, `matchKeywords` TEXT, `goalTrackingMode` TEXT, `targetDateMillis` INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `recurring_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT, `amount` REAL NOT NULL, `isVariableAmount` INTEGER NOT NULL, `type` TEXT NOT NULL, `frequency` TEXT NOT NULL, `startDateTimestamp` INTEGER NOT NULL, `nextOccurrenceTimestamp` INTEGER NOT NULL, `endDateTimestamp` INTEGER, `isActive` INTEGER NOT NULL, `accountId` TEXT, `accountLast4` TEXT, `bankName` TEXT, `category` TEXT NOT NULL, `lastGeneratedTimestamp` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_nextOccurrenceTimestamp` ON `recurring_items` (`nextOccurrenceTimestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_isActive` ON `recurring_items` (`isActive`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_type` ON `recurring_items` (`type`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `goal_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goalId` INTEGER NOT NULL, `transactionId` INTEGER NOT NULL, `allocatedAmount` REAL NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`goalId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_allocations_goalId` ON `goal_allocations` (`goalId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_allocations_transactionId` ON `goal_allocations` (`transactionId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_goal_allocations_goalId_transactionId` ON `goal_allocations` (`goalId`, `transactionId`)")

            db.execSQL(
                """
                INSERT INTO categories (id, name, colorHex, iconName, budgetLimit, keywords, type)
                VALUES (12, 'Groceries', '#4CAF50', 'ic_cart', 9000.0, 'DMART', 'EXPENSE')
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val cat = migratedDb.categoryDao().getCategoryByName("Groceries")
            assertNotNull(cat)
            assertEquals(12L, cat?.id)
            assertEquals(9000.0, cat?.budgetLimit ?: 0.0, 0.001)
            assertEquals(null, cat?.spendingBucket)

            migratedDb.categoryDao().updateCategory(cat!!.copy(spendingBucket = "NEED"))
            val updated = migratedDb.categoryDao().getCategoryByName("Groceries")
            assertEquals("NEED", updated?.spendingBucket)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `migrate from v27 to v28 creates payee_rules table and preserves existing rows`() = runBlocking {
        val dbName = "migration_v27_to_28.db"

        createVersionedDatabase(dbName, startVersion = 27) { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `dateTimestamp` INTEGER NOT NULL, `referenceNumber` TEXT, `transactionFingerprint` TEXT, `accountId` TEXT, `accountLast4` TEXT, `recurringItemId` INTEGER, `transactionLinkId` TEXT, `transferLinkId` TEXT, `role` TEXT NOT NULL, `bankName` TEXT, `rawDescription` TEXT, `notes` TEXT, `statementSnapshotId` INTEGER)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_amount` ON `transactions` (`amount`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferLinkId` ON `transactions` (`transferLinkId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_dateTimestamp` ON `transactions` (`dateTimestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_referenceNumber` ON `transactions` (`referenceNumber`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_recurringItemId` ON `transactions` (`recurringItemId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_statementSnapshotId` ON `transactions` (`statementSnapshotId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `iconName` TEXT NOT NULL, `budgetLimit` REAL NOT NULL, `keywords` TEXT NOT NULL, `type` TEXT NOT NULL, `spendingBucket` TEXT)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `custom_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `pattern` TEXT NOT NULL, `displayDescription` TEXT NOT NULL, `categoryName` TEXT NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_rules_pattern` ON `custom_rules` (`pattern`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `statement_snapshots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` TEXT, `accountLast4` TEXT, `statementStartDate` INTEGER, `statementEndDate` INTEGER, `openingBalance` REAL, `totalCredits` REAL, `totalDebits` REAL, `endingBalance` REAL, `importedAt` INTEGER NOT NULL, `bankName` TEXT, `ifscCode` TEXT)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `transaction_link_groups` (`transactionLinkId` TEXT NOT NULL, `groupName` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isManuallySettled` INTEGER NOT NULL, `expectedReimbursement` REAL, PRIMARY KEY(`transactionLinkId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `financial_event_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `transactionId` INTEGER NOT NULL, `transactionLinkId` TEXT NOT NULL, `allocatedAmount` REAL NOT NULL, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionId` ON `financial_event_allocations` (`transactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionLinkId` ON `financial_event_allocations` (`transactionLinkId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_financial_event_allocations_transactionId_transactionLinkId` ON `financial_event_allocations` (`transactionId`, `transactionLinkId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `loan_accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `loanType` TEXT NOT NULL, `principal` REAL NOT NULL, `annualInterestRate` REAL NOT NULL, `emiAmount` REAL NOT NULL, `totalTenureMonths` INTEGER NOT NULL, `startDateTimestamp` INTEGER NOT NULL, `collateralOrNotes` TEXT, `status` TEXT NOT NULL, `linkedBankAccountId` TEXT, `bankAccountLast4` TEXT, `lenderName` TEXT, `loanAccountNumber` TEXT, `interestType` TEXT NOT NULL, `repaymentType` TEXT NOT NULL, `benchmarkRate` REAL, `spreadRate` REAL, `matchKeywords` TEXT, `autoLinkEnabled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `loan_payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `loanId` INTEGER NOT NULL, `paymentDateTimestamp` INTEGER NOT NULL, `amount` REAL NOT NULL, `principalComponent` REAL NOT NULL, `interestComponent` REAL NOT NULL, `paymentType` TEXT NOT NULL, `linkedTransactionId` INTEGER, `notes` TEXT, `createdAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_linkedTransactionId` ON `loan_payments` (`linkedTransactionId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `amount` REAL NOT NULL, `period` TEXT NOT NULL, `startDayOfMonth` INTEGER NOT NULL, `limitTotalType` TEXT NOT NULL, `spendingLimitType` TEXT NOT NULL, `budgetType` TEXT NOT NULL, `colorHex` TEXT, `iconName` TEXT, `createdAt` INTEGER NOT NULL, `matchKeywords` TEXT, `goalTrackingMode` TEXT, `targetDateMillis` INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `recurring_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT, `amount` REAL NOT NULL, `isVariableAmount` INTEGER NOT NULL, `type` TEXT NOT NULL, `frequency` TEXT NOT NULL, `startDateTimestamp` INTEGER NOT NULL, `nextOccurrenceTimestamp` INTEGER NOT NULL, `endDateTimestamp` INTEGER, `isActive` INTEGER NOT NULL, `accountId` TEXT, `accountLast4` TEXT, `bankName` TEXT, `category` TEXT NOT NULL, `lastGeneratedTimestamp` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_nextOccurrenceTimestamp` ON `recurring_items` (`nextOccurrenceTimestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_isActive` ON `recurring_items` (`isActive`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_items_type` ON `recurring_items` (`type`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `goal_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goalId` INTEGER NOT NULL, `transactionId` INTEGER NOT NULL, `allocatedAmount` REAL NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`goalId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_allocations_goalId` ON `goal_allocations` (`goalId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_allocations_transactionId` ON `goal_allocations` (`transactionId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_goal_allocations_goalId_transactionId` ON `goal_allocations` (`goalId`, `transactionId`)")

            db.execSQL(
                """
                INSERT INTO categories (id, name, colorHex, iconName, budgetLimit, keywords, type, spendingBucket)
                VALUES (15, 'Dining', '#FF9800', 'ic_restaurant', 4000.0, 'SWIGGY', 'EXPENSE', 'WANT')
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val cat = migratedDb.categoryDao().getCategoryByName("Dining")
            assertNotNull(cat)
            assertEquals("WANT", cat?.spendingBucket)

            migratedDb.payeeRuleDao().upsertRule(
                com.varsel.expensetracker.data.local.entity.PayeeRuleEntity(
                    patternKey = "q12345678@ybl",
                    displayName = "Cafe Global",
                    payeeType = "MERCHANT",
                    updatedAt = 99_000L
                )
            )
            val saved = migratedDb.payeeRuleDao().getAllRulesList()
            assertEquals(1, saved.size)
            assertEquals("Cafe Global", saved.first().displayName)
            assertEquals("MERCHANT", saved.first().payeeType)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun `opening higher version database without destructive downgrade throws and preserves rows`() {
        val dbName = "downgrade_protection_test.db"
        val futureVersion = AppDatabase.DATABASE_VERSION + 1

        createVersionedDatabase(dbName, startVersion = futureVersion) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS user_sentinel (
                    id INTEGER PRIMARY KEY NOT NULL,
                    note TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("INSERT INTO user_sentinel (id, note) VALUES (1, 'must_not_be_erased')")
        }

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        var threwDowngradeError = false
        try {
            db.openHelper.writableDatabase
        } catch (e: IllegalStateException) {
            threwDowngradeError = true
        } finally {
            db.close()
        }

        assertTrue("Expected IllegalStateException on database downgrade instead of silent wipe", threwDowngradeError)

        // Verify raw SQLite file still retains original rows untouched
        val verifyConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(futureVersion) {
                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(verifyConfig).use { helper ->
            helper.readableDatabase.query("SELECT note FROM user_sentinel WHERE id = 1").use { cursor ->
                assertTrue("Expected existing row to remain preserved after blocked downgrade", cursor.moveToFirst())
                assertEquals("must_not_be_erased", cursor.getString(0))
            }
        }
    }
}
