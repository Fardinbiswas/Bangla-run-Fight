package com.example.friendsfight.extra

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.friendsfight.game.GraphicsQualityMode
import org.json.JSONArray
import org.json.JSONObject

data class ChessMatchRecord(
    val timestampMs: Long,
    val modeLabel: String,
    val whiteName: String,
    val blackName: String,
    val result: String, // "WHITE", "BLACK", "DRAW"
    val movesCount: Int
)

data class BounceLevelProgress(
    val levelNumber: Int,
    val stars: Int = 0,
    val bestRings: Int = 0,
    val bestTimeMs: Long = 0L
)

/**
 * Completely isolated, versioned local persistence for Extra Games
 * (Chess, Ludo, Bounce Adventure). NEVER touches Bangla Run's "friends_fight_prefs".
 */
class ExtraGameStore(context: Context) {
    companion object {
        const val PREFS_NAME = "bangla_extra_games_prefs"
        const val KEY_SCHEMA_VERSION = "schema_version"
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_CHESS_HISTORY = 25
        const val TOTAL_BOUNCE_LEVELS = 36
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
        migrateIfNeeded(it)
    }

    private fun migrateIfNeeded(p: SharedPreferences) {
        val ver = p.getInt(KEY_SCHEMA_VERSION, 0)
        if (ver < CURRENT_SCHEMA_VERSION) {
            p.edit {
                putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION)
                if (!p.contains("bounce_unlocked_level")) putInt("bounce_unlocked_level", 1)
                if (!p.contains("bounce_graphics_mode")) putString("bounce_graphics_mode", GraphicsQualityMode.SUPER.name)
            }
        }
    }

    // === CHESS PROGRESS ===
    fun getChessWins(): Int = prefs.getInt("chess_wins", 0)
    fun getChessLosses(): Int = prefs.getInt("chess_losses", 0)
    fun getChessDraws(): Int = prefs.getInt("chess_draws", 0)
    fun getChessAiDifficulty(): Int = prefs.getInt("chess_ai_diff", 1).coerceIn(0, 2)
    fun setChessAiDifficulty(diff: Int) = prefs.edit { putInt("chess_ai_diff", diff.coerceIn(0, 2)) }

    fun recordChessMatch(record: ChessMatchRecord, localOutcome: String) {
        val history = getChessHistory().toMutableList()
        history.add(0, record)
        val trimmed = history.take(MAX_CHESS_HISTORY)
        val arr = JSONArray()
        trimmed.forEach { r ->
            arr.put(JSONObject().apply {
                put("t", r.timestampMs)
                put("m", r.modeLabel)
                put("w", r.whiteName)
                put("b", r.blackName)
                put("r", r.result)
                put("n", r.movesCount)
            })
        }
        prefs.edit {
            putString("chess_history_json", arr.toString())
            when (localOutcome) {
                "WIN" -> putInt("chess_wins", getChessWins() + 1)
                "LOSS" -> putInt("chess_losses", getChessLosses() + 1)
                "DRAW" -> putInt("chess_draws", getChessDraws() + 1)
            }
        }
    }

    fun getChessHistory(): List<ChessMatchRecord> {
        val raw = prefs.getString("chess_history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ChessMatchRecord(
                            timestampMs = o.optLong("t", 0L),
                            modeLabel = o.optString("m", "Chess"),
                            whiteName = o.optString("w", "White"),
                            blackName = o.optString("b", "Black"),
                            result = o.optString("r", "DRAW"),
                            movesCount = o.optInt("n", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // === LUDO PROGRESS ===
    fun getLudoMatchesPlayed(): Int = prefs.getInt("ludo_matches", 0)
    fun getLudoWins(): Int = prefs.getInt("ludo_wins", 0)
    fun getLudoCaptures(): Int = prefs.getInt("ludo_captures", 0)

    fun recordLudoResult(won: Boolean, captures: Int) {
        prefs.edit {
            putInt("ludo_matches", getLudoMatchesPlayed() + 1)
            if (won) putInt("ludo_wins", getLudoWins() + 1)
            if (captures > 0) putInt("ludo_captures", getLudoCaptures() + captures)
        }
    }

    // === BOUNCE ADVENTURE PROGRESS ===
    fun getBounceUnlockedLevel(): Int = prefs.getInt("bounce_unlocked_level", 1).coerceIn(1, TOTAL_BOUNCE_LEVELS)
    fun getBounceTotalRings(): Int = prefs.getInt("bounce_total_rings", 0)
    fun getBounceBestScore(): Int = prefs.getInt("bounce_best_score", 0)

    fun getBounceGraphicsMode(): GraphicsQualityMode {
        val raw = prefs.getString("bounce_graphics_mode", GraphicsQualityMode.SUPER.name)
        return runCatching { GraphicsQualityMode.valueOf(raw ?: GraphicsQualityMode.SUPER.name) }
            .getOrDefault(GraphicsQualityMode.SUPER)
    }

    fun setBounceGraphicsMode(mode: GraphicsQualityMode) {
        prefs.edit { putString("bounce_graphics_mode", mode.name) }
    }

    fun getBounceLevelProgress(levelNumber: Int): BounceLevelProgress {
        val key = "bounce_lvl_$levelNumber"
        val stars = prefs.getInt("${key}_stars", 0)
        val rings = prefs.getInt("${key}_rings", 0)
        val timeMs = prefs.getLong("${key}_time", 0L)
        return BounceLevelProgress(levelNumber, stars, rings, timeMs)
    }

    fun getTotalBounceStars(): Int {
        var sum = 0
        for (i in 1..TOTAL_BOUNCE_LEVELS) {
            sum += prefs.getInt("bounce_lvl_${i}_stars", 0)
        }
        return sum
    }

    fun recordBounceCompletion(levelNumber: Int, starsEarned: Int, ringsCollected: Int, timeMs: Long) {
        val clampedLvl = levelNumber.coerceIn(1, TOTAL_BOUNCE_LEVELS)
        val prev = getBounceLevelProgress(clampedLvl)
        val nextUnlocked = maxOf(getBounceUnlockedLevel(), (clampedLvl + 1).coerceAtMost(TOTAL_BOUNCE_LEVELS))
        val ringDelta = (ringsCollected - prev.bestRings).coerceAtLeast(0)
        val newScore = ringsCollected * 100 + starsEarned * 250 + ((90_000L - timeMs.coerceAtMost(90_000L)) / 20L).toInt()
        prefs.edit {
            putInt("bounce_unlocked_level", nextUnlocked)
            putInt("bounce_lvl_${clampedLvl}_stars", maxOf(prev.stars, starsEarned.coerceIn(1, 3)))
            putInt("bounce_lvl_${clampedLvl}_rings", maxOf(prev.bestRings, ringsCollected))
            if (prev.bestTimeMs == 0L || timeMs < prev.bestTimeMs) {
                putLong("bounce_lvl_${clampedLvl}_time", timeMs)
            }
            if (ringDelta > 0) {
                putInt("bounce_total_rings", getBounceTotalRings() + ringDelta)
            }
            if (newScore > getBounceBestScore()) {
                putInt("bounce_best_score", newScore)
            }
        }
    }
}
