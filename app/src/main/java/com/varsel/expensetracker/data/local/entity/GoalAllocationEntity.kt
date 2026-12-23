package com.varsel.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Explicit manual allocation of part or all of an eligible transaction
 * (Income, Transfer Out, or Transfer In) toward a Goal (stored in budgets
 * with budgetType = "SAVINGS").
 *
 * A single transaction can split across multiple Goals, as long as total
 * allocations do not exceed abs(transaction.amount) — and across paired
 * transfer legs (same transferLinkId) do not double-count the moved funds.
 */
@Entity(
    tableName = "goal_allocations",
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["goalId"]),
        Index(value = ["transactionId"]),
        Index(value = ["goalId", "transactionId"], unique = true)
    ]
)
data class GoalAllocationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val goalId: Long,
    val transactionId: Long,
    val allocatedAmount: Double,
    val createdAt: Long = System.currentTimeMillis()
)
