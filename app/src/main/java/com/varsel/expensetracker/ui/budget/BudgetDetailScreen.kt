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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Savings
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
import com.varsel.expensetracker.ui.budget.components.AddGoalContributionSheet
import com.varsel.expensetracker.ui.budget.components.BudgetCircularGauge
import com.varsel.expensetracker.ui.budget.components.BudgetProgressTrack
import com.varsel.expensetracker.ui.budget.components.DailySpendingChart
import com.varsel.expensetracker.ui.budget.components.GoalTxTypeBadge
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
    var showAddContributionSheet by remember { mutableStateOf(false) }
    var editingContributionTxId by remember { mutableStateOf<Long?>(null) }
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
                                val leftOrOverText = when {
                                    currentModel.isGoal ->
                                        "${BudgetCalculator.formatCurrency(currentModel.amountSpent, round = true)} allocated"
                                    currentModel.isOverBudget ->
                                        "${BudgetCalculator.formatCurrency(currentModel.overBudgetAmount, round = true)} over"
                                    else ->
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
                                    text = { Text(if (currentModel.isGoal) "Delete Goal" else "Delete Budget", color = MaterialTheme.colorScheme.error) },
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

                    if (currentModel.isGoal) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val modeLabel = if (currentModel.isCumulativeGoal) {
                            if (currentModel.targetDateFormatted != null) {
                                "Cumulative • Due ${currentModel.targetDateFormatted}"
                            } else {
                                "Cumulative Goal"
                            }
                        } else {
                            "Repeating • ${currentModel.budget.period.lowercase().replaceFirstChar { it.uppercase() }}"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Savings,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            }
                        }
                    } else if (currentModel.isTargeted) {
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

                    val leftOrOverText = when {
                        currentModel.isGoal ->
                            "${BudgetCalculator.formatCurrency(currentModel.amountSpent, round = true)} allocated of ${BudgetCalculator.formatCurrency(currentModel.budget.amount, round = true)}"
                        currentModel.isOverBudget ->
                            "${BudgetCalculator.formatCurrency(currentModel.overBudgetAmount, round = true)} over of ${BudgetCalculator.formatCurrency(currentModel.budget.amount, round = true)}"
                        else ->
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
                                text = if (currentModel.isGoal) "Allocated Contributions" else currentModel.budget.categoryName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val txCount = if (currentModel.isGoal) currentModel.goalContributions.size else currentModel.transactions.size
                            Text(
                                text = if (currentModel.isGoal) {
                                    "${currentModel.percentSpent}% of goal • $txCount ${if (txCount == 1) "allocation" else "allocations"}"
                                } else {
                                    "${currentModel.percentSpent}% of spending • $txCount ${if (txCount == 1) "transaction" else "transactions"}"
                                },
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
            val isParentExpenseBudget = !currentModel.isTargeted && !currentModel.isGoal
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

            // Contributing Transactions / Goal Allocations Section
            if (currentModel.isGoal) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Allocated Contributions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FilledTonalButton(
                            onClick = {
                                editingContributionTxId = null
                                showAddContributionSheet = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_goal_contribution_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Contribution", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (currentModel.goalContributions.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Savings,
                                    contentDescription = null,
                                    tint = accentColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No contributions allocated yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Allocate full or partial amounts from your Income, Transfer Out, or Transfer In transactions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        editingContributionTxId = null
                                        showAddContributionSheet = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("empty_allocate_transactions_button")
                                ) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Allocate Transactions")
                                }
                            }
                        }
                    }
                } else {
                    val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                    items(currentModel.goalContributions, key = { "contrib_${it.allocationId}" }) { contrib ->
                        val tx = contrib.transaction
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onTransactionClick(tx.id) }
                                .testTag("goal_contribution_item_${contrib.allocationId}"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = tx.description.ifBlank { tx.category },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        GoalTxTypeBadge(tx = tx)
                                        Text(
                                            text = dateFormat.format(tx.dateTimestamp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "+ ${BudgetCalculator.formatCurrency(contrib.allocatedAmount)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                    if (contrib.isPartial) {
                                        Text(
                                            text = "of ${BudgetCalculator.formatCurrency(contrib.transactionAmount, round = true)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        editingContributionTxId = tx.id
                                        showAddContributionSheet = true
                                    },
                                    modifier = Modifier.testTag("edit_goal_contrib_${contrib.allocationId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit Allocation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.deleteGoalAllocation(budgetId, tx.id) },
                                    modifier = Modifier.testTag("delete_goal_contrib_${contrib.allocationId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove Allocation",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Expense Budget Transactions Section Header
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
        }

        // Add / Edit Contribution Sheet (Goal-first flow)
        if (showAddContributionSheet && currentModel.isGoal) {
            AddGoalContributionSheet(
                goalId = budgetId,
                goalName = currentModel.budget.name,
                allTransactions = state.allTransactions,
                allAllocations = state.allGoalAllocations,
                initialSelectedTransactionId = editingContributionTxId,
                onDismiss = {
                    showAddContributionSheet = false
                    editingContributionTxId = null
                },
                onAllocate = { txId, amount ->
                    viewModel.upsertGoalAllocation(
                        goalId = budgetId,
                        transactionId = txId,
                        amount = amount,
                        onSuccess = {
                            showAddContributionSheet = false
                            editingContributionTxId = null
                        }
                    )
                }
            )
        }

        // Edit Budget / Goal Bottom Sheet
        if (showEditSheet) {
            AddEditBudgetBottomSheet(
                existingBudget = currentModel.budget,
                transactions = state.allTransactions,
                existingBudgets = state.allBudgets.map { it.budget },
                categories = state.availableCategories,
                onDismiss = { showEditSheet = false },
                onSave = { name, categoryName, amount, period, startDay, limitTotalType, spendingLimitType, budgetType, colorHex, iconName, matchKeywords, goalTrackingMode, targetDateMillis ->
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
                            matchKeywords = BudgetCalculator.normalizeMatchKeywords(matchKeywords),
                            goalTrackingMode = goalTrackingMode,
                            targetDateMillis = targetDateMillis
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
                onSave = { name, categoryName, amount, period, startDay, limitTotalType, spendingLimitType, budgetType, colorHex, iconName, matchKeywords, goalTrackingMode, targetDateMillis ->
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
                        matchKeywords = matchKeywords,
                        goalTrackingMode = goalTrackingMode,
                        targetDateMillis = targetDateMillis
                    )
                    showAddTargetSheet = false
                }
            )
        }

        // Delete Confirmation Dialog
        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text(if (currentModel.isGoal) "Delete Goal" else "Delete Budget") },
                text = {
                    Text(
                        if (currentModel.isGoal) {
                            "Are you sure you want to delete the goal '${currentModel.budget.name}'? Transactions will not be deleted."
                        } else {
                            "Are you sure you want to delete the budget for ${currentModel.budget.name}? Transactions will not be deleted."
                        }
                    )
                },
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
