package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.domain.engine.PayeeBreakdownResult
import com.varsel.expensetracker.domain.engine.PayeeFilter
import com.varsel.expensetracker.domain.engine.PayeeSummary
import com.varsel.expensetracker.domain.engine.PayeeType
import com.varsel.expensetracker.ui.components.MerchantBrandLogoCatalog
import com.varsel.expensetracker.ui.components.MerchantBrandLogoTile
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.RegisterBackdropBlur
import com.varsel.expensetracker.ui.motion.rememberAnimatedProgress
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.util.Locale

private const val TOP_PAYEES_PREVIEW_COUNT = 5

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PayeeBreakdownSection(
    breakdown: PayeeBreakdownResult,
    selectedFilter: PayeeFilter,
    onFilterSelected: (PayeeFilter) -> Unit,
    onPayeeClick: (PayeeSummary) -> Unit,
    isIncome: Boolean = false,
    modifier: Modifier = Modifier
) {
    val formatter = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val isDark = MaterialTheme.colorScheme.isDark
    var showAllSheet by remember { mutableStateOf(false) }

    val filteredPayees = remember(breakdown.payees, selectedFilter) {
        when (selectedFilter) {
            PayeeFilter.ALL -> breakdown.payees
            PayeeFilter.MERCHANTS -> breakdown.payees.filter { it.type == PayeeType.MERCHANT }
            PayeeFilter.PEOPLE -> breakdown.payees.filter { it.type == PayeeType.PERSON }
        }
    }

    val merchantCount = remember(breakdown.payees) {
        breakdown.payees.count { it.type == PayeeType.MERCHANT }
    }
    val personCount = remember(breakdown.payees) {
        breakdown.payees.count { it.type == PayeeType.PERSON }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Shape-morphing M3 Expressive filter toggles (All / Merchants / People)
        if (breakdown.payees.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PayeeFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        PayeeFilter.ALL -> breakdown.payees.size
                        PayeeFilter.MERCHANTS -> merchantCount
                        PayeeFilter.PEOPLE -> personCount
                    }
                    val label = if (filter == PayeeFilter.ALL) {
                        "All ($count)"
                    } else {
                        "${filter.label} ($count)"
                    }
                    val isSelected = selectedFilter == filter

                    ToggleButton(
                        checked = isSelected,
                        onCheckedChange = { onFilterSelected(filter) },
                        shapes = ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.MinHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("payee_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        val maxRowAmount = remember(filteredPayees) {
            filteredPayees.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1.0) ?: 1.0
        }

        when {
            breakdown.payees.isEmpty() && breakdown.unrecognized == null -> {
                Text(
                    text = if (isIncome) {
                        "No payer data for this period."
                    } else {
                        "No merchant or payee data for this period."
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            filteredPayees.isEmpty() && selectedFilter != PayeeFilter.ALL -> {
                Text(
                    text = "No ${selectedFilter.label.lowercase()} found in this period.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> {
                val preview = filteredPayees.take(TOP_PAYEES_PREVIEW_COUNT)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    preview.forEachIndexed { index, payee ->
                        PayeeRow(
                            payee = payee,
                            maxAmount = maxRowAmount,
                            formatter = formatter,
                            delayMillis = index.coerceAtMost(6) * 35,
                            onClick = { onPayeeClick(payee) }
                        )

                        if (index < preview.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 52.dp, end = 6.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDark) 0.25f else 0.4f
                                )
                            )
                        }
                    }

                    // Optional subtle "Other / Unrecognized" bucket row
                    val unrecognized = breakdown.unrecognized
                    if (selectedFilter == PayeeFilter.ALL && unrecognized != null) {
                        if (preview.isNotEmpty()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 52.dp, end = 6.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDark) 0.25f else 0.4f
                                )
                            )
                        }
                        PayeeRow(
                            payee = unrecognized,
                            maxAmount = maxRowAmount.coerceAtLeast(unrecognized.totalAmount),
                            formatter = formatter,
                            delayMillis = 180,
                            onClick = { onPayeeClick(unrecognized) }
                        )
                    }
                }

                if (filteredPayees.size > TOP_PAYEES_PREVIEW_COUNT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = { showAllSheet = true },
                            modifier = Modifier.testTag("payee_see_all_button")
                        ) {
                            Text(
                                text = "See all ${filteredPayees.size} payees",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAllSheet) {
        AllPayeesBottomSheet(
            payees = filteredPayees,
            unrecognized = if (selectedFilter == PayeeFilter.ALL) breakdown.unrecognized else null,
            filter = selectedFilter,
            isIncome = isIncome,
            formatter = formatter,
            onDismiss = { showAllSheet = false },
            onPayeeClick = { payee ->
                showAllSheet = false
                onPayeeClick(payee)
            }
        )
    }
}

@Composable
private fun PayeeRow(
    payee: PayeeSummary,
    maxAmount: Double,
    formatter: NumberFormat,
    delayMillis: Int,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val isUnrecognized = payee.type == PayeeType.UNRECOGNIZED
    val accentColor = when (payee.type) {
        PayeeType.MERCHANT -> CategoryPalette.colorFor(payee.primaryCategory)
        PayeeType.PERSON -> MaterialTheme.colorScheme.secondary
        PayeeType.UNRECOGNIZED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeBg = accentColor.copy(alpha = if (isDark) 0.18f else 0.12f)
    val icon = when (payee.type) {
        PayeeType.MERCHANT -> Icons.Outlined.Storefront
        PayeeType.PERSON -> Icons.Outlined.Person
        PayeeType.UNRECOGNIZED -> Icons.Outlined.QuestionMark
    }

    val visitsLabel = if (payee.transactionCount == 1) "1 visit" else "${payee.transactionCount} visits"
    val subtitle = if (isUnrecognized) {
        "${payee.transactionCount} transaction${if (payee.transactionCount == 1) "" else "s"} · tap to name & save rule"
    } else {
        "${payee.primaryCategory} · $visitsLabel · ${formatter.format(payee.averageAmount)} avg"
    }

    val progressFraction = (payee.totalAmount / maxAmount).toFloat().coerceIn(0.02f, 1f)
    val animatedProgress = rememberAnimatedProgress(
        targetValue = progressFraction,
        durationMillis = 480,
        delayMillis = delayMillis
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 11.dp)
            .testTag("payee_row_${payee.key.take(24)}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val brandLogoRes = remember(payee.type, payee.displayName) {
            if (payee.type == PayeeType.MERCHANT) {
                MerchantBrandLogoCatalog.getBrandLogo(payee.displayName)
            } else {
                null
            }
        }
        if (brandLogoRes != null) {
            MerchantBrandLogoTile(
                logoRes = brandLogoRes,
                contentDescription = "${payee.displayName} logo",
                size = 36.dp,
                cornerRadius = 10.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = payee.type.name,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = payee.displayName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isUnrecognized) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = animatedProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = formatter.format(payee.totalAmount),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "%.1f%%".format(Locale.ENGLISH, payee.sharePercent),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllPayeesBottomSheet(
    payees: List<PayeeSummary>,
    unrecognized: PayeeSummary?,
    filter: PayeeFilter,
    isIncome: Boolean,
    formatter: NumberFormat,
    onDismiss: () -> Unit,
    onPayeeClick: (PayeeSummary) -> Unit
) {
    RegisterBackdropBlur()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val displayed = remember(payees, unrecognized, query) {
        val base = if (unrecognized != null) payees + unrecognized else payees
        val trimmed = query.trim().lowercase(Locale.ENGLISH)
        if (trimmed.isBlank()) {
            base
        } else {
            base.filter {
                it.displayName.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    it.primaryCategory.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    (it.unmaskedVpa?.lowercase(Locale.ENGLISH)?.contains(trimmed) == true)
            }
        }
    }
    val maxAmount = remember(displayed) {
        displayed.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1.0) ?: 1.0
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
                .fillMaxHeight(0.82f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isIncome) {
                        "All Payers (${displayed.size})"
                    } else if (filter == PayeeFilter.ALL) {
                        "All Payees (${displayed.size})"
                    } else {
                        "All ${filter.label} (${displayed.size})"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search merchant, person, or UPI ID") },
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
                    .testTag("all_payees_search_input")
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(displayed, key = { _, item -> item.key }) { index, payee ->
                    PayeeRow(
                        payee = payee,
                        maxAmount = maxAmount,
                        formatter = formatter,
                        delayMillis = index.coerceAtMost(8) * 20,
                        onClick = { onPayeeClick(payee) }
                    )
                    if (index < displayed.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 52.dp, end = 6.dp),
                            thickness = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}
