package com.varsel.expensetracker.data.preference

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.varsel.expensetracker.domain.engine.PayeeOverrides
import com.varsel.expensetracker.domain.engine.PayeeType
import kotlinx.coroutines.flow.Flow

/**
 * Legacy DataStore handle kept solely so [com.varsel.expensetracker.data.repository.PayeeRuleRepository]
 * can perform a one-time migration of pre-existing payee overrides into the Room `payee_rules` table.
 */
val Context.payeeDataStore: DataStore<Preferences> by preferencesDataStore(name = "payee_preferences")

interface PayeeOverrideStore {
    val overridesFlow: Flow<PayeeOverrides>
    suspend fun renamePayee(sourceKeys: Set<String>, oldDisplayName: String, newDisplayName: String)
    suspend fun mergePayees(sourceKeys: Set<String>, sourceDisplayName: String, targetDisplayName: String, targetKeys: Set<String>)
    suspend fun assignPayeeAliasAndType(patterns: Set<String>, displayName: String, type: PayeeType)
    suspend fun setPayeeTypeOverride(keys: Set<String>, displayName: String, type: PayeeType)
    suspend fun clearPayeeOverrides(keys: Set<String>, displayName: String)
    suspend fun restoreSnapshot(snapshot: PayeeOverrides)
}
