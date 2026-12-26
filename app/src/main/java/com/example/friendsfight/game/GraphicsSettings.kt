package com.example.friendsfight.game

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Permanent user-selectable rendering quality mode for Bangla City Protector.
 * EXISTING preserves the original lightweight pipeline pixel-for-pixel.
 * SUPER enables high-detail Bangladesh village/city/hill 3D assets, baked
 * puddle & leaf-shadow textures, utility poles & wires, mosque minaret,
 * golden-hour lighting, and smart device-aware adaptive LOD tiers.
 */
enum class GraphicsQualityMode(
    val storageKey: String,
    val title: String,
    val subtitle: String,
    val badge: String
) {
    EXISTING(
        storageKey = "existing",
        title = "Existing Graphics",
        subtitle = "Original lightweight graphics - fast & smooth on all devices",
        badge = "CLASSIC"
    ),
    SUPER(
        storageKey = "super",
        title = "Super Graphics",
        subtitle = "Detailed Bangladesh scenery, shadows, textures & smart LOD",
        badge = "NEW"
    );

    companion object {
        fun fromStorageKey(key: String?): GraphicsQualityMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: EXISTING
    }
}

/**
 * Adaptive quality sub-tiers inside SUPER GRAPHICS (never replaces Existing Graphics).
 */
enum class SuperQualityTier(
    val storageKey: String,
    val label: String,
    val minSegment: Int,       // How far ahead (-Z) segments render
    val drawOverheadWires: Boolean,
    val drawFineClutter: Boolean,
    val farClipZ: Float
) {
    AUTO("auto", "Auto", -5, true, true, 128f),
    SUPER_LOW("low", "Super Low", -4, false, false, 96f),
    SUPER_MEDIUM("medium", "Super Medium", -5, true, false, 118f),
    SUPER_HIGH("high", "Super High", -7, true, true, 142f);

    fun stepDown(): SuperQualityTier = when (this) {
        SUPER_HIGH -> SUPER_MEDIUM
        SUPER_MEDIUM -> SUPER_LOW
        SUPER_LOW -> SUPER_LOW
        AUTO -> SUPER_LOW
    }

    companion object {
        fun fromStorageKey(key: String?): SuperQualityTier =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Persists graphics quality & optional performance indicator preferences permanently
 * across app restarts without touching player coins, missions, levels, or save data.
 */
class GraphicsSettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMode(): GraphicsQualityMode =
        GraphicsQualityMode.fromStorageKey(prefs.getString(KEY_GRAPHICS_MODE, GraphicsQualityMode.EXISTING.storageKey))

    fun setMode(mode: GraphicsQualityMode) {
        prefs.edit { putString(KEY_GRAPHICS_MODE, mode.storageKey) }
    }

    fun getSuperTier(): SuperQualityTier =
        SuperQualityTier.fromStorageKey(prefs.getString(KEY_SUPER_TIER, SuperQualityTier.AUTO.storageKey))

    fun setSuperTier(tier: SuperQualityTier) {
        prefs.edit { putString(KEY_SUPER_TIER, tier.storageKey) }
    }

    fun isShowFpsEnabled(): Boolean = prefs.getBoolean(KEY_SHOW_FPS, false)

    fun setShowFpsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SHOW_FPS, enabled) }
    }

    fun isSuperGraphics(): Boolean = getMode() == GraphicsQualityMode.SUPER

    fun getTotalRamMb(): Long {
        return try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4096L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            (info.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        } catch (_: Exception) {
            4096L
        }
    }

    fun resolveEffectiveSuperTier(requested: SuperQualityTier = getSuperTier()): SuperQualityTier {
        if (requested != SuperQualityTier.AUTO) return requested
        return try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val ramMb = getTotalRamMb()
            when {
                am?.isLowRamDevice == true || ramMb < 3800L -> SuperQualityTier.SUPER_LOW
                ramMb < 6200L -> SuperQualityTier.SUPER_MEDIUM
                else -> SuperQualityTier.SUPER_HIGH
            }
        } catch (_: Exception) {
            SuperQualityTier.SUPER_MEDIUM
        }
    }

    fun getLowEndWarning(): String? {
        val ramMb = getTotalRamMb()
        return if (ramMb in 1L..3200L) {
            "Detected ${ramMb} MB RAM — Auto will select Super Low for smooth performance."
        } else {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "friends_fight_prefs"
        const val KEY_GRAPHICS_MODE = "graphics_quality_mode"
        const val KEY_SUPER_TIER = "super_graphics_tier"
        const val KEY_SHOW_FPS = "show_fps_indicator"
    }
}
