package com.varsel.expensetracker.ui.reports.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DonutSmall
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.ui.reports.ComparisonMode
import com.varsel.expensetracker.ui.reports.ReportsFlow
import com.varsel.expensetracker.ui.reports.ReportsTab

/**
 * Consolidated Sticky Control Header:
 * - Row 1: Full-width 3-tab selector (Overview | Compare | Insights).
 * - Row 2 (contextual):
 *   - Overview: Expenses | Income
 *   - Compare: Expenses | Income | Net
 *   - Insights: hidden (50/30/20 unifies income, expenses, and savings)
 */
@Composable
fun ReportsStickyControls(
    selectedTab: ReportsTab,
    onTabSelected: (ReportsTab) -> Unit,
    selectedFlow: ReportsFlow,
    onFlowSelected: (ReportsFlow) -> Unit,
    modifier: Modifier = Modifier,
    showNetOption: Boolean = false,
    selectedComparisonMode: ComparisonMode = ComparisonMode.fromReportsFlow(selectedFlow),
    onComparisonModeSelected: (ComparisonMode) -> Unit = { onFlowSelected(it.toReportsFlowOrDefault()) }
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Row 1: Overview | Compare | Insights
        ReportsSegmentedRow {
            ReportsSegmentedButton(
                label = "Overview",
                icon = Icons.Default.DonutSmall,
                selected = selectedTab == ReportsTab.OVERVIEW,
                index = 0,
                count = 3,
                onClick = { onTabSelected(ReportsTab.OVERVIEW) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("reports_tab_overview")
            )

            ReportsSegmentedButton(
                label = "Compare",
                icon = Icons.AutoMirrored.Filled.ShowChart,
                selected = selectedTab == ReportsTab.COMPARE,
                index = 1,
                count = 3,
                onClick = { onTabSelected(ReportsTab.COMPARE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("reports_tab_compare")
            )

            ReportsSegmentedButton(
                label = "Insights",
                icon = Icons.Default.Insights,
                selected = selectedTab == ReportsTab.INSIGHTS,
                index = 2,
                count = 3,
                onClick = { onTabSelected(ReportsTab.INSIGHTS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("reports_tab_insights")
            )
        }

        // Row 2: Contextual Flow Switcher (hidden on Insights tab)
        when {
            selectedTab == ReportsTab.COMPARE && showNetOption -> {
                ReportsSegmentedRow {
                    ReportsSegmentedButton(
                        label = "Expenses",
                        icon = Icons.Outlined.ArrowUpward,
                        selected = selectedComparisonMode == ComparisonMode.EXPENSES,
                        index = 0,
                        count = 3,
                        onClick = { onComparisonModeSelected(ComparisonMode.EXPENSES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("compare_mode_expenses")
                    )

                    ReportsSegmentedButton(
                        label = "Income",
                        icon = Icons.Outlined.ArrowDownward,
                        selected = selectedComparisonMode == ComparisonMode.INCOME,
                        index = 1,
                        count = 3,
                        onClick = { onComparisonModeSelected(ComparisonMode.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("compare_mode_income")
                    )

                    ReportsSegmentedButton(
                        label = "Net",
                        icon = Icons.Default.AccountBalanceWallet,
                        selected = selectedComparisonMode == ComparisonMode.NET,
                        index = 2,
                        count = 3,
                        onClick = { onComparisonModeSelected(ComparisonMode.NET) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("compare_mode_net")
                    )
                }
            }

            selectedTab == ReportsTab.OVERVIEW -> {
                ReportsSegmentedRow {
                    ReportsSegmentedButton(
                        label = "Expenses",
                        icon = Icons.Outlined.ArrowUpward,
                        selected = selectedFlow == ReportsFlow.EXPENSES,
                        index = 0,
                        count = 2,
                        onClick = { onFlowSelected(ReportsFlow.EXPENSES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_flow_expenses")
                    )

                    ReportsSegmentedButton(
                        label = "Income",
                        icon = Icons.Outlined.ArrowDownward,
                        selected = selectedFlow == ReportsFlow.INCOME,
                        index = 1,
                        count = 2,
                        onClick = { onFlowSelected(ReportsFlow.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_flow_income")
                    )
                }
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
    ReportsSegmentedRow(modifier = modifier) {
        ReportsSegmentedButton(
            label = "Overview",
            icon = Icons.Default.DonutSmall,
            selected = selectedTab == ReportsTab.OVERVIEW,
            index = 0,
            count = 3,
            onClick = { onTabSelected(ReportsTab.OVERVIEW) },
            modifier = Modifier.weight(1f)
        )

        ReportsSegmentedButton(
            label = "Compare",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            selected = selectedTab == ReportsTab.COMPARE,
            index = 1,
            count = 3,
            onClick = { onTabSelected(ReportsTab.COMPARE) },
            modifier = Modifier.weight(1f)
        )

        ReportsSegmentedButton(
            label = "Insights",
            icon = Icons.Default.Insights,
            selected = selectedTab == ReportsTab.INSIGHTS,
            index = 2,
            count = 3,
            onClick = { onTabSelected(ReportsTab.INSIGHTS) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ReportsSegmentedRow(
    modifier: Modifier = Modifier,
    content: @Composable SingleChoiceSegmentedButtonRowScope.() -> Unit
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun SingleChoiceSegmentedButtonRowScope.ReportsSegmentedButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SegmentedButton(
        selected = selected,
        onClick = onClick,
        shape = SegmentedButtonDefaults.itemShape(index = index, count = count),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = modifier.height(34.dp),
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}
