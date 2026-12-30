package com.varsel.expensetracker.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.R
import com.varsel.expensetracker.domain.engine.BrandId
import com.varsel.expensetracker.domain.engine.KnownBrandCatalog

/**
 * Single offline UI registry mapping [KnownBrandCatalog] matches to built-in
 * Android Vector Drawable brand logos (`res/drawable/ic_logo_*.xml`).
 */
object MerchantBrandLogoCatalog {

    @DrawableRes
    fun logoForBrand(brandId: BrandId): Int = when (brandId) {
        BrandId.PRIME_VIDEO -> R.drawable.ic_logo_prime_video
        BrandId.NETFLIX -> R.drawable.ic_logo_netflix
        BrandId.HOTSTAR -> R.drawable.ic_logo_hotstar
        BrandId.PARAMOUNT_PLUS -> R.drawable.ic_logo_paramount_plus
        BrandId.HBO_MAX -> R.drawable.ic_logo_hbo_max
        BrandId.CRUNCHYROLL -> R.drawable.ic_logo_crunchyroll
        BrandId.PLEX -> R.drawable.ic_logo_plex
        BrandId.SONY_LIV -> R.drawable.ic_logo_sonyliv
        BrandId.FANCODE -> R.drawable.ic_logo_fancode
        BrandId.F1 -> R.drawable.ic_logo_f1
        BrandId.BOOKMYSHOW -> R.drawable.ic_logo_bookmyshow
        BrandId.SPOTIFY -> R.drawable.ic_logo_spotify
        BrandId.SOUNDCLOUD -> R.drawable.ic_logo_soundcloud
        BrandId.AUDIBLE -> R.drawable.ic_logo_audible
        BrandId.YOUTUBE -> R.drawable.ic_logo_youtube
        BrandId.PLAYSTATION -> R.drawable.ic_logo_playstation
        BrandId.GAMELOFT -> R.drawable.ic_logo_gameloft
        BrandId.COURSERA -> R.drawable.ic_logo_coursera
        BrandId.SWIGGY_INSTAMART, BrandId.SWIGGY -> R.drawable.ic_logo_swiggy
        BrandId.ZOMATO -> R.drawable.ic_logo_zomato
        BrandId.ZEPTO -> R.drawable.ic_logo_zepto
        BrandId.BLINKIT -> R.drawable.ic_logo_blinkit
        BrandId.BIGBASKET -> R.drawable.ic_logo_bigbasket
        BrandId.DMART -> R.drawable.ic_logo_dmart
        BrandId.STARBUCKS -> R.drawable.ic_logo_starbucks
        BrandId.MCDONALDS -> R.drawable.ic_logo_mcdonalds
        BrandId.AMAZON -> R.drawable.ic_logo_amazon
        BrandId.FLIPKART -> R.drawable.ic_logo_flipkart
        BrandId.MYNTRA -> R.drawable.ic_logo_myntra
        BrandId.UBER -> R.drawable.ic_logo_uber
        BrandId.OLA -> R.drawable.ic_logo_ola
        BrandId.RAPIDO -> R.drawable.ic_logo_rapido
        BrandId.INDIAN_RAILWAYS, BrandId.IRCTC -> R.drawable.ic_logo_irctc
        BrandId.AIRTEL -> R.drawable.ic_logo_airtel
        BrandId.JIO -> R.drawable.ic_logo_jio
        BrandId.APPLE_MUSIC -> R.drawable.ic_logo_apple_music
        BrandId.APPLE -> R.drawable.ic_logo_apple
        BrandId.CLAUDE -> R.drawable.ic_logo_claude
        BrandId.CLOUDFLARE -> R.drawable.ic_logo_cloudflare
        BrandId.NORDVPN -> R.drawable.ic_logo_nordvpn
        BrandId.UNITY -> R.drawable.ic_logo_unity
        BrandId.GOOGLE -> R.drawable.ic_logo_google
    }

    @DrawableRes
    fun getBrandLogo(name: String?): Int? =
        KnownBrandCatalog.match(name)?.let { logoForBrand(it.id) }
}

@Composable
fun MerchantBrandLogoTile(
    @DrawableRes logoRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = logoRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
