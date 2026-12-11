package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

data class LevelConfig(
    val levelNumber: Int,
    val villain: Fighter,
    val title: String,
    val coinReward: Int,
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
        
        // Level 100 is Grand Boss Fardin
        if (clampedLevel == 100) {
            val boss = defaultVillains[0].copy(
                name = "Grand Boss Fardin",
                health = 180f,
                maxHealth = 180f,
                attackPower = 18f,
                defense = 6f,
                specialDamageMultiplier = 1.3f,
                aiDifficulty = 1.0f,
                x = 640f
            )
            return LevelConfig(
                levelNumber = 100,
                villain = boss,
                title = "Level 100: Final Showdown",
                coinReward = 1000
            )
        }

        // Cycle through standard villains (indices 0 to 8)
        val villainTemplate = defaultVillains[(clampedLevel - 1) % defaultVillains.size]
        val isFardin = villainTemplate.id == "fardin"

        val health = if (isFardin) 140f + ((clampedLevel / 20) * 5f) else 100f
        val attack = (if (isFardin) 14f else 10f) + ((clampedLevel - 1) * 0.08f)
        val defense = if (isFardin) 3.5f else villainTemplate.defense
        val difficulty = (if (isFardin) 0.78f + (clampedLevel - 1) * 0.002f else 0.35f + (clampedLevel - 1) * 0.0055f).coerceAtMost(0.95f)

        val scaledVillain = villainTemplate.copy(
            name = "${villainTemplate.name} (Lv.$clampedLevel)",
            health = health,
            maxHealth = health,
            attackPower = attack,
            defense = defense,
            aiDifficulty = difficulty,
            x = 640f
        )

        return LevelConfig(
            levelNumber = clampedLevel,
            villain = scaledVillain,
            title = "Level $clampedLevel: vs ${villainTemplate.name}",
            coinReward = 40 + clampedLevel * 8
        )
    }
}
