package com.varsel.expensetracker.ui.dashboard

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varsel.expensetracker.data.preference.HomeSection
import com.varsel.expensetracker.ui.components.AppIconLoadingView
import com.varsel.expensetracker.ui.dashboard.components.BalanceCard
import com.varsel.expensetracker.ui.dashboard.components.DashboardLoanWidget
import com.varsel.expensetracker.ui.dashboard.components.DashboardRecentSection
import com.varsel.expensetracker.ui.dashboard.components.DashboardRecurringWidget
import com.varsel.expensetracker.ui.dashboard.components.DataQualityPill
import com.varsel.expensetracker.ui.dashboard.components.GreetingHeader
import com.varsel.expensetracker.ui.dashboard.components.InsightsCard
import com.varsel.expensetracker.ui.dashboard.components.QuickActionBar
import com.varsel.expensetracker.ui.model.TransactionUiModel
import com.varsel.expensetracker.ui.transaction.components.AddTransactionBottomSheet
import com.varsel.expensetracker.ui.transaction.components.ManualEntryMode
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.varsel.expensetracker.ui.components.AppErrorBanner
import com.varsel.expensetracker.ui.components.InlineErrorView
import com.varsel.expensetracker.ui.navigation.LocalDynamicBottomBarPadding
import com.varsel.expensetracker.ui.navigation.LocalFloatingNavPadding
import com.varsel.expensetracker.util.AppErrorMessageMapper
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private sealed class FeatureDialogState {
    object None : FeatureDialogState()
    data class UnderDevelopment(
        val title: String,
        val message: String,
        val icon: ImageVector
    ) : FeatureDialogState()
}

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToAllTransactions: () -> Unit,
    onNavigateToImport: () -> Unit = {},
    onNavigateToImportWithUri: (Uri) -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {},
    onNavigateToTransactionDetail: (Long) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToLoans: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToRecurring: () -> Unit = {},
    onNavigateToDataQuality: () -> Unit = {},
    onLoadingStateChanged: (Boolean) -> Unit = {},
    pendingQuickAddMode: ManualEntryMode? = null,
    onConsumeQuickAddMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val qualitySummary by viewModel.qualitySummary.collectAsStateWithLifecycle()
    val activeSections by viewModel.activeHomeSections.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val availableAccounts by viewModel.availableAccounts.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val dynamicBottomBarPadding = LocalDynamicBottomBarPadding.current

    LaunchedEffect(uiState.isLoading) {
        onLoadingStateChanged(uiState.isLoading)
    }

    LaunchedEffect(viewModel) {
        viewModel.errorEvents.collectLatest { event ->
            val message = AppErrorMessageMapper.getUserMessage(event.error)
            val action = AppErrorMessageMapper.getActionSuggestion(event.error)
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (event.retryAction != null) (action ?: "Retry") else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.retryAction?.invoke()
            }
        }
    }

    var featureDialog by remember { mutableStateOf<FeatureDialogState>(FeatureDialogState.None) }
    var showAddTransactionSheet by remember { mutableStateOf(false) }
    var manualEntryMode by remember { mutableStateOf(ManualEntryMode.EXPENSE) }

    LaunchedEffect(pendingQuickAddMode) {
        if (pendingQuickAddMode != null) {
            manualEntryMode = pendingQuickAddMode
            showAddTransactionSheet = true
            onConsumeQuickAddMode()
        }
    }

    val statementPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not support persistable permissions.
                // Continue with the temporary URI permission.
            }

            onNavigateToImportWithUri(selectedUri)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        val currentError = uiState.error
        if (uiState.isLoading) {
            AppIconLoadingView(
                title = "Varsel",
                subtitle = "Securing your offline ledger..."
            )
        } else if (currentError != null && uiState.balanceSummary.accounts.isEmpty() && uiState.recentTransactions.isEmpty()) {
            InlineErrorView(
                error = currentError,
                title = "Unable to load dashboard",
                onRetry = { viewModel.retryLoadDashboard() },
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            val floatingNavPadding = LocalFloatingNavPadding.current
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp + floatingNavPadding)
            ) {
                if (uiState.error != null) {
                    item(key = "dashboard_error_banner") {
                        AppErrorBanner(
                            error = uiState.error,
                            onDismiss = { viewModel.dismissError() },
                            onRetry = { viewModel.retryLoadDashboard() }
                        )
                    }
                }

                activeSections.forEach { sectionId ->
                    when (sectionId) {
                        HomeSection.BANNER.id -> {
                            item(key = "greeting") {
                                Column {
                                    GreetingHeader(
                                        onSettingsClick = onNavigateToSettings
                                    )
                                    val showQualityBanner = qualitySummary?.let {
                                        it.healthScore < 100 || it.hasIssues
                                    } ?: false
                                    if (showQualityBanner) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        DataQualityPill(
                                            summary = qualitySummary,
                                            onClick = onNavigateToDataQuality
                                        )
                                    }
                                }
                            }
                        }

                        HomeSection.NET_WORTH.id -> {
                            item(key = "balance_card") {
                                BalanceCard(
                                    summary = uiState.balanceSummary,
                                    isBalanceHidden = uiState.isBalanceHidden,
                                    showBreakdown = uiState.showNetWorthBreakdown,
                                    onToggleVisibility = { viewModel.toggleBalanceVisibility() }
                                )
                            }
                        }

                        HomeSection.QUICK_ACTIONS.id -> {
                            item(key = "quick_actions") {
                                QuickActionBar(
                                    onImportClick = {
                                        statementPickerLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    onAddTransactionClick = {
                                        manualEntryMode = ManualEntryMode.EXPENSE
                                        showAddTransactionSheet = true
                                    },
                                    onTransferClick = {
                                        manualEntryMode = ManualEntryMode.TRANSFER
                                        showAddTransactionSheet = true
                                    },
                                    onAnalyticsClick = onNavigateToAnalytics
                                )
                            }
                        }

                        HomeSection.INSIGHTS.id -> {
                            if (uiState.insights.isNotEmpty()) {
                                item(key = "insights") {
                                    InsightsCard(
                                        insights = uiState.insights,
                                        onIgnoreInsight = { insight ->
                                            viewModel.ignoreInsight(insight)
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Insight hidden for this month",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.restoreInsight(insight.id)
                                                }
                                            }
                                        },
                                        onNavigateToAnalytics = onNavigateToAnalytics,
                                        onNavigateToTransactions = onNavigateToAllTransactions,
                                        onNavigateToBudgets = onNavigateToBudgets,
                                        onNavigateToImport = onNavigateToImport,
                                        onNavigateToRecurring = onNavigateToRecurring
                                    )
                                }
                            }
                        }

                        HomeSection.LOANS.id -> {
                            item(key = "loans_widget") {
                                DashboardLoanWidget(
                                    loans = uiState.loans,
                                    onNavigateToLoans = onNavigateToLoans
                                )
                            }
                        }

                        HomeSection.TRANSACTIONS.id -> {
                            item(key = "recent_transactions") {
                                DashboardRecentSection(
                                    transactions = uiState.recentTransactions,
                                    onViewAll = onNavigateToAllTransactions,
                                    onTransactionClick = { transactionUiModel ->
                                        onNavigateToTransactionDetail(transactionUiModel.id)
                                    }
                                )
                            }
                        }

                        HomeSection.BUDGETS.id -> {
                            item(key = "budgets_widget") {
                                DashboardBudgetsWidget(
                                    visibleBudgets = uiState.visibleBudgets,
                                    allBudgets = uiState.allBudgets,
                                    currentSelection = uiState.homeBudgetsSelection,
                                    onSelectBudgets = { viewModel.setHomeBudgetsSelection(it) },
                                    onNavigateToBudgets = onNavigateToBudgets
                                )
                            }
                        }

                        HomeSection.RECURRING.id -> {
                            item(key = "recurring_widget") {
                                DashboardRecurringWidget(
                                    recurringItems = uiState.recurringItems,
                                    onNavigateToRecurring = onNavigateToRecurring
                                )
                            }
                        }

                        HomeSection.ACCOUNTS_LIST.id -> {
                            item(key = "accounts_widget") {
                                DashboardAccountsWidget(
                                    snapshots = uiState.balanceSummary.accounts,
                                    isBalanceHidden = uiState.isBalanceHidden
                                )
                            }
                        }

                        HomeSection.GOALS.id -> {
                            item(key = "goals_widget") {
                                DashboardGoalsWidget(
                                    visibleGoals = uiState.visibleGoals,
                                    allGoals = uiState.allGoals,
                                    currentSelection = uiState.homeGoalsSelection,
                                    onSelectGoals = { viewModel.setHomeGoalsSelection(it) },
                                    onNavigateToGoals = onNavigateToBudgets
                                )
                            }
                        }
                    }
                }
            }
        }

        // Under development feature dialog
        when (val state = featureDialog) {
            is FeatureDialogState.UnderDevelopment -> {
                AlertDialog(
                    onDismissRequest = { featureDialog = FeatureDialogState.None },
                    icon = {
                        Icon(
                            imageVector = state.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    title = {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { featureDialog = FeatureDialogState.None }
                        ) {
                            Text("Got It")
                        }
                    },
                    shape = RoundedCornerShape(20.dp)
                )
            }
            FeatureDialogState.None -> Unit
        }

        if (showAddTransactionSheet) {
            AddTransactionBottomSheet(
                onDismiss = { showAddTransactionSheet = false },
                categories = categories,
                availableAccounts = availableAccounts,
                initialMode = manualEntryMode,
                onSaveTransaction = { amount, type, desc, cat, date, ref, accId, last4, bank ->
                    viewModel.addTransaction(
                        amount = amount,
                        type = type,
                        description = desc,
                        category = cat,
                        dateTimestamp = date,
                        referenceNumber = ref,
                        accountId = accId,
                        accountLast4 = last4,
                        bankName = bank
                    )
                },
                onSaveTransfer = { amount, desc, date, fromId, fromLast4, fromBank, toId, toLast4, toBank, ref ->
                    viewModel.addTransfer(
                        amount = amount,
                        description = desc,
                        dateTimestamp = date,
                        fromAccountId = fromId,
                        fromAccountLast4 = fromLast4,
                        fromBankName = fromBank,
                        toAccountId = toId,
                        toAccountLast4 = toLast4,
                        toBankName = toBank,
                        referenceNumber = ref
                    )
                },
                onCreateCategory = { name, isIncome ->
                    viewModel.createCategory(name, isIncome)
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = dynamicBottomBarPadding + 16.dp)
        )
    }
}
