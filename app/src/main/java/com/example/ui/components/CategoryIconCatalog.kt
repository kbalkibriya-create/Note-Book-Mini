package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconOption(
    val key: String,
    val labelEn: String,
    val labelBn: String,
    val icon: ImageVector
)

/**
 * Curated set of 36+ modern Material Symbols for Expense & Income categories.
 * Used by CategoryManagerScreen, TransactionEditorScreen, and TransactionRowCard.
 */
object CategoryIconCatalog {
    val all: List<CategoryIconOption> = listOf(
        CategoryIconOption("home", "Home / Rent", "বাসা ভাড়া", Icons.Filled.Home),
        CategoryIconOption("shopping_cart", "Grocery", "মুদি বাজার", Icons.Filled.ShoppingCart),
        CategoryIconOption("rice", "Rice / Grain", "চাল / শস্য", Icons.Filled.Grain),
        CategoryIconOption("eco", "Vegetables", "শাক-সবজি", Icons.Filled.Eco),
        CategoryIconOption("water", "Fish / Seafood", "মাছ", Icons.Filled.SetMeal),
        CategoryIconOption("restaurant", "Meat / Dining", "মাংস / খাবার", Icons.Filled.Restaurant),
        CategoryIconOption("fastfood", "Snacks", "নাস্তা", Icons.Filled.Fastfood),
        CategoryIconOption("cafe", "Tea / Coffee", "চা / কফি", Icons.Filled.LocalCafe),
        CategoryIconOption("oil", "Cooking Oil", "ভোজ্য তেল", Icons.Filled.Opacity),
        CategoryIconOption("bolt", "Electricity", "বিদ্যুৎ বিল", Icons.Filled.Bolt),
        CategoryIconOption("flame", "Gas Bill", "গ্যাস বিল", Icons.Filled.LocalFireDepartment),
        CategoryIconOption("water_drop", "Water Bill", "পানি বিল", Icons.Filled.WaterDrop),
        CategoryIconOption("wifi", "Internet", "ইন্টারনেট", Icons.Filled.Wifi),
        CategoryIconOption("phone", "Mobile", "মোবাইল", Icons.Filled.Smartphone),
        CategoryIconOption("bus", "Transport", "যাতায়াত", Icons.Filled.DirectionsBus),
        CategoryIconOption("car", "Car / Fuel", "গাড়ি / তেল", Icons.Filled.DirectionsCar),
        CategoryIconOption("bike", "Bike", "বাইক", Icons.Filled.TwoWheeler),
        CategoryIconOption("flight", "Travel", "ভ্রমণ", Icons.Filled.Flight),
        CategoryIconOption("medical", "Medical", "চিকিৎসা", Icons.Filled.LocalHospital),
        CategoryIconOption("pharmacy", "Medicine", "ওষুধ", Icons.Filled.Medication),
        CategoryIconOption("school", "Education", "শিক্ষা", Icons.Filled.School),
        CategoryIconOption("book", "Books", "বই", Icons.Filled.MenuBook),
        CategoryIconOption("shirt", "Clothing", "পোশাক", Icons.Filled.Checkroom),
        CategoryIconOption("bag", "Shopping", "শপিং", Icons.Filled.ShoppingBag),
        CategoryIconOption("movie", "Entertainment", "বিনোদন", Icons.Filled.Movie),
        CategoryIconOption("gift", "Gift", "উপহার", Icons.Filled.CardGiftcard),
        CategoryIconOption("family", "Family", "পরিবার", Icons.Filled.FamilyRestroom),
        CategoryIconOption("child", "Kids", "সন্তান", Icons.Filled.ChildCare),
        CategoryIconOption("pet", "Pets", "পোষ্য", Icons.Filled.Pets),
        CategoryIconOption("fitness", "Gym / Health", "জিম / ব্যায়াম", Icons.Filled.FitnessCenter),
        CategoryIconOption("build", "Repair", "মেরামত", Icons.Filled.Build),
        CategoryIconOption("cleaning", "Cleaning", "পরিষ্কার", Icons.Filled.CleaningServices),
        CategoryIconOption("spa", "Self Care", "যত্ন / সেলুন", Icons.Filled.Spa),
        CategoryIconOption("charity", "Charity", "দান / যাকাত", Icons.Filled.VolunteerActivism),
        CategoryIconOption("savings", "Savings", "সঞ্চয়", Icons.Filled.Savings),
        CategoryIconOption("credit_card", "EMI / Card", "ইএমআই / কার্ড", Icons.Filled.CreditCard),
        CategoryIconOption("receipt", "Tax / Fees", "ট্যাক্স / ফি", Icons.Filled.ReceiptLong),
        CategoryIconOption("work", "Office / Work", "অফিস / কাজ", Icons.Filled.Work),
        CategoryIconOption("store", "Business", "ব্যবসা", Icons.Filled.Storefront),
        CategoryIconOption("laptop", "Tech / Gadgets", "টেক / গ্যাজেট", Icons.Filled.Laptop),
        CategoryIconOption("subscription", "Subscriptions", "সাবস্ক্রিপশন", Icons.Filled.Subscriptions),
        CategoryIconOption("category", "Other", "অন্যান্য", Icons.Filled.Category)
    )

    val paletteHex: List<Long> = listOf(
        0xFF1565C0, 0xFF0288D1, 0xFF00897B, 0xFF2E7D32,
        0xFFE65100, 0xFFD84315, 0xFFC62828, 0xFFAD1457,
        0xFF6A1B9A, 0xFF3949AB, 0xFFF9A825, 0xFF546E7A
    )

    fun iconFor(key: String): ImageVector =
        all.firstOrNull { it.key == key }?.icon ?: when (key) {
            "add_card" -> Icons.Filled.AddCard
            "trending_up" -> Icons.Filled.TrendingUp
            else -> Icons.Filled.Category
        }

    fun gradientPairFor(colorHex: Long): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
        val base = androidx.compose.ui.graphics.Color(colorHex)
        val top = androidx.compose.ui.graphics.Color(
            red = (base.red + (1f - base.red) * 0.32f).coerceIn(0f, 1f),
            green = (base.green + (1f - base.green) * 0.32f).coerceIn(0f, 1f),
            blue = (base.blue + (1f - base.blue) * 0.32f).coerceIn(0f, 1f),
            alpha = 1f
        )
        val bottom = androidx.compose.ui.graphics.Color(
            red = (base.red * 0.78f).coerceIn(0f, 1f),
            green = (base.green * 0.78f).coerceIn(0f, 1f),
            blue = (base.blue * 0.78f).coerceIn(0f, 1f),
            alpha = 1f
        )
        return top to bottom
    }

    fun labelFor(key: String, isBn: Boolean): String =
        all.firstOrNull { it.key == key }?.let { if (isBn) it.labelBn else it.labelEn } ?: if (isBn) "অন্যান্য" else "Other"
}
