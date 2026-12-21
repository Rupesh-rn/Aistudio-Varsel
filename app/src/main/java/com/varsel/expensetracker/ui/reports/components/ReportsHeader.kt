package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.reports.ComparisonWindow
import com.varsel.expensetracker.ui.theme.isDark
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Modernized fintech Reports page header.
 * Provides unified navigation, swipeable period stepping with tap-to-pick Month/Year dialog,
 * comparison window switching, and tactile filter/export buttons.
 */
@Composable
fun ReportsHeader(
    periodLabel: String,
    accountFilterLabel: String,
    hasActiveAccountFilter: Boolean,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onFilterClick: () -> Unit,
    onBackClick: (() -> Unit)? = null,
    onExportClick: (() -> Unit)? = null,
    isPreviousEnabled: Boolean = true,
    isNextEnabled: Boolean = true,
    showComparisonWindowSelector: Boolean = false,
    selectedComparisonWindow: ComparisonWindow = ComparisonWindow.THREE_MONTHS,
    onComparisonWindowSelected: (ComparisonWindow) -> Unit = {},
    selectedMonth: YearMonth = YearMonth.now(),
    disableFutureMonths: Boolean = false,
    onSelectMonth: ((YearMonth) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.isDark
    val haptic = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }

    var slideDirection by remember { mutableIntStateOf(0) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val cardBg = if (isDark) Color(0xFF1E293B).copy(alpha = 0.65f) else Color(0xFFF8FAFC)
    val cardBorder = if (isDark) Color(0xFF334155).copy(alpha = 0.5f) else Color(0xFFE2E8F0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Navigation Row: Back Button + Title + Subtitle + Tactile Filter Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (onBackClick != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF1E293B).copy(alpha = 0.8f) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("reports_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Financial Reports",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        ),
                        color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                    )
                    Text(
                        text = "Cash flow distribution & analytics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tactile Filter Pill
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onFilterClick),
                    shape = RoundedCornerShape(14.dp),
                    color = if (hasActiveAccountFilter) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                    } else {
                        cardBg
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasActiveAccountFilter) MaterialTheme.colorScheme.primary else cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FilterList,
                            contentDescription = "Filter accounts",
                            tint = if (hasActiveAccountFilter) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                            },
                            modifier = Modifier.size(18.dp)
                        )

                        if (hasActiveAccountFilter) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }

                        Text(
                            text = if (hasActiveAccountFilter) accountFilterLabel else "Filter",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (hasActiveAccountFilter) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                            },
                            maxLines = 1
                        )
                    }
                }

                // Export Action Pill
                if (onExportClick != null) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onExportClick)
                            .testTag("reports_export_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = "Export report",
                                tint = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Period Navigation Bento Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            var accumulatedDragX by remember { mutableFloatStateOf(0f) }
            var swipeHandled by remember { mutableStateOf(false) }
            val currentOnPreviousPeriod by rememberUpdatedState(onPreviousPeriod)
            val currentOnNextPeriod by rememberUpdatedState(onNextPeriod)

            // Swipeable Period Stepper Card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(isPreviousEnabled, isNextEnabled, swipeThresholdPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                accumulatedDragX = 0f
                                swipeHandled = false
                            },
                            onDragEnd = {
                                accumulatedDragX = 0f
                                swipeHandled = false
                            },
                            onDragCancel = {
                                accumulatedDragX = 0f
                                swipeHandled = false
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                if (swipeHandled) return@detectHorizontalDragGestures
                                accumulatedDragX += dragAmount
                                if (accumulatedDragX <= -swipeThresholdPx && isNextEnabled) {
                                    swipeHandled = true
                                    slideDirection = 1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnNextPeriod()
                                } else if (accumulatedDragX >= swipeThresholdPx && isPreviousEnabled) {
                                    swipeHandled = true
                                    slideDirection = -1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnPreviousPeriod()
                                }
                            }
                        )
                    }
                    .testTag("reports_month_swipe_card"),
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            slideDirection = -1
                            onPreviousPeriod()
                        },
                        enabled = isPreviousEnabled,
                        modifier = Modifier.testTag("reports_prev_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous period",
                            tint = if (isPreviousEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Tap center month label to open Month & Year picker dialog
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = onSelectMonth != null) {
                                showMonthPicker = true
                            }
                            .padding(horizontal = 6.dp)
                            .testTag("reports_month_picker_trigger"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = periodLabel,
                            transitionSpec = {
                                val dir = if (slideDirection >= 0) 1 else -1
                                (slideInHorizontally(animationSpec = tween(220)) { width -> dir * (width / 3) } +
                                    fadeIn(animationSpec = tween(180))) togetherWith
                                    (slideOutHorizontally(animationSpec = tween(200)) { width -> -dir * (width / 3) } +
                                        fadeOut(animationSpec = tween(160)))
                            },
                            label = "reports_period_label_slide"
                        ) { label ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = "Pick month",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            slideDirection = 1
                            onNextPeriod()
                        },
                        enabled = isNextEnabled,
                        modifier = Modifier.testTag("reports_next_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next period",
                            tint = if (isNextEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Comparison Window Selector (3M / 6M)
            if (showComparisonWindowSelector) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    tonalElevation = 1.dp,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        ComparisonWindow.values().forEach { window ->
                            val isSelected = window == selectedComparisonWindow
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onComparisonWindowSelected(window) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                tonalElevation = if (isSelected) 2.dp else 0.dp
                            ) {
                                Text(
                                    text = when (window) {
                                        ComparisonWindow.THREE_MONTHS -> "3M"
                                        ComparisonWindow.SIX_MONTHS -> "6M"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker && onSelectMonth != null) {
        MonthYearPickerDialog(
            initialSelection = selectedMonth,
            disableFutureMonths = disableFutureMonths,
            onDismiss = { showMonthPicker = false },
            onMonthSelected = { picked ->
                slideDirection = if (picked.isBefore(selectedMonth)) -1 else 1
                showMonthPicker = false
                onSelectMonth(picked)
            }
        )
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialSelection: YearMonth,
    disableFutureMonths: Boolean,
    onDismiss: () -> Unit,
    onMonthSelected: (YearMonth) -> Unit
) {
    val currentMonth = YearMonth.now()
    var browsedYear by remember(initialSelection) { mutableIntStateOf(initialSelection.year) }
    val monthRows = remember { Month.values().toList().chunked(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { browsedYear -= 1 },
                    modifier = Modifier.testTag("month_picker_prev_year")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous year"
                    )
                }

                Text(
                    text = browsedYear.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val nextYearEnabled = !disableFutureMonths || browsedYear < currentMonth.year
                IconButton(
                    onClick = { browsedYear += 1 },
                    enabled = nextYearEnabled,
                    modifier = Modifier.testTag("month_picker_next_year")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next year"
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                monthRows.forEach { rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEach { month ->
                            val candidate = YearMonth.of(browsedYear, month)
                            val isSelected = candidate == initialSelection
                            val isFutureBlocked = disableFutureMonths && candidate.isAfter(currentMonth)
                            val label = month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isFutureBlocked) {
                                        onMonthSelected(candidate)
                                    }
                                    .testTag("month_picker_item_${candidate}"),
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    candidate == currentMonth -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (candidate == currentMonth && !isSelected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                } else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected || candidate == currentMonth) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isFutureBlocked -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (!initialSelection.equals(currentMonth)) {
                TextButton(onClick = { onMonthSelected(currentMonth) }) {
                    Text("This Month")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
