package com.varsel.expensetracker.ui.budget.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.category.CategoryIconCatalog
import com.varsel.expensetracker.data.local.entity.BudgetEntity
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.ui.budget.BudgetCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditBudgetBottomSheet(
    existingBudget: BudgetEntity? = null,
    initialBudgetType: String = "EXPENSE",
    isTargetedMode: Boolean = !existingBudget?.matchKeywords.isNullOrBlank(),
    initialCategoryName: String? = null,
    transactions: List<Transaction> = emptyList(),
    existingBudgets: List<BudgetEntity> = emptyList(),
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        categoryName: String,
        amount: Double,
        period: String,
        startDayOfMonth: Int,
        limitTotalType: String,
        spendingLimitType: String,
        budgetType: String,
        colorHex: String?,
        iconName: String?,
        matchKeywords: String?,
        goalTrackingMode: String?,
        targetDateMillis: Long?
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val budgetType = existingBudget?.budgetType ?: initialBudgetType
    val isGoal = budgetType.equals("SAVINGS", ignoreCase = true)
    val isTargeted = !isGoal && isTargetedMode

    var name by remember { mutableStateOf(existingBudget?.name ?: "") }
    var keywordsText by remember { mutableStateOf(existingBudget?.matchKeywords.orEmpty()) }
    var keywordsManuallyEdited by remember { mutableStateOf(!existingBudget?.matchKeywords.isNullOrBlank()) }
    var selectedCategory by remember {
        mutableStateOf(
            existingBudget?.categoryName
                ?: initialCategoryName
                ?: if (isGoal) {
                    "All Savings"
                } else {
                    categories.firstOrNull { it.name.contains("Food", ignoreCase = true) }?.name ?: "Dining & Food"
                }
        )
    }
    var amountText by remember {
        mutableStateOf(existingBudget?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
    }
    var selectedPeriod by remember { mutableStateOf(existingBudget?.period ?: "MONTHLY") }
    var startDay by remember { mutableStateOf(existingBudget?.startDayOfMonth?.toString() ?: "1") }
    var limitTotalType by remember { mutableStateOf(existingBudget?.limitTotalType ?: "CONTRIBUTED") }
    var spendingLimitType by remember { mutableStateOf(existingBudget?.spendingLimitType ?: "FIXED") }
    var goalTrackingMode by remember {
        mutableStateOf(
            if (isGoal) {
                if (existingBudget?.goalTrackingMode.equals("REPEATING", ignoreCase = true)) "REPEATING" else "CUMULATIVE"
            } else {
                "CUMULATIVE"
            }
        )
    }
    var targetDateMillis by remember { mutableStateOf(existingBudget?.targetDateMillis) }
    var showTargetDatePicker by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = when {
                    existingBudget != null && isGoal -> "Edit Goal"
                    existingBudget != null && isTargeted -> "Edit Targeted Budget"
                    existingBudget != null -> "Edit Expense Budget"
                    isGoal -> "New Goal"
                    isTargeted -> "New Targeted Budget"
                    else -> "New Expense Budget"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isGoal) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2E7D32).copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Progress updates only when you allocate full or partial Income or Transfer transactions to this goal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                // Category Selection Chips (expense budgets only)
                Text(
                    text = if (isTargeted) "Parent Expense Category" else "Select Expense Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                val allCategoryOptions = listOf(
                    "All Expenses" to "ic_wallet"
                ) + categories.filter { it.type == "EXPENSE" || it.type == "BOTH" }.map { it.name to it.iconName }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allCategoryOptions) { (catName, iconKey) ->
                        val isSelected = selectedCategory.equals(catName, ignoreCase = true)
                        val icon = CategoryIconCatalog.iconFor(iconKey)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategory = catName
                                if (!isTargeted && (name.isBlank() || allCategoryOptions.any { it.first.equals(name, ignoreCase = true) })) {
                                    name = if (catName == "All Expenses") "Overall Spending" else catName
                                }
                            },
                            label = { Text(catName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            // Budget / Goal Name Field
            OutlinedTextField(
                value = name,
                onValueChange = { input ->
                    name = input
                    if (isTargeted && !keywordsManuallyEdited) {
                        keywordsText = input.trim().lowercase()
                    }
                },
                label = {
                    Text(
                        when {
                            isGoal -> "Goal Name"
                            isTargeted -> "Target Name"
                            else -> "Budget Name"
                        }
                    )
                },
                placeholder = {
                    Text(
                        when {
                            isGoal -> "e.g. Emergency Fund, New Bike, Europe Trip"
                            isTargeted -> "e.g. Tea, Coffee, Parking"
                            else -> "e.g. Food, Entertainment"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_name_input"),
                shape = RoundedCornerShape(14.dp)
            )

            if (isTargeted) {
                Spacer(modifier = Modifier.height(14.dp))

                val normalizedCategoryForPreview =
                    if (selectedCategory == "All Expenses" || selectedCategory == "All Savings") "ALL" else selectedCategory
                val matchPreview = remember(
                    normalizedCategoryForPreview,
                    keywordsText,
                    selectedPeriod,
                    startDay,
                    transactions
                ) {
                    BudgetCalculator.computeMatchPreview(
                        categoryName = normalizedCategoryForPreview,
                        keywordsCsv = keywordsText,
                        period = selectedPeriod,
                        startDayOfMonth = startDay.toIntOrNull() ?: 1,
                        transactions = transactions
                    )
                }
                val parsedKeywords = remember(keywordsText) {
                    BudgetCalculator.parseMatchKeywords(keywordsText)
                }

                OutlinedTextField(
                    value = keywordsText,
                    onValueChange = { input ->
                        keywordsManuallyEdited = true
                        keywordsText = input
                    },
                    label = { Text("Target Keywords") },
                    placeholder = { Text("e.g. tea, chai, irani") },
                    supportingText = {
                        Text(
                            text = "Comma-separated words matched in descriptions & bank narrations. Still counts in $selectedCategory.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.TrackChanges,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_keywords_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                val previewBg = when {
                    parsedKeywords.isEmpty() -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    matchPreview.matchCount > 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                }
                val previewContent = when {
                    parsedKeywords.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                    matchPreview.matchCount > 0 -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val previewText = when {
                    parsedKeywords.isEmpty() -> "Enter at least one keyword to start tracking."
                    matchPreview.matchCount > 0 ->
                        "Matches ${matchPreview.matchCount} ${if (matchPreview.matchCount == 1) "transaction" else "transactions"} • ${BudgetCalculator.formatCurrency(matchPreview.totalAmount, round = true)} this period"
                    else -> "No matching transactions in this period yet — future matches appear automatically."
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = previewBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_keywords_preview")
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.labelMedium,
                        color = previewContent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Budget Amount Field
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.all { it.isDigit() || it == '.' }) {
                        if (input.count { it == '.' } <= 1) {
                            amountText = input
                        }
                    }
                },
                label = { Text(if (isGoal) "Target Amount (₹)" else "Budget Limit (₹)") },
                placeholder = { Text("0") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_amount_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (isGoal) {
                Text(
                    text = "Tracking Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "CUMULATIVE" to "Cumulative",
                        "REPEATING" to "Repeating"
                    ).forEach { (modeKey, modeLabel) ->
                        val isSelected = goalTrackingMode == modeKey
                        ElevatedFilterChip(
                            selected = isSelected,
                            onClick = { goalTrackingMode = modeKey },
                            label = { Text(modeLabel) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("goal_mode_${modeKey.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (goalTrackingMode == "CUMULATIVE") {
                        "Builds up continuously over time until you hit the target."
                    } else {
                        "Resets every period (weekly, monthly, or yearly)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (goalTrackingMode == "CUMULATIVE") {
                    Spacer(modifier = Modifier.height(14.dp))
                    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showTargetDatePicker = true }
                            .testTag("goal_target_date_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Target Date (Optional)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = targetDateMillis?.let { dateFormat.format(it) } ?: "No deadline",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (targetDateMillis != null) {
                                IconButton(
                                    onClick = { targetDateMillis = null },
                                    modifier = Modifier.testTag("goal_clear_target_date")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear target date",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isGoal || goalTrackingMode == "REPEATING") {
                if (isGoal) Spacer(modifier = Modifier.height(14.dp))
                // Period Selection
                Text(
                    text = if (isGoal) "Goal Period" else "Budget Period",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("MONTHLY" to "Monthly", "WEEKLY" to "Weekly", "YEARLY" to "Yearly").forEach { (periodKey, periodLabel) ->
                        val isSelected = selectedPeriod == periodKey
                        ElevatedFilterChip(
                            selected = isSelected,
                            onClick = { selectedPeriod = periodKey },
                            label = { Text(periodLabel) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (selectedPeriod == "MONTHLY") {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = startDay,
                        onValueChange = { input ->
                            if (input.isEmpty() || (input.all { it.isDigit() } && (input.toIntOrNull() ?: 0) in 1..28)) {
                                startDay = input
                            }
                        },
                        label = { Text("Month Start Day (1-28)") },
                        placeholder = { Text("1 (e.g. 1st of every month)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Limit Total Type Card (Cashew Screenshot 4 style!)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Limit total",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Progress preview bar (25% preview as seen in Screenshot 4)
                    val previewSpent = 25
                    val previewTotal = 100
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.25f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = "25%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(end = 6.dp),
                                fontSize = 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Options: Contributed vs Remaining
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { limitTotalType = "CONTRIBUTED" }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = limitTotalType == "CONTRIBUTED",
                            onClick = { limitTotalType = "CONTRIBUTED" }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isGoal) "• ₹$previewSpent allocated / ₹$previewTotal" else "• ₹$previewSpent / ₹$previewTotal",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isGoal) "Displays total allocated toward this goal" else "Displays contributed amount spent",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { limitTotalType = "REMAINING" }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = limitTotalType == "REMAINING",
                            onClick = { limitTotalType = "REMAINING" }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "• ₹${previewTotal - previewSpent} left / ₹$previewTotal",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isGoal) "Displays remaining amount to reach goal" else "Displays remaining amount left to spend",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
            val finalCategoryForCheck =
                if (selectedCategory == "All Expenses" || selectedCategory == "All Savings") "ALL" else selectedCategory
            val adjustmentPlan = remember(
                name,
                finalCategoryForCheck,
                parsedAmount,
                selectedPeriod,
                budgetType,
                isTargeted,
                keywordsText,
                existingBudgets,
                existingBudget?.id
            ) {
                BudgetCalculator.computeBudgetLimitAdjustment(
                    name = name,
                    categoryName = finalCategoryForCheck,
                    amount = parsedAmount,
                    period = selectedPeriod,
                    budgetType = budgetType,
                    matchKeywords = if (isTargeted) keywordsText else null,
                    existingBudgets = existingBudgets,
                    editingBudgetId = existingBudget?.id
                )
            }

            if (!isGoal && adjustmentPlan.warningMessage != null) {
                val warnColor = Color(0xFFF59E0B)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = warnColor.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, warnColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("budget_limit_adjustment_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Limit Adjustment Warning",
                            tint = Color(0xFFB45309),
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(20.dp)
                        )
                        Text(
                            text = adjustmentPlan.warningMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existingBudget != null && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete")
                    }
                }

                val isAmountValid = parsedAmount > 0.0
                val hasValidKeywords = !isTargeted || BudgetCalculator.parseMatchKeywords(keywordsText).isNotEmpty()
                val canSave = isAmountValid && hasValidKeywords

                Button(
                    onClick = {
                        val amount = amountText.toDoubleOrNull() ?: return@Button
                        if (amount <= 0.0) return@Button
                        val finalKeywords = if (isTargeted) BudgetCalculator.normalizeMatchKeywords(keywordsText) else null
                        if (isTargeted && finalKeywords == null) return@Button
                        val startDayInt = startDay.toIntOrNull() ?: 1
                        val finalCategory = if (isGoal) {
                            "ALL"
                        } else if (selectedCategory == "All Expenses" || selectedCategory == "All Savings") {
                            "ALL"
                        } else {
                            selectedCategory
                        }
                        val finalName = if (name.isBlank()) (if (isGoal) "New Goal" else finalCategory) else name.trim()
                        val catEntity = categories.find { it.name.equals(finalCategory, ignoreCase = true) }

                        onSave(
                            finalName,
                            finalCategory,
                            amount,
                            selectedPeriod,
                            startDayInt,
                            limitTotalType,
                            spendingLimitType,
                            budgetType,
                            if (isGoal) (existingBudget?.colorHex ?: "#2E7D32") else catEntity?.colorHex,
                            if (isGoal) (existingBudget?.iconName ?: "ic_savings") else catEntity?.iconName,
                            finalKeywords,
                            if (isGoal) goalTrackingMode else null,
                            if (isGoal && goalTrackingMode == "CUMULATIVE") targetDateMillis else null
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(if (existingBudget != null && onDelete != null) 1.5f else 1f)
                        .height(52.dp)
                        .testTag("save_budget_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            existingBudget == null && isGoal -> "Create Goal"
                            existingBudget == null -> "Create Budget"
                            else -> "Save Changes"
                        }
                    )
                }
            }
        }
    }

    if (showTargetDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showTargetDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        targetDateMillis = datePickerState.selectedDateMillis
                        showTargetDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTargetDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
