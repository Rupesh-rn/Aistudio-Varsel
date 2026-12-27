package com.varsel.expensetracker.ui.reports.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.design.CategoryPalette
import com.varsel.expensetracker.ui.motion.rememberAnimatedProgress
import com.varsel.expensetracker.ui.reports.ReportsIncomeCategory
import com.varsel.expensetracker.ui.theme.isDark
import java.text.NumberFormat
import java.util.Locale

@Composable
fun IncomeCategoryList(
    categories: List<ReportsIncomeCategory>,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) {
        Text(
            text = "No income for this period.",
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.isDark
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val total = categories.sumOf { it.totalAmount }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        categories.forEachIndexed { index, category ->
            val percentage = if (total > 0.0) {
                (category.totalAmount / total) * 100.0
            } else 0.0

            val isSelected = selectedCategory == category.category
            val itemColor = CategoryPalette.colorFor(category.category)

            val backgroundColor by animateColorAsState(
                targetValue = if (isSelected) itemColor.copy(alpha = if (isDark) 0.16f else 0.09f) else Color.Transparent,
                animationSpec = tween(160),
                label = "inc_item_bg"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(backgroundColor)
                    .clickable {
                        onCategorySelected(if (isSelected) null else category.category)
                    }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    modifier = Modifier.padding(start = 56.dp, end = 6.dp),
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f)
                )
            }
        }
    }
}

