package com.varsel.expensetracker.ui.dashboard.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.model.FinancialInsight
import com.varsel.expensetracker.ui.model.InsightActionTarget
import com.varsel.expensetracker.ui.model.InsightType

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InsightsCard(
    insights: List<FinancialInsight>,
    modifier: Modifier = Modifier,
    onInsightAction: (FinancialInsight) -> Unit = {},
    onIgnoreInsight: (FinancialInsight) -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {},
    onNavigateToTransactions: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToImport: () -> Unit = {},
    onNavigateToRecurring: () -> Unit = {}
) {
    if (insights.isEmpty()) return

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { insights.size })

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header with Expressive Pill Counter Indicators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = "Actionable Insights",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (insights.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(insights.size) { index ->
                        val isSelected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 20.dp else 6.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "insight_dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                        )
                    }
                }
            }
        }

        // Swipeable Expressive Insight Deck
        HorizontalPager(
            state = pagerState,
            key = { index -> insights.getOrNull(index)?.id ?: index },
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 12.dp
        ) { page ->
            val insight = insights[page]
            ActionableInsightTile(
                insight = insight,
                onActionClick = {
                    onInsightAction(insight)
                    when (insight.actionTarget) {
                        InsightActionTarget.BUDGETS -> onNavigateToBudgets()
                        InsightActionTarget.ANALYTICS -> onNavigateToAnalytics()
                        InsightActionTarget.TRANSACTIONS -> onNavigateToTransactions()
                        InsightActionTarget.IMPORT -> onNavigateToImport()
                        InsightActionTarget.RECURRING -> onNavigateToRecurring()
                    }
                },
                onIgnoreClick = { onIgnoreInsight(insight) }
            )
        }
    }
}

@Composable
private fun ActionableInsightTile(
    insight: FinancialInsight,
    onActionClick: () -> Unit,
    onIgnoreClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    val (accentColor, containerColor, borderColor, badgeBg, badgeText, actionTag) = when (insight.type) {
        InsightType.POSITIVE -> InsightPalette(
            accent = colorScheme.primary,
            container = colorScheme.primaryContainer.copy(alpha = 0.42f),
            border = colorScheme.primary.copy(alpha = 0.35f),
            badgeBg = colorScheme.primaryContainer,
            badgeText = colorScheme.onPrimaryContainer,
            defaultTag = "Momentum"
        )
        InsightType.ATTENTION -> InsightPalette(
            accent = colorScheme.error,
            container = colorScheme.errorContainer.copy(alpha = 0.55f),
            border = colorScheme.error.copy(alpha = 0.4f),
            badgeBg = colorScheme.errorContainer,
            badgeText = colorScheme.onErrorContainer,
            defaultTag = "Action Needed"
        )
        InsightType.NEUTRAL -> InsightPalette(
            accent = colorScheme.secondary,
            container = colorScheme.surfaceContainerLow,
            border = colorScheme.outlineVariant.copy(alpha = 0.55f),
            badgeBg = colorScheme.secondaryContainer,
            badgeText = colorScheme.onSecondaryContainer,
            defaultTag = "Overview"
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onActionClick)
            .testTag("insight_card_${insight.id}"),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Emoji badge + Title + Highlight Metric pill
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
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = insight.emoji,
                                fontSize = 18.sp
                            )
                        }
                    }

                    Text(
                        text = insight.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = insight.metricHighlight ?: actionTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Description — allow 3 lines so itemized balance-vs-budget breakdowns stay readable
            Text(
                text = insight.description,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Action Row: Ignore button + Primary tonal pill CTA (48.dp touch targets guaranteed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onIgnoreClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("ignore_insight_${insight.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ignore",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                FilledTonalButton(
                    onClick = onActionClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = badgeBg,
                        contentColor = badgeText
                    ),
                    modifier = Modifier.testTag("action_insight_${insight.id}")
                ) {
                    Text(
                        text = insight.actionLabel ?: "View Details",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private data class InsightPalette<C>(
    val accent: C,
    val container: C,
    val border: C,
    val badgeBg: C,
    val badgeText: C,
    val defaultTag: String
)
