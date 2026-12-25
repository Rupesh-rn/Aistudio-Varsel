package com.varsel.expensetracker.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.theme.isDark
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel
import com.varsel.expensetracker.ui.components.BankLogoBadge
import com.varsel.expensetracker.ui.components.ReactiveWavyProgressBar
import com.varsel.expensetracker.ui.components.rememberClickRotation
import com.varsel.expensetracker.ui.model.AccountBalanceUiModel
import kotlinx.coroutines.launch
import java.util.Locale

private fun formatMoney(amount: Double): String {
    return String.format(Locale.getDefault(), "₹%,.2f", amount)
}

@Composable
fun DashboardBudgetsWidget(
    visibleBudgets: List<BudgetUiModel>,
    allBudgets: List<BudgetUiModel>,
    currentSelection: String,
    onSelectBudgets: (String) -> Unit,
    onNavigateToBudgets: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.isDark
    var showSelectionDialog by remember { mutableStateOf(false) }
    val (tuneRotation, triggerTuneRotation) = rememberClickRotation(stepDegrees = 180f)

    if (showSelectionDialog) {
        HomeWidgetItemsSelectionDialog(
            title = "Monthly Budgets on Home",
            items = allBudgets,
            currentSelection = currentSelection,
            onSave = { onSelectBudgets(it) },
            onDismiss = { showSelectionDialog = false }
        )
    }

    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDark) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onNavigateToBudgets)
            .testTag("dashboard_budgets_widget")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Monthly Budgets",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (allBudgets.isNotEmpty()) {
                        val countText = if (currentSelection == "ALL" || currentSelection.isBlank() || visibleBudgets.size == allBudgets.size) {
                            "${allBudgets.size}"
                        } else {
                            "${visibleBudgets.size}/${allBudgets.size}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allBudgets.size > 1) {
                        IconButton(
                            onClick = {
                                triggerTuneRotation()
                                showSelectionDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Select budgets to display",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(tuneRotation)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                        contentDescription = "View Budgets",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (allBudgets.isEmpty()) {
                Text(
                    text = "No monthly budgets set yet. Create spending limits to manage your finances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onNavigateToBudgets,
                    modifier = Modifier.padding(top = 2.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Budget")
                }
            } else {
                // Concise 2-Line Budget items
                visibleBudgets.forEachIndexed { index, budgetItem ->
                    val isOver = budgetItem.isOverBudget
                    val spentRatio = budgetItem.spentRatio.coerceIn(0f, 1f)
                    val progressColor = when {
                        isOver -> Color(0xFFE53935)
                        spentRatio >= 0.85f -> Color(0xFFF59E0B)
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Line 1: Name + days left on left, Spent / Total + % tag on right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = budgetItem.budget.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "• ${budgetItem.daysRemaining}d left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${formatMoney(budgetItem.amountSpent)} / ${formatMoney(budgetItem.budget.amount)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = (if (isOver) Color(0xFFEF4444) else progressColor).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${budgetItem.percentSpent}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = if (isOver) Color(0xFFEF4444) else progressColor,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        // Line 2: Progress track on left, remaining amount on right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ReactiveWavyProgressBar(
                                progress = spentRatio,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp),
                                color = progressColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )

                            val remainingText = if (isOver) {
                                "₹%,.0f over".format(budgetItem.overBudgetAmount)
                            } else {
                                "₹%,.0f left".format(budgetItem.amountLeft)
                            }
                            Text(
                                text = remainingText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (isOver) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (index < visibleBudgets.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.45f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardAccountsWidget(
    snapshots: List<AccountBalanceUiModel>,
    isBalanceHidden: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val carouselState = rememberCarouselState { snapshots.size }
    val coroutineScope = rememberCoroutineScope()

    val otherAccountsWithIndex by remember(snapshots, carouselState) {
        derivedStateOf {
            if (snapshots.size <= 1) {
                emptyList()
            } else {
                val activeIndex = carouselState.currentItem.coerceIn(0, snapshots.lastIndex)
                buildList {
                    for (offset in 1 until snapshots.size) {
                        val idx = (activeIndex + offset) % snapshots.size
                        add(idx to snapshots[idx])
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_accounts_widget"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header with dynamic upcoming/other bank icons stack on the right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "Linked Accounts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (snapshots.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "${snapshots.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Dynamic preview icons for the other (non-active) bank accounts
            if (otherAccountsWithIndex.isNotEmpty()) {
                val maxVisibleIcons = 2
                val visibleOthers = otherAccountsWithIndex.take(maxVisibleIcons)
                val overflowCount = (otherAccountsWithIndex.size - maxVisibleIcons).coerceAtLeast(0)
                val nextAccountIdx = otherAccountsWithIndex.first().first

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            coroutineScope.launch {
                                carouselState.animateScrollToItem(nextAccountIdx)
                            }
                        }
                        .testTag("accounts_other_bank_icons"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.3f else 0.45f)
                        )
                    ) {
                        AnimatedContent(
                            targetState = visibleOthers.map { it.first } to overflowCount,
                            transitionSpec = {
                                (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith
                                    (fadeOut() + scaleOut(targetScale = 0.85f))
                            },
                            label = "other_bank_icons_preview",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) { (indices, extra) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy((-6).dp)
                            ) {
                                indices.forEach { targetIdx ->
                                    val account = snapshots.getOrNull(targetIdx) ?: return@forEach
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainerHigh),
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            BankLogoBadge(
                                                bankName = account.bankName,
                                                size = 22.dp,
                                                modifier = Modifier.clip(CircleShape)
                                            )
                                        }
                                    }
                                }

                                if (extra > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainerHigh),
                                        modifier = Modifier
                                            .height(26.dp)
                                            .testTag("accounts_other_bank_overflow")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 7.dp)
                                        ) {
                                            Text(
                                                text = "+$extra",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (snapshots.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Import bank statements to view your account balances.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (snapshots.size == 1) {
            ExpressiveAccountCardItem(
                account = snapshots.first(),
                isBalanceHidden = isBalanceHidden,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                @OptIn(ExperimentalMaterial3Api::class)
                HorizontalMultiBrowseCarousel(
                    state = carouselState,
                    preferredItemWidth = 286.dp,
                    itemSpacing = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .testTag("accounts_carousel")
                ) { index ->
                    val account = snapshots[index]
                    ExpressiveAccountCardItem(
                        account = account,
                        isBalanceHidden = isBalanceHidden,
                        modifier = Modifier
                            .fillMaxHeight()
                            .maskClip(MaterialTheme.shapes.large)
                            .maskBorder(
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.4f else 0.55f)
                                ),
                                MaterialTheme.shapes.large
                            )
                    )
                }

                // Subtle swipe hint indicators
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(snapshots.size) { index ->
                        val isSelected = carouselState.currentItem == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(5.dp)
                                .width(if (isSelected) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveAccountCardItem(
    account: AccountBalanceUiModel,
    isBalanceHidden: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val displayName = if (account.bankShortName.isNotBlank() && account.bankShortName != "Bank") {
        account.bankShortName
    } else if (account.bankName.isNotBlank() && account.bankName != "Bank Account") {
        com.varsel.expensetracker.util.BankInfoHelper.getBankShortName(account.bankName)
    } else {
        "Bank Account"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)
        ),
        tonalElevation = if (isDark) 2.dp else 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BankLogoBadge(
                bankName = account.bankName,
                size = 40.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBalanceHidden) "₹ •••••" else formatMoney(account.balance),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = account.accountDisplayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "Available",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}


@Composable
fun DashboardGoalsWidget(
    visibleGoals: List<BudgetUiModel>,
    allGoals: List<BudgetUiModel>,
    currentSelection: String,
    onSelectGoals: (String) -> Unit,
    onNavigateToGoals: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.isDark
    var showSelectionDialog by remember { mutableStateOf(false) }
    val (tuneRotation, triggerTuneRotation) = rememberClickRotation(stepDegrees = 180f)

    if (showSelectionDialog) {
        HomeWidgetItemsSelectionDialog(
            title = "Goals on Home",
            items = allGoals,
            currentSelection = currentSelection,
            onSave = { onSelectGoals(it) },
            onDismiss = { showSelectionDialog = false }
        )
    }

    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDark) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onNavigateToGoals)
            .testTag("dashboard_goals_widget")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF4CAF50).copy(alpha = 0.15f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Savings,
                                contentDescription = null,
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Goals",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (allGoals.isNotEmpty()) {
                        val countText = if (currentSelection == "ALL" || currentSelection.isBlank() || visibleGoals.size == allGoals.size) {
                            "${allGoals.size}"
                        } else {
                            "${visibleGoals.size}/${allGoals.size}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allGoals.size > 1) {
                        IconButton(
                            onClick = {
                                triggerTuneRotation()
                                showSelectionDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Select goals to display",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(tuneRotation)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                        contentDescription = "View Goals",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (allGoals.isEmpty()) {
                Text(
                    text = "No goals yet. Create a goal and allocate Income or Transfers to track your milestones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onNavigateToGoals,
                    modifier = Modifier.padding(top = 2.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Goal")
                }
            } else {
                visibleGoals.forEachIndexed { index, goal ->
                    val ratio = if (goal.budget.amount > 0) (goal.amountSpent / goal.budget.amount).toFloat().coerceIn(0f, 1f) else 0f
                    val isCompleted = goal.amountSpent >= goal.budget.amount

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Line 1: Goal name on left, Target vs Saved + % pill on right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = goal.budget.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${formatMoney(goal.amountSpent)} / ${formatMoney(goal.budget.amount)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = (if (isCompleted) Color(0xFF10B981) else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${goal.percentSpent}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = if (isCompleted) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        // Line 2: Progress track on left, remaining target on right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ReactiveWavyProgressBar(
                                progress = ratio,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp),
                                color = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )

                            if (isCompleted) {
                                Text(
                                    text = "Reached! 🎉",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF10B981)
                                )
                            } else {
                                Text(
                                    text = "₹%,.0f to go".format(goal.amountLeft.coerceAtLeast(0.0)),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (index < visibleGoals.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.45f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeWidgetItemsSelectionDialog(
    title: String,
    items: List<BudgetUiModel>,
    currentSelection: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var isShowAll by remember { mutableStateOf(currentSelection == "ALL" || currentSelection.isBlank()) }
    val initialSelectedIds = remember {
        if (currentSelection == "ALL" || currentSelection.isBlank()) {
            items.map { it.budget.id }.toSet()
        } else {
            currentSelection.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        }
    }
    var selectedIds by remember { mutableStateOf(initialSelectedIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Select which items to display on your home screen:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))

                // Show All Option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val newShowAll = !isShowAll
                            isShowAll = newShowAll
                            if (newShowAll) {
                                selectedIds = items.map { it.budget.id }.toSet()
                            }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isShowAll,
                        onCheckedChange = { checked ->
                            isShowAll = checked
                            if (checked) {
                                selectedIds = items.map { it.budget.id }.toSet()
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Show All (${items.size})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                    thickness = 0.5.dp
                )

                // Individual item checkboxes
                items.forEach { item ->
                    val isChecked = isShowAll || selectedIds.contains(item.budget.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                isShowAll = false
                                selectedIds = if (selectedIds.contains(item.budget.id)) {
                                    selectedIds - item.budget.id
                                } else {
                                    selectedIds + item.budget.id
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                isShowAll = false
                                selectedIds = if (checked) {
                                    selectedIds + item.budget.id
                                } else {
                                    selectedIds - item.budget.id
                                }
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.budget.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${formatMoney(item.amountSpent)} / ${formatMoney(item.budget.amount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isShowAll || selectedIds.size == items.size || selectedIds.isEmpty()) {
                        onSave("ALL")
                    } else {
                        onSave(selectedIds.joinToString(","))
                    }
                    onDismiss()
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
