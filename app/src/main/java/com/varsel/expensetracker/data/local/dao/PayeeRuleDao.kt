package com.varsel.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PayeeRuleDao {

    @Query("SELECT * FROM payee_rules ORDER BY patternKey ASC")
    fun getAllRules(): Flow<List<PayeeRuleEntity>>

    @Query("SELECT * FROM payee_rules ORDER BY patternKey ASC")
    suspend fun getAllRulesList(): List<PayeeRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: PayeeRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<PayeeRuleEntity>)

    @Query("DELETE FROM payee_rules WHERE patternKey IN (:keys)")
    suspend fun deleteByKeys(keys: Set<String>)

    @Query("DELETE FROM payee_rules")
    suspend fun deleteAll()
}
