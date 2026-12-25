package com.varsel.expensetracker.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.varsel.expensetracker.ui.components.rememberClickRotation
import com.varsel.expensetracker.ui.navigation.LocalFloatingNavPadding
import com.varsel.expensetracker.ui.settings.general.GeneralSettingsViewModel
import com.varsel.expensetracker.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class MoreToolItem(
    val route: String,
    val title: String,
    val caption: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun MoreScreen(
    onLoansClick: () -> Unit,
    onImportClick: () -> Unit,
    onBudgetsClick: () -> Unit = {},
    onReportsClick: () -> Unit = {},
    onTransactionsClick: () -> Unit = {},
    onHeatmapClick: () -> Unit = {},
    onRecurringClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onGeneralSettingsClick: () -> Unit = {},
    onDataQualityClick: () -> Unit = {},
    viewModel: GeneralSettingsViewModel = hiltViewModel()
) {
    val generalConfig by viewModel.generalConfig.collectAsStateWithLifecycle()
    val pinnedTabs = generalConfig.navigationTabs
    val isDark = MaterialTheme.colorScheme.isDark
    val floatingNavPadding = LocalFloatingNavPadding.current

    val unpinnedTools = remember(
        pinnedTabs,
        onBudgetsClick,
        onRecurringClick,
        onLoansClick,
        onReportsClick,
        onTransactionsClick,
        onHeatmapClick
    ) {
        buildList {
            if (!pinnedTabs.contains("budgets")) {
                add(
                    MoreToolItem(
                        route = "budgets",
                        title = "Budgets & Goals",
                        caption = "Limits & saving goals",
                        icon = Icons.Outlined.PieChart,
                        onClick = onBudgetsClick
                    )
                )
            }
            if (!pinnedTabs.contains("recurring")) {
                add(
                    MoreToolItem(
                        route = "recurring",
                        title = "Recurring",
                        caption = "Bills & renewals",
                        icon = Icons.Outlined.Repeat,
                        onClick = onRecurringClick
                    )
                )
            }
            if (!pinnedTabs.contains("loans")) {
                add(
                    MoreToolItem(
                        route = "loans",
                        title = "Loans & EMIs",
                        caption = "Debts & schedules",
                        icon = Icons.Outlined.AccountBalance,
                        onClick = onLoansClick
                    )
                )
            }
            if (!pinnedTabs.contains("reports")) {
                add(
                    MoreToolItem(
                        route = "reports",
                        title = "Reports",
                        caption = "Trends & insights",
                        icon = Icons.Outlined.Assessment,
                        onClick = onReportsClick
                    )
                )
            }
            if (!pinnedTabs.contains("transactions")) {
                add(
                    MoreToolItem(
                        route = "transactions",
                        title = "Ledger",
                        caption = "All records",
                        icon = Icons.Outlined.ListAlt,
                        onClick = onTransactionsClick
                    )
                )
            }
            if (!pinnedTabs.contains("calendar_heatmap")) {
                add(
                    MoreToolItem(
                        route = "calendar_heatmap",
                        title = "Heatmap",
                        caption = "Daily intensity",
                        icon = Icons.Outlined.CalendarMonth,
                        onClick = onHeatmapClick
                    )
                )
            }
        }
    }

    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 18.dp,
                bottom = 24.dp + floatingNavPadding
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial Header
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Financial Tools",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Explore tools, import statements & manage your workspace",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Unpinned Tools Bento Grid
        if (unpinnedTools.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreSectionLabel(text = "TOOLS")

                unpinnedTools.chunked(2).forEachIndexed { rowIndex, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEachIndexed { colIndex, tool ->
                            val globalIndex = rowIndex * 2 + colIndex
                            val (badgeBg, badgeTint) = when (globalIndex % 3) {
                                0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            }
                            ToolBentoTile(
                                item = tool,
                                badgeBg = badgeBg,
                                badgeTint = badgeTint,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Statements & Data Health Grouped Card
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MoreSectionLabel(text = "STATEMENTS & HEALTH")

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GroupedActionRow(
                        title = "Import Statement",
                        subtitle = "Parse bank PDFs & auto-categorize entries",
                        icon = Icons.Outlined.UploadFile,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        trailingBadge = "PDF",
                        testTag = "tool_card_import_statement",
                        onClick = onImportClick
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.7.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.45f)
                    )

                    GroupedActionRow(
                        title = "Data Quality & Health",
                        subtitle = "Audit duplicates, balances & split integrity",
                        icon = Icons.Outlined.FactCheck,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        testTag = "tool_card_data_quality_&_health",
                        onClick = onDataQualityClick
                    )
                }
            }
        }

        // Workspace & Settings Grouped Card
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MoreSectionLabel(text = "WORKSPACE")

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                val coroutineScope = rememberCoroutineScope()
                val (tuneRotation, triggerTuneRotation) = rememberClickRotation(stepDegrees = 180f)
                val (gearRotation, triggerGearRotation) = rememberClickRotation(stepDegrees = 90f)
                Column(modifier = Modifier.fillMaxWidth()) {
                    GroupedActionRow(
                        title = "Customize Home & Tabs",
                        subtitle = "Choose pinned tabs, widgets & layout",
                        icon = Icons.Outlined.Tune,
                        iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconRotation = tuneRotation,
                        testTag = "more_customize_workspace",
                        onClick = {
                            triggerTuneRotation()
                            coroutineScope.launch {
                                delay(110L)
                                onGeneralSettingsClick()
                            }
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.7.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.45f)
                    )

                    GroupedActionRow(
                        title = "Settings",
                        subtitle = "Appearance, security, alerts & backup",
                        icon = Icons.Outlined.Settings,
                        iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconRotation = gearRotation,
                        testTag = "more_settings_row",
                        onClick = {
                            triggerGearRotation()
                            coroutineScope.launch {
                                delay(120L)
                                onSettingsClick()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.5.sp,
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ToolBentoTile(
    item: MoreToolItem,
    badgeBg: Color,
    badgeTint: Color,
    cardBg: Color,
    cardBorder: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = item.onClick)
            .testTag("tool_card_${item.route}"),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = badgeTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GroupedActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    iconRotation: Float = 0f,
    trailingBadge: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = iconContainerColor,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(21.dp)
                        .rotate(iconRotation)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingBadge != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}
