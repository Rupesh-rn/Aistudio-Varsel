package com.varsel.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.varsel.expensetracker.data.local.dao.BudgetDao
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.local.dao.CustomRuleDao
import com.varsel.expensetracker.data.local.dao.FinancialEventAllocationDao
import com.varsel.expensetracker.data.local.dao.GoalAllocationDao
import com.varsel.expensetracker.data.local.dao.LoanAccountDao
import com.varsel.expensetracker.data.local.dao.LoanPaymentDao
import com.varsel.expensetracker.data.local.dao.PayeeRuleDao
import com.varsel.expensetracker.data.local.dao.RecurringItemDao
import com.varsel.expensetracker.data.local.dao.StatementSnapshotDao
import com.varsel.expensetracker.data.local.dao.TransactionDao
import com.varsel.expensetracker.data.local.dao.TransactionLinkGroupDao
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.FinancialEventAllocationEntity
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import com.varsel.expensetracker.data.local.entity.LoanAccountEntity
import com.varsel.expensetracker.data.local.entity.LoanPaymentEntity
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity
import com.varsel.expensetracker.data.local.entity.RecurringItemEntity
import com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import com.varsel.expensetracker.data.local.entity.TransactionLinkGroupEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Provider

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        CustomRuleEntity::class,
        StatementSnapshotEntity::class,
        TransactionLinkGroupEntity::class,
        FinancialEventAllocationEntity::class,
        LoanAccountEntity::class,
        LoanPaymentEntity::class,
        BudgetEntity::class,
        RecurringItemEntity::class,
        GoalAllocationEntity::class,
        PayeeRuleEntity::class
    ],
    version = AppDatabase.DATABASE_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    abstract fun financialEventAllocationDao():
    FinancialEventAllocationDao

    abstract fun categoryDao(): CategoryDao

    abstract fun customRuleDao(): CustomRuleDao

    abstract fun statementSnapshotDao(): StatementSnapshotDao

    abstract fun transactionLinkGroupDao(): TransactionLinkGroupDao

    abstract fun loanAccountDao(): LoanAccountDao

    abstract fun loanPaymentDao(): LoanPaymentDao

    abstract fun budgetDao(): BudgetDao

    abstract fun recurringItemDao(): RecurringItemDao

    abstract fun goalAllocationDao(): GoalAllocationDao

    abstract fun payeeRuleDao(): PayeeRuleDao

    companion object {

        const val DATABASE_NAME = "encrypted_expense_tracker.db"
        const val DATABASE_VERSION = 28

        private fun addColumnIfMissing(
            database: SupportSQLiteDatabase,
            table: String,
            column: String,
            columnDefinition: String
        ) {
            val cursor = database.query("PRAGMA table_info($table)")
            val hasColumn = cursor.use {
                val nameIdx = it.getColumnIndex("name")
                var found = false
                while (it.moveToNext()) {
                    if (nameIdx >= 0 && it.getString(nameIdx).equals(column, ignoreCase = true)) {
                        found = true
                        break
                    }
                }
                found
            }
            if (!hasColumn) {
                database.execSQL("ALTER TABLE $table ADD COLUMN $column $columnDefinition")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS statement_snapshots (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        openingBalance REAL,
                        endingBalance REAL,
                        totalDebits REAL,
                        totalCredits REAL,
                        importedAt INTEGER NOT NULL,
                        statementStartDate INTEGER,
                        statementEndDate INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        pattern TEXT NOT NULL,
                        displayDescription TEXT NOT NULL,
                        categoryName TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_custom_rules_pattern
                    ON custom_rules(pattern)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {

        override fun migrate(
            database: SupportSQLiteDatabase
        ) {
            database.execSQL(
                """
                ALTER TABLE transactions
                ADD COLUMN accountId TEXT
                """.trimIndent()
            )

            database.execSQL(
                """
                ALTER TABLE transactions
                ADD COLUMN accountLast4 TEXT
                """.trimIndent()
            )

            database.execSQL(
                """
                ALTER TABLE statement_snapshots
                ADD COLUMN accountId TEXT
                """.trimIndent()
            )

            database.execSQL(
                """
                ALTER TABLE statement_snapshots
                ADD COLUMN accountLast4 TEXT
                """.trimIndent()
            )
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {

        override fun migrate(
            database: SupportSQLiteDatabase
        ) {
            // No schema changes were introduced in this development version.
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {

        override fun migrate(
            database: SupportSQLiteDatabase
        ) {
            database.execSQL(
                """
                ALTER TABLE transactions
                ADD COLUMN role TEXT NOT NULL DEFAULT 'NORMAL'
                """.trimIndent()
            )
        }
    }

        /**
     * Adds support for manually linking related transactions.
     *
     * The value is nullable because existing transactions are
     * not linked automatically.
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {

        override fun migrate(
            database: SupportSQLiteDatabase
        ) {
            database.execSQL(
                """
                ALTER TABLE transactions
                ADD COLUMN transactionLinkId TEXT
                """.trimIndent()
            )
        }
    }

    /**
     * Adds support for manually group creation.
     */
    val MIGRATION_7_8 = object : Migration(7, 8) {

    override fun migrate(
        database: SupportSQLiteDatabase
    ) {

        database.execSQL(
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
    }
}

    /**
 * Adds a dedicated relationship identifier for
 * account transfers.
 *
 * This is intentionally separate from transactionLinkId,
 * which belongs to Financial Events.
 */
val MIGRATION_8_9 =
    object : Migration(8, 9) {

        override fun migrate(
            database:
                SupportSQLiteDatabase
        ) {

            database.execSQL(
                """
                ALTER TABLE transactions
                ADD COLUMN transferLinkId TEXT
                """.trimIndent()
            )
        }
    }

    val MIGRATION_9_10 =
    object : Migration(9, 10) {

        override fun migrate(
            database:
                SupportSQLiteDatabase
        ) {

            database.execSQL(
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

            database.execSQL(
                """
                CREATE INDEX IF NOT EXISTS
                index_financial_event_allocations_transactionId
                ON financial_event_allocations(transactionId)
                """.trimIndent()
            )

            database.execSQL(
                """
                CREATE INDEX IF NOT EXISTS
                index_financial_event_allocations_transactionLinkId
                ON financial_event_allocations(transactionLinkId)
                """.trimIndent()
            )

            database.execSQL(
                """
                CREATE UNIQUE INDEX IF NOT EXISTS
                index_financial_event_allocations_transactionId_transactionLinkId
                ON financial_event_allocations(
                    transactionId,
                    transactionLinkId
                )
                """.trimIndent()
            )

            /*
             * --------------------------------------------------
             * BACKWARD COMPATIBILITY
             * --------------------------------------------------
             *
             * Every existing one-to-one Financial Event
             * relationship becomes a 100% allocation.
             *
             * Existing transaction:
             *
             * transactionLinkId = ABC
             * amount = ₹1,000
             *
             * becomes:
             *
             * transactionId = same ID
             * transactionLinkId = ABC
             * allocatedAmount = ₹1,000
             */
            database.execSQL(
                """
                INSERT INTO financial_event_allocations (
                    transactionId,
                    transactionLinkId,
                    allocatedAmount,
                    createdAt
                )
                SELECT
                    id,
                    transactionLinkId,
                    amount,
                    dateTimestamp
                FROM transactions
                WHERE transactionLinkId IS NOT NULL
                """.trimIndent()
            )
        }
    }

    val MIGRATION_10_11 =
        object : Migration(10, 11) {

            override fun migrate(
                database: SupportSQLiteDatabase
            ) {
                database.execSQL(
                    """
                    ALTER TABLE categories
                    ADD COLUMN type TEXT NOT NULL DEFAULT 'EXPENSE'
                    """.trimIndent()
                )

                // Update known income categories to INCOME
                database.execSQL(
                    """
                    UPDATE categories
                    SET type = 'INCOME'
                    WHERE UPPER(name) IN ('SALARY', 'INCOME', 'INVESTMENT', 'INVESTMENTS', 'FREELANCE', 'RENTAL', 'REFUND', 'CASHBACK', 'DIVIDENDS', 'GIFTS')
                    """.trimIndent()
                )

                // Update universal categories to BOTH
                database.execSQL(
                    """
                    UPDATE categories
                    SET type = 'BOTH'
                    WHERE UPPER(name) IN ('UNCATEGORIZED', 'TRANSFER', 'OTHER')
                    """.trimIndent()
                )

                // Seed default Income categories if not existing
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Salary', '#4CAF50', 'ic_salary', 0.0, 'SALARY,PAYROLL,ACH CREDIT,NEFT CREDIT,STIPEND', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Investments', '#1565C0', 'ic_trending_up', 0.0, 'DIVIDEND,INTEREST,GROWW,ZERODHA,MUTUAL FUND,STOCKS', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Freelance & Side Hustle', '#00897B', 'ic_work', 0.0, 'UPWORK,FIVERR,FREELANCE,CLIENT PAYMENT,CONSULTING', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Refunds & Cashback', '#00BCD4', 'ic_swap', 0.0, 'REFUND,CASHBACK,REVERSAL,CREDIT ADJUSTMENT', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Rental & Property', '#795548', 'ic_home', 0.0, 'RENT,TENANT,LEASE', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Gifts & Grants', '#E91E63', 'ic_gift', 0.0, 'GIFT,BONUS,REWARD,GRANT', 'INCOME')
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO categories (name, colorHex, iconName, budgetLimit, keywords, type)
                    VALUES ('Other Income', '#8BC34A', 'ic_paid', 0.0, 'INCOME,CREDIT', 'INCOME')
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 =
            object : Migration(11, 12) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL(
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

                    database.execSQL(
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

                    database.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS index_loan_payments_loanId
                        ON loan_payments(loanId)
                        """.trimIndent()
                    )

                    database.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS index_loan_payments_linkedTransactionId
                        ON loan_payments(linkedTransactionId)
                        """.trimIndent()
                    )
                }
            }

        val MIGRATION_12_13 =
            object : Migration(12, 13) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL("ALTER TABLE transactions ADD COLUMN bankName TEXT")
                    database.execSQL("ALTER TABLE statement_snapshots ADD COLUMN bankName TEXT")
                }
            }

        val MIGRATION_13_14 =
            object : Migration(13, 14) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL("ALTER TABLE transactions ADD COLUMN rawDescription TEXT")
                    database.execSQL("ALTER TABLE statement_snapshots ADD COLUMN ifscCode TEXT")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_amount ON transactions(amount)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transferLinkId ON transactions(transferLinkId)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_dateTimestamp ON transactions(dateTimestamp)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_referenceNumber ON transactions(referenceNumber)")
                }
            }

        val MIGRATION_14_15 =
            object : Migration(14, 15) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL(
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
                }
            }

        val MIGRATION_15_16 =
            object : Migration(15, 16) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "budgets", "budgetType", "TEXT NOT NULL DEFAULT 'EXPENSE'")
                }
            }

        val MIGRATION_16_17 =
            object : Migration(16, 17) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "loan_accounts", "interestType", "TEXT NOT NULL DEFAULT 'FIXED'")
                    addColumnIfMissing(database, "loan_accounts", "benchmarkRate", "REAL")
                    addColumnIfMissing(database, "loan_accounts", "spreadRate", "REAL")
                }
            }

        val MIGRATION_17_18 =
            object : Migration(17, 18) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "loan_accounts", "repaymentType", "TEXT NOT NULL DEFAULT 'MONTHLY_EMI'")
                }
            }

        val MIGRATION_18_19 =
            object : Migration(18, 19) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS recurring_items (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            title TEXT NOT NULL,
                            notes TEXT,
                            amount REAL NOT NULL,
                            type TEXT NOT NULL,
                            frequency TEXT NOT NULL,
                            startDateTimestamp INTEGER NOT NULL,
                            nextOccurrenceTimestamp INTEGER NOT NULL,
                            endDateTimestamp INTEGER,
                            isActive INTEGER NOT NULL DEFAULT 1,
                            accountId TEXT,
                            accountLast4 TEXT,
                            bankName TEXT,
                            category TEXT NOT NULL DEFAULT 'Other',
                            lastGeneratedTimestamp INTEGER,
                            createdAt INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_items_nextOccurrenceTimestamp ON recurring_items(nextOccurrenceTimestamp)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_items_isActive ON recurring_items(isActive)")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_items_type ON recurring_items(type)")
                }
            }

        val MIGRATION_19_20 =
            object : Migration(19, 20) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    // Add recurringItemId to transactions table with index
                    addColumnIfMissing(database, "transactions", "recurringItemId", "INTEGER")
                    database.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_recurringItemId ON transactions(recurringItemId)")

                    // Add isVariableAmount to recurring_items table
                    addColumnIfMissing(database, "recurring_items", "isVariableAmount", "INTEGER NOT NULL DEFAULT 0")
                }
            }

        val MIGRATION_20_21 =
            object : Migration(20, 21) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "transaction_link_groups", "isManuallySettled", "INTEGER NOT NULL DEFAULT 0")
                    addColumnIfMissing(database, "transaction_link_groups", "expectedReimbursement", "REAL")
                }
            }

        val MIGRATION_21_22 =
            object : Migration(21, 22) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "loan_accounts", "matchKeywords", "TEXT")
                    addColumnIfMissing(database, "loan_accounts", "autoLinkEnabled", "INTEGER NOT NULL DEFAULT 1")
                }
            }

        val MIGRATION_22_23 =
            object : Migration(22, 23) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "budgets", "matchKeywords", "TEXT")
                }
            }

        val MIGRATION_23_24 =
            object : Migration(23, 24) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "transactions", "notes", "TEXT")
                }
            }

        val MIGRATION_24_25 =
            object : Migration(24, 25) {

                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "budgets", "goalTrackingMode", "TEXT")
                    addColumnIfMissing(database, "budgets", "targetDateMillis", "INTEGER")
                    // Preserve existing Savings Budget period behavior by defaulting legacy rows to REPEATING.
                    database.execSQL(
                        "UPDATE budgets SET goalTrackingMode = 'REPEATING' WHERE UPPER(budgetType) = 'SAVINGS' AND goalTrackingMode IS NULL"
                    )
                    database.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS goal_allocations (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            goalId INTEGER NOT NULL,
                            transactionId INTEGER NOT NULL,
                            allocatedAmount REAL NOT NULL,
                            createdAt INTEGER NOT NULL,
                            FOREIGN KEY(goalId) REFERENCES budgets(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                            FOREIGN KEY(transactionId) REFERENCES transactions(id) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    database.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_goal_allocations_goalId ON goal_allocations(goalId)"
                    )
                    database.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_goal_allocations_transactionId ON goal_allocations(transactionId)"
                    )
                    database.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS index_goal_allocations_goalId_transactionId ON goal_allocations(goalId, transactionId)"
                    )
                }
            }

        val MIGRATION_25_26 =
            object : Migration(25, 26) {
                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "categories", "spendingBucket", "TEXT")
                }
            }

        val MIGRATION_26_27 =
            object : Migration(26, 27) {
                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    addColumnIfMissing(database, "transactions", "statementSnapshotId", "INTEGER")
                    database.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_transactions_statementSnapshotId ON transactions(statementSnapshotId)"
                    )
                }
            }

        val MIGRATION_27_28 =
            object : Migration(27, 28) {
                override fun migrate(
                    database: SupportSQLiteDatabase
                ) {
                    database.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS payee_rules (
                            patternKey TEXT NOT NULL,
                            displayName TEXT,
                            payeeType TEXT,
                            updatedAt INTEGER NOT NULL,
                            PRIMARY KEY(patternKey)
                        )
                        """.trimIndent()
                    )
                }
            }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28
        )
    }
    class SeedCallback(
        private val categoryDaoProvider: Provider<CategoryDao>
    ) : RoomDatabase.Callback() {

        override fun onCreate(
            db: SupportSQLiteDatabase
        ) {
            super.onCreate(db)

            CoroutineScope(Dispatchers.IO).launch {
                seedDefaultCategories(
                    categoryDaoProvider.get()
                )
            }
        }

        private suspend fun seedDefaultCategories(
            categoryDao: CategoryDao
        ) {
            val defaultCategories = listOf(
                // Income categories
                CategoryEntity(
                    name = "Salary",
                    iconName = "ic_salary",
                    colorHex = "#4CAF50",
                    keywords = "SALARY,PAYROLL,ACH CREDIT,NEFT CREDIT,STIPEND",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Investments",
                    iconName = "ic_trending_up",
                    colorHex = "#1565C0",
                    keywords = "DIVIDEND,INTEREST,GROWW,ZERODHA,MUTUAL FUND,STOCKS",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Freelance & Side Hustle",
                    iconName = "ic_work",
                    colorHex = "#00897B",
                    keywords = "UPWORK,FIVERR,FREELANCE,CLIENT PAYMENT,CONSULTING",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Refunds & Cashback",
                    iconName = "ic_swap",
                    colorHex = "#00BCD4",
                    keywords = "REFUND,CASHBACK,REVERSAL,CREDIT ADJUSTMENT",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Rental & Property",
                    iconName = "ic_home",
                    colorHex = "#795548",
                    keywords = "RENT RECEIVED,TENANT PAYMENT,PROPERTY INCOME,RENTAL INCOME",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Gifts & Grants",
                    iconName = "ic_gift",
                    colorHex = "#E91E63",
                    keywords = "GIFT,BONUS,REWARD,GRANT",
                    type = "INCOME"
                ),
                CategoryEntity(
                    name = "Other Income",
                    iconName = "ic_paid",
                    colorHex = "#8BC34A",
                    keywords = "INCOME,CREDIT",
                    type = "INCOME"
                ),

                // Expense categories
                CategoryEntity(
                    name = "Housing & Rent",
                    iconName = "ic_home",
                    colorHex = "#795548",
                    keywords = "RENT,HOUSE RENT,ROOM RENT,FLAT RENT,LEASE,MAINTENANCE,TENANCY,SOCIETY,SOCIETY MAINTENANCE",
                    type = "EXPENSE",
                    spendingBucket = "NEED"
                ),
                CategoryEntity(
                    name = "Dining & Food",
                    iconName = "ic_restaurant",
                    colorHex = "#FF9800",
                    keywords = "STARBUCKS,MCDONALD,SWIGGY,ZOMATO,RESTAURANT,CAFE,BAKERY,PIZZA",
                    type = "EXPENSE",
                    spendingBucket = "WANT"
                ),
                CategoryEntity(
                    name = "Groceries",
                    iconName = "ic_cart",
                    colorHex = "#4CAF50",
                    keywords = "WALMART,DMART,SUPERMARKET,GROCERY,BIGBASKET,PRODUCE,WHOLEFOODS",
                    type = "EXPENSE",
                    spendingBucket = "NEED"
                ),
                CategoryEntity(
                    name = "Fuel & Transport",
                    iconName = "ic_car",
                    colorHex = "#9C27B0",
                    keywords = "SHELL,PETROL,UBER,OLA,PARKING,TOLL,METRO,CHEVRON,GASOLINE",
                    type = "EXPENSE",
                    spendingBucket = "NEED"
                ),
                CategoryEntity(
                    name = "Utilities",
                    iconName = "ic_lightning",
                    colorHex = "#2196F3",
                    keywords = "ELECTRIC,WATER,AIRTEL,JIO,BROADBAND,VERIZON,ATT,GAS BILL",
                    type = "EXPENSE",
                    spendingBucket = "NEED"
                ),
                CategoryEntity(
                    name = "Healthcare",
                    iconName = "ic_hospital",
                    colorHex = "#F44336",
                    keywords = "PHARMACY,HOSPITAL,CLINIC,CVS,WALGREENS,MEDICARE,APOLLO",
                    type = "EXPENSE",
                    spendingBucket = "NEED"
                ),
                CategoryEntity(
                    name = "Shopping",
                    iconName = "ic_bag",
                    colorHex = "#E91E63",
                    keywords = "AMAZON,FLIPKART,TARGET,ZARA,CLOTHING,FOOTWEAR,MALL",
                    type = "EXPENSE",
                    spendingBucket = "WANT"
                ),
                CategoryEntity(
                    name = "Entertainment",
                    iconName = "ic_movies",
                    colorHex = "#673AB7",
                    keywords = "NETFLIX,SPOTIFY,CINEMA,MOVIE,THEATRE,STEAM,GAME",
                    type = "EXPENSE",
                    spendingBucket = "WANT"
                ),
                CategoryEntity(
                    name = "Uncategorized",
                    iconName = "ic_help",
                    colorHex = "#9E9E9E",
                    keywords = "",
                    type = "BOTH"
                )
            )

            categoryDao.insertCategories(
                defaultCategories
            )
        }
    }
}
