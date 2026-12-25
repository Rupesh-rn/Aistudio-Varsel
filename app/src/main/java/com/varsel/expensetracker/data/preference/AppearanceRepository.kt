package com.varsel.expensetracker.data.preference

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.varsel.expensetracker.domain.engine.DismissedInsightRecord
import com.varsel.expensetracker.domain.engine.InsightDismissalEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class AppearanceConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentScheme: AccentScheme = AccentScheme.EMERALD,
    val amoledDark: Boolean = false,
    val actionableInsights: Boolean = true,
    val dismissedInsightsJson: String = ""
)

@Singleton
class AppearanceRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    val appearanceConfig: Flow<AppearanceConfig> = context.appearanceDataStore.data.map { prefs ->
        val modeStr = prefs[AppearancePreferenceKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(modeStr) }.getOrDefault(ThemeMode.SYSTEM)

        val dynamicColor = prefs[AppearancePreferenceKeys.DYNAMIC_COLOR] ?: true

        val schemeStr = prefs[AppearancePreferenceKeys.ACCENT_SCHEME] ?: AccentScheme.EMERALD.name
        val accentScheme = runCatching { AccentScheme.valueOf(schemeStr) }.getOrDefault(AccentScheme.EMERALD)

        val amoledDark = prefs[AppearancePreferenceKeys.AMOLED_DARK] ?: false

        val actionableInsights = prefs[AppearancePreferenceKeys.ACTIONABLE_INSIGHTS] ?: true

        val dismissedInsightsJson = prefs[AppearancePreferenceKeys.DISMISSED_INSIGHTS] ?: ""

        AppearanceConfig(
            themeMode = themeMode,
            dynamicColor = dynamicColor,
            accentScheme = accentScheme,
            amoledDark = amoledDark,
            actionableInsights = actionableInsights,
            dismissedInsightsJson = dismissedInsightsJson
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appearanceDataStore.edit { prefs ->
            prefs[AppearancePreferenceKeys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.appearanceDataStore.edit { prefs ->
            prefs[AppearancePreferenceKeys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setAccentScheme(scheme: AccentScheme) {
        context.appearanceDataStore.edit { prefs ->
            prefs[AppearancePreferenceKeys.ACCENT_SCHEME] = scheme.name
        }
    }

    suspend fun setAmoledDark(enabled: Boolean) {
        context.appearanceDataStore.edit { prefs ->
            prefs[AppearancePreferenceKeys.AMOLED_DARK] = enabled
        }
    }

    suspend fun setActionableInsights(enabled: Boolean) {
        context.appearanceDataStore.edit { prefs ->
            prefs[AppearancePreferenceKeys.ACTIONABLE_INSIGHTS] = enabled
        }
    }

    suspend fun dismissInsight(
        insightId: String,
        monthKey: String,
        severityValue: Double?
    ) {
        context.appearanceDataStore.edit { prefs ->
            val current = InsightDismissalEngine.deserialize(
                raw = prefs[AppearancePreferenceKeys.DISMISSED_INSIGHTS],
                currentMonthKey = monthKey
            ).toMutableMap()
            current[insightId] = DismissedInsightRecord(
                monthKey = monthKey,
                severityValue = severityValue
            )
            prefs[AppearancePreferenceKeys.DISMISSED_INSIGHTS] =
                InsightDismissalEngine.serialize(current, monthKey)
        }
    }

    suspend fun restoreInsight(insightId: String, monthKey: String) {
        context.appearanceDataStore.edit { prefs ->
            val current = InsightDismissalEngine.deserialize(
                raw = prefs[AppearancePreferenceKeys.DISMISSED_INSIGHTS],
                currentMonthKey = monthKey
            ).toMutableMap()
            current.remove(insightId)
            prefs[AppearancePreferenceKeys.DISMISSED_INSIGHTS] =
                InsightDismissalEngine.serialize(current, monthKey)
        }
    }
}
