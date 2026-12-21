package com.varsel.expensetracker.data.preference

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private const val GENERAL_SETTINGS_DATASTORE = "general_settings_prefs"

val Context.generalDataStore by preferencesDataStore(
    name = GENERAL_SETTINGS_DATASTORE
)

enum class BiometricTimeout(val label: String, val timeoutMillis: Long) {
    OFF("Off", -1L),
    IMMEDIATELY("Immediately", 0L),
    AFTER_1_MIN("After 1 Minute", 60_000L),
    AFTER_5_MIN("After 5 Minutes", 300_000L),
    AFTER_15_MIN("After 15 Minutes", 900_000L),
    AFTER_30_MIN("After 30 Minutes", 1_800_000L);

    companion object {
        fun fromName(name: String?): BiometricTimeout {
            return entries.firstOrNull { it.name == name } ?: OFF
        }
    }
}

enum class HomeSection(val id: String, val displayName: String, val description: String) {
    BANNER("BANNER", "Homepage Banner", "Greeting and financial status banner"),
    NET_WORTH("NET_WORTH", "Net Worth", "Overall net worth and balance card"),
    ACCOUNTS_LIST("ACCOUNTS_LIST", "Accounts List", "Overview of linked bank, cash and card accounts"),
    QUICK_ACTIONS("QUICK_ACTIONS", "Quick Actions", "Import, manual entry and analytics shortcuts"),
    TRANSACTIONS("TRANSACTIONS", "Transactions List", "Recent transaction history with quick view"),
    INSIGHTS("INSIGHTS", "Actionable Insights", "Smart spending flags and advisory tips"),
    LOANS("LOANS", "Loans & Liabilities", "Active loans and upcoming EMI schedule"),
    BUDGETS("BUDGETS", "Budgets", "Monthly category and total spending caps progress"),
    RECURRING("RECURRING", "Recurring & Subscriptions", "Upcoming subscriptions, bills, and recurring income"),
    GOALS("GOALS", "Goals", "Savings targets and milestones tracker");

    companion object {
        val DEFAULT_ACTIVE = listOf(
            BANNER.id,
            NET_WORTH.id,
            ACCOUNTS_LIST.id,
            QUICK_ACTIONS.id,
            INSIGHTS.id,
            LOANS.id,
            TRANSACTIONS.id
        )

        val ALL_SECTIONS = entries.map { it.id }

        fun findById(id: String): HomeSection? {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
    }
}

data class GeneralConfig(
    val biometricTimeout: BiometricTimeout = BiometricTimeout.OFF,
    val lastActiveTimestamp: Long = 0L,
    val activeHomeSections: List<String> = HomeSection.DEFAULT_ACTIVE,
    val navigationTabs: List<String> = listOf("home", "transactions", "reports", "more"),
    val floatingNavBar: Boolean = false,
    val showNavLabels: Boolean = true,
    val netWorthWidgetPeriod: String = "All Time",
    val budgetWidgetCategory: String = "Food",
    val homeBudgetsSelection: String = "ALL",
    val homeGoalsSelection: String = "ALL",
    val primaryAccount: String = "First Select",
    val pinnedAccounts: List<String> = emptyList(),
    val showNetWorthBreakdown: Boolean = true,
    val homeTransactionsCount: Int = 5,
    val homeTransactionsFilter: String = "ALL",
    val homeBannerShowGreeting: Boolean = true,
    val homeBannerShowStatus: Boolean = true,
    val homeLoansFilter: String = "ALL",
    val hideBalance: Boolean = false
)

object GeneralPreferenceKeys {
    val BIOMETRIC_TIMEOUT = stringPreferencesKey("biometric_timeout")
    val LAST_ACTIVE_TIMESTAMP = longPreferencesKey("last_active_timestamp")
    val ACTIVE_HOME_SECTIONS = stringPreferencesKey("active_home_sections")
    val NAVIGATION_TABS = stringPreferencesKey("navigation_tabs")
    val FLOATING_NAV_BAR = booleanPreferencesKey("floating_nav_bar")
    val SHOW_NAV_LABELS = booleanPreferencesKey("show_nav_labels")
    val NET_WORTH_WIDGET_PERIOD = stringPreferencesKey("net_worth_widget_period")
    val BUDGET_WIDGET_CATEGORY = stringPreferencesKey("budget_widget_category")
    val HOME_BUDGETS_SELECTION = stringPreferencesKey("home_budgets_selection")
    val HOME_GOALS_SELECTION = stringPreferencesKey("home_goals_selection")
    val PRIMARY_ACCOUNT = stringPreferencesKey("primary_account")
    val PINNED_ACCOUNTS = stringPreferencesKey("pinned_accounts")
    val SHOW_NET_WORTH_BREAKDOWN = booleanPreferencesKey("show_net_worth_breakdown")
    val HOME_TRANSACTIONS_COUNT = androidx.datastore.preferences.core.intPreferencesKey("home_transactions_count")
    val HOME_TRANSACTIONS_FILTER = stringPreferencesKey("home_transactions_filter")
    val HOME_BANNER_SHOW_GREETING = booleanPreferencesKey("home_banner_show_greeting")
    val HOME_BANNER_SHOW_STATUS = booleanPreferencesKey("home_banner_show_status")
    val HOME_LOANS_FILTER = stringPreferencesKey("home_loans_filter")
    val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
}

@Singleton
class GeneralPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun getBiometricTimeoutSync(): BiometricTimeout {
        val prefs = context.getSharedPreferences("security_fast_prefs", Context.MODE_PRIVATE)
        val name = prefs.getString("biometric_timeout", null)
        return if (name != null) {
            BiometricTimeout.fromName(name)
        } else {
            BiometricTimeout.OFF
        }
    }

    val generalConfig: Flow<GeneralConfig> = context.generalDataStore.data.map { prefs ->
        val timeoutStr = prefs[GeneralPreferenceKeys.BIOMETRIC_TIMEOUT] ?: BiometricTimeout.OFF.name
        val timeout = BiometricTimeout.fromName(timeoutStr)
        // Keep fast prefs in sync
        context.getSharedPreferences("security_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("biometric_timeout", timeout.name)
            .apply()

        val lastActive = prefs[GeneralPreferenceKeys.LAST_ACTIVE_TIMESTAMP] ?: 0L

        val sectionsRaw = prefs[GeneralPreferenceKeys.ACTIVE_HOME_SECTIONS]
        val activeSections = if (!sectionsRaw.isNullOrBlank()) {
            sectionsRaw.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && HomeSection.findById(it) != null }
        } else {
            HomeSection.DEFAULT_ACTIVE
        }

        val navTabsRaw = prefs[GeneralPreferenceKeys.NAVIGATION_TABS]
        val navTabs = if (!navTabsRaw.isNullOrBlank()) {
            navTabsRaw.split(",").filter { it.isNotBlank() }.take(4)
        } else {
            listOf("home", "transactions", "reports", "more")
        }

        val floatingBar = prefs[GeneralPreferenceKeys.FLOATING_NAV_BAR] ?: false
        val showLabels = prefs[GeneralPreferenceKeys.SHOW_NAV_LABELS] ?: true
        val nwPeriod = prefs[GeneralPreferenceKeys.NET_WORTH_WIDGET_PERIOD] ?: "All Time"
        val budgetCat = prefs[GeneralPreferenceKeys.BUDGET_WIDGET_CATEGORY] ?: "Food"
        val homeBudgets = prefs[GeneralPreferenceKeys.HOME_BUDGETS_SELECTION] ?: "ALL"
        val homeGoals = prefs[GeneralPreferenceKeys.HOME_GOALS_SELECTION] ?: "ALL"
        val legacyPrimaryAccounts = setOf(
    "IC",
    "IC Credit",
    "IC Credit card",
    "HD",
    "SBI",
    "SC"
)

val savedPrimaryAccount =
    prefs[GeneralPreferenceKeys.PRIMARY_ACCOUNT] ?: "First Select"

val primaryAcc =
    if (legacyPrimaryAccounts.any {
            it.equals(savedPrimaryAccount, ignoreCase = true)
        }
    ) {
        "First Select"
    } else {
        savedPrimaryAccount
    }
        val pinnedAccsRaw = prefs[GeneralPreferenceKeys.PINNED_ACCOUNTS]
        val legacyHardcodedAccounts = setOf(
    "IC",
    "IC Credit",
    "IC Credit card",
    "HD",
    "SBI",
    "SC"
)

val pinnedAccs = if (!pinnedAccsRaw.isNullOrBlank()) {
    pinnedAccsRaw
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .filterNot { account ->
            legacyHardcodedAccounts.any {
                it.equals(account, ignoreCase = true)
            }
        }
} else {
    emptyList()
}
        val showNwBreakdown = prefs[GeneralPreferenceKeys.SHOW_NET_WORTH_BREAKDOWN] ?: true
        val txnCount = prefs[GeneralPreferenceKeys.HOME_TRANSACTIONS_COUNT] ?: 5
        val txnFilter = prefs[GeneralPreferenceKeys.HOME_TRANSACTIONS_FILTER] ?: "ALL"
        val bannerGreeting = prefs[GeneralPreferenceKeys.HOME_BANNER_SHOW_GREETING] ?: true
        val bannerStatus = prefs[GeneralPreferenceKeys.HOME_BANNER_SHOW_STATUS] ?: true
        val loansFilter = prefs[GeneralPreferenceKeys.HOME_LOANS_FILTER] ?: "ALL"
        val hideBalance = prefs[GeneralPreferenceKeys.HIDE_BALANCE] ?: false

        GeneralConfig(
            biometricTimeout = timeout,
            lastActiveTimestamp = lastActive,
            activeHomeSections = activeSections,
            navigationTabs = if (navTabs.size == 4) navTabs else listOf("home", "transactions", "reports", "more"),
            floatingNavBar = floatingBar,
            showNavLabels = showLabels,
            netWorthWidgetPeriod = nwPeriod,
            budgetWidgetCategory = budgetCat,
            homeBudgetsSelection = homeBudgets,
            homeGoalsSelection = homeGoals,
            primaryAccount = primaryAcc,
            pinnedAccounts = pinnedAccs,
            showNetWorthBreakdown = showNwBreakdown,
            homeTransactionsCount = txnCount,
            homeTransactionsFilter = txnFilter,
            homeBannerShowGreeting = bannerGreeting,
            homeBannerShowStatus = bannerStatus,
            homeLoansFilter = loansFilter,
            hideBalance = hideBalance
        )
    }

    suspend fun setBiometricTimeout(timeout: BiometricTimeout) {
        context.getSharedPreferences("security_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("biometric_timeout", timeout.name)
            .apply()
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.BIOMETRIC_TIMEOUT] = timeout.name
        }
    }

    suspend fun updateLastActiveTimestamp(timestamp: Long = System.currentTimeMillis()) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.LAST_ACTIVE_TIMESTAMP] = timestamp
        }
    }

    suspend fun setActiveHomeSections(sections: List<String>) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.ACTIVE_HOME_SECTIONS] = sections.joinToString(",")
        }
    }

    suspend fun setNavigationTabs(tabs: List<String>) {
        // Enforce exactly 4 items
        val validTabs = tabs.distinct().take(4)
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.NAVIGATION_TABS] = validTabs.joinToString(",")
        }
    }

    suspend fun setFloatingNavBar(enabled: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.FLOATING_NAV_BAR] = enabled
        }
    }

    suspend fun setShowNavLabels(enabled: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.SHOW_NAV_LABELS] = enabled
        }
    }

    suspend fun setNetWorthWidgetPeriod(period: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.NET_WORTH_WIDGET_PERIOD] = period
        }
    }

    suspend fun setBudgetWidgetCategory(category: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.BUDGET_WIDGET_CATEGORY] = category
        }
    }

    suspend fun setHomeBudgetsSelection(selection: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_BUDGETS_SELECTION] = selection
        }
    }

    suspend fun setHomeGoalsSelection(selection: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_GOALS_SELECTION] = selection
        }
    }

    suspend fun setPrimaryAccount(account: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.PRIMARY_ACCOUNT] = account
        }
    }

    suspend fun setPinnedAccounts(accounts: List<String>) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.PINNED_ACCOUNTS] = accounts.joinToString(",")
        }
    }

    suspend fun setShowNetWorthBreakdown(show: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.SHOW_NET_WORTH_BREAKDOWN] = show
        }
    }

    suspend fun setHomeTransactionsCount(count: Int) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_TRANSACTIONS_COUNT] = count
        }
    }

    suspend fun setHomeTransactionsFilter(filter: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_TRANSACTIONS_FILTER] = filter
        }
    }

    suspend fun setHomeBannerShowGreeting(show: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_BANNER_SHOW_GREETING] = show
        }
    }

    suspend fun setHomeBannerShowStatus(show: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_BANNER_SHOW_STATUS] = show
        }
    }

    suspend fun setHomeLoansFilter(filter: String) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HOME_LOANS_FILTER] = filter
        }
    }

    suspend fun setHideBalance(hidden: Boolean) {
        context.generalDataStore.edit { prefs ->
            prefs[GeneralPreferenceKeys.HIDE_BALANCE] = hidden
        }
    }
}
