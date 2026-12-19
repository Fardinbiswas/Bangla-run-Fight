package com.example.friendsfight.game

import androidx.compose.ui.graphics.Color

enum class DefenseStyle(val displayName: String) {
    COUNTER_GUARD("Counter Guard"),
    AGILE_DODGE("Agile Dodge"),
    IRON_WALL("Iron Wall"),
    ACRO_EVADE("Acrobatic Evade"),
    BALANCED_GUARD("Balanced Guard"),
    PHASE_SHIELD("Alien Phase Shield"),
    HIDE_ARMOR("Beast Hide Guard")
}

enum class MovementStyle(val displayName: String) {
    POWER_STRIDE("Power Stride"),
    NIMBLE_DASH("Nimble Dash"),
    AERIAL_LEAP("Aerial Leap"),
    HEAVY_MARCH("Heavy March"),
    SWIFT_STEP("Swift Step"),
    ALIEN_BLINK("Alien Blink"),
    BEAST_POUNCE("Beast Pounce")
}

data class SkillDef(
    val id: String,
    val name: String,
    val energyCost: Float,
    val cooldownSec: Float,
    val damageMultiplier: Float,
    val moveState: FighterState,
    val description: String,
    val auraColor: Color = Color(0xFFFFD700),
    val rangeBonus: Float = 0f,
    val isUltimate: Boolean = false,
    val banglaCallout: String = "স্পেশাল অ্যাটাক!"
)

data class CharacterSkillSet(
    val characterId: String,
    val fightingStyleName: String,
    val punchCombo: List<FighterState>,
    val kickCombo: List<FighterState>,
    val specialSkill: SkillDef,
    val ultimateSkill: SkillDef,
    val defenseStyle: DefenseStyle,
    val movementStyle: MovementStyle,
    val energyRecoveryPerSec: Float,
    val moveSpeedMult: Float,
    val dodgeCooldownSec: Float,
    val jumpBoostMult: Float,
    val blockChipReduction: Float, // 0.0..0.75 fraction reduced from chip damage
    val counterDamageMult: Float
)

/**
 * Central registry providing unique fighting styles, combos, defense/movement profiles,
 * individual special attacks, ultimates, cooldowns, and energy rules for every playable
 * character as well as species-specific abilities for Alien and Creature enemies.
 */
object CharacterSkillRegistry {

    private val perCharacter: Map<String, CharacterSkillSet> = mapOf(
        "fardin" to CharacterSkillSet(
            characterId = "fardin",
            fightingStyleName = "Apex Power Striker",
            punchCombo = listOf(FighterState.STRONG_PUNCH, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.HEAVY_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.FRONT_KICK),
            specialSkill = SkillDef(
                id = "fardin_thunder_hook",
                name = "Thunder Impact",
                energyCost = 45f,
                cooldownSec = 5.0f,
                damageMultiplier = 1.32f,
                moveState = FighterState.SPECIAL,
                description = "Crushing golden shockwave strike with strong knockback.",
                auraColor = Color(0xFFFFD700),
                rangeBonus = 36f,
                banglaCallout = "বজ্র আঘাত!"
            ),
            ultimateSkill = SkillDef(
                id = "fardin_royal_nova",
                name = "Royal Bengal Nova",
                energyCost = 100f,
                cooldownSec = 14.0f,
                damageMultiplier = 2.15f,
                moveState = FighterState.SPECIAL,
                description = "Unleashes a blazing golden uppercut-burst combo finisher.",
                auraColor = Color(0xFFFFAB00),
                rangeBonus = 75f,
                isUltimate = true,
                banglaCallout = "রয়্যাল নোভা!"
            ),
            defenseStyle = DefenseStyle.COUNTER_GUARD,
            movementStyle = MovementStyle.POWER_STRIDE,
            energyRecoveryPerSec = 3.2f,
            moveSpeedMult = 1.05f,
            dodgeCooldownSec = 0.72f,
            jumpBoostMult = 1.04f,
            blockChipReduction = 0.45f,
            counterDamageMult = 1.35f
        ),
        "riya" to CharacterSkillSet(
            characterId = "riya",
            fightingStyleName = "Agile Martial Tactician",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_RIGHT, FighterState.PUNCHING, FighterState.COUNTERING),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.KICKING, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef(
                id = "riya_samba_cyclone",
                name = "Cyclone Kick",
                energyCost = 40f,
                cooldownSec = 4.2f,
                damageMultiplier = 1.24f,
                moveState = FighterState.SPECIAL,
                description = "Whirling golden-green martial arts kick surge.",
                auraColor = Color(0xFF00E676),
                rangeBonus = 40f,
                banglaCallout = "ঘূর্ণি কিক!"
            ),
            ultimateSkill = SkillDef(
                id = "riya_emerald_tempest",
                name = "Emerald Tempest",
                energyCost = 100f,
                cooldownSec = 12.5f,
                damageMultiplier = 2.05f,
                moveState = FighterState.SPECIAL,
                description = "Ultra-fast martial rush blending agile dodge and aerial roundhouse.",
                auraColor = Color(0xFFFFEA00),
                rangeBonus = 70f,
                isUltimate = true,
                banglaCallout = "অ্যামারেল্ড টেম্পেস্ট!"
            ),
            defenseStyle = DefenseStyle.AGILE_DODGE,
            movementStyle = MovementStyle.NIMBLE_DASH,
            energyRecoveryPerSec = 3.8f,
            moveSpeedMult = 1.18f,
            dodgeCooldownSec = 0.48f,
            jumpBoostMult = 1.12f,
            blockChipReduction = 0.35f,
            counterDamageMult = 1.40f
        ),
        "joy" to CharacterSkillSet(
            characterId = "joy",
            fightingStyleName = "Aerial Blitz Striker",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.PUNCHING, FighterState.HOOK_RIGHT),
            kickCombo = listOf(FighterState.KICKING, FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef(
                id = "joy_sky_drop",
                name = "Meteor Jump Kick",
                energyCost = 45f,
                cooldownSec = 4.6f,
                damageMultiplier = 1.26f,
                moveState = FighterState.SPECIAL,
                description = "Explosive leaping diving attack with wide reach.",
                auraColor = Color(0xFFFF6E40),
                rangeBonus = 48f,
                banglaCallout = "ফ্লাইং কিক!"
            ),
            ultimateSkill = SkillDef(
                id = "joy_blaze_assault",
                name = "Blaze Flurry",
                energyCost = 100f,
                cooldownSec = 13.0f,
                damageMultiplier = 1.98f,
                moveState = FighterState.SPECIAL,
                description = "High-velocity aerial blitz raining fiery strikes.",
                auraColor = Color(0xFFFF3D00),
                rangeBonus = 68f,
                isUltimate = true,
                banglaCallout = "ব্লেজ অ্যাসল্ট!"
            ),
            defenseStyle = DefenseStyle.COUNTER_GUARD,
            movementStyle = MovementStyle.AERIAL_LEAP,
            energyRecoveryPerSec = 3.5f,
            moveSpeedMult = 1.14f,
            dodgeCooldownSec = 0.60f,
            jumpBoostMult = 1.22f,
            blockChipReduction = 0.30f,
            counterDamageMult = 1.32f
        ),
        "nakib" to CharacterSkillSet(
            characterId = "nakib",
            fightingStyleName = "Iron Fortress Brawler",
            punchCombo = listOf(FighterState.STRONG_PUNCH, FighterState.HOOK_LEFT, FighterState.STRONG_PUNCH, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.HEAVY_KICK, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef(
                id = "nakib_tidal_hammer",
                name = "Tidal Hammer",
                energyCost = 50f,
                cooldownSec = 5.4f,
                damageMultiplier = 1.30f,
                moveState = FighterState.SPECIAL,
                description = "Heavy armor-cracking punch channeling cyan shockwaves.",
                auraColor = Color(0xFF00E5FF),
                rangeBonus = 32f,
                banglaCallout = "টাইডাল হ্যামার!"
            ),
            ultimateSkill = SkillDef(
                id = "nakib_fortress_breaker",
                name = "Fortress Breaker",
                energyCost = 100f,
                cooldownSec = 14.5f,
                damageMultiplier = 2.10f,
                moveState = FighterState.SPECIAL,
                description = "Unstoppable cyan quake strike breaking enemy guard.",
                auraColor = Color(0xFF18FFFF),
                rangeBonus = 66f,
                isUltimate = true,
                banglaCallout = "ফোর্ট্রেস ব্রেকার!"
            ),
            defenseStyle = DefenseStyle.IRON_WALL,
            movementStyle = MovementStyle.HEAVY_MARCH,
            energyRecoveryPerSec = 3.0f,
            moveSpeedMult = 0.98f,
            dodgeCooldownSec = 0.85f,
            jumpBoostMult = 0.96f,
            blockChipReduction = 0.68f,
            counterDamageMult = 1.22f
        ),
        "afifa" to CharacterSkillSet(
            characterId = "afifa",
            fightingStyleName = "Swift Viper Dancer",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.PUNCHING, FighterState.HOOK_RIGHT, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.KICKING, FighterState.ROUNDHOUSE_KICK, FighterState.FRONT_KICK),
            specialSkill = SkillDef(
                id = "afifa_starlight_rush",
                name = "Starlight Rush",
                energyCost = 40f,
                cooldownSec = 4.0f,
                damageMultiplier = 1.22f,
                moveState = FighterState.SPECIAL,
                description = "Lightning-fast dashing combo with dazzling magenta trail.",
                auraColor = Color(0xFFFF4081),
                rangeBonus = 44f,
                banglaCallout = "স্টারলাইট রাশ!"
            ),
            ultimateSkill = SkillDef(
                id = "afifa_crimson_eclipse",
                name = "Crimson Eclipse",
                energyCost = 100f,
                cooldownSec = 12.0f,
                damageMultiplier = 2.02f,
                moveState = FighterState.SPECIAL,
                description = "Dazzling acrobatic combination finisher.",
                auraColor = Color(0xFFE040FB),
                rangeBonus = 74f,
                isUltimate = true,
                banglaCallout = "ক্রিমসন এক্লিপ্স!"
            ),
            defenseStyle = DefenseStyle.ACRO_EVADE,
            movementStyle = MovementStyle.SWIFT_STEP,
            energyRecoveryPerSec = 4.0f,
            moveSpeedMult = 1.22f,
            dodgeCooldownSec = 0.45f,
            jumpBoostMult = 1.15f,
            blockChipReduction = 0.30f,
            counterDamageMult = 1.28f
        ),
        "apurba" to CharacterSkillSet(
            characterId = "apurba",
            fightingStyleName = "Sentinel Heavy Master",
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.STRONG_PUNCH),
            kickCombo = listOf(FighterState.HEAVY_KICK, FighterState.FRONT_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef(
                id = "apurba_seismic_palm",
                name = "Seismic Palm",
                energyCost = 48f,
                cooldownSec = 5.2f,
                damageMultiplier = 1.32f,
                moveState = FighterState.SPECIAL,
                description = "Grounded defensive palm blast with immense force.",
                auraColor = Color(0xFF76FF03),
                rangeBonus = 34f,
                banglaCallout = "ভূমিকম্প আঘাত!"
            ),
            ultimateSkill = SkillDef(
                id = "apurba_lime_cataclysm",
                name = "Iron Guardian Crash",
                energyCost = 100f,
                cooldownSec = 14.0f,
                damageMultiplier = 2.12f,
                moveState = FighterState.SPECIAL,
                description = "Defensive brace erupting into a staggering titan blow.",
                auraColor = Color(0xFFCCFF90),
                rangeBonus = 68f,
                isUltimate = true,
                banglaCallout = "গার্ডিয়ান ক্র্যাশ!"
            ),
            defenseStyle = DefenseStyle.IRON_WALL,
            movementStyle = MovementStyle.POWER_STRIDE,
            energyRecoveryPerSec = 3.1f,
            moveSpeedMult = 1.02f,
            dodgeCooldownSec = 0.78f,
            jumpBoostMult = 1.00f,
            blockChipReduction = 0.62f,
            counterDamageMult = 1.30f
        ),
        "shuvo" to CharacterSkillSet(
            characterId = "shuvo",
            fightingStyleName = "Dhaka Street Boxer",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.STRONG_PUNCH),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.KICKING, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef("shuvo_street_upper", "Street Upper", 45f, 4.8f, 1.18f, FighterState.SPECIAL, "Rising street-boxing uppercut surge.", Color(0xFF448AFF), 28f),
            ultimateSkill = SkillDef("shuvo_knockout_drive", "KO Drive", 100f, 13.5f, 1.90f, FighterState.SPECIAL, "Full-throttle boxing barrage.", Color(0xFF2979FF), 58f, true),
            defenseStyle = DefenseStyle.BALANCED_GUARD,
            movementStyle = MovementStyle.POWER_STRIDE,
            energyRecoveryPerSec = 3.2f, moveSpeedMult = 1.06f, dodgeCooldownSec = 0.68f, jumpBoostMult = 1.02f, blockChipReduction = 0.35f, counterDamageMult = 1.18f
        ),
        "saymon" to CharacterSkillSet(
            characterId = "saymon",
            fightingStyleName = "Green Viper Kickboxer",
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.PUNCHING, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.KICKING, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("saymon_venom_sweep", "Venom Sweep", 45f, 4.6f, 1.20f, FighterState.SPECIAL, "Whip-fast emerald kick sweep.", Color(0xFF69F0AE), 36f),
            ultimateSkill = SkillDef("saymon_jungle_fury", "Jungle Fury", 100f, 13.0f, 1.92f, FighterState.SPECIAL, "High-speed sweeping flurry.", Color(0xFF00E676), 64f, true),
            defenseStyle = DefenseStyle.AGILE_DODGE,
            movementStyle = MovementStyle.SWIFT_STEP,
            energyRecoveryPerSec = 3.4f, moveSpeedMult = 1.10f, dodgeCooldownSec = 0.58f, jumpBoostMult = 1.08f, blockChipReduction = 0.32f, counterDamageMult = 1.22f
        ),
        "anik" to CharacterSkillSet(
            characterId = "anik",
            fightingStyleName = "Shadow Hook Specialist",
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.STRONG_PUNCH, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.ROUNDHOUSE_KICK, FighterState.FRONT_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("anik_phantom_hook", "Phantom Hook", 48f, 5.0f, 1.24f, FighterState.SPECIAL, "Violet shock hook slicing through guard.", Color(0xFFE040FB), 34f),
            ultimateSkill = SkillDef("anik_void_barrage", "Void Barrage", 100f, 13.8f, 1.98f, FighterState.SPECIAL, "Relentless violet shadow finisher.", Color(0xFFD500F9), 66f, true),
            defenseStyle = DefenseStyle.COUNTER_GUARD,
            movementStyle = MovementStyle.NIMBLE_DASH,
            energyRecoveryPerSec = 3.3f, moveSpeedMult = 1.08f, dodgeCooldownSec = 0.62f, jumpBoostMult = 1.05f, blockChipReduction = 0.38f, counterDamageMult = 1.28f
        ),
        "fatema" to CharacterSkillSet(
            characterId = "fatema",
            fightingStyleName = "Crimson Crescent Fighter",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_RIGHT, FighterState.PUNCHING, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.ROUNDHOUSE_KICK, FighterState.KICKING, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef("fatema_rose_kick", "Crimson Crescent", 42f, 4.4f, 1.22f, FighterState.SPECIAL, "Sweeping crimson arc kick.", Color(0xFFFF4081), 38f),
            ultimateSkill = SkillDef("fatema_petal_storm", "Petal Storm", 100f, 12.8f, 1.96f, FighterState.SPECIAL, "Rapid acrobatic finisher storm.", Color(0xFFF50057), 66f, true),
            defenseStyle = DefenseStyle.ACRO_EVADE,
            movementStyle = MovementStyle.SWIFT_STEP,
            energyRecoveryPerSec = 3.7f, moveSpeedMult = 1.15f, dodgeCooldownSec = 0.52f, jumpBoostMult = 1.12f, blockChipReduction = 0.30f, counterDamageMult = 1.25f
        ),
        "muniya" to CharacterSkillSet(
            characterId = "muniya",
            fightingStyleName = "Aqua Counter Artist",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.COUNTERING),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.KICKING, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef("muniya_aqua_pulse", "Aqua Pulse", 42f, 4.5f, 1.20f, FighterState.SPECIAL, "Precision teal energy palm strike.", Color(0xFF64FFDA), 36f),
            ultimateSkill = SkillDef("muniya_tidal_spiral", "Tidal Spiral", 100f, 12.6f, 1.94f, FighterState.SPECIAL, "Fluid spinning counter burst.", Color(0xFF1DE9B6), 68f, true),
            defenseStyle = DefenseStyle.COUNTER_GUARD,
            movementStyle = MovementStyle.NIMBLE_DASH,
            energyRecoveryPerSec = 3.8f, moveSpeedMult = 1.13f, dodgeCooldownSec = 0.54f, jumpBoostMult = 1.09f, blockChipReduction = 0.42f, counterDamageMult = 1.38f
        ),
        "mitu" to CharacterSkillSet(
            characterId = "mitu",
            fightingStyleName = "Solar Striker",
            punchCombo = listOf(FighterState.STRONG_PUNCH, FighterState.HOOK_RIGHT, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.HEAVY_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.FRONT_KICK),
            specialSkill = SkillDef("mitu_amber_flare", "Amber Flare", 46f, 4.9f, 1.25f, FighterState.SPECIAL, "Radiant solar palm strike.", Color(0xFFFFD740), 34f),
            ultimateSkill = SkillDef("mitu_sunburst_crash", "Sunburst Crash", 100f, 13.4f, 2.00f, FighterState.SPECIAL, "Explosive golden shockwave finisher.", Color(0xFFFFAB00), 66f, true),
            defenseStyle = DefenseStyle.BALANCED_GUARD,
            movementStyle = MovementStyle.POWER_STRIDE,
            energyRecoveryPerSec = 3.5f, moveSpeedMult = 1.08f, dodgeCooldownSec = 0.62f, jumpBoostMult = 1.06f, blockChipReduction = 0.40f, counterDamageMult = 1.24f
        ),
        "edhita" to CharacterSkillSet(
            characterId = "edhita",
            fightingStyleName = "Indigo Tempest Guardian",
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.STRONG_PUNCH),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("edhita_storm_surge", "Storm Surge", 48f, 5.0f, 1.26f, FighterState.SPECIAL, "Electric indigo wave push.", Color(0xFF536DFE), 38f),
            ultimateSkill = SkillDef("edhita_indigo_thunder", "Indigo Thunder", 100f, 13.6f, 2.04f, FighterState.SPECIAL, "Cascading lightning barrage.", Color(0xFF3D5AFE), 72f, true),
            defenseStyle = DefenseStyle.IRON_WALL,
            movementStyle = MovementStyle.AERIAL_LEAP,
            energyRecoveryPerSec = 3.6f, moveSpeedMult = 1.10f, dodgeCooldownSec = 0.60f, jumpBoostMult = 1.12f, blockChipReduction = 0.50f, counterDamageMult = 1.26f
        ),
        "zara_cyber" to CharacterSkillSet(
            characterId = "zara_cyber",
            fightingStyleName = "Cyber Overdrive",
            punchCombo = listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.UPPERCUT),
            kickCombo = listOf(FighterState.ROUNDHOUSE_KICK, FighterState.FRONT_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("zara_arc_dash", "Arc Dash Slash", 42f, 4.2f, 1.32f, FighterState.SPECIAL, "Cybernetic electric dash strike.", Color(0xFF00E5FF), 48f),
            ultimateSkill = SkillDef("zara_hyper_rail", "Hyper Rail Burst", 100f, 12.0f, 2.18f, FighterState.SPECIAL, "Overclocked cyan plasma surge.", Color(0xFF18FFFF), 80f, true),
            defenseStyle = DefenseStyle.AGILE_DODGE,
            movementStyle = MovementStyle.NIMBLE_DASH,
            energyRecoveryPerSec = 4.2f, moveSpeedMult = 1.24f, dodgeCooldownSec = 0.44f, jumpBoostMult = 1.16f, blockChipReduction = 0.42f, counterDamageMult = 1.35f
        ),
        "tariq_champion" to CharacterSkillSet(
            characterId = "tariq_champion",
            fightingStyleName = "Dhaka Grand Champion",
            punchCombo = listOf(FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT),
            kickCombo = listOf(FighterState.HEAVY_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("tariq_crown_breaker", "Crown Breaker", 48f, 4.8f, 1.36f, FighterState.SPECIAL, "Champion's roaring gold uppercut.", Color(0xFFFFD700), 40f),
            ultimateSkill = SkillDef("tariq_bengal_titan", "Bengal Titan Wrath", 100f, 13.5f, 2.22f, FighterState.SPECIAL, "Earth-shaking champion combo.", Color(0xFFFFC400), 76f, true),
            defenseStyle = DefenseStyle.IRON_WALL,
            movementStyle = MovementStyle.POWER_STRIDE,
            energyRecoveryPerSec = 3.6f, moveSpeedMult = 1.10f, dodgeCooldownSec = 0.64f, jumpBoostMult = 1.08f, blockChipReduction = 0.60f, counterDamageMult = 1.35f
        ),
        "vex_rebel_alien" to CharacterSkillSet(
            characterId = "vex_rebel_alien",
            fightingStyleName = "Xenon Plasma Striker",
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.UPPERCUT, FighterState.HOOK_RIGHT),
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef("vex_plasma_lance", "Plasma Lance", 44f, 4.5f, 1.38f, FighterState.SPECIAL, "Long-range alien plasma beam slice.", Color(0xFF69F0AE), 62f, banglaCallout = "প্লাজমা বিম!"),
            ultimateSkill = SkillDef("vex_supernova_rift", "Supernova Rift", 100f, 13.0f, 2.26f, FighterState.SPECIAL, "Warps space with a glowing alien detonation.", Color(0xFF00E5FF), 88f, true, banglaCallout = "সুপারনোভা!"),
            defenseStyle = DefenseStyle.PHASE_SHIELD,
            movementStyle = MovementStyle.ALIEN_BLINK,
            energyRecoveryPerSec = 4.1f, moveSpeedMult = 1.20f, dodgeCooldownSec = 0.46f, jumpBoostMult = 1.18f, blockChipReduction = 0.55f, counterDamageMult = 1.36f
        )
    )

    fun forFighter(fighter: Fighter): CharacterSkillSet {
        perCharacter[fighter.id]?.let { return it }

        // Species & Archetype unique combat skill kits for all 300-level enemies
        return when (fighter.species) {
            EnemySpecies.ALIEN -> alienSkillSetFor(fighter)
            EnemySpecies.CREATURE -> creatureSkillSetFor(fighter)
            EnemySpecies.HUMAN -> humanArchetypeSkillSetFor(fighter)
        }
    }

    private fun alienSkillSetFor(fighter: Fighter): CharacterSkillSet {
        val isAgile = fighter.archetype == EnemyArchetype.ALIEN_SCOUT || fighter.archetype == EnemyArchetype.ALIEN_ASSASSIN
        val isHeavy = fighter.archetype == EnemyArchetype.ALIEN_BRUTE || fighter.archetype == EnemyArchetype.ALIEN_OVERLORD
        val aura = fighter.glowColor
        return CharacterSkillSet(
            characterId = fighter.id,
            fightingStyleName = when (fighter.archetype) {
                EnemyArchetype.ALIEN_ASSASSIN -> "Void Blink Blade"
                EnemyArchetype.ALIEN_BRUTE -> "Graviton Crusher"
                EnemyArchetype.ALIEN_COMMANDER -> "Fleet Beam Tactician"
                EnemyArchetype.ALIEN_OVERLORD -> "Omega Plasma Overlord"
                EnemyArchetype.ALIEN_SCOUT -> "Xenon Dart Skirmisher"
                else -> "Exo-Plasma Warrior"
            },
            punchCombo = if (isHeavy) {
                listOf(FighterState.STRONG_PUNCH, FighterState.HOOK_RIGHT, FighterState.UPPERCUT)
            } else {
                listOf(FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT, FighterState.UPPERCUT)
            },
            kickCombo = listOf(FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK),
            specialSkill = SkillDef(
                id = "${fighter.id}_plasma_ray",
                name = if (isHeavy) "Gravity Slam" else "Plasma Beam",
                energyCost = 45f,
                cooldownSec = if (isAgile) 4.4f else 5.2f,
                damageMultiplier = if (fighter.isBoss) 1.40f else 1.24f,
                moveState = FighterState.SPECIAL,
                description = "Extraterrestrial plasma energy surge.",
                auraColor = aura,
                rangeBonus = 68f,
                banglaCallout = "এলিয়েন লেজার!"
            ),
            ultimateSkill = SkillDef(
                id = "${fighter.id}_star_collapse",
                name = "Orbital Collapse",
                energyCost = 100f,
                cooldownSec = 14.0f,
                damageMultiplier = 1.95f,
                moveState = FighterState.SPECIAL,
                description = "Alien orbital blast wave.",
                auraColor = aura,
                rangeBonus = 86f,
                isUltimate = true
            ),
            defenseStyle = DefenseStyle.PHASE_SHIELD,
            movementStyle = MovementStyle.ALIEN_BLINK,
            energyRecoveryPerSec = if (fighter.isBoss) 4.0f else 3.2f,
            moveSpeedMult = if (isAgile) 1.22f else if (isHeavy) 0.96f else 1.08f,
            dodgeCooldownSec = if (isAgile) 0.45f else 0.72f,
            jumpBoostMult = 1.15f,
            blockChipReduction = 0.50f,
            counterDamageMult = 1.26f
        )
    }

    private fun creatureSkillSetFor(fighter: Fighter): CharacterSkillSet {
        val isFinalBoss = fighter.archetype == EnemyArchetype.CREATURE_FINAL_BOSS
        val isFire = fighter.archetype == EnemyArchetype.CREATURE_FIRE
        val isIce = fighter.archetype == EnemyArchetype.CREATURE_ICE
        val isWinged = fighter.archetype == EnemyArchetype.CREATURE_FLYING || isFinalBoss
        val aura = fighter.glowColor
        return CharacterSkillSet(
            characterId = fighter.id,
            fightingStyleName = when (fighter.archetype) {
                EnemyArchetype.CREATURE_FIRE -> "Magma Claw Fury"
                EnemyArchetype.CREATURE_ICE -> "Glacial Fang Shatter"
                EnemyArchetype.CREATURE_FLYING -> "Sky Razor Swoop"
                EnemyArchetype.CREATURE_QUADRUPED -> "Apex Predator Pounce"
                EnemyArchetype.CREATURE_SHADOW -> "Nightmare Phase Stalker"
                EnemyArchetype.CREATURE_FINAL_BOSS -> "Abyssal Dragon Cataclysm"
                else -> "Primal Monster Maul"
            },
            punchCombo = listOf(FighterState.HOOK_LEFT, FighterState.STRONG_PUNCH, FighterState.HOOK_RIGHT),
            kickCombo = listOf(FighterState.HEAVY_KICK, FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK),
            specialSkill = SkillDef(
                id = "${fighter.id}_beast_breath",
                name = when {
                    isFinalBoss -> "Abyssal Hellfire"
                    isFire -> "Lava Breath"
                    isIce -> "Frost Shatter"
                    isWinged -> "Sonic Wing Gust"
                    else -> "Primal Roar Slam"
                },
                energyCost = 45f,
                cooldownSec = if (isFinalBoss) 4.2f else 5.4f,
                damageMultiplier = if (isFinalBoss) 1.52f else 1.28f,
                moveState = FighterState.SPECIAL,
                description = "Savage non-human creature signature assault.",
                auraColor = aura,
                rangeBonus = if (isWinged || isFire || isIce) 72f else 48f,
                banglaCallout = "দানব গর্জন!"
            ),
            ultimateSkill = SkillDef(
                id = "${fighter.id}_extinction",
                name = "Extinction Roar",
                energyCost = 100f,
                cooldownSec = 14.5f,
                damageMultiplier = if (isFinalBoss) 2.25f else 2.0f,
                moveState = FighterState.SPECIAL,
                description = "Earth-trembling beast cataclysm.",
                auraColor = aura,
                rangeBonus = 92f,
                isUltimate = true
            ),
            defenseStyle = DefenseStyle.HIDE_ARMOR,
            movementStyle = MovementStyle.BEAST_POUNCE,
            energyRecoveryPerSec = if (isFinalBoss) 4.5f else 3.0f,
            moveSpeedMult = if (fighter.archetype == EnemyArchetype.CREATURE_QUADRUPED || fighter.archetype == EnemyArchetype.CREATURE_SHADOW) 1.20f else 1.0f,
            dodgeCooldownSec = 0.72f,
            jumpBoostMult = if (isWinged) 1.25f else 1.08f,
            blockChipReduction = 0.56f,
            counterDamageMult = 1.28f
        )
    }

    private fun humanArchetypeSkillSetFor(fighter: Fighter): CharacterSkillSet {
        return when (fighter.archetype) {
            EnemyArchetype.DEFENSIVE_FIGHTER, EnemyArchetype.ELITE_GUARD -> CharacterSkillSet(
                fighter.id, "Tactical Iron Guard",
                listOf(FighterState.STRONG_PUNCH, FighterState.HOOK_LEFT, FighterState.UPPERCUT),
                listOf(FighterState.FRONT_KICK, FighterState.HEAVY_KICK),
                SkillDef("${fighter.id}_shield_bash", "Shield Bash", 50f, 5.5f, 1.18f, FighterState.SPECIAL, "Heavy counter bash.", fighter.accentColor, 28f),
                SkillDef("${fighter.id}_iron_crush", "Iron Crush", 100f, 14f, 1.85f, FighterState.SPECIAL, "Armored guard break.", fighter.accentColor, 55f, true),
                DefenseStyle.IRON_WALL, MovementStyle.HEAVY_MARCH, 2.9f, 0.96f, 0.85f, 0.95f, 0.65f, 1.32f
            )
            EnemyArchetype.FAST_ATTACKER -> CharacterSkillSet(
                fighter.id, "Rapid Blitz",
                listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT),
                listOf(FighterState.KICKING, FighterState.ROUNDHOUSE_KICK),
                SkillDef("${fighter.id}_flash_combo", "Flash Combo", 42f, 4.4f, 1.20f, FighterState.SPECIAL, "Fast darting strike.", fighter.accentColor, 40f),
                SkillDef("${fighter.id}_blur_fury", "Blur Fury", 100f, 12.5f, 1.90f, FighterState.SPECIAL, "Lightning multi-hit burst.", fighter.accentColor, 65f, true),
                DefenseStyle.AGILE_DODGE, MovementStyle.SWIFT_STEP, 3.6f, 1.18f, 0.50f, 1.10f, 0.28f, 1.25f
            )
            else -> CharacterSkillSet(
                fighter.id, "Balanced Street Combat",
                listOf(FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.UPPERCUT),
                listOf(FighterState.KICKING, FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK),
                SkillDef("${fighter.id}_power_surge", "Power Surge", 48f, 5.2f, 1.16f, FighterState.SPECIAL, "Focused power strike.", fighter.accentColor, 30f),
                SkillDef("${fighter.id}_champion_burst", "Champion Burst", 100f, 13.5f, 1.82f, FighterState.SPECIAL, "Full-power finisher.", fighter.accentColor, 58f, true),
                DefenseStyle.BALANCED_GUARD, MovementStyle.POWER_STRIDE, 3.0f, 1.0f, 0.72f, 1.0f, 0.35f, 1.20f
            )
        }
    }
}
