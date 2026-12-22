package com.varsel.expensetracker.ui.budget

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.budget.components.AddEditBudgetBottomSheet
import com.varsel.expensetracker.ui.budget.components.BudgetCircularGauge
import com.varsel.expensetracker.ui.budget.components.BudgetProgressTrack
import com.varsel.expensetracker.ui.budget.components.DailySpendingChart
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDetailScreen(
    budgetId: Long,
    referenceTime: Long = System.currentTimeMillis(),
    viewModel: BudgetViewModel,
    onBackClick: () -> Unit,
    onNavigateToHistory: (Long) -> Unit,
    onTransactionClick: (Long) -> Unit,
    onNavigateToBudgetDetail: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val detailFlow = remember(budgetId, referenceTime) { viewModel.getBudgetDetail(budgetId, referenceTime) }
    val budgetUiModel by detailFlow.collectAsState()
    val state by viewModel.uiState.collectAsState()

    var showEditSheet by remember { mutableStateOf(false) }
    var showAddTargetSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentModel = budgetUiModel

    val listState = rememberLazyListState()

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 30
        }
    }

    val scrollFraction by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "budget_detail_scroll_fraction"
    )

    if (currentModel == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val accentColor = try {
        Color(android.graphics.Color.parseColor(currentModel.categoryColorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Long
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = (4 * scrollFraction).dp,
                shadowElevation = (3 * scrollFraction).dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                TopAppBar(
                    title = {
                        AnimatedVisibility(
                            visible = isScrolled,
                            enter = fadeIn(animationSpec = tween(200)) + slideInVertically { it / 2 },
                            exit = fadeOut(animationSpec = tween(150)) + slideOutVertically { it / 2 }
                        ) {
                            Column {
                                Text(
                                    text = currentModel.budget.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val leftOrOverText = if (currentModel.isOverBudget) {
                                    "${BudgetCalculator.formatCurrency(currentModel.overBudgetAmount, round = true)} over"
                                } else {
                                    "${BudgetCalculator.formatCurrency(currentModel.amountLeft, round = true)} left"
                                }
                                Text(
                                    text = leftOrOverText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (currentModel.isOverBudget) MaterialTheme.colorScheme.error else accentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("budget_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { onNavigateToHistory(budgetId) },
                            modifier = Modifier.testTag("budget_detail_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "History"
                            )
                        }

                        IconButton(
                            onClick = { showEditSheet = true },
                            modifier = Modifier.testTag("budget_detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit Budget"
                            )
                        }

                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(imageVector = Icons.Outlined.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Delete Budget", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header: Category Title, Left of total, Date range (Cashew Screenshot 2)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = currentModel.budget.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (currentModel.isTargeted) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.TrackChanges,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = currentModel.budget.categoryName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentColor
                                    )
                                }
                            }
                            currentModel.keywords.take(4).forEach { kw ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = kw,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val leftOrOverText = if (currentModel.isOverBudget) {
                        "${BudgetCalculator.formatCurrency(currentModel.overBudgetAmount, round = true)} over of ${BudgetCalculator.formatCurrency(currentModel.budget.amount, round = true)}"
                    } else {
                        "${BudgetCalculator.formatCurrency(currentModel.amountLeft, round = true)} left of ${BudgetCalculator.formatCurrency(currentModel.budget.amount, round = true)}"
                    }

                    Text(
                        text = leftOrOverText,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (currentModel.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Progress track with "Today" pin
                    BudgetProgressTrack(
                        spentRatio = currentModel.spentRatio,
                        todayRatio = currentModel.todayRatio,
                        percentSpent = currentModel.percentSpent,
                        periodStartLabel = currentModel.periodStartFull,
                        periodEndLabel = currentModel.periodEndFull,
                        dailyAllowanceText = currentModel.dailyAllowanceText,
                        fillColor = accentColor,
                        isOverBudget = currentModel.isOverBudget
                    )
                }
            }

            // Circular Gauge Visual (Cashew Screenshot 2 Centerpiece)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BudgetCircularGauge(
                        spentRatio = currentModel.spentRatio,
                        percentSpent = currentModel.percentSpent,
                        amountSpent = currentModel.amountSpent,
                        amountTotal = currentModel.budget.amount,
                        accentColor = accentColor,
                        isOverBudget = currentModel.isOverBudget
                    )
                }
            }

            // Category Summary Row (Cashew Screenshot 2 style)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.2f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = currentModel.categoryIcon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentModel.budget.categoryName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val txCount = currentModel.transactions.size
                            Text(
                                text = "${currentModel.percentSpent}% of spending • $txCount ${if (txCount == 1) "transaction" else "transactions"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = BudgetCalculator.formatCurrency(currentModel.amountSpent, round = true),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Daily Spending Chart (Cashew Screenshot 2 style)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        DailySpendingChart(
                            dailyPoints = currentModel.dailySpending,
                            targetDailyAllowance = currentModel.targetDailyAllowance,
                            barColor = accentColor
                        )
                    }
                }
            }

            // Targeted Breakdown Section (only for parent expense category budgets)
            val isParentExpenseBudget = !currentModel.isTargeted &&
                !currentModel.budget.budgetType.equals("SAVINGS", ignoreCase = true)
            if (isParentExpenseBudget) {
                val childTargets = state.allBudgets.filter { target ->
                    target.isTargeted &&
                        target.budget.budgetType.equals(currentModel.budget.budgetType, ignoreCase = true) &&
                        target.budget.categoryName.equals(currentModel.budget.categoryName, ignoreCase = true)
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Targeted Trackers",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = { showAddTargetSheet = true },
                                    modifier = Modifier.testTag("add_target_budget_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Target")
                                }
                            }

                            if (childTargets.isEmpty()) {
                                Text(
                                    text = "Track specific items inside ${currentModel.budget.categoryName} (for example, Tea or Coffee) using description keywords.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            } else {
                                childTargets.forEachIndexed { index, target ->
                                    val sharePct = if (currentModel.amountSpent > 0.0) {
                                        ((target.amountSpent / currentModel.amountSpent) * 100).toInt()
                                    } else 0
                                    val barColor = if (target.isOverBudget) MaterialTheme.colorScheme.error else accentColor
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onNavigateToBudgetDetail(target.budget.id) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = target.budget.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "$sharePct% of ${currentModel.budget.categoryName} • ${target.keywords.joinToString(" · ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${BudgetCalculator.formatCurrency(target.amountSpent, round = true)} / ${BudgetCalculator.formatCurrency(target.budget.amount, round = true)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = if (target.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                        ) {
                                            if (target.spentRatio > 0.005f) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(target.spentRatio.coerceIn(0f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(barColor)
                                                )
                                            }
                                        }
                                    }
                                    if (index < childTargets.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Contributing Transactions Section Header
            item {
                Text(
                    text = "Transactions this period",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Contributing Transactions List
            if (currentModel.transactions.isEmpty()) {
                item {
                    Text(
                        text = if (currentModel.isTargeted) {
                            "No matching transactions in this period yet — future matches appear automatically."
                        } else {
                            "No expenses recorded in this period yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                items(currentModel.transactions, key = { it.id }) { tx ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onTransactionClick(tx.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.category },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = dateFormat.format(tx.dateTimestamp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "- ${BudgetCalculator.formatCurrency(tx.amount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Edit Budget Bottom Sheet
        if (showEditSheet) {
            AddEditBudgetBottomSheet(
                existingBudget = currentModel.budget,
                transactions = state.allTransactions,
                existingBudgets = state.allBudgets.map { it.budget },
                categories = state.availableCategories,
                onDismiss = { showEditSheet = false },
                onSave = { name, categoryName, amount, period, startDay, limitTotalType, spendingLimitType, budgetType, colorHex, iconName, matchKeywords ->
                    viewModel.updateBudget(
                        currentModel.budget.copy(
                            name = name,
                            categoryName = categoryName,
                            amount = amount,
                            period = period,
                            startDayOfMonth = startDay,
                            limitTotalType = limitTotalType,
                            spendingLimitType = spendingLimitType,
                            budgetType = budgetType,
                            colorHex = colorHex ?: currentModel.budget.colorHex,
                            iconName = iconName ?: currentModel.budget.iconName,
                            matchKeywords = BudgetCalculator.normalizeMatchKeywords(matchKeywords)
                        )
                    )
                    showEditSheet = false
                },
                onDelete = {
                    showEditSheet = false
                    showDeleteConfirm = true
                }
            )
        }

        // Quick Add Target Bottom Sheet (pre-filled with parent category)
        if (showAddTargetSheet) {
            AddEditBudgetBottomSheet(
                initialBudgetType = "EXPENSE",
                isTargetedMode = true,
                initialCategoryName = currentModel.budget.categoryName,
                transactions = state.allTransactions,
                existingBudgets = state.allBudgets.map { it.budget },
                categories = state.availableCategories,
                onDismiss = { showAddTargetSheet = false },
                onSave = { name, categoryName, amount, period, startDay, limitTotalType, spendingLimitType, budgetType, colorHex, iconName, matchKeywords ->
                    viewModel.createBudget(
                        name = name,
                        categoryName = categoryName,
                        amount = amount,
                        period = period,
                        startDayOfMonth = startDay,
                        limitTotalType = limitTotalType,
                        spendingLimitType = spendingLimitType,
                        budgetType = budgetType,
                        colorHex = colorHex,
                        iconName = iconName,
                        matchKeywords = matchKeywords
                    )
                    showAddTargetSheet = false
                }
            )
        }

        // Delete Confirmation Dialog
        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete Budget") },
                text = { Text("Are you sure you want to delete the budget for ${currentModel.budget.name}? Transactions will not be deleted.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteBudget(budgetId)
                            showDeleteConfirm = false
                            onBackClick()
                        }
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
