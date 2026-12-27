package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.domain.engine.BucketBreakdown
import com.varsel.expensetracker.domain.engine.BucketCategoryContribution
import com.varsel.expensetracker.domain.engine.InsightsDenominatorMode
import com.varsel.expensetracker.domain.engine.InsightsHealthStatus
import com.varsel.expensetracker.domain.engine.InsightsSummary
import com.varsel.expensetracker.domain.engine.MonthlySplitTrendPoint
import com.varsel.expensetracker.domain.model.SpendingBucket
import com.varsel.expensetracker.ui.design.AppColors
import com.varsel.expensetracker.ui.reports.ComparisonFormatters
import com.varsel.expensetracker.ui.reports.ComparisonWindow
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private data class InsightsPalette(
    val needs: Color,
    val wants: Color,
    val savings: Color,
    val unclassified: Color,
    val danger: Color
)

@Composable
private fun rememberInsightsPalette(): InsightsPalette {
    val isDark = MaterialTheme.colorScheme.isDark
    return remember(isDark) {
        if (isDark) {
            InsightsPalette(
                needs = Color(0xFF818CF8),       // Refined Indigo
                wants = Color(0xFFFBBF24),       // Warm Amber
                savings = Color(0xFF34D399),     // Crisp Emerald
                unclassified = Color(0xFF94A3B8),
                danger = Color(0xFFF87171)
            )
        } else {
            InsightsPalette(
                needs = Color(0xFF4338CA),       // Deep Indigo
                wants = Color(0xFFD97706),       // Warm Amber
                savings = Color(0xFF059669),     // Emerald
                unclassified = Color(0xFF64748B),
                danger = AppColors.Expense
            )
        }
    }
}

private fun InsightsPalette.colorFor(bucket: SpendingBucket?): Color = when (bucket) {
    SpendingBucket.NEED -> needs
    SpendingBucket.WANT -> wants
    SpendingBucket.SAVINGS -> savings
    null -> unclassified
}

private fun iconFor(bucket: SpendingBucket): ImageVector = when (bucket) {
    SpendingBucket.NEED -> Icons.Default.Home
    SpendingBucket.WANT -> Icons.Default.ShoppingBag
    SpendingBucket.SAVINGS -> Icons.Default.Savings
}

/**
 * Reports → Insights tab presenting the modern fintech 50/30/20 Needs vs. Wants analyzer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsInsightsView(
    summary: InsightsSummary,
    trendWindow: ComparisonWindow,
    trendPoints: List<MonthlySplitTrendPoint>,
    onTrendWindowSelected: (ComparisonWindow) -> Unit,
    onReassignBucket: (categoryName: String, bucket: SpendingBucket) -> Unit,
    onInspectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberInsightsPalette()
    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    }
    var actionSheetCategory by remember { mutableStateOf<BucketCategoryContribution?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reports_insights_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!summary.hasData) {
            InsightsEmptyState()
        } else {
            InsightsHeroCard(
                summary = summary,
                palette = palette,
                currencyFormatter = currencyFormatter
            )

            if (summary.takeawayTitle.isNotBlank()) {
                SmartTakeawayCard(
                    summary = summary,
                    palette = palette
                )
            }

            if (summary.unclassifiedCategories.isNotEmpty()) {
                UnclassifiedNudgeCard(
                    items = summary.unclassifiedCategories,
                    palette = palette,
                    currencyFormatter = currencyFormatter,
                    onCategoryClick = { actionSheetCategory = it }
                )
            }

            // Expandable Bucket Breakdown Cards
            summary.buckets.forEachIndexed { idx, bucketBreakdown ->
                BucketBreakdownCard(
                    breakdown = bucketBreakdown,
                    isIncomeMode = summary.denominatorMode == InsightsDenominatorMode.INCOME,
                    initiallyExpanded = idx < 2, // Needs & Wants expanded by default for immediate clarity
                    palette = palette,
                    currencyFormatter = currencyFormatter,
                    onCategoryClick = { actionSheetCategory = it }
                )
            }
        }

        // Multi-month 50/30/20 Split Trend Card
        if (trendPoints.isNotEmpty()) {
            SplitTrendCard(
                points = trendPoints,
                selectedWindow = trendWindow,
                onWindowSelected = onTrendWindowSelected,
                palette = palette,
                currencyFormatter = currencyFormatter
            )
        }
    }

    actionSheetCategory?.let { target ->
        com.varsel.expensetracker.ui.motion.RegisterBackdropBlur()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionSheetCategory = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            CategoryBucketActionSheetContent(
                contribution = target,
                palette = palette,
                currencyFormatter = currencyFormatter,
                onSelectBucket = { bucket ->
                    onReassignBucket(target.categoryName, bucket)
                    actionSheetCategory = null
                },
                onInspectTransactions = {
                    val categoryName = target.categoryName
                    actionSheetCategory = null
                    onInspectCategory(categoryName)
                }
            )
        }
    }
}

@Composable
private fun InsightsHeroCard(
    summary: InsightsSummary,
    palette: InsightsPalette,
    currencyFormatter: NumberFormat
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val colorScheme = MaterialTheme.colorScheme
    val isIncomeMode = summary.denominatorMode == InsightsDenominatorMode.INCOME

    val statusColor = when (summary.healthStatus) {
        InsightsHealthStatus.BALANCED -> palette.savings
        InsightsHealthStatus.OVERSPENT -> palette.danger
        InsightsHealthStatus.WANTS_HIGH -> palette.wants
        InsightsHealthStatus.NEEDS_HEAVY -> palette.needs
        InsightsHealthStatus.LOW_SAVINGS -> palette.wants
        InsightsHealthStatus.OUTFLOW_SPLIT -> colorScheme.primary
        InsightsHealthStatus.NO_DATA -> colorScheme.onSurfaceVariant
    }

    val heroGradient = Brush.verticalGradient(
        colors = listOf(
            statusColor.copy(alpha = if (isDark) 0.14f else 0.07f),
            colorScheme.surfaceContainerLow
        )
    )

    val denomForBar = remember(summary) {
        val sum = summary.needsAmount + summary.wantsAmount + summary.savingsAmount + summary.unclassifiedAmount
        sum.coerceAtLeast(1.0)
    }

    val targetNeedFrac by animateFloatAsState(
        targetValue = (summary.needsAmount / denomForBar).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "need_bar"
    )
    val targetWantFrac by animateFloatAsState(
        targetValue = (summary.wantsAmount / denomForBar).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "want_bar"
    )
    val targetSaveFrac by animateFloatAsState(
        targetValue = (summary.savingsAmount / denomForBar).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "save_bar"
    )
    val targetUnclFrac by animateFloatAsState(
        targetValue = (summary.unclassifiedAmount / denomForBar).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "uncl_bar"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradient)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header + Health Badge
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
                            text = if (isIncomeMode) "50 / 30 / 20 RULE" else "SPENDING SPLIT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Needs · Wants · Savings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor.copy(alpha = if (isDark) 0.2f else 0.12f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = when (summary.healthStatus) {
                                    InsightsHealthStatus.BALANCED -> Icons.Default.CheckCircle
                                    InsightsHealthStatus.OVERSPENT,
                                    InsightsHealthStatus.WANTS_HIGH,
                                    InsightsHealthStatus.LOW_SAVINGS -> Icons.Default.WarningAmber
                                    else -> Icons.Default.Insights
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = summary.healthStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Denominator Primary Figure
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isIncomeMode) "Period Income" else "Net Outflows",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currencyFormatter.format(
                                if (isIncomeMode) summary.actualIncome else summary.totalNetOutflows
                            ),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.5).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isIncomeMode) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (summary.deficitAmount > 0.005) "Overspent by" else "Total Outflows",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.deficitAmount > 0.005) palette.danger else colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = currencyFormatter.format(
                                    if (summary.deficitAmount > 0.005) summary.deficitAmount else summary.totalNetOutflows
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (summary.deficitAmount > 0.005) palette.danger else colorScheme.onSurface
                            )
                        }
                    }
                }

                // Animated Segmented Bar with 50% / 80% Target Ticks
                val tickColor = colorScheme.onSurface.copy(alpha = 0.65f)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colorScheme.surfaceContainerHigh)
                            .drawWithContent {
                                drawContent()
                                if (isIncomeMode) {
                                    listOf(0.50f, 0.80f).forEach { tick ->
                                        val x = size.width * tick
                                        drawLine(
                                            color = tickColor,
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }
                                }
                            }
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (targetNeedFrac > 0.002f) {
                                Box(
                                    modifier = Modifier
                                        .weight(targetNeedFrac)
                                        .fillMaxHeight()
                                        .background(palette.needs)
                                )
                            }
                            if (targetWantFrac > 0.002f) {
                                Box(
                                    modifier = Modifier
                                        .weight(targetWantFrac)
                                        .fillMaxHeight()
                                        .background(palette.wants)
                                )
                            }
                            if (targetSaveFrac > 0.002f) {
                                Box(
                                    modifier = Modifier
                                        .weight(targetSaveFrac)
                                        .fillMaxHeight()
                                        .background(palette.savings)
                                )
                            }
                            if (targetUnclFrac > 0.002f) {
                                Box(
                                    modifier = Modifier
                                        .weight(targetUnclFrac)
                                        .fillMaxHeight()
                                        .background(palette.unclassified.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }

                    if (isIncomeMode) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "0%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                            Text(
                                text = "50% Needs",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            Text(
                                text = "80% · 100%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                }

                // 3-Column Ratio Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RatioMiniStat(
                        label = "Needs",
                        pct = summary.needsPct,
                        targetLabel = if (isIncomeMode) "Goal 50%" else "Share",
                        amount = summary.needsAmount,
                        color = palette.needs,
                        modifier = Modifier.weight(1f)
                    )
                    RatioMiniStat(
                        label = "Wants",
                        pct = summary.wantsPct,
                        targetLabel = if (isIncomeMode) "Goal 30%" else "Share",
                        amount = summary.wantsAmount,
                        color = palette.wants,
                        modifier = Modifier.weight(1f)
                    )
                    RatioMiniStat(
                        label = "Savings",
                        pct = summary.savingsPct,
                        targetLabel = if (isIncomeMode) "Goal 20%" else "Needs inc.",
                        amount = summary.savingsAmount,
                        color = if (summary.deficitAmount > 0.005) palette.danger else palette.savings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RatioMiniStat(
    label: String,
    pct: Double,
    targetLabel: String,
    amount: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = "${String.format(Locale.ENGLISH, "%.0f", pct)}%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = ComparisonFormatters.formatCompactInr(amount),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                maxLines = 1
            )
            Text(
                text = targetLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SmartTakeawayCard(
    summary: InsightsSummary,
    palette: InsightsPalette
) {
    val accent = when (summary.healthStatus) {
        InsightsHealthStatus.BALANCED -> palette.savings
        InsightsHealthStatus.OVERSPENT -> palette.danger
        InsightsHealthStatus.WANTS_HIGH -> palette.wants
        InsightsHealthStatus.NEEDS_HEAVY -> palette.needs
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (MaterialTheme.colorScheme.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.takeawayTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary.takeawayMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UnclassifiedNudgeCard(
    items: List<BucketCategoryContribution>,
    palette: InsightsPalette,
    currencyFormatter: NumberFormat,
    onCategoryClick: (BucketCategoryContribution) -> Unit
) {
    val totalUnclassified = remember(items) { items.sumOf { it.amount } }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_unclassified_card"),
        shape = RoundedCornerShape(18.dp),
        color = palette.wants.copy(alpha = if (MaterialTheme.colorScheme.isDark) 0.12f else 0.08f),
        border = BorderStroke(1.dp, palette.wants.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = palette.wants,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${currencyFormatter.format(totalUnclassified)} needs classification",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any category below to assign it as Need, Want, or Savings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items.forEach { item ->
                Surface(
                    onClick = { onCategoryClick(item) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReportCategoryIcon(
                            category = item.categoryName,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = currencyFormatter.format(item.amount),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Assign",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.wants
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketBreakdownCard(
    breakdown: BucketBreakdown,
    isIncomeMode: Boolean,
    initiallyExpanded: Boolean,
    palette: InsightsPalette,
    currencyFormatter: NumberFormat,
    onCategoryClick: (BucketCategoryContribution) -> Unit
) {
    var expanded by remember(breakdown.bucket) { mutableStateOf(initiallyExpanded) }
    val colorScheme = MaterialTheme.colorScheme
    val accent = palette.colorFor(breakdown.bucket)

    val isOverTarget = isIncomeMode && when (breakdown.bucket) {
        SpendingBucket.NEED, SpendingBucket.WANT -> breakdown.variancePct > 0.5
        SpendingBucket.SAVINGS -> false
    }
    val isUnderSavings = isIncomeMode && breakdown.bucket == SpendingBucket.SAVINGS && breakdown.variancePct < -0.5

    val gaugeFillRatio = remember(breakdown, isIncomeMode) {
        if (isIncomeMode && breakdown.targetPct > 0.0) {
            (breakdown.actualPct / breakdown.targetPct).toFloat().coerceIn(0f, 1f)
        } else {
            (breakdown.actualPct / 100.0).toFloat().coerceIn(0f, 1f)
        }
    }
    val animatedGauge by animateFloatAsState(
        targetValue = gaugeFillRatio,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "bucket_gauge_${breakdown.bucket.name}"
    )

    val varianceText = if (isIncomeMode) {
        val signedAmt = ComparisonFormatters.formatSignedCompactInr(breakdown.varianceAmount)
        val label = when {
            breakdown.bucket == SpendingBucket.SAVINGS && breakdown.variancePct >= 0.5 -> "Ahead"
            breakdown.bucket == SpendingBucket.SAVINGS && breakdown.variancePct < -0.5 -> "Gap"
            isOverTarget -> "Over"
            else -> "Left"
        }
        "$label ${signedAmt.removePrefix("+").removePrefix("-")}"
    } else {
        "${String.format(Locale.ENGLISH, "%.0f", breakdown.actualPct)}% of spend"
    }

    val varianceColor = when {
        isOverTarget -> palette.danger
        isUnderSavings -> palette.wants
        else -> palette.savings
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_bucket_${breakdown.bucket.name.lowercase(Locale.ENGLISH)}"),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Tappable Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = iconFor(breakdown.bucket),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = breakdown.bucket.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )
                            if (isIncomeMode) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "Target ${breakdown.targetPct.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isIncomeMode) {
                                "Goal ${currencyFormatter.format(breakdown.targetAmount)}"
                            } else {
                                breakdown.bucket.shortHint
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = currencyFormatter.format(breakdown.actualAmount),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "${String.format(Locale.ENGLISH, "%.1f", breakdown.actualPct)}% · $varianceText",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isIncomeMode) varianceColor else accent
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = colorScheme.onSurfaceVariant
                    )
                }

                // Target Gauge Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedGauge)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isOverTarget) palette.danger else accent)
                    )
                }
            }

            // Expandable Contributing Categories
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.4f))

                    val hasRows = breakdown.categories.isNotEmpty() || breakdown.unspentSurplusIncluded > 0.005
                    if (!hasRows) {
                        Text(
                            text = if (breakdown.bucket == SpendingBucket.SAVINGS) {
                                "No savings or unspent surplus recorded in this period."
                            } else {
                                "No categories mapped to ${breakdown.bucket.label} this period."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        breakdown.categories.forEach { cat ->
                            BucketCategoryRow(
                                item = cat,
                                accentColor = accent,
                                currencyFormatter = currencyFormatter,
                                onClick = { onCategoryClick(cat) }
                            )
                        }

                        if (breakdown.unspentSurplusIncluded > 0.005) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unspent income surplus",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Income remaining after all outflows",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = currencyFormatter.format(breakdown.unspentSurplusIncluded),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketCategoryRow(
    item: BucketCategoryContribution,
    accentColor: Color,
    currencyFormatter: NumberFormat,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReportCategoryIcon(
            category = item.categoryName,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!item.isExplicitTag) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "Auto",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((item.shareOfBucketPct / 100.0).toFloat().coerceIn(0.05f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor.copy(alpha = 0.72f))
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = currencyFormatter.format(item.amount),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurface
            )
            Text(
                text = "${String.format(Locale.ENGLISH, "%.0f", item.shareOfDenominatorPct)}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SplitTrendCard(
    points: List<MonthlySplitTrendPoint>,
    selectedWindow: ComparisonWindow,
    onWindowSelected: (ComparisonWindow) -> Unit,
    palette: InsightsPalette,
    currencyFormatter: NumberFormat
) {
    val colorScheme = MaterialTheme.colorScheme
    val monthShortFormatter = remember { DateTimeFormatter.ofPattern("MMM", Locale.getDefault()) }
    val monthYearFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()) }
    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_trend_card"),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + 3M / 6M toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Recent Split Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any month to inspect ratios",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.surfaceContainerHigh
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf(
                            ComparisonWindow.THREE_MONTHS to "3M",
                            ComparisonWindow.SIX_MONTHS to "6M"
                        ).forEach { (win, label) ->
                            val selected = selectedWindow == win
                            Surface(
                                onClick = { onWindowSelected(win) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) colorScheme.surface else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("insights_trend_${label.lowercase(Locale.ENGLISH)}")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrendLegendDot(color = palette.needs, label = "Needs")
                TrendLegendDot(color = palette.wants, label = "Wants")
                TrendLegendDot(color = palette.savings, label = "Savings")
            }

            // Stacked Vertical Ratio Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEachIndexed { index, point ->
                    val isSelected = index == selectedIdx
                    val total = (point.needsAmount + point.wantsAmount + point.savingsAmount + point.unclassifiedAmount)
                    val needF = if (total > 0.005) (point.needsAmount / total).toFloat() else 0f
                    val wantF = if (total > 0.005) (point.wantsAmount / total).toFloat() else 0f
                    val saveF = if (total > 0.005) (point.savingsAmount / total).toFloat() else 0f
                    val unclF = if (total > 0.005) (point.unclassifiedAmount / total).toFloat() else 0f

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent
                            )
                            .clickable { selectedIdx = index }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.56f)
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (total > 0.005) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (unclF > 0.002f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(unclF)
                                                .fillMaxWidth()
                                                .background(palette.unclassified.copy(alpha = if (isSelected) 0.85f else 0.45f))
                                        )
                                    }
                                    if (saveF > 0.002f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(saveF)
                                                .fillMaxWidth()
                                                .background(palette.savings.copy(alpha = if (isSelected) 1f else 0.65f))
                                        )
                                    }
                                    if (wantF > 0.002f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(wantF)
                                                .fillMaxWidth()
                                                .background(palette.wants.copy(alpha = if (isSelected) 1f else 0.65f))
                                        )
                                    }
                                    if (needF > 0.002f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(needF)
                                                .fillMaxWidth()
                                                .background(palette.needs.copy(alpha = if (isSelected) 1f else 0.65f))
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = point.month.format(monthShortFormatter),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Selected Month Readout
            points.getOrNull(selectedIdx.coerceIn(0, points.lastIndex))?.let { pt ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pt.month.format(monthYearFormatter),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = if (pt.denominatorMode == InsightsDenominatorMode.INCOME) {
                                    "Income ${currencyFormatter.format(pt.income)}"
                                } else {
                                    "Outflow split"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "N ${String.format(Locale.ENGLISH, "%.0f", pt.needsPct)}% · ${ComparisonFormatters.formatCompactInr(pt.needsAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.needs
                            )
                            Text(
                                text = "W ${String.format(Locale.ENGLISH, "%.0f", pt.wantsPct)}% · ${ComparisonFormatters.formatCompactInr(pt.wantsAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.wants
                            )
                            Text(
                                text = "S ${String.format(Locale.ENGLISH, "%.0f", pt.savingsPct)}% · ${ComparisonFormatters.formatCompactInr(pt.savingsAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.savings
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
private fun CategoryBucketActionSheetContent(
    contribution: BucketCategoryContribution,
    palette: InsightsPalette,
    currencyFormatter: NumberFormat,
    onSelectBucket: (SpendingBucket) -> Unit,
    onInspectTransactions: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReportCategoryIcon(
                category = contribution.categoryName,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contribution.categoryName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "${currencyFormatter.format(contribution.amount)} this period",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            text = "Classify for 50/30/20",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurfaceVariant
        )

        SpendingBucket.entries.forEach { bucket ->
            val isCurrent = contribution.assignedBucket == bucket
            val accent = palette.colorFor(bucket)
            Surface(
                onClick = { onSelectBucket(bucket) },
                shape = RoundedCornerShape(14.dp),
                color = if (isCurrent) accent.copy(alpha = 0.14f) else colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                border = BorderStroke(
                    width = if (isCurrent) 1.5.dp else 1.dp,
                    color = if (isCurrent) accent else colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("assign_bucket_${bucket.name.lowercase(Locale.ENGLISH)}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = iconFor(bucket),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${bucket.label} (${bucket.targetPct.toInt()}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = bucket.shortHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    if (isCurrent) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Selected",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onInspectTransactions,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("insights_view_transactions_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("View transactions")
        }
    }
}

@Composable
private fun InsightsEmptyState() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Insights,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "No Insights Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Add transactions or import a bank statement for this period to see your 50/30/20 Needs, Wants & Savings split.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
