package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.rememberAnimatedProgress
import com.varsel.expensetracker.ui.reports.ReportsExpenseCategory
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpenseCategoryList(
    categories: List<ReportsExpenseCategory>,
    selectedCategory: String?,
    selectedCategories: Set<String> = emptySet(),
    isSelectionMode: Boolean = false,
    onToggleSelectionMode: () -> Unit = {},
    onCategorySelected: (String?) -> Unit,
    onCategoryLongPress: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) {
        Text(
            text = "No expenses for this period.",
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.isDark
    val haptics = LocalHapticFeedback.current
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val total = categories.sumOf { it.totalAmount }
    val activeSelection = if (selectedCategories.isNotEmpty()) {
        selectedCategories
    } else {
        setOfNotNull(selectedCategory)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Section header with inline Select / Done toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "${categories.size}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggleSelectionMode)
                    .testTag("expense_selection_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelectionMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelectionMode) Icons.Default.Check else Icons.Outlined.Checklist,
                            contentDescription = if (isSelectionMode) "Exit selection mode" else "Select categories",
                            tint = if (isSelectionMode) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSelectionMode) "Done" else "Select",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSelectionMode) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        categories.forEachIndexed { index, category ->
            val percentage = if (total > 0.0) {
                (category.totalAmount / total) * 100.0
            } else 0.0

            val isSelected = category.category in activeSelection
            val itemColor = CategoryPalette.colorFor(category.category)

            val backgroundColor by animateColorAsState(
                targetValue = if (isSelected) itemColor.copy(alpha = if (isDark) 0.16f else 0.09f) else Color.Transparent,
                animationSpec = tween(160),
                label = "cat_item_bg"
            )
            val rowAlpha = if (isSelectionMode && activeSelection.isNotEmpty() && !isSelected) 0.6f else 1f

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(rowAlpha)
                    .clip(RoundedCornerShape(12.dp))
                    .background(backgroundColor)
                    .combinedClickable(
                        onClick = {
                            if (isSelectionMode) {
                                onCategorySelected(category.category)
                            } else {
                                onCategorySelected(if (isSelected) null else category.category)
                            }
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCategoryLongPress(category.category)
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 12.dp)
                    .testTag("expense_category_item_${category.category.lowercase().replace(" ", "_")}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = isSelectionMode,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(120))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) itemColor else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) {
                                        itemColor
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                }

                ReportCategoryIcon(category = category.category)

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = category.category,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isSelected) itemColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val progressFraction = if (total > 0.0) {
                        (category.totalAmount / total).toFloat().coerceIn(0.015f, 1f)
                    } else 0.015f
                    val animatedProgress = rememberAnimatedProgress(
                        targetValue = progressFraction,
                        durationMillis = 480,
                        delayMillis = index.coerceAtMost(6) * 35
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = animatedProgress)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(itemColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formatter.format(category.totalAmount),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) itemColor else MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "%.1f%%".format(Locale.ENGLISH, percentage),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) itemColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (index < categories.lastIndex && !isSelected) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = if (isSelectionMode) 82.dp else 56.dp, end = 6.dp),
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f)
                )
            }
        }
    }
}

