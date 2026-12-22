package com.varsel.expensetracker.ui.transaction.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.theme.ExpenseRed
import com.varsel.expensetracker.ui.theme.IncomeGreen
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun MonthlySummaryCard(
    monthTitle: String,
    income: Double,
    expense: Double,
    modifier: Modifier = Modifier,
    onCreditClick: (() -> Unit)? = null,
    onDebitClick: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val cardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)

    val incomeColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val expenseColor = if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

    val currencyFormatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val netSavings = income - expense
    val isPositive = netSavings >= 0.0
    val netColor = if (isPositive) incomeColor else expenseColor

    val savingsRate = if (income > 0.0) {
        ((income - expense) / income * 100.0).coerceIn(-100.0, 100.0)
    } else if (expense > 0.0) {
        -100.0
    } else {
        0.0
    }

    val totalVolume = (income + expense).coerceAtLeast(1.0)
    val incomeProportion = if (income == 0.0 && expense == 0.0) 0.5f else (income / totalVolume).toFloat()
    val animatedIncomeProportion by animateFloatAsState(
        targetValue = incomeProportion,
        animationSpec = tween(durationMillis = 500),
        label = "transactions_income_ratio_anim"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_summary_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Micro-Label & Calm Status Pill (aligned with NetCashFlowCard & BalanceCard)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (monthTitle.isNotBlank()) {
                        "${monthTitle.uppercase(Locale.ENGLISH)} CASH FLOW"
                    } else {
                        "MONTHLY CASH FLOW"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (isPositive) IncomeGreen else ExpenseRed).copy(
                        alpha = if (isDark) 0.16f else 0.1f
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPositive) Icons.Outlined.TrendingUp else Icons.Outlined.TrendingDown,
                            contentDescription = null,
                            tint = netColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isPositive) {
                                "Surplus • %.0f%%".format(Locale.ENGLISH, abs(savingsRate))
                            } else {
                                "Deficit • %.0f%%".format(Locale.ENGLISH, abs(savingsRate))
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = netColor
                        )
                    }
                }
            }

            // Net Cash Flow Hero Headline
            Text(
                text = (if (isPositive) "+" else "-") + " " + currencyFormatter.format(abs(netSavings)),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-1.0).sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = if (isPositive) MaterialTheme.colorScheme.onSurface else expenseColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Slim Dual-Tone Proportion Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (income > 0.0 || expense > 0.0) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (animatedIncomeProportion > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(animatedIncomeProportion.coerceAtLeast(0.01f))
                                    .background(incomeColor)
                            )
                        }
                        if (1f - animatedIncomeProportion > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight((1f - animatedIncomeProportion).coerceAtLeast(0.01f))
                                    .background(expenseColor)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f),
                thickness = 0.7.dp
            )

            // Quiet Inline Credit / Debit Columns (tappable to filter list)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineSummaryFlowColumn(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = onCreditClick != null) { onCreditClick?.invoke() }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("summary_credit_filter"),
                    label = "Total Credit",
                    amount = currencyFormatter.format(income),
                    shareText = if (income > 0.0 || expense > 0.0) {
                        "%.0f%%".format(Locale.ENGLISH, animatedIncomeProportion * 100f)
                    } else {
                        "0%"
                    },
                    accentColor = incomeColor,
                    isIncome = true
                )

                VerticalDivider(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .height(34.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.3f else 0.45f)
                )

                InlineSummaryFlowColumn(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = onDebitClick != null) { onDebitClick?.invoke() }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("summary_debit_filter"),
                    label = "Total Debit",
                    amount = currencyFormatter.format(expense),
                    shareText = if (income > 0.0 || expense > 0.0) {
                        "%.0f%%".format(Locale.ENGLISH, (1f - animatedIncomeProportion) * 100f)
                    } else {
                        "0%"
                    },
                    accentColor = expenseColor,
                    isIncome = false
                )
            }
        }
    }
}

@Composable
private fun InlineSummaryFlowColumn(
    modifier: Modifier = Modifier,
    label: String,
    amount: String,
    shareText: String,
    accentColor: Color,
    isIncome: Boolean
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(10.dp)
                    )
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = shareText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = accentColor
            )
        }

        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
