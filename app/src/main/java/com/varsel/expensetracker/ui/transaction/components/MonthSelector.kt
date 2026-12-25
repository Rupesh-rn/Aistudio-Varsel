package com.varsel.expensetracker.ui.transaction.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.transaction.TransactionMonth
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthSelector(
    months: List<TransactionMonth>,
    selectedMonth: TransactionMonth?,
    onMonthSelected: (TransactionMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    // Chronological order: oldest month on the left, latest month last on the right
    val orderedMonths = remember(months) {
        months.sortedBy { it.yearMonth }
    }
    val currentYear = remember { YearMonth.now().year }
    val listState = rememberLazyListState()
    var hasInitialScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(selectedMonth, orderedMonths) {
        val targetIndex = orderedMonths.indexOfFirst { it == selectedMonth }
            .takeIf { it >= 0 }
            ?: orderedMonths.lastIndex
        if (targetIndex >= 0) {
            if (!hasInitialScrolled) {
                listState.scrollToItem(targetIndex)
                hasInitialScrolled = true
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("horizontal_month_selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(
            items = orderedMonths,
            key = { _, month -> month.yearMonth.toString() }
        ) { _, month ->
            val isSelected = month == selectedMonth
            val cornerRadius by animateDpAsState(
                targetValue = if (isSelected) 20.dp else 12.dp,
                animationSpec = spring(),
                label = "month_chip_corner"
            )
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "month_chip_container"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "month_chip_content"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                },
                label = "month_chip_border"
            )

            val shortMonth = month.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            val label = if (month.yearMonth.year == currentYear) {
                shortMonth
            } else {
                val shortYear = (month.yearMonth.year % 100).toString().padStart(2, '0')
                "$shortMonth '$shortYear"
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(cornerRadius))
                    .clickable { onMonthSelected(month) }
                    .testTag("month_pill_${month.yearMonth}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(cornerRadius),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                    tonalElevation = if (isSelected) 2.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isSelected) {
                            Surface(
                                shape = CircleShape,
                                color = contentColor,
                                modifier = Modifier.size(5.dp)
                            ) {}
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                letterSpacing = 0.1.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
