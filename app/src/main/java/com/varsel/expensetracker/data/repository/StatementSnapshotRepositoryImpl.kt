package com.varsel.expensetracker.data.repository

import com.varsel.expensetracker.data.local.dao.LoanPaymentDao
import com.varsel.expensetracker.data.local.dao.StatementSnapshotDao
import com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity
import com.varsel.expensetracker.domain.repository.StatementSnapshotRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class StatementSnapshotRepositoryImpl @Inject constructor(
    private val statementSnapshotDao: StatementSnapshotDao,
    private val loanPaymentDao: LoanPaymentDao
) : StatementSnapshotRepository {

    override suspend fun saveSnapshot(
        snapshot: StatementSnapshotEntity
    ): Long {
        return statementSnapshotDao.insertSnapshot(snapshot)
    }

    override suspend fun getLatestSnapshot(
        accountId: String
    ): StatementSnapshotEntity? {
        return statementSnapshotDao.getLatestSnapshot(accountId)
    }

    override suspend fun getAllSnapshots():
        List<StatementSnapshotEntity> {
        return statementSnapshotDao.getAllSnapshots()
    }

    override fun observeAllSnapshots(): Flow<List<StatementSnapshotEntity>> {
        return statementSnapshotDao.observeAllSnapshots()
    }

    override suspend fun deleteSnapshot(snapshotId: Long) {
        statementSnapshotDao.deleteSnapshotById(snapshotId)
    }

    /**
     * Deletes the snapshot and only the transactions that this import created.
     *
     * Transactions that the user entered by hand have no snapshot id, so they
     * stay in the ledger even when their date falls inside the statement period.
     *
     * Loan payment links and transfer partner links pointing at these rows are
     * cleared first, so surviving records don't keep dangling links and transfer
     * legs can be auto-linked again if the statement is re-imported.
     */
    override suspend fun deleteSnapshotWithTransactions(snapshot: StatementSnapshotEntity) {
        loanPaymentDao.clearLinksForSnapshot(snapshot.id)
        statementSnapshotDao.clearTransferLinksForSnapshot(snapshot.id)
        statementSnapshotDao.deleteTransactionsForSnapshot(snapshot.id)
        statementSnapshotDao.deleteSnapshotById(snapshot.id)
    }
}
