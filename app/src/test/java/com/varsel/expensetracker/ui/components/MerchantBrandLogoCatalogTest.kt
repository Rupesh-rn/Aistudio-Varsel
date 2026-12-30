package com.varsel.expensetracker.ui.components

import com.varsel.expensetracker.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantBrandLogoCatalogTest {

    @Test
    fun matchesKnownMerchantsAndSubscriptions() {
        assertEquals(R.drawable.ic_logo_swiggy, MerchantBrandLogoCatalog.getBrandLogo("Swiggy Instamart"))
        assertEquals(R.drawable.ic_logo_zomato, MerchantBrandLogoCatalog.getBrandLogo("Zomato"))
        assertEquals(R.drawable.ic_logo_zepto, MerchantBrandLogoCatalog.getBrandLogo("Zepto"))
        assertEquals(R.drawable.ic_logo_blinkit, MerchantBrandLogoCatalog.getBrandLogo("Blinkit"))
        assertEquals(R.drawable.ic_logo_bigbasket, MerchantBrandLogoCatalog.getBrandLogo("BigBasket"))
        assertEquals(R.drawable.ic_logo_dmart, MerchantBrandLogoCatalog.getBrandLogo("DMart"))
        assertEquals(R.drawable.ic_logo_amazon, MerchantBrandLogoCatalog.getBrandLogo("Amazon"))
        assertEquals(R.drawable.ic_logo_prime_video, MerchantBrandLogoCatalog.getBrandLogo("Amazon Prime Video"))
        assertEquals(R.drawable.ic_logo_flipkart, MerchantBrandLogoCatalog.getBrandLogo("Flipkart"))
        assertEquals(R.drawable.ic_logo_myntra, MerchantBrandLogoCatalog.getBrandLogo("Myntra"))
        assertEquals(R.drawable.ic_logo_uber, MerchantBrandLogoCatalog.getBrandLogo("Uber"))
        assertEquals(R.drawable.ic_logo_ola, MerchantBrandLogoCatalog.getBrandLogo("Ola"))
        assertEquals(R.drawable.ic_logo_rapido, MerchantBrandLogoCatalog.getBrandLogo("Rapido"))
        assertEquals(R.drawable.ic_logo_starbucks, MerchantBrandLogoCatalog.getBrandLogo("Starbucks"))
        assertEquals(R.drawable.ic_logo_mcdonalds, MerchantBrandLogoCatalog.getBrandLogo("McDonald's"))
        assertEquals(R.drawable.ic_logo_irctc, MerchantBrandLogoCatalog.getBrandLogo("Indian Railways"))
        assertEquals(R.drawable.ic_logo_airtel, MerchantBrandLogoCatalog.getBrandLogo("Bharti Airtel Limited"))
        assertEquals(R.drawable.ic_logo_jio, MerchantBrandLogoCatalog.getBrandLogo("Jio"))
        assertEquals(R.drawable.ic_logo_youtube, MerchantBrandLogoCatalog.getBrandLogo("YouTube"))
        assertEquals(R.drawable.ic_logo_apple_music, MerchantBrandLogoCatalog.getBrandLogo("Apple Music"))
        assertEquals(R.drawable.ic_logo_apple, MerchantBrandLogoCatalog.getBrandLogo("Apple"))
        assertEquals(R.drawable.ic_logo_unity, MerchantBrandLogoCatalog.getBrandLogo("Unity"))
        assertEquals(R.drawable.ic_logo_google, MerchantBrandLogoCatalog.getBrandLogo("Google"))
        assertEquals(R.drawable.ic_logo_netflix, MerchantBrandLogoCatalog.getBrandLogo("Netflix"))
        assertEquals(R.drawable.ic_logo_spotify, MerchantBrandLogoCatalog.getBrandLogo("Spotify"))
        assertEquals(R.drawable.ic_logo_soundcloud, MerchantBrandLogoCatalog.getBrandLogo("SoundCloud Go+"))
        assertEquals(R.drawable.ic_logo_plex, MerchantBrandLogoCatalog.getBrandLogo("Plex Pass"))
        assertEquals(R.drawable.ic_logo_playstation, MerchantBrandLogoCatalog.getBrandLogo("PlayStation Store"))
        assertEquals(R.drawable.ic_logo_paramount_plus, MerchantBrandLogoCatalog.getBrandLogo("Paramount+"))
        assertEquals(R.drawable.ic_logo_paramount_plus, MerchantBrandLogoCatalog.getBrandLogo("Paramount Plus"))
        assertEquals(R.drawable.ic_logo_nordvpn, MerchantBrandLogoCatalog.getBrandLogo("NordVPN"))
        assertEquals(R.drawable.ic_logo_hbo_max, MerchantBrandLogoCatalog.getBrandLogo("HBO Max"))
        assertEquals(R.drawable.ic_logo_gameloft, MerchantBrandLogoCatalog.getBrandLogo("Gameloft"))
        assertEquals(R.drawable.ic_logo_f1, MerchantBrandLogoCatalog.getBrandLogo("F1 TV"))
        assertEquals(R.drawable.ic_logo_f1, MerchantBrandLogoCatalog.getBrandLogo("Formula 1"))
        assertEquals(R.drawable.ic_logo_crunchyroll, MerchantBrandLogoCatalog.getBrandLogo("Crunchyroll"))
        assertEquals(R.drawable.ic_logo_coursera, MerchantBrandLogoCatalog.getBrandLogo("Coursera Plus"))
        assertEquals(R.drawable.ic_logo_claude, MerchantBrandLogoCatalog.getBrandLogo("Claude Pro"))
        assertEquals(R.drawable.ic_logo_claude, MerchantBrandLogoCatalog.getBrandLogo("Anthropic"))
        assertEquals(R.drawable.ic_logo_cloudflare, MerchantBrandLogoCatalog.getBrandLogo("Cloudflare"))
        assertEquals(R.drawable.ic_logo_audible, MerchantBrandLogoCatalog.getBrandLogo("Audible"))
        assertEquals(R.drawable.ic_logo_bookmyshow, MerchantBrandLogoCatalog.getBrandLogo("BookMyShow"))
        assertEquals(R.drawable.ic_logo_prime_video, MerchantBrandLogoCatalog.getBrandLogo("primevideo@ybl"))
        assertEquals(R.drawable.ic_logo_prime_video, MerchantBrandLogoCatalog.getBrandLogo("amazonprime@hdfcbank"))
        assertEquals(R.drawable.ic_logo_apple_music, MerchantBrandLogoCatalog.getBrandLogo("applemusic@axisbank"))
        assertEquals(R.drawable.ic_logo_paramount_plus, MerchantBrandLogoCatalog.getBrandLogo("paramountplus@okaxis"))
    }

    @Test
    fun avoidsFalsePositivesOnSubstrings() {
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Chocolate Shop"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Express Delivery"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Sri Murugan Stores"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("F100 Hardware"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Complexity Labs"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Maximum Fitness"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo("Paramount Pictures"))
        assertNull(MerchantBrandLogoCatalog.getBrandLogo(""))
    }
}
