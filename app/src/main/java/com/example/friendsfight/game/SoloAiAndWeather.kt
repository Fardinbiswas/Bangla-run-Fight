package com.example.friendsfight.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Dynamic time-of-day mood & weather system for Run Mode.
 * Pure JVM so transitions, lighting multipliers, and multiplayer overrides can be unit-tested cleanly.
 */
enum class TimeOfDay(
    val label: String,
    val skyMultR: Float,
    val skyMultG: Float,
    val skyMultB: Float,
    val lightMultR: Float,
    val lightMultG: Float,
    val lightMultB: Float,
    val ambientMult: Float,
    val sunY: Float,
    val isDark: Boolean
) {
    DAY("DAY", 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 0.80f, false),
    SUNSET("SUNSET", 1.06f, 0.72f, 0.56f, 1.10f, 0.74f, 0.52f, 0.82f, 0.42f, false),
    NIGHT("NIGHT", 0.22f, 0.28f, 0.48f, 0.42f, 0.50f, 0.78f, 0.48f, 0.76f, true)
}

enum class WeatherKind(
    val label: String,
    val fogMult: Float,
    val rainIntensity: Float,
    val ambientDim: Float
) {
    CLEAR("CLEAR", 1.00f, 0.0f, 1.00f),
    FOG("FOG", 2.35f, 0.0f, 0.90f),
    RAIN("RAIN", 1.65f, 1.0f, 0.78f)
}

class WeatherCycleController(
    private val phaseSeconds: Float = 52f,
    seed: Long = 0L
) {
    private val rng = if (seed != 0L) Random(seed) else Random.Default
    var timeOfDay: TimeOfDay = TimeOfDay.DAY
        private set
    var weatherKind: WeatherKind = WeatherKind.CLEAR
        private set
    var elapsedInCycle: Float = 0f
        private set
    var weatherElapsed: Float = 0f
        private set
    var lockedByRemote: Boolean = false
        private set

    fun reset(seed: Long = 0L) {
        timeOfDay = TimeOfDay.DAY
        weatherKind = WeatherKind.CLEAR
        elapsedInCycle = 0f
        weatherElapsed = 0f
        lockedByRemote = false
    }

    fun applyRemoteOverride(timeName: String, weatherName: String) {
        lockedByRemote = true
        runCatching { TimeOfDay.valueOf(timeName) }.getOrNull()?.let { timeOfDay = it }
        runCatching { WeatherKind.valueOf(weatherName) }.getOrNull()?.let { weatherKind = it }
    }

    fun update(dt: Float) {
        if (lockedByRemote) return
        val safeDt = dt.coerceIn(0f, 0.2f)
        elapsedInCycle += safeDt
        if (elapsedInCycle >= phaseSeconds) {
            elapsedInCycle = 0f
            timeOfDay = when (timeOfDay) {
                TimeOfDay.DAY -> TimeOfDay.SUNSET
                TimeOfDay.SUNSET -> TimeOfDay.NIGHT
                TimeOfDay.NIGHT -> TimeOfDay.DAY
            }
        }
        weatherElapsed += safeDt
        val weatherPhase = phaseSeconds * 0.85f
        if (weatherElapsed >= weatherPhase) {
            weatherElapsed = 0f
            weatherKind = when (weatherKind) {
                WeatherKind.CLEAR -> if (rng.nextFloat() < 0.55f) WeatherKind.RAIN else WeatherKind.FOG
                WeatherKind.RAIN -> WeatherKind.CLEAR
                WeatherKind.FOG -> if (rng.nextFloat() < 0.45f) WeatherKind.RAIN else WeatherKind.CLEAR
            }
        }
    }

    fun setConditionForTest(time: TimeOfDay, weather: WeatherKind) {
        timeOfDay = time
        weatherKind = weather
    }
}

enum class AiRunnerPersonality(
    val displayName: String,
    val baseSpeedOffset: Float,
    val reactionLookaheadZ: Float,
    val overtakeAggression: Float
) {
    SPEEDSTER("Sprinter", 0.55f, 0.22f, 0.80f),
    AGILE("Dodger", 0.15f, 0.27f, 0.55f),
    STEADY("Tactician", -0.20f, 0.24f, 0.40f)
}

data class SoloAiRunner(
    val id: String,
    val name: String,
    val characterId: String,
    val lane: Int,
    val lanePos: Float,
    val distanceMeters: Float,
    val playerY: Float = 0f,
    val velocityY: Float = 0f,
    val baseSpeedMps: Float,
    val personality: AiRunnerPersonality,
    val overtakeBoostTimer: Float = 0f,
    val overtakeCooldown: Float = 3.5f,
    val isDucking: Boolean = false,
    val duckTimer: Float = 0f,
    val dodgeCount: Int = 0,
    val jumpCount: Int = 0
) {
    val isJumping: Boolean get() = playerY > 0.04f
}

/**
 * Intelligent offline AI competing runners for Solo Run Mode.
 * - Distinct character identities, speeds & personalities
 * - Obstacle lookahead: smoothly switches to clear lane or jumps over jumpable barriers/vehicles
 * - Periodic overtaking bursts so races stay exciting without unfair teleporting
 */
class SoloAiRunnerManager {
    private val templates = listOf(
        Triple("ai_riya", "Riya", "riya") to AiRunnerPersonality.SPEEDSTER,
        Triple("ai_joy", "Joy", "joy") to AiRunnerPersonality.AGILE,
        Triple("ai_nakib", "Nakib", "nakib") to AiRunnerPersonality.STEADY,
        Triple("ai_afifa", "Afifa", "afifa") to AiRunnerPersonality.SPEEDSTER
    )

    val runners = ArrayList<SoloAiRunner>(3)

    fun reset(playerCharacterId: String, startDistance: Float = 0f) {
        runners.clear()
        val chosen = templates.filter { it.first.third != playerCharacterId }.take(3)
        chosen.forEachIndexed { idx, (info, personality) ->
            val startLane = when (idx) {
                0 -> CityRunEngine.LANE_LEFT
                1 -> CityRunEngine.LANE_RIGHT
                else -> CityRunEngine.LANE_CENTER
            }
            val startDist = startDistance + when (idx) {
                0 -> 6.5f
                1 -> 12.0f
                else -> -3.5f
            }
            runners.add(
                SoloAiRunner(
                    id = info.first,
                    name = info.second,
                    characterId = info.third,
                    lane = startLane,
                    lanePos = startLane.toFloat(),
                    distanceMeters = startDist,
                    baseSpeedMps = 11.4f + personality.baseSpeedOffset,
                    personality = personality,
                    overtakeCooldown = 4.0f + idx * 2.5f
                )
            )
        }
    }

    /**
     * Advances all AI rivals with lookahead obstacle dodging, jumping, ducking, and fair overtaking.
     * @param playerDist player's current distance in meters
     * @param playerSpeedMps player's current forward speed in m/s
     * @param obstacles active obstacles on the road (shared world coordinates)
     */
    fun update(
        dt: Float,
        playerDist: Float,
        playerSpeedMps: Float,
        obstacles: List<RunObstacle>,
        playerLane: Int,
        difficultyScale: Float = 1.0f
    ) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val clampedDiff = difficultyScale.coerceIn(0.85f, 1.35f)
        for (i in runners.indices) {
            var r = runners[i]
            val deltaToPlayer = r.distanceMeters - playerDist
            // Gentle rubber-band keeping rivals competitively visible (±48m window) without cheating
            val paceAdjust = when {
                deltaToPlayer > 36f -> -1.8f
                deltaToPlayer > 22f -> -0.7f
                deltaToPlayer < -24f -> 2.4f
                deltaToPlayer < -10f -> 0.9f
                else -> 0f
            }

            var boostTimer = (r.overtakeBoostTimer - safeDt).coerceAtLeast(0f)
            var boostCd = (r.overtakeCooldown - safeDt).coerceAtLeast(0f)
            if (boostCd <= 0f && deltaToPlayer in -12f..6f) {
                boostTimer = 1.8f + r.personality.overtakeAggression * 1.1f
                boostCd = 7.5f - r.personality.overtakeAggression * 1.8f
            }
            val boostSpeed = if (boostTimer > 0f) 1.75f else 0f
            val targetSpeed = (playerSpeedMps * 0.96f + r.personality.baseSpeedOffset * clampedDiff + paceAdjust + boostSpeed)
                .coerceIn(8.0f, playerSpeedMps + 4.8f)

            val newDist = r.distanceMeters + targetSpeed * safeDt

            // Lookahead obstacle avoidance using each rival's relative position against road obstacles
            val aiZApprox = CityRunEngine.PLAYER_Z - (r.distanceMeters - playerDist) * 0.015f
            var lane = r.lane
            var py = r.playerY
            var vy = r.velocityY
            var ducking = r.isDucking
            var dTimer = (r.duckTimer - safeDt).coerceAtLeast(0f)
            var jumps = r.jumpCount
            var dodges = r.dodgeCount

            val threat = obstacles.firstOrNull { obs ->
                !obs.passed && obs.laneIndex == lane &&
                    obs.z in (aiZApprox - r.personality.reactionLookaheadZ)..(aiZApprox + 0.03f)
            }
            if (threat != null) {
                if (threat.type.requiresDuck && py <= 0.02f) {
                    ducking = true
                    dTimer = 0.55f
                } else if (threat.type.requiresJump && py <= 0.02f && !threat.type.requiresDuck) {
                    vy = 3.85f
                    py = 0.02f
                    jumps++
                } else {
                    // Pick safest clear adjacent lane (avoiding player lane if already close)
                    val candidates = (0..2).filter { it != lane && abs(it - lane) == 1 }
                    val safeLane = candidates.firstOrNull { cand ->
                        obstacles.none { o -> !o.passed && o.laneIndex == cand && o.z in (aiZApprox - 0.25f)..(aiZApprox + 0.05f) } &&
                            !(cand == playerLane && abs(deltaToPlayer) < 3.5f)
                    } ?: candidates.firstOrNull { cand ->
                        obstacles.none { o -> !o.passed && o.laneIndex == cand && o.z in (aiZApprox - 0.25f)..(aiZApprox + 0.05f) }
                    }
                    if (safeLane != null) {
                        lane = safeLane
                        dodges++
                    } else if (threat.type.requiresJump && py <= 0.02f) {
                        vy = 3.85f
                        py = 0.02f
                        jumps++
                    }
                }
            }

            if (dTimer <= 0f) ducking = false

            if (py > 0f || vy > 0f) {
                vy -= 8.4f * safeDt
                py += vy * safeDt
                if (py <= 0f) {
                    py = 0f
                    vy = 0f
                }
            }

            val lerp = (12f * safeDt).coerceIn(0f, 1f)
            val newLanePos = r.lanePos + (lane - r.lanePos) * lerp

            runners[i] = r.copy(
                lane = lane,
                lanePos = newLanePos,
                distanceMeters = newDist,
                playerY = py,
                velocityY = vy,
                overtakeBoostTimer = boostTimer,
                overtakeCooldown = boostCd,
                isDucking = ducking,
                duckTimer = dTimer,
                dodgeCount = dodges,
                jumpCount = jumps
            )
        }
    }

    /** Returns player's live race rank (1 = leading, 4 = last among 4 runners). */
    fun computePlayerRank(playerDist: Float): Int =
        1 + runners.count { it.distanceMeters > playerDist }
}

/**
 * Dynamic Police Chase event controller for Solo Run Mode.
 * Activates after reaching milestone distances or high-speed/near-miss streaks,
 * bringing a flashing Bangladesh Police patrol cruiser behind the runner.
 */
class PoliceChaseController {
    var active: Boolean = false
        private set
    var remainingSec: Float = 0f
        private set
    var policeWorldZ: Float = 14f // distance behind player (positive = behind camera edge)
        private set
    var nextTriggerDistMeters: Float = 240f
        private set
    var escapesCompleted: Int = 0
        private set
    var sirenCooldown: Float = 0f
        private set

    fun reset() {
        active = false
        remainingSec = 0f
        policeWorldZ = 14f
        nextTriggerDistMeters = 240f
        escapesCompleted = 0
        sirenCooldown = 0f
    }

    /**
     * @return pair(justStarted, justEscaped)
     */
    fun update(
        dt: Float,
        distanceMeters: Float,
        nearMissCount: Int,
        speedRatio: Float,
        hadCollisionRecently: Boolean
    ): Pair<Boolean, Boolean> {
        val safeDt = dt.coerceIn(0f, 0.2f)
        if (sirenCooldown > 0f) sirenCooldown = (sirenCooldown - safeDt).coerceAtLeast(0f)

        var started = false
        var escaped = false

        if (!active) {
            if (distanceMeters >= nextTriggerDistMeters || (nearMissCount >= 3 && distanceMeters >= 110f && nextTriggerDistMeters < 320f)) {
                active = true
                remainingSec = 14.5f
                policeWorldZ = 12f
                nextTriggerDistMeters = distanceMeters + 340f
                started = true
            }
        } else {
            remainingSec -= safeDt
            val targetZ = when {
                hadCollisionRecently -> 2.9f
                speedRatio > 0.72f -> 5.8f
                else -> 4.4f
            }
            policeWorldZ += (targetZ - policeWorldZ) * (safeDt * 2.5f).coerceIn(0f, 1f)
            if (remainingSec <= 0f) {
                active = false
                escapesCompleted++
                escaped = true
                policeWorldZ = 16f
            }
        }
        return started to escaped
    }
}
