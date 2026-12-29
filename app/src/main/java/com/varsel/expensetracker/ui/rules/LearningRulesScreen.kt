package com.varsel.expensetracker.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.data.local.entity.CustomRuleEntity
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningRulesScreen(
    viewModel: LearningRulesViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeFeedbackMessage()
        }
    }

    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<CustomRuleEntity?>(null) }
    var ruleToDelete by remember { mutableStateOf<CustomRuleEntity?>(null) }

    var showPayeeRuleDialog by remember { mutableStateOf(false) }
    var editingPayeeRule by remember { mutableStateOf<PayeeRuleEntity?>(null) }
    var payeeRuleToDelete by remember { mutableStateOf<PayeeRuleEntity?>(null) }

    val isTransactionTab = uiState.selectedTab == LearningRulesTab.TRANSACTION_RULES

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Learning Rules",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("learning_rules_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (isTransactionTab) {
                        editingRule = null
                        showRuleDialog = true
                    } else {
                        editingPayeeRule = null
                        showPayeeRuleDialog = true
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(if (isTransactionTab) "Add Transaction Rule" else "Add Payee Rule")
                },
                modifier = Modifier.testTag("add_learning_rule_fab")
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            PrimaryTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = isTransactionTab,
                    onClick = { viewModel.selectTab(LearningRulesTab.TRANSACTION_RULES) },
                    text = { Text("Transaction (${uiState.totalRuleCount})") },
                    icon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null) },
                    modifier = Modifier.testTag("learning_rules_transaction_tab")
                )
                Tab(
                    selected = !isTransactionTab,
                    onClick = { viewModel.selectTab(LearningRulesTab.PAYEE_RULES) },
                    text = { Text("Payees (${uiState.totalPayeeRuleCount})") },
                    icon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                    modifier = Modifier.testTag("learning_rules_payee_tab")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isTransactionTab) Icons.Default.AutoFixHigh else Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTransactionTab) {
                                "${uiState.totalRuleCount} transaction import rule${if (uiState.totalRuleCount == 1) "" else "s"}"
                            } else {
                                "${uiState.totalPayeeRuleCount} report payee rule${if (uiState.totalPayeeRuleCount == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTransactionTab) {
                                "Saved from Transaction Details · Auto-assigns category & optional title on future imports."
                            } else {
                                "Saved from Reports → Payees · Renames, merges & classifies Merchant/Person in Reports."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = {
                    Text(
                        if (isTransactionTab) {
                            "Search patterns, titles or categories..."
                        } else {
                            "Search UPI IDs, names or Merchant/Person..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("learning_rules_search_input")
            )

            when (uiState.selectedTab) {
                LearningRulesTab.TRANSACTION_RULES -> {
                    CustomRulesListView(
                        rules = uiState.customRules,
                        totalRuleCount = uiState.totalRuleCount,
                        categories = uiState.allCategories,
                        emptyMessage = if (uiState.searchQuery.isBlank()) {
                            "No transaction rules created yet."
                        } else {
                            "No matching transaction rules."
                        },
                        onApplyAll = { viewModel.previewApplyAllRules() },
                        onApplyRule = { viewModel.previewApplyRule(it) },
                        onEdit = {
                            editingRule = it
                            showRuleDialog = true
                        },
                        onDelete = { ruleToDelete = it }
                    )
                }

                LearningRulesTab.PAYEE_RULES -> {
                    PayeeRulesListView(
                        rules = uiState.payeeRules,
                        emptyMessage = if (uiState.searchQuery.isBlank()) {
                            "No payee rules yet.\nRename, merge, or mark a payee in Reports → Payees, or tap Add Payee Rule."
                        } else {
                            "No matching payee rules."
                        },
                        onEdit = {
                            editingPayeeRule = it
                            showPayeeRuleDialog = true
                        },
                        onDelete = { payeeRuleToDelete = it }
                    )
                }
            }
        }
    }

    if (showRuleDialog) {
        AddEditRuleDialog(
            initialRule = editingRule,
            availableCategories = uiState.allCategories,
            onDismiss = {
                showRuleDialog = false
                editingRule = null
            },
            onSave = { id, pattern, desc, categoryName ->
                viewModel.saveCustomRule(
                    id = id,
                    merchantPattern = pattern,
                    displayDescription = desc,
                    categoryName = categoryName
                )
                showRuleDialog = false
                editingRule = null
            }
        )
    }

    if (showPayeeRuleDialog) {
        AddEditPayeeRuleDialog(
            initialRule = editingPayeeRule,
            onDismiss = {
                showPayeeRuleDialog = false
                editingPayeeRule = null
            },
            onSave = { originalKey, patternKey, displayName, payeeType ->
                viewModel.savePayeeRule(
                    originalKey = originalKey,
                    patternKey = patternKey,
                    displayName = displayName,
                    payeeType = payeeType
                )
                showPayeeRuleDialog = false
                editingPayeeRule = null
            }
        )
    }

    ruleToDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { ruleToDelete = null },
            title = { Text("Delete Transaction Rule") },
            text = {
                Text("Are you sure you want to delete the transaction rule for pattern \"${rule.pattern}\"?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomRule(rule)
                        ruleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { ruleToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    payeeRuleToDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { payeeRuleToDelete = null },
            title = { Text("Delete Payee Rule") },
            text = {
                Text("Are you sure you want to delete the payee rule for \"${rule.patternKey}\"? Reports will revert to automatic extraction for this key.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePayeeRule(rule)
                        payeeRuleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { payeeRuleToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    uiState.applyPreview?.let { preview ->
        ApplyRulesConfirmDialog(
            preview = preview,
            onToggleUncategorizedOnly = viewModel::setApplyUncategorizedOnly,
            onToggleUpdateDescriptions = viewModel::setApplyUpdateDescriptions,
            onConfirm = viewModel::confirmApplyRules,
            onDismiss = viewModel::dismissApplyDialog
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomRulesListView(
    rules: List<CustomRuleEntity>,
    totalRuleCount: Int,
    categories: List<CategoryEntity>,
    emptyMessage: String,
    onApplyAll: () -> Unit,
    onApplyRule: (CustomRuleEntity) -> Unit,
    onEdit: (CustomRuleEntity) -> Unit,
    onDelete: (CustomRuleEntity) -> Unit
) {
    if (rules.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (totalRuleCount > 0) {
                item(key = "apply_all_rules_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Match past imports anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onApplyAll,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("apply_all_rules_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Apply All",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            items(rules, key = { it.id }) { rule ->
                val matchedCategory = categories.firstOrNull { it.name.equals(rule.categoryName, ignoreCase = true) }
                val categoryColor = matchedCategory?.colorHex?.let {
                    try {
                        Color(android.graphics.Color.parseColor(it))
                    } catch (e: Exception) {
                        null
                    }
                } ?: MaterialTheme.colorScheme.primary

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = rule.pattern,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "→",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = categoryColor.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = rule.categoryName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = categoryColor
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                if (rule.displayDescription.isNotBlank() && rule.displayDescription != rule.pattern) {
                                    Text(
                                        text = "Display Name: ${rule.displayDescription}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onApplyRule(rule) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_rule_${rule.id}_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Apply to past",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEdit(rule) },
                                    modifier = Modifier.testTag("edit_rule_${rule.id}_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit rule",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(rule) },
                                    modifier = Modifier.testTag("delete_rule_${rule.id}_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete rule",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun ApplyRulesConfirmDialog(
    preview: RuleApplyPreviewState,
    onToggleUncategorizedOnly: (Boolean) -> Unit,
    onToggleUpdateDescriptions: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeCount = preview.activeUpdates.size
    val totalCount = preview.currentAllUpdates.size
    val uncategorizedCount = preview.currentUncategorizedUpdates.size
    val hasAnyUpdates = preview.hasAnyUpdates
    val targetLabel = if (preview.isAllRules) {
        "Apply All Smart Rules"
    } else {
        "Apply \"${preview.targetRule?.pattern.orEmpty()}\""
    }

    AlertDialog(
        onDismissRequest = { if (!preview.isApplying) onDismiss() },
        title = { Text(targetLabel) },
        text = {
            if (preview.isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Checking existing transactions…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (!hasAnyUpdates) {
                Text(
                    text = "All matching transactions are already up to date.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val summaryText = if (preview.isAllRules) {
                        "Update $activeCount existing transaction${if (activeCount == 1) "" else "s"} with matching Smart Rules?"
                    } else {
                        val rule = preview.targetRule
                        val targetDetail = if (preview.updateDescriptions) {
                            "${rule?.categoryName.orEmpty()} · ${rule?.displayDescription.orEmpty()}"
                        } else {
                            rule?.categoryName.orEmpty()
                        }
                        "Update $activeCount existing transaction${if (activeCount == 1) "" else "s"} to $targetDetail?"
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (preview.updateDescriptions) {
                            "Descriptions and categories are updated. Amounts, dates, notes, roles, and links stay untouched."
                        } else {
                            "Only categories are updated. Descriptions, amounts, dates, notes, roles, and links stay untouched."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onToggleUncategorizedOnly(!preview.uncategorizedOnly) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = preview.uncategorizedOnly,
                            onCheckedChange = onToggleUncategorizedOnly
                        )
                        Column {
                            Text(
                                text = "Uncategorized only ($uncategorizedCount)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Turn off to update all $totalCount matching rows",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("apply_rules_rename_toggle")
                            .clickable { onToggleUpdateDescriptions(!preview.updateDescriptions) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = preview.updateDescriptions,
                            onCheckedChange = onToggleUpdateDescriptions
                        )
                        Column {
                            Text(
                                text = "Also rename descriptions",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Off by default to keep original descriptions intact",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!preview.isScanning && hasAnyUpdates) {
                Button(
                    onClick = onConfirm,
                    enabled = activeCount > 0 && !preview.isApplying,
                    modifier = Modifier.testTag("confirm_apply_rules_button")
                ) {
                    if (preview.isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (activeCount == 1) "Update 1" else "Update $activeCount")
                    }
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        },
        dismissButton = {
            if (!preview.isScanning && hasAnyUpdates) {
                TextButton(onClick = onDismiss, enabled = !preview.isApplying) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditRuleDialog(
    initialRule: CustomRuleEntity?,
    availableCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (id: Long, pattern: String, desc: String, categoryName: String) -> Unit
) {
    var pattern by remember { mutableStateOf(initialRule?.pattern ?: "") }
    var description by remember { mutableStateOf(initialRule?.displayDescription ?: "") }
    var selectedCategoryName by remember {
        mutableStateOf(initialRule?.categoryName ?: availableCategories.firstOrNull()?.name ?: "")
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var isPatternError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Text(
                    text = if (initialRule == null) "Add Transaction Rule" else "Edit Transaction Rule",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Used in Transaction Details & statement imports to auto-assign category and optional title. Does not change Reports payee grouping.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = {
                            pattern = it
                            isPatternError = it.isBlank()
                        },
                        label = { Text("Merchant / Description Pattern *") },
                        placeholder = { Text("e.g. NETFLIX, UBER, STARBUCKS") },
                        isError = isPatternError,
                        supportingText = {
                            Text("Transactions containing this text will be auto-categorized.")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Clean Display Title (Optional)") },
                        placeholder = { Text("e.g. Netflix Subscription") },
                        supportingText = {
                            Text("Replaces ugly bank statement text with this clean readable name.")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCategoryName.ifBlank { "Select Target Category" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Category *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                        )

                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val color = try {
                                                Color(android.graphics.Color.parseColor(cat.colorHex))
                                            } catch (e: Exception) {
                                                MaterialTheme.colorScheme.primary
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                            )
                                            Text(cat.name)
                                            Text(
                                                "(${cat.type})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedCategoryName = cat.name
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (pattern.isBlank()) {
                                isPatternError = true
                                return@Button
                            }
                            if (selectedCategoryName.isBlank()) {
                                return@Button
                            }
                            onSave(
                                initialRule?.id ?: 0L,
                                pattern.trim(),
                                description.trim(),
                                selectedCategoryName.trim()
                            )
                        }
                    ) {
                        Text(if (initialRule == null) "Create Rule" else "Save Rule")
                    }
                }
            }
        }
    }
}
