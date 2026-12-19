package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit

enum class DifficultyTier(
    val label: String,
    val aiDifficulty: Float,
    val reactionIntervalScale: Float,
    val comboChance: Float,
    val blockChance: Float,
    val rewardMultiplier: Float
) {
    BEGINNER("Beginner", 0.22f, 1.45f, 0.08f, 0.14f, 1.0f),
    EASY("Easy", 0.34f, 1.25f, 0.18f, 0.25f, 1.15f),
    NORMAL("Normal", 0.50f, 1.00f, 0.34f, 0.38f, 1.35f),
    HARD("Hard", 0.66f, 0.85f, 0.50f, 0.52f, 1.65f),
    VERY_HARD("Very Hard", 0.78f, 0.72f, 0.65f, 0.64f, 2.0f),
    EXPERT("Expert", 0.88f, 0.60f, 0.78f, 0.75f, 2.5f),
    EXTREME("Extreme", 0.96f, 0.50f, 0.90f, 0.86f, 3.2f),
    MASTER("Master", 0.97f, 0.45f, 0.92f, 0.88f, 4.0f),
    LEGENDARY("Legendary", 0.99f, 0.40f, 0.95f, 0.91f, 5.0f);

    companion object {
        fun forLevel(level: Int): DifficultyTier = when {
            level <= 10 -> BEGINNER
            level <= 22 -> EASY
            level <= 40 -> NORMAL
            level <= 60 -> HARD
            level <= 78 -> VERY_HARD
            level <= 92 -> EXPERT
            level <= 100 -> EXTREME
            level <= 200 -> MASTER
            else -> LEGENDARY
        }
    }
}

enum class ChapterInfo(
    val chapterNumber: Int,
    val title: String,
    val subtitle: String,
    val startLevel: Int,
    val endLevel: Int,
    val themeColor: Color
) {
    CHAPTER_1(1, "Chapter 1: Human Fighters", "Street brawlers & martial artists across Dhaka arenas", 1, 50, Color(0xFFE94560)),
    CHAPTER_2(2, "Chapter 2: Elite Warriors", "Armored guards & master fighters in factories & pits", 51, 100, Color(0xFFFF9800)),
    CHAPTER_3(3, "Chapter 3: Alien Invaders", "Extraterrestrial scouts, warriors & fleet commanders", 101, 150, Color(0xFF00E5FF)),
    CHAPTER_4(4, "Chapter 4: Dangerous Creatures", "Mutated beasts, predators & elemental monsters", 151, 200, Color(0xFF76FF03)),
    CHAPTER_5(5, "Chapter 5: Alien & Monster Legion", "Combined alien elites and apex elemental beasts", 201, 250, Color(0xFFD500F9)),
    CHAPTER_6(6, "Chapter 6: Ultimate Bosses", "Mythic champions & the Omega Abyssal Dragon", 251, 300, Color(0xFFFFD700));

    companion object {
        fun forLevel(level: Int): ChapterInfo = entries.firstOrNull {
            level in it.startLevel..it.endLevel
        } ?: CHAPTER_1
    }
}

enum class LevelChallenge(val badge: String, val description: String) {
    STANDARD("Standard Bout", "Balanced 1v1 tactical combat"),
    SPEED_BLITZ("Speed Blitz", "Fast agile opponent with rapid rushes"),
    IRON_DEFENSE("Iron Guard", "High-guard defender — break with heavy hits"),
    COMBO_FURY("Combo Fury", "Chained multi-hit strikes — block and counter"),
    HEAVY_HITTER("Heavy Impact", "Crushing strikes — dodge and punish openings"),
    SPECIAL_SURGE("Energy Surge", "Rapid energy buildup for explosive specials"),
    BOSS_SHOWDOWN("Major Boss", "Multi-phase boss with devastating specials")
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val rewardCoins: Int,
    val unlocked: Boolean
)

data class LevelConfig(
    val levelNumber: Int,
    val villain: Fighter,
    val title: String,
    val coinReward: Int,
    val difficultyTier: DifficultyTier = DifficultyTier.forLevel(levelNumber),
    val chapter: ChapterInfo = ChapterInfo.forLevel(levelNumber),
    val arenaTheme: ArenaTheme = ArenaTheme.CITY_ARENA,
    val challenge: LevelChallenge = LevelChallenge.STANDARD,
    val isBossLevel: Boolean = false,
    val isChapterBoss: Boolean = false,
    val unlockCharacterId: String? = null
)

class LevelRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    companion object {
        const val MAX_LEVEL = 300
        val CHAPTER_BOSS_LEVELS = setOf(50, 100, 150, 200, 250, 300)
    }

    fun getMaxUnlockedLevel(): Int {
        return prefs.getInt("max_unlocked_level", 1).coerceIn(1, MAX_LEVEL)
    }

    fun setLevelUnlocked(level: Int) {
        val current = getMaxUnlockedLevel()
        if (level > current) {
            prefs.edit { putInt("max_unlocked_level", level.coerceIn(1, MAX_LEVEL)) }
        }
    }

    fun getStarsEarned(level: Int): Int {
        return prefs.getInt("level_stars_$level", 0)
    }

    fun setStarsEarned(level: Int, stars: Int) {
        val current = getStarsEarned(level)
        if (stars > current) {
            prefs.edit { putInt("level_stars_$level", stars.coerceIn(0, 3)) }
        }
    }

    fun getTotalCoins(): Int {
        return prefs.getInt("total_coins", 100)
    }

    fun addCoins(amount: Int) {
        val current = getTotalCoins()
        prefs.edit { putInt("total_coins", current + amount) }
    }

    fun getTotalWins(): Int = prefs.getInt("stats_total_wins", 0)
    fun getBossesDefeated(): Int = prefs.getInt("stats_bosses_defeated", 0)
    fun getAliensDefeated(): Int = prefs.getInt("stats_aliens_defeated", 0)
    fun getCreaturesDefeated(): Int = prefs.getInt("stats_creatures_defeated", 0)

    fun getUnlockedBonusCharacterIds(): Set<String> {
        return prefs.getStringSet("unlocked_bonus_characters", emptySet()) ?: emptySet()
    }

    fun unlockBonusCharacter(characterId: String): Boolean {
        val existing = getUnlockedBonusCharacterIds()
        if (characterId in existing) return false
        prefs.edit { putStringSet("unlocked_bonus_characters", existing + characterId) }
        return true
    }

    fun getClaimedAchievementIds(): Set<String> {
        return prefs.getStringSet("claimed_achievements", emptySet()) ?: emptySet()
    }

    /**
     * Records a match victory, unlocks next level, saves stars, awards coins,
     * unlocks milestone heroes, and grants any newly earned achievements.
     * Returns newly unlocked achievement titles (for UI toast/banner).
     */
    fun recordMatchVictory(levelConfig: LevelConfig?, stars: Int, baseCoins: Int): List<AchievementDef> {
        if (levelConfig != null) {
            if (levelConfig.levelNumber < MAX_LEVEL) {
                setLevelUnlocked(levelConfig.levelNumber + 1)
            }
            setStarsEarned(levelConfig.levelNumber, stars)
            levelConfig.unlockCharacterId?.let { unlockBonusCharacter(it) }
        }
        addCoins(baseCoins)

        val wins = getTotalWins() + 1
        val bosses = getBossesDefeated() + if (levelConfig?.isBossLevel == true || levelConfig?.villain?.isBoss == true) 1 else 0
        val aliens = getAliensDefeated() + if (levelConfig?.villain?.species == EnemySpecies.ALIEN) 1 else 0
        val creatures = getCreaturesDefeated() + if (levelConfig?.villain?.species == EnemySpecies.CREATURE) 1 else 0

        prefs.edit {
            putInt("stats_total_wins", wins)
            putInt("stats_bosses_defeated", bosses)
            putInt("stats_aliens_defeated", aliens)
            putInt("stats_creatures_defeated", creatures)
        }

        return evaluateAndAwardAchievements()
    }

    fun evaluateAndAwardAchievements(): List<AchievementDef> {
        val claimed = getClaimedAchievementIds().toMutableSet()
        val maxLvl = getMaxUnlockedLevel()
        val wins = getTotalWins()
        val bosses = getBossesDefeated()
        val aliens = getAliensDefeated()
        val creatures = getCreaturesDefeated()
        val bestRun = prefs.getInt("city_run_best_score", 0)

        val all = buildAchievementList(maxLvl, wins, bosses, aliens, creatures, bestRun)
        val newlyEarned = all.filter { it.unlocked && it.id !in claimed }
        if (newlyEarned.isNotEmpty()) {
            var bonus = 0
            newlyEarned.forEach {
                claimed.add(it.id)
                bonus += it.rewardCoins
            }
            prefs.edit { putStringSet("claimed_achievements", claimed) }
            if (bonus > 0) addCoins(bonus)
        }
        return newlyEarned
    }

    fun getAchievements(): List<AchievementDef> {
        return buildAchievementList(
            maxLvl = getMaxUnlockedLevel(),
            wins = getTotalWins(),
            bosses = getBossesDefeated(),
            aliens = getAliensDefeated(),
            creatures = getCreaturesDefeated(),
            bestRun = prefs.getInt("city_run_best_score", 0)
        )
    }

    private fun buildAchievementList(
        maxLvl: Int,
        wins: Int,
        bosses: Int,
        aliens: Int,
        creatures: Int,
        bestRun: Int
    ): List<AchievementDef> = listOf(
        AchievementDef("first_win", "First Victory", "Win your first fighting match", 100, wins >= 1),
        AchievementDef("ten_wins", "Street Veteran", "Win 10 fighting matches", 250, wins >= 10),
        AchievementDef("boss_slayer", "Boss Slayer", "Defeat 5 major bosses", 400, bosses >= 5),
        AchievementDef("ch1_clear", "City Champion", "Reach Level 51 (Clear Chapter 1)", 600, maxLvl >= 51),
        AchievementDef("ch2_clear", "Elite Conqueror", "Reach Level 101 (Clear Chapter 2)", 1000, maxLvl >= 101),
        AchievementDef("alien_hunter", "Alien Hunter", "Defeat 15 alien invaders", 800, aliens >= 15),
        AchievementDef("ch3_clear", "Starship Liberator", "Reach Level 151 (Clear Chapter 3)", 1400, maxLvl >= 151),
        AchievementDef("beast_tamer", "Monster Slayer", "Defeat 15 dangerous creatures", 1200, creatures >= 15),
        AchievementDef("ch4_clear", "Temple Guardian", "Reach Level 201 (Clear Chapter 4)", 1800, maxLvl >= 201),
        AchievementDef("ch5_clear", "Legion Breaker", "Reach Level 251 (Clear Chapter 5)", 2400, maxLvl >= 251),
        AchievementDef("omega_legend", "Bangla Legend 300", "Defeat Final Boss at Level 300", 5000, getStarsEarned(300) > 0),
        AchievementDef("runner_ace", "Dhaka Speedster", "Score 3,000+ in Bangla City Run", 500, bestRun >= 3000)
    )

    fun getLevelsForChapter(chapter: ChapterInfo): List<LevelConfig> {
        return (chapter.startLevel..chapter.endLevel).map { getLevelConfig(it) }
    }

    fun getLevelConfig(level: Int): LevelConfig {
        val clampedLevel = level.coerceIn(1, MAX_LEVEL)
        val tier = DifficultyTier.forLevel(clampedLevel)
        val chapter = ChapterInfo.forLevel(clampedLevel)
        val isBoss = clampedLevel % 10 == 0
        val isChapterBoss = clampedLevel in CHAPTER_BOSS_LEVELS

        val arenaTheme = resolveArenaForLevel(clampedLevel, chapter, isChapterBoss)
        val challenge = resolveChallengeForLevel(clampedLevel, isBoss)

        // Level 300: Grand Final Boss — Omega Abyssal Dragon
        if (clampedLevel == 300) {
            val finalBoss = EnemyRoster300.createFinalBossLevel300()
            return LevelConfig(
                levelNumber = 300,
                villain = finalBoss,
                title = "Level 300: Omega Final Boss",
                coinReward = 10000,
                difficultyTier = DifficultyTier.LEGENDARY,
                chapter = ChapterInfo.CHAPTER_6,
                arenaTheme = ArenaTheme.FINAL_BOSS_ARENA,
                challenge = LevelChallenge.BOSS_SHOWDOWN,
                isBossLevel = true,
                isChapterBoss = true
            )
        }

        val template = selectEnemyTemplate(clampedLevel, chapter, isBoss, isChapterBoss)
        val scaledVillain = buildScaledEnemy(template, clampedLevel, chapter, challenge, isBoss, isChapterBoss, tier)
        val reward = computeCoinReward(clampedLevel, tier, isBoss, isChapterBoss)
        val unlockChar = when (clampedLevel) {
            50 -> "zara_cyber"
            100 -> "tariq_champion"
            150 -> "vex_rebel_alien"
            else -> null
        }

        val titlePrefix = when {
            isChapterBoss -> "Chapter ${chapter.chapterNumber} Boss"
            isBoss -> "Boss Lv.$clampedLevel"
            else -> "Level $clampedLevel"
        }

        return LevelConfig(
            levelNumber = clampedLevel,
            villain = scaledVillain,
            title = "$titlePrefix: ${template.name}",
            coinReward = reward,
            difficultyTier = tier,
            chapter = chapter,
            arenaTheme = arenaTheme,
            challenge = challenge,
            isBossLevel = isBoss,
            isChapterBoss = isChapterBoss,
            unlockCharacterId = unlockChar
        )
    }

    private fun resolveArenaForLevel(level: Int, chapter: ChapterInfo, isChapterBoss: Boolean): ArenaTheme {
        if (isChapterBoss && level == 300) return ArenaTheme.FINAL_BOSS_ARENA
        val band = ((level - chapter.startLevel) / 7)
        return when (chapter) {
            ChapterInfo.CHAPTER_1 -> {
                val cycle = listOf(
                    ArenaTheme.CITY_ARENA,
                    ArenaTheme.ROOFTOP,
                    ArenaTheme.UNDERGROUND,
                    ArenaTheme.CITY_ARENA,
                    ArenaTheme.DESERT,
                    ArenaTheme.FACTORY,
                    ArenaTheme.ROOFTOP,
                    ArenaTheme.UNDERGROUND
                )
                cycle[band % cycle.size]
            }
            ChapterInfo.CHAPTER_2 -> {
                val cycle = listOf(
                    ArenaTheme.FACTORY,
                    ArenaTheme.UNDERGROUND,
                    ArenaTheme.DESERT,
                    ArenaTheme.ANCIENT_TEMPLE,
                    ArenaTheme.ROOFTOP,
                    ArenaTheme.FACTORY,
                    ArenaTheme.UNDERGROUND,
                    ArenaTheme.DARK_FOREST
                )
                cycle[band % cycle.size]
            }
            ChapterInfo.CHAPTER_3 -> {
                if (isChapterBoss) return ArenaTheme.ALIEN_SPACESHIP
                val cycle = listOf(
                    ArenaTheme.DESERT,
                    ArenaTheme.ALIEN_SPACESHIP,
                    ArenaTheme.ALIEN_PLANET,
                    ArenaTheme.ALIEN_SPACESHIP,
                    ArenaTheme.ALIEN_PLANET,
                    ArenaTheme.FACTORY,
                    ArenaTheme.ALIEN_SPACESHIP,
                    ArenaTheme.ALIEN_PLANET
                )
                cycle[band % cycle.size]
            }
            ChapterInfo.CHAPTER_4 -> {
                if (isChapterBoss) return ArenaTheme.DARK_MONSTER_ARENA
                val cycle = listOf(
                    ArenaTheme.DARK_FOREST,
                    ArenaTheme.ANCIENT_TEMPLE,
                    ArenaTheme.DARK_MONSTER_ARENA,
                    ArenaTheme.DARK_FOREST,
                    ArenaTheme.LAVA_BATTLEFIELD,
                    ArenaTheme.ANCIENT_TEMPLE,
                    ArenaTheme.DARK_MONSTER_ARENA,
                    ArenaTheme.FROZEN_BATTLEFIELD
                )
                cycle[band % cycle.size]
            }
            ChapterInfo.CHAPTER_5 -> {
                if (isChapterBoss) return ArenaTheme.FINAL_BOSS_ARENA
                val cycle = listOf(
                    ArenaTheme.ALIEN_PLANET,
                    ArenaTheme.DARK_MONSTER_ARENA,
                    ArenaTheme.LAVA_BATTLEFIELD,
                    ArenaTheme.FROZEN_BATTLEFIELD,
                    ArenaTheme.ALIEN_SPACESHIP,
                    ArenaTheme.DARK_MONSTER_ARENA,
                    ArenaTheme.LAVA_BATTLEFIELD,
                    ArenaTheme.FROZEN_BATTLEFIELD
                )
                cycle[band % cycle.size]
            }
            ChapterInfo.CHAPTER_6 -> {
                if (isChapterBoss || level >= 291) return ArenaTheme.FINAL_BOSS_ARENA
                val cycle = listOf(
                    ArenaTheme.FROZEN_BATTLEFIELD,
                    ArenaTheme.LAVA_BATTLEFIELD,
                    ArenaTheme.DARK_MONSTER_ARENA,
                    ArenaTheme.ALIEN_PLANET,
                    ArenaTheme.ANCIENT_TEMPLE,
                    ArenaTheme.LAVA_BATTLEFIELD,
                    ArenaTheme.FINAL_BOSS_ARENA,
                    ArenaTheme.FINAL_BOSS_ARENA
                )
                cycle[band % cycle.size]
            }
        }
    }

    private fun resolveChallengeForLevel(level: Int, isBoss: Boolean): LevelChallenge {
        if (isBoss) return LevelChallenge.BOSS_SHOWDOWN
        return when (level % 6) {
            0 -> LevelChallenge.COMBO_FURY
            1 -> LevelChallenge.STANDARD
            2 -> LevelChallenge.SPEED_BLITZ
            3 -> LevelChallenge.IRON_DEFENSE
            4 -> LevelChallenge.HEAVY_HITTER
            else -> LevelChallenge.SPECIAL_SURGE
        }
    }

    private fun selectEnemyTemplate(
        level: Int,
        chapter: ChapterInfo,
        isBoss: Boolean,
        isChapterBoss: Boolean
    ): Fighter {
        val originalNonBoss = defaultVillains.filter { it.id != "fardin" }
        return when (chapter) {
            ChapterInfo.CHAPTER_1 -> {
                if (isChapterBoss) {
                    defaultVillains[0].copy(name = "Boss Fardin", isBoss = true, specialTitle = "Dhaka Kingpin")
                } else if (isBoss) {
                    EnemyRoster300.chapter1HumanEnemies[(level / 10) % EnemyRoster300.chapter1HumanEnemies.size]
                        .copy(isBoss = true, bodyBuild = BodyBuild.HEAVY, scaleFactor = 3.08f)
                } else {
                    val pool = originalNonBoss + EnemyRoster300.chapter1HumanEnemies
                    pool[(level - 1) % pool.size]
                }
            }
            ChapterInfo.CHAPTER_2 -> {
                if (isChapterBoss) {
                    defaultVillains[0].copy(name = "Grand Boss Fardin", isBoss = true, specialTitle = "Underground Emperor")
                } else if (isBoss) {
                    EnemyRoster300.chapter2EliteHumanEnemies[(level / 10) % EnemyRoster300.chapter2EliteHumanEnemies.size]
                        .copy(isBoss = true, scaleFactor = 3.12f)
                } else {
                    val pool = EnemyRoster300.chapter2EliteHumanEnemies + originalNonBoss.takeLast(4)
                    pool[(level - 51) % pool.size]
                }
            }
            ChapterInfo.CHAPTER_3 -> {
                if (isChapterBoss) {
                    EnemyRoster300.alienEnemies.first { it.id == "alien_overlord_omega" }
                } else if (isBoss) {
                    EnemyRoster300.alienEnemies.first { it.id == "alien_commander_k2" }
                } else {
                    val nonBossAliens = EnemyRoster300.alienEnemies.filter { !it.isBoss }
                    nonBossAliens[(level - 101) % nonBossAliens.size]
                }
            }
            ChapterInfo.CHAPTER_4 -> {
                if (isChapterBoss) {
                    EnemyRoster300.creatureEnemies.first { it.id == "creature_fire" }
                        .copy(name = "Agni Magma Lord", isBoss = true, bodyBuild = BodyBuild.GIANT, scaleFactor = 3.30f)
                } else if (isBoss) {
                    EnemyRoster300.creatureEnemies[(level / 10) % EnemyRoster300.creatureEnemies.size]
                        .copy(isBoss = true, bodyBuild = BodyBuild.GIANT, scaleFactor = 3.25f)
                } else {
                    EnemyRoster300.creatureEnemies[(level - 151) % EnemyRoster300.creatureEnemies.size]
                }
            }
            ChapterInfo.CHAPTER_5 -> {
                if (isChapterBoss) {
                    EnemyRoster300.alienEnemies.first { it.id == "alien_overlord_omega" }
                        .copy(name = "Void Overlord Xaroth", isBoss = true)
                } else if (isBoss) {
                    val cBoss = EnemyRoster300.creatureEnemies.first { it.id == "creature_ice" }
                    cBoss.copy(name = "Frost Titan Boss", isBoss = true, bodyBuild = BodyBuild.GIANT, scaleFactor = 3.28f)
                } else {
                    val mixed = EnemyRoster300.alienEnemies.filter { !it.isBoss } + EnemyRoster300.creatureEnemies
                    mixed[(level - 201) % mixed.size]
                }
            }
            ChapterInfo.CHAPTER_6 -> {
                if (isBoss) {
                    val bossPool = listOf(
                        defaultVillains[0].copy(name = "Ascended Boss Fardin", isBoss = true),
                        EnemyRoster300.alienEnemies.first { it.id == "alien_overlord_omega" },
                        EnemyRoster300.creatureEnemies.first { it.id == "creature_fire" }.copy(name = "Infernal Sovereign", isBoss = true, bodyBuild = BodyBuild.GIANT),
                        EnemyRoster300.creatureEnemies.first { it.id == "creature_ice" }.copy(name = "Absolute Zero Monarch", isBoss = true, bodyBuild = BodyBuild.GIANT)
                    )
                    bossPool[((level - 250) / 10) % bossPool.size]
                } else {
                    val elitePool = EnemyRoster300.chapter2EliteHumanEnemies +
                        EnemyRoster300.alienEnemies +
                        EnemyRoster300.creatureEnemies
                    elitePool[(level - 251) % elitePool.size]
                }
            }
        }
    }

    private fun buildScaledEnemy(
        template: Fighter,
        level: Int,
        chapter: ChapterInfo,
        challenge: LevelChallenge,
        isBoss: Boolean,
        isChapterBoss: Boolean,
        tier: DifficultyTier
    ): Fighter {
        val baseSpeciesHp = when {
            isChapterBoss -> (CombatBalanceConfig.majorBossMinHp + level * 4.5f)
            isBoss -> (CombatBalanceConfig.majorBossMinHp + level * 3.0f)
            template.species == EnemySpecies.CREATURE -> CombatBalanceConfig.creatureMaxHp + (level - 150).coerceAtLeast(0) * 3.0f
            template.species == EnemySpecies.ALIEN -> CombatBalanceConfig.alienWarriorMaxHp + (level - 100).coerceAtLeast(0) * 2.5f
            chapter.chapterNumber >= 2 -> CombatBalanceConfig.strongEnemyMaxHp + (level - 50).coerceAtLeast(0) * 2.2f
            else -> CombatBalanceConfig.normalEnemyMaxHp + (level - 1) * 2.5f
        }

        val challengeHpMult = if (challenge == LevelChallenge.IRON_DEFENSE) 1.12f else 1.0f
        val finalHp = (baseSpeciesHp * challengeHpMult).coerceAtLeast(300f)

        val baseAtk = when {
            level <= 10 -> 7.8f + (level - 1) * 0.18f
            isChapterBoss -> 12.2f + level * 0.020f
            isBoss -> 11.4f + level * 0.018f
            else -> 9.0f + level * 0.022f
        }
        val atkMult = if (challenge == LevelChallenge.HEAVY_HITTER) 1.10f else 1.0f

        val baseDef = when {
            level <= 10 -> 0f
            isChapterBoss -> 2.4f + level * 0.008f
            isBoss -> 2.0f + level * 0.007f
            challenge == LevelChallenge.IRON_DEFENSE -> 1.8f + level * 0.008f
            else -> (level / 65f).coerceAtMost(3.6f)
        }

        val aiBoost = when {
            isChapterBoss -> 0.06f
            isBoss -> 0.04f
            challenge == LevelChallenge.SPEED_BLITZ || challenge == LevelChallenge.COMBO_FURY -> 0.03f
            else -> 0f
        }

        // Keep early chapters welcoming and late chapters fair & tactical
        val finalAi = (tier.aiDifficulty + aiBoost).coerceIn(0.20f, 0.99f)

        return template.copy(
            name = if (isBoss) template.name else "${template.name} (Lv.$level)",
            health = finalHp,
            maxHealth = finalHp,
            attackPower = baseAtk * atkMult,
            defense = baseDef,
            aiDifficulty = finalAi,
            isBoss = isBoss || template.isBoss,
            scaleFactor = if (isChapterBoss) (template.scaleFactor * 1.08f).coerceAtMost(3.45f) else template.scaleFactor,
            x = 640f
        )
    }

    private fun computeCoinReward(
        level: Int,
        tier: DifficultyTier,
        isBoss: Boolean,
        isChapterBoss: Boolean
    ): Int {
        val base = (50 + level * 9) * tier.rewardMultiplier
        val bossBonus = when {
            isChapterBoss -> 3.0f
            isBoss -> 1.8f
            else -> 1.0f
        }
        return (base * bossBonus).toInt()
    }
}
