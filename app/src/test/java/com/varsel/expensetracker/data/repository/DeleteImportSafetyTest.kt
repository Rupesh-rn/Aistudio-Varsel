package com.varsel.expensetracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.varsel.expensetracker.data.export.BackupRestoreEngine
import com.varsel.expensetracker.data.local.AppDatabase
import com.varsel.expensetracker.data.local.entity.LoanPaymentEntity
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity
import com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import com.varsel.expensetracker.domain.engine.AutoTransferReconciliationEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun `deleting an import clears partner transferLinkId and allows re-import to auto-link`() = runBlocking {
        val snapAId = repository.saveSnapshot(
            StatementSnapshotEntity(accountId = "acc-icici", accountLast4 = "1111", bankName = "ICICI Bank", importedAt = 1_000L)
        )
        val snapBId = repository.saveSnapshot(
            StatementSnapshotEntity(accountId = "acc-ib", accountLast4 = "2222", bankName = "Indian Bank", importedAt = 2_000L)
        )

        val txDao = db.transactionDao()
        val now = 1_700_000_000_000L
        val legAId = txDao.insertTransactionReturningId(
            TransactionEntity(
                amount = 5000.0,
                type = "EXPENSE",
                description = "Transfer to Indian Bank",
                category = "Transfer",
                dateTimestamp = now,
                referenceNumber = "423512345678",
                accountId = "acc-icici",
                accountLast4 = "1111",
                bankName = "ICICI Bank",
                statementSnapshotId = snapAId
            )
        )
        val legBId = txDao.insertTransactionReturningId(
            TransactionEntity(
                amount = 5000.0,
                type = "INCOME",
                description = "UPI/423512345678/From ICICI",
                category = "Transfer",
                dateTimestamp = now + 1000L,
                referenceNumber = "423512345678",
                accountId = "acc-ib",
                accountLast4 = "2222",
                bankName = "Indian Bank",
                statementSnapshotId = snapBId
            )
        )

        val engine = AutoTransferReconciliationEngine(txDao, db.statementSnapshotDao())
        assertEquals(1, engine.reconcileTransfers())

        val linkedA = txDao.getTransactionById(legAId)!!
        val linkedB = txDao.getTransactionById(legBId)!!
        assertNotNull(linkedA.transferLinkId)
        assertEquals(linkedA.transferLinkId, linkedB.transferLinkId)

        // Delete statement B -> leg B removed, leg A must lose its transferLinkId.
        val snapB = repository.getAllSnapshots().first { it.id == snapBId }
        repository.deleteSnapshotWithTransactions(snapB)

        assertNull(txDao.getTransactionById(legBId))
        val unlinkedA = txDao.getTransactionById(legAId)!!
        assertNull(unlinkedA.transferLinkId)

        // Re-import statement B -> auto-reconcile must link leg A and the new leg B again.
        val snapB2Id = repository.saveSnapshot(
            StatementSnapshotEntity(accountId = "acc-ib", accountLast4 = "2222", bankName = "Indian Bank", importedAt = 3_000L)
        )
        val legB2Id = txDao.insertTransactionReturningId(
            TransactionEntity(
                amount = 5000.0,
                type = "INCOME",
                description = "UPI/423512345678/From ICICI",
                category = "Transfer",
                dateTimestamp = now + 1000L,
                referenceNumber = "423512345678",
                accountId = "acc-ib",
                accountLast4 = "2222",
                bankName = "Indian Bank",
                statementSnapshotId = snapB2Id
            )
        )

        assertEquals(1, engine.reconcileTransfers())
        val relinkedA = txDao.getTransactionById(legAId)!!
        val relinkedB2 = txDao.getTransactionById(legB2Id)!!
        assertNotNull(relinkedA.transferLinkId)
        assertEquals(relinkedA.transferLinkId, relinkedB2.transferLinkId)
    }

    @Test
    fun `reconcileTransfers heals pre-existing orphaned transferLinkId and links re-imported leg`() = runBlocking {
        val txDao = db.transactionDao()
        val now = 1_700_000_000_000L
        val orphanLegAId = txDao.insertTransactionReturningId(
            TransactionEntity(
                amount = 3000.0,
                type = "EXPENSE",
                description = "Transfer to Indian Bank",
                category = "Transfer",
                dateTimestamp = now,
                referenceNumber = "998877665544",
                accountId = "acc-icici",
                accountLast4 = "1111",
                bankName = "ICICI Bank",
                role = "TRANSFER_OUT",
                transferLinkId = "stale-orphan-uuid"
            )
        )
        val reimportedLegBId = txDao.insertTransactionReturningId(
            TransactionEntity(
                amount = 3000.0,
                type = "INCOME",
                description = "UPI/998877665544/From ICICI",
                category = "Income",
                dateTimestamp = now + 5000L,
                referenceNumber = "998877665544",
                accountId = "acc-ib",
                accountLast4 = "2222",
                bankName = "Indian Bank"
            )
        )

        val engine = AutoTransferReconciliationEngine(txDao, db.statementSnapshotDao())
        assertEquals(1, engine.reconcileTransfers())

        val healedA = txDao.getTransactionById(orphanLegAId)!!
        val linkedB = txDao.getTransactionById(reimportedLegBId)!!
        assertNotNull(healedA.transferLinkId)
        assertTrue(healedA.transferLinkId != "stale-orphan-uuid")
        assertEquals(healedA.transferLinkId, linkedB.transferLinkId)
    }

    @Test
    fun `backup and restore preserves statementSnapshotId so deleting restored import deletes its rows`() = runBlocking {
        val snapId = repository.saveSnapshot(
            StatementSnapshotEntity(accountId = "acc-1", accountLast4 = "4321", bankName = "HDFC Bank", importedAt = 5_000L)
        )
        val txDao = db.transactionDao()
        txDao.insertTransactionsReturningIds(
            listOf(
                TransactionEntity(
                    amount = 750.0,
                    type = "EXPENSE",
                    description = "Imported row",
                    category = "Food",
                    dateTimestamp = 10_000L,
                    accountId = "acc-1",
                    statementSnapshotId = snapId
                ),
                TransactionEntity(
                    amount = 120.0,
                    type = "EXPENSE",
                    description = "Manual row",
                    category = "Food",
                    dateTimestamp = 10_500L,
                    accountId = "acc-1",
                    statementSnapshotId = null
                )
            )
        )

        db.payeeRuleDao().upsertRule(
            PayeeRuleEntity(
                patternKey = "q12345678@ybl",
                displayName = "Cafe Global",
                payeeType = "MERCHANT",
                updatedAt = 12_345L
            )
        )

        val backupEngine = BackupRestoreEngine(db)
        val json = backupEngine.createBackupPayload()
        assertTrue(backupEngine.restoreDatabase(json))

        val restoredRules = db.payeeRuleDao().getAllRulesList()
        assertEquals(1, restoredRules.size)
        assertEquals("q12345678@ybl", restoredRules.first().patternKey)
        assertEquals("Cafe Global", restoredRules.first().displayName)
        assertEquals("MERCHANT", restoredRules.first().payeeType)
        assertEquals(12_345L, restoredRules.first().updatedAt)

        // Older backups without payeeRules should restore cleanly without crashing.
        val legacyRoot = JSONObject(json)
        legacyRoot.getJSONObject("data").remove("payeeRules")
        legacyRoot.remove("checksum")
        assertTrue(backupEngine.restoreDatabase(legacyRoot.toString()))
        assertTrue(db.payeeRuleDao().getAllRulesList().isEmpty())

        val restoredRows = txDao.getAllTransactionsList()
        assertEquals(2, restoredRows.size)
        val restoredImported = restoredRows.first { it.description == "Imported row" }
        val restoredManual = restoredRows.first { it.description == "Manual row" }
        assertEquals(snapId, restoredImported.statementSnapshotId)
        assertNull(restoredManual.statementSnapshotId)

        val restoredSnapshot = repository.getAllSnapshots().first { it.id == snapId }
        repository.deleteSnapshotWithTransactions(restoredSnapshot)

        val afterDelete = txDao.getAllTransactionsList()
        assertEquals(1, afterDelete.size)
        assertEquals("Manual row", afterDelete.first().description)
    }
}
