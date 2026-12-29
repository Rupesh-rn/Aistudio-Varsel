package com.varsel.expensetracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores user-defined payee bucketing overrides in the encrypted Room database.
 *
 * - [patternKey]: lowercase normalized payee key, unmasked UPI VPA, or raw pattern.
 * - [displayName]: canonical display name override for renaming or merging (nullable).
 * - [payeeType]: explicit "MERCHANT" or "PERSON" classification override (nullable).
 * - [updatedAt]: epoch millis when the rule was last created or updated.
 */
@Entity(tableName = "payee_rules")
data class PayeeRuleEntity(
    @PrimaryKey
    @ColumnInfo(name = "patternKey")
    val patternKey: String,

    @ColumnInfo(name = "displayName")
    val displayName: String? = null,

    @ColumnInfo(name = "payeeType")
    val payeeType: String? = null,

    @ColumnInfo(name = "updatedAt")
    val updatedAt: Long = System.currentTimeMillis()
)
