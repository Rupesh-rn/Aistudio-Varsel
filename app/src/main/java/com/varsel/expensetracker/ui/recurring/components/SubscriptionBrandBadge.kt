package com.varsel.expensetracker.ui.recurring.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varsel.expensetracker.ui.components.CategoryIconGlyph
import com.varsel.expensetracker.ui.components.MerchantBrandLogoTile
import com.varsel.expensetracker.ui.recurring.util.SubscriptionBrandCatalog

@Composable
fun SubscriptionBrandBadge(
    title: String,
    category: String,
    categoryColorHex: String?,
    modifier: Modifier = Modifier,
    categoryIconKey: String? = null,
    size: Dp = 44.dp,
    shapeRadius: Dp = 12.dp
) {
    val brandLogoRes = SubscriptionBrandCatalog.getBrandLogo(title)

    if (brandLogoRes != null) {
        MerchantBrandLogoTile(
            logoRes = brandLogoRes,
            contentDescription = "$title logo",
            modifier = modifier,
            size = size,
            cornerRadius = shapeRadius
        )
    } else {
        // Fallback: Category Icon
        val defaultColor = MaterialTheme.colorScheme.primary
        val parsedColor = if (!categoryColorHex.isNullOrBlank()) {
            val colorInt = runCatching { android.graphics.Color.parseColor(categoryColorHex) }.getOrNull()
            if (colorInt != null) Color(colorInt) else defaultColor
        } else {
            defaultColor
        }

        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(parsedColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            CategoryIconGlyph(
                categoryOrIconKey = categoryIconKey?.takeIf { it.isNotBlank() } ?: category,
                contentDescription = category,
                tint = parsedColor,
                iconSize = size * 0.55f,
                emojiFontSize = (size.value * 0.52f).sp
            )
        }
    }
}
