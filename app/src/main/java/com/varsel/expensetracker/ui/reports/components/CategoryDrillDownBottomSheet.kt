package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.domain.engine.PayeeSummary
import com.varsel.expensetracker.domain.engine.PayeeType
import com.varsel.expensetracker.ui.components.CategoryIconGlyph
import com.varsel.expensetracker.ui.components.MerchantBrandLogoCatalog
import com.varsel.expensetracker.ui.components.MerchantBrandLogoTile
import com.varsel.expensetracker.ui.design.AppColors
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.RegisterBackdropBlur
import com.varsel.expensetracker.ui.reports.CategoryDrillDownItem
import com.varsel.expensetracker.ui.reports.CategoryDrillDownState
import com.varsel.expensetracker.ui.reports.ReportsFlow
import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDrillDownBottomSheet(
    state: CategoryDrillDownState,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectMonthFilter: (YearMonth?) -> Unit = {},
    onTransactionClick: (Long) -> Unit,
    onFinancialEventClick: (String) -> Unit,
    mergeCandidates: List<PayeeSummary> = emptyList(),
    onRenamePayee: (newName: String, saveRule: Boolean) -> Unit = { _, _ -> },
    onMergePayeeInto: (PayeeSummary) -> Unit = {},
    onSetPayeeType: (PayeeType) -> Unit = {},
    onResetPayee: () -> Unit = {},
    onAssignUnrecognizedPayee: (transactionId: Long, payeeName: String, type: PayeeType, saveRule: Boolean) -> Unit = { _, _, _, _ -> }
) {
    RegisterBackdropBlur(active = sheetState.targetValue != SheetValue.Hidden)
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMergeSheet by remember { mutableStateOf(false) }
    var itemToAssign by remember { mutableStateOf<CategoryDrillDownItem?>(null) }

    val availableMergeCandidates = remember(mergeCandidates, state.payeeKey, state.categoryName) {
        mergeCandidates.filter { candidate ->
            candidate.type != PayeeType.UNRECOGNIZED &&
                candidate.key != state.payeeKey &&
                !candidate.displayName.equals(state.categoryName, ignoreCase = true)
        }
    }

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("MMM dd, yyyy").withZone(ZoneId.systemDefault())
    }

    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("MMM yyyy")
    }

    val categoryColor = remember(state.categoryName) {
        CategoryPalette.colorFor(state.categoryName)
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
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            val filteredItems = state.filteredItems
            val isSearching = state.isSearching
            val displayedAmount = state.displayAmount
            val countText = if (isSearching) {
                "${filteredItems.size}/${state.items.size}"
            } else {
                "${state.items.size}"
            }

            val periodDisplay = remember(state.periodLabel, state.month) {
                val raw = state.periodLabel.ifBlank { state.month.format(monthFormatter) }
                val fullMonths = listOf(
                    "January" to "Jan", "February" to "Feb", "March" to "Mar",
                    "April" to "Apr", "May" to "May", "June" to "Jun",
                    "July" to "Jul", "August" to "Aug", "September" to "Sep",
                    "October" to "Oct", "November" to "Nov", "December" to "Dec"
                )
                fullMonths.fold(raw) { acc, (full, short) -> acc.replace(full, short) }
            }

            // Category Header Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = categoryColor.copy(alpha = 0.10f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val headerBrandLogoRes = remember(state.isPayeeMode, state.payeeType, state.categoryName) {
                        if (state.isPayeeMode && state.payeeType == PayeeType.MERCHANT) {
                            MerchantBrandLogoCatalog.getBrandLogo(state.categoryName)
                        } else {
                            null
                        }
                    }
                    if (headerBrandLogoRes != null) {
                        MerchantBrandLogoTile(
                            logoRes = headerBrandLogoRes,
                            contentDescription = "${state.categoryName} logo",
                            size = 46.dp,
                            cornerRadius = 12.dp
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = categoryColor.copy(alpha = 0.20f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CategoryIconGlyph(
                                    categoryOrIconKey = state.categoryName,
                                    contentDescription = state.categoryName,
                                    tint = categoryColor,
                                    iconSize = 24.dp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.categoryName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = categoryColor.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (state.flow == ReportsFlow.EXPENSES) "EXPENSES" else "INCOME",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = categoryColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }

                            // Dedicated Transaction Count Badge - ALWAYS visible even in long custom date ranges
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = if (isSearching) "$countText txns" else "$countText txn${if (state.items.size != 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        // Date Range / Period display row with calendar icon
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = periodDisplay,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = currencyFormatter.format(displayedAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (state.flow == ReportsFlow.EXPENSES) AppColors.Expense else AppColors.Income
                        )
                        Text(
                            text = if (isSearching) {
                                val pct = state.searchPercentOfCategory
                                val pctString = when {
                                    pct <= 0.0 -> "0%"
                                    pct >= 99.95 -> "100%"
                                    pct < 1.0 -> String.format(LocalLocale.current.platformLocale, "%.1f%%", pct)
                                    pct % 1.0 == 0.0 -> "${pct.toInt()}%"
                                    else -> "${Math.round(pct)}%"
                                }
                                "$pctString of category"
                            } else {
                                val contextLabel = if (state.isComparisonMode && state.comparisonMonths.isNotEmpty()) {
                                    "${state.comparisonMonths.size}M total"
                                } else {
                                    "total"
                                }
                                "${state.percentOfTotal.toInt()}% of $contextLabel"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (state.isComparisonMode && state.trendText != null) {
                            Spacer(modifier = Modifier.height(3.dp))
                            val isIncreasing = state.trendText.startsWith("+") || state.trendText.contains("New", ignoreCase = true)
                            val badgeColor = if (state.flow == ReportsFlow.EXPENSES) {
                                if (isIncreasing) AppColors.Expense else AppColors.Success
                            } else {
                                if (isIncreasing) AppColors.Success else AppColors.Expense
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = badgeColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = state.trendText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (state.isPayeeMode && !state.isUnrecognizedPayee) {
                PayeeActionBar(
                    payeeType = state.payeeType,
                    hasMergeCandidates = availableMergeCandidates.isNotEmpty(),
                    isCustomized = state.isPayeeCustomized,
                    onRenameClick = { showRenameDialog = true },
                    onMergeClick = { showMergeSheet = true },
                    onToggleType = onSetPayeeType,
                    onResetClick = onResetPayee
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else if (state.isPayeeMode && state.isUnrecognizedPayee) {
                Text(
                    text = "Tap any transaction below to assign a payee name and save a rule for future imports.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Search in ${state.categoryName}...")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = state.searchQuery.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.20f),
                    focusedIndicatorColor = categoryColor,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )

            // Dynamic Search Result Info Strip
            if (isSearching) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = categoryColor.copy(alpha = 0.08f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Found ${filteredItems.size} of ${state.items.size} transactions",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val pct = state.searchPercentOfCategory
                        val pctString = when {
                            pct <= 0.0 -> "0%"
                            pct >= 99.95 -> "100%"
                            pct < 1.0 -> String.format(LocalLocale.current.platformLocale, "%.1f%%", pct)
                            pct % 1.0 == 0.0 -> "${pct.toInt()}%"
                            else -> "${Math.round(pct)}%"
                        }

                        Text(
                            text = "$pctString of category",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = categoryColor
                        )
                    }
                }
            }

            // Quick Month Filter Chips for Comparison Mode
            if (state.isComparisonMode && state.comparisonMonths.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.selectedMonthFilter == null,
                        onClick = { onSelectMonthFilter(null) },
                        label = {
                            Text(
                                text = "All Months (${state.items.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (state.selectedMonthFilter == null) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    state.comparisonMonths.forEach { m ->
                        val countInMonth = state.items.count { it.month == m }
                        val isSelected = state.selectedMonthFilter == m
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) onSelectMonthFilter(null) else onSelectMonthFilter(m)
                            },
                            label = {
                                Text(
                                    text = "${m.format(DateTimeFormatter.ofPattern("MMM"))} ($countInMonth)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Transactions Breakdown List
            val shouldGroupByMonth = state.isComparisonMode || state.itemsByMonth.size > 1

            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (state.searchQuery.isNotBlank()) "No matching transactions found" else "No transactions for this category",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (shouldGroupByMonth) {
                        state.itemsByMonth.forEach { (m, monthItems) ->
                            val monthSubtotal = monthItems.sumOf { it.amount }
                            item(key = "header_${m}") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 2.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarMonth,
                                                contentDescription = null,
                                                tint = categoryColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = m.format(monthFormatter).uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = "${monthItems.size} txn${if (monthItems.size != 1) "s" else ""}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = currencyFormatter.format(monthSubtotal),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (state.flow == ReportsFlow.EXPENSES) AppColors.Expense else AppColors.Income
                                        )
                                    }
                                }
                            }

                            items(
                                items = monthItems,
                                key = { "${it.transactionId}_${it.eventLinkId}_${it.amount}_${it.dateTimestamp}" }
                            ) { item ->
                                DrillDownTransactionRow(
                                    item = item,
                                    categoryColor = categoryColor,
                                    dateFormatter = dateFormatter,
                                    currencyFormatter = currencyFormatter,
                                    onItemClick = {
                                        if (state.isPayeeMode && state.isUnrecognizedPayee && item.transactionId > 0L) {
                                            itemToAssign = item
                                        } else if (item.isEventAllocation && item.eventLinkId != null) {
                                            onFinancialEventClick(item.eventLinkId)
                                        } else if (item.transactionId > 0L) {
                                            onTransactionClick(item.transactionId)
                                        }
                                    },
                                    showAssignHint = state.isPayeeMode && state.isUnrecognizedPayee
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredItems,
                            key = { "${it.transactionId}_${it.eventLinkId}_${it.amount}_${it.dateTimestamp}" }
                        ) { item ->
                            DrillDownTransactionRow(
                                item = item,
                                categoryColor = categoryColor,
                                dateFormatter = dateFormatter,
                                currencyFormatter = currencyFormatter,
                                onItemClick = {
                                    if (state.isPayeeMode && state.isUnrecognizedPayee && item.transactionId > 0L) {
                                        itemToAssign = item
                                    } else if (item.isEventAllocation && item.eventLinkId != null) {
                                        onFinancialEventClick(item.eventLinkId)
                                    } else if (item.transactionId > 0L) {
                                        onTransactionClick(item.transactionId)
                                    }
                                },
                                showAssignHint = state.isPayeeMode && state.isUnrecognizedPayee
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        RenamePayeeDialog(
            currentName = state.categoryName,
            unmaskedVpa = state.payeeUnmaskedVpa,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName, saveRule ->
                showRenameDialog = false
                onRenamePayee(newName, saveRule)
            }
        )
    }

    if (showMergeSheet) {
        MergePayeeBottomSheet(
            sourceName = state.categoryName,
            sourceAmount = state.totalCategoryAmount,
            sourceCount = state.items.size,
            candidates = availableMergeCandidates,
            onDismiss = { showMergeSheet = false },
            onSelectTarget = { target ->
                showMergeSheet = false
                onMergePayeeInto(target)
            }
        )
    }

    val assigning = itemToAssign
    if (assigning != null) {
        AssignUnrecognizedPayeeDialog(
            item = assigning,
            onDismiss = { itemToAssign = null },
            onOpenDetails = {
                itemToAssign = null
                onTransactionClick(assigning.transactionId)
            },
            onConfirm = { payeeName, type, saveRule ->
                itemToAssign = null
                onAssignUnrecognizedPayee(assigning.transactionId, payeeName, type, saveRule)
            }
        )
    }
}

@Composable
private fun DrillDownTransactionRow(
    item: CategoryDrillDownItem,
    categoryColor: Color,
    dateFormatter: DateTimeFormatter,
    currencyFormatter: NumberFormat,
    onItemClick: () -> Unit,
    showAssignHint: Boolean = false
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick() },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (item.isEventAllocation) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = categoryColor.copy(alpha = 0.15f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.EventNote,
                                    contentDescription = null,
                                    tint = categoryColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Event Allocation",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = categoryColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Date
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dateFormatter.format(Instant.ofEpochMilli(item.dateTimestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Account Last 4
                    if (!item.accountLast4.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "••••${item.accountLast4}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormatter.format(item.amount),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isExpense) AppColors.Expense else AppColors.Income
                )

                if (showAssignHint) {
                    Text(
                        text = "Tap to name",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "View detail",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
