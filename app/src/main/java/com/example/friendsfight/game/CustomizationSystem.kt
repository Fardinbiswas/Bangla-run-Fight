package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit

enum class CustomCategory(val labelBn: String) {
    SUIT("হিরো/ভিলেন স্যুট"),
    SHIRT("পোশাক"),
    PANTS("প্যান্ট"),
    SHOES("জুতা"),
    CAP("টুপি"),
    WATCH("ঘড়ি"),
    ACCESSORY("অন্যান্য Accessories")
}

enum class SuitFaction(val label: String, val accentHex: Long) {
    COSMIC_HERO("Cosmic Heroes (10)", 0xFFE53935),
    GUARDIAN_HERO("Guardian Heroes (7)", 0xFF1E88E5),
    GALACTIC_VILLAIN("Galactic Villains (7)", 0xFF8E24AA),
    CHAOS_VILLAIN("Chaos Villains (7)", 0xFFFF6D00)
}

/**
 * Controls genuine OpenGL ES 3D suit accessories & armor silhouettes (helmets, masks,
 * capes, horns, glowing visors, reactor cores, shields, gauntlets, emerald energy aura).
 */
enum class SuitStyle3D(
    val hasCape: Boolean = false,
    val hasFullMask: Boolean = false,
    val hasCowlEars: Boolean = false,
    val hasHorns: Boolean = false,
    val hasTiara: Boolean = false,
    val hasBackShield: Boolean = false,
    val hasChestReactor: Boolean = false,
    val hasPauldrons: Boolean = false,
    val hasGlowingEyes: Boolean = false,
    val hasEnergyRingAura: Boolean = false,
    val hasClawFins: Boolean = false,
    val isMetallicArmor: Boolean = false,
    val capeHex: Long = 0xFFD50000L,
    val eyeGlowHex: Long = 0xFFFFFFFFL
) {
    WEB_ACROBAT(hasFullMask = true, hasGlowingEyes = true, eyeGlowHex = 0xFFFFFFFFL),
    TECH_REACTOR(hasFullMask = true, hasChestReactor = true, hasPauldrons = true, hasGlowingEyes = true, isMetallicArmor = true, eyeGlowHex = 0xFF80F8FFL),
    STAR_SHIELD(hasFullMask = true, hasBackShield = true, hasPauldrons = true),
    STORM_CAPE(hasCape = true, hasPauldrons = true, isMetallicArmor = true, capeHex = 0xFFB71C1CL),
    TITAN_BRUTE(hasPauldrons = false),
    CLAW_HUNTER(hasFullMask = true, hasClawFins = true, hasPauldrons = true),
    CRIMSON_MERC(hasFullMask = true, hasGlowingEyes = true, eyeGlowHex = 0xFFFFFFFFL),
    MYSTIC_CLOAK(hasCape = true, hasChestReactor = true, capeHex = 0xFFB71C1CL),
    PANTHER_CLAW(hasFullMask = true, hasCowlEars = true, hasClawFins = true, hasGlowingEyes = true, isMetallicArmor = true, eyeGlowHex = 0xFFE1BEE7L),
    SHADOW_SYMBIOTE(hasFullMask = true, hasGlowingEyes = true, hasClawFins = true, eyeGlowHex = 0xFFFFFFFFL),
    SOLAR_CAPE(hasCape = true, hasPauldrons = false, capeHex = 0xFFD50000L),
    KNIGHT_COWL(hasCape = true, hasFullMask = true, hasCowlEars = true, hasPauldrons = true, capeHex = 0xFF101318L),
    BOLT_RUNNER(hasFullMask = true, hasGlowingEyes = true, eyeGlowHex = 0xFFFFEB3BL),
    WARRIOR_TIARA(hasTiara = true, hasBackShield = true, hasPauldrons = true, isMetallicArmor = true),
    TIDE_TRIDENT(hasPauldrons = true, isMetallicArmor = true),
    EMERALD_RING(hasFullMask = true, hasChestReactor = true, hasEnergyRingAura = true, hasGlowingEyes = true, eyeGlowHex = 0xFF69F0AEL),
    WING_ACROBAT(hasFullMask = true, hasGlowingEyes = true, eyeGlowHex = 0xFF40C4FFL),
    GAUNTLET_TYRANT(hasPauldrons = true, hasChestReactor = true, isMetallicArmor = true),
    HORNED_TRICKSTER(hasCape = true, hasHorns = true, hasPauldrons = true, capeHex = 0xFF1B5E20L),
    GOBLIN_VISOR(hasFullMask = true, hasGlowingEyes = true, hasPauldrons = true, isMetallicArmor = true, eyeGlowHex = 0xFFFFEA00L),
    IRON_MONARCH(hasCape = true, hasFullMask = true, hasPauldrons = true, isMetallicArmor = true, capeHex = 0xFF1B5E20L),
    CHROME_BOT(hasFullMask = true, hasChestReactor = true, hasPauldrons = true, hasGlowingEyes = true, isMetallicArmor = true, eyeGlowHex = 0xFFFF1744L),
    SKULL_COMMANDER(hasFullMask = true, hasPauldrons = true, hasGlowingEyes = true, eyeGlowHex = 0xFFFFEB3BL),
    MAGNET_HELM(hasCape = true, hasFullMask = true, hasHorns = true, hasPauldrons = true, capeHex = 0xFF7B1FA2L),
    CHAOS_JESTER(hasChestReactor = false),
    BRUTE_MASK(hasFullMask = true, hasPauldrons = true, hasGlowingEyes = true, eyeGlowHex = 0xFF69F0AEL),
    STONE_TYRANT(hasFullMask = true, hasPauldrons = true, hasGlowingEyes = true, isMetallicArmor = true, eyeGlowHex = 0xFFFF1744L),
    POWER_SUIT(hasPauldrons = true, hasChestReactor = true, isMetallicArmor = true),
    DARK_RUNNER(hasFullMask = true, hasGlowingEyes = true, hasEnergyRingAura = true, eyeGlowHex = 0xFFFF1744L),
    TACTICAL_MERC(hasFullMask = true, hasPauldrons = true, hasGlowingEyes = true, eyeGlowHex = 0xFFFF9100L),
    GENERAL_CAPE(hasCape = true, hasPauldrons = true, hasGlowingEyes = true, isMetallicArmor = true, capeHex = 0xFF1A1C20L, eyeGlowHex = 0xFFFF5252L)
}

data class CustomItemDef(
    val id: String,
    val category: CustomCategory,
    val nameBn: String,
    val price: Int,
    val isRare: Boolean = false,
    val colorArgb: Long = 0xFFFFFFFFL,
    val accentArgb: Long = 0xFFFFD700L,
    val pantsArgb: Long = 0xFF1E3A5FL,
    val faction: SuitFaction? = null,
    val suitStyle: SuitStyle3D? = null
)

object CustomizationCatalog {
    val allItems: List<CustomItemDef> = listOf(
        // === 10 ORIGINAL COSMIC & TECH HERO 3D COSTUMES (legally distinct, zero trademarked names/logos) ===
        CustomItemDef("suit_arachno_red", CustomCategory.SUIT, "রেড ওয়েব অ্যাক্রোব্যাট (Web Hero)", 600, true, 0xFFC62828, 0xFF1565C0, 0xFF0D47A1, SuitFaction.COSMIC_HERO, SuitStyle3D.WEB_ACROBAT),
        CustomItemDef("suit_crimson_tech", CustomCategory.SUIT, "ক্রিমসন টেক আর্মার (Reactor)", 950, true, 0xFFB71C1C, 0xFFFFD700, 0xFF8E0000, SuitFaction.COSMIC_HERO, SuitStyle3D.TECH_REACTOR),
        CustomItemDef("suit_star_sentinel", CustomCategory.SUIT, "স্টার শিল্ড সেন্টিনেল (Tactical)", 780, true, 0xFF1A3A7A, 0xFFE53935, 0xFF10244E, SuitFaction.COSMIC_HERO, SuitStyle3D.STAR_SHIELD),
        CustomItemDef("suit_storm_breaker", CustomCategory.SUIT, "স্টর্ম হ্যামার ওয়ারিয়র (Cape)", 880, true, 0xFF37474F, 0xFFFFCA28, 0xFF212A30, SuitFaction.COSMIC_HERO, SuitStyle3D.STORM_CAPE),
        CustomItemDef("suit_emerald_titan", CustomCategory.SUIT, "এমেরাল্ড টাইটান ব্রুট (Gamma)", 820, true, 0xFF2E7D32, 0xFF7B1FA2, 0xFF4A148C, SuitFaction.COSMIC_HERO, SuitStyle3D.TITAN_BRUTE),
        CustomItemDef("suit_claw_ranger", CustomCategory.SUIT, "গোল্ডেন ক্ল রেঞ্জার (Hunter)", 840, true, 0xFFF9A825, 0xFF1565C0, 0xFF1A237E, SuitFaction.COSMIC_HERO, SuitStyle3D.CLAW_HUNTER),
        CustomItemDef("suit_crimson_merc", CustomCategory.SUIT, "স্কারলেট শ্যাডো মার্স (Ninja)", 790, true, 0xFFAD1414, 0xFF1C1C1C, 0xFF1A1A1A, SuitFaction.COSMIC_HERO, SuitStyle3D.CRIMSON_MERC),
        CustomItemDef("suit_mystic_archmage", CustomCategory.SUIT, "মিস্টিক আর্চমেজ (Portal Cloak)", 920, true, 0xFF1565C0, 0xFFFFB300, 0xFF0D2B52, SuitFaction.COSMIC_HERO, SuitStyle3D.MYSTIC_CLOAK),
        CustomItemDef("suit_shadow_panther", CustomCategory.SUIT, "শ্যাডো প্যান্থার কিং (Stealth)", 940, true, 0xFF181920, 0xFF9C27B0, 0xFF101118, SuitFaction.COSMIC_HERO, SuitStyle3D.PANTHER_CLAW),
        CustomItemDef("suit_symbiote_shade", CustomCategory.SUIT, "সিম্বায়োট শ্যাডো (Antihero)", 960, true, 0xFF0F1114, 0xFFE0E0E0, 0xFF0B0D10, SuitFaction.COSMIC_HERO, SuitStyle3D.SHADOW_SYMBIOTE),

        // === 7 ORIGINAL GUARDIAN HERO 3D COSTUMES ===
        CustomItemDef("suit_solar_sky", CustomCategory.SUIT, "স্কাই সোলার হিরো (Solar Cape)", 750, true, 0xFF1565C0, 0xFFD50000, 0xFF0D47A1, SuitFaction.GUARDIAN_HERO, SuitStyle3D.SOLAR_CAPE),
        CustomItemDef("suit_midnight_knight", CustomCategory.SUIT, "মিডনাইট কেপ নাইট (Cowl)", 850, true, 0xFF1C2026, 0xFFFFD54F, 0xFF15181E, SuitFaction.GUARDIAN_HERO, SuitStyle3D.KNIGHT_COWL),
        CustomItemDef("suit_bolt_runner", CustomCategory.SUIT, "লাইটনিং বোল্ট রানার (Speed)", 760, true, 0xFFD32F2F, 0xFFFFEB3B, 0xFFB71C1C, SuitFaction.GUARDIAN_HERO, SuitStyle3D.BOLT_RUNNER),
        CustomItemDef("suit_amazon_champion", CustomCategory.SUIT, "অ্যামাজন চ্যাম্পিয়ন (Tiara)", 810, true, 0xFFB71C1C, 0xFFFFD54F, 0xFF1565C0, SuitFaction.GUARDIAN_HERO, SuitStyle3D.WARRIOR_TIARA),
        CustomItemDef("suit_tide_sovereign", CustomCategory.SUIT, "টাইড সোভেরিন (Ocean Armor)", 770, true, 0xFFFF8F00, 0xFF00897B, 0xFF00695C, SuitFaction.GUARDIAN_HERO, SuitStyle3D.TIDE_TRIDENT),
        CustomItemDef("suit_emerald_ring", CustomCategory.SUIT, "এমেরাল্ড রিং গার্ডিয়ান (Aura)", 830, true, 0xFF00695C, 0xFF69F0AE, 0xFF11181C, SuitFaction.GUARDIAN_HERO, SuitStyle3D.EMERALD_RING),
        CustomItemDef("suit_wing_acrobat", CustomCategory.SUIT, "উইং নাইট অ্যাক্রোব্যাট (Azure)", 740, true, 0xFF141821, 0xFF29B6F6, 0xFF0E1218, SuitFaction.GUARDIAN_HERO, SuitStyle3D.WING_ACROBAT),

        // === 7 ORIGINAL GALACTIC & ARMORED VILLAIN 3D COSTUMES ===
        CustomItemDef("suit_gauntlet_tyrant", CustomCategory.SUIT, "গ্যালাক্টিক টাইরেন্ট (Gauntlet)", 1050, true, 0xFF6A1B9A, 0xFFFFD54F, 0xFF3E2758, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.GAUNTLET_TYRANT),
        CustomItemDef("suit_horned_trickster", CustomCategory.SUIT, "হর্নড ট্রিকস্টার (Magic Cape)", 890, true, 0xFF1B5E20, 0xFFFFCA28, 0xFF143518, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.HORNED_TRICKSTER),
        CustomItemDef("suit_hover_rogue", CustomCategory.SUIT, "হোভার গবলিন রোগ (Armor)", 860, true, 0xFF2E7D32, 0xFF7B1FA2, 0xFF4A148C, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.GOBLIN_VISOR),
        CustomItemDef("suit_iron_monarch", CustomCategory.SUIT, "আয়রন মনার্ক (Hooded Plate)", 980, true, 0xFF78909C, 0xFF2E7D32, 0xFF37474F, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.IRON_MONARCH),
        CustomItemDef("suit_chrome_overlord", CustomCategory.SUIT, "ক্রোম অটোমেটন (Cyber Bot)", 990, true, 0xFF90A4AE, 0xFFFF1744, 0xFF455A64, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.CHROME_BOT),
        CustomItemDef("suit_crimson_commander", CustomCategory.SUIT, "ক্রিমসন স্কাল কমান্ডার", 870, true, 0xFF263238, 0xFFD50000, 0xFF14181D, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.SKULL_COMMANDER),
        CustomItemDef("suit_magnet_lord", CustomCategory.SUIT, "ম্যাগনেটিক লর্ড (Helm & Cape)", 930, true, 0xFF880E4F, 0xFF7B1FA2, 0xFF4A148C, SuitFaction.GALACTIC_VILLAIN, SuitStyle3D.MAGNET_HELM),

        // === 7 ORIGINAL CHAOS & SHADOW VILLAIN 3D COSTUMES ===
        CustomItemDef("suit_chaos_jester", CustomCategory.SUIT, "কেয়স জেস্টার (Violet Coat)", 810, true, 0xFF6A1B9A, 0xFF69F0AE, 0xFF4A148C, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.CHAOS_JESTER),
        CustomItemDef("suit_venom_brute", CustomCategory.SUIT, "ভেনম মাস্ক ব্রুট (Titan)", 860, true, 0xFF263238, 0xFF69F0AE, 0xFF1C2329, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.BRUTE_MASK),
        CustomItemDef("suit_stone_tyrant", CustomCategory.SUIT, "ওমেগা স্টোন টাইরেন্ট (Dark)", 1020, true, 0xFF21242B, 0xFFFF1744, 0xFF14171D, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.STONE_TYRANT),
        CustomItemDef("suit_power_mogul", CustomCategory.SUIT, "এক্সো টেক মোগুল (Emerald)", 940, true, 0xFF2E7D32, 0xFF7B1FA2, 0xFF1B4B20, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.POWER_SUIT),
        CustomItemDef("suit_dark_speedster", CustomCategory.SUIT, "ডার্ক রিভার্স রানার (Hazard)", 880, true, 0xFFFBC02D, 0xFFFF1744, 0xFFD39E00, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.DARK_RUNNER),
        CustomItemDef("suit_tactical_merc", CustomCategory.SUIT, "ডেডআই মার্সেনারি (Dual)", 910, true, 0xFF212121, 0xFFFF6D00, 0xFF151515, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.TACTICAL_MERC),
        CustomItemDef("suit_sky_general", CustomCategory.SUIT, "অবসিডিয়ান স্কাই জেনারেল", 950, true, 0xFF1B1F27, 0xFF90A4AE, 0xFF101318, SuitFaction.CHAOS_VILLAIN, SuitStyle3D.GENERAL_CAPE),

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
    fun suitsFor(faction: SuitFaction?): List<CustomItemDef> =
        allItems.filter { it.category == CustomCategory.SUIT && (faction == null || it.faction == faction) }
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
         * Applies equipped hero/villain suit or outfit tints onto a Fighter copy WITHOUT altering
         * original identity, hairStyle, skinTone, or proportions — shared identically between Fight & Run Modes!
         */
        fun applyOutfitToFighter(base: Fighter, outfit: CharacterOutfit): Fighter {
            val suit = CustomizationCatalog.findById(outfit.suitId)
            if (suit != null) {
                return base.copy(
                    shirtColor = Color(suit.colorArgb),
                    pantsColor = Color(suit.pantsArgb),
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
