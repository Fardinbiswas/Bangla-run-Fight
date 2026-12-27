package com.example.friendsfight.game

import androidx.compose.ui.graphics.Color

enum class FighterState {
    IDLE,
    WALKING,
    JUMPING,
    DUCKING,
    PUNCHING,
    STRONG_PUNCH,
    UPPERCUT,
    HOOK_LEFT,
    HOOK_RIGHT,
    KNIFE_SLASH,
    STICK_SWING,
    SWORD_SLASH,
    DUAL_SLASH,
    SPEAR_THRUST,
    STAFF_SPIN,
    HAMMER_SLAM,
    CHAIN_SPIN,
    HEAVY_WEAPON_SWING,
    KICKING,
    FRONT_KICK,
    ROUNDHOUSE_KICK,
    HEAVY_KICK,
    BLOCKING,
    DODGING,
    COUNTERING,
    SPECIAL,
    HURT,
    STAGGERED,
    RECOVERING,
    KO,
    VICTORY
}

enum class EnemySpecies {
    HUMAN,
    ALIEN,
    CREATURE
}

enum class EnemyArchetype {
    STREET_FIGHTER,
    MARTIAL_ARTIST,
    POWER_WARRIOR,
    ELITE_GUARD,
    HEAVY_FIGHTER,
    FAST_ATTACKER,
    DEFENSIVE_FIGHTER,
    BOSS_FIGHTER,
    ALIEN_SCOUT,
    ALIEN_WARRIOR,
    ALIEN_BRUTE,
    ALIEN_ASSASSIN,
    ALIEN_COMMANDER,
    ALIEN_OVERLORD,
    CREATURE_ARMORED_BEAST,
    CREATURE_MUTATED_MONSTER,
    CREATURE_SHADOW,
    CREATURE_REPTILIAN,
    CREATURE_QUADRUPED,
    CREATURE_FLYING,
    CREATURE_FIRE,
    CREATURE_ICE,
    CREATURE_FINAL_BOSS,
    // Expanded enemy & villain archetypes
    ZOMBIE_FAST,
    ZOMBIE_HEAVY,
    ZOMBIE_ARMORED,
    ROBOT_WARRIOR,
    ROBOT_ADVANCED,
    MUTANT_GIANT,
    VILLAIN_ARMORED,
    VILLAIN_JESTER,
    VILLAIN_MECH_GENIUS,
    VILLAIN_ELECTRIC,
    VILLAIN_SHADOW_ASSASSIN,
    MINI_BOSS
}

enum class BodyBuild(val widthScale: Float, val heightScale: Float) {
    SLIM(0.90f, 0.98f),
    NORMAL(1.0f, 1.0f),
    ATHLETIC(1.08f, 1.03f),
    HEAVY(1.24f, 1.08f),
    GIANT(1.40f, 1.22f)
}

enum class ArenaTheme(val displayName: String, val worldNumber: Int = 1) {
    // World 1 (Levels 1–50): Human Fighters — Bangladeshi Urban Street Fighting
    CITY_ARENA("Dhaka Championship Arena", 1),
    DHAKA_STREET("Dhaka Sunset Harbor", 1),
    ROOFTOP("Skyline Rooftop Arena", 1),
    WAREHOUSE("Industrial Warehouse", 1),
    UNDERGROUND("Underground Fight Pit", 1),

    // World 2 (Levels 51–100): Elite Warriors — Disciplined Combat Compounds
    DOJO_FACILITY("Elite Martial Dojo", 2),
    WARRIOR_HQ("Warrior Command HQ", 2),
    MODERN_STADIUM("Grand Combat Stadium", 2),
    MILITARY_COMPOUND("Military Compound", 2),
    FACTORY("High-Tech Factory Arena", 2),

    // World 3 (Levels 101–150): Alien Invaders — Extraterrestrial Warzones
    INVADED_CITY("Alien-Invaded City", 3),
    DESERT("Desert Crash Crater", 3),
    ALIEN_BASE("Futuristic Alien Base", 3),
    ALIEN_LAB("Alien Bio-Laboratory", 3),
    ALIEN_SPACESHIP("Alien Warship Deck", 3),

    // World 4 (Levels 151–200): Dangerous Creatures — Dark Primal Habitats
    DARK_FOREST("Dense Dark Jungle", 4),
    ANCIENT_TEMPLE("Ancient Jungle Ruins", 4),
    UNDERGROUND_CAVE("Crystal Creature Cave", 4),
    TOXIC_SWAMP("Dangerous Misty Swamp", 4),
    DARK_MONSTER_ARENA("Dark Monster Habitat", 4),

    // World 5 (Levels 201–250): Alien & Monster Legion — War-Torn Territories
    ALIEN_FORTRESS("Alien War Fortress", 5),
    LAVA_BATTLEFIELD("Volcanic Monster Territory", 5),
    BIOMECH_CITY("Biomechanical City", 5),
    CORRUPTED_ZONE("Corrupted Battleground", 5),
    ALIEN_PLANET("Xenon Legion Planet", 5),

    // World 6 (Levels 251–300): Ultimate Bosses — Endgame Cosmic Dimensions
    COSMIC_ARENA("Cosmic Starfield Arena", 6),
    FLOATING_FORTRESS("Sky Floating Fortress", 6),
    DIMENSIONAL_RIFT("Dimensional Rift", 6),
    FROZEN_BATTLEFIELD("Glacial Boss Citadel", 6),
    FINAL_BOSS_ARENA("Omega Final Citadel", 6)
}

/**
 * Configurable combat health and damage balance parameters for Fighting Mode.
 */
object CombatBalanceConfig {
    var heroBaseMaxHp: Float = 300f
    var fardinHeroMaxHp: Float = 320f
    var normalEnemyMaxHp: Float = 300f
    var strongEnemyMaxHp: Float = 450f
    var alienWarriorMaxHp: Float = 500f
    var creatureMaxHp: Float = 600f
    var bossMaxHp: Float = 700f
    var majorBossMinHp: Float = 900f

    var normalPunchDamage: Float = 5f
    var heavyPunchDamage: Float = 9f
    var uppercutDamage: Float = 11f
    var hookDamage: Float = 8f
    var normalKickDamage: Float = 8f
    var frontKickDamage: Float = 7f
    var roundhouseKickDamage: Float = 11f
    var heavyKickDamage: Float = 12f
    var counterDamage: Float = 13f
    var specialAttackDamage: Float = 20f
}

data class Fighter(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    var x: Float,
    var y: Float,
    var velocityX: Float = 0f,
    var velocityY: Float = 0f,
    var state: FighterState = FighterState.IDLE,
    var health: Float = CombatBalanceConfig.heroBaseMaxHp,
    var maxHealth: Float = CombatBalanceConfig.heroBaseMaxHp,
    var energy: Float = 0f, // 0 to 100
    var maxEnergy: Float = 100f,
    var attackPower: Float = 10f,
    var defense: Float = 0f,
    var facingRight: Boolean = true,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val skinTone: Color = Color(0xFFFFCC80),
    val hairColor: Color = Color(0xFF212121),
    val hairStyle: String = "short",
    val shirtColor: Color = primaryColor,
    val pantsColor: Color = secondaryColor,
    val scaleFactor: Float = 2.8f,
    val clothingStyle: String = "default",
    val specialDamageMultiplier: Float = 1.0f,
    var actionTimer: Int = 0, // frames remaining in current action
    var hasAppliedHitThisAttack: Boolean = false, // Ensures single-hit damage per attack animation cycle
    var aiDifficulty: Float = 0.5f, // 0.1 (easy) to 1.0 (hard)
    val species: EnemySpecies = EnemySpecies.HUMAN,
    val archetype: EnemyArchetype = EnemyArchetype.STREET_FIGHTER,
    val bodyBuild: BodyBuild = BodyBuild.NORMAL,
    val fightingStyle: String = "balanced",
    val isBoss: Boolean = false,
    val specialTitle: String = "",
    val glowColor: Color = accentColor,
    val equippedWeaponId: String? = null,
    val equippedWeaponLevel: Int = 0,
) {
    val currentHealth: Float get() = health.coerceIn(0f, maxHealth)
}

val defaultVillains = listOf(
    Fighter(
        id = "fardin",
        name = "Fardin",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.bossMaxHp,
        maxHealth = CombatBalanceConfig.bossMaxHp,
        attackPower = 13.5f,
        defense = 3.0f,
        primaryColor = Color(0xFF17171A),
        secondaryColor = Color(0xFFF0EFEA),
        accentColor = Color(0xFF5C3B2E),
        skinTone = Color(0xFFD9A37E),
        hairColor = Color(0xFF101012),
        hairStyle = "curly_textured",
        shirtColor = Color(0xFF17171A),
        pantsColor = Color(0xFFF0EFEA),
        scaleFactor = 3.05f,
        clothingStyle = "fardin_polo_pullover",
        specialDamageMultiplier = 1.25f,
        aiDifficulty = 0.92f
    ),
    Fighter(
        id = "shuvo",
        name = "Shuvo",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.normalEnemyMaxHp,
        maxHealth = CombatBalanceConfig.normalEnemyMaxHp,
        attackPower = 9.5f,
        defense = 0f,
        primaryColor = Color(0xFF1976D2),
        secondaryColor = Color(0xFF2E7D32),
        accentColor = Color(0xFFFF5252),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF1A1A1A),
        hairStyle = "fade",
        shirtColor = Color(0xFF1976D2),
        pantsColor = Color(0xFF2E7D32),
        scaleFactor = 2.8f,
        clothingStyle = "shuvo",
        aiDifficulty = 0.45f
    ),
    Fighter(
        id = "saymon",
        name = "Saymon",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.normalEnemyMaxHp,
        maxHealth = CombatBalanceConfig.normalEnemyMaxHp,
        attackPower = 10f,
        defense = 0.5f,
        primaryColor = Color(0xFF388E3C),
        secondaryColor = Color(0xFF424242),
        accentColor = Color(0xFF69F0AE),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF4E342E),
        hairStyle = "buzz",
        shirtColor = Color(0xFF388E3C),
        pantsColor = Color(0xFF424242),
        scaleFactor = 2.8f,
        clothingStyle = "saymon",
        aiDifficulty = 0.52f
    ),
    Fighter(
        id = "anik",
        name = "Anik",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.strongEnemyMaxHp,
        maxHealth = CombatBalanceConfig.strongEnemyMaxHp,
        attackPower = 10.5f,
        defense = 1f,
        primaryColor = Color(0xFF7B1FA2),
        secondaryColor = Color(0xFF111111),
        accentColor = Color(0xFFE040FB),
        skinTone = Color(0xFFE0AC69),
        hairColor = Color(0xFF212121),
        hairStyle = "long",
        shirtColor = Color(0xFF7B1FA2),
        pantsColor = Color(0xFF111111),
        scaleFactor = 2.8f,
        clothingStyle = "anik",
        aiDifficulty = 0.58f
    ),
    Fighter(
        id = "fatema",
        name = "Fatema",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.normalEnemyMaxHp,
        maxHealth = CombatBalanceConfig.normalEnemyMaxHp,
        attackPower = 10.5f,
        defense = 1f,
        primaryColor = Color(0xFFC2185B),
        secondaryColor = Color(0xFF880E4F),
        accentColor = Color(0xFFFF4081),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF3E2723),
        hairStyle = "ponytail",
        shirtColor = Color(0xFFC2185B),
        pantsColor = Color(0xFF880E4F),
        scaleFactor = 2.8f,
        clothingStyle = "fatema",
        aiDifficulty = 0.62f
    ),
    Fighter(
        id = "muniya",
        name = "Muniya",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.normalEnemyMaxHp,
        maxHealth = CombatBalanceConfig.normalEnemyMaxHp,
        attackPower = 11f,
        defense = 1f,
        primaryColor = Color(0xFF00796B),
        secondaryColor = Color(0xFF004D40),
        accentColor = Color(0xFF64FFDA),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF212121),
        hairStyle = "bob",
        shirtColor = Color(0xFF00796B),
        pantsColor = Color(0xFF004D40),
        scaleFactor = 2.8f,
        clothingStyle = "muniya",
        aiDifficulty = 0.66f
    ),
    Fighter(
        id = "mitu",
        name = "Mitu",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.strongEnemyMaxHp,
        maxHealth = CombatBalanceConfig.strongEnemyMaxHp,
        attackPower = 11f,
        defense = 1.5f,
        primaryColor = Color(0xFFF57C00),
        secondaryColor = Color(0xFFE65100),
        accentColor = Color(0xFFFFD740),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF5D4037),
        hairStyle = "curly",
        shirtColor = Color(0xFFF57C00),
        pantsColor = Color(0xFFE65100),
        scaleFactor = 2.8f,
        clothingStyle = "mitu",
        aiDifficulty = 0.70f
    ),
    Fighter(
        id = "edhita",
        name = "Edhita",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.strongEnemyMaxHp,
        maxHealth = CombatBalanceConfig.strongEnemyMaxHp,
        attackPower = 11.5f,
        defense = 1.5f,
        primaryColor = Color(0xFF303F9F),
        secondaryColor = Color(0xFF1A237E),
        accentColor = Color(0xFF536DFE),
        skinTone = Color(0xFFE0AC69),
        hairColor = Color(0xFF1A1A1A),
        hairStyle = "braids",
        shirtColor = Color(0xFF303F9F),
        pantsColor = Color(0xFF1A237E),
        scaleFactor = 2.8f,
        clothingStyle = "edhita",
        aiDifficulty = 0.74f
    ),
    Fighter(
        id = "joy",
        name = "Joy",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = CombatBalanceConfig.strongEnemyMaxHp,
        maxHealth = CombatBalanceConfig.strongEnemyMaxHp,
        attackPower = 12f,
        defense = 2f,
        primaryColor = Color(0xFFE64A19),
        secondaryColor = Color(0xFFBF360C),
        accentColor = Color(0xFFFF6E40),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF212121),
        hairStyle = "undercut",
        shirtColor = Color(0xFFE64A19),
        pantsColor = Color(0xFFBF360C),
        scaleFactor = 2.8f,
        clothingStyle = "joy",
        aiDifficulty = 0.78f
    )
)

fun createFardin(startX: Float = 360f): Fighter {
    return Fighter(
        id = "fardin",
        name = "Fardin",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFF17171A),
        secondaryColor = Color(0xFFF0EFEA),
        accentColor = Color(0xFF5C3B2E),
        skinTone = Color(0xFFD9A37E),
        hairColor = Color(0xFF101012),
        hairStyle = "curly_textured",
        shirtColor = Color(0xFF17171A),
        pantsColor = Color(0xFFF0EFEA),
        scaleFactor = 3.0f,
        clothingStyle = "fardin_polo_pullover",
        attackPower = 11.5f,
        defense = 2f,
        specialDamageMultiplier = 1.20f,
        health = CombatBalanceConfig.fardinHeroMaxHp,
        maxHealth = CombatBalanceConfig.fardinHeroMaxHp
    )
}

fun createRiya(startX: Float = 360f): Fighter {
    return Fighter(
        id = "riya",
        name = "Riya",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFFFD700),
        secondaryColor = Color(0xFF4A251B),
        accentColor = Color(0xFF009C3B),
        skinTone = Color(0xFFDC9674),
        hairColor = Color(0xFF1A1616),
        hairStyle = "ponytail_headband",
        shirtColor = Color(0xFFFFD700),
        pantsColor = Color(0xFF4A251B),
        scaleFactor = 2.8f,
        clothingStyle = "riya_brazil",
        attackPower = 10f,
        defense = 0.5f,
        health = CombatBalanceConfig.heroBaseMaxHp,
        maxHealth = CombatBalanceConfig.heroBaseMaxHp
    )
}

fun createNakib(startX: Float = 360f): Fighter {
    return Fighter(
        id = "nakib",
        name = "Nakib",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFF1E3A8A),
        secondaryColor = Color(0xFF111827),
        accentColor = Color(0xFF06B6D4),
        skinTone = Color(0xFFFFD180),
        hairColor = Color(0xFF111827),
        hairStyle = "fade",
        shirtColor = Color(0xFF1E3A8A),
        pantsColor = Color(0xFF111827),
        scaleFactor = 2.85f,
        clothingStyle = "nakib",
        attackPower = 10.5f,
        defense = 1f,
        health = CombatBalanceConfig.heroBaseMaxHp,
        maxHealth = CombatBalanceConfig.heroBaseMaxHp
    )
}

fun createAfifa(startX: Float = 360f): Fighter {
    return Fighter(
        id = "afifa",
        name = "Afifa",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFBE185D),
        secondaryColor = Color(0xFF4C1D95),
        accentColor = Color(0xFFFFD700),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF1F2937),
        hairStyle = "ponytail",
        shirtColor = Color(0xFFBE185D),
        pantsColor = Color(0xFF4C1D95),
        scaleFactor = 2.8f,
        clothingStyle = "afifa",
        attackPower = 10.2f,
        defense = 0.5f,
        health = CombatBalanceConfig.heroBaseMaxHp,
        maxHealth = CombatBalanceConfig.heroBaseMaxHp
    )
}

fun createApurba(startX: Float = 360f): Fighter {
    return Fighter(
        id = "apurba",
        name = "Apurba",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFEA580C),
        secondaryColor = Color(0xFF18181B),
        accentColor = Color(0xFF84CC16),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF27272A),
        hairStyle = "undercut",
        shirtColor = Color(0xFFEA580C),
        pantsColor = Color(0xFF18181B),
        scaleFactor = 2.85f,
        clothingStyle = "apurba",
        attackPower = 10.8f,
        defense = 1f,
        health = CombatBalanceConfig.heroBaseMaxHp,
        maxHealth = CombatBalanceConfig.heroBaseMaxHp
    )
}

fun getAllPlayableCharacters(): List<Fighter> {
    val playableList = listOf(
        createFardin(0f),
        createRiya(0f),
        createNakib(0f),
        createAfifa(0f),
        createApurba(0f)
    )
    val remainingVillains = defaultVillains.filter { it.id != "fardin" }
    return playableList + remainingVillains
}
