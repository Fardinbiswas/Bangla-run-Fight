package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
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
    EXTREME("Extreme", 0.96f, 0.50f, 0.90f, 0.86f, 3.2f);

    companion object {
        fun forLevel(level: Int): DifficultyTier = when {
            level <= 10 -> BEGINNER
            level <= 22 -> EASY
            level <= 40 -> NORMAL
            level <= 60 -> HARD
            level <= 78 -> VERY_HARD
            level <= 92 -> EXPERT
            else -> EXTREME
        }
    }
}

data class LevelConfig(
    val levelNumber: Int,
    val villain: Fighter,
    val title: String,
    val coinReward: Int,
    val difficultyTier: DifficultyTier = DifficultyTier.forLevel(levelNumber)
)

class LevelRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    fun getMaxUnlockedLevel(): Int {
        return prefs.getInt("max_unlocked_level", 1)
    }

    fun setLevelUnlocked(level: Int) {
        val current = getMaxUnlockedLevel()
        if (level > current) {
            prefs.edit { putInt("max_unlocked_level", level.coerceIn(1, 100)) }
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

    fun getLevelConfig(level: Int): LevelConfig {
        val clampedLevel = level.coerceIn(1, 100)
        val tier = DifficultyTier.forLevel(clampedLevel)

        // Level 100 is Grand Boss Fardin (700+ HP Extreme Boss)
        if (clampedLevel == 100) {
            val boss = defaultVillains[0].copy(
                name = "Grand Boss Fardin",
                health = CombatBalanceConfig.bossMaxHp,
                maxHealth = CombatBalanceConfig.bossMaxHp,
                attackPower = 13.5f,
                defense = 3.5f,
                specialDamageMultiplier = 1.30f,
                aiDifficulty = 1.0f,
                x = 640f
            )
            return LevelConfig(
                levelNumber = 100,
                villain = boss,
                title = "Level 100: Final Showdown",
                coinReward = 1500,
                difficultyTier = DifficultyTier.EXTREME
            )
        }

        val nonBossPool = defaultVillains.filter { it.id != "fardin" }
        val isBossMilestone = clampedLevel % 10 == 0
        val villainTemplate = if (isBossMilestone) {
            defaultVillains[0]
        } else {
            nonBossPool[(clampedLevel - 1) % nonBossPool.size]
        }
        val isFardin = villainTemplate.id == "fardin"
        val isStrongEnemy = villainTemplate.maxHealth >= CombatBalanceConfig.strongEnemyMaxHp

        // HP scales smoothly:
        // Early Normal (~300 HP) -> Strong Enemies (450 HP) -> Bosses (550..700 HP)
        val baseHp = when {
            isFardin -> (500f + clampedLevel * 2f).coerceAtMost(CombatBalanceConfig.bossMaxHp)
            isStrongEnemy -> CombatBalanceConfig.strongEnemyMaxHp + (clampedLevel * 1.4f)
            else -> CombatBalanceConfig.normalEnemyMaxHp + (clampedLevel * 1.6f)
        }

        // Moderate attack scaling so battles stay fair and tactical rather than 2-hit KOs
        val attack = when {
            clampedLevel <= 10 -> 7.8f + (clampedLevel - 1) * 0.18f
            isFardin -> 10.5f + (clampedLevel * 0.030f)
            else -> 9.0f + (clampedLevel * 0.032f)
        }
        val defense = when {
            clampedLevel <= 10 -> 0f
            isFardin -> 2.0f + (clampedLevel / 60f)
            else -> (clampedLevel / 45f).coerceAtMost(2.5f)
        }
        val aiDiff = if (isFardin) {
            (tier.aiDifficulty + 0.08f).coerceAtMost(0.98f)
        } else {
            tier.aiDifficulty
        }

        val scaledVillain = villainTemplate.copy(
            name = "${villainTemplate.name} (Lv.$clampedLevel)",
            health = baseHp,
            maxHealth = baseHp,
            attackPower = attack,
            defense = defense,
            aiDifficulty = aiDiff,
            x = 640f
        )

        val reward = ((45 + clampedLevel * 8) * tier.rewardMultiplier).toInt()
        return LevelConfig(
            levelNumber = clampedLevel,
            villain = scaledVillain,
            title = "Level $clampedLevel: vs ${villainTemplate.name}",
            coinReward = reward,
            difficultyTier = tier
        )
    }
}
