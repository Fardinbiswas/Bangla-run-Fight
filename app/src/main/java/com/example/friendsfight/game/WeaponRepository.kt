package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Persistent storage for purchased Fighting Mode weapons, level 1-5 upgrades,
 * and currently equipped weapon. Reuses `friends_fight_prefs` without resetting
 * existing coins, characters, or 300-level progression.
 */
class WeaponRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    fun getTotalCoins(): Int = prefs.getInt("total_coins", 100)

    fun getOwnedWeaponIds(): Set<String> {
        return prefs.getStringSet(KEY_OWNED_WEAPONS, emptySet())?.toSet() ?: emptySet()
    }

    fun isOwned(weaponId: String): Boolean = weaponId in getOwnedWeaponIds()

    fun getWeaponLevel(weaponId: String): Int {
        if (!isOwned(weaponId)) return 0
        return prefs.getInt("$KEY_LEVEL_PREFIX$weaponId", 1).coerceIn(1, WeaponCatalog.MAX_WEAPON_LEVEL)
    }

    fun getEquippedWeaponId(): String? {
        val id = prefs.getString(KEY_EQUIPPED_WEAPON, null)
        return if (!id.isNullOrBlank() && isOwned(id)) id else null
    }

    fun getEquippedWeaponDef(): WeaponDef? = WeaponCatalog.findById(getEquippedWeaponId())

    fun getEquippedWeaponLevel(): Int {
        val id = getEquippedWeaponId() ?: return 0
        return getWeaponLevel(id)
    }

    fun purchaseWeapon(weaponId: String): Boolean {
        val def = WeaponCatalog.findById(weaponId) ?: return false
        if (isOwned(weaponId)) return false // Prevent duplicate buying
        val coins = getTotalCoins()
        if (coins < def.price) return false

        val owned = getOwnedWeaponIds().toMutableSet()
        owned.add(weaponId)
        prefs.edit {
            putInt("total_coins", coins - def.price)
            putStringSet(KEY_OWNED_WEAPONS, owned)
            putInt("$KEY_LEVEL_PREFIX$weaponId", 1)
            if (getEquippedWeaponId() == null) {
                putString(KEY_EQUIPPED_WEAPON, weaponId)
            }
        }
        return true
    }

    fun upgradeWeapon(weaponId: String): Boolean {
        val def = WeaponCatalog.findById(weaponId) ?: return false
        if (!isOwned(weaponId)) return false
        val currentLevel = getWeaponLevel(weaponId)
        if (currentLevel >= def.maxLevel) return false
        val cost = def.getUpgradeCost(currentLevel)
        val coins = getTotalCoins()
        if (coins < cost) return false

        prefs.edit {
            putInt("total_coins", coins - cost)
            putInt("$KEY_LEVEL_PREFIX$weaponId", currentLevel + 1)
        }
        return true
    }

    fun equipWeapon(weaponId: String?): Boolean {
        if (weaponId.isNullOrBlank()) {
            prefs.edit { remove(KEY_EQUIPPED_WEAPON) }
            return true
        }
        if (!isOwned(weaponId)) return false
        prefs.edit { putString(KEY_EQUIPPED_WEAPON, weaponId) }
        return true
    }

    companion object {
        private const val KEY_OWNED_WEAPONS = "owned_weapons"
        private const val KEY_LEVEL_PREFIX = "weapon_level_"
        private const val KEY_EQUIPPED_WEAPON = "equipped_weapon_id"
    }
}
