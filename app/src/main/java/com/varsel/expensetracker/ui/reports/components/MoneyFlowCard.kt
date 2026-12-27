package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedFlow == ReportsFlow.EXPENSES) "Expenses Breakdown" else "Income Breakdown",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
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
    val outlineColor = MaterialTheme.colorScheme.outline
    val activeContainer = MaterialTheme.colorScheme.secondaryContainer
    val activeContent = MaterialTheme.colorScheme.onSecondaryContainer
    val inactiveContent = MaterialTheme.colorScheme.onSurface
    val entries = BreakdownLens.entries

    // Content-sized compact M3 outlined segmented toggle matching ReportsTabSelector visually
    // without forcing wide equal-width columns that truncate "Expenses Breakdown".
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, outlineColor)
    ) {
        Row(
            modifier = Modifier.height(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEachIndexed { index, lens ->
                val isSelected = selectedLens == lens
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) activeContainer else Color.Transparent,
                    animationSpec = tween(160),
                    label = "breakdown_lens_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) activeContent else inactiveContent,
                    animationSpec = tween(160),
                    label = "breakdown_lens_fg"
                )
                val segmentShape = when (index) {
                    0 -> RoundedCornerShape(topStart = 15.dp, bottomStart = 15.dp)
                    entries.lastIndex -> RoundedCornerShape(topEnd = 15.dp, bottomEnd = 15.dp)
                    else -> RoundedCornerShape(0.dp)
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(min = 48.dp)
                        .heightIn(min = 30.dp)
                        .clip(segmentShape)
                        .background(bgColor)
                        .clickable { onLensSelected(lens) }
                        .padding(horizontal = 9.dp)
                        .testTag("breakdown_lens_${lens.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (lens == BreakdownLens.CATEGORIES) "Categories" else "Payees",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = 0.sp
                        ),
                        color = fgColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (index < entries.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(outlineColor)
                    )
                }
            }
        }
    }
}
