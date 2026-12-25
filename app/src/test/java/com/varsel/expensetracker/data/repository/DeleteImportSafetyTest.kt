package com.varsel.expensetracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.varsel.expensetracker.data.local.AppDatabase
import com.varsel.expensetracker.data.local.entity.LoanPaymentEntity
import com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Guards against data loss when a statement import is deleted.
 *
 * A manual transaction inside the statement period must stay in the ledger.
 */
@RunWith(RobolectricTestRunner::class)
class DeleteImportSafetyTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: StatementSnapshotRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = StatementSnapshotRepositoryImpl(
            db.statementSnapshotDao(),
            db.loanPaymentDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deleting an import keeps manual transactions in the same period`() = runBlocking {
        val snapshotId = repository.saveSnapshot(
            StatementSnapshotEntity(
                accountId = "acc-1",
                accountLast4 = "1234",
                statementStartDate = 1_000L,
                statementEndDate = 2_000L,
                importedAt = 3_000L
            )
        )

        val imported = TransactionEntity(
            amount = 250.0,
            type = "EXPENSE",
            description = "Imported expense",
            category = "Food",
            dateTimestamp = 1_500L,
            accountId = "acc-1",
            statementSnapshotId = snapshotId
        )
        val manual = TransactionEntity(
            amount = 99.0,
            type = "EXPENSE",
            description = "Manual expense",
            category = "Food",
            dateTimestamp = 1_600L,
            accountId = "acc-1"
        )

        val dao = db.transactionDao()
        val ids = dao.insertTransactionsReturningIds(listOf(imported, manual))
        assertEquals(2, ids.size)

        // An EMI payment points at the imported row, like the auto-link on import.
        val loanPaymentDao = db.loanPaymentDao()
        val paymentId = loanPaymentDao.insertPayment(
            LoanPaymentEntity(
                loanId = 7L,
                paymentDateTimestamp = 1_500L,
                amount = 250.0,
                principalComponent = 200.0,
                interestComponent = 50.0,
                linkedTransactionId = ids.first()
            )
        )

        val snapshot = repository.getAllSnapshots().first { it.id == snapshotId }
        repository.deleteSnapshotWithTransactions(snapshot)

        val left = dao.getAllTransactionsList()
        assertEquals(1, left.size)
        assertEquals("Manual expense", left.first().description)
        assertTrue(dao.getAllTransactionsList().none { it.statementSnapshotId != null })

        // The EMI payment keeps its record but loses the link to the deleted row.
        val payment = loanPaymentDao.getPaymentByIdSync(paymentId)
        assertTrue(payment != null)
        assertEquals(null, payment?.linkedTransactionId)
    }
}
