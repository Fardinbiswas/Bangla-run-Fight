package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Calendar

enum class RunMissionType(
    val title: String,
    val unit: String,
    val defaultTarget: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val badgeLabel: String
) {
    COLLECT_COINS("COIN COLLECTOR", "", 100, 120, 60, "Gold Gatherer"),
    ROOF_RUN_METERS("TRAIN ROOF RUN", "m", 500, 220, 110, "Roof Sprinter"),
    JUMP_OBSTACLES("OBSTACLE JUMPER", "", 10, 100, 50, "Vault Pro"),
    NO_HIT_DISTANCE("CLEAN RUNNER", "m", 1000, 240, 120, "Untouchable"),
    COLLECT_GOLDEN_COINS("GOLDEN COINS", "", 5, 160, 80, "Star Hunter"),
    LANE_CHANGES("LANE MASTER", "", 30, 110, 55, "Swift Weaver"),
    REWARD_PATH_METERS("COIN STREAK", "m", 300, 180, 90, "Path Finder"),
    JUMP_CARRIAGE_GAPS("GAP JUMPER", "", 5, 200, 100, "Rail Acrobat"),
    AVOID_INCOMING_TRAINS("TRAIN DODGER", "", 3, 180, 90, "Signal Runner"),
    MOVING_TRAIN_COINS("TRAIN LOOT", "", 15, 210, 105, "Express Bandit")
}

data class ActiveRunMission(
    val id: String,
    val type: RunMissionType,
    val target: Int,
    val progress: Int = 0,
    val completed: Boolean = false,
    val rewardClaimed: Boolean = false
) {
    val ratio: Float get() = (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val displayProgress: String
        get() = if (type.unit.isNotEmpty()) "$progress / $target ${type.unit}" else "$progress / $target"
}

enum class DailyMissionKind(
    val title: String,
    val unit: String,
    val target: Int,
    val rewardCoins: Int,
    val rewardXp: Int
) {
    DAILY_COINS("Collect 300 Coins", "", 300, 220, 100),
    DAILY_DISTANCE("Run 2,000 Metres", "m", 2000, 260, 120),
    DAILY_JUMPS("Perform 25 Jumps", "", 25, 180, 85),
    DAILY_ROOF("Train Roof 1,000m", "m", 1000, 320, 150),
    DAILY_CLEAN_RUNS("3 Clean Runs (No Hit)", "", 3, 350, 175),
    DAILY_TRAINS_AVOIDED("Avoid 8 Trains", "", 8, 280, 130)
}

data class DailyMissionState(
    val slotIndex: Int,
    val kind: DailyMissionKind,
    val progress: Int,
    val claimed: Boolean
) {
    val isComplete: Boolean get() = progress >= kind.target
    val ratio: Float get() = (progress.toFloat() / kind.target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

enum class SpecialChallengeType(
    val title: String,
    val subtitle: String,
    val targetLabel: String,
    val targetValue: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val badgeLabel: String
) {
    NONE("Standard Run", "Classic mission-based Bangladeshi run", "", 0, 0, 0, ""),
    RAILWAY_RUSH("Railway Rush", "Survive a heavy railway crossing route", "1200 m", 1200, 300, 150, "Railway Ace"),
    COIN_FRENZY("Coin Frenzy", "Collect golden & trackside coin waves", "180 coins", 180, 260, 130, "Coin Tycoon"),
    ROOF_RUNNER("Roof Runner", "Stay atop moving & parked trains", "450 m roof", 450, 350, 180, "Sky Railer"),
    PERFECT_ESCAPE("Perfect Escape", "Avoid 6 incoming trains without a hit", "6 trains", 6, 400, 200, "Zero Scratch"),
    LONG_DISTANCE("Long Distance Challenge", "Reach 2,500m on one epic run", "2500 m", 2500, 500, 250, "Marathon King")
}

data class RunAchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val current: Int,
    val target: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val claimed: Boolean
) {
    val unlocked: Boolean get() = current >= target
    val ratio: Float get() = (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/**
 * Pure JVM helper logic for deterministic date keys, daily mission selection,
 * active mission generation, and rank calculation (testable without Android Context).
 */
object RunMissionLogic {
    fun dateKeyForCalendar(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format("%04d-%02d-%02d", y, m, d)
    }

    fun selectDailyKindsForDate(dateKey: String): List<DailyMissionKind> {
        val seed = dateKey.hashCode().let { if (it < 0) -it else it }
        val pool = DailyMissionKind.entries
        val first = seed % pool.size
        val second = (seed / 3 + 1) % pool.size
        val third = (seed / 7 + 3) % pool.size
        val picked = LinkedHashSet<DailyMissionKind>()
        picked.add(pool[first])
        picked.add(pool[second])
        picked.add(pool[third])
        var idx = 0
        while (picked.size < 3) {
            picked.add(pool[idx % pool.size])
            idx++
        }
        return picked.toList()
    }

    fun buildActiveMissionsForRun(seed: Int, challenge: SpecialChallengeType): List<ActiveRunMission> {
        val preferred = when (challenge) {
            SpecialChallengeType.RAILWAY_RUSH -> listOf(
                RunMissionType.AVOID_INCOMING_TRAINS,
                RunMissionType.ROOF_RUN_METERS,
                RunMissionType.JUMP_CARRIAGE_GAPS
            )
            SpecialChallengeType.COIN_FRENZY -> listOf(
                RunMissionType.COLLECT_COINS,
                RunMissionType.COLLECT_GOLDEN_COINS,
                RunMissionType.REWARD_PATH_METERS
            )
            SpecialChallengeType.ROOF_RUNNER -> listOf(
                RunMissionType.ROOF_RUN_METERS,
                RunMissionType.JUMP_CARRIAGE_GAPS,
                RunMissionType.MOVING_TRAIN_COINS
            )
            SpecialChallengeType.PERFECT_ESCAPE -> listOf(
                RunMissionType.AVOID_INCOMING_TRAINS,
                RunMissionType.NO_HIT_DISTANCE,
                RunMissionType.JUMP_OBSTACLES
            )
            SpecialChallengeType.LONG_DISTANCE -> listOf(
                RunMissionType.NO_HIT_DISTANCE,
                RunMissionType.LANE_CHANGES,
                RunMissionType.COLLECT_COINS
            )
            SpecialChallengeType.NONE -> {
                val all = RunMissionType.entries
                val s = if (seed < 0) -seed else seed
                // Always include one railway/roof mission, one coin/reward mission, and one action mission
                val railPool = listOf(RunMissionType.ROOF_RUN_METERS, RunMissionType.JUMP_CARRIAGE_GAPS, RunMissionType.AVOID_INCOMING_TRAINS, RunMissionType.MOVING_TRAIN_COINS)
                val coinPool = listOf(RunMissionType.COLLECT_COINS, RunMissionType.COLLECT_GOLDEN_COINS, RunMissionType.REWARD_PATH_METERS)
                val actPool = listOf(RunMissionType.JUMP_OBSTACLES, RunMissionType.NO_HIT_DISTANCE, RunMissionType.LANE_CHANGES)
                listOf(
                    railPool[s % railPool.size],
                    coinPool[(s / 2) % coinPool.size],
                    actPool[(s / 5) % actPool.size]
                ).ifEmpty { all.take(3) }
            }
        }
        return preferred.mapIndexed { i, type ->
            ActiveRunMission(
                id = "${challenge.name}_${i}_${type.name}",
                type = type,
                target = type.defaultTarget
            )
        }
    }

    fun rankForXp(totalXp: Int): Int = (1 + (totalXp.coerceAtLeast(0) / 250)).coerceAtMost(50)
    fun xpIntoCurrentRank(totalXp: Int): Int = totalXp.coerceAtLeast(0) % 250
}

/**
 * Persistent Run Mode repository managing Daily Missions (date-based refresh),
 * Special Challenge completion flags, Lifetime Stats, XP/Rank, Badges, and Achievements.
 * Reuses `friends_fight_prefs` so coins remain synchronized across Fight Mode & Run Mode.
 */
class RunMissionRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    fun todayKey(): String = RunMissionLogic.dateKeyForCalendar(Calendar.getInstance())

    fun ensureDailyRefresh(dateKey: String = todayKey()): String {
        val stored = prefs.getString("run_daily_date", null)
        if (stored != dateKey) {
            prefs.edit {
                putString("run_daily_date", dateKey)
                for (i in 0..2) {
                    putInt("run_daily_prog_$i", 0)
                    putBoolean("run_daily_claimed_$i", false)
                }
            }
        }
        return dateKey
    }

    fun getDailyMissions(dateKey: String = todayKey()): List<DailyMissionState> {
        ensureDailyRefresh(dateKey)
        val kinds = RunMissionLogic.selectDailyKindsForDate(dateKey)
        return kinds.mapIndexed { idx, kind ->
            DailyMissionState(
                slotIndex = idx,
                kind = kind,
                progress = prefs.getInt("run_daily_prog_$idx", 0),
                claimed = prefs.getBoolean("run_daily_claimed_$idx", false)
            )
        }
    }

    fun claimDailyMission(slotIndex: Int, dateKey: String = todayKey()): Boolean {
        val missions = getDailyMissions(dateKey)
        val m = missions.firstOrNull { it.slotIndex == slotIndex } ?: return false
        if (!m.isComplete || m.claimed) return false
        prefs.edit {
            putBoolean("run_daily_claimed_$slotIndex", true)
            putInt("total_coins", prefs.getInt("total_coins", 100) + m.kind.rewardCoins)
            putInt("run_total_xp", prefs.getInt("run_total_xp", 0) + m.kind.rewardXp)
            putInt("run_lifetime_missions", prefs.getInt("run_lifetime_missions", 0) + 1)
        }
        return true
    }

    fun grantSingleReward(rewardKey: String, coins: Int, xp: Int, badge: String? = null): Boolean {
        val prefKey = "run_reward_claimed_$rewardKey"
        if (prefs.getBoolean(prefKey, false)) return false
        val badges = prefs.getStringSet("run_badges", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (!badge.isNullOrBlank()) badges.add(badge)
        prefs.edit {
            putBoolean(prefKey, true)
            putInt("total_coins", prefs.getInt("total_coins", 100) + coins.coerceAtLeast(0))
            putInt("run_total_xp", prefs.getInt("run_total_xp", 0) + xp.coerceAtLeast(0))
            putInt("run_lifetime_missions", prefs.getInt("run_lifetime_missions", 0) + 1)
            putStringSet("run_badges", badges)
        }
        return true
    }

    fun isSpecialChallengeCompleted(type: SpecialChallengeType): Boolean =
        prefs.getBoolean("run_special_done_${type.name}", false)

    fun markSpecialChallengeCompletedOnce(type: SpecialChallengeType): Boolean {
        if (type == SpecialChallengeType.NONE) return false
        if (isSpecialChallengeCompleted(type)) return false
        val badges = prefs.getStringSet("run_badges", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (type.badgeLabel.isNotBlank()) badges.add(type.badgeLabel)
        prefs.edit {
            putBoolean("run_special_done_${type.name}", true)
            putInt("total_coins", prefs.getInt("total_coins", 100) + type.rewardCoins)
            putInt("run_total_xp", prefs.getInt("run_total_xp", 0) + type.rewardXp)
            putInt("run_lifetime_missions", prefs.getInt("run_lifetime_missions", 0) + 1)
            putStringSet("run_badges", badges)
        }
        return true
    }

    fun recordRunSummary(
        distanceMeters: Int,
        coins: Int,
        roofMeters: Int,
        jumps: Int,
        gapsJumped: Int,
        trainsAvoided: Int,
        hadCollision: Boolean,
        missionsCompletedThisRun: Int
    ): List<RunAchievementDef> {
        val dateKey = ensureDailyRefresh()
        val dailyKinds = RunMissionLogic.selectDailyKindsForDate(dateKey)
        val totalCoinsLifetime = prefs.getInt("run_lifetime_coins", 0) + coins
        val totalRoofLifetime = prefs.getInt("run_lifetime_roof_m", 0) + roofMeters
        val totalJumpsLifetime = prefs.getInt("run_lifetime_jumps", 0) + jumps
        val totalGapsLifetime = prefs.getInt("run_lifetime_gaps", 0) + gapsJumped
        val totalTrainsLifetime = prefs.getInt("run_lifetime_trains", 0) + trainsAvoided
        val bestDist = maxOf(prefs.getInt("run_best_distance_m", 0), distanceMeters)
        val bestCleanTrains = if (!hadCollision) {
            maxOf(prefs.getInt("run_best_clean_trains", 0), trainsAvoided)
        } else {
            prefs.getInt("run_best_clean_trains", 0)
        }
        val lifetimeMissions = prefs.getInt("run_lifetime_missions", 0) + missionsCompletedThisRun

        prefs.edit {
            putInt("run_lifetime_coins", totalCoinsLifetime)
            putInt("run_lifetime_roof_m", totalRoofLifetime)
            putInt("run_lifetime_jumps", totalJumpsLifetime)
            putInt("run_lifetime_gaps", totalGapsLifetime)
            putInt("run_lifetime_trains", totalTrainsLifetime)
            putInt("run_best_distance_m", bestDist)
            putInt("run_best_clean_trains", bestCleanTrains)
            putInt("run_lifetime_missions", lifetimeMissions)
            putInt("run_total_xp", prefs.getInt("run_total_xp", 0) + (distanceMeters / 25) + roofMeters / 15)

            dailyKinds.forEachIndexed { idx, kind ->
                val cur = prefs.getInt("run_daily_prog_$idx", 0)
                val add = when (kind) {
                    DailyMissionKind.DAILY_COINS -> coins
                    DailyMissionKind.DAILY_DISTANCE -> distanceMeters
                    DailyMissionKind.DAILY_JUMPS -> jumps
                    DailyMissionKind.DAILY_ROOF -> roofMeters
                    DailyMissionKind.DAILY_CLEAN_RUNS -> if (!hadCollision && distanceMeters >= 150) 1 else 0
                    DailyMissionKind.DAILY_TRAINS_AVOIDED -> trainsAvoided
                }
                putInt("run_daily_prog_$idx", (cur + add).coerceAtMost(kind.target))
            }
        }

        // Evaluate & grant newly earned achievements exactly once
        val newlyEarned = mutableListOf<RunAchievementDef>()
        getAchievements().forEach { ach ->
            if (ach.unlocked && !ach.claimed) {
                prefs.edit {
                    putBoolean("run_ach_claimed_${ach.id}", true)
                    putInt("total_coins", prefs.getInt("total_coins", 100) + ach.rewardCoins)
                    putInt("run_total_xp", prefs.getInt("run_total_xp", 0) + ach.rewardXp)
                }
                newlyEarned.add(ach.copy(claimed = true))
            }
        }
        return newlyEarned
    }

    fun getAchievements(): List<RunAchievementDef> {
        val roof = prefs.getInt("run_lifetime_roof_m", 0)
        val trains = prefs.getInt("run_lifetime_trains", 0)
        val coins = prefs.getInt("run_lifetime_coins", 0)
        val jumps = prefs.getInt("run_lifetime_jumps", 0)
        val bestDist = prefs.getInt("run_best_distance_m", 0)
        val cleanTrains = prefs.getInt("run_best_clean_trains", 0)
        val gaps = prefs.getInt("run_lifetime_gaps", 0)
        val missions = prefs.getInt("run_lifetime_missions", 0)

        fun def(id: String, title: String, desc: String, cur: Int, tgt: Int, c: Int, xp: Int) =
            RunAchievementDef(id, title, desc, cur, tgt, c, xp, prefs.getBoolean("run_ach_claimed_$id", false))

        return listOf(
            def("first_roof_run", "First Train Roof Run", "Run 50m on train roofs", roof, 50, 150, 75),
            def("railway_explorer", "Railway Explorer", "Pass or dodge 15 trains total", trains, 15, 250, 120),
            def("coin_master", "Coin Master", "Collect 1,000 coins in Run Mode", coins, 1000, 300, 150),
            def("jump_expert", "Jump Expert", "Clear 100 obstacles with jumps", jumps, 100, 200, 100),
            def("long_distance", "Long Distance Runner", "Reach 3,000m in a single run", bestDist, 3000, 450, 220),
            def("perfect_escape", "Perfect Escape", "Avoid 10 trains cleanly in a run", cleanTrains, 10, 350, 180),
            def("train_gap_master", "Train Gap Master", "Jump 20 train carriage gaps", gaps, 20, 300, 150),
            def("mission_champion", "Mission Champion", "Complete 10 Run missions", missions, 10, 500, 250)
        )
    }

    fun getTotalXp(): Int = prefs.getInt("run_total_xp", 0)
    fun getRank(): Int = RunMissionLogic.rankForXp(getTotalXp())
    fun getBadges(): Set<String> = prefs.getStringSet("run_badges", emptySet()) ?: emptySet()
    fun getTotalCoins(): Int = prefs.getInt("total_coins", 100)
}
