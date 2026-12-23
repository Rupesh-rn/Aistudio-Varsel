package com.varsel.expensetracker.data.repository

import com.varsel.expensetracker.data.local.dao.GoalAllocationDao
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import com.varsel.expensetracker.domain.repository.GoalAllocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoalAllocationRepositoryImpl @Inject constructor(
    private val goalAllocationDao: GoalAllocationDao
) : GoalAllocationRepository {

    override fun getAllAllocations(): Flow<List<GoalAllocationEntity>> =
        goalAllocationDao.getAllAllocations()

    override fun getAllocationsForGoal(goalId: Long): Flow<List<GoalAllocationEntity>> =
        goalAllocationDao.getAllocationsForGoal(goalId)

    override fun getAllocationsForTransaction(transactionId: Long): Flow<List<GoalAllocationEntity>> =
        goalAllocationDao.getAllocationsForTransaction(transactionId)

    override fun getAllocationsForTransactions(transactionIds: List<Long>): Flow<List<GoalAllocationEntity>> =
        if (transactionIds.isEmpty()) flowOf(emptyList())
        else goalAllocationDao.getAllocationsForTransactions(transactionIds)

    override suspend fun upsertAllocation(goalId: Long, transactionId: Long, amount: Double) {
        require(amount > 0.0) { "Allocation amount must be positive" }
        val existing = goalAllocationDao.getAllocation(goalId, transactionId)
        if (existing != null) {
            goalAllocationDao.updateAllocationAmount(goalId, transactionId, amount)
        } else {
            goalAllocationDao.insertAllocation(
                GoalAllocationEntity(
                    goalId = goalId,
                    transactionId = transactionId,
                    allocatedAmount = amount,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun deleteAllocation(goalId: Long, transactionId: Long) {
        goalAllocationDao.deleteAllocation(goalId, transactionId)
    }

    override suspend fun deleteAllForGoal(goalId: Long) {
        goalAllocationDao.deleteAllForGoal(goalId)
    }

    override suspend fun deleteAllForTransaction(transactionId: Long) {
        goalAllocationDao.deleteAllForTransaction(transactionId)
    }
}
