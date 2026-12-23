package com.varsel.expensetracker.ui.reports.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.design.AppColors
import com.varsel.expensetracker.ui.reports.CategoryMonthTotal
import com.varsel.expensetracker.ui.reports.ComparisonFormatters
import com.varsel.expensetracker.ui.reports.ComparisonMode
import com.varsel.expensetracker.ui.reports.ComparisonOverviewSummary
import com.varsel.expensetracker.ui.reports.NetMonthSummary
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparisonSummaryHeroCard(
    summary: ComparisonOverviewSummary,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val colorScheme = MaterialTheme.colorScheme

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    }

    val monthYearFormatter = remember {
        DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    }
    val monthShortFormatter = remember {
        DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    }

    val expenseAccent = if (isDark) Color(0xFFF87171) else AppColors.Expense
    val incomeAccent = if (isDark) Color(0xFF4ADE80) else AppColors.Income
    val successAccent = if (isDark) Color(0xFF4ADE80) else AppColors.Success
    val primaryAccent = colorScheme.primary

    val mode = summary.comparisonMode
    val isExpense = mode == ComparisonMode.EXPENSES
    val isNet = mode == ComparisonMode.NET

    val accentColor = when (mode) {
        ComparisonMode.EXPENSES -> expenseAccent
        ComparisonMode.INCOME -> incomeAccent
        ComparisonMode.NET -> primaryAccent
    }

    val change = summary.totalChangeAmount
    val pct = summary.totalPercentageChange
    val isPositiveOutcome = when (mode) {
        ComparisonMode.EXPENSES -> change <= 0.005
        ComparisonMode.INCOME -> change >= -0.005
        ComparisonMode.NET -> change >= -0.005
    }
    val badgeColor = if (isPositiveOutcome) successAccent else expenseAccent

    val baselineMonthName = remember(summary.months) {
        if (summary.months.size >= 2) {
            summary.months[summary.months.size - 2].format(monthShortFormatter)
        } else {
            "Prev"
        }
    }
    val targetMonthName = remember(summary.months) {
        if (summary.months.isNotEmpty()) {
            summary.months.last().format(monthShortFormatter)
        } else {
            "Current"
        }
    }
    val windowLabel = remember(summary.months) {
        if (summary.months.isNotEmpty()) "${summary.months.size}M Avg" else "Avg"
    }

    val cardBgGradient = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = if (isDark) 0.12f else 0.06f),
            colorScheme.surfaceContainerLow
        )
    )

    val monthCount = if (isNet) summary.netMonthlySummaries.size else summary.totalMonthlyTotals.size
    var selectedMonthIndex by remember(monthCount, mode, summary.months) {
        mutableIntStateOf((monthCount - 1).coerceAtLeast(0))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparison_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBgGradient)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when (mode) {
                                ComparisonMode.EXPENSES -> "SPENDING TRAJECTORY"
                                ComparisonMode.INCOME -> "INCOME TRAJECTORY"
                                ComparisonMode.NET -> "CASH FLOW & SAVINGS"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.1.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when (mode) {
                                ComparisonMode.EXPENSES -> "Monthly Spending"
                                ComparisonMode.INCOME -> "Monthly Income"
                                ComparisonMode.NET -> "Net Cash Flow"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                        if (summary.months.isNotEmpty()) {
                            val startLabel = summary.months.first().format(monthYearFormatter)
                            val endLabel = summary.months.last().format(monthYearFormatter)
                            Text(
                                text = "$startLabel → $endLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // vs. Previous Month Badge
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (change >= 0) {
                                    Icons.AutoMirrored.Filled.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Filled.TrendingDown
                                },
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                            val prefix = if (change > 0) "+" else ""
                            Text(
                                text = "vs. $baselineMonthName $prefix${String.format(Locale.ENGLISH, "%.1f", pct)}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Partial-Month Pacing Banner (when viewing current month mid-month)
                if (summary.isTargetMonthInProgress && summary.targetTotalDays > 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comparison_pacing_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.55f),
                        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val paceLine = buildString {
                                    append("Month in progress · Day ${summary.targetElapsedDays} of ${summary.targetTotalDays}")
                                    summary.projectedTargetAmount?.let { projected ->
                                        append(" · Projected ${ComparisonFormatters.formatCompactInr(projected)}")
                                    }
                                }
                                Text(
                                    text = paceLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onPrimaryContainer
                                )

                                summary.baselineSameDayAmount?.let { prevSameDay ->
                                    val paceDiff = summary.totalTargetAmount - prevSameDay
                                    val paceDiffStr = ComparisonFormatters.formatSignedCompactInr(paceDiff)
                                    val paceGood = when (mode) {
                                        ComparisonMode.EXPENSES -> paceDiff <= 0.005
                                        else -> paceDiff >= -0.005
                                    }
                                    Text(
                                        text = "vs. $baselineMonthName Day 1–${summary.targetElapsedDays}: ${currencyFormatter.format(prevSameDay)} ($paceDiffStr)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (paceGood) successAccent else expenseAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // Hero Figures Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Current ($targetMonthName)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currencyFormatter.format(summary.totalTargetAmount),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.5).sp
                            ),
                            color = when {
                                isNet && summary.totalTargetAmount < -0.005 -> expenseAccent
                                isNet && summary.totalTargetAmount > 0.005 -> incomeAccent
                                else -> colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Change vs. $baselineMonthName",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        val changeStr = currencyFormatter.format(abs(summary.totalChangeAmount))
                        val prefix = when {
                            summary.totalChangeAmount > 0.005 -> "+ "
                            summary.totalChangeAmount < -0.005 -> "- "
                            else -> ""
                        }
                        Text(
                            text = "$prefix$changeStr",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1
                        )
                    }
                }

                // Window Average & Savings Rate Metric Pills
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val avgDiffGood = when (mode) {
                        ComparisonMode.EXPENSES -> summary.changeFromAverageAmount <= 0.005
                        else -> summary.changeFromAverageAmount >= -0.005
                    }
                    val avgDiffColor = if (avgDiffGood) successAccent else expenseAccent
                    val avgPrefix = if (summary.percentageFromAverage > 0) "+" else ""

                    MetricTagPill(
                        label = windowLabel,
                        value = ComparisonFormatters.formatCompactInr(summary.averageMonthlyAmount),
                        accent = colorScheme.onSurface
                    )

                    MetricTagPill(
                        label = "vs. avg",
                        value = "${ComparisonFormatters.formatSignedCompactInr(summary.changeFromAverageAmount)} ($avgPrefix${String.format(Locale.ENGLISH, "%.0f", summary.percentageFromAverage)}%)",
                        accent = avgDiffColor
                    )

                    if (isNet && summary.currentSavingsRatePct != null) {
                        val rate = summary.currentSavingsRatePct
                        val rateColor = when {
                            rate >= 20.0 -> successAccent
                            rate >= 0.0 -> primaryAccent
                            else -> expenseAccent
                        }
                        MetricTagPill(
                            label = "Savings Rate",
                            value = "${String.format(Locale.ENGLISH, "%.1f", rate)}%",
                            accent = rateColor
                        )
                        summary.averageSavingsRatePct?.let { avgRate ->
                            MetricTagPill(
                                label = "Avg Rate",
                                value = "${String.format(Locale.ENGLISH, "%.1f", avgRate)}%",
                                accent = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Interactive Labeled Trend Chart
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isNet) {
                            NetGroupedBarChart(
                                monthlySummaries = summary.netMonthlySummaries,
                                selectedIndex = selectedMonthIndex.coerceIn(0, (summary.netMonthlySummaries.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedMonthIndex = it },
                                incomeColor = incomeAccent,
                                expenseColor = expenseAccent,
                                monthShortFormatter = monthShortFormatter
                            )

                            val selected = summary.netMonthlySummaries.getOrNull(
                                selectedMonthIndex.coerceIn(0, (summary.netMonthlySummaries.size - 1).coerceAtLeast(0))
                            )
                            if (selected != null) {
                                SelectedNetReadout(
                                    entry = selected,
                                    currencyFormatter = currencyFormatter,
                                    monthYearFormatter = monthYearFormatter,
                                    incomeColor = incomeAccent,
                                    expenseColor = expenseAccent
                                )
                            }
                        } else {
                            InteractiveMonthlyTrendChart(
                                totals = summary.totalMonthlyTotals,
                                averageAmount = summary.averageMonthlyAmount,
                                selectedIndex = selectedMonthIndex.coerceIn(0, (summary.totalMonthlyTotals.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedMonthIndex = it },
                                barColor = accentColor,
                                monthShortFormatter = monthShortFormatter
                            )

                            val selected = summary.totalMonthlyTotals.getOrNull(
                                selectedMonthIndex.coerceIn(0, (summary.totalMonthlyTotals.size - 1).coerceAtLeast(0))
                            )
                            if (selected != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colorScheme.surface.copy(alpha = 0.7f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selected.month.format(monthYearFormatter)} · Tap any bar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = currencyFormatter.format(selected.amount),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Highlights (Expenses / Income mode)
                if (!isNet && (summary.topIncreasedCategory != null || summary.topDecreasedCategory != null)) {
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (summary.topDecreasedCategory != null) {
                            InsightMiniPill(
                                title = if (isExpense) "Top Saving" else "Largest Drop",
                                category = summary.topDecreasedCategory,
                                amount = "-${ComparisonFormatters.formatCompactInr(abs(summary.topDecreasedAmount))}",
                                color = if (isExpense) successAccent else expenseAccent,
                                icon = Icons.Default.Savings,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (summary.topIncreasedCategory != null) {
                            InsightMiniPill(
                                title = if (isExpense) "Largest Increase" else "Top Gain",
                                category = summary.topIncreasedCategory,
                                amount = "+${ComparisonFormatters.formatCompactInr(abs(summary.topIncreasedAmount))}",
                                color = if (isExpense) expenseAccent else successAccent,
                                icon = Icons.Default.WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTagPill(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InteractiveMonthlyTrendChart(
    totals: List<CategoryMonthTotal>,
    averageAmount: Double,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    barColor: Color,
    monthShortFormatter: DateTimeFormatter
) {
    if (totals.isEmpty()) return

    val maxAmount = remember(totals, averageAmount) {
        maxOf(totals.maxOfOrNull { it.amount } ?: 1.0, averageAmount, 1.0)
    }
    val avgFraction = (averageAmount / maxAmount).toFloat().coerceIn(0f, 1f)
    val dashColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .drawBehind {
                if (averageAmount > 0.0) {
                    val topLabelSpace = 18.dp.toPx()
                    val bottomLabelSpace = 20.dp.toPx()
                    val barAreaHeight = (size.height - topLabelSpace - bottomLabelSpace).coerceAtLeast(1f)
                    val y = topLabelSpace + barAreaHeight * (1f - avgFraction)
                    drawLine(
                        color = dashColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        totals.forEachIndexed { index, monthTotal ->
            val isSelected = index == selectedIndex
            val isLast = index == totals.lastIndex
            val heightFraction = if (monthTotal.amount <= 0.0) {
                0.03f
            } else {
                (monthTotal.amount / maxAmount).toFloat().coerceIn(0.06f, 1f)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectIndex(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = ComparisonFormatters.formatCompactInr(monthTotal.amount),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = if (isSelected || isLast) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .fillMaxHeight(heightFraction)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                when {
                                    isSelected -> barColor
                                    isLast -> barColor.copy(alpha = 0.72f)
                                    else -> barColor.copy(alpha = 0.36f)
                                }
                            )
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = monthTotal.month.format(monthShortFormatter),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = if (isSelected || isLast) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NetGroupedBarChart(
    monthlySummaries: List<NetMonthSummary>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    incomeColor: Color,
    expenseColor: Color,
    monthShortFormatter: DateTimeFormatter
) {
    if (monthlySummaries.isEmpty()) return

    val maxAmount = remember(monthlySummaries) {
        monthlySummaries.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = incomeColor, label = "Income")
            LegendDot(color = expenseColor, label = "Expense")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            monthlySummaries.forEachIndexed { index, entry ->
                val isSelected = index == selectedIndex
                val incFraction = if (entry.income <= 0.0) 0.03f else (entry.income / maxAmount).toFloat().coerceIn(0.06f, 1f)
                val expFraction = if (entry.expense <= 0.0) 0.03f else (entry.expense / maxAmount).toFloat().coerceIn(0.06f, 1f)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { onSelectIndex(index) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = ComparisonFormatters.formatSignedCompactInr(entry.net),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (entry.net >= 0) incomeColor else expenseColor,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(incFraction)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (isSelected) incomeColor else incomeColor.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(expFraction)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (isSelected) expenseColor else expenseColor.copy(alpha = 0.55f))
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = entry.month.format(monthShortFormatter),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedNetReadout(
    entry: NetMonthSummary,
    currencyFormatter: NumberFormat,
    monthYearFormatter: DateTimeFormatter,
    incomeColor: Color,
    expenseColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.month.format(monthYearFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Savings ${String.format(Locale.ENGLISH, "%.1f", entry.savingsRatePct)}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.net >= 0) incomeColor else expenseColor
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "In ${currencyFormatter.format(entry.income)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = incomeColor,
                    maxLines = 1
                )
                Text(
                    text = "Out ${currencyFormatter.format(entry.expense)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expenseColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InsightMiniPill(
    title: String,
    category: String,
    amount: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = color.copy(alpha = 0.14f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = category,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
