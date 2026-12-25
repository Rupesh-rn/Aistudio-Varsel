package com.varsel.expensetracker.ui.budget.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.domain.model.budget.MonthlyAffordabilitySummary
import com.varsel.expensetracker.ui.budget.BudgetCalculator

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonthlyAffordabilityCard(
    summary: MonthlyAffordabilitySummary,
    modifier: Modifier = Modifier
) {
    if (!summary.hasActiveMonthlyBudget) return

    val colorScheme = MaterialTheme.colorScheme
    val isShortfall = summary.isShortfall

    val containerColor = if (isShortfall) {
        colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        colorScheme.primaryContainer.copy(alpha = 0.42f)
    }
    val borderColor = if (isShortfall) {
        colorScheme.error.copy(alpha = 0.45f)
    } else {
        colorScheme.primary.copy(alpha = 0.35f)
    }
    val badgeBg = if (isShortfall) colorScheme.errorContainer else colorScheme.primaryContainer
    val badgeContent = if (isShortfall) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer
    val progressColor = if (isShortfall) colorScheme.error else colorScheme.primary

    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_affordability_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isShortfall) Icons.Outlined.WarningAmber else Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = badgeContent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isShortfall) "Balance May Fall Short" else "Month Fully Covered",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "All accounts vs remaining budget & fixed bills",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = if (isShortfall) {
                            "-${BudgetCalculator.formatCurrency(summary.shortfallAmount, round = true)}"
                        } else {
                            "+${BudgetCalculator.formatCurrency(summary.netBalanceAfterCommitments, round = true)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = badgeContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LinearWavyProgressIndicator(
                progress = { summary.coverageRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = progressColor,
                trackColor = colorScheme.surfaceContainerHigh
            )

            HorizontalDivider(
                color = borderColor.copy(alpha = 0.55f),
                thickness = 0.8.dp
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AffordabilityBreakdownRow(
                    label = "Available balance (all accounts)",
                    amount = summary.availableBalance,
                    isHighlight = true
                )
                AffordabilityBreakdownRow(
                    label = "Remaining monthly budget",
                    amount = -summary.remainingMonthlyBudget
                )
                if (summary.unpaidEmisDue > 0.0) {
                    AffordabilityBreakdownRow(
                        label = "Unpaid EMIs due (${summary.unpaidEmiCount})",
                        amount = -summary.unpaidEmisDue
                    )
                }
                if (summary.unpaidRecurringDue > 0.0) {
                    AffordabilityBreakdownRow(
                        label = "Unpaid subs & bills (${summary.unpaidRecurringCount})",
                        amount = -summary.unpaidRecurringDue
                    )
                }
            }
        }
    }
}

@Composable
private fun AffordabilityBreakdownRow(
    label: String,
    amount: Double,
    isHighlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (isHighlight) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 12.5.sp
            ),
            color = if (isHighlight) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Text(
            text = if (amount < 0) {
                "-${BudgetCalculator.formatCurrency(-amount, round = true)}"
            } else {
                BudgetCalculator.formatCurrency(amount, round = true)
            },
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (isHighlight) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
