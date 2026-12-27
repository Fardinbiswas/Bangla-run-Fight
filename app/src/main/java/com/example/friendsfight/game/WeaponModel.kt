package com.example.friendsfight.game

import androidx.compose.ui.graphics.Color

enum class WeaponCategory(val label: String) {
    STICK("Stick"),
    SWORD("Sword"),
    KNIFE("Knife"),
    BATON("Combat Baton"),
    STAFF("Energy Staff"),
    HALBERD("Heavy Polearm"),
    ENERGY_BLADE("Plasma Blade"),
    DUAL_SWORDS("Dual Swords"),
    SPEAR("Spear"),
    HAMMER("Heavy Hammer"),
    GAUNTLETS("Electric Gauntlets"),
    DOUBLE_BLADE("Double Blade"),
    CHAIN("Spinning Chain")
}

data class WeaponLevelStats(
    val level: Int,
    val damageBonus: Float,
    val attackSpeedMult: Float, // >1f = faster attack animations & lower cooldown
    val rangeBonus: Float,
    val vfxTier: Int,           // 1=basic, 2=stronger, 3=trail aura, 4=fast sparks, 5=legendary aura
    val effectLabel: String
)

data class WeaponDef(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val price: Int,
    val baseDamageBonus: Float,
    val baseSpeedMult: Float,
    val baseRangeBonus: Float,
    val primaryColor: Color,
    val accentColor: Color,
    val description: String,
    val maxLevel: Int = 5
) {
    fun getStatsForLevel(level: Int): WeaponLevelStats {
        val lv = level.coerceIn(1, maxLevel)
        val dmgScale = when (lv) {
            1 -> 1.00f
            2 -> 1.25f
            3 -> 1.50f
            4 -> 1.75f
            else -> 2.05f
        }
        val spdBonus = when (lv) {
            1 -> 0f
            2 -> 0.03f
            3 -> 0.06f
            4 -> 0.14f
            else -> 0.20f
        }
        val rangeScale = 1f + (lv - 1) * 0.06f
        val effect = when (lv) {
            1 -> "Basic damage & reach"
            2 -> "Increased strike damage (+25%)"
            3 -> "Enhanced swing trail VFX (+50% dmg)"
            4 -> "Faster attack animations (+75% dmg)"
            else -> "Special golden/plasma aura & sparks (+105% dmg)"
        }
        return WeaponLevelStats(
            level = lv,
            damageBonus = baseDamageBonus * dmgScale,
            attackSpeedMult = (baseSpeedMult + spdBonus).coerceIn(0.90f, 1.45f),
            rangeBonus = baseRangeBonus * rangeScale,
            vfxTier = lv,
            effectLabel = effect
        )
    }

    fun getUpgradeCost(currentLevel: Int): Int {
        if (currentLevel >= maxLevel) return 0
        val base = (price * 0.45f).toInt().coerceAtLeast(80)
        return when (currentLevel) {
            1 -> base
            2 -> (base * 1.6f).toInt()
            3 -> (base * 2.4f).toInt()
            4 -> (base * 3.5f).toInt()
            else -> 0
        }
    }
}

object WeaponCatalog {
    const val MAX_WEAPON_LEVEL = 5

    val allWeapons: List<WeaponDef> = listOf(
        WeaponDef(
            id = "wooden_stick",
            name = "Wooden Stick",
            category = WeaponCategory.STICK,
            price = 150,
            baseDamageBonus = 2.0f,
            baseSpeedMult = 1.02f,
            baseRangeBonus = 18f,
            primaryColor = Color(0xFF795548),
            accentColor = Color(0xFFD7CCC8),
            description = "Balanced hardwood lathi for quick street strikes."
        ),
        WeaponDef(
            id = "metal_stick",
            name = "Metal Stick",
            category = WeaponCategory.STICK,
            price = 450,
            baseDamageBonus = 3.2f,
            baseSpeedMult = 1.00f,
            baseRangeBonus = 22f,
            primaryColor = Color(0xFF78909C),
            accentColor = Color(0xFFCFD8DC),
            description = "Reinforced steel pipe rod with wrapped tactical grip."
        ),
        WeaponDef(
            id = "training_sword",
            name = "Training Sword",
            category = WeaponCategory.SWORD,
            price = 850,
            baseDamageBonus = 4.2f,
            baseSpeedMult = 1.06f,
            baseRangeBonus = 28f,
            primaryColor = Color(0xFFB0BEC5),
            accentColor = Color(0xFFFFD54F),
            description = "Well-weighted dojo blade for clean martial arcs."
        ),
        WeaponDef(
            id = "combat_knife",
            name = "Combat Knife",
            category = WeaponCategory.KNIFE,
            price = 1100,
            baseDamageBonus = 3.8f,
            baseSpeedMult = 1.16f,
            baseRangeBonus = 14f,
            primaryColor = Color(0xFF455A64),
            accentColor = Color(0xFFFF5252),
            description = "Razor-fast tactical dagger with rapid close combos."
        ),
        WeaponDef(
            id = "tactical_baton",
            name = "Combat Baton",
            category = WeaponCategory.BATON,
            price = 1500,
            baseDamageBonus = 4.8f,
            baseSpeedMult = 1.10f,
            baseRangeBonus = 24f,
            primaryColor = Color(0xFF212121),
            accentColor = Color(0xFF00E5FF),
            description = "Shock-tipped telescopic baton built for guarding & counters."
        ),
        WeaponDef(
            id = "padma_steel_blade",
            name = "Padma Steel Blade",
            category = WeaponCategory.SWORD,
            price = 2600,
            baseDamageBonus = 6.2f,
            baseSpeedMult = 1.10f,
            baseRangeBonus = 34f,
            primaryColor = Color(0xFF0288D1),
            accentColor = Color(0xFFE0F7FA),
            description = "Curved river-forged alloy sword gliding through air."
        ),
        WeaponDef(
            id = "thunderbolt_staff",
            name = "Thunderbolt Staff",
            category = WeaponCategory.STAFF,
            price = 4200,
            baseDamageBonus = 7.4f,
            baseSpeedMult = 1.04f,
            baseRangeBonus = 44f,
            primaryColor = Color(0xFFFFA000),
            accentColor = Color(0xFF00E5FF),
            description = "Dual-coil storm staff channeling crackling arc strikes."
        ),
        WeaponDef(
            id = "royal_bengal_halberd",
            name = "Royal Bengal Halberd",
            category = WeaponCategory.HALBERD,
            price = 6000,
            baseDamageBonus = 9.0f,
            baseSpeedMult = 0.96f,
            baseRangeBonus = 50f,
            primaryColor = Color(0xFFB71C1C),
            accentColor = Color(0xFFFFD700),
            description = "High-level ceremonial polearm forged for boss slayers."
        ),
        WeaponDef(
            id = "plasma_saber",
            name = "Omega Plasma Saber",
            category = WeaponCategory.ENERGY_BLADE,
            price = 8500,
            baseDamageBonus = 10.5f,
            baseSpeedMult = 1.14f,
            baseRangeBonus = 42f,
            primaryColor = Color(0xFF00E5FF),
            accentColor = Color(0xFFD500F9),
            description = "Alien-tech radiant energy blade built for Chapter 6 legends."
        ),
        // === 8 NEW PREMIUM WEAPONS ===
        WeaponDef(
            id = "dual_swords",
            name = "Twin Azure Swords",
            category = WeaponCategory.DUAL_SWORDS,
            price = 3200,
            baseDamageBonus = 6.8f,
            baseSpeedMult = 1.24f,
            baseRangeBonus = 30f,
            primaryColor = Color(0xFF29B6F6),
            accentColor = Color(0xFFE1F5FE),
            description = "Dual-wielded rapid-combo blades slashing from both hands."
        ),
        WeaponDef(
            id = "storm_spear",
            name = "Vanguard Spear",
            category = WeaponCategory.SPEAR,
            price = 3600,
            baseDamageBonus = 7.2f,
            baseSpeedMult = 1.08f,
            baseRangeBonus = 62f,
            primaryColor = Color(0xFFFFD54F),
            accentColor = Color(0xFF40C4FF),
            description = "Long-range steel lance built for safe piercing thrusts."
        ),
        WeaponDef(
            id = "dragon_combat_staff",
            name = "Dragon Combat Staff",
            category = WeaponCategory.STAFF,
            price = 3900,
            baseDamageBonus = 7.0f,
            baseSpeedMult = 1.16f,
            baseRangeBonus = 48f,
            primaryColor = Color(0xFFFF8F00),
            accentColor = Color(0xFFFFEB3B),
            description = "Balanced spinning bo staff with sweeping golden combos."
        ),
        WeaponDef(
            id = "heavy_war_hammer",
            name = "Titan War Hammer",
            category = WeaponCategory.HAMMER,
            price = 5200,
            baseDamageBonus = 11.2f,
            baseSpeedMult = 0.88f,
            baseRangeBonus = 44f,
            primaryColor = Color(0xFF455A64),
            accentColor = Color(0xFF40C4FF),
            description = "Massive kinetic impact hammer shattering heavy armor."
        ),
        WeaponDef(
            id = "solar_energy_sword",
            name = "Solar Energy Sword",
            category = WeaponCategory.ENERGY_BLADE,
            price = 6800,
            baseDamageBonus = 9.8f,
            baseSpeedMult = 1.18f,
            baseRangeBonus = 44f,
            primaryColor = Color(0xFFFF6D00),
            accentColor = Color(0xFFFFEA00),
            description = "Superheated plasma blade leaving fiery blazing slash trails."
        ),
        WeaponDef(
            id = "electric_gauntlets",
            name = "Volt Electric Gauntlets",
            category = WeaponCategory.GAUNTLETS,
            price = 4800,
            baseDamageBonus = 8.4f,
            baseSpeedMult = 1.22f,
            baseRangeBonus = 18f,
            primaryColor = Color(0xFF283593),
            accentColor = Color(0xFF00E5FF),
            description = "Charged twin fist gauntlets arcing lightning on close strikes."
        ),
        WeaponDef(
            id = "double_blade_glaive",
            name = "Twin-Edge Glaive",
            category = WeaponCategory.DOUBLE_BLADE,
            price = 7400,
            baseDamageBonus = 10.2f,
            baseSpeedMult = 1.12f,
            baseRangeBonus = 52f,
            primaryColor = Color(0xFFD500F9),
            accentColor = Color(0xFF00E5FF),
            description = "Balanced double-bladed polearm slicing foes on every spin."
        ),
        WeaponDef(
            id = "spiked_chain_whip",
            name = "Inferno Chain Mace",
            category = WeaponCategory.CHAIN,
            price = 7900,
            baseDamageBonus = 10.8f,
            baseSpeedMult = 1.06f,
            baseRangeBonus = 78f,
            primaryColor = Color(0xFF616161),
            accentColor = Color(0xFFFF6D00),
            description = "Multi-link spinning spiked chain striking wide 360° area."
        )
    )

    fun findById(id: String?): WeaponDef? =
        if (id.isNullOrBlank()) null else allWeapons.firstOrNull { it.id == id }

    /**
     * Maps an equipped weapon to its genuine weapon-specific combat animation state.
     * Never returns an unarmed punch state when a valid weapon is equipped.
     */
    fun attackStateFor(weaponId: String?, isHeavy: Boolean = false): FighterState {
        val def = findById(weaponId) ?: return if (isHeavy) FighterState.STRONG_PUNCH else FighterState.PUNCHING
        return when (def.category) {
            WeaponCategory.KNIFE -> FighterState.KNIFE_SLASH
            WeaponCategory.STICK, WeaponCategory.BATON -> if (isHeavy) FighterState.HEAVY_WEAPON_SWING else FighterState.STICK_SWING
            WeaponCategory.SWORD, WeaponCategory.ENERGY_BLADE -> if (isHeavy) FighterState.HEAVY_WEAPON_SWING else FighterState.SWORD_SLASH
            WeaponCategory.DUAL_SWORDS -> if (isHeavy) FighterState.DUAL_SLASH else FighterState.DUAL_SLASH
            WeaponCategory.SPEAR -> FighterState.SPEAR_THRUST
            WeaponCategory.STAFF, WeaponCategory.DOUBLE_BLADE -> FighterState.STAFF_SPIN
            WeaponCategory.HAMMER -> FighterState.HAMMER_SLAM
            WeaponCategory.HALBERD -> FighterState.HEAVY_WEAPON_SWING
            WeaponCategory.GAUNTLETS -> FighterState.DUAL_SLASH
            WeaponCategory.CHAIN -> FighterState.CHAIN_SPIN
        }
    }

    /**
     * Active swing sound key tailored to weapon material and weight.
     */
    fun swingSfxFor(weaponId: String?): String {
        val def = findById(weaponId) ?: return "punch"
        return when (def.category) {
            WeaponCategory.KNIFE -> "knife_slash"
            WeaponCategory.SWORD, WeaponCategory.DUAL_SWORDS -> "sword_slash"
            WeaponCategory.ENERGY_BLADE -> "energy_slash"
            WeaponCategory.STICK, WeaponCategory.BATON -> "stick_swing"
            WeaponCategory.SPEAR -> "spear_thrust"
            WeaponCategory.STAFF, WeaponCategory.DOUBLE_BLADE -> "staff_spin"
            WeaponCategory.HAMMER, WeaponCategory.HALBERD -> "heavy_weapon_swing"
            WeaponCategory.GAUNTLETS -> "electric_zap"
            WeaponCategory.CHAIN -> "chain_spin"
        }
    }

    fun impactSfxFor(weaponId: String?): String {
        val def = findById(weaponId) ?: return "hit"
        return when (def.category) {
            WeaponCategory.KNIFE -> "knife_hit"
            WeaponCategory.SWORD, WeaponCategory.DUAL_SWORDS -> "weapon_hit"
            WeaponCategory.ENERGY_BLADE -> "energy_slash"
            WeaponCategory.STICK, WeaponCategory.BATON -> "stick_crack"
            WeaponCategory.SPEAR -> "spear_thrust"
            WeaponCategory.STAFF, WeaponCategory.DOUBLE_BLADE -> "weapon_hit"
            WeaponCategory.HAMMER, WeaponCategory.HALBERD -> "hammer_slam"
            WeaponCategory.GAUNTLETS -> "electric_zap"
            WeaponCategory.CHAIN -> "chain_hit"
        }
    }

    /**
     * Active weapon blade/tip segment distance range [minDist, maxDist] in arena units
     * derived from weapon length, upgrade level, and normalized swing progress (0..1).
     * Returns null during anticipation wind-up and recovery frames so hits only land on visible contact!
     */
    fun computeActiveBladeSpan(
        weaponId: String?,
        weaponLevel: Int,
        actionProgress: Float,
        moveState: FighterState
    ): Pair<Float, Float>? {
        val def = findById(weaponId) ?: return null
        val (activeStart, activeEnd) = when (moveState) {
            FighterState.KNIFE_SLASH -> 0.24f to 0.72f
            FighterState.STICK_SWING -> 0.28f to 0.74f
            FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> 0.24f to 0.76f
            FighterState.SPEAR_THRUST -> 0.22f to 0.74f
            FighterState.STAFF_SPIN -> 0.20f to 0.82f
            FighterState.CHAIN_SPIN -> 0.16f to 0.88f
            FighterState.HAMMER_SLAM, FighterState.HEAVY_WEAPON_SWING -> 0.34f to 0.80f
            else -> return null
        }
        if (actionProgress !in activeStart..activeEnd) return null
        val stats = def.getStatsForLevel(weaponLevel.coerceAtLeast(1))
        val phase = ((actionProgress - activeStart) / (activeEnd - activeStart)).coerceIn(0f, 1f)
        val extension = kotlin.math.sin(phase * kotlin.math.PI.toFloat()).coerceIn(0.35f, 1f)
        val armReach = 74f
        val weaponSpan = (68f + stats.rangeBonus * 2.0f) * extension
        return (if (moveState == FighterState.CHAIN_SPIN) 0f else 30f) to (armReach + weaponSpan)
    }

    fun isWeaponAttackState(state: FighterState): Boolean =
        state == FighterState.KNIFE_SLASH ||
            state == FighterState.STICK_SWING ||
            state == FighterState.SWORD_SLASH ||
            state == FighterState.DUAL_SLASH ||
            state == FighterState.SPEAR_THRUST ||
            state == FighterState.STAFF_SPIN ||
            state == FighterState.HAMMER_SLAM ||
            state == FighterState.CHAIN_SPIN ||
            state == FighterState.HEAVY_WEAPON_SWING
}
