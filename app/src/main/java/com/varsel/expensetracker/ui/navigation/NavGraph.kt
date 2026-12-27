package com.varsel.expensetracker.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import com.varsel.expensetracker.ui.about.AboutScreen
import com.varsel.expensetracker.ui.appearance.AppearanceScreen
import com.varsel.expensetracker.ui.budget.BudgetDetailScreen
import com.varsel.expensetracker.ui.budget.BudgetHistoryScreen
import com.varsel.expensetracker.ui.budget.BudgetsOverviewScreen
import com.varsel.expensetracker.ui.category.CategoryScreen
import com.varsel.expensetracker.ui.dashboard.DashboardScreen
import com.varsel.expensetracker.ui.developer.DeveloperSettingsScreen
import com.varsel.expensetracker.ui.financialevent.FinancialEventScreen
import com.varsel.expensetracker.ui.heatmap.CalendarHeatmapScreen
import com.varsel.expensetracker.ui.import_statement.ImportScreen
import com.varsel.expensetracker.ui.loan.LoansScreen
import com.varsel.expensetracker.ui.loan.add_edit.AddEditLoanScreen
import com.varsel.expensetracker.ui.loan.detail.LoanDetailScreen
import com.varsel.expensetracker.ui.more.MoreScreen
import com.varsel.expensetracker.ui.motion.AppMotion
import com.varsel.expensetracker.ui.category.CategoryTab
import com.varsel.expensetracker.ui.quality.QualityDashboardScreen
import com.varsel.expensetracker.ui.recurring.RecurringSubscriptionsScreen
import com.varsel.expensetracker.ui.reports.ReportsScreen
import com.varsel.expensetracker.ui.settings.SettingsScreen
import com.varsel.expensetracker.ui.settings.data.DataManagementScreen
import com.varsel.expensetracker.ui.settings.general.EditHomeScreen
import com.varsel.expensetracker.ui.settings.general.GeneralSettingsScreen
import com.varsel.expensetracker.ui.settings.notification.NotificationSettingsScreen
import com.varsel.expensetracker.ui.transaction.TransactionDetailScreen
import com.varsel.expensetracker.ui.transaction.TransactionScreen

@Composable
fun NavGraph(
    navController: NavHostController,
    innerPadding: PaddingValues,
    topLevelRoutes: Set<String> = remember {
        AppDestination.bottomBarItems.map { it.route }.toSet()
    },
    onDashboardLoadingChanged: (Boolean) -> Unit = {},
    pendingQuickAddMode: com.varsel.expensetracker.ui.transaction.components.ManualEntryMode? = null,
    onConsumeQuickAddMode: () -> Unit = {}
) {

    NavHost(
        navController = navController,
        startDestination = AppDestination.Home.route,
        modifier = Modifier.padding(innerPadding),
        enterTransition = {
            val fromTab = initialState.destination.route in topLevelRoutes
            val toTab = targetState.destination.route in topLevelRoutes
            if (fromTab && toTab) {
                AppMotion.fadeThroughEnter()
            } else {
                AppMotion.sharedAxisXEnter(forward = true)
            }
        },
        exitTransition = {
            val fromTab = initialState.destination.route in topLevelRoutes
            val toTab = targetState.destination.route in topLevelRoutes
            if (fromTab && toTab) {
                AppMotion.fadeThroughExit()
            } else {
                AppMotion.sharedAxisXExit(forward = true)
            }
        },
        popEnterTransition = {
            val fromTab = initialState.destination.route in topLevelRoutes
            val toTab = targetState.destination.route in topLevelRoutes
            if (fromTab && toTab) {
                AppMotion.fadeThroughEnter()
            } else {
                AppMotion.sharedAxisXEnter(forward = false)
            }
        },
        popExitTransition = {
            val fromTab = initialState.destination.route in topLevelRoutes
            val toTab = targetState.destination.route in topLevelRoutes
            if (fromTab && toTab) {
                AppMotion.fadeThroughExit()
            } else {
                AppMotion.sharedAxisXExit(forward = false)
            }
        }
    ) {

        composable(AppDestination.Home.route) {

            DashboardScreen(
                viewModel = hiltViewModel(),
                onNavigateToAllTransactions = {
                    navController.navigate(AppDestination.Transactions.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigateToImport = {
                    navController.navigate("import_statement")
                },
                onNavigateToImportWithUri = { uri ->

    navController.currentBackStackEntry
        ?.savedStateHandle
        ?.set("import_initial_uri", uri)

    navController.navigate("import_statement")
},
                onNavigateToAnalytics = {
                    navController.navigate(AppDestination.Reports.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigateToTransactionDetail = { transactionId ->
                    navController.navigate("transaction_detail/$transactionId")
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                },
                onNavigateToLoans = {
                    navController.navigate("loans")
                },
                onNavigateToBudgets = {
                    navController.navigate(AppDestination.Budgets.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigateToRecurring = {
                    navController.navigate("recurring")
                },
                onNavigateToDataQuality = {
                    navController.navigate("data_quality")
                },
                onLoadingStateChanged = onDashboardLoadingChanged,
                pendingQuickAddMode = pendingQuickAddMode,
                onConsumeQuickAddMode = onConsumeQuickAddMode
            )
        }

        composable(AppDestination.Transactions.route) {

            TransactionScreen(
                viewModel = hiltViewModel(),
                canNavigateBack = navController.previousBackStackEntry != null,
                onBackClick = {
                    navController.popBackStack()
                },
                onTransactionClick = { transactionId ->
                    navController.navigate(
                        "transaction_detail/$transactionId"
                    )
                }
            )
        }

composable(
    route = AppDestination.TransactionDetail.route
) { backStackEntry ->

    val transactionId =

        backStackEntry
            .arguments
            ?.getString("transactionId")
            ?.toLongOrNull()
            ?: return@composable

TransactionDetailScreen(

    transactionId = transactionId,

    viewModel = hiltViewModel(),

    onBackClick = {

        navController.popBackStack()},

        onFinancialEventClick = { transactionLinkId ->

            navController.navigate(
                "financial_event/$transactionLinkId"
            )
        }

)

}

composable(
    route = "financial_event/{transactionLinkId}"
) { backStackEntry ->

    val transactionLinkId =
        backStackEntry
            .arguments
            ?.getString("transactionLinkId")
            ?: return@composable

    FinancialEventScreen(

        transactionLinkId =
            transactionLinkId,

        onBackClick = {
            navController.popBackStack()
        }
    )
}

composable(AppDestination.Budgets.route) {
    BudgetsOverviewScreen(
        viewModel = hiltViewModel(),
        onBackClick = {
            navController.popBackStack()
        },
        onNavigateToBudgetDetail = { budgetId ->
            navController.navigate("budget_detail/$budgetId")
        },
        onNavigateToBudgetHistory = { budgetId ->
            navController.navigate("budget_history/$budgetId")
        }
    )
}

composable(
    route = "budget_detail/{budgetId}?referenceTime={referenceTime}",
    arguments = listOf(
        navArgument("budgetId") {
            type = NavType.LongType
            defaultValue = 0L
        },
        navArgument("referenceTime") {
            type = NavType.LongType
            defaultValue = 0L
        }
    )
) { backStackEntry ->
    val budgetId = backStackEntry.arguments?.getLong("budgetId") ?: 0L
    val referenceTime = backStackEntry.arguments?.getLong("referenceTime") ?: 0L
    BudgetDetailScreen(
        budgetId = budgetId,
        referenceTime = if (referenceTime > 0L) referenceTime else System.currentTimeMillis(),
        viewModel = hiltViewModel(),
        onBackClick = {
            navController.popBackStack()
        },
        onNavigateToHistory = { id ->
            navController.navigate("budget_history/$id")
        },
        onTransactionClick = { txId ->
            navController.navigate("transaction_detail/$txId")
        },
        onNavigateToBudgetDetail = { targetId ->
            navController.navigate("budget_detail/$targetId")
        }
    )
}

composable(
    route = "budget_history/{budgetId}",
    arguments = listOf(
        navArgument("budgetId") {
            type = NavType.LongType
            defaultValue = 0L
        }
    )
) { backStackEntry ->
    val budgetId = backStackEntry.arguments?.getLong("budgetId") ?: 0L
    BudgetHistoryScreen(
        budgetId = budgetId,
        viewModel = hiltViewModel(),
        onBackClick = {
            navController.popBackStack()
        },
        onNavigateToPeriodDetail = { id, refTime ->
            navController.navigate("budget_detail/$id?referenceTime=$refTime")
        }
    )
}

composable(AppDestination.Reports.route) {

    ReportsScreen(
        viewModel = hiltViewModel(),

        onBackClick = {
            navController.popBackStack()
        },

        onExportClick = {
            navController.navigate("settings/data_backup")
        },

        onTransactionClick = { transactionId ->
            navController.navigate(
                "transaction_detail/$transactionId"
            )
        },

        onFinancialEventClick = { transactionLinkId ->

            navController.navigate(
                "financial_event/$transactionLinkId"
            )
        }
    )
}

        composable(AppDestination.CalendarHeatmap.route) {
            CalendarHeatmapScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onTransactionClick = { transactionId ->
                    navController.navigate("transaction_detail/$transactionId")
                }
            )
        }

        composable(AppDestination.More.route) {

            MoreScreen(
                onLoansClick = {
                    navController.navigate("loans")
                },
                onImportClick = {
                    navController.navigate("import_statement")
                },
                onBudgetsClick = {
                    navController.navigate(AppDestination.Budgets.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onReportsClick = {
                    navController.navigate(AppDestination.Reports.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onTransactionsClick = {
                    navController.navigate(AppDestination.Transactions.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onHeatmapClick = {
                    navController.navigate(AppDestination.CalendarHeatmap.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onRecurringClick = {
                    navController.navigate("recurring")
                },
                onSettingsClick = {
                    navController.navigate("settings")
                },
                onGeneralSettingsClick = {
                    navController.navigate("general_settings")
                },
                onDataQualityClick = {
                    navController.navigate("data_quality")
                }
            )
        }

        composable(AppDestination.Recurring.route) {
            RecurringSubscriptionsScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("settings") {

            SettingsScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onGeneralClick = {
                    navController.navigate("general_settings")
                },
                onCategoriesClick = {
                    navController.navigate("categories")
                },
                onLearningRulesClick = {
                    navController.navigate("categories?tab=rules")
                },
                onAppearanceClick = {
                    navController.navigate("appearance")
                },
                onDeveloperClick = {
                    navController.navigate("developer")
                },
                onAboutClick = {
                    navController.navigate("about")
                },
                onNotificationsClick = {
                    navController.navigate("settings/notifications")
                },
                onDataBackupClick = {
                    navController.navigate("settings/data_backup")
                }
            )
        }

        composable("settings/data_backup") {
            DataManagementScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("settings/notifications") {
            NotificationSettingsScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("general_settings") {
            GeneralSettingsScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onNavigateToEditHome = {
                    navController.navigate("edit_home")
                }
            )
        }

        composable("edit_home") {
            EditHomeScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("loans") {

            LoansScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onAddLoanClick = {
                    navController.navigate("add_edit_loan?loanId=0")
                },
                onLoanClick = { loanId ->
                    navController.navigate("loan_detail/$loanId")
                }
            )
        }

        composable(
            route = "loan_detail/{loanId}",
            arguments = listOf(
                navArgument("loanId") {
                    type = NavType.LongType
                    defaultValue = 0L
                }
            )
        ) { backStackEntry ->
            val loanId = backStackEntry.arguments?.getLong("loanId") ?: 0L

            LoanDetailScreen(
                loanId = loanId,
                onBackClick = {
                    navController.popBackStack()
                },
                onEditLoanClick = { editId ->
                    navController.navigate("add_edit_loan?loanId=$editId")
                }
            )
        }

        composable(
            route = "add_edit_loan?loanId={loanId}",
            arguments = listOf(
                navArgument("loanId") {
                    type = NavType.LongType
                    defaultValue = 0L
                }
            )
        ) { backStackEntry ->
            val loanId = backStackEntry.arguments?.getLong("loanId") ?: 0L

            AddEditLoanScreen(
                loanId = loanId,
                onBackClick = {
                    navController.popBackStack()
                },
                onLoanSaved = {
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = "categories?tab={tab}",
            arguments = listOf(
                navArgument("tab") {
                    type = NavType.StringType
                    defaultValue = "expenses"
                }
            )
        ) { backStackEntry ->
            val initialTab = CategoryTab.fromRouteArg(backStackEntry.arguments?.getString("tab"))
            CategoryScreen(
                viewModel = hiltViewModel(),
                initialTab = initialTab,
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("import_statement") {

    val initialUri =
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.get<Uri>("import_initial_uri")

    ImportScreen(
        initialFileUri = initialUri,
        onBackClick = {
            navController.popBackStack()
        },
        onNavigateToTransactions = {
            navController.popBackStack("import_statement", inclusive = true)
            navController.navigate(AppDestination.Transactions.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    )
        }

        composable("learning_rules") {
            CategoryScreen(
                viewModel = hiltViewModel(),
                initialTab = CategoryTab.RULES,
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("appearance") {

            AppearanceScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("developer") {

            DeveloperSettingsScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("about") {

            AboutScreen(
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable("data_quality") {
            QualityDashboardScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTransactionDetail = { transactionId ->
                    navController.navigate("transaction_detail/$transactionId")
                },
                onNavigateToLoanDetail = { loanId ->
                    navController.navigate("loan_detail/$loanId")
                },
                onNavigateToLoans = {
                    navController.navigate("loans")
                },
                onNavigateToBudgetDetail = { budgetId ->
                    navController.navigate("budget_detail/$budgetId")
                },
                onNavigateToRecurring = {
                    navController.navigate(AppDestination.Recurring.route)
                },
                onNavigateToImport = {
                    navController.navigate("import_statement")
                }
            )
        }
        
    }
}
