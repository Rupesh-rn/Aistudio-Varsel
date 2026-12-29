package com.varsel.expensetracker.di

import android.content.Context
import androidx.room.Room
import com.varsel.expensetracker.data.local.AppDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabasePassphrase(
        @ApplicationContext context: Context
    ): ByteArray {
        return com.varsel.expensetracker.security.SecurePassphraseManager.getOrGeneratePassphrase(context)
    }

    internal fun createOpenHelperFactory(passphrase: ByteArray): SupportOpenHelperFactory {
        // CRITICAL: Keep the explicit 4-arg constructor with minimumSupportedVersion = 0.
        // In legacy sqlcipher-android 4.5.4, the 1-arg constructor mistakenly set
        // mMinimumSupportedVersion to callback.version, wiping older schemas via
        // deleteDatabase() instead of running Room's onUpgrade() migrations.
        // Fixed in newer releases (including 4.22.0), but kept explicit as a safety guard.
        return SupportOpenHelperFactory(
            passphrase.copyOf(),
            null,
            false,
            0
        )
    }

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
        passphrase: ByteArray,
        categoryDaoProvider: Provider<CategoryDao>
    ): AppDatabase {

        val factory = createOpenHelperFactory(passphrase)

        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .openHelperFactory(factory)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .addCallback(
                AppDatabase.SeedCallback(
                    categoryDaoProvider
                )
            )
            .build()
    }

    @Provides
    fun provideRecurringItemDao(
        db: AppDatabase
    ): RecurringItemDao =
        db.recurringItemDao()

    @Provides
    fun provideBudgetDao(
        db: AppDatabase
    ): BudgetDao =
        db.budgetDao()

    @Provides
    fun provideTransactionDao(
        db: AppDatabase
    ): TransactionDao =
        db.transactionDao()

    @Provides
    fun provideCategoryDao(
        db: AppDatabase
    ): CategoryDao =
        db.categoryDao()

    @Provides
    fun provideCustomRuleDao(
        db: AppDatabase
    ): CustomRuleDao =
        db.customRuleDao()

    @Provides
    fun provideStatementSnapshotDao(
        db: AppDatabase
    ): StatementSnapshotDao =
        db.statementSnapshotDao()

    @Provides
    fun provideTransactionLinkGroupDao(
        db: AppDatabase
    ): TransactionLinkGroupDao =
        db.transactionLinkGroupDao()

    @Provides
    @Singleton
    fun provideFinancialEventAllocationDao(
        database: AppDatabase
    ): FinancialEventAllocationDao =
        database.financialEventAllocationDao()

    @Provides
    @Singleton
    fun provideGoalAllocationDao(
        database: AppDatabase
    ): GoalAllocationDao =
        database.goalAllocationDao()

    @Provides
    fun provideLoanAccountDao(
        db: AppDatabase
    ): LoanAccountDao =
        db.loanAccountDao()

    @Provides
    fun provideLoanPaymentDao(
        db: AppDatabase
    ): LoanPaymentDao =
        db.loanPaymentDao()

    @Provides
    fun providePayeeRuleDao(
        db: AppDatabase
    ): PayeeRuleDao =
        db.payeeRuleDao()
}
