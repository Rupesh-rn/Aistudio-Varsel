package com.varsel.expensetracker.ui.reports.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.design.AppColors
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.rememberAnimatedProgress
import com.varsel.expensetracker.ui.reports.CategoryComparisonItem
import com.varsel.expensetracker.ui.reports.ComparisonFormatters
import com.varsel.expensetracker.ui.reports.ReportsFlow
import com.varsel.expensetracker.ui.theme.isDark
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun CategoryComparisonCard(
    item: CategoryComparisonItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryColor = remember(item.category) {
        CategoryPalette.colorFor(item.category)
    }

    val monthShortFormatter = remember {
        DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    }

    val maxAmountInItem = remember(item.monthlyTotals, item.averageAmount) {
        maxOf(
            item.monthlyTotals.maxOfOrNull { it.amount } ?: 1.0,
            item.averageAmount,
            1.0
        )
    }

    val isDark = MaterialTheme.colorScheme.isDark
    val colorScheme = MaterialTheme.colorScheme
    val successAccent = if (isDark) Color(0xFF4ADE80) else AppColors.Success
    val expenseAccent = if (isDark) Color(0xFFF87171) else AppColors.Expense

    val baselineMonthLabel = remember(item.baselineMonth) {
        item.baselineMonth.format(monthShortFormatter)
    }
    val targetMonthLabel = remember(item.targetMonth) {
        item.targetMonth.format(monthShortFormatter)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row: Icon + Category + Baseline→Target + Rupee/% Delta Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReportCategoryIcon(
                    category = item.category,
                    modifier = Modifier.size(36.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$baselineMonthLabel ${ComparisonFormatters.formatCompactInr(item.baselineAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "$targetMonthLabel ${ComparisonFormatters.formatCompactInr(item.targetAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                DeltaBadge(
                    changeAmount = item.changeAmount,
                    percentageChange = item.percentageChange,
                    isNew = item.isNew,
                    isEliminated = item.isEliminated,
                    flow = item.flow,
                    successColor = successAccent,
                    expenseColor = expenseAccent
                )

                Spacer(modifier = Modifier.width(2.dp))

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "View category transactions",
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Consolidated Compact Monthly Bar Chart (with dashed average line)
            if (item.monthlyTotals.isNotEmpty()) {
                val avgFraction = (item.averageAmount / maxAmountInItem).toFloat().coerceIn(0f, 1f)
                val dashColor = colorScheme.onSurfaceVariant.copy(alpha = 0.48f)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .drawBehind {
                                if (item.averageAmount > 0.0) {
                                    val topLabelSpace = 15.dp.toPx()
                                    val bottomLabelSpace = 17.dp.toPx()
                                    val barHeight = (size.height - topLabelSpace - bottomLabelSpace).coerceAtLeast(1f)
                                    val y = topLabelSpace + barHeight * (1f - avgFraction)
                                    drawLine(
                                        color = dashColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                    )
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        item.monthlyTotals.forEachIndexed { index, monthTotal ->
                            val isTargetMonth = index == item.monthlyTotals.lastIndex
                            val heightFraction = if (monthTotal.amount <= 0.0) {
                                0.04f
                            } else {
                                (monthTotal.amount / maxAmountInItem).toFloat().coerceIn(0.08f, 1f)
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Text(
                                    text = ComparisonFormatters.formatCompactInr(monthTotal.amount),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = if (isTargetMonth) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isTargetMonth) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )

                                Spacer(modifier = Modifier.height(3.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    val animatedBarFraction = rememberAnimatedProgress(
                                        targetValue = heightFraction,
                                        durationMillis = 480,
                                        delayMillis = index.coerceAtMost(6) * 40
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.54f)
                                            .fillMaxHeight(animatedBarFraction)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                if (isTargetMonth) categoryColor else categoryColor.copy(alpha = 0.42f)
                                            )
                                    )
                                }

                                Spacer(modifier = Modifier.height(3.dp))

                                Text(
                                    text = monthTotal.month.format(monthShortFormatter),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    fontWeight = if (isTargetMonth) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isTargetMonth) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Surfaced Hidden Stats: Avg / Low / Peak + vs. avg %
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avg ${ComparisonFormatters.formatCompactInr(item.averageAmount)} · Low ${ComparisonFormatters.formatCompactInr(item.lowestAmount)} · Peak ${ComparisonFormatters.formatCompactInr(item.peakAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (item.averageAmount > 0.005) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val avgGood = if (item.flow == ReportsFlow.EXPENSES) {
                        item.changeFromAverageAmount <= 0.005
                    } else {
                        item.changeFromAverageAmount >= -0.005
                    }
                    val avgColor = if (avgGood) successAccent else expenseAccent
                    val prefix = if (item.percentageFromAverage > 0) "+" else ""
                    Text(
                        text = "vs. avg $prefix${String.format(Locale.ENGLISH, "%.0f", item.percentageFromAverage)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = avgColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DeltaBadge(
    changeAmount: Double,
    percentageChange: Double,
    isNew: Boolean,
    isEliminated: Boolean,
    flow: ReportsFlow,
    successColor: Color,
    expenseColor: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    val amountText = ComparisonFormatters.formatSignedCompactInr(changeAmount)
    val pctText = "${if (percentageChange > 0) "+" else ""}${String.format(Locale.ENGLISH, "%.0f", percentageChange)}%"

    val (badgeColor, textColor, primaryText, secondaryText, icon) = when {
        isNew -> {
            BadgeVisual(
                bg = colorScheme.primaryContainer,
                fg = colorScheme.onPrimaryContainer,
                primary = "New",
                secondary = amountText,
                icon = null
            )
        }
        isEliminated -> {
            val good = flow == ReportsFlow.EXPENSES
            val fg = if (good) successColor else expenseColor
            BadgeVisual(
                bg = fg.copy(alpha = 0.14f),
                fg = fg,
                primary = "Stopped",
                secondary = amountText,
                icon = Icons.AutoMirrored.Filled.TrendingDown
            )
        }
        abs(changeAmount) < 0.005 -> {
            BadgeVisual(
                bg = colorScheme.surfaceContainerHigh,
                fg = colorScheme.onSurfaceVariant,
                primary = "₹0",
                secondary = "0%",
                icon = null
            )
        }
        else -> {
            val isIncrease = changeAmount > 0
            val isGood = if (flow == ReportsFlow.EXPENSES) !isIncrease else isIncrease
            val fg = if (isGood) successColor else expenseColor
            BadgeVisual(
                bg = fg.copy(alpha = 0.14f),
                fg = fg,
                primary = amountText,
                secondary = pctText,
                icon = if (isIncrease) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = badgeColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1
                )
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = textColor.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
        }
    }
}

private data class BadgeVisual(
    val bg: Color,
    val fg: Color,
    val primary: String,
    val secondary: String,
    val icon: ImageVector?
)
