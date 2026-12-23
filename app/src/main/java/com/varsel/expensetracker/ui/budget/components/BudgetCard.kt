package com.varsel.expensetracker.ui.budget.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.budget.BudgetCalculator
import com.varsel.expensetracker.ui.budget.model.BudgetUiModel

@Composable
fun BudgetCard(
    budgetUiModel: BudgetUiModel,
    onClick: () -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier,
    nestedTargets: List<BudgetUiModel> = emptyList(),
    onTargetClick: (Long) -> Unit = {}
) {
    val accentColor = try {
        Color(android.graphics.Color.parseColor(budgetUiModel.categoryColorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val headerGradient = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.20f),
            accentColor.copy(alpha = 0.06f)
        )
    )

    var showAllTargets by remember(nestedTargets.size) { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("budget_card_${budgetUiModel.budget.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Section with subtle tint
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerGradient)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (budgetUiModel.isGoal) {
                            val modeLabel = if (budgetUiModel.isCumulativeGoal) {
                                if (budgetUiModel.targetDateFormatted != null) "Goal • Due ${budgetUiModel.targetDateFormatted}" else "Goal • Cumulative"
                            } else {
                                "Goal • ${budgetUiModel.budget.period.lowercase().replaceFirstChar { it.uppercase() }}"
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.14f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Savings,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (budgetUiModel.isTargeted) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.14f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.TrackChanges,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${budgetUiModel.budget.categoryName} • Target",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Text(
                            text = budgetUiModel.budget.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        val leftOrOverText = when {
                            budgetUiModel.isGoal ->
                                "${BudgetCalculator.formatCurrency(budgetUiModel.amountSpent, round = true)} allocated of ${BudgetCalculator.formatCurrency(budgetUiModel.budget.amount, round = true)}"
                            budgetUiModel.isOverBudget ->
                                "${BudgetCalculator.formatCurrency(budgetUiModel.overBudgetAmount, round = true)} over of ${BudgetCalculator.formatCurrency(budgetUiModel.budget.amount, round = true)}"
                            else ->
                                "${BudgetCalculator.formatCurrency(budgetUiModel.amountLeft, round = true)} left of ${BudgetCalculator.formatCurrency(budgetUiModel.budget.amount, round = true)}"
                        }

                        Text(
                            text = leftOrOverText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = if (budgetUiModel.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (budgetUiModel.isTargeted && budgetUiModel.keywords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = budgetUiModel.keywords.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // History Icon Button with guaranteed 48dp touch target
                    IconButton(
                        onClick = onHistoryClick,
                        modifier = Modifier.testTag("budget_history_button_${budgetUiModel.budget.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Budget History",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Lower Section: Progress track with Today pin and daily allowance
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                BudgetProgressTrack(
                    spentRatio = budgetUiModel.spentRatio,
                    todayRatio = budgetUiModel.todayRatio,
                    percentSpent = budgetUiModel.percentSpent,
                    periodStartLabel = budgetUiModel.periodStartFormatted,
                    periodEndLabel = budgetUiModel.periodEndFormatted,
                    dailyAllowanceText = budgetUiModel.dailyAllowanceText,
                    fillColor = accentColor,
                    isOverBudget = budgetUiModel.isOverBudget
                )
            }

            // Nested targeted sub-budgets
            if (nestedTargets.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 1.dp
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                        .padding(top = 10.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = "TARGETED TRACKERS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                    )

                    val visibleInitial = nestedTargets.take(2)
                    val extraTargets = if (nestedTargets.size > 2) nestedTargets.drop(2) else emptyList()

                    visibleInitial.forEachIndexed { index, target ->
                        NestedTargetRow(
                            target = target,
                            accentColor = accentColor,
                            onClick = { onTargetClick(target.budget.id) }
                        )
                        if (index < visibleInitial.lastIndex || (showAllTargets && extraTargets.isNotEmpty())) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 34.dp, end = 20.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                thickness = 1.dp
                            )
                        }
                    }

                    if (extraTargets.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = showAllTargets,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column {
                                extraTargets.forEachIndexed { index, target ->
                                    NestedTargetRow(
                                        target = target,
                                        accentColor = accentColor,
                                        onClick = { onTargetClick(target.budget.id) }
                                    )
                                    if (index < extraTargets.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 34.dp, end = 20.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            thickness = 1.dp
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showAllTargets = !showAllTargets }
                                .padding(horizontal = 20.dp)
                                .testTag("toggle_nested_targets_${budgetUiModel.budget.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (showAllTargets) "Show less" else "Show ${extraTargets.size} more",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showAllTargets) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NestedTargetRow(
    target: BudgetUiModel,
    accentColor: Color,
    onClick: () -> Unit
) {
    val barColor = if (target.isOverBudget) MaterialTheme.colorScheme.error else accentColor.copy(alpha = 0.85f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("nested_target_row_${target.budget.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.budget.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (target.keywords.isNotEmpty()) {
                        Text(
                            text = target.keywords.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${BudgetCalculator.formatCurrency(target.amountSpent, round = true)} / ${BudgetCalculator.formatCurrency(target.budget.amount, round = true)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = if (target.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (target.isOverBudget) "${target.percentSpent}% • over" else "${target.percentSpent}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (target.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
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
}
