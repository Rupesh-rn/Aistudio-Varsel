package com.varsel.expensetracker.category

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalPhone
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIconCatalog {

    const val FOOD = "ic_restaurant"
    const val TRAVEL = "ic_car"
    const val SHOPPING = "ic_bag"
    const val GROCERIES = "ic_cart"
    const val FUEL = "ic_gas"
    const val MOBILE = "ic_phone"
    const val UTILITIES = "ic_lightning"
    const val HEALTHCARE = "ic_hospital"
    const val ENTERTAINMENT = "ic_movies"
    const val SALARY = "ic_salary"
    const val TRANSFER = "ic_swap"
    const val INVESTMENT = "ic_trending_up"
    const val EDUCATION = "ic_school"
    const val BILLS = "ic_receipt"
    const val HOME = "ic_home"
    const val SUBSCRIPTIONS = "ic_subscriptions"
    const val FITNESS = "ic_fitness"
    const val COFFEE = "ic_coffee"
    const val GIFT = "ic_gift"
    const val INCOME = "ic_paid"
    const val CATEGORY = "ic_help"
    const val WORK = "ic_work"

    val availableIcons: List<IconOption> = listOf(
        // Money & Finance
        IconOption("ic_salary", "Salary", Icons.Filled.Payments),
        IconOption("ic_trending_up", "Investment", Icons.Filled.TrendingUp),
        IconOption("ic_paid", "Cash / Income", Icons.Filled.Paid),
        IconOption("ic_savings", "Savings & Goals", Icons.Filled.Savings),
        IconOption("ic_wallet", "Wallet", Icons.Filled.AccountBalanceWallet),
        IconOption("ic_credit_card", "Credit Card", Icons.Filled.CreditCard),
        IconOption("ic_atm", "Bank / ATM", Icons.Filled.LocalAtm),
        IconOption("ic_bank", "Finance", Icons.Filled.AccountBalance),
        IconOption("ic_loan", "Loan / Interest", Icons.Filled.Percent),
        IconOption("ic_insurance", "Insurance", Icons.Filled.Security),
        IconOption("ic_tax", "Taxes & Fees", Icons.Filled.Gavel),
        IconOption("ic_charity", "Charity", Icons.Filled.VolunteerActivism),
        IconOption("ic_gift", "Gift", Icons.Filled.CardGiftcard),
        IconOption("ic_swap", "Transfer / Refund", Icons.Filled.SwapHoriz),
        IconOption("ic_work", "Work / Freelance", Icons.Filled.Work),
        // Home & Utilities
        IconOption("ic_home", "Home / Rent", Icons.Filled.Home),
        IconOption("ic_lightning", "Electricity / Utilities", Icons.Filled.Bolt),
        IconOption("ic_water", "Water", Icons.Filled.WaterDrop),
        IconOption("ic_wifi", "Internet / Wi-Fi", Icons.Filled.Wifi),
        IconOption("ic_cylinder", "Cooking Gas", Icons.Filled.LocalFireDepartment),
        IconOption("ic_phone", "Mobile / Net", Icons.Filled.LocalPhone),
        IconOption("ic_receipt", "Bills & Invoices", Icons.Filled.ReceiptLong),
        IconOption("ic_furniture", "Furniture & Decor", Icons.Filled.Chair),
        IconOption("ic_maintenance", "Repairs & Tools", Icons.Filled.Build),
        IconOption("ic_cleaning", "Cleaning", Icons.Filled.CleaningServices),
        IconOption("ic_laundry", "Laundry", Icons.Filled.LocalLaundryService),
        // Food & Dining
        IconOption("ic_restaurant", "Food & Dining", Icons.Filled.Restaurant),
        IconOption("ic_fastfood", "Fast Food", Icons.Filled.Fastfood),
        IconOption("ic_pizza", "Pizza & Takeout", Icons.Filled.LocalPizza),
        IconOption("ic_cart", "Groceries", Icons.Filled.LocalGroceryStore),
        IconOption("ic_coffee", "Coffee & Cafe", Icons.Filled.LocalCafe),
        IconOption("ic_bakery", "Bakery & Desserts", Icons.Filled.Cake),
        IconOption("ic_drinks", "Drinks & Nightlife", Icons.Filled.LocalBar),
        // Travel & Transit
        IconOption("ic_car", "Travel & Transit", Icons.Filled.FlightTakeoff),
        IconOption("ic_drive", "Car / Driving", Icons.Filled.DirectionsCar),
        IconOption("ic_gas", "Fuel", Icons.Filled.LocalGasStation),
        IconOption("ic_flight", "Flights", Icons.Filled.Flight),
        IconOption("ic_train", "Train / Metro", Icons.Filled.Train),
        IconOption("ic_bus", "Bus / Commute", Icons.Filled.DirectionsBus),
        IconOption("ic_taxi", "Cab / Taxi", Icons.Filled.LocalTaxi),
        IconOption("ic_parking", "Parking / Tolls", Icons.Filled.LocalParking),
        IconOption("ic_hotel", "Hotel & Stay", Icons.Filled.Hotel),
        IconOption("ic_vacation", "Vacation", Icons.Filled.Luggage),
        // Shopping & Lifestyle
        IconOption("ic_bag", "Shopping", Icons.Filled.ShoppingBag),
        IconOption("ic_clothing", "Clothing & Apparel", Icons.Filled.Checkroom),
        IconOption("ic_beauty", "Beauty & Salon", Icons.Filled.Face),
        IconOption("ic_shipping", "Delivery & Courier", Icons.Filled.LocalShipping),
        IconOption("ic_pets", "Pets", Icons.Filled.Pets),
        IconOption("ic_kids", "Kids & Family", Icons.Filled.ChildCare),
        IconOption("ic_celebration", "Events & Parties", Icons.Filled.Celebration),
        // Health & Wellness
        IconOption("ic_hospital", "Healthcare", Icons.Filled.LocalHospital),
        IconOption("ic_pharmacy", "Pharmacy & Meds", Icons.Filled.Medication),
        IconOption("ic_fitness", "Fitness", Icons.Filled.FitnessCenter),
        IconOption("ic_wellness", "Wellness & Spa", Icons.Filled.Spa),
        IconOption("ic_sports", "Sports", Icons.Filled.SportsSoccer),
        // Tech, Education & Entertainment
        IconOption("ic_movies", "Entertainment", Icons.Filled.LocalMovies),
        IconOption("ic_subscriptions", "Subscriptions", Icons.Filled.Subscriptions),
        IconOption("ic_gaming", "Gaming", Icons.Filled.SportsEsports),
        IconOption("ic_music", "Music & Concerts", Icons.Filled.MusicNote),
        IconOption("ic_camera", "Photography", Icons.Filled.PhotoCamera),
        IconOption("ic_electronics", "Electronics", Icons.Filled.Devices),
        IconOption("ic_software", "Laptop & Software", Icons.Filled.Laptop),
        IconOption("ic_school", "Education", Icons.Filled.School),
        IconOption("ic_books", "Books & Reading", Icons.Filled.MenuBook),
        // Fallback
        IconOption("ic_help", "Other", Icons.Filled.Label)
    )

    val availableColorHexes: List<String> = listOf(
        "#4CAF50", // Green
        "#2E7D32", // Dark Green
        "#00897B", // Teal
        "#00BCD4", // Cyan
        "#1565C0", // Blue
        "#2196F3", // Light Blue
        "#5E35B1", // Deep Purple
        "#9C27B0", // Purple
        "#E91E63", // Pink
        "#D32F2F", // Red
        "#FF9800", // Orange
        "#F57F17", // Amber
        "#795548", // Brown
        "#607D8B", // Blue Grey
        "#757575"  // Grey
    )

    private val categoryMap = java.util.concurrent.ConcurrentHashMap<String, com.varsel.expensetracker.data.local.entity.CategoryEntity>()

    private val defaultCategories = listOf(
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Salary", iconName = "ic_salary", colorHex = "#4CAF50", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Investments", iconName = "ic_trending_up", colorHex = "#1565C0", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Freelance & Side Hustle", iconName = "ic_work", colorHex = "#00897B", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Refunds & Cashback", iconName = "ic_swap", colorHex = "#00BCD4", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Rental & Property", iconName = "ic_home", colorHex = "#795548", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Gifts & Grants", iconName = "ic_gift", colorHex = "#E91E63", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Other Income", iconName = "ic_paid", colorHex = "#8BC34A", type = "INCOME"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Dining & Food", iconName = "ic_restaurant", colorHex = "#FF9800", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Groceries", iconName = "ic_cart", colorHex = "#4CAF50", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Fuel & Transport", iconName = "ic_car", colorHex = "#9C27B0", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Utilities", iconName = "ic_lightning", colorHex = "#2196F3", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Healthcare", iconName = "ic_hospital", colorHex = "#F44336", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Shopping", iconName = "ic_bag", colorHex = "#E91E63", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Entertainment", iconName = "ic_movies", colorHex = "#673AB7", type = "EXPENSE"),
        com.varsel.expensetracker.data.local.entity.CategoryEntity(name = "Uncategorized", iconName = "ic_help", colorHex = "#9E9E9E", type = "BOTH")
    )

    init {
        updateCategories(emptyList())
    }

    fun updateCategories(categories: List<com.varsel.expensetracker.data.local.entity.CategoryEntity>) {
        val newMap = java.util.concurrent.ConcurrentHashMap<String, com.varsel.expensetracker.data.local.entity.CategoryEntity>()
        defaultCategories.forEach { newMap[it.name.trim().lowercase()] = it }
        categories.forEach { newMap[it.name.trim().lowercase()] = it }
        categoryMap.clear()
        categoryMap.putAll(newMap)
    }

    fun getCategory(name: String): com.varsel.expensetracker.data.local.entity.CategoryEntity? {
        val trimmed = name.trim().lowercase()
        return categoryMap[trimmed] ?: categoryMap.entries.firstOrNull { 
            it.key.contains(trimmed) || trimmed.contains(it.key) 
        }?.value
    }

    fun iconKeyForCategory(categoryName: String, isIncome: Boolean = false): String {
        val key = categoryName.trim().lowercase()
        categoryMap[key]?.let { return it.iconName }

        return when {
            key.contains("salary") || key.contains("payroll") -> SALARY
            key.contains("invest") || key.contains("stock") || key.contains("dividend") -> INVESTMENT
            key.contains("saving") || key.contains("goal") || key.contains("deposit") -> "ic_savings"
            key.contains("wallet") -> "ic_wallet"
            key.contains("credit card") -> "ic_credit_card"
            key.contains("loan") || key.contains("emi") || key.contains("interest") -> "ic_loan"
            key.contains("insur") -> "ic_insurance"
            key.contains("tax") || key.contains("fine") -> "ic_tax"
            key.contains("charit") || key.contains("donat") -> "ic_charity"
            key.contains("freelance") || key.contains("work") || key.contains("consult") -> WORK
            key.contains("rent") || key.contains("property") -> HOME
            key.contains("gift") || key.contains("reward") || key.contains("bonus") -> GIFT
            key.contains("refund") || key.contains("cashback") || key.contains("transfer") || key.contains("swap") -> TRANSFER
            key.contains("other income") || key == "income" -> INCOME
            key.contains("pizza") -> "ic_pizza"
            key.contains("bakery") || key.contains("cake") || key.contains("dessert") -> "ic_bakery"
            key.contains("bar") || key.contains("drink") || key.contains("pub") || key.contains("alcohol") -> "ic_drinks"
            key.contains("dining") || key.contains("food") || key.contains("restaurant") || key.contains("eat") -> FOOD
            key.contains("fastfood") || key.contains("burger") -> "ic_fastfood"
            key.contains("cafe") || key.contains("coffee") || key.contains("tea") -> COFFEE
            key.contains("flight") || key.contains("air") -> "ic_flight"
            key.contains("train") || key.contains("metro") || key.contains("rail") -> "ic_train"
            key.contains("bus") -> "ic_bus"
            key.contains("taxi") || key.contains("cab") || key.contains("uber") || key.contains("ola") -> "ic_taxi"
            key.contains("park") || key.contains("toll") -> "ic_parking"
            key.contains("hotel") || key.contains("stay") -> "ic_hotel"
            key.contains("vacat") || key.contains("trip") || key.contains("holiday") -> "ic_vacation"
            key.contains("drive") -> "ic_drive"
            key.contains("fuel") || key.contains("petrol") || key.contains("diesel") -> FUEL
            key.contains("transport") || key.contains("travel") || key.contains("transit") -> TRAVEL
            key.contains("grocer") || key.contains("cart") || key.contains("supermarket") || key.contains("mart") -> GROCERIES
            key.contains("cloth") || key.contains("apparel") || key.contains("fashion") -> "ic_clothing"
            key.contains("beauty") || key.contains("salon") || key.contains("hair") || key.contains("cosmetic") -> "ic_beauty"
            key.contains("pet") || key.contains("vet") -> "ic_pets"
            key.contains("kid") || key.contains("baby") || key.contains("child") -> "ic_kids"
            key.contains("party") || key.contains("event") || key.contains("wedding") -> "ic_celebration"
            key.contains("deliver") || key.contains("courier") || key.contains("shipping") -> "ic_shipping"
            key.contains("shop") || key.contains("mall") || key.contains("store") -> SHOPPING
            key.contains("wifi") || key.contains("internet") || key.contains("broadband") -> "ic_wifi"
            key.contains("water") -> "ic_water"
            key.contains("cylinder") || key.contains("lpg") -> "ic_cylinder"
            key.contains("furniture") || key.contains("decor") -> "ic_furniture"
            key.contains("repair") || key.contains("maint") || key.contains("tool") -> "ic_maintenance"
            key.contains("clean") || key.contains("maid") -> "ic_cleaning"
            key.contains("laundry") -> "ic_laundry"
            key.contains("mobile") || key.contains("phone") || key.contains("recharge") -> MOBILE
            key.contains("utility") || key.contains("electric") || key.contains("power") -> UTILITIES
            key.contains("bill") || key.contains("receipt") || key.contains("invoice") -> BILLS
            key.contains("pharm") || key.contains("tablet") || key.contains("med") -> "ic_pharmacy"
            key.contains("spa") || key.contains("wellness") -> "ic_wellness"
            key.contains("sport") -> "ic_sports"
            key.contains("health") || key.contains("hospital") || key.contains("doctor") || key.contains("clinic") -> HEALTHCARE
            key.contains("game") || key.contains("gaming") -> "ic_gaming"
            key.contains("music") || key.contains("concert") -> "ic_music"
            key.contains("camera") || key.contains("photo") -> "ic_camera"
            key.contains("electronic") || key.contains("gadget") -> "ic_electronics"
            key.contains("laptop") || key.contains("software") || key.contains("app") -> "ic_software"
            key.contains("book") || key.contains("library") -> "ic_books"
            key.contains("entertain") || key.contains("movie") || key.contains("cinema") -> ENTERTAINMENT
            key.contains("educat") || key.contains("school") || key.contains("college") || key.contains("course") -> EDUCATION
            key.contains("subscript") || key.contains("ott") || key.contains("stream") -> SUBSCRIPTIONS
            key.contains("fit") || key.contains("gym") || key.contains("workout") -> FITNESS
            key.contains("bank") || key.contains("atm") -> "ic_atm"
            isIncome -> INCOME
            else -> CATEGORY
        }
    }

    fun iconFor(
        categoryOrIconKey: String
    ): ImageVector {
        val key = categoryOrIconKey.trim().lowercase()

        // 1. Check if directly matches an IconOption key (e.g. "ic_car", "ic_lightning", "ic_paid", etc.)
        availableIcons.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let {
            return it.icon
        }

        // 2. Check dynamic cache synced from Category Management
        getCategory(categoryOrIconKey)?.let { entity ->
            val iconEntity = availableIcons.firstOrNull { it.key.equals(entity.iconName, ignoreCase = true) }
            if (iconEntity != null) return iconEntity.icon
        }

        // 3. Fallback matching to Category Management default categories
        return when {
            key.contains("salary") || key.contains("payroll") ->
                Icons.Filled.Payments

            key.contains("invest") || key.contains("dividend") || key.contains("stock") ->
                Icons.Filled.TrendingUp

            key.contains("saving") || key.contains("goal") || key.contains("deposit") ->
                Icons.Filled.Savings

            key.contains("wallet") ->
                Icons.Filled.AccountBalanceWallet

            key.contains("credit card") ->
                Icons.Filled.CreditCard

            key.contains("loan") || key.contains("emi") || key.contains("interest") ->
                Icons.Filled.Percent

            key.contains("insur") ->
                Icons.Filled.Security

            key.contains("tax") || key.contains("fine") ->
                Icons.Filled.Gavel

            key.contains("charit") || key.contains("donat") ->
                Icons.Filled.VolunteerActivism

            key.contains("freelance") || key.contains("side hustle") || key.contains("consult") || key.contains("work") ->
                Icons.Filled.Work

            key.contains("rent") || key.contains("property") || key.contains("lease") ->
                Icons.Filled.Home

            key.contains("gift") || key.contains("grant") || key.contains("reward") || key.contains("bonus") ->
                Icons.Filled.CardGiftcard

            key.contains("refund") || key.contains("cashback") || key.contains("transfer") || key.contains("swap") || key.contains("reversal") ->
                Icons.Filled.SwapHoriz

            key.contains("other income") || key == "income" || key.contains("cash") ->
                Icons.Filled.Paid

            key.contains("pizza") ->
                Icons.Filled.LocalPizza

            key.contains("bakery") || key.contains("cake") || key.contains("dessert") ->
                Icons.Filled.Cake

            key.contains("bar") || key.contains("drink") || key.contains("pub") || key.contains("alcohol") ->
                Icons.Filled.LocalBar

            key.contains("dining") || key.contains("food") || key.contains("restaurant") ->
                Icons.Filled.Restaurant

            key.contains("cafe") || key.contains("coffee") || key.contains("tea") ->
                Icons.Filled.LocalCafe

            key.contains("fastfood") || key.contains("burger") ->
                Icons.Filled.Fastfood

            key.contains("grocer") || key.contains("cart") || key.contains("supermarket") ->
                Icons.Filled.LocalGroceryStore

            key.contains("flight") || key.contains("air") ->
                Icons.Filled.Flight

            key.contains("train") || key.contains("metro") || key.contains("rail") ->
                Icons.Filled.Train

            key.contains("bus") ->
                Icons.Filled.DirectionsBus

            key.contains("taxi") || key.contains("cab") || key.contains("uber") || key.contains("ola") ->
                Icons.Filled.LocalTaxi

            key.contains("park") || key.contains("toll") ->
                Icons.Filled.LocalParking

            key.contains("hotel") || key.contains("stay") ->
                Icons.Filled.Hotel

            key.contains("vacat") || key.contains("trip") || key.contains("holiday") ->
                Icons.Filled.Luggage

            key.contains("fuel") || key.contains("petrol") || key.contains("diesel") ->
                Icons.Filled.LocalGasStation

            key.contains("drive") ->
                Icons.Filled.DirectionsCar

            key.contains("transport") || key.contains("travel") || key.contains("transit") ->
                Icons.Filled.FlightTakeoff

            key.contains("wifi") || key.contains("internet") || key.contains("broadband") ->
                Icons.Filled.Wifi

            key.contains("water") ->
                Icons.Filled.WaterDrop

            key.contains("cylinder") || key.contains("lpg") ->
                Icons.Filled.LocalFireDepartment

            key.contains("furniture") || key.contains("decor") ->
                Icons.Filled.Chair

            key.contains("repair") || key.contains("maint") || key.contains("tool") ->
                Icons.Filled.Build

            key.contains("clean") || key.contains("maid") ->
                Icons.Filled.CleaningServices

            key.contains("laundry") ->
                Icons.Filled.LocalLaundryService

            key.contains("utility") || key.contains("electric") || key.contains("power") ->
                Icons.Filled.Bolt

            key.contains("cloth") || key.contains("apparel") || key.contains("fashion") ->
                Icons.Filled.Checkroom

            key.contains("beauty") || key.contains("salon") || key.contains("hair") || key.contains("cosmetic") ->
                Icons.Filled.Face

            key.contains("pet") || key.contains("vet") ->
                Icons.Filled.Pets

            key.contains("kid") || key.contains("baby") || key.contains("child") ->
                Icons.Filled.ChildCare

            key.contains("party") || key.contains("event") || key.contains("wedding") ->
                Icons.Filled.Celebration

            key.contains("deliver") || key.contains("courier") || key.contains("shipping") ->
                Icons.Filled.LocalShipping

            key.contains("shopping") || key.contains("shop") || key.contains("bag") || key.contains("mall") || key.contains("store") ->
                Icons.Filled.ShoppingBag

            key.contains("bill") || key.contains("receipt") || key.contains("invoice") ->
                Icons.Filled.ReceiptLong

            key.contains("pharm") || key.contains("tablet") || key.contains("med") ->
                Icons.Filled.Medication

            key.contains("spa") || key.contains("wellness") ->
                Icons.Filled.Spa

            key.contains("sport") ->
                Icons.Filled.SportsSoccer

            key.contains("health") || key.contains("hospital") || key.contains("doctor") || key.contains("clinic") ->
                Icons.Filled.LocalHospital

            key.contains("game") || key.contains("gaming") ->
                Icons.Filled.SportsEsports

            key.contains("music") || key.contains("concert") ->
                Icons.Filled.MusicNote

            key.contains("camera") || key.contains("photo") ->
                Icons.Filled.PhotoCamera

            key.contains("electronic") || key.contains("gadget") ->
                Icons.Filled.Devices

            key.contains("laptop") || key.contains("software") || key.contains("app") ->
                Icons.Filled.Laptop

            key.contains("book") || key.contains("library") ->
                Icons.Filled.MenuBook

            key.contains("entertain") || key.contains("movie") || key.contains("cinema") || key.contains("theatre") ->
                Icons.Filled.LocalMovies

            key.contains("educat") || key.contains("school") || key.contains("college") || key.contains("course") ->
                Icons.Filled.School

            key.contains("mobile") || key.contains("phone") || key.contains("recharge") ->
                Icons.Filled.LocalPhone

            key.contains("subscript") || key.contains("ott") || key.contains("stream") ->
                Icons.Filled.Subscriptions

            key.contains("fit") || key.contains("gym") || key.contains("workout") ->
                Icons.Filled.FitnessCenter

            key.contains("bank") || key.contains("atm") ->
                Icons.Filled.LocalAtm

            else ->
                Icons.Filled.Label
        }
    }
}

