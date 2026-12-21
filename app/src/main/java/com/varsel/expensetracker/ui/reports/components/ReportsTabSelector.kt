package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DonutSmall
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.reports.ReportsFlow
import com.varsel.expensetracker.ui.reports.ReportsTab
import com.varsel.expensetracker.ui.theme.isDark

/**
 * Consolidated Sticky Control Row:
 * Houses both the Mode switcher (Overview vs Compare) and the Flow switcher (Expenses vs Income).
 * Serves as the single source of truth for switching flows during scroll.
 */
@Composable
fun ReportsStickyControls(
    selectedTab: ReportsTab,
    onTabSelected: (ReportsTab) -> Unit,
    selectedFlow: ReportsFlow,
    onFlowSelected: (ReportsFlow) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activePillBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surface

    val expenseAccent = if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)
    val incomeAccent = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Mode Switcher (Overview vs Compare)
        Surface(
            modifier = Modifier.weight(0.95f),
            shape = RoundedCornerShape(14.dp),
            color = trackColor
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentedPill(
                    label = "Overview",
                    icon = Icons.Default.DonutSmall,
                    selected = selectedTab == ReportsTab.OVERVIEW,
                    activeBg = activePillBg,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = { onTabSelected(ReportsTab.OVERVIEW) },
                    modifier = Modifier.weight(1f)
                )

                SegmentedPill(
                    label = "Compare",
                    icon = Icons.Default.ShowChart,
                    selected = selectedTab == ReportsTab.COMPARE,
                    activeBg = activePillBg,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = { onTabSelected(ReportsTab.COMPARE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Flow Switcher (Expenses vs Income)
        Surface(
            modifier = Modifier.weight(1.05f),
            shape = RoundedCornerShape(14.dp),
            color = trackColor
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentedPill(
                    label = "Expenses",
                    icon = Icons.Outlined.ArrowUpward,
                    selected = selectedFlow == ReportsFlow.EXPENSES,
                    activeBg = activePillBg,
                    activeColor = expenseAccent,
                    onClick = { onFlowSelected(ReportsFlow.EXPENSES) },
                    modifier = Modifier.weight(1f)
                )

                SegmentedPill(
                    label = "Income",
                    icon = Icons.Outlined.ArrowDownward,
                    selected = selectedFlow == ReportsFlow.INCOME,
                    activeBg = activePillBg,
                    activeColor = incomeAccent,
                    onClick = { onFlowSelected(ReportsFlow.INCOME) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Single tab selector for standalone view.
 */
@Composable
fun ReportsTabSelector(
    selectedTab: ReportsTab,
    onTabSelected: (ReportsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activePillBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = trackColor
    ) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SegmentedPill(
                label = "Overview",
                icon = Icons.Default.DonutSmall,
                selected = selectedTab == ReportsTab.OVERVIEW,
                activeBg = activePillBg,
                activeColor = MaterialTheme.colorScheme.primary,
                onClick = { onTabSelected(ReportsTab.OVERVIEW) },
                modifier = Modifier.weight(1f)
            )

            SegmentedPill(
                label = "Compare & Trends",
                icon = Icons.Default.ShowChart,
                selected = selectedTab == ReportsTab.COMPARE,
                activeBg = activePillBg,
                activeColor = MaterialTheme.colorScheme.primary,
                onClick = { onTabSelected(ReportsTab.COMPARE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SegmentedPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeBg: Color,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) activeBg else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "seg_bg"
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160),
        label = "seg_fg"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = backgroundColor,
        shadowElevation = if (selected) 0.5.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp
                ),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

