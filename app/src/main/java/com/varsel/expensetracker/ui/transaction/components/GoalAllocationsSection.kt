package com.varsel.expensetracker.ui.transaction.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.ui.budget.BudgetCalculator
import com.varsel.expensetracker.ui.budget.model.GoalTransactionAllocationSummary
import com.varsel.expensetracker.ui.transaction.TransactionGoalAllocationUiModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalAllocationsSection(
    allocations: List<TransactionGoalAllocationUiModel>,
    summary: GoalTransactionAllocationSummary,
    availableGoals: List<BudgetEntity>,
    errorMessage: String?,
    onUpsertAllocation: (goalId: Long, amount: Double) -> Unit,
    onDeleteAllocation: (goalId: Long) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val goalGreen = Color(0xFF2E7D32)
    val warnColor = Color(0xFFF59E0B)

    var showAddSheet by remember { mutableStateOf(false) }
    var editingAllocation by remember { mutableStateOf<TransactionGoalAllocationUiModel?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Consistent Section Header (matches Description, Category, Notes, Role, Financial Event)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Savings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Goal Allocations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Summary Strip: Total / Allocated / Remaining + Slim Progress Bar
        val totalAllocatedAllLegs = summary.allocatedOnThisTransaction + summary.allocatedOnPairedTransferLeg
        val progressRatio = if (summary.totalTransactionAmount > 0.0) {
            (totalAllocatedAllLegs / summary.totalTransactionAmount).toFloat().coerceIn(0f, 1f)
        } else 0f

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Transaction Amount:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BudgetCalculator.formatCurrency(summary.totalTransactionAmount),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Allocated to Goals:",
                        style = MaterialTheme.typography.bodySmall,
                        color = goalGreen
                    )
                    Text(
                        text = BudgetCalculator.formatCurrency(summary.allocatedOnThisTransaction),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = goalGreen
                    )
                }

                if (summary.hasPairedTransferAllocations) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "On Paired Transfer Leg:",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB45309)
                        )
                        Text(
                            text = BudgetCalculator.formatCurrency(summary.allocatedOnPairedTransferLeg),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Remaining Available:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BudgetCalculator.formatCurrency(summary.remainingAvailable),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    if (progressRatio > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressRatio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(goalGreen)
                        )
                    }
                }
            }
        }

        // Paired transfer safeguard banner
        if (summary.hasPairedTransferAllocations) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = warnColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, warnColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFB45309),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = "${BudgetCalculator.formatCurrency(summary.allocatedOnPairedTransferLeg)} is already allocated on the paired transfer leg. Combined allocations cannot exceed the transfer total.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Inline error banner
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClearError() }
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        // Existing Goal Allocation Rows
        allocations.forEach { alloc ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_allocation_row_${alloc.goalId}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = goalGreen.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Savings,
                                contentDescription = null,
                                tint = goalGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = alloc.goalName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${BudgetCalculator.formatCurrency(alloc.allocatedAmount)} (${alloc.percent}%)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = goalGreen,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    IconButton(
                        onClick = {
                            onClearError()
                            editingAllocation = alloc
                        },
                        modifier = Modifier.testTag("edit_goal_allocation_${alloc.goalId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Goal Allocation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { onDeleteAllocation(alloc.goalId) },
                        modifier = Modifier.testTag("delete_goal_allocation_${alloc.goalId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove Goal Allocation",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Add Allocation CTA
        val canAllocateMore = availableGoals.isNotEmpty() && summary.remainingAvailable > 0.01
        if (availableGoals.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    onClearError()
                    showAddSheet = true
                },
                enabled = canAllocateMore,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("allocate_to_goal_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (canAllocateMore) "Allocate to Goal" else "Fully Allocated",
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (allocations.isEmpty()) {
            Text(
                text = "Create a Goal in Budgets & Goals to allocate part or all of this transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Bottom Sheet: Allocate to a New Goal
    if (showAddSheet && availableGoals.isNotEmpty()) {
        AllocateToGoalSheet(
            goals = availableGoals,
            totalTransactionAmount = summary.totalTransactionAmount,
            maxAllowedAmount = summary.remainingAvailable,
            initialGoalId = availableGoals.first().id,
            initialAmount = summary.remainingAvailable,
            title = "Allocate to Goal",
            confirmLabel = "Allocate",
            onDismiss = { showAddSheet = false },
            onConfirm = { goalId, amount ->
                onUpsertAllocation(goalId, amount)
                showAddSheet = false
            }
        )
    }

    // Bottom Sheet: Edit Existing Allocation
    editingAllocation?.let { target ->
        val maxForEdit = summary.remainingAvailable + target.allocatedAmount
        AllocateToGoalSheet(
            goals = listOf(
                BudgetEntity(
                    id = target.goalId,
                    name = target.goalName,
                    categoryName = "ALL",
                    amount = target.goalTargetAmount,
                    budgetType = "SAVINGS",
                    goalTrackingMode = if (target.isCumulative) "CUMULATIVE" else "REPEATING"
                )
            ),
            totalTransactionAmount = summary.totalTransactionAmount,
            maxAllowedAmount = maxForEdit,
            initialGoalId = target.goalId,
            initialAmount = target.allocatedAmount,
            title = "Edit Goal Allocation",
            confirmLabel = "Update",
            onDismiss = { editingAllocation = null },
            onConfirm = { goalId, amount ->
                onUpsertAllocation(goalId, amount)
                editingAllocation = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllocateToGoalSheet(
    goals: List<BudgetEntity>,
    totalTransactionAmount: Double,
    maxAllowedAmount: Double,
    initialGoalId: Long,
    initialAmount: Double,
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (goalId: Long, amount: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGoalId by remember(initialGoalId) { mutableStateOf(initialGoalId) }
    var amountText by remember(initialAmount) {
        mutableStateOf(
            if (initialAmount % 1.0 == 0.0) initialAmount.toLong().toString()
            else String.format(Locale.US, "%.2f", initialAmount)
        )
    }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val isValid = parsedAmount > 0.0 && parsedAmount <= maxAllowedAmount + 0.01

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (goals.size > 1) {
                Text(
                    text = "Select Goal",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(goals, key = { it.id }) { goal ->
                        FilterChip(
                            selected = selectedGoalId == goal.id,
                            onClick = { selectedGoalId = goal.id },
                            label = { Text(goal.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Savings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = goals.first().name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF2E7D32)
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || (input.all { it.isDigit() || it == '.' } && input.count { it == '.' } <= 1)) {
                        amountText = input
                    }
                },
                label = { Text("Allocation Amount (₹)") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                supportingText = {
                    Text(
                        text = if (!isValid && parsedAmount > maxAllowedAmount + 0.01) {
                            "Max available: ${BudgetCalculator.formatCurrency(maxAllowedAmount)}"
                        } else {
                            "Up to ${BudgetCalculator.formatCurrency(maxAllowedAmount)} available"
                        },
                        color = if (!isValid && parsedAmount > maxAllowedAmount + 0.01) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                isError = parsedAmount > maxAllowedAmount + 0.01,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_allocation_amount_input")
            )

            // Quick-fill percentage / remaining chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val q25 = (totalTransactionAmount * 0.25).coerceAtMost(maxAllowedAmount)
                val q50 = (totalTransactionAmount * 0.50).coerceAtMost(maxAllowedAmount)
                listOf(
                    "25%" to q25,
                    "50%" to q50,
                    "Remaining" to maxAllowedAmount
                ).forEach { (label, value) ->
                    FilterChip(
                        selected = false,
                        enabled = value > 0.01,
                        onClick = {
                            amountText = if (value % 1.0 == 0.0) {
                                value.toLong().toString()
                            } else {
                                String.format(Locale.US, "%.2f", value)
                            }
                        },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goal_quick_fill_${label.lowercase()}")
                    )
                }
            }

            Button(
                onClick = {
                    if (isValid) {
                        onConfirm(selectedGoalId, parsedAmount)
                    }
                },
                enabled = isValid,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_goal_allocation_button")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
