package com.example.friendsfight.game

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Permanent user-selectable rendering quality mode for Bangla City Protector.
 * EXISTING preserves the original lightweight pipeline pixel-for-pixel.
 * SUPER enables high-detail Bangladesh village/city/hill 3D assets, procedural
 * 1024px textures, dappled sunlight shadows, puddles, electric poles & wires,
 * mosquito/mosque landmarks, golden-hour lighting, and aerial haze.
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
        subtitle = "Original lightweight graphics • Fast & smooth on all devices",
        badge = "CLASSIC"
    ),
    SUPER(
        storageKey = "super",
        title = "Super Graphics",
        subtitle = "Realistic Bangladesh village, shadows, textures, sky & landmarks",
        badge = "NEW"
    );

    companion object {
        fun fromStorageKey(key: String?): GraphicsQualityMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: EXISTING
    }
}

/**
 * Persists graphics quality selection permanently across app restarts without touching
 * player coins, missions, levels, outfits, or saved progress.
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

    fun isSuperGraphics(): Boolean = getMode() == GraphicsQualityMode.SUPER

    /**
     * Checks whether the current Android device has low RAM and may struggle with Super Graphics.
     * Returns a friendly warning string or null if hardware looks comfortable.
     */
    fun getLowEndWarning(): String? {
        return try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val totalMb = info.totalMem / (1024L * 1024L)
            if (am.isLowRamDevice || totalMb in 1L..3200L) {
                "This device has ${totalMb} MB RAM. If Super Graphics feels slow, switch back to Existing Graphics."
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "friends_fight_prefs"
        const val KEY_GRAPHICS_MODE = "graphics_quality_mode"
    }
}
