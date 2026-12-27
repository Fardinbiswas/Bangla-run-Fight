package com.example.friendsfight.game

import androidx.compose.ui.graphics.Color

/**
 * Rich opponent and bonus hero roster powering the 300-level 6-chapter campaign:
 * - Distinct Human archetypes (street, martial artist, warrior, elite guard, heavy, fast, defensive, boss)
 * - 6 Alien types (Scout, Warrior, Brute, Assassin, Commander, Overlord)
 * - 9 Fantasy Creature types (Armored Beast, Mutated Monster, Shadow, Reptilian, Quadruped, Flying, Fire, Ice, Final Boss)
 */
object EnemyRoster300 {

    val chapter1HumanEnemies: List<Fighter> = listOf(
        Fighter(
            id = "human_street_rafi",
            name = "Rafi (Street Brawler)",
            isPlayer = false, x = 640f, y = 0f,
            health = 300f, maxHealth = 300f, attackPower = 8.8f, defense = 0.2f,
            primaryColor = Color(0xFFB71C1C), secondaryColor = Color(0xFF212121), accentColor = Color(0xFFFFCA28),
            skinTone = Color(0xFFE0AC69), hairColor = Color(0xFF1A1A1A), hairStyle = "undercut",
            scaleFactor = 2.82f, clothingStyle = "street_vest",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.STREET_FIGHTER,
            bodyBuild = BodyBuild.NORMAL, fightingStyle = "brawler"
        ),
        Fighter(
            id = "human_fast_tamim",
            name = "Tamim (Shadow Striker)",
            isPlayer = false, x = 640f, y = 0f,
            health = 300f, maxHealth = 300f, attackPower = 9.4f, defense = 0.4f,
            primaryColor = Color(0xFF00838F), secondaryColor = Color(0xFF1C2430), accentColor = Color(0xFF18FFFF),
            skinTone = Color(0xFFF5D0A9), hairColor = Color(0xFF212121), hairStyle = "fade",
            scaleFactor = 2.78f, clothingStyle = "agile_track",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.FAST_ATTACKER,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "speed_combo"
        ),
        Fighter(
            id = "human_martial_karim",
            name = "Karim (Master Martial Artist)",
            isPlayer = false, x = 640f, y = 0f,
            health = 320f, maxHealth = 320f, attackPower = 9.8f, defense = 0.8f,
            primaryColor = Color(0xFFECEFF1), secondaryColor = Color(0xFF263238), accentColor = Color(0xFFD32F2F),
            skinTone = Color(0xFFD69E7A), hairColor = Color(0xFF111111), hairStyle = "topknot",
            scaleFactor = 2.85f, clothingStyle = "martial_gi",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.MARTIAL_ARTIST,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "karate_kicks"
        ),
        Fighter(
            id = "human_def_nabil",
            name = "Nabil (Iron Wall)",
            isPlayer = false, x = 640f, y = 0f,
            health = 350f, maxHealth = 350f, attackPower = 9.2f, defense = 1.6f,
            primaryColor = Color(0xFF37474F), secondaryColor = Color(0xFF102027), accentColor = Color(0xFF90CAF9),
            skinTone = Color(0xFFC68642), hairColor = Color(0xFF1A1A1A), hairStyle = "buzz",
            scaleFactor = 2.92f, clothingStyle = "armored_vest",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.DEFENSIVE_FIGHTER,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "counter_guard"
        ),
        Fighter(
            id = "human_martial_sadia",
            name = "Sadia (Kickboxer)",
            isPlayer = false, x = 640f, y = 0f,
            health = 310f, maxHealth = 310f, attackPower = 9.9f, defense = 0.7f,
            primaryColor = Color(0xFFAD1457), secondaryColor = Color(0xFF212121), accentColor = Color(0xFFFFD54F),
            skinTone = Color(0xFFFFCC80), hairColor = Color(0xFF2C1B18), hairStyle = "ponytail",
            scaleFactor = 2.78f, clothingStyle = "kickboxer",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.MARTIAL_ARTIST,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "roundhouse_specialist"
        ),
        Fighter(
            id = "human_heavy_babul",
            name = "Babul (Heavy Crusher)",
            isPlayer = false, x = 640f, y = 0f,
            health = 390f, maxHealth = 390f, attackPower = 10.6f, defense = 1.4f,
            primaryColor = Color(0xFF4E342E), secondaryColor = Color(0xFF1B1B1B), accentColor = Color(0xFFFF7043),
            skinTone = Color(0xFFD69E7A), hairColor = Color(0xFF1A1A1A), hairStyle = "short",
            scaleFactor = 3.02f, clothingStyle = "heavy_brawler",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.HEAVY_FIGHTER,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "heavy_hooks"
        )
    )

    val chapter2EliteHumanEnemies: List<Fighter> = listOf(
        Fighter(
            id = "elite_guard_zafor",
            name = "Zafor (Elite Guard)",
            isPlayer = false, x = 640f, y = 0f,
            health = 450f, maxHealth = 450f, attackPower = 11.0f, defense = 1.8f,
            primaryColor = Color(0xFF1A237E), secondaryColor = Color(0xFF0D1333), accentColor = Color(0xFFFFD700),
            skinTone = Color(0xFFD69E7A), hairColor = Color(0xFF111111), hairStyle = "buzz",
            scaleFactor = 2.95f, clothingStyle = "elite_guard",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.ELITE_GUARD,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "tactical_guard"
        ),
        Fighter(
            id = "elite_warrior_arafat",
            name = "Arafat (Blade Fist)",
            isPlayer = false, x = 640f, y = 0f,
            health = 450f, maxHealth = 450f, attackPower = 11.6f, defense = 1.4f,
            primaryColor = Color(0xFF880E4F), secondaryColor = Color(0xFF111111), accentColor = Color(0xFFFF4081),
            skinTone = Color(0xFFE0AC69), hairColor = Color(0xFF1A1A1A), hairStyle = "long",
            scaleFactor = 2.90f, clothingStyle = "power_warrior",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.POWER_WARRIOR,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "uppercut_rush"
        ),
        Fighter(
            id = "elite_fast_mehedi",
            name = "Mehedi (Viper Strikes)",
            isPlayer = false, x = 640f, y = 0f,
            health = 430f, maxHealth = 430f, attackPower = 11.4f, defense = 1.2f,
            primaryColor = Color(0xFF1B5E20), secondaryColor = Color(0xFF121212), accentColor = Color(0xFF69F0AE),
            skinTone = Color(0xFFF5D0A9), hairColor = Color(0xFF212121), hairStyle = "undercut",
            scaleFactor = 2.84f, clothingStyle = "ninja_street",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.FAST_ATTACKER,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "speed_combo"
        ),
        Fighter(
            id = "elite_heavy_kader",
            name = "Kader (Steel Titan)",
            isPlayer = false, x = 640f, y = 0f,
            health = 500f, maxHealth = 500f, attackPower = 12.2f, defense = 2.4f,
            primaryColor = Color(0xFF424242), secondaryColor = Color(0xFF212121), accentColor = Color(0xFFFFAB00),
            skinTone = Color(0xFFC68642), hairColor = Color(0xFF111111), hairStyle = "fade",
            scaleFactor = 3.08f, clothingStyle = "armored_titan",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.HEAVY_FIGHTER,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "heavy_hooks"
        ),
        Fighter(
            id = "elite_def_tania",
            name = "Tania (Valkyrie Guard)",
            isPlayer = false, x = 640f, y = 0f,
            health = 460f, maxHealth = 460f, attackPower = 11.2f, defense = 2.1f,
            primaryColor = Color(0xFF00695C), secondaryColor = Color(0xFF111827), accentColor = Color(0xFF64FFDA),
            skinTone = Color(0xFFFFCC80), hairColor = Color(0xFF212121), hairStyle = "braids",
            scaleFactor = 2.84f, clothingStyle = "elite_guard",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.DEFENSIVE_FIGHTER,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "counter_guard"
        )
    )

    val alienEnemies: List<Fighter> = listOf(
        Fighter(
            id = "alien_scout_x1",
            name = "Xenon Scout",
            isPlayer = false, x = 640f, y = 0f,
            health = 470f, maxHealth = 470f, attackPower = 11.8f, defense = 1.4f,
            primaryColor = Color(0xFF00B8D4), secondaryColor = Color(0xFF0A192F), accentColor = Color(0xFF00E5FF),
            skinTone = Color(0xFF26C6DA), hairColor = Color(0xFF00E5FF), hairStyle = "alien_crest",
            scaleFactor = 2.86f, clothingStyle = "alien_exo",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_SCOUT,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "evasive_dash",
            glowColor = Color(0xFF00E5FF)
        ),
        Fighter(
            id = "alien_warrior_z7",
            name = "Krilax Warrior",
            isPlayer = false, x = 640f, y = 0f,
            health = 520f, maxHealth = 520f, attackPower = 12.6f, defense = 2.0f,
            primaryColor = Color(0xFF4A148C), secondaryColor = Color(0xFF12002B), accentColor = Color(0xFFE040FB),
            skinTone = Color(0xFF7E57C2), hairColor = Color(0xFFE040FB), hairStyle = "alien_horns",
            scaleFactor = 2.95f, clothingStyle = "alien_armor",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_WARRIOR,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "plasma_combo",
            glowColor = Color(0xFFE040FB)
        ),
        Fighter(
            id = "alien_brute_g9",
            name = "Zorgon Brute",
            isPlayer = false, x = 640f, y = 0f,
            health = 620f, maxHealth = 620f, attackPower = 13.8f, defense = 2.6f,
            primaryColor = Color(0xFF33691E), secondaryColor = Color(0xFF1B2613), accentColor = Color(0xFF76FF03),
            skinTone = Color(0xFF558B2F), hairColor = Color(0xFF76FF03), hairStyle = "alien_spikes",
            scaleFactor = 3.18f, clothingStyle = "alien_juggernaut",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_BRUTE,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "crushing_slam",
            glowColor = Color(0xFF76FF03)
        ),
        Fighter(
            id = "alien_assassin_v4",
            name = "Nyx Assassin",
            isPlayer = false, x = 640f, y = 0f,
            health = 500f, maxHealth = 500f, attackPower = 13.2f, defense = 1.6f,
            primaryColor = Color(0xFF880E4F), secondaryColor = Color(0xFF140718), accentColor = Color(0xFFFF1744),
            skinTone = Color(0xFFAD1457), hairColor = Color(0xFFFF1744), hairStyle = "alien_crest",
            scaleFactor = 2.88f, clothingStyle = "alien_stealth",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_ASSASSIN,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "blade_flurry",
            glowColor = Color(0xFFFF1744)
        ),
        Fighter(
            id = "alien_commander_k2",
            name = "Commander Vorak",
            isPlayer = false, x = 640f, y = 0f,
            health = 920f, maxHealth = 920f, attackPower = 14.5f, defense = 2.8f,
            primaryColor = Color(0xFF0D47A1), secondaryColor = Color(0xFF09122C), accentColor = Color(0xFFFFD700),
            skinTone = Color(0xFF3949AB), hairColor = Color(0xFFFFD700), hairStyle = "alien_crown",
            scaleFactor = 3.16f, clothingStyle = "alien_commander",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_COMMANDER,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "tactical_plasma",
            isBoss = true, specialTitle = "Fleet Commander",
            specialDamageMultiplier = 1.25f, glowColor = Color(0xFF40C4FF)
        ),
        Fighter(
            id = "alien_overlord_omega",
            name = "Alien Overlord Xaroth",
            isPlayer = false, x = 640f, y = 0f,
            health = 1150f, maxHealth = 1150f, attackPower = 15.8f, defense = 3.4f,
            primaryColor = Color(0xFF311B92), secondaryColor = Color(0xFF0B0418), accentColor = Color(0xFFFF3D00),
            skinTone = Color(0xFF4527A0), hairColor = Color(0xFFFF3D00), hairStyle = "alien_crown",
            scaleFactor = 3.30f, clothingStyle = "alien_overlord",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_OVERLORD,
            bodyBuild = BodyBuild.GIANT, fightingStyle = "overlord_wrath",
            isBoss = true, specialTitle = "Supreme Invader",
            specialDamageMultiplier = 1.35f, glowColor = Color(0xFFFF3D00)
        )
    )

    val creatureEnemies: List<Fighter> = listOf(
        Fighter(
            id = "creature_armored_beast",
            name = "Ironclad Behemoth",
            isPlayer = false, x = 640f, y = 0f,
            health = 620f, maxHealth = 620f, attackPower = 14.0f, defense = 3.2f,
            primaryColor = Color(0xFF5D4037), secondaryColor = Color(0xFF263238), accentColor = Color(0xFFFFAB00),
            skinTone = Color(0xFF4E342E), hairColor = Color(0xFF78909C),
            scaleFactor = 3.15f, clothingStyle = "carapace",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_ARMORED_BEAST,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "armored_charge",
            glowColor = Color(0xFFFFAB00)
        ),
        Fighter(
            id = "creature_mutated",
            name = "Blight Mutant",
            isPlayer = false, x = 640f, y = 0f,
            health = 590f, maxHealth = 590f, attackPower = 14.2f, defense = 2.0f,
            primaryColor = Color(0xFF2E7D32), secondaryColor = Color(0xFF1B5E20), accentColor = Color(0xFFAEEA00),
            skinTone = Color(0xFF33691E), hairColor = Color(0xFFAEEA00),
            scaleFactor = 3.05f, clothingStyle = "mutated_flesh",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_MUTATED_MONSTER,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "toxic_claw",
            glowColor = Color(0xFFAEEA00)
        ),
        Fighter(
            id = "creature_shadow",
            name = "Void Stalker",
            isPlayer = false, x = 640f, y = 0f,
            health = 580f, maxHealth = 580f, attackPower = 14.8f, defense = 1.8f,
            primaryColor = Color(0xFF1A0B2E), secondaryColor = Color(0xFF090412), accentColor = Color(0xFFD500F9),
            skinTone = Color(0xFF120822), hairColor = Color(0xFFD500F9),
            scaleFactor = 3.00f, clothingStyle = "shadow_mist",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_SHADOW,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "shadow_ambush",
            glowColor = Color(0xFFD500F9)
        ),
        Fighter(
            id = "creature_reptilian",
            name = "Sundarban Drake",
            isPlayer = false, x = 640f, y = 0f,
            health = 640f, maxHealth = 640f, attackPower = 14.6f, defense = 2.5f,
            primaryColor = Color(0xFF004D40), secondaryColor = Color(0xFF00251A), accentColor = Color(0xFF00E676),
            skinTone = Color(0xFF00695C), hairColor = Color(0xFF00E676),
            scaleFactor = 3.12f, clothingStyle = "reptile_scales",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_REPTILIAN,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "tail_claw_swipe",
            glowColor = Color(0xFF00E676)
        ),
        Fighter(
            id = "creature_quadruped",
            name = "Crimson Dire Wolf",
            isPlayer = false, x = 640f, y = 0f,
            health = 570f, maxHealth = 570f, attackPower = 14.5f, defense = 1.8f,
            primaryColor = Color(0xFF4A1515), secondaryColor = Color(0xFF1F0808), accentColor = Color(0xFFFF5252),
            skinTone = Color(0xFF5D2222), hairColor = Color(0xFFFF5252),
            scaleFactor = 2.98f, clothingStyle = "feral_fur",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_QUADRUPED,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "feral_pounce",
            glowColor = Color(0xFFFF5252)
        ),
        Fighter(
            id = "creature_flying",
            name = "Sky Wyvern",
            isPlayer = false, x = 640f, y = 0f,
            health = 600f, maxHealth = 600f, attackPower = 14.9f, defense = 2.1f,
            primaryColor = Color(0xFF283593), secondaryColor = Color(0xFF1A237E), accentColor = Color(0xFF40C4FF),
            skinTone = Color(0xFF3949AB), hairColor = Color(0xFF40C4FF),
            scaleFactor = 3.06f, clothingStyle = "winged_beast",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_FLYING,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "aerial_dive",
            glowColor = Color(0xFF40C4FF)
        ),
        Fighter(
            id = "creature_fire",
            name = "Inferno Magma Fiend",
            isPlayer = false, x = 640f, y = 0f,
            health = 660f, maxHealth = 660f, attackPower = 15.6f, defense = 2.4f,
            primaryColor = Color(0xFFBF360C), secondaryColor = Color(0xFF210B05), accentColor = Color(0xFFFF6D00),
            skinTone = Color(0xFF3E1409), hairColor = Color(0xFFFFAB00),
            scaleFactor = 3.16f, clothingStyle = "magma_crust",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_FIRE,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "molten_smash",
            glowColor = Color(0xFFFF6D00)
        ),
        Fighter(
            id = "creature_ice",
            name = "Glacier Frost Colossus",
            isPlayer = false, x = 640f, y = 0f,
            health = 680f, maxHealth = 680f, attackPower = 15.2f, defense = 3.0f,
            primaryColor = Color(0xFF0277BD), secondaryColor = Color(0xFF012B44), accentColor = Color(0xFF80D8FF),
            skinTone = Color(0xFF4FC3F7), hairColor = Color(0xFFE1F5FE),
            scaleFactor = 3.18f, clothingStyle = "ice_crystal",
            species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_ICE,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "frost_slam",
            glowColor = Color(0xFF80D8FF)
        )
    )

    fun createFinalBossLevel300(): Fighter = Fighter(
        id = "boss_omega_leviathan",
        name = "Omega Abyssal Dragon",
        isPlayer = false, x = 640f, y = 0f,
        health = 2400f, maxHealth = 2400f, attackPower = 18.0f, defense = 4.2f,
        primaryColor = Color(0xFF1A0526), secondaryColor = Color(0xFF0A0212), accentColor = Color(0xFFFFD700),
        skinTone = Color(0xFF2A093D), hairColor = Color(0xFFFF1744),
        scaleFactor = 3.45f, clothingStyle = "omega_dragon",
        species = EnemySpecies.CREATURE, archetype = EnemyArchetype.CREATURE_FINAL_BOSS,
        bodyBuild = BodyBuild.GIANT, fightingStyle = "omega_apocalypse",
        isBoss = true, specialTitle = "Supreme Final Boss",
        specialDamageMultiplier = 1.45f, aiDifficulty = 1.0f,
        glowColor = Color(0xFFFF1744)
    )

    val zombieEnemies: List<Fighter> = listOf(
        Fighter(
            id = "zombie_fast_runner", name = "Fast Zombie", isPlayer = false, x = 640f, y = 0f,
            health = 340f, maxHealth = 340f, attackPower = 10.6f, defense = 0.6f,
            primaryColor = Color(0xFF558B2F), secondaryColor = Color(0xFF263238), accentColor = Color(0xFFCDDC39),
            skinTone = Color(0xFF7CB342), hairColor = Color(0xFF1B5E20), hairStyle = "messy",
            scaleFactor = 2.78f, species = EnemySpecies.CREATURE, archetype = EnemyArchetype.ZOMBIE_FAST,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "speed_combo", glowColor = Color(0xFF9CCC65)
        ),
        Fighter(
            id = "zombie_heavy_crusher", name = "Heavy Zombie", isPlayer = false, x = 640f, y = 0f,
            health = 520f, maxHealth = 520f, attackPower = 12.8f, defense = 1.8f,
            primaryColor = Color(0xFF33691E), secondaryColor = Color(0xFF3E2723), accentColor = Color(0xFF8BC34A),
            skinTone = Color(0xFF689F38), hairColor = Color(0xFF212121), hairStyle = "buzz",
            scaleFactor = 3.08f, species = EnemySpecies.CREATURE, archetype = EnemyArchetype.ZOMBIE_HEAVY,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "crushing_slam", glowColor = Color(0xFF76FF03)
        ),
        Fighter(
            id = "zombie_armored_brute", name = "Armored Zombie", isPlayer = false, x = 640f, y = 0f,
            health = 610f, maxHealth = 610f, attackPower = 13.4f, defense = 2.6f,
            primaryColor = Color(0xFF37474F), secondaryColor = Color(0xFF1B5E20), accentColor = Color(0xFF69F0AE),
            skinTone = Color(0xFF558B2F), hairColor = Color(0xFF102027), hairStyle = "buzz",
            scaleFactor = 3.16f, species = EnemySpecies.CREATURE, archetype = EnemyArchetype.ZOMBIE_ARMORED,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "counter_guard", glowColor = Color(0xFF69F0AE)
        )
    )

    val robotEnemies: List<Fighter> = listOf(
        Fighter(
            id = "robot_warrior_mk1", name = "Robotic Warrior", isPlayer = false, x = 640f, y = 0f,
            health = 490f, maxHealth = 490f, attackPower = 12.4f, defense = 2.2f,
            primaryColor = Color(0xFF90A4AE), secondaryColor = Color(0xFF263238), accentColor = Color(0xFF00E5FF),
            skinTone = Color(0xFFCFD8DC), hairColor = Color(0xFF00E5FF), hairStyle = "alien_crest",
            scaleFactor = 2.96f, species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ROBOT_WARRIOR,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "tactical_guard", glowColor = Color(0xFF00E5FF)
        ),
        Fighter(
            id = "robot_combat_mk5", name = "Advanced Combat Robot", isPlayer = false, x = 640f, y = 0f,
            health = 620f, maxHealth = 620f, attackPower = 14.0f, defense = 2.8f,
            primaryColor = Color(0xFFB0BEC5), secondaryColor = Color(0xFF1A237E), accentColor = Color(0xFF40C4FF),
            skinTone = Color(0xFFECEFF1), hairColor = Color(0xFF40C4FF), hairStyle = "alien_horns",
            scaleFactor = 3.08f, species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ROBOT_ADVANCED,
            bodyBuild = BodyBuild.HEAVY, fightingStyle = "plasma_combo", glowColor = Color(0xFF40C4FF)
        ),
        Fighter(
            id = "robot_omega_boss", name = "Omega Mech Boss", isPlayer = false, x = 640f, y = 0f,
            health = 1150f, maxHealth = 1150f, attackPower = 15.8f, defense = 3.6f,
            primaryColor = Color(0xFF455A64), secondaryColor = Color(0xFF0D47A1), accentColor = Color(0xFFFF1744),
            skinTone = Color(0xFF90A4AE), hairColor = Color(0xFFFF1744), hairStyle = "alien_crown",
            scaleFactor = 3.30f, species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ROBOT_ADVANCED,
            bodyBuild = BodyBuild.GIANT, isBoss = true, specialTitle = "Cyber Overlord", glowColor = Color(0xFFFF1744)
        )
    )

    val originalVillainEnemies: List<Fighter> = listOf(
        Fighter(
            id = "villain_dark_warlord", name = "Obsidian Warlord", isPlayer = false, x = 640f, y = 0f,
            health = 880f, maxHealth = 880f, attackPower = 14.6f, defense = 3.2f,
            primaryColor = Color(0xFF212121), secondaryColor = Color(0xFF4A148C), accentColor = Color(0xFFFFD700),
            skinTone = Color(0xFF7B1FA2), hairColor = Color(0xFF101012), hairStyle = "buzz",
            scaleFactor = 3.16f, species = EnemySpecies.HUMAN, archetype = EnemyArchetype.VILLAIN_ARMORED,
            bodyBuild = BodyBuild.HEAVY, isBoss = true, specialTitle = "Dark Armored Villain", glowColor = Color(0xFFD500F9)
        ),
        Fighter(
            id = "villain_emerald_mutant", name = "Emerald Mutant Titan", isPlayer = false, x = 640f, y = 0f,
            health = 780f, maxHealth = 780f, attackPower = 14.2f, defense = 2.6f,
            primaryColor = Color(0xFF2E7D32), secondaryColor = Color(0xFF311B92), accentColor = Color(0xFF76FF03),
            skinTone = Color(0xFF4CAF50), hairColor = Color(0xFF1B5E20), hairStyle = "short",
            scaleFactor = 3.32f, species = EnemySpecies.CREATURE, archetype = EnemyArchetype.MUTANT_GIANT,
            bodyBuild = BodyBuild.GIANT, fightingStyle = "crushing_slam", glowColor = Color(0xFF76FF03)
        ),
        Fighter(
            id = "villain_jester", name = "Chaos Jester", isPlayer = false, x = 640f, y = 0f,
            health = 480f, maxHealth = 480f, attackPower = 12.2f, defense = 1.4f,
            primaryColor = Color(0xFF6A1B9A), secondaryColor = Color(0xFF2E7D32), accentColor = Color(0xFFE53935),
            skinTone = Color(0xFFF5F5F5), hairColor = Color(0xFF43A047), hairStyle = "curly",
            scaleFactor = 2.86f, species = EnemySpecies.HUMAN, archetype = EnemyArchetype.VILLAIN_JESTER,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "evasive_dash", glowColor = Color(0xFFAB47BC)
        ),
        Fighter(
            id = "villain_mech_genius", name = "Dr. Ironfang", isPlayer = false, x = 640f, y = 0f,
            health = 580f, maxHealth = 580f, attackPower = 13.0f, defense = 2.4f,
            primaryColor = Color(0xFF1B5E20), secondaryColor = Color(0xFF37474F), accentColor = Color(0xFFFFD54F),
            skinTone = Color(0xFFD69E7A), hairColor = Color(0xFF212121), hairStyle = "undercut",
            scaleFactor = 2.94f, species = EnemySpecies.HUMAN, archetype = EnemyArchetype.VILLAIN_MECH_GENIUS,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "tactical_guard", glowColor = Color(0xFFFFD54F)
        ),
        Fighter(
            id = "villain_volt_striker", name = "Volt Striker", isPlayer = false, x = 640f, y = 0f,
            health = 540f, maxHealth = 540f, attackPower = 13.2f, defense = 1.8f,
            primaryColor = Color(0xFF0277BD), secondaryColor = Color(0xFF0A192F), accentColor = Color(0xFF00E5FF),
            skinTone = Color(0xFF81D4FA), hairColor = Color(0xFF00E5FF), hairStyle = "fade",
            scaleFactor = 2.92f, species = EnemySpecies.ALIEN, archetype = EnemyArchetype.VILLAIN_ELECTRIC,
            bodyBuild = BodyBuild.ATHLETIC, fightingStyle = "plasma_combo", glowColor = Color(0xFF00E5FF)
        ),
        Fighter(
            id = "villain_shadow_assassin", name = "Nightshade Assassin", isPlayer = false, x = 640f, y = 0f,
            health = 510f, maxHealth = 510f, attackPower = 13.8f, defense = 1.5f,
            primaryColor = Color(0xFF1C1C22), secondaryColor = Color(0xFF880E4F), accentColor = Color(0xFFFF1744),
            skinTone = Color(0xFFE0AC69), hairColor = Color(0xFF111111), hairStyle = "long",
            scaleFactor = 2.84f, species = EnemySpecies.HUMAN, archetype = EnemyArchetype.VILLAIN_SHADOW_ASSASSIN,
            bodyBuild = BodyBuild.SLIM, fightingStyle = "blade_flurry", glowColor = Color(0xFFFF1744)
        )
    )

    fun createFinalBossLevel350(): Fighter = Fighter(
        id = "boss_multiverse_apex_350",
        name = "Omega Cyber-Titan (Final Boss)",
        isPlayer = false, x = 640f, y = 0f,
        health = 2850f, maxHealth = 2850f, attackPower = 19.2f, defense = 4.6f,
        primaryColor = Color(0xFF1A092B), secondaryColor = Color(0xFF0D47A1), accentColor = Color(0xFFFFD700),
        skinTone = Color(0xFF37474F), hairColor = Color(0xFFFF1744),
        scaleFactor = 3.48f, species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ROBOT_ADVANCED,
        bodyBuild = BodyBuild.GIANT, fightingStyle = "omega_apocalypse",
        isBoss = true, specialTitle = "Level 350 Supreme Boss",
        specialDamageMultiplier = 1.5f, aiDifficulty = 1.0f, glowColor = Color(0xFFFFD700)
    )

    /**
     * Bonus playable heroes unlocked via Chapter milestones (in addition to the 13 core characters).
     */
    val bonusUnlockableHeroes: List<Fighter> = listOf(
        Fighter(
            id = "zara_cyber",
            name = "Zara",
            isPlayer = true, x = 360f, y = 0f,
            health = 340f, maxHealth = 340f, attackPower = 12.2f, defense = 2.2f,
            primaryColor = Color(0xFF006064), secondaryColor = Color(0xFF102027), accentColor = Color(0xFF00E5FF),
            skinTone = Color(0xFFFFCC80), hairColor = Color(0xFF00E5FF), hairStyle = "ponytail_headband",
            scaleFactor = 2.85f, clothingStyle = "cyber_striker",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.FAST_ATTACKER,
            bodyBuild = BodyBuild.ATHLETIC, specialDamageMultiplier = 1.25f,
            specialTitle = "Chapter 1 Champion"
        ),
        Fighter(
            id = "tariq_champion",
            name = "Tariq",
            isPlayer = true, x = 360f, y = 0f,
            health = 380f, maxHealth = 380f, attackPower = 13.0f, defense = 2.8f,
            primaryColor = Color(0xFF1B5E20), secondaryColor = Color(0xFF121212), accentColor = Color(0xFFFFD700),
            skinTone = Color(0xFFD69E7A), hairColor = Color(0xFF111111), hairStyle = "topknot",
            scaleFactor = 3.00f, clothingStyle = "dhaka_champion",
            species = EnemySpecies.HUMAN, archetype = EnemyArchetype.POWER_WARRIOR,
            bodyBuild = BodyBuild.ATHLETIC, specialDamageMultiplier = 1.30f,
            specialTitle = "Chapter 2 Conqueror"
        ),
        Fighter(
            id = "vex_rebel_alien",
            name = "Vex",
            isPlayer = true, x = 360f, y = 0f,
            health = 400f, maxHealth = 400f, attackPower = 13.6f, defense = 2.6f,
            primaryColor = Color(0xFF0288D1), secondaryColor = Color(0xFF0B132B), accentColor = Color(0xFF69F0AE),
            skinTone = Color(0xFF4DD0E1), hairColor = Color(0xFF69F0AE), hairStyle = "alien_crest",
            scaleFactor = 2.95f, clothingStyle = "alien_exo",
            species = EnemySpecies.ALIEN, archetype = EnemyArchetype.ALIEN_WARRIOR,
            bodyBuild = BodyBuild.ATHLETIC, specialDamageMultiplier = 1.35f,
            specialTitle = "Alien Defector", glowColor = Color(0xFF69F0AE)
        )
    )
}
