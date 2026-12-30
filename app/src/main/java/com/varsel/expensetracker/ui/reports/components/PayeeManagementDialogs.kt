package com.varsel.expensetracker.ui.reports.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.domain.engine.PayeeSummary
import com.varsel.expensetracker.domain.engine.PayeeType
import com.varsel.expensetracker.ui.components.MerchantBrandLogoCatalog
import com.varsel.expensetracker.ui.components.MerchantBrandLogoTile
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.RegisterBackdropBlur
import com.varsel.expensetracker.ui.reports.CategoryDrillDownItem
import java.text.NumberFormat
import java.util.Locale

@Composable
fun PayeeActionBar(
    payeeType: PayeeType,
    hasMergeCandidates: Boolean,
    isCustomized: Boolean,
    onRenameClick: () -> Unit,
    onMergeClick: () -> Unit,
    onToggleType: (PayeeType) -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nextType = if (payeeType == PayeeType.MERCHANT) PayeeType.PERSON else PayeeType.MERCHANT
    val typeLabel = if (payeeType == PayeeType.MERCHANT) "Merchant" else "Person"
    val typeIcon = if (payeeType == PayeeType.MERCHANT) Icons.Outlined.Storefront else Icons.Outlined.Person

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            onClick = onRenameClick,
            label = { Text("Rename") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            modifier = Modifier.testTag("payee_action_rename")
        )

        if (hasMergeCandidates) {
            AssistChip(
                onClick = onMergeClick,
                label = { Text("Merge") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MergeType,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("payee_action_merge")
            )
        }

        FilterChip(
            selected = true,
            onClick = { onToggleType(nextType) },
            label = { Text(typeLabel) },
            leadingIcon = {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = "Switch to ${if (nextType == PayeeType.MERCHANT) "Merchant" else "Person"}",
                    modifier = Modifier.size(16.dp)
                )
            },
            modifier = Modifier.testTag("payee_action_toggle_type")
        )

        if (isCustomized) {
            AssistChip(
                onClick = onResetClick,
                label = { Text("Reset") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("payee_action_reset")
            )
        }
    }
}

@Composable
fun RenamePayeeDialog(
    currentName: String,
    unmaskedVpa: String?,
    onDismiss: () -> Unit,
    onConfirm: (newName: String, saveRule: Boolean) -> Unit
) {
    var nameInput by remember(currentName) { mutableStateOf(currentName) }
    var saveRule by remember { mutableStateOf(true) }
    val trimmed = nameInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename Payee",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_payee_input")
                )

                if (!unmaskedVpa.isNullOrBlank()) {
                    Text(
                        text = "UPI ID: $unmaskedVpa",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { saveRule = !saveRule }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = saveRule,
                        onCheckedChange = { saveRule = it },
                        modifier = Modifier.testTag("rename_payee_save_rule_checkbox")
                    )
                    Text(
                        text = "Save rule for future imports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed, saveRule) },
                enabled = trimmed.isNotBlank() && trimmed != currentName.trim(),
                modifier = Modifier.testTag("rename_payee_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergePayeeBottomSheet(
    sourceName: String,
    sourceAmount: Double,
    sourceCount: Int,
    candidates: List<PayeeSummary>,
    onDismiss: () -> Unit,
    onSelectTarget: (PayeeSummary) -> Unit
) {
    RegisterBackdropBlur()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formatter = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(candidates, query) {
        val q = query.trim().lowercase(Locale.ENGLISH)
        if (q.isBlank()) {
            candidates
        } else {
            candidates.filter {
                it.displayName.lowercase(Locale.ENGLISH).contains(q) ||
                    it.primaryCategory.lowercase(Locale.ENGLISH).contains(q) ||
                    (it.unmaskedVpa?.lowercase(Locale.ENGLISH)?.contains(q) == true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Merge \"$sourceName\" into…",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Combines ${formatter.format(sourceAmount)} ($sourceCount txn${if (sourceCount == 1) "" else "s"}) with the selected payee.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search payee to merge into") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("merge_payee_search_input")
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching payees found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.key }) { target ->
                        val combinedTotal = target.totalAmount + sourceAmount
                        val combinedCount = target.transactionCount + sourceCount
                        val accentColor = if (target.type == PayeeType.MERCHANT) {
                            CategoryPalette.colorFor(target.primaryCategory)
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                        val icon = if (target.type == PayeeType.MERCHANT) {
                            Icons.Outlined.Storefront
                        } else {
                            Icons.Outlined.Person
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTarget(target) }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .testTag("merge_target_${target.key.take(24)}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val brandLogoRes = remember(target.type, target.displayName) {
                                if (target.type == PayeeType.MERCHANT) {
                                    MerchantBrandLogoCatalog.getBrandLogo(target.displayName)
                                } else {
                                    null
                                }
                            }
                            if (brandLogoRes != null) {
                                MerchantBrandLogoTile(
                                    logoRes = brandLogoRes,
                                    contentDescription = "${target.displayName} logo",
                                    size = 36.dp,
                                    cornerRadius = 10.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = target.type.name,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = target.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "After merge: ${formatter.format(combinedTotal)} · $combinedCount txn${if (combinedCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp, end = 8.dp),
                            thickness = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignUnrecognizedPayeeDialog(
    item: CategoryDrillDownItem,
    onDismiss: () -> Unit,
    onOpenDetails: () -> Unit,
    onConfirm: (payeeName: String, type: PayeeType, saveRule: Boolean) -> Unit
) {
    val formatter = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val rawText = remember(item) {
        item.rawDescription?.takeIf { it.isNotBlank() } ?: item.description
    }
    var nameInput by remember(item.transactionId) { mutableStateOf("") }
    var selectedType by remember(item.transactionId) { mutableStateOf(PayeeType.MERCHANT) }
    var saveRule by remember(item.transactionId) { mutableStateOf(true) }
    val trimmed = nameInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Assign Payee Name",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Bank narration · ${formatter.format(item.amount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = rawText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Merchant or person name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assign_payee_name_input")
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val types = listOf(PayeeType.MERCHANT to "Merchant", PayeeType.PERSON to "Person")
                    types.forEachIndexed { index, (type, label) ->
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                            modifier = Modifier.testTag("assign_payee_type_${type.name.lowercase()}")
                        ) {
                            Text(label)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { saveRule = !saveRule }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = saveRule,
                        onCheckedChange = { saveRule = it },
                        modifier = Modifier.testTag("assign_payee_save_rule_checkbox")
                    )
                    Text(
                        text = "Save rule for future imports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onOpenDetails,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.testTag("assign_payee_open_details_button")
                ) {
                    Text("Open transaction details")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed, selectedType, saveRule) },
                enabled = trimmed.isNotBlank(),
                modifier = Modifier.testTag("assign_payee_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
