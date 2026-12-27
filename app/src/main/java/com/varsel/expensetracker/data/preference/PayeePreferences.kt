package com.varsel.expensetracker.data.preference

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.varsel.expensetracker.domain.engine.MerchantPayeeEngine
import com.varsel.expensetracker.domain.engine.PayeeOverrides
import com.varsel.expensetracker.domain.engine.PayeeType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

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

@Singleton
class PayeePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) : PayeeOverrideStore {
    private val aliasesKey = stringPreferencesKey("payee_display_name_aliases_json")
    private val typeOverridesKey = stringPreferencesKey("payee_type_overrides_json")

    override val overridesFlow: Flow<PayeeOverrides> = context.payeeDataStore.data.map { prefs ->
        PayeeOverrides(
            displayNameAliases = decodeStringMap(prefs[aliasesKey]),
            typeOverrides = decodeTypeMap(prefs[typeOverridesKey])
        )
    }

    override suspend fun renamePayee(
        sourceKeys: Set<String>,
        oldDisplayName: String,
        newDisplayName: String
    ) {
        val cleanedNew = newDisplayName.trim()
        if (cleanedNew.isBlank()) return
        val oldNorm = MerchantPayeeEngine.normalizeKey(oldDisplayName)
        val newNorm = MerchantPayeeEngine.normalizeKey(cleanedNew)
        val normalizedSourceKeys = normalizeKeys(sourceKeys + oldNorm)

        context.payeeDataStore.edit { prefs ->
            val aliases = decodeStringMap(prefs[aliasesKey]).toMutableMap()
            val types = decodeTypeMap(prefs[typeOverridesKey]).toMutableMap()

            // Repoint existing aliases that pointed to oldDisplayName so prior merges remain intact.
            val oldLower = oldDisplayName.trim().lowercase(Locale.ENGLISH)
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

            prefs[aliasesKey] = encodeStringMap(aliases)
            prefs[typeOverridesKey] = encodeTypeMap(types)
        }
    }

    override suspend fun mergePayees(
        sourceKeys: Set<String>,
        sourceDisplayName: String,
        targetDisplayName: String,
        targetKeys: Set<String>
    ) {
        val cleanedTarget = targetDisplayName.trim()
        if (cleanedTarget.isBlank()) return
        val sourceNorm = MerchantPayeeEngine.normalizeKey(sourceDisplayName)
        val targetNorm = MerchantPayeeEngine.normalizeKey(cleanedTarget)
        val sourceLower = sourceDisplayName.trim().lowercase(Locale.ENGLISH)
        val allSourceKeys = normalizeKeys(sourceKeys + sourceNorm)
        val allTargetKeys = normalizeKeys(targetKeys + targetNorm)

        context.payeeDataStore.edit { prefs ->
            val aliases = decodeStringMap(prefs[aliasesKey]).toMutableMap()
            val types = decodeTypeMap(prefs[typeOverridesKey]).toMutableMap()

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

            // If target has no explicit type override, keep source's explicit type override only
            // if user had explicitly set one; otherwise let target's natural type win.
            val targetHasType = allTargetKeys.any { types.containsKey(it) }
            if (!targetHasType) {
                allSourceKeys.forEach { types.remove(it) }
            }

            prefs[aliasesKey] = encodeStringMap(aliases)
            prefs[typeOverridesKey] = encodeTypeMap(types)
        }
    }

    override suspend fun assignPayeeAliasAndType(
        patterns: Set<String>,
        displayName: String,
        type: PayeeType
    ) {
        val cleanedName = displayName.trim()
        if (cleanedName.isBlank()) return
        val nameNorm = MerchantPayeeEngine.normalizeKey(cleanedName)
        val normalizedPatterns = normalizeKeys(patterns)

        context.payeeDataStore.edit { prefs ->
            val aliases = decodeStringMap(prefs[aliasesKey]).toMutableMap()
            val types = decodeTypeMap(prefs[typeOverridesKey]).toMutableMap()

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

            prefs[aliasesKey] = encodeStringMap(aliases)
            prefs[typeOverridesKey] = encodeTypeMap(types)
        }
    }

    override suspend fun setPayeeTypeOverride(
        keys: Set<String>,
        displayName: String,
        type: PayeeType
    ) {
        if (type != PayeeType.MERCHANT && type != PayeeType.PERSON) return
        val nameNorm = MerchantPayeeEngine.normalizeKey(displayName)
        val normalizedKeys = normalizeKeys(keys + nameNorm)
        if (normalizedKeys.isEmpty()) return

        context.payeeDataStore.edit { prefs ->
            val types = decodeTypeMap(prefs[typeOverridesKey]).toMutableMap()
            normalizedKeys.forEach { key ->
                types[key] = type
            }
            prefs[typeOverridesKey] = encodeTypeMap(types)
        }
    }

    override suspend fun clearPayeeOverrides(
        keys: Set<String>,
        displayName: String
    ) {
        val nameNorm = MerchantPayeeEngine.normalizeKey(displayName)
        val nameLower = displayName.trim().lowercase(Locale.ENGLISH)
        val normalizedKeys = normalizeKeys(keys + nameNorm)

        context.payeeDataStore.edit { prefs ->
            val aliases = decodeStringMap(prefs[aliasesKey]).toMutableMap()
            val types = decodeTypeMap(prefs[typeOverridesKey]).toMutableMap()

            aliases.entries.removeAll { (k, v) ->
                k in normalizedKeys || v.trim().lowercase(Locale.ENGLISH) == nameLower
            }
            types.keys.removeAll { it in normalizedKeys }

            prefs[aliasesKey] = encodeStringMap(aliases)
            prefs[typeOverridesKey] = encodeTypeMap(types)
        }
    }

    override suspend fun restoreSnapshot(snapshot: PayeeOverrides) {
        context.payeeDataStore.edit { prefs ->
            prefs[aliasesKey] = encodeStringMap(snapshot.displayNameAliases)
            prefs[typeOverridesKey] = encodeTypeMap(snapshot.typeOverrides)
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
                    if (key.isNotBlank() && value.isNotBlank()) {
                        put(key.lowercase(Locale.ENGLISH), value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val json = JSONObject()
        map.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                json.put(k, v)
            }
        }
        return json.toString()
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
                    if (key.isNotBlank() && (type == PayeeType.MERCHANT || type == PayeeType.PERSON)) {
                        put(key.lowercase(Locale.ENGLISH), type)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeTypeMap(map: Map<String, PayeeType>): String {
        val json = JSONObject()
        map.forEach { (k, v) ->
            if (k.isNotBlank() && (v == PayeeType.MERCHANT || v == PayeeType.PERSON)) {
                json.put(k, v.name)
            }
        }
        return json.toString()
    }
}
