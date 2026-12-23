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

class PlayerStatsRepository(private val context: Context) {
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

    fun getEnergyCapacityLevel(): Int = prefs.getInt("upgrade_energy_cap", 0)
    fun setEnergyCapacityLevel(level: Int) {
        prefs.edit { putInt("upgrade_energy_cap", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getEnergyRecoveryLevel(): Int = prefs.getInt("upgrade_energy_rec", 0)
    fun setEnergyRecoveryLevel(level: Int) {
        prefs.edit { putInt("upgrade_energy_rec", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun getHealthCapacityLevel(): Int = prefs.getInt("upgrade_health_cap", 0)
    fun setHealthCapacityLevel(level: Int) {
        prefs.edit { putInt("upgrade_health_cap", level.coerceIn(0, MAX_UPGRADE_LEVEL)) }
    }

    fun addCoins(amount: Int) {
        if (amount <= 0) return
        prefs.edit { putInt("total_coins", getTotalCoins() + amount) }
    }

    fun canClaimDailyGift(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = prefs.getLong("last_daily_gift_ms", 0L)
        return (nowMs - last) >= 24L * 60L * 60L * 1000L
    }

    fun claimDailyGift(amount: Int = 150, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!canClaimDailyGift(nowMs)) return false
        prefs.edit {
            putLong("last_daily_gift_ms", nowMs)
            putInt("total_coins", getTotalCoins() + amount)
        }
        return true
    }

    fun claimMultiplayerRewardOnce(sessionId: String, amount: Int): Boolean {
        if (sessionId.isBlank() || amount <= 0) return false
        val claimed = prefs.getStringSet("mp_claimed_sessions", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (sessionId in claimed) return false
        claimed.add(sessionId)
        val trimmed = if (claimed.size > 60) claimed.toList().takeLast(60).toSet() else claimed
        prefs.edit {
            putStringSet("mp_claimed_sessions", trimmed)
            putInt("total_coins", getTotalCoins() + amount)
        }
        return true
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
        val healthCapLvl = getHealthCapacityLevel()
        val energyCapLvl = getEnergyCapacityLevel()
        val weaponRepo = WeaponRepository(context)
        val equippedWeaponId = weaponRepo.getEquippedWeaponId()
        val equippedWeaponLevel = if (equippedWeaponId != null) weaponRepo.getWeaponLevel(equippedWeaponId) else 0
        val outfit = CustomizationRepository(context).getOutfit()
        val dressedTemplate = CustomizationRepository.applyOutfitToFighter(template, outfit)

        val attackPower = dressedTemplate.attackPower + (attackLvl * 0.7f)
        val defense = dressedTemplate.defense + (defenseLvl * 0.55f)
        val maxHealth = dressedTemplate.maxHealth + (defenseLvl * 12f) + (healthCapLvl * 20f)
        val maxEnergy = dressedTemplate.maxEnergy + (energyCapLvl * 10f)

        return dressedTemplate.copy(
            name = if (displayName == "Player") template.name else displayName,
            isPlayer = true,
            x = startX,
            y = 0f,
            attackPower = attackPower,
            defense = defense,
            health = maxHealth,
            maxHealth = maxHealth,
            maxEnergy = maxEnergy,
            state = FighterState.IDLE,
            equippedWeaponId = equippedWeaponId,
            equippedWeaponLevel = equippedWeaponLevel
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
        val enCapLvl = getEnergyCapacityLevel()
        val enRecLvl = getEnergyRecoveryLevel()
        val hpCapLvl = getHealthCapacityLevel()

        return listOf(
            UpgradeAttribute(
                id = "attack",
                name = "Attack Power",
                description = "Increases punch, kick, weapon, and combo strike damage.",
                currentLevel = atkLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (atkLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(atkLvl) else 0,
                statBonusText = "+${(atkLvl * 0.7f)} ATK"
            ),
            UpgradeAttribute(
                id = "defense",
                name = "Defence",
                description = "Increases incoming damage mitigation and block resilience.",
                currentLevel = defLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (defLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(defLvl) else 0,
                statBonusText = "+${(defLvl * 0.55f)} DEF, +${defLvl * 12} HP"
            ),
            UpgradeAttribute(
                id = "speed",
                name = "Movement Speed",
                description = "Improves walk speed, dodge readiness, and jump agility.",
                currentLevel = spdLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (spdLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(spdLvl) else 0,
                statBonusText = "+${spdLvl * 4}% Speed"
            ),
            UpgradeAttribute(
                id = "special",
                name = "Special Attack Damage",
                description = "Boosts unique character special and ultimate attack potency.",
                currentLevel = specLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (specLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(specLvl) else 0,
                statBonusText = "+${specLvl * 5}% Skill Damage"
            ),
            UpgradeAttribute(
                id = "energy_capacity",
                name = "Energy Capacity",
                description = "Expands maximum energy bar to chain specials and ultimates.",
                currentLevel = enCapLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (enCapLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(enCapLvl) else 0,
                statBonusText = "+${enCapLvl * 10} Max Energy"
            ),
            UpgradeAttribute(
                id = "energy_recovery",
                name = "Energy Recovery",
                description = "Speeds up passive energy regeneration during combat.",
                currentLevel = enRecLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (enRecLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(enRecLvl) else 0,
                statBonusText = "+${enRecLvl * 0.6f}/s Recovery"
            ),
            UpgradeAttribute(
                id = "health_capacity",
                name = "Health Capacity",
                description = "Increases maximum fighter HP for tough boss & PvP matches.",
                currentLevel = hpCapLvl,
                maxLevel = MAX_UPGRADE_LEVEL,
                cost = if (hpCapLvl < MAX_UPGRADE_LEVEL) getUpgradeCost(hpCapLvl) else 0,
                statBonusText = "+${hpCapLvl * 20} Max HP"
            )
        )
    }

    fun upgradeAttribute(id: String): Boolean {
        val cost = when (id) {
            "attack" -> if (getAttackLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getAttackLevel()) else return false
            "defense" -> if (getDefenseLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getDefenseLevel()) else return false
            "speed" -> if (getSpeedLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getSpeedLevel()) else return false
            "special" -> if (getSpecialLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getSpecialLevel()) else return false
            "energy_capacity" -> if (getEnergyCapacityLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getEnergyCapacityLevel()) else return false
            "energy_recovery" -> if (getEnergyRecoveryLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getEnergyRecoveryLevel()) else return false
            "health_capacity" -> if (getHealthCapacityLevel() < MAX_UPGRADE_LEVEL) getUpgradeCost(getHealthCapacityLevel()) else return false
            else -> return false
        }

        if (deductCoins(cost)) {
            when (id) {
                "attack" -> setAttackLevel(getAttackLevel() + 1)
                "defense" -> setDefenseLevel(getDefenseLevel() + 1)
                "speed" -> setSpeedLevel(getSpeedLevel() + 1)
                "special" -> setSpecialLevel(getSpecialLevel() + 1)
                "energy_capacity" -> setEnergyCapacityLevel(getEnergyCapacityLevel() + 1)
                "energy_recovery" -> setEnergyRecoveryLevel(getEnergyRecoveryLevel() + 1)
                "health_capacity" -> setHealthCapacityLevel(getHealthCapacityLevel() + 1)
            }
            return true
        }
        return false
    }
}
