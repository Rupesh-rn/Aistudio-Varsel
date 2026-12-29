package com.varsel.expensetracker.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.varsel.expensetracker.data.local.entity.PayeeRuleEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayeeRulesListView(
    rules: List<PayeeRuleEntity>,
    emptyMessage: String,
    onEdit: (PayeeRuleEntity) -> Unit,
    onDelete: (PayeeRuleEntity) -> Unit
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
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(rules, key = { it.patternKey }) { rule ->
                val isMerchant = rule.payeeType.equals("MERCHANT", ignoreCase = true)
                val isPerson = rule.payeeType.equals("PERSON", ignoreCase = true)
                val icon = when {
                    isMerchant -> Icons.Default.Storefront
                    isPerson -> Icons.Default.Person
                    else -> Icons.Default.Label
                }
                val accentColor = when {
                    isMerchant -> MaterialTheme.colorScheme.primary
                    isPerson -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                }
                val typeLabel = when {
                    isMerchant -> "Merchant"
                    isPerson -> "Person"
                    else -> null
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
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
                                        text = rule.patternKey,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (typeLabel != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accentColor.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = typeLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = accentColor
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (!rule.displayName.isNullOrBlank()) {
                                Text(
                                    text = "Grouped as: ${rule.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { onEdit(rule) },
                            modifier = Modifier.testTag("edit_payee_rule_${rule.patternKey}_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit payee rule",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDelete(rule) },
                            modifier = Modifier.testTag("delete_payee_rule_${rule.patternKey}_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete payee rule",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditPayeeRuleDialog(
    initialRule: PayeeRuleEntity?,
    onDismiss: () -> Unit,
    onSave: (originalKey: String?, patternKey: String, displayName: String?, payeeType: String?) -> Unit
) {
    var patternKey by remember { mutableStateOf(initialRule?.patternKey ?: "") }
    var displayName by remember { mutableStateOf(initialRule?.displayName ?: "") }
    var selectedType by remember { mutableStateOf(initialRule?.payeeType) }
    var isPatternError by remember { mutableStateOf(false) }
    var isMissingOverrideError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 540.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = if (initialRule == null) "Add Payee Rule" else "Edit Payee Rule",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Used in Reports → Payees to rename, merge, or classify payees as Merchant or Person. Does not change transaction categories.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = patternKey,
                        onValueChange = {
                            patternKey = it
                            isPatternError = it.isBlank()
                        },
                        label = { Text("UPI ID or Payee Key *") },
                        placeholder = { Text("e.g. q12345678@ybl or sri thirum") },
                        isError = isPatternError,
                        supportingText = {
                            Text("Matched case-insensitively against unmasked UPI handles or extracted payee names.")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payee_rule_pattern_input")
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it
                            if (it.isNotBlank() || selectedType != null) {
                                isMissingOverrideError = false
                            }
                        },
                        label = { Text("Display Name Override (Optional)") },
                        placeholder = { Text("e.g. Cafe Global") },
                        supportingText = {
                            Text("Two keys with the same display name are automatically merged in Reports.")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payee_rule_display_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Payee Type Override",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedType == null,
                                onClick = {
                                    selectedType = null
                                    if (displayName.isBlank()) isMissingOverrideError = false
                                },
                                label = { Text("Auto") },
                                modifier = Modifier.testTag("payee_rule_type_auto")
                            )
                            FilterChip(
                                selected = selectedType == "MERCHANT",
                                onClick = {
                                    selectedType = "MERCHANT"
                                    isMissingOverrideError = false
                                },
                                label = { Text("Merchant") },
                                modifier = Modifier.testTag("payee_rule_type_merchant")
                            )
                            FilterChip(
                                selected = selectedType == "PERSON",
                                onClick = {
                                    selectedType = "PERSON"
                                    isMissingOverrideError = false
                                },
                                label = { Text("Person") },
                                modifier = Modifier.testTag("payee_rule_type_person")
                            )
                        }
                        if (isMissingOverrideError) {
                            Text(
                                text = "Enter a display name or pick Merchant / Person.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                            if (patternKey.isBlank()) {
                                isPatternError = true
                                return@Button
                            }
                            if (displayName.isBlank() && selectedType == null) {
                                isMissingOverrideError = true
                                return@Button
                            }
                            onSave(
                                initialRule?.patternKey,
                                patternKey.trim(),
                                displayName.trim().ifBlank { null },
                                selectedType
                            )
                        },
                        modifier = Modifier.testTag("save_payee_rule_button")
                    ) {
                        Text(if (initialRule == null) "Create Rule" else "Save Rule")
                    }
                }
            }
        }
    }
}
