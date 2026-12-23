package com.varsel.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalAllocationDao {

    @Query("SELECT * FROM goal_allocations ORDER BY createdAt DESC")
    fun getAllAllocations(): Flow<List<GoalAllocationEntity>>

    @Query("SELECT * FROM goal_allocations ORDER BY createdAt DESC")
    suspend fun getAllAllocationsList(): List<GoalAllocationEntity>

    @Query("SELECT * FROM goal_allocations WHERE goalId = :goalId ORDER BY createdAt DESC")
    fun getAllocationsForGoal(goalId: Long): Flow<List<GoalAllocationEntity>>

    @Query("SELECT * FROM goal_allocations WHERE transactionId = :transactionId ORDER BY createdAt DESC")
    fun getAllocationsForTransaction(transactionId: Long): Flow<List<GoalAllocationEntity>>

    @Query("SELECT * FROM goal_allocations WHERE transactionId IN (:transactionIds) ORDER BY createdAt DESC")
    fun getAllocationsForTransactions(transactionIds: List<Long>): Flow<List<GoalAllocationEntity>>

    @Query("SELECT * FROM goal_allocations WHERE goalId = :goalId AND transactionId = :transactionId LIMIT 1")
    suspend fun getAllocation(goalId: Long, transactionId: Long): GoalAllocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocation(allocation: GoalAllocationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocations(allocations: List<GoalAllocationEntity>)

    @Query("UPDATE goal_allocations SET allocatedAmount = :amount WHERE goalId = :goalId AND transactionId = :transactionId")
    suspend fun updateAllocationAmount(goalId: Long, transactionId: Long, amount: Double)

    @Query("DELETE FROM goal_allocations WHERE goalId = :goalId AND transactionId = :transactionId")
    suspend fun deleteAllocation(goalId: Long, transactionId: Long)

    @Query("DELETE FROM goal_allocations WHERE id = :id")
    suspend fun deleteAllocationById(id: Long)

    @Query("DELETE FROM goal_allocations WHERE goalId = :goalId")
    suspend fun deleteAllForGoal(goalId: Long)

    @Query("DELETE FROM goal_allocations WHERE transactionId = :transactionId")
    suspend fun deleteAllForTransaction(transactionId: Long)

    @Query("DELETE FROM goal_allocations")
    suspend fun deleteAll()
}
