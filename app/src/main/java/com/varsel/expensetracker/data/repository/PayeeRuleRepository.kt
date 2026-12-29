package com.varsel.expensetracker.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.withTransaction
import com.varsel.expensetracker.data.local.AppDatabase
import com.varsel.expensetracker.data.local.dao.PayeeRuleDao
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity
import com.varsel.expensetracker.data.preference.PayeeOverrideStore
import com.varsel.expensetracker.data.preference.payeeDataStore
import com.varsel.expensetracker.domain.engine.MerchantPayeeEngine
import com.varsel.expensetracker.domain.engine.PayeeOverrides
import com.varsel.expensetracker.domain.engine.PayeeType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room-backed store for payee aliases, merges, and Merchant/People overrides.
 *
 * All mutations execute atomically inside the encrypted [AppDatabase] and are included
 * automatically in full database backups. On first access, any pre-existing records from
 * the legacy `payee_preferences` DataStore are migrated into `payee_rules` once.
 */
@Singleton
class PayeeRuleRepository @Inject constructor(
    private val database: AppDatabase,
    private val payeeRuleDao: PayeeRuleDao,
    @ApplicationContext private val context: Context
) : PayeeOverrideStore {

    private val legacyAliasesKey = stringPreferencesKey("payee_display_name_aliases_json")
    private val legacyTypeOverridesKey = stringPreferencesKey("payee_type_overrides_json")
    private val migrationMutex = Mutex()

    @Volatile
    private var legacyMigrationDone = false

    override val overridesFlow: Flow<PayeeOverrides> = flow {
        migrateLegacyDataStoreIfNeeded()
        emitAll(
            payeeRuleDao.getAllRules().map { entities ->
                entities.toPayeeOverrides()
            }
        )
    }

    override suspend fun renamePayee(
        sourceKeys: Set<String>,
        oldDisplayName: String,
        newDisplayName: String
    ) = withContext(Dispatchers.IO) {
        val cleanedNew = newDisplayName.trim()
        if (cleanedNew.isBlank()) return@withContext
        migrateLegacyDataStoreIfNeeded()

        val oldNorm = MerchantPayeeEngine.normalizeKey(oldDisplayName)
        val newNorm = MerchantPayeeEngine.normalizeKey(cleanedNew)
        val oldLower = oldDisplayName.trim().lowercase(Locale.ENGLISH)
        val normalizedSourceKeys = normalizeKeys(sourceKeys + oldNorm)

        database.withTransaction {
            val current = payeeRuleDao.getAllRulesList().toPayeeOverrides()
            val aliases = current.displayNameAliases.toMutableMap()
            val types = current.typeOverrides.toMutableMap()

            // Repoint existing aliases that pointed to oldDisplayName so prior merges remain intact.
            aliases.entries.toList().forEach { (k, v) ->
                if (v.trim().lowercase(Locale.ENGLISH) == oldLower) {
                    aliases[k] = cleanedNew
                }
            }
            normalizedSourceKeys.forEach { key ->
                aliases[key] = cleanedNew
            }

            // Preserve any explicit type override under the new display name key as well.
            val existingType = normalizedSourceKeys.firstNotNullOfOrNull { types[it] }
                ?: types[oldNorm]
            if (existingType != null && newNorm.isNotBlank()) {
                types[newNorm] = existingType
            }

            replaceAllInsideTransaction(PayeeOverrides(aliases, types))
        }
    }

    override suspend fun mergePayees(
        sourceKeys: Set<String>,
        sourceDisplayName: String,
        targetDisplayName: String,
        targetKeys: Set<String>
    ) = withContext(Dispatchers.IO) {
        val cleanedTarget = targetDisplayName.trim()
        if (cleanedTarget.isBlank()) return@withContext
        migrateLegacyDataStoreIfNeeded()

        val sourceNorm = MerchantPayeeEngine.normalizeKey(sourceDisplayName)
        val targetNorm = MerchantPayeeEngine.normalizeKey(cleanedTarget)
        val sourceLower = sourceDisplayName.trim().lowercase(Locale.ENGLISH)
        val allSourceKeys = normalizeKeys(sourceKeys + sourceNorm)
        val allTargetKeys = normalizeKeys(targetKeys + targetNorm)

        database.withTransaction {
            val current = payeeRuleDao.getAllRulesList().toPayeeOverrides()
            val aliases = current.displayNameAliases.toMutableMap()
            val types = current.typeOverrides.toMutableMap()

            // Keep transitive merges pointing at the target display name.
            aliases.entries.toList().forEach { (k, v) ->
                if (v.trim().lowercase(Locale.ENGLISH) == sourceLower) {
                    aliases[k] = cleanedTarget
                }
            }
            allSourceKeys.forEach { key ->
                aliases[key] = cleanedTarget
            }
            // Pin target keys too if target had a custom rename so clustering is deterministic.
            if (allTargetKeys.any { aliases.containsKey(it) }) {
                allTargetKeys.forEach { key ->
                    aliases[key] = cleanedTarget
                }
            }

            // If target has no explicit type override, let target's natural type win.
            val targetHasType = allTargetKeys.any { types.containsKey(it) }
            if (!targetHasType) {
                allSourceKeys.forEach { types.remove(it) }
            }

            replaceAllInsideTransaction(PayeeOverrides(aliases, types))
        }
    }

    override suspend fun assignPayeeAliasAndType(
        patterns: Set<String>,
        displayName: String,
        type: PayeeType
    ) = withContext(Dispatchers.IO) {
        val cleanedName = displayName.trim()
        if (cleanedName.isBlank()) return@withContext
        migrateLegacyDataStoreIfNeeded()

        val nameNorm = MerchantPayeeEngine.normalizeKey(cleanedName)
        val normalizedPatterns = normalizeKeys(patterns)

        database.withTransaction {
            val current = payeeRuleDao.getAllRulesList().toPayeeOverrides()
            val aliases = current.displayNameAliases.toMutableMap()
            val types = current.typeOverrides.toMutableMap()

            normalizedPatterns.forEach { key ->
                aliases[key] = cleanedName
            }
            if (type == PayeeType.MERCHANT || type == PayeeType.PERSON) {
                normalizedPatterns.forEach { key ->
                    types[key] = type
                }
                if (nameNorm.isNotBlank()) {
                    types[nameNorm] = type
                }
            }

            replaceAllInsideTransaction(PayeeOverrides(aliases, types))
        }
    }

    override suspend fun setPayeeTypeOverride(
        keys: Set<String>,
        displayName: String,
        type: PayeeType
    ) = withContext(Dispatchers.IO) {
        if (type != PayeeType.MERCHANT && type != PayeeType.PERSON) return@withContext
        migrateLegacyDataStoreIfNeeded()

        val nameNorm = MerchantPayeeEngine.normalizeKey(displayName)
        val normalizedKeys = normalizeKeys(keys + nameNorm)
        if (normalizedKeys.isEmpty()) return@withContext

        database.withTransaction {
            val current = payeeRuleDao.getAllRulesList().toPayeeOverrides()
            val types = current.typeOverrides.toMutableMap()
            normalizedKeys.forEach { key ->
                types[key] = type
            }
            replaceAllInsideTransaction(PayeeOverrides(current.displayNameAliases, types))
        }
    }

    override suspend fun clearPayeeOverrides(
        keys: Set<String>,
        displayName: String
    ) = withContext(Dispatchers.IO) {
        migrateLegacyDataStoreIfNeeded()

        val nameNorm = MerchantPayeeEngine.normalizeKey(displayName)
        val nameLower = displayName.trim().lowercase(Locale.ENGLISH)
        val normalizedKeys = normalizeKeys(keys + nameNorm)

        database.withTransaction {
            val current = payeeRuleDao.getAllRulesList().toPayeeOverrides()
            val aliases = current.displayNameAliases.toMutableMap()
            val types = current.typeOverrides.toMutableMap()

            aliases.entries.removeAll { (k, v) ->
                k in normalizedKeys || v.trim().lowercase(Locale.ENGLISH) == nameLower
            }
            types.keys.removeAll { it in normalizedKeys }

            replaceAllInsideTransaction(PayeeOverrides(aliases, types))
        }
    }

    override suspend fun restoreSnapshot(snapshot: PayeeOverrides) = withContext(Dispatchers.IO) {
        migrateLegacyDataStoreIfNeeded()
        database.withTransaction {
            replaceAllInsideTransaction(snapshot)
        }
    }

    private suspend fun replaceAllInsideTransaction(overrides: PayeeOverrides) {
        val entities = overrides.toEntities(now = System.currentTimeMillis())
        payeeRuleDao.deleteAll()
        if (entities.isNotEmpty()) {
            payeeRuleDao.upsertRules(entities)
        }
    }

    private suspend fun migrateLegacyDataStoreIfNeeded() {
        if (legacyMigrationDone) return
        migrationMutex.withLock {
            if (legacyMigrationDone) return
            try {
                val legacyPrefs = context.payeeDataStore.data.first()
                val legacyAliases = decodeStringMap(legacyPrefs[legacyAliasesKey])
                val legacyTypes = decodeTypeMap(legacyPrefs[legacyTypeOverridesKey])
                if (legacyAliases.isNotEmpty() || legacyTypes.isNotEmpty()) {
                    database.withTransaction {
                        if (payeeRuleDao.getAllRulesList().isEmpty()) {
                            val entities = PayeeOverrides(
                                displayNameAliases = legacyAliases,
                                typeOverrides = legacyTypes
                            ).toEntities(now = System.currentTimeMillis())
                            if (entities.isNotEmpty()) {
                                payeeRuleDao.upsertRules(entities)
                            }
                        }
                    }
                    context.payeeDataStore.edit { prefs ->
                        prefs.remove(legacyAliasesKey)
                        prefs.remove(legacyTypeOverridesKey)
                    }
                }
            } finally {
                legacyMigrationDone = true
            }
        }
    }

    private fun normalizeKeys(keys: Set<String>): Set<String> {
        return keys
            .map { it.trim().lowercase(Locale.ENGLISH) }
            .filter { it.isNotBlank() && it != "__unrecognized__" }
            .toSet()
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                val iter = json.keys()
                while (iter.hasNext()) {
                    val key = iter.next()
                    val value = json.optString(key, "").trim()
                    val cleanKey = key.trim().lowercase(Locale.ENGLISH)
                    if (cleanKey.isNotBlank() && value.isNotBlank()) {
                        put(cleanKey, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun decodeTypeMap(raw: String?): Map<String, PayeeType> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                val iter = json.keys()
                while (iter.hasNext()) {
                    val key = iter.next()
                    val value = json.optString(key, "")
                    val type = runCatching { PayeeType.valueOf(value) }.getOrNull()
                    val cleanKey = key.trim().lowercase(Locale.ENGLISH)
                    if (cleanKey.isNotBlank() && (type == PayeeType.MERCHANT || type == PayeeType.PERSON)) {
                        put(cleanKey, type)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    companion object {
        fun List<PayeeRuleEntity>.toPayeeOverrides(): PayeeOverrides {
            val aliases = mutableMapOf<String, String>()
            val types = mutableMapOf<String, PayeeType>()
            for (entity in this) {
                val cleanKey = entity.patternKey.trim().lowercase(Locale.ENGLISH)
                if (cleanKey.isBlank() || cleanKey == "__unrecognized__") continue
                entity.displayName?.trim()?.takeIf { it.isNotBlank() }?.let {
                    aliases[cleanKey] = it
                }
                entity.payeeType?.let { rawType ->
                    val parsed = runCatching { PayeeType.valueOf(rawType) }.getOrNull()
                    if (parsed == PayeeType.MERCHANT || parsed == PayeeType.PERSON) {
                        types[cleanKey] = parsed
                    }
                }
            }
            return PayeeOverrides(
                displayNameAliases = aliases,
                typeOverrides = types
            )
        }

        fun PayeeOverrides.toEntities(now: Long = System.currentTimeMillis()): List<PayeeRuleEntity> {
            val cleanAliases = displayNameAliases.entries
                .mapNotNull { (k, v) ->
                    val ck = k.trim().lowercase(Locale.ENGLISH)
                    val cv = v.trim()
                    if (ck.isNotBlank() && ck != "__unrecognized__" && cv.isNotBlank()) ck to cv else null
                }
                .toMap()
            val cleanTypes = typeOverrides.entries
                .mapNotNull { (k, v) ->
                    val ck = k.trim().lowercase(Locale.ENGLISH)
                    if (ck.isNotBlank() && ck != "__unrecognized__" && (v == PayeeType.MERCHANT || v == PayeeType.PERSON)) {
                        ck to v.name
                    } else {
                        null
                    }
                }
                .toMap()
            val allKeys = (cleanAliases.keys + cleanTypes.keys).sorted()
            return allKeys.map { key ->
                PayeeRuleEntity(
                    patternKey = key,
                    displayName = cleanAliases[key],
                    payeeType = cleanTypes[key],
                    updatedAt = now
                )
            }
        }
    }
}
