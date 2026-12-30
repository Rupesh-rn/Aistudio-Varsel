package com.varsel.expensetracker.ui.recurring.util

import androidx.annotation.DrawableRes
import com.varsel.expensetracker.R
import com.varsel.expensetracker.ui.components.MerchantBrandLogoCatalog

data class SubscriptionPreset(
    val brandName: String,
    @DrawableRes val logoRes: Int,
    val defaultCategory: String = "Entertainment",
    val keywords: List<String>
)

object SubscriptionBrandCatalog {

    val supportedBrands: List<SubscriptionPreset> = listOf(
        SubscriptionPreset(
            brandName = "Netflix",
            logoRes = R.drawable.ic_logo_netflix,
            defaultCategory = "Entertainment",
            keywords = listOf("netflix", "nflx")
        ),
        SubscriptionPreset(
            brandName = "Disney+ Hotstar",
            logoRes = R.drawable.ic_logo_hotstar,
            defaultCategory = "Entertainment",
            keywords = listOf("hotstar", "disney", "disney+", "disney plus", "disney+ hotstar")
        ),
        SubscriptionPreset(
            brandName = "Prime Video",
            logoRes = R.drawable.ic_logo_prime_video,
            defaultCategory = "Entertainment",
            keywords = listOf("prime", "prime video", "amazon prime", "amazon video", "amzn prime")
        ),
        SubscriptionPreset(
            brandName = "Sony LIV",
            logoRes = R.drawable.ic_logo_sonyliv,
            defaultCategory = "Entertainment",
            keywords = listOf("sonyliv", "sony liv", "sony")
        ),
        SubscriptionPreset(
            brandName = "FanCode",
            logoRes = R.drawable.ic_logo_fancode,
            defaultCategory = "Entertainment",
            keywords = listOf("fancode", "fan code", "dream sports")
        ),
        SubscriptionPreset(
            brandName = "Spotify",
            logoRes = R.drawable.ic_logo_spotify,
            defaultCategory = "Entertainment",
            keywords = listOf("spotify")
        ),
        SubscriptionPreset(
            brandName = "YouTube",
            logoRes = R.drawable.ic_logo_youtube,
            defaultCategory = "Entertainment",
            keywords = listOf("youtube", "yt premium")
        ),
        SubscriptionPreset(
            brandName = "Apple Music",
            logoRes = R.drawable.ic_logo_apple_music,
            defaultCategory = "Entertainment",
            keywords = listOf("apple music")
        ),
        SubscriptionPreset(
            brandName = "Apple",
            logoRes = R.drawable.ic_logo_apple,
            defaultCategory = "Entertainment",
            keywords = listOf("apple", "apple one", "icloud")
        ),
        SubscriptionPreset(
            brandName = "Unity",
            logoRes = R.drawable.ic_logo_unity,
            defaultCategory = "Bills & Utilities",
            keywords = listOf("unity")
        ),
        SubscriptionPreset(
            brandName = "Google",
            logoRes = R.drawable.ic_logo_google,
            defaultCategory = "Bills & Utilities",
            keywords = listOf("google", "google one")
        ),
        SubscriptionPreset(
            brandName = "SoundCloud",
            logoRes = R.drawable.ic_logo_soundcloud,
            defaultCategory = "Entertainment",
            keywords = listOf("soundcloud", "sound cloud")
        ),
        SubscriptionPreset(
            brandName = "Plex",
            logoRes = R.drawable.ic_logo_plex,
            defaultCategory = "Entertainment",
            keywords = listOf("plex")
        ),
        SubscriptionPreset(
            brandName = "PlayStation",
            logoRes = R.drawable.ic_logo_playstation,
            defaultCategory = "Entertainment",
            keywords = listOf("playstation", "play station", "psn")
        ),
        SubscriptionPreset(
            brandName = "Paramount+",
            logoRes = R.drawable.ic_logo_paramount_plus,
            defaultCategory = "Entertainment",
            keywords = listOf("paramount+", "paramount plus", "paramountplus")
        ),
        SubscriptionPreset(
            brandName = "NordVPN",
            logoRes = R.drawable.ic_logo_nordvpn,
            defaultCategory = "Bills & Utilities",
            keywords = listOf("nordvpn", "nord vpn")
        ),
        SubscriptionPreset(
            brandName = "HBO Max",
            logoRes = R.drawable.ic_logo_hbo_max,
            defaultCategory = "Entertainment",
            keywords = listOf("hbo max", "hbomax", "hbo")
        ),
        SubscriptionPreset(
            brandName = "Gameloft",
            logoRes = R.drawable.ic_logo_gameloft,
            defaultCategory = "Entertainment",
            keywords = listOf("gameloft")
        ),
        SubscriptionPreset(
            brandName = "F1",
            logoRes = R.drawable.ic_logo_f1,
            defaultCategory = "Entertainment",
            keywords = listOf("f1", "formula 1", "formula1")
        ),
        SubscriptionPreset(
            brandName = "Crunchyroll",
            logoRes = R.drawable.ic_logo_crunchyroll,
            defaultCategory = "Entertainment",
            keywords = listOf("crunchyroll")
        ),
        SubscriptionPreset(
            brandName = "Coursera",
            logoRes = R.drawable.ic_logo_coursera,
            defaultCategory = "Education",
            keywords = listOf("coursera")
        ),
        SubscriptionPreset(
            brandName = "Claude",
            logoRes = R.drawable.ic_logo_claude,
            defaultCategory = "Bills & Utilities",
            keywords = listOf("claude", "anthropic")
        ),
        SubscriptionPreset(
            brandName = "Cloudflare",
            logoRes = R.drawable.ic_logo_cloudflare,
            defaultCategory = "Bills & Utilities",
            keywords = listOf("cloudflare", "cloud flare")
        ),
        SubscriptionPreset(
            brandName = "Audible",
            logoRes = R.drawable.ic_logo_audible,
            defaultCategory = "Entertainment",
            keywords = listOf("audible")
        ),
        SubscriptionPreset(
            brandName = "BookMyShow",
            logoRes = R.drawable.ic_logo_bookmyshow,
            defaultCategory = "Entertainment",
            keywords = listOf("bookmyshow", "book my show")
        )
    )

    @DrawableRes
    fun getBrandLogo(title: String): Int? =
        MerchantBrandLogoCatalog.getBrandLogo(title)

    fun findMatchingBrand(title: String): SubscriptionPreset? {
        val logoRes = MerchantBrandLogoCatalog.getBrandLogo(title) ?: return null
        return supportedBrands.firstOrNull { it.logoRes == logoRes }
    }
}
