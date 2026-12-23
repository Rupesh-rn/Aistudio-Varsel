package com.varsel.expensetracker.ui.budget.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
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
import com.varsel.expensetracker.data.local.entity.GoalAllocationEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionRole
import com.varsel.expensetracker.ui.budget.BudgetCalculator
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalContributionSheet(
    goalId: Long,
    goalName: String,
    allTransactions: List<Transaction>,
    allAllocations: List<GoalAllocationEntity>,
    initialSelectedTransactionId: Long? = null,
    onDismiss: () -> Unit,
    onAllocate: (transactionId: Long, amount: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTxId by remember(initialSelectedTransactionId) { mutableStateOf(initialSelectedTransactionId) }

    val eligibleTransactions = remember(allTransactions, allAllocations, searchQuery, goalId) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        allTransactions
            .filter { BudgetCalculator.isGoalEligibleTransaction(it) }
            .filter { tx ->
                if (query.isEmpty()) true
                else {
                    tx.description.lowercase(Locale.getDefault()).contains(query) ||
                        tx.category.lowercase(Locale.getDefault()).contains(query) ||
                        (tx.notes?.lowercase(Locale.getDefault())?.contains(query) == true)
                }
            }
            .sortedByDescending { it.dateTimestamp }
            .map { tx ->
                val summary = BudgetCalculator.computeGoalAllocationSummary(
                    transaction = tx,
                    allTransactions = allTransactions,
                    allAllocations = allAllocations
                )
                val existingForThisGoal = allAllocations
                    .firstOrNull { it.goalId == goalId && it.transactionId == tx.id }
                    ?.allocatedAmount ?: 0.0
                val maxAllowedForGoal = summary.remainingAvailable + existingForThisGoal
                Triple(tx, summary, Pair(existingForThisGoal, maxAllowedForGoal))
            }
            .filter { (_, _, amounts) -> amounts.second > 0.01 }
    }

    val selectedEntry = eligibleTransactions.firstOrNull { it.first.id == selectedTxId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedEntry != null) "Allocate Amount" else "Add Contribution",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "to $goalName",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedEntry != null) {
                val (tx, summary, amounts) = selectedEntry
                val (existingForThisGoal, maxAllowed) = amounts
                val defaultValue = if (existingForThisGoal > 0.0) existingForThisGoal else maxAllowed
                var amountText by remember(tx.id, defaultValue) {
                    mutableStateOf(
                        if (defaultValue % 1.0 == 0.0) defaultValue.toLong().toString()
                        else String.format(Locale.US, "%.2f", defaultValue)
                    )
                }
                val parsed = amountText.toDoubleOrNull() ?: 0.0
                val isValid = parsed > 0.0 && parsed <= maxAllowed + 0.01

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tx.description.ifBlank { tx.category },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GoalTxTypeBadge(tx = tx)
                        }
                        Text(
                            text = "${dateFormat.format(tx.dateTimestamp)} • Total ${BudgetCalculator.formatCurrency(summary.totalTransactionAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (summary.hasPairedTransferAllocations) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val warnColor = Color(0xFFF59E0B)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = warnColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, warnColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Paired transfer leg already allocates ${BudgetCalculator.formatCurrency(summary.allocatedOnPairedTransferLeg)}. Combined limit enforced.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                            text = if (parsed > maxAllowed + 0.01) {
                                "Cannot exceed ${BudgetCalculator.formatCurrency(maxAllowed)}"
                            } else {
                                "Up to ${BudgetCalculator.formatCurrency(maxAllowed)} available"
                            },
                            color = if (parsed > maxAllowed + 0.01) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    isError = parsed > maxAllowed + 0.01,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_contribution_amount_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val q25 = (summary.totalTransactionAmount * 0.25).coerceAtMost(maxAllowed)
                    val q50 = (summary.totalTransactionAmount * 0.50).coerceAtMost(maxAllowed)
                    listOf("25%" to q25, "50%" to q50, "Remaining" to maxAllowed).forEach { (label, value) ->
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
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (initialSelectedTransactionId == null) {
                        OutlinedButton(
                            onClick = { selectedTxId = null },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (isValid) {
                                onAllocate(tx.id, parsed)
                            }
                        },
                        enabled = isValid,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(if (initialSelectedTransactionId == null) 1.6f else 1f)
                            .height(50.dp)
                            .testTag("confirm_goal_contribution_button")
                    ) {
                        Text(
                            if (existingForThisGoal > 0.0) "Update Allocation" else "Allocate to Goal",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Income or Transfers") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_contribution_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (eligibleTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No eligible unallocated Income or Transfer transactions found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(eligibleTransactions, key = { it.first.id }) { (tx, summary, amounts) ->
                            val (existingForThisGoal, maxAllowed) = amounts
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedTxId = tx.id }
                                    .testTag("goal_picker_tx_${tx.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = tx.description.ifBlank { tx.category },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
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
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (summary.hasPairedTransferAllocations) {
                                            Text(
                                                text = "Paired leg uses ${BudgetCalculator.formatCurrency(summary.allocatedOnPairedTransferLeg)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFB45309)
                                            )
                                        } else if (existingForThisGoal > 0.0) {
                                            Text(
                                                text = "Already allocates ${BudgetCalculator.formatCurrency(existingForThisGoal)} here",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF2E7D32)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = BudgetCalculator.formatCurrency(maxAllowed, round = true),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2E7D32)
                                        )
                                        Text(
                                            text = if (maxAllowed + 0.01 < summary.totalTransactionAmount) {
                                                "left of ${BudgetCalculator.formatCurrency(summary.totalTransactionAmount, round = true)}"
                                            } else {
                                                "available"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
fun GoalTxTypeBadge(tx: Transaction) {
    val (label, color) = when (tx.role) {
        TransactionRole.TRANSFER_OUT -> "Transfer Out" to Color(0xFF5E35B1)
        TransactionRole.TRANSFER_IN -> "Transfer In" to Color(0xFF5E35B1)
        else -> "Income" to Color(0xFF2E7D32)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
