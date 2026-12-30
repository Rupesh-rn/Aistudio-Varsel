package com.varsel.expensetracker.ui.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.scale
import com.varsel.expensetracker.ui.components.AppErrorBanner
import com.varsel.expensetracker.ui.components.rememberClickBounceScale
import com.varsel.expensetracker.ui.navigation.LocalDynamicBottomBarPadding
import com.varsel.expensetracker.ui.navigation.LocalFloatingNavPadding
import com.varsel.expensetracker.ui.transaction.components.AddTransactionBottomSheet
import com.varsel.expensetracker.ui.transaction.components.ManualEntryMode
import com.varsel.expensetracker.ui.transaction.components.MonthSelector
import com.varsel.expensetracker.ui.transaction.components.MonthlySummaryCard
import com.varsel.expensetracker.ui.transaction.components.TransactionFilterBar
import com.varsel.expensetracker.ui.transaction.components.TransactionHeader
import com.varsel.expensetracker.ui.transaction.components.TransactionMonthPickerSheet
import com.varsel.expensetracker.ui.transaction.components.TransactionSearchBottomSheet
import com.varsel.expensetracker.ui.transaction.components.transactionList
import com.varsel.expensetracker.util.AppErrorMessageMapper
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TransactionScreen(
    viewModel: TransactionViewModel,
    canNavigateBack: Boolean = false,
    onBackClick: () -> Unit = {},
    onTransactionClick: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val availableAccounts by viewModel.availableAccounts.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddTransactionSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showMonthSheet by remember { mutableStateOf(false) }
    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val (monthChipScale, triggerMonthChipBounce) = rememberClickBounceScale(peakScale = 0.92f)

    BackHandler(enabled = fabMenuExpanded) {
        fabMenuExpanded = false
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

    val showScrollToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 2 && !fabMenuExpanded
        }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 24
        }
    }

    val floatingNavPadding = LocalFloatingNavPadding.current
    val dynamicBottomBarPadding = LocalDynamicBottomBarPadding.current

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = if (floatingNavPadding > 0.dp) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = dynamicBottomBarPadding)
                )
            },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = if (isScrolled) 3.dp else 0.dp,
                    shadowElevation = if (isScrolled) 2.dp else 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (canNavigateBack) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier.testTag("transaction_back_button")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                                contentDescription = "Back",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Transactions",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Text(
                                    text = "${uiState.selectedMonth?.displayName ?: "All Time"} • ${uiState.transactions.size} records",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Quick month pill opens compact calendar grid picker
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .scale(monthChipScale)
                                .clip(CircleShape)
                                .clickable {
                                    triggerMonthChipBounce()
                                    showMonthSheet = true
                                }
                                .testTag("transaction_month_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = uiState.selectedMonth?.displayName ?: "Month",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = (if (floatingNavPadding > 0.dp) floatingNavPadding else padding.calculateBottomPadding()) + 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                uiState.error?.let { currentError ->
                    item(key = "error_banner") {
                        AppErrorBanner(
                            error = currentError,
                            onDismiss = { viewModel.dismissError() },
                            onRetry = { viewModel.retryLoading() }
                        )
                    }
                }

                // 1. Improved Horizontal Scroll Month Strip for quick glance across statement months
                if (uiState.availableMonths.isNotEmpty()) {
                    item(key = "horizontal_month_selector") {
                        MonthSelector(
                            months = uiState.availableMonths,
                            selectedMonth = uiState.selectedMonth,
                            onMonthSelected = { month ->
                                viewModel.updateSelectedMonth(month)
                                coroutineScope.launch {
                                    listState.animateScrollToItem(0)
                                }
                            }
                        )
                    }
                }

                // 2. Hero Financial Summary Card
                item(key = "monthly_summary_card") {
                    MonthlySummaryCard(
                        monthTitle = uiState.selectedMonth?.displayName ?: "",
                        income = uiState.monthlyIncome,
                        expense = uiState.monthlyExpense,
                        onCreditClick = {
                            viewModel.updateFilter(TransactionFilter.Income)
                        },
                        onDebitClick = {
                            viewModel.updateFilter(TransactionFilter.Expense)
                        }
                    )
                }

                // 2. Active search chip (only displayed when a search query is active)
                if (uiState.searchQuery.isNotBlank()) {
                    item(key = "active_search_chip") {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showSearchSheet = true }
                                .testTag("active_search_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Searching \"${uiState.searchQuery}\"",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.updateSearchQuery("") },
                                    modifier = Modifier.testTag("clear_active_search_pill")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search query",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Shape-morphing M3 Expressive Filter Toggle Group
                item(key = "filter_bar") {
                    TransactionFilterBar(
                        filters = TransactionFilter.entries,
                        selectedFilter = uiState.selectedFilter,
                        onFilterSelected = viewModel::updateFilter
                    )
                }

                // 4. Section Header for Activity Records
                item(key = "transaction_header") {
                    TransactionHeader(
                        transactionCount = uiState.transactions.size
                    )
                }

                // 5. Unified Grouped Transaction Ledger
                transactionList(
                    transactions = uiState.transactions,
                    onTransactionClick = { transaction ->
                        onTransactionClick(transaction.id)
                    },
                    onResetFilter = if (uiState.searchQuery.isNotEmpty() || uiState.selectedFilter != TransactionFilter.All) {
                        {
                            viewModel.updateSearchQuery("")
                            viewModel.updateFilter(TransactionFilter.All)
                        }
                    } else null
                )
            }
        }

        // Soft backdrop scrim while FAB menu is expanded so outside tap closes it cleanly
        AnimatedVisibility(
            visible = fabMenuExpanded,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { fabMenuExpanded = false }
                    )
            )
        }

        // Scroll-to-top button + M3 Expressive FloatingActionButtonMenu anchored in thumb zone
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = dynamicBottomBarPadding + 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = showScrollToTop,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("scroll_to_top_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Scroll to top"
                    )
                }
            }

            FloatingActionButtonMenu(
                expanded = fabMenuExpanded,
                button = {
                    ToggleFloatingActionButton(
                        checked = fabMenuExpanded,
                        onCheckedChange = { fabMenuExpanded = it },
                        containerSize = ToggleFloatingActionButtonDefaults.containerSize(
                            initialSize = 48.dp,
                            finalSize = 48.dp
                        ),
                        containerCornerRadius = ToggleFloatingActionButtonDefaults.containerCornerRadius(
                            initialSize = 14.dp,
                            finalSize = 24.dp
                        ),
                        containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                            initialColor = MaterialTheme.colorScheme.primaryContainer,
                            finalColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .animateFloatingActionButton(
                                visible = true,
                                alignment = Alignment.BottomEnd
                            )
                            .testTag("transaction_fab_menu_toggle")
                    ) {
                        val rotation = checkedProgress * 45f
                        val iconTint = ToggleFloatingActionButtonDefaults.iconColor(
                            initialColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            finalColor = MaterialTheme.colorScheme.onPrimary
                        )(checkedProgress)
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = if (fabMenuExpanded) "Close actions menu" else "Open actions menu",
                            tint = iconTint,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(rotation)
                        )
                    }
                },
                modifier = Modifier.testTag("transaction_fab_menu")
            ) {
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        showMonthSheet = true
                    },
                    text = { Text("Switch Month") },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.testTag("fab_menu_month")
                )

                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        showSearchSheet = true
                    },
                    text = { Text("Search") },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.testTag("fab_menu_search")
                )

                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        showAddTransactionSheet = true
                    },
                    text = { Text("Add Entry") },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.testTag("add_transaction_fab")
                )
            }
        }
    }

    if (showSearchSheet) {
        TransactionSearchBottomSheet(
            query = uiState.searchQuery,
            selectedFilter = uiState.selectedFilter,
            matchCount = uiState.transactions.size,
            onQueryChange = viewModel::updateSearchQuery,
            onFilterSelected = viewModel::updateFilter,
            onClearAll = {
                viewModel.updateSearchQuery("")
                viewModel.updateFilter(TransactionFilter.All)
            },
            onDismiss = { showSearchSheet = false }
        )
    }

    if (showMonthSheet) {
        TransactionMonthPickerSheet(
            availableMonths = uiState.availableMonths,
            selectedMonth = uiState.selectedMonth,
            onMonthSelected = { month ->
                viewModel.updateSelectedMonth(month)
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            onDismiss = { showMonthSheet = false }
        )
    }

    if (showAddTransactionSheet) {
        AddTransactionBottomSheet(
            onDismiss = { showAddTransactionSheet = false },
            categories = categories,
            availableAccounts = availableAccounts,
            initialMode = ManualEntryMode.EXPENSE,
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
}
