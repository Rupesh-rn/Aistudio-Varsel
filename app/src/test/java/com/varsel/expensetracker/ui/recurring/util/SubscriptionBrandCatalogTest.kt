package com.varsel.expensetracker.ui.recurring.util

import com.varsel.expensetracker.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionBrandCatalogTest {

    @Test
    fun matchesKnownSubscriptionBrands() {
        assertEquals(R.drawable.ic_logo_prime_video, SubscriptionBrandCatalog.getBrandLogo("Amazon Prime Video"))
        assertEquals(R.drawable.ic_logo_apple_music, SubscriptionBrandCatalog.getBrandLogo("Apple Music"))
        assertEquals(R.drawable.ic_logo_hbo_max, SubscriptionBrandCatalog.getBrandLogo("HBO Max"))
        assertEquals(R.drawable.ic_logo_f1, SubscriptionBrandCatalog.getBrandLogo("F1 TV"))
        assertEquals(R.drawable.ic_logo_plex, SubscriptionBrandCatalog.getBrandLogo("Plex Pass"))
        assertEquals("Claude", SubscriptionBrandCatalog.findMatchingBrand("Anthropic Claude Pro")?.brandName)
        assertEquals("Paramount+", SubscriptionBrandCatalog.findMatchingBrand("paramountplus")?.brandName)
    }

    @Test
    fun avoidsSubstringFalsePositives() {
        assertNull(SubscriptionBrandCatalog.getBrandLogo("Dashboard Tools"))
        assertNull(SubscriptionBrandCatalog.findMatchingBrand("Dashboard Tools"))
        assertNull(SubscriptionBrandCatalog.getBrandLogo("F100 Hardware"))
        assertNull(SubscriptionBrandCatalog.findMatchingBrand("F100 Hardware"))
        assertNull(SubscriptionBrandCatalog.getBrandLogo("Complexity Labs"))
        assertNull(SubscriptionBrandCatalog.findMatchingBrand("Complexity Labs"))
        assertNull(SubscriptionBrandCatalog.getBrandLogo("Pineapple Juice"))
        assertNull(SubscriptionBrandCatalog.findMatchingBrand("Pineapple Juice"))
        assertNull(SubscriptionBrandCatalog.getBrandLogo("Primer Paint"))
        assertNull(SubscriptionBrandCatalog.findMatchingBrand("Primer Paint"))
        assertNull(SubscriptionBrandCatalog.getBrandLogo(""))
    }
}
