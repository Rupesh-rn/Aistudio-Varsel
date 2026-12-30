package com.varsel.expensetracker.domain.engine

/**
 * Stable identifiers for recognized merchant and subscription brands.
 * Shared across payee extraction and UI logo registries so both stay in sync.
 */
enum class BrandId {
    PRIME_VIDEO,
    NETFLIX,
    HOTSTAR,
    PARAMOUNT_PLUS,
    HBO_MAX,
    CRUNCHYROLL,
    PLEX,
    SONY_LIV,
    FANCODE,
    F1,
    BOOKMYSHOW,
    SPOTIFY,
    SOUNDCLOUD,
    AUDIBLE,
    YOUTUBE,
    PLAYSTATION,
    GAMELOFT,
    COURSERA,
    SWIGGY_INSTAMART,
    SWIGGY,
    ZOMATO,
    ZEPTO,
    BLINKIT,
    BIGBASKET,
    DMART,
    STARBUCKS,
    MCDONALDS,
    AMAZON,
    FLIPKART,
    MYNTRA,
    UBER,
    OLA,
    RAPIDO,
    INDIAN_RAILWAYS,
    IRCTC,
    AIRTEL,
    JIO,
    APPLE_MUSIC,
    APPLE,
    CLAUDE,
    CLOUDFLARE,
    NORDVPN,
    UNITY,
    GOOGLE
}

data class KnownBrandDefinition(
    val id: BrandId,
    val canonicalName: String,
    val pattern: Regex
)

/**
 * Single pure-Kotlin source of truth for word-boundary brand matching.
 * Multi-word patterns allow optional whitespace (`\s*`) so spaceless UPI VPAs
 * (e.g. `primevideo@ybl`, `applemusic@hdfcbank`) resolve accurately.
 * Specific sub-brands MUST appear before their parent brands.
 */
object KnownBrandCatalog {

    val entries: List<KnownBrandDefinition> = listOf(
        // Subscription, streaming & entertainment (specific before generic)
        KnownBrandDefinition(BrandId.PRIME_VIDEO, "Prime Video", Regex("\\bprime\\s*video\\b|\\bamazon\\s*prime\\b|\\bamazon\\s*video\\b|\\bamzn\\s*prime\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.NETFLIX, "Netflix", Regex("\\bnetflix\\b|\\bnflx\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.HOTSTAR, "Disney+ Hotstar", Regex("\\bhotstar\\b|\\bdisney\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.PARAMOUNT_PLUS, "Paramount+", Regex("\\bparamount\\s*\\+|\\bparamount\\s*plus\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.HBO_MAX, "HBO Max", Regex("\\bhbo(?:\\s*max)?\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.CRUNCHYROLL, "Crunchyroll", Regex("\\bcrunchyroll\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.PLEX, "Plex", Regex("\\bplex\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.SONY_LIV, "Sony LIV", Regex("\\bsony\\s*liv\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.FANCODE, "FanCode", Regex("\\bfan\\s*code\\b|\\bdream\\s*sports\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.F1, "F1", Regex("\\bf1\\b|\\bformula\\s*1\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.BOOKMYSHOW, "BookMyShow", Regex("\\bbook\\s*my\\s*show\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.SPOTIFY, "Spotify", Regex("\\bspotify\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.SOUNDCLOUD, "SoundCloud", Regex("\\bsound\\s*cloud\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.AUDIBLE, "Audible", Regex("\\baudible\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.YOUTUBE, "YouTube", Regex("\\byoutube\\b", RegexOption.IGNORE_CASE)),

        // Gaming & learning
        KnownBrandDefinition(BrandId.PLAYSTATION, "PlayStation", Regex("\\bplay\\s*station\\b|\\bpsn\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.GAMELOFT, "Gameloft", Regex("\\bgameloft\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.COURSERA, "Coursera", Regex("\\bcoursera\\b", RegexOption.IGNORE_CASE)),

        // Food, grocery & quick commerce
        KnownBrandDefinition(BrandId.SWIGGY_INSTAMART, "Swiggy Instamart", Regex("\\bswiggy\\s*instamart\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.SWIGGY, "Swiggy", Regex("\\bswiggy\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.ZOMATO, "Zomato", Regex("\\bzomato\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.ZEPTO, "Zepto", Regex("\\bzepto\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.BLINKIT, "Blinkit", Regex("\\bblinkit\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.BIGBASKET, "BigBasket", Regex("\\bbig\\s*basket\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.DMART, "DMart", Regex("\\bd\\s*mart\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.STARBUCKS, "Starbucks", Regex("\\bstarbucks\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.MCDONALDS, "McDonald's", Regex("\\bmcdonald'?s?\\b", RegexOption.IGNORE_CASE)),

        // Shopping & ecommerce
        KnownBrandDefinition(BrandId.AMAZON, "Amazon", Regex("\\bamazon\\b|\\bamzn\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.FLIPKART, "Flipkart", Regex("\\bflipkart\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.MYNTRA, "Myntra", Regex("\\bmyntra\\b", RegexOption.IGNORE_CASE)),

        // Mobility & travel
        KnownBrandDefinition(BrandId.UBER, "Uber", Regex("\\buber\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.OLA, "Ola", Regex("\\bola\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.RAPIDO, "Rapido", Regex("\\brapido\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.INDIAN_RAILWAYS, "Indian Railways", Regex("\\bindian\\s*railways?\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.IRCTC, "IRCTC", Regex("\\birctc\\b", RegexOption.IGNORE_CASE)),

        // Telecom, cloud, AI & tech platforms
        KnownBrandDefinition(BrandId.AIRTEL, "Bharti Airtel Limited", Regex("\\bairtel\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.JIO, "Jio", Regex("\\bjio\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.APPLE_MUSIC, "Apple Music", Regex("\\bapple\\s*music\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.APPLE, "Apple", Regex("\\bapple\\b|\\bicloud\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.CLAUDE, "Claude", Regex("\\bclaude\\b|\\banthropic\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.CLOUDFLARE, "Cloudflare", Regex("\\bcloud\\s*flare\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.NORDVPN, "NordVPN", Regex("\\bnord\\s*vpn\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.UNITY, "Unity", Regex("\\bunity\\b", RegexOption.IGNORE_CASE)),
        KnownBrandDefinition(BrandId.GOOGLE, "Google", Regex("\\bgoogle\\b", RegexOption.IGNORE_CASE))
    )

    fun match(text: String?): KnownBrandDefinition? {
        val clean = text?.trim().orEmpty()
        if (clean.isBlank()) return null
        return entries.firstOrNull { it.pattern.containsMatchIn(clean) }
    }

    fun matchCanonicalName(text: String?): String? = match(text)?.canonicalName
}
