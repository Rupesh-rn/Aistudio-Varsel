package com.varsel.expensetracker.ui.reports.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.reports.BreakdownLens
import com.varsel.expensetracker.ui.reports.ReportsFlow
import com.varsel.expensetracker.ui.theme.isDark

@Composable
fun MoneyFlowCard(
    selectedFlow: ReportsFlow,
    @Suppress("UNUSED_PARAMETER") onFlowSelected: (ReportsFlow) -> Unit = {},
    selectedLens: BreakdownLens = BreakdownLens.CATEGORIES,
    onLensSelected: (BreakdownLens) -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedFlow == ReportsFlow.EXPENSES) "Expenses Breakdown" else "Income Breakdown",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                BreakdownLensToggle(
                    selectedLens = selectedLens,
                    onLensSelected = onLensSelected
                )
            }

            content()
        }
    }
}

@Composable
private fun BreakdownLensToggle(
    selectedLens: BreakdownLens,
    onLensSelected: (BreakdownLens) -> Unit
) {
    val entries = BreakdownLens.entries
    SingleChoiceSegmentedButtonRow {
        entries.forEachIndexed { index, lens ->
            val isSelected = selectedLens == lens
            SegmentedButton(
                selected = isSelected,
                onClick = { onLensSelected(lens) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = entries.size),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                icon = {},
                modifier = Modifier
                    .height(32.dp)
                    .testTag("breakdown_lens_${lens.name.lowercase()}"),
                label = {
                    Text(
                        text = if (lens == BreakdownLens.CATEGORIES) "Categories" else "Payees",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
        }
    }
}
