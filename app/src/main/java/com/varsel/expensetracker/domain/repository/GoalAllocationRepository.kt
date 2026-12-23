package com.varsel.expensetracker.domain.repository

import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import kotlinx.coroutines.flow.Flow

interface GoalAllocationRepository {
    fun getAllAllocations(): Flow<List<GoalAllocationEntity>>
    fun getAllocationsForGoal(goalId: Long): Flow<List<GoalAllocationEntity>>
    fun getAllocationsForTransaction(transactionId: Long): Flow<List<GoalAllocationEntity>>
    fun getAllocationsForTransactions(transactionIds: List<Long>): Flow<List<GoalAllocationEntity>>
    suspend fun upsertAllocation(goalId: Long, transactionId: Long, amount: Double)
    suspend fun deleteAllocation(goalId: Long, transactionId: Long)
    suspend fun deleteAllForGoal(goalId: Long)
    suspend fun deleteAllForTransaction(transactionId: Long)
}
