package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit

enum class CustomCategory(val labelBn: String) {
    SUIT("সুপারহিরো স্যুট"),
    SHIRT("পোশাক"),
    PANTS("প্যান্ট"),
    SHOES("জুতা"),
    CAP("টুপি"),
    WATCH("ঘড়ি"),
    ACCESSORY("অন্যান্য Accessories")
}

data class CustomItemDef(
    val id: String,
    val category: CustomCategory,
    val nameBn: String,
    val price: Int,
    val isRare: Boolean = false,
    val colorArgb: Long = 0xFFFFFFFFL,
    val accentArgb: Long = 0xFFFFD700L
)

object CustomizationCatalog {
    val allItems: List<CustomItemDef> = listOf(
        // সুপারহিরো স্যুট (4 legally distinct superhero-inspired full-body heroic costumes — shared across Run & Fight Modes!)
        CustomItemDef("suit_arachno_red", CustomCategory.SUIT, "রেড অ্যারাকনো স্যুট (Web Hero)", 600, isRare = true, colorArgb = 0xFFC62828, accentArgb = 0xFF1565C0),
        CustomItemDef("suit_solar_sky", CustomCategory.SUIT, "স্কাই সোলার হিরো (Cape Suit)", 750, isRare = true, colorArgb = 0xFF1565C0, accentArgb = 0xFFD50000),
        CustomItemDef("suit_midnight_knight", CustomCategory.SUIT, "মিডনাইট কেপ নাইট (Shadow Armor)", 850, isRare = true, colorArgb = 0xFF1C2026, accentArgb = 0xFFFFD54F),
        CustomItemDef("suit_crimson_tech", CustomCategory.SUIT, "ক্রিমসন টেক আর্মার (Reactor Suit)", 950, isRare = true, colorArgb = 0xFFB71C1C, accentArgb = 0xFFFFD700),

        // পোশাক (Shirts / Outfits)
        CustomItemDef("shirt_royal_panjabi", CustomCategory.SHIRT, "রয়্যাল পানজাবি (সবুজ)", 180, colorArgb = 0xFF0E6B3A, accentArgb = 0xFFFFD700),
        CustomItemDef("shirt_tiger_jersey", CustomCategory.SHIRT, "বাংলাদেশ টাইগার জার্সি", 220, isRare = true, colorArgb = 0xFF006A4E, accentArgb = 0xFFF42A41),
        CustomItemDef("shirt_dhaka_jacket", CustomCategory.SHIRT, "ঢাকা ডেনিম জ্যাকেট", 200, colorArgb = 0xFF1F4E79, accentArgb = 0xFFE0E0E0),
        CustomItemDef("shirt_golden_coat", CustomCategory.SHIRT, "গোল্ডেন চ্যাম্পিয়ন কোট", 360, isRare = true, colorArgb = 0xFF1E1B18, accentArgb = 0xFFFFCA28),

        // প্যান্ট (Pants / Trousers)
        CustomItemDef("pants_navy_jeans", CustomCategory.PANTS, "নেভি স্লিম জিন্স", 140, colorArgb = 0xFF1E3A5F),
        CustomItemDef("pants_khaki_cargo", CustomCategory.PANTS, "খাকি কার্গো প্যান্ট", 160, colorArgb = 0xFF8D7B5A),
        CustomItemDef("pants_track_black", CustomCategory.PANTS, "ব্ল্যাক স্পোর্টস ট্র্যাক", 150, colorArgb = 0xFF1A1D24),
        CustomItemDef("pants_white_luxe", CustomCategory.PANTS, "হোয়াইট ক্লাসিক চিনো", 240, isRare = true, colorArgb = 0xFFF4F4F0),

        // জুতা (Shoes)
        CustomItemDef("shoe_white_runner", CustomCategory.SHOES, "হোয়াইট রানার স্নিকার", 120, colorArgb = 0xFFF5F5F5),
        CustomItemDef("shoe_crimson_kicks", CustomCategory.SHOES, "ক্রিমসন স্পোর্টস জুতা", 170, colorArgb = 0xFFD32F2F),
        CustomItemDef("shoe_gold_boots", CustomCategory.SHOES, "গোল্ডেন লেজেন্ড বুট", 300, isRare = true, colorArgb = 0xFFFFB300),

        // টুপি (Caps & Hats)
        CustomItemDef("cap_street_red", CustomCategory.CAP, "রেড স্ট্রিট ক্যাপ", 110, colorArgb = 0xFFE53935),
        CustomItemDef("cap_bd_green", CustomCategory.CAP, "টাইগার গ্রিন ক্যাপ", 130, colorArgb = 0xFF006A4E, accentArgb = 0xFFF42A41),
        CustomItemDef("cap_black_beanie", CustomCategory.CAP, "ব্ল্যাক নিট বিনি", 140, colorArgb = 0xFF212121),
        CustomItemDef("cap_white_tupi", CustomCategory.CAP, "সাদা ঐতিহ্যবাহী টুপি", 120, colorArgb = 0xFFF5F5F5, accentArgb = 0xFFFFD700),
        CustomItemDef("cap_gold_crown", CustomCategory.CAP, "রয়্যাল গোল্ড ক্যাপ", 320, isRare = true, colorArgb = 0xFFFFC107),

        // ঘড়ি (Watches)
        CustomItemDef("watch_black_smart", CustomCategory.WATCH, "ব্ল্যাক স্মার্টওয়াচ", 100, colorArgb = 0xFF141418),
        CustomItemDef("watch_silver_steel", CustomCategory.WATCH, "সিলভার স্টিল ওয়াচ", 160, colorArgb = 0xFFBDBDBD),
        CustomItemDef("watch_gold_chrono", CustomCategory.WATCH, "গোল্ড ক্রোনোগ্রাফ", 280, isRare = true, colorArgb = 0xFFFFD700),
        CustomItemDef("watch_cyan_sport", CustomCategory.WATCH, "নিয়ন সায়ান ব্যান্ড", 150, colorArgb = 0xFF00E5FF),

        // অন্যান্য Accessories
        CustomItemDef("acc_red_bandana", CustomCategory.ACCESSORY, "লাল ব্যান্ডানা / স্কার্ফ", 130, colorArgb = 0xFFE53935),
        CustomItemDef("acc_gold_chain", CustomCategory.ACCESSORY, "গোল্ডেন শোল্ডার ব্যাজ", 260, isRare = true, colorArgb = 0xFFFFD700),
        CustomItemDef("acc_sport_shades", CustomCategory.ACCESSORY, "স্পোর্টস সানগ্লাস", 150, colorArgb = 0xFF151820),
        CustomItemDef("acc_neon_band", CustomCategory.ACCESSORY, "নিয়ন রিস্টব্যান্ড", 110, colorArgb = 0xFF00E5FF)
    )

    fun findById(id: String?): CustomItemDef? = if (id.isNullOrBlank()) null else allItems.firstOrNull { it.id == id }
    fun itemsFor(category: CustomCategory): List<CustomItemDef> = allItems.filter { it.category == category }
}

data class CharacterOutfit(
    val suitId: String? = null,
    val shirtId: String? = null,
    val pantsId: String? = null,
    val shoesId: String? = null,
    val capId: String? = null,
    val watchId: String? = null,
    val accessoryId: String? = null
)

/**
 * Persistent storage for unlocked & equipped customization items + station rescue gift boxes.
 * Reuses `friends_fight_prefs` without touching existing character saves, coins or levels.
 */
class CustomizationRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    fun getTotalCoins(): Int = prefs.getInt("total_coins", 100)

    fun getUnlockedIds(): Set<String> =
        prefs.getStringSet(KEY_UNLOCKED, emptySet())?.toSet() ?: emptySet()

    fun isUnlocked(itemId: String): Boolean = itemId in getUnlockedIds()

    fun unlockFree(itemId: String): Boolean {
        if (CustomizationCatalog.findById(itemId) == null) return false
        val set = getUnlockedIds().toMutableSet()
        val added = set.add(itemId)
        if (added) prefs.edit { putStringSet(KEY_UNLOCKED, set) }
        return added
    }

    /**
     * Grants a random locked reward item from a Rajbari Station Rescue Gift Box,
     * falling back to bonus coins if everything is already unlocked.
     */
    fun grantGiftBoxReward(): CustomItemDef? {
        val unlocked = getUnlockedIds()
        val locked = CustomizationCatalog.allItems.filter { it.id !in unlocked }
        if (locked.isEmpty()) {
            prefs.edit { putInt("total_coins", getTotalCoins() + 150) }
            return null
        }
        val pick = locked.random()
        unlockFree(pick.id)
        return pick
    }

    fun purchaseItem(itemId: String): Boolean {
        val def = CustomizationCatalog.findById(itemId) ?: return false
        if (isUnlocked(itemId)) return false
        val coins = getTotalCoins()
        if (coins < def.price) return false
        val set = getUnlockedIds().toMutableSet()
        set.add(itemId)
        prefs.edit {
            putInt("total_coins", coins - def.price)
            putStringSet(KEY_UNLOCKED, set)
        }
        equipItem(def.category, itemId)
        return true
    }

    fun equipItem(category: CustomCategory, itemId: String?) {
        val key = prefKeyFor(category)
        if (itemId == null) {
            prefs.edit { remove(key) }
        } else if (isUnlocked(itemId)) {
            prefs.edit { putString(key, itemId) }
        }
    }

    fun getOutfit(): CharacterOutfit = CharacterOutfit(
        suitId = prefs.getString(prefKeyFor(CustomCategory.SUIT), null),
        shirtId = prefs.getString(prefKeyFor(CustomCategory.SHIRT), null),
        pantsId = prefs.getString(prefKeyFor(CustomCategory.PANTS), null),
        shoesId = prefs.getString(prefKeyFor(CustomCategory.SHOES), null),
        capId = prefs.getString(prefKeyFor(CustomCategory.CAP), null),
        watchId = prefs.getString(prefKeyFor(CustomCategory.WATCH), null),
        accessoryId = prefs.getString(prefKeyFor(CustomCategory.ACCESSORY), null)
    )

    private fun prefKeyFor(cat: CustomCategory): String = "custom_eq_${cat.name.lowercase()}"

    companion object {
        private const val KEY_UNLOCKED = "custom_unlocked_items"

        /**
         * Applies equipped superhero suit or outfit tints onto a Fighter copy WITHOUT altering original face,
         * hair, skin tone, proportions, or identity — shared identically between Fight Mode and Run Mode!
         */
        fun applyOutfitToFighter(base: Fighter, outfit: CharacterOutfit): Fighter {
            val suit = CustomizationCatalog.findById(outfit.suitId)
            if (suit != null) {
                val pantsCol = when (suit.id) {
                    "suit_arachno_red" -> Color(0xFF0D47A1)
                    "suit_solar_sky" -> Color(0xFF0D47A1)
                    "suit_midnight_knight" -> Color(0xFF15181E)
                    else -> Color(0xFFB71C1C)
                }
                return base.copy(
                    shirtColor = Color(suit.colorArgb),
                    pantsColor = pantsCol,
                    accentColor = Color(suit.accentArgb)
                )
            }
            val shirt = CustomizationCatalog.findById(outfit.shirtId)
            val pants = CustomizationCatalog.findById(outfit.pantsId)
            return base.copy(
                shirtColor = if (shirt != null) Color(shirt.colorArgb) else base.shirtColor,
                pantsColor = if (pants != null) Color(pants.colorArgb) else base.pantsColor,
                accentColor = if (shirt != null) Color(shirt.accentArgb) else base.accentColor
            )
        }
    }
}
