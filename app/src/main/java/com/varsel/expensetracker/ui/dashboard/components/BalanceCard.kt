package com.varsel.expensetracker.ui.dashboard.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.clipRect
import com.varsel.expensetracker.ui.components.rememberClickBounceScale
import com.varsel.expensetracker.ui.model.BalanceSummaryUiModel
import com.varsel.expensetracker.ui.motion.AppMotion
import com.varsel.expensetracker.ui.motion.rememberAnimatedDouble
import com.varsel.expensetracker.ui.motion.rememberAnimatedProgress
import com.varsel.expensetracker.ui.theme.ExpenseRed
import com.varsel.expensetracker.ui.theme.IncomeGreen
import com.varsel.expensetracker.ui.theme.isDark
import kotlin.math.abs

@Composable
fun BalanceCard(
    summary: BalanceSummaryUiModel,
    isBalanceHidden: Boolean = false,
    showBreakdown: Boolean = true,
    onToggleVisibility: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val cardColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isDark) 0.35f else 0.5f
    )
    val incomeColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val expenseColor = if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

    val netSavings = summary.savings
    val isPositiveSavings = netSavings >= 0

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header Row: Micro-label + Accessible 48dp Privacy Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL LIQUID ASSETS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val (eyeScale, triggerEyeBounce) = rememberClickBounceScale(peakScale = 0.8f)
                IconButton(
                    onClick = {
                        triggerEyeBounce()
                        onToggleVisibility()
                    },
                    modifier = Modifier.testTag("balance_visibility_toggle")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBalanceHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (isBalanceHidden) "Show balance" else "Hide balance",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .scale(eyeScale)
                        )
                    }
                }
            }

            // Hero Balance Figure with Calm Trajectory Sparkline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val animatedTotalBalance = rememberAnimatedDouble(summary.totalBalance)
                    Text(
                        text = if (isBalanceHidden) "₹ ••••••••" else "₹%,.2f".format(animatedTotalBalance),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 36.sp,
                            lineHeight = 42.sp,
                            letterSpacing = (-1.2).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isBalanceHidden) {
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(36.dp)
                            .padding(bottom = 4.dp)
                    ) {
                        FintechSparkline(
                            isPositive = isPositiveSavings,
                            strokeColor = if (isPositiveSavings) incomeColor else expenseColor,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (showBreakdown) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f),
                    thickness = 0.8.dp
                )

                // Period Label & Quiet Savings-Rate Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${summary.periodLabel.uppercase()} CASH FLOW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isBalanceHidden && summary.totalIncome > 0) {
                        val isPositive = netSavings >= 0
                        val pillColor = if (isPositive) incomeColor else expenseColor
                        val pillBg = (if (isPositive) IncomeGreen else ExpenseRed).copy(
                            alpha = if (isDark) 0.16f else 0.1f
                        )
                        val pillText = if (isPositive) {
                            val savingsRate = ((netSavings / summary.totalIncome) * 100).coerceIn(0.0, 100.0).toInt()
                            "$savingsRate% saved"
                        } else {
                            val deficitRate = (((summary.totalExpense - summary.totalIncome) / summary.totalIncome) * 100).coerceIn(0.0, 999.0).toInt()
                            "$deficitRate% deficit"
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillBg
                        ) {
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = pillColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Inline Editorial Cash Flow Columns (No Heavy Nested Card Borders)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InlineCashflowMetric(
                        modifier = Modifier.weight(1f),
                        title = "Income",
                        amount = summary.totalIncome,
                        accentColor = incomeColor,
                        isIncome = true,
                        isBalanceHidden = isBalanceHidden,
                        changePercent = summary.incomeChangePercent
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .width(1.dp)
                            .height(38.dp)
                            .background(
                                MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDark) 0.3f else 0.45f
                                )
                            )
                    )

                    InlineCashflowMetric(
                        modifier = Modifier.weight(1f),
                        title = "Expenses",
                        amount = summary.totalExpense,
                        accentColor = expenseColor,
                        isIncome = false,
                        isBalanceHidden = isBalanceHidden,
                        changePercent = summary.expenseChangePercent
                    )
                }
            }
        }
    }
}

@Composable
private fun FintechSparkline(
    isPositive: Boolean,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    val drawProgress = rememberAnimatedProgress(
        targetValue = 1f,
        durationMillis = 650,
        initialValue = 0f
    )
    val gradientBrush = Brush.verticalGradient(
        colors = listOf(
            strokeColor.copy(alpha = 0.22f),
            strokeColor.copy(alpha = 0.0f)
        )
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val points = if (isPositive) {
            listOf(
                Offset(0f, height * 0.85f),
                Offset(width * 0.2f, height * 0.70f),
                Offset(width * 0.4f, height * 0.75f),
                Offset(width * 0.65f, height * 0.40f),
                Offset(width * 0.85f, height * 0.45f),
                Offset(width, height * 0.16f)
            )
        } else {
            listOf(
                Offset(0f, height * 0.20f),
                Offset(width * 0.2f, height * 0.35f),
                Offset(width * 0.45f, height * 0.30f),
                Offset(width * 0.7f, height * 0.65f),
                Offset(width * 0.85f, height * 0.55f),
                Offset(width, height * 0.84f)
            )
        }

        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(path)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }

        clipRect(right = width * drawProgress) {
            drawPath(fillPath, brush = gradientBrush)
            drawPath(
                path,
                color = strokeColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        if (drawProgress > 0.85f) {
            val dotScale = ((drawProgress - 0.85f) / 0.15f).coerceIn(0f, 1f)
            drawCircle(
                color = strokeColor,
                radius = 2.8.dp.toPx() * dotScale,
                center = points.last()
            )
        }
    }
}

@Composable
private fun InlineCashflowMetric(
    modifier: Modifier = Modifier,
    title: String,
    amount: Double,
    accentColor: Color,
    isIncome: Boolean,
    isBalanceHidden: Boolean,
    changePercent: Double?
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(11.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            changePercent?.let { pct ->
                val arrow = if (pct > 0) "↑" else "↓"
                Text(
                    text = "$arrow${abs(pct).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor
                )
            }
        }

        val animatedAmount = rememberAnimatedDouble(amount)
        Text(
            text = if (isBalanceHidden) "₹ ••••" else "₹%,.2f".format(animatedAmount),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


