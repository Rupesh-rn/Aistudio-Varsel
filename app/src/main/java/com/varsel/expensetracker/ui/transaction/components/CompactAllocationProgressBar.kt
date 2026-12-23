package com.varsel.expensetracker.ui.transaction.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.ui.budget.BudgetCalculator

@Composable
fun CompactAllocationProgressBar(
    allocatedAmount: Double,
    remainingAmount: Double,
    totalAmount: Double,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val progressRatio = if (totalAmount > 0.0) {
        (allocatedAmount / totalAmount).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val isFullyAllocated = remainingAmount <= 0.01

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${BudgetCalculator.formatCurrency(allocatedAmount)} allocated",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            Text(
                text = if (isFullyAllocated) {
                    "Fully allocated"
                } else {
                    "${BudgetCalculator.formatCurrency(remainingAmount)} left"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isFullyAllocated) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isFullyAllocated) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (progressRatio > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressRatio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
    }
}
