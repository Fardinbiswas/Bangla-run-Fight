package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit

data class UpgradeAttribute(
    val id: String,
    val name: String,
    val description: String,
    val currentLevel: Int,
    val maxLevel: Int,
    val cost: Int,
    val statBonusText: String,
)

class PlayerStatsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    companion object {
        const val MAX_UPGRADE_LEVEL = 10
    }

    fun getAttackLevel(): Int = prefs.getInt("upgrade_attack", 0)
    fun setAttackLevel(level: Int) {
        prefs.edit { putInt("upgrade_attack", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getDefenseLevel(): Int = prefs.getInt("upgrade_defense", 0)
    fun setDefenseLevel(level: Int) {
        prefs.edit { putInt("upgrade_defense", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getSpeedLevel(): Int = prefs.getInt("upgrade_speed", 0)
    fun setSpeedLevel(level: Int) {
        prefs.edit { putInt("upgrade_speed", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getSpecialLevel(): Int = prefs.getInt("upgrade_special", 0)
    fun setSpecialLevel(level: Int) {
        prefs.edit { putInt("upgrade_special", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getTotalCoins(): Int = prefs.getInt("total_coins", 100)
    fun deductCoins(amount: Int): Boolean {
        val current = getTotalCoins()
        if (current >= amount) {
            prefs.edit { putInt("total_coins", current - amount) }
            return true
        }
        return false
    }

    fun getUpgradeCost(level: Int): Int {
        return when (level) {
            0 -> 50
            1 -> 100
            2 -> 200
            3 -> 400
            4 -> 800
            5 -> 1200
            6 -> 1800
            7 -> 2600
            8 -> 3600
            9 -> 5000
            else -> 6500
        }
    }

    fun getPlayerName(): String? = prefs.getString("player_name", null)
    fun setPlayerName(name: String) {
        prefs.edit { putString("player_name", name.trim()) }
    }

    fun getSelectedCharacterId(): String = prefs.getString("selected_character_id", "riya") ?: "riya"
    fun setSelectedCharacterId(id: String) {
        prefs.edit { putString("selected_character_id", id) }
    }

    fun createUpgradedPlayerFighter(startX: Float = 360f): Fighter {
        val charId = getSelectedCharacterId()
        val allChars = getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes
        val template = allChars.find { it.id == charId } ?: createRiya(startX)
        val displayName = getPlayerName() ?: "Player"

        val attackLvl = getAttackLevel()
        val defenseLvl = getDefenseLevel()

        val attackPower = template.attackPower + (attackLvl * 0.8f)
        val defense = template.defense + (defenseLvl * 0.6f)
        val maxHealth = template.maxHealth + (defenseLvl * 20f)
        val maxEnergy = template.maxEnergy

        return template.copy(
            name = if (displayName == "Player") template.name else displayName,
            isPlayer = true,
            x = startX,
            y = 0f,
            attackPower = attackPower,
            defense = defense,
            health = maxHealth,
            maxHealth = maxHealth,
            maxEnergy = maxEnergy,
            state = FighterState.IDLE
        )
    }

    fun createUpgradedRiya(startX: Float = 360f): Fighter {
        return createUpgradedPlayerFighter(startX)
    }

    fun getAttributes(): List<UpgradeAttribute> {
        val atkLvl = getAttackLevel()
        val defLvl = getDefenseLevel()
        val spdLvl = getSpeedLevel()
        val specLvl = getSpecialLevel()

        return listOf(
            UpgradeAttribute(
                id = "attack",
                name = "Attack Power",
                description = "Increases punch, kick, and special attack damage.",
                currentLevel = atkLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (atkLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(atkLvl) else 0,
                statBonusText = "+${atkLvl * 2f} Damage"
            ),
            UpgradeAttribute(
                id = "defense",
                name = "Max Defense",
                description = "Increases damage mitigation and resistance.",
                currentLevel = defLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (defLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(defLvl) else 0,
                statBonusText = "+${defLvl * 1f} Defense"
            ),
            UpgradeAttribute(
                id = "speed",
                name = "Agility & Speed",
                description = "Improves movement speed and jump height.",
                currentLevel = spdLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (spdLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(spdLvl) else 0,
                statBonusText = "Level $spdLvl Agility Boost"
            ),
            UpgradeAttribute(
                id = "special",
                name = "Special Energy",
                description = "Expands special meter capacity and recharge efficiency.",
                currentLevel = specLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (specLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(specLvl) else 0,
                statBonusText = "Level $specLvl Energy Meter Boost"
            )
        )
    }

    fun upgradeAttribute(id: String): Boolean {
        val cost = when (id) {
            "attack" -> if (getAttackLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getAttackLevel()) else return false
            "defense" -> if (getDefenseLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getDefenseLevel()) else return false
            "speed" -> if (getSpeedLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getSpeedLevel()) else return false
            "special" -> if (getSpecialLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getSpecialLevel()) else return false
            else -> return false
        }

        if (deductCoins(cost)) {
            when (id) {
                "attack" -> setAttackLevel(getAttackLevel() + 1)
                "defense" -> setDefenseLevel(getDefenseLevel() + 1)
                "speed" -> setSpeedLevel(getSpeedLevel() + 1)
                "special" -> setSpecialLevel(getSpecialLevel() + 1)
            }
            return true
        }
        return false
    }
}
