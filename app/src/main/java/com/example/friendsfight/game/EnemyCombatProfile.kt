package com.example.friendsfight.game

enum class EnemyCombatStyle(
    val label: String,
    val preferredRange: Float,
    val weaponBias: Float,
    val blockBias: Float,
    val jumpOverChance: Float,
    val aggression: Float
) {
    WEAPON_SPECIALIST("Weapon Specialist", 192f, 0.80f, 0.36f, 0.20f, 0.65f),
    AGGRESSIVE("Aggressive", 156f, 0.45f, 0.20f, 0.36f, 0.90f),
    DEFENSIVE("Defensive", 162f, 0.40f, 0.72f, 0.14f, 0.42f),
    TACTICAL("Tactical", 174f, 0.62f, 0.50f, 0.42f, 0.68f),
    HEAVY_WEAPON("Heavy Weapon", 204f, 0.88f, 0.32f, 0.10f, 0.55f)
}

/**
 * Pure JVM enemy weapon & combat personality assignment spanning all 6 campaign worlds.
 * Preserves chapter boundaries, boss assignments, and progressive difficulty fairness.
 */
object EnemyCombatProfile {

    fun styleFor(fighter: Fighter): EnemyCombatStyle {
        if (fighter.species == EnemySpecies.CREATURE) {
            return when (fighter.archetype) {
                EnemyArchetype.CREATURE_QUADRUPED, EnemyArchetype.CREATURE_SHADOW, EnemyArchetype.CREATURE_FLYING -> EnemyCombatStyle.AGGRESSIVE
                EnemyArchetype.CREATURE_ARMORED_BEAST -> EnemyCombatStyle.DEFENSIVE
                EnemyArchetype.CREATURE_FINAL_BOSS -> EnemyCombatStyle.TACTICAL
                else -> EnemyCombatStyle.HEAVY_WEAPON
            }
        }
        return when (fighter.archetype) {
            EnemyArchetype.ELITE_GUARD, EnemyArchetype.DEFENSIVE_FIGHTER -> EnemyCombatStyle.DEFENSIVE
            EnemyArchetype.HEAVY_FIGHTER, EnemyArchetype.ALIEN_BRUTE -> EnemyCombatStyle.HEAVY_WEAPON
            EnemyArchetype.FAST_ATTACKER, EnemyArchetype.ALIEN_SCOUT, EnemyArchetype.ALIEN_ASSASSIN -> EnemyCombatStyle.AGGRESSIVE
            EnemyArchetype.BOSS_FIGHTER, EnemyArchetype.ALIEN_COMMANDER, EnemyArchetype.ALIEN_OVERLORD -> EnemyCombatStyle.TACTICAL
            else -> if (!fighter.equippedWeaponId.isNullOrBlank()) EnemyCombatStyle.WEAPON_SPECIALIST else EnemyCombatStyle.AGGRESSIVE
        }
    }

    /**
     * Assigns an appropriate weapon & level across Worlds 1..6 (leaving Creatures with natural claws).
     * Early levels (1–8) stay mostly unarmed so onboarding remains welcoming.
     */
    fun resolveWeaponForLevel(
        level: Int,
        chapter: ChapterInfo,
        species: EnemySpecies,
        isBoss: Boolean,
        isChapterBoss: Boolean
    ): Pair<String?, Int> {
        // Creatures fight with natural claws, fangs, and beast leaps (not human weapons)
        if (species == EnemySpecies.CREATURE) return null to 0

        // Early World 1 onboarding: mostly unarmed with occasional wooden stick
        if (level <= 6 && !isBoss) return null to 0
        if (level in 7..10 && !isBoss) {
            return if (level % 2 == 0) ("wooden_stick" to 1) else (null to 0)
        }

        val wLv = when {
            isChapterBoss -> (chapter.chapterNumber - 1).coerceIn(1, 5)
            isBoss -> ((chapter.chapterNumber + 1) / 2).coerceIn(1, 4)
            else -> (1 + level / 75).coerceIn(1, 4)
        }

        val weaponId = when (chapter) {
            ChapterInfo.CHAPTER_1 -> when {
                isBoss -> if (isChapterBoss) "tactical_baton" else "metal_stick"
                level % 5 == 0 -> "combat_knife"
                level % 4 == 0 -> "wooden_stick"
                level % 3 == 0 -> "tactical_baton"
                else -> null
            }
            ChapterInfo.CHAPTER_2 -> when {
                isChapterBoss -> "padma_steel_blade"
                isBoss -> "training_sword"
                level % 4 == 0 -> "training_sword"
                level % 3 == 0 -> "tactical_baton"
                level % 2 == 0 -> "metal_stick"
                else -> null
            }
            ChapterInfo.CHAPTER_3 -> when {
                isChapterBoss -> "plasma_saber"
                isBoss -> "thunderbolt_staff"
                level % 3 == 0 -> "plasma_saber"
                level % 2 == 0 -> "thunderbolt_staff"
                else -> "combat_knife"
            }
            ChapterInfo.CHAPTER_4 -> null // Creatures use claws
            ChapterInfo.CHAPTER_5 -> when {
                isChapterBoss -> "plasma_saber"
                isBoss -> "royal_bengal_halberd"
                level % 3 == 0 -> "royal_bengal_halberd"
                level % 2 == 0 -> "plasma_saber"
                else -> "thunderbolt_staff"
            }
            ChapterInfo.CHAPTER_6 -> when {
                isBoss -> "royal_bengal_halberd"
                level % 2 == 0 -> "plasma_saber"
                else -> "padma_steel_blade"
            }
            ChapterInfo.CHAPTER_7 -> when {
                isChapterBoss -> "spiked_chain_whip"
                isBoss -> "heavy_war_hammer"
                level % 5 == 0 -> "solar_energy_sword"
                level % 4 == 0 -> "double_blade_glaive"
                level % 3 == 0 -> "storm_spear"
                level % 2 == 0 -> "dual_swords"
                else -> "dragon_combat_staff"
            }
        }
        return if (weaponId != null) weaponId to wLv else null to 0
    }

    /**
     * Progressive jump-over side-switch probability scaled by level & style.
     */
    fun jumpOverProbability(level: Int, style: EnemyCombatStyle, isBoss: Boolean): Float {
        val base = style.jumpOverChance
        val levelScale = (0.35f + (level / 180f)).coerceIn(0.35f, 1.15f)
        val bossBonus = if (isBoss) 0.14f else 0f
        return (base * levelScale + bossBonus).coerceIn(0.06f, 0.58f)
    }
}
