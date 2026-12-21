package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class CityType(val cityName: String, val description: String, val primaryColor: Color) {
    DHAKA("DHAKA", "Urban roads, busy traffic (buses, cars, rickshaws, CNGs), flyovers & city towers", Color(0xFFE94560)),
    RAJBARI("RAJBARI", "Open countryside roads, lush greenery, village cottages, rivers & bridges", Color(0xFF2E7D32)),
    GAZIPUR("GAZIPUR", "Green industrial outskirts, wide highways, trucks, factories & brick kilns", Color(0xFFFF9800)),
    BANGLADESHI_VILLAGE(
        "BANGLADESHI VILLAGE",
        "Dirt roads, green paddy fields, Date Palm Road, mud & tin houses, ponds & railway crossings",
        Color(0xFF43A047)
    )
}

enum class RunnerState {
    RUNNING, JUMPING, FALLING, LANDING, DUCKING, TRIPPED, CAUGHT_BY_DOG, GAME_OVER
}

enum class PowerUpType(
    val displayName: String,
    val maxDuration: Float = 25.0f,
    val isVehicleOrFlight: Boolean = true
) {
    MOTORBIKE("MOTORCYCLE", 25.0f, true),
    BICYCLE("BICYCLE", 25.0f, true),
    JETPACK("JETPACK FLYING", 25.0f, true),
    COIN_MAGNET("COIN MAGNET", 16.0f, false),
    SCORE_MULTIPLIER("2X SCORE", 16.0f, false),
    SHIELD("ENERGY SHIELD", 18.0f, false),
    SUPER_JUMP("SUPER JUMP", 16.0f, false),
    SPEED_BOOST("SPEED BOOST", 10.0f, false),
    RAILWAY_BONUS("RAILWAY 3X", 18.0f, false)
}

enum class ObstacleType(
    val requiresJump: Boolean,
    val requiresDuck: Boolean,
    val jumpClearance: Float,
    val halfDepthZ: Float = 0.028f
) {
    BUS(requiresJump = false, requiresDuck = false, jumpClearance = 99f, halfDepthZ = 0.036f),
    CAR(requiresJump = false, requiresDuck = false, jumpClearance = 99f, halfDepthZ = 0.030f),
    TRUCK(requiresJump = false, requiresDuck = false, jumpClearance = 99f, halfDepthZ = 0.036f),
    CNG(requiresJump = true, requiresDuck = false, jumpClearance = 0.24f, halfDepthZ = 0.026f),
    RICKSHAW(requiresJump = true, requiresDuck = false, jumpClearance = 0.22f, halfDepthZ = 0.025f),
    BICYCLE(requiresJump = true, requiresDuck = false, jumpClearance = 0.19f, halfDepthZ = 0.022f),
    MOTORCYCLE(requiresJump = true, requiresDuck = false, jumpClearance = 0.21f, halfDepthZ = 0.024f),
    TRACTOR(requiresJump = false, requiresDuck = false, jumpClearance = 99f, halfDepthZ = 0.034f),
    BARRIER(requiresJump = true, requiresDuck = false, jumpClearance = 0.18f, halfDepthZ = 0.020f),
    OVERHEAD_SIGN(requiresJump = false, requiresDuck = true, jumpClearance = 99f, halfDepthZ = 0.022f),
    // New railway ground & overhead obstacles
    RAILWAY_BARRIER(requiresJump = true, requiresDuck = false, jumpClearance = 0.19f, halfDepthZ = 0.020f),
    TRACK_CRATE(requiresJump = true, requiresDuck = false, jumpClearance = 0.21f, halfDepthZ = 0.024f),
    STATION_OVERHEAD(requiresJump = false, requiresDuck = true, jumpClearance = 99f, halfDepthZ = 0.022f)
}

enum class TrainKind(val displayName: String) {
    PASSENGER("Passenger Train"),
    EXPRESS("Sonar Bangla Express"),
    COMMUTER("Local Commuter"),
    FREIGHT("Freight Train"),
    SPECIAL_EVENT("Victory Express")
}

enum class TrainMovement {
    STATIONARY,
    INCOMING,
    STATION_ARRIVE
}

data class TrainCarriage(
    val id: Long,
    val trainGroupId: Long,
    val laneIndex: Int,
    val kind: TrainKind,
    val movement: TrainMovement,
    val zFront: Float,          // Leading edge closer to player (+Z)
    val zBack: Float,           // Trailing edge further toward horizon (-Z)
    val hasRamp: Boolean,       // Sloped front ramp allowing smooth ground -> roof climb
    val rampLength: Float = CityRunEngine.TRAIN_RAMP_LENGTH,
    val isLocomotive: Boolean = false,
    val speedDelta: Float = 0f, // Extra +Z speed for incoming/moving trains
    val hasRoofVent: Boolean = false,
    val roofVentFrac: Float = 0.52f, // 0..1 from front toward back (after ramp if any)
    val countedPassed: Boolean = false,
    val warnedHorn: Boolean = false
)

data class RunObstacle(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val type: ObstacleType,
    val passed: Boolean = false
)

data class RunCoin(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val heightOffset: Float = 0f,
    val collected: Boolean = false,
    val isGolden: Boolean = false,
    val isOnMovingTrain: Boolean = false
)

data class RunPowerUp(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val type: PowerUpType,
    val heightOffset: Float = 0f,
    val collected: Boolean = false
)

data class RunnerParticle(
    val id: Long,
    val lanePos: Float,
    val z: Float,
    val yOffset: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val color: Color
)

class CityRunEngine(
    val city: CityType,
    val character: Fighter,
    context: Context,
    val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE
) {
    companion object {
        const val LANE_LEFT = 0
        const val LANE_CENTER = 1
        const val LANE_RIGHT = 2
        const val PLAYER_Z = 0.86f
        const val COLLISION_HALF_DEPTH = 0.028f
        const val COIN_HALF_DEPTH = 0.044f
        const val POWERUP_HALF_DEPTH = 0.048f
        const val MAX_POWERUP_DURATION = 25.0f
        const val LANDING_PROTECTION_DURATION = 5.0f

        // Train geometry & roof physics (synchronized with CityRunGLView & WorldProps3DRenderer)
        const val TRAIN_ROOF_Y = 1.08f
        const val TRAIN_CARRIAGE_LEN = 0.25f
        const val TRAIN_CARRIAGE_GAP = 0.052f
        const val TRAIN_RAMP_LENGTH = 0.095f
        const val ROOF_VENT_CLEARANCE = 0.17f

        // Ground detection & jump/landing state-machine constants
        const val GROUND_EPSILON = 0.008f
        const val JUMP_GROUND_TOLERANCE = 0.06f
        const val LANDING_DURATION = 0.16f

        /**
         * Returns true if the runner is in an airborne vertical movement state.
         */
        fun isAirborneState(state: RunnerState): Boolean =
            state == RunnerState.JUMPING || state == RunnerState.FALLING

        /**
         * Pure JVM helper to keep runnerState synchronized with vertical physics invariants
         * so a grounded character can NEVER remain stuck in JUMPING or FALLING.
         */
        fun resolveGroundedRecoveryState(
            currentState: RunnerState,
            duckTimer: Float,
            landingStateTimer: Float
        ): RunnerState = when {
            currentState == RunnerState.TRIPPED ||
                currentState == RunnerState.CAUGHT_BY_DOG ||
                currentState == RunnerState.GAME_OVER -> currentState
            duckTimer > 0f -> RunnerState.DUCKING
            landingStateTimer > 0f -> RunnerState.LANDING
            else -> RunnerState.RUNNING
        }

        /**
         * Smooth, fair speed curve so 500m..10,000m runs remain playable with generous reaction time.
         */
        fun computeSpeedForDistance(distanceMeters: Float): Float {
            val d = distanceMeters.coerceAtLeast(0f)
            val curve = d / (d + 2600f)
            val mildTail = (d / 18000f).coerceAtMost(0.06f)
            return (0.38f + 0.31f * curve + mildTail).coerceIn(0.38f, 0.74f)
        }

        /**
         * Computes the ground/ramp/roof support surface height at (lane, z).
         * Returns null when over a gap between carriages or empty track.
         */
        fun computeTrainSupport(
            carriages: List<TrainCarriage>,
            lane: Int,
            z: Float
        ): Pair<Float, TrainCarriage?> {
            for (c in carriages) {
                if (c.laneIndex != lane) continue
                if (z <= c.zFront && z >= c.zBack) {
                    if (c.hasRamp) {
                        val rampEnd = c.zFront - c.rampLength
                        if (z > rampEnd) {
                            val t = ((c.zFront - z) / c.rampLength.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                            return (TRAIN_ROOF_Y * t) to c
                        }
                    }
                    return TRAIN_ROOF_Y to c
                }
            }
            return 0f to null
        }

        /**
         * True when switching laterally into targetLane while below roof height would clip into
         * the solid flank of a train carriage (excluding the low foot of a ramp).
         */
        fun isBlockedByTrainSideWall(
            carriages: List<TrainCarriage>,
            targetLane: Int,
            z: Float,
            playerY: Float
        ): Boolean {
            if (playerY >= TRAIN_ROOF_Y - 0.18f) return false
            for (c in carriages) {
                if (c.laneIndex != targetLane) continue
                if (z <= c.zFront - 0.01f && z >= c.zBack + 0.01f) {
                    val (supY, _) = computeTrainSupport(listOf(c), targetLane, z)
                    if (c.hasRamp && z > c.zFront - c.rampLength && playerY >= supY - 0.22f) {
                        return false
                    }
                    return true
                }
            }
            return false
        }
    }

    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)
    val missionRepo = RunMissionRepository(context)
    val audioManager = AudioManager(context)

    // Strict 3-lane integer (0 = LEFT, 1 = CENTER, 2 = RIGHT)
    var playerLane by mutableIntStateOf(LANE_CENTER)
    var visualLanePos by mutableFloatStateOf(LANE_CENTER.toFloat())
    var laneTilt by mutableFloatStateOf(0f)

    // Jump, Slide & Roof Support physics
    // Jump, Fall, Land & Slide physics
    var playerY by mutableFloatStateOf(0f)
    var playerVelocityY by mutableFloatStateOf(0f)
    var currentSupportY by mutableFloatStateOf(0f)
    var runnerState by mutableStateOf(RunnerState.RUNNING)
    var duckTimer by mutableFloatStateOf(0f)
    var landingStateTimer by mutableFloatStateOf(0f)
    var invulnerableTimer by mutableFloatStateOf(0f)

    // Train & Railway live state
    var trains by mutableStateOf(listOf<TrainCarriage>())
    var railwaySectionActive by mutableStateOf(false)
    var onTrainRoof by mutableStateOf(false)
    var onMovingTrain by mutableStateOf(false)
    var incomingTrainWarningLane by mutableIntStateOf(-1)
    private var lastCarriageGroupOnRoof: Long = -1L
    private var lastCarriageIdOnRoof: Long = -1L
    private var wasAirborneOverGap = false
    private var gapCandidateGroupId = -1L
    private var gapCandidatePrevCarriageId = -1L
    private var railwayNextStartDist = 110f
    private var railwayEndDist = 0f
    private var trainRoofVoiceCooldown = 0f
    private var trainWarnVoiceCooldown = 0f
    private var trainHornCooldown = 0f
    private var trainPassSfxCooldown = 0f
    private var nextTrainGroupId = 1L
    private var nextCarriageId = 1L
    private var trainSpawnCooldown = 0f

    // Vehicle / Flight Power-Up State (25s)
    var activePowerUp by mutableStateOf<PowerUpType?>(null)
    var powerUpTimeRemaining by mutableFloatStateOf(0f)
    var isLandingFromFlight by mutableStateOf(false)
    var landingProtectionActive by mutableStateOf(false)
    var landingProtectionTimer by mutableFloatStateOf(0f)
    var protectedHitConsumed by mutableStateOf(false)
    var landingHitFlashTimer by mutableFloatStateOf(0f)
    var lastPowerUpHudLabel by mutableStateOf("")
    var hornCooldownTimer by mutableFloatStateOf(0f)

    // Secondary Utility Bonus Power-Up (Magnet / 2x Score / Shield / Super Jump / Speed Boost / Railway 3x)
    var activeBonusPowerUp by mutableStateOf<PowerUpType?>(null)
    var bonusPowerUpTimeRemaining by mutableFloatStateOf(0f)
    var bonusShieldHitsLeft by mutableIntStateOf(0)

    // River Bridge, Village Biome & Centralized Map-Specific Environment Rotation
    val envManager = RunEnvironmentManager(city, specialChallenge)
    var currentEnvironmentKind by mutableStateOf(envManager.currentKind)
    var envTransitionProgress by mutableFloatStateOf(0f)
    var bridgeSectionActive by mutableStateOf(false)
    var bridgeProgress by mutableFloatStateOf(0f)
    var datePalmRoadActive by mutableStateOf(false)
    var paddyFieldSectionActive by mutableStateOf(false)

    // Optional lightweight SFX hook for Hotspot / LAN multiplayer race synchronization
    var onLocalSfxTriggered: ((String) -> Unit)? = null

    private fun playSfx(effectKey: String) {
        audioManager.playSoundEffect(effectKey)
        onLocalSfxTriggered?.invoke(effectKey)
    }

    // Core Metrics & Mission Tracking
    var distanceMeters by mutableFloatStateOf(0f)
    var score by mutableIntStateOf(0)
    var bonusScoreAccum by mutableIntStateOf(0)
    var coinsCollected by mutableIntStateOf(0)
    var goldenCoinsCollected by mutableIntStateOf(0)
    var roofRunMeters by mutableFloatStateOf(0f)
    var obstaclesJumped by mutableIntStateOf(0)
    var laneChangeCount by mutableIntStateOf(0)
    var rewardPathMeters by mutableFloatStateOf(0f)
    private var rewardPathActiveTimer = 0f
    var carriageGapsJumped by mutableIntStateOf(0)
    var trainsAvoided by mutableIntStateOf(0)
    var movingTrainCoins by mutableIntStateOf(0)
    var hadCollisionThisRun by mutableStateOf(false)
    var noHitDistanceMeters by mutableFloatStateOf(0f)
    var missionsCompletedThisRun by mutableIntStateOf(0)
    var xpEarnedThisRun by mutableIntStateOf(0)
    var specialChallengeCompleted by mutableStateOf(false)
    var newAchievements by mutableStateOf(listOf<RunAchievementDef>())

    var activeMissions by mutableStateOf(listOf<ActiveRunMission>())
    var eventBannerText by mutableStateOf("")
    private var eventBannerTimer = 0f

    var bestScore by mutableIntStateOf(prefs.getInt("city_run_best_score", 0))
    var missionTargetMeters by mutableIntStateOf(500)
    val missionProgress: Float get() = (distanceMeters / missionTargetMeters.coerceAtLeast(1)).coerceIn(0f, 1f)

    var runSpeedZ by mutableFloatStateOf(0.38f)
    var obstacles by mutableStateOf(listOf<RunObstacle>())
    var coins by mutableStateOf(listOf<RunCoin>())
    var powerUps by mutableStateOf(listOf<RunPowerUp>())
    var particles by mutableStateOf(listOf<RunnerParticle>())
    var animTime by mutableFloatStateOf(0f)
    var frameTick by mutableLongStateOf(0L)

    // AVI Dog System
    var dogZ by mutableFloatStateOf(PLAYER_Z + 0.11f)
    var dogChasingAtStart by mutableStateOf(value = true)
    var dogStartTimer by mutableFloatStateOf(4.5f)
    private var dogBarkCooldown = 1.4f
    private var dogCatchTimer = 0f

    // Bengali Speech Announcements & Anti-Overlap Cooldowns
    var banglaAnnouncementText by mutableStateOf("")
    private var banglaTextTimer = 0f
    private var banglaSpeechCooldown = 0f
    private var coinSpeechCooldown = 0f
    private var dangerSpeechCooldown = 0f
    private var next10SecInterval = 10f

    private var nextObstacleId = 0L
    private var nextCoinId = 0L
    private var nextPowerUpId = 0L
    private var nextParticleId = 0L
    private var spawnDistanceAccum = 0f
    private var lastSafeLane = LANE_CENTER
    private var runSeedCounter = 0

    @Volatile var isPaused: Boolean = false
        private set

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            audioManager.pauseBackgroundMusic()
        } else if (runnerState != RunnerState.GAME_OVER) {
            audioManager.startBackgroundMusic(AudioManager.AudioMode.CITY_RUN)
        }
    }

    private fun announceBangla(text: String, duration: Float = 2.2f, force: Boolean = false) {
        if (!force && banglaSpeechCooldown > 0f) return
        banglaAnnouncementText = text
        banglaTextTimer = duration
        banglaSpeechCooldown = 4.2f
        audioManager.speakBangla(text)
    }

    private fun showEventBanner(text: String, duration: Float = 2.0f) {
        eventBannerText = text
        eventBannerTimer = duration
    }

    fun startRun() {
        playerLane = LANE_CENTER
        visualLanePos = LANE_CENTER.toFloat()
        laneTilt = 0f
        playerY = 0f
        playerVelocityY = 0f
        currentSupportY = 0f
        runnerState = RunnerState.RUNNING
        duckTimer = 0f
        landingStateTimer = 0f
        invulnerableTimer = 0f

        trains = emptyList()
        railwaySectionActive = specialChallenge == SpecialChallengeType.RAILWAY_RUSH || specialChallenge == SpecialChallengeType.ROOF_RUNNER
        onTrainRoof = false
        onMovingTrain = false
        incomingTrainWarningLane = -1
        lastCarriageGroupOnRoof = -1L
        lastCarriageIdOnRoof = -1L
        wasAirborneOverGap = false
        gapCandidateGroupId = -1L
        gapCandidatePrevCarriageId = -1L
        railwayNextStartDist = if (railwaySectionActive) 18f else 75f
        railwayEndDist = if (railwaySectionActive) 220f else 0f
        trainSpawnCooldown = if (railwaySectionActive) 1.0f else 0f
        trainRoofVoiceCooldown = 0f
        trainWarnVoiceCooldown = 0f
        trainHornCooldown = 0f
        trainPassSfxCooldown = 0f

        activePowerUp = null
        powerUpTimeRemaining = 0f
        isLandingFromFlight = false
        landingProtectionActive = false
        landingProtectionTimer = 0f
        protectedHitConsumed = false
        landingHitFlashTimer = 0f
        lastPowerUpHudLabel = ""
        hornCooldownTimer = 0f

        activeBonusPowerUp = null
        bonusPowerUpTimeRemaining = 0f
        bonusShieldHitsLeft = 0

        envManager.reset()
        currentEnvironmentKind = envManager.currentKind
        envTransitionProgress = 0f
        railwaySectionActive = envManager.currentKind.isTrainZone
        bridgeSectionActive = envManager.currentKind.isRiverZone
        bridgeProgress = 0f
        datePalmRoadActive = false
        paddyFieldSectionActive = false

        distanceMeters = 0f
        score = 0
        bonusScoreAccum = 0
        coinsCollected = 0
        goldenCoinsCollected = 0
        roofRunMeters = 0f
        obstaclesJumped = 0
        laneChangeCount = 0
        rewardPathMeters = 0f
        rewardPathActiveTimer = 0f
        carriageGapsJumped = 0
        trainsAvoided = 0
        movingTrainCoins = 0
        hadCollisionThisRun = false
        noHitDistanceMeters = 0f
        missionsCompletedThisRun = 0
        xpEarnedThisRun = 0
        specialChallengeCompleted = false
        newAchievements = emptyList()

        runSeedCounter = (System.currentTimeMillis() / 1000L).toInt() + prefs.getInt("run_lifetime_missions", 0)
        activeMissions = RunMissionLogic.buildActiveMissionsForRun(runSeedCounter, specialChallenge)
        eventBannerText = ""
        eventBannerTimer = 0f

        missionTargetMeters = 500
        runSpeedZ = computeSpeedForDistance(0f)

        obstacles = emptyList()
        coins = emptyList()
        powerUps = emptyList()
        particles = emptyList()
        animTime = 0f
        isPaused = false

        dogZ = PLAYER_Z + 0.10f
        dogChasingAtStart = true
        dogStartTimer = 4.5f
        dogBarkCooldown = 1.4f
        dogCatchTimer = 0f

        banglaSpeechCooldown = 0f
        coinSpeechCooldown = 3.5f
        dangerSpeechCooldown = 3.5f
        next10SecInterval = 12f
        announceBangla("দৌড়া পাগলা, দৌড়া!", duration = 2.2f, force = true)

        spawnDistanceAccum = 0.36f
        lastSafeLane = LANE_CENTER
        frameTick++

        audioManager.startBackgroundMusic(AudioManager.AudioMode.CITY_RUN)
        audioManager.startAmbientSound(city.name)
        audioManager.playSoundEffect("dog_bark")
    }

    fun updateGame(deltaTimeSeconds: Float = 1f / 60f) {
        if (isPaused) return
        val dt = deltaTimeSeconds.coerceIn(0.001f, 0.05f)
        animTime += dt
        frameTick++

        if (banglaTextTimer > 0f) {
            banglaTextTimer -= dt
            if (banglaTextTimer <= 0f) banglaAnnouncementText = ""
        }
        if (eventBannerTimer > 0f) {
            eventBannerTimer -= dt
            if (eventBannerTimer <= 0f) eventBannerText = ""
        }
        if (banglaSpeechCooldown > 0f) banglaSpeechCooldown = (banglaSpeechCooldown - dt).coerceAtLeast(0f)
        if (coinSpeechCooldown > 0f) coinSpeechCooldown = (coinSpeechCooldown - dt).coerceAtLeast(0f)
        if (dangerSpeechCooldown > 0f) dangerSpeechCooldown = (dangerSpeechCooldown - dt).coerceAtLeast(0f)
        if (invulnerableTimer > 0f) invulnerableTimer = (invulnerableTimer - dt).coerceAtLeast(0f)
        if (hornCooldownTimer > 0f) hornCooldownTimer = (hornCooldownTimer - dt).coerceAtLeast(0f)
        if (landingHitFlashTimer > 0f) landingHitFlashTimer = (landingHitFlashTimer - dt).coerceAtLeast(0f)
        if (trainRoofVoiceCooldown > 0f) trainRoofVoiceCooldown = (trainRoofVoiceCooldown - dt).coerceAtLeast(0f)
        if (trainWarnVoiceCooldown > 0f) trainWarnVoiceCooldown = (trainWarnVoiceCooldown - dt).coerceAtLeast(0f)
        if (trainHornCooldown > 0f) trainHornCooldown = (trainHornCooldown - dt).coerceAtLeast(0f)
        if (trainPassSfxCooldown > 0f) trainPassSfxCooldown = (trainPassSfxCooldown - dt).coerceAtLeast(0f)
        if (trainSpawnCooldown > 0f) trainSpawnCooldown = (trainSpawnCooldown - dt).coerceAtLeast(0f)
        if (rewardPathActiveTimer > 0f) rewardPathActiveTimer = (rewardPathActiveTimer - dt).coerceAtLeast(0f)

        if (landingProtectionActive && !isLandingFromFlight) {
            landingProtectionTimer = (landingProtectionTimer - dt).coerceAtLeast(0f)
            if (landingProtectionTimer <= 0f) landingProtectionActive = false
        }

        updateParticles(dt)
        if (runnerState == RunnerState.GAME_OVER) return

        // Vehicle / Jetpack duration (25s)
        if (activePowerUp != null) {
            powerUpTimeRemaining -= dt
            if (activePowerUp == PowerUpType.JETPACK) {
                val targetFlyY = (if (onTrainRoof) TRAIN_ROOF_Y else 0f) + 0.78f
                playerY = (playerY + 4.5f * dt).coerceAtMost(targetFlyY)
            }
            if (powerUpTimeRemaining <= 0f) {
                deactivatePowerUp()
            }
        }

        // Utility Bonus Power-Up duration (Magnet, 2x Score, Shield, Super Jump, Speed Boost, Railway 3x)
        if (activeBonusPowerUp != null) {
            bonusPowerUpTimeRemaining -= dt
            if (activeBonusPowerUp == PowerUpType.SPEED_BOOST && Random.nextFloat() < 0.4f) {
                spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFF9100), 1)
            }
            if (bonusPowerUpTimeRemaining <= 0f) {
                activeBonusPowerUp = null
                bonusPowerUpTimeRemaining = 0f
                bonusShieldHitsLeft = 0
                audioManager.playSoundEffect("powerup_expire")
            }
        }

        // Biomes & Railway Zone scheduler (ground <-> railway <-> bridge <-> village scenes)
        updateBiomesAndRailwaySchedule()

        // Sparse interval reminder (never spam)
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING ||
            runnerState == RunnerState.FALLING || runnerState == RunnerState.LANDING ||
            runnerState == RunnerState.DUCKING
        ) {
            if (animTime >= next10SecInterval) {
                next10SecInterval += 16f
                if (!railwaySectionActive && activeMissions.any { !it.completed && it.type == RunMissionType.COLLECT_COINS }) {
                    announceBangla("আরও কয়েন সংগ্রহ করো!", duration = 1.8f)
                } else {
                    announceBangla("আরও জোরে দৌড়াও!", duration = 1.8f)
                }
            }
        }

        // 1. AVI Dog chase
        if (dogChasingAtStart && runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG) {
            dogStartTimer -= dt
            dogBarkCooldown -= dt
            if (dogBarkCooldown <= 0f) {
                audioManager.playSoundEffect("dog_bark")
                dogBarkCooldown = 1.6f
            }
            dogZ = PLAYER_Z + 0.095f + sin(animTime * 5f) * 0.012f
            if (dogStartTimer <= 0f) dogChasingAtStart = false
        } else if (!dogChasingAtStart && runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG) {
            if (dogZ < 1.35f) dogZ += 0.35f * dt
        }

        // 2. Tripped -> AVI rushes forward -> Catches player -> Game Over
        if (runnerState == RunnerState.TRIPPED) {
            dogZ -= 0.52f * dt
            if (dogZ <= PLAYER_Z + 0.03f) {
                dogZ = PLAYER_Z + 0.03f
                runnerState = RunnerState.CAUGHT_BY_DOG
                audioManager.playSoundEffect("dog_catch")
                dogCatchTimer = 0.70f
            }
            return
        }
        if (runnerState == RunnerState.CAUGHT_BY_DOG) {
            dogCatchTimer -= dt
            if (dogCatchTimer <= 0f) triggerGameOver()
            return
        }

        // 3. Smooth Lane Interpolation
        val targetLaneFloat = playerLane.toFloat()
        val smoothFactor = 1f - exp(-22f * dt)
        val laneDelta = targetLaneFloat - visualLanePos
        visualLanePos += laneDelta * smoothFactor
        if (abs(targetLaneFloat - visualLanePos) < 0.004f) visualLanePos = targetLaneFloat
        laneTilt = (laneDelta * 1.4f).coerceIn(-1f, 1f)

        // 4. Advance Speed & Distance
        val vehicleSpeedBoost = when (activePowerUp) {
            PowerUpType.MOTORBIKE -> 0.10f
            PowerUpType.JETPACK -> 0.14f
            PowerUpType.BICYCLE -> 0.05f
            else -> 0f
        }
        val dashBoost = if (activeBonusPowerUp == PowerUpType.SPEED_BOOST) 0.16f else 0f
        val totalSpeedBoost = vehicleSpeedBoost + dashBoost
        val dz = (runSpeedZ + totalSpeedBoost) * dt
        val metersPerSecond = 11.5f + (runSpeedZ - 0.38f + totalSpeedBoost) * 24f
        val dMeters = metersPerSecond * dt
        distanceMeters += dMeters
        if (!hadCollisionThisRun) noHitDistanceMeters += dMeters
        if (rewardPathActiveTimer > 0f) rewardPathMeters += dMeters
        while (distanceMeters >= missionTargetMeters) missionTargetMeters += 500
        runSpeedZ = computeSpeedForDistance(distanceMeters)

        // 5. Update Trains (Movement, Warnings, Head-On Collisions, Roof Support & Carriage Gaps)
        val prevPlayerY = playerY
        val supportBefore = computeTrainSupport(trains, playerLane, PLAYER_Z)
        updateTrainsAndRoofPhysics(dt, dz, dMeters, prevPlayerY, supportBefore)

        // 6. Vertical Jump -> Fall -> Land -> Run State Machine relative to active support surface
        val (supportY, activeCarriage) = computeTrainSupport(trains, playerLane, PLAYER_Z)
        currentSupportY = supportY
        if (activePowerUp != PowerUpType.JETPACK) {
            val onRamp = activeCarriage != null && activeCarriage.hasRamp &&
                PLAYER_Z > activeCarriage.zFront - activeCarriage.rampLength
            if (onRamp && playerVelocityY <= 0.1f) {
                val wasAirborne = isAirborneState(runnerState) || (playerY - supportY) > 0.08f
                playerY = supportY
                playerVelocityY = 0f
                if (wasAirborne) {
                    handleTouchdown(prevPlayerY, supportY, activeCarriage, fireSound = (prevPlayerY - supportY) > 0.08f)
                }
            } else if (playerY > supportY + GROUND_EPSILON || playerVelocityY > 0f) {
                val gravity = if (isLandingFromFlight) 2.2f else 8.2f
                playerVelocityY -= gravity * dt
                playerY += playerVelocityY * dt
                if (playerY <= supportY + GROUND_EPSILON && playerVelocityY <= 0f) {
                    playerY = supportY
                    playerVelocityY = 0f
                    handleTouchdown(prevPlayerY, supportY, activeCarriage, fireSound = (prevPlayerY - supportY) > 0.08f)
                } else {
                    // Authoritative airborne state split: ascending = JUMPING, descending = FALLING
                    landingStateTimer = 0f
                    runnerState = if (playerVelocityY > 0f) RunnerState.JUMPING else RunnerState.FALLING
                }
            } else {
                // Grounded (including dead-zone [supportY, supportY + GROUND_EPSILON] & gentle step-up onto roof)
                if (playerY < supportY && (supportY - playerY) <= 0.30f) {
                    playerY = supportY
                    playerVelocityY = 0f
                } else if (playerY >= supportY) {
                    playerY = supportY
                    playerVelocityY = 0f
                }
                // Safeguard: never stay trapped in JUMPING or FALLING while grounded!
                if (isAirborneState(runnerState)) {
                    runnerState = resolveGroundedRecoveryState(runnerState, duckTimer, landingStateTimer)
                }
            }

            if (landingStateTimer > 0f) {
                landingStateTimer = (landingStateTimer - dt).coerceAtLeast(0f)
                if (landingStateTimer <= 0f && runnerState == RunnerState.LANDING) {
                    runnerState = if (duckTimer > 0f) RunnerState.DUCKING else RunnerState.RUNNING
                }
            }

            if (duckTimer > 0f) {
                duckTimer = (duckTimer - dt).coerceAtLeast(0f)
                if (duckTimer <= 0f && runnerState == RunnerState.DUCKING) {
                    runnerState = RunnerState.RUNNING
                }
            }
        } else {
            // Jetpack flight clears stale jump/land timers cleanly
            landingStateTimer = 0f
            duckTimer = 0f
            runnerState = RunnerState.RUNNING
        }

        // Update Score (with 2X Score Multiplier!)
        val scoreMult = if (activeBonusPowerUp == PowerUpType.SCORE_MULTIPLIER) 2 else 1
        score = ((distanceMeters * 2f).toInt() + (coinsCollected * 10) + bonusScoreAccum) * scoreMult

        // 7. Fair Obstacle / Train Spawning (respects finite train exit buffer!)
        spawnDistanceAccum += dz
        val minSpawnGapZ = (0.56f - (runSpeedZ - 0.38f) * 0.28f).coerceIn(0.42f, 0.56f)
        if (envManager.canSpawnTrains(distanceMeters)) {
            if (trainSpawnCooldown <= 0f && trains.size < 10) {
                spawnRailwayTrainPattern()
                trainSpawnCooldown = when {
                    specialChallenge == SpecialChallengeType.RAILWAY_RUSH ||
                        specialChallenge == SpecialChallengeType.ROOF_RUNNER -> 2.5f
                    city == CityType.RAJBARI -> if (envManager.currentVariantIndex % 2 == 0) 3.1f else 2.6f
                    else -> 3.6f
                }
            }
        } else if (!railwaySectionActive && spawnDistanceAccum >= minSpawnGapZ) {
            spawnDistanceAccum = 0f
            spawnFairPattern()
        }

        // 8. Swept Obstacle Collision Detection
        var collidedThisFrame = false
        val updatedObstacles = ArrayList<RunObstacle>(obstacles.size)
        for (obs in obstacles) {
            val prevZ = obs.z
            val nextZ = prevZ + dz
            var passed = obs.passed

            if (!passed && dangerSpeechCooldown <= 0f && obs.laneIndex == playerLane && nextZ in 0.46f..0.60f && invulnerableTimer <= 0f && !onTrainRoof) {
                dangerSpeechCooldown = 9.0f
                announceBangla("সামনে বাধা! সাবধান!", duration = 1.6f)
            }

            if (!collidedThisFrame && !passed) {
                val minZ = PLAYER_Z - obs.type.halfDepthZ
                val maxZ = PLAYER_Z + obs.type.halfDepthZ
                val overlapsPlayerZ = (nextZ >= minZ) && (prevZ <= maxZ)
                if (obs.laneIndex == playerLane && overlapsPlayerZ && invulnerableTimer <= 0f) {
                    val clearedByRoof = playerY >= TRAIN_ROOF_Y - 0.15f && obs.type != ObstacleType.STATION_OVERHEAD
                    val hit = when {
                        clearedByRoof -> false
                        activePowerUp == PowerUpType.JETPACK -> obs.type == ObstacleType.OVERHEAD_SIGN && playerY < 0.58f
                        activeBonusPowerUp == PowerUpType.SPEED_BOOST -> false
                        else -> when (obs.type) {
                            ObstacleType.BUS, ObstacleType.CAR, ObstacleType.TRUCK, ObstacleType.TRACTOR -> true
                            ObstacleType.CNG, ObstacleType.RICKSHAW, ObstacleType.BICYCLE,
                            ObstacleType.MOTORCYCLE, ObstacleType.BARRIER, ObstacleType.RAILWAY_BARRIER,
                            ObstacleType.TRACK_CRATE -> playerY < obs.type.jumpClearance
                            ObstacleType.OVERHEAD_SIGN, ObstacleType.STATION_OVERHEAD -> runnerState != RunnerState.DUCKING
                        }
                    }

                    if (hit) {
                        collidedThisFrame = true
                        passed = true
                        onPlayerHitObstacle()
                    }
                } else if (nextZ > maxZ) {
                    passed = true
                    if (obs.laneIndex == playerLane && obs.type.requiresJump && playerY >= obs.type.jumpClearance) {
                        obstaclesJumped++
                    }
                }
            }
            if (nextZ <= 1.20f) updatedObstacles.add(obs.copy(z = nextZ, passed = passed))
        }
        obstacles = updatedObstacles

        // 9. Swept Coin Collection (with Coin Magnet pull across ALL 3 lanes + Golden Coins!)
        val magnetActive = activeBonusPowerUp == PowerUpType.COIN_MAGNET
        val railBonusMult = if (activeBonusPowerUp == PowerUpType.RAILWAY_BONUS) 3 else 1
        val updatedCoins = ArrayList<RunCoin>(coins.size)
        for (coin in coins) {
            val prevZ = coin.z
            val nextZ = prevZ + dz
            var collected = coin.collected

            val nearMagnetZ = nextZ in (PLAYER_Z - 0.16f)..(PLAYER_Z + 0.08f)
            val overlapsCoinZ = (nextZ >= PLAYER_Z - COIN_HALF_DEPTH) && (prevZ <= PLAYER_Z + COIN_HALF_DEPTH)
            val canGrab = if (magnetActive) {
                nearMagnetZ
            } else {
                coin.laneIndex == playerLane && overlapsCoinZ &&
                    (abs(playerY - coin.heightOffset) < 0.68f || activePowerUp == PowerUpType.JETPACK)
            }
            if (!collected && canGrab) {
                collected = true
                val baseVal = if (coin.isGolden) 5 else 1
                val gain = baseVal * if (coin.isGolden || onTrainRoof) railBonusMult else 1
                coinsCollected += gain
                if (coin.isGolden) goldenCoinsCollected++
                if (onMovingTrain || coin.isOnMovingTrain) movingTrainCoins += baseVal
                rewardPathActiveTimer = 2.2f
                playSfx("coin")
                spawnDustParticles(
                    if (magnetActive) visualLanePos else coin.laneIndex.toFloat(),
                    nextZ,
                    if (coin.isGolden) Color(0xFFFFF176) else Color(0xFFFFD700),
                    if (coin.isGolden) 10 else 6
                )
                if (coinSpeechCooldown <= 0f && coinsCollected in 20..120 && coinsCollected % 25 == 0) {
                    coinSpeechCooldown = 14.0f
                    announceBangla("আরও কয়েন সংগ্রহ করো!", duration = 1.6f)
                }
            }
            if (!collected && nextZ <= 1.18f) updatedCoins.add(coin.copy(z = nextZ, collected = false))
        }
        coins = updatedCoins

        // 10. Swept Power-Up Pickup Collection
        val updatedPowerUps = ArrayList<RunPowerUp>(powerUps.size)
        for (pup in powerUps) {
            val prevZ = pup.z
            val nextZ = prevZ + dz
            var collected = pup.collected
            val overlapsPupZ = (nextZ >= PLAYER_Z - POWERUP_HALF_DEPTH) && (prevZ <= PLAYER_Z + POWERUP_HALF_DEPTH)
            val verticalOk = abs(playerY - pup.heightOffset) < 0.72f || activePowerUp == PowerUpType.JETPACK
            if (!collected && pup.laneIndex == playerLane && overlapsPupZ && verticalOk) {
                collected = true
                activatePowerUp(pup.type)
            }
            if (!collected && nextZ <= 1.18f) updatedPowerUps.add(pup.copy(z = nextZ, collected = false))
        }
        powerUps = updatedPowerUps

        // 11. Live Active Mission & Special Challenge evaluation
        evaluateLiveMissions()
    }

    private fun updateBiomesAndRailwaySchedule() {
        val transitioned = envManager.update(distanceMeters, trains.isEmpty())
        val kind = envManager.currentKind
        currentEnvironmentKind = kind
        envTransitionProgress = envManager.transitionProgress

        val wasRail = railwaySectionActive
        railwaySectionActive = kind.isTrainZone
        if (transitioned && kind.isTrainZone) {
            trainSpawnCooldown = 0.25f
        } else if (transitioned && wasRail && !kind.isTrainZone) {
            // Smooth exit from train section back to road/river/hill: brief clean spawn pause
            spawnDistanceAccum = 0f
            // Clear any far-behind lingering stray carriages if safety timeout fired
            trains = trains.filter { it.zFront >= PLAYER_Z - 0.05f }
        }

        // Keep legacy village/bridge HUD flags synchronized with the centralized manager
        if (city == CityType.BANGLADESHI_VILLAGE && kind == RunEnvironmentKind.VILLAGE_ROAD) {
            val localDist = (distanceMeters - envManager.sectionStartDist).coerceAtLeast(0f)
            val sectionLen = (envManager.sectionEndDist - envManager.sectionStartDist).coerceAtLeast(1f)
            datePalmRoadActive = localDist < sectionLen * 0.5f
            paddyFieldSectionActive = localDist >= sectionLen * 0.5f
            if (Random.nextFloat() < 0.22f && runnerState == RunnerState.RUNNING && playerY <= 0.02f && !onTrainRoof) {
                spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFC4A070), 1)
            }
        } else {
            datePalmRoadActive = false
            paddyFieldSectionActive = false
        }

        if (kind.isRiverZone || kind == RunEnvironmentKind.FLYOVER) {
            bridgeSectionActive = kind.isRiverZone
            val sectionLen = (envManager.sectionEndDist - envManager.sectionStartDist).coerceAtLeast(1f)
            bridgeProgress = ((distanceMeters - envManager.sectionStartDist) / sectionLen).coerceIn(0f, 1f)
        } else {
            bridgeSectionActive = false
            bridgeProgress = 0f
        }
    }

    private fun updateTrainsAndRoofPhysics(
        dt: Float,
        dz: Float,
        dMeters: Float,
        prevPlayerY: Float,
        supportBefore: Pair<Float, TrainCarriage?>
    ) {
        var warnLane = -1
        var hitTrainThisFrame = false
        val updated = ArrayList<TrainCarriage>(trains.size)

        for (c in trains) {
            val extra = c.speedDelta * dt
            val prevFront = c.zFront
            val nextFront = c.zFront + dz + extra
            val nextBack = c.zBack + dz + extra
            var countedPassed = c.countedPassed
            var warnedHorn = c.warnedHorn

            // Incoming train warning beacon & horn
            if (c.movement == TrainMovement.INCOMING && c.isLocomotive && nextFront in -0.10f..0.46f) {
                warnLane = c.laneIndex
                if (!warnedHorn) {
                    warnedHorn = true
                    if (trainHornCooldown <= 0f) {
                        trainHornCooldown = 3.2f
                        audioManager.playSoundEffect("train_horn")
                        audioManager.playSoundEffect("crossing_bell")
                    }
                    if (trainWarnVoiceCooldown <= 0f) {
                        trainWarnVoiceCooldown = 7.5f
                        announceBangla("সামনে ট্রেন! সাবধান!", duration = 1.8f)
                    }
                }
            }

            // Head-on collision with train front face (if NOT ramped and player below roof!)
            if (!hitTrainThisFrame && !c.hasRamp && c.laneIndex == playerLane &&
                prevFront < PLAYER_Z - 0.01f && nextFront >= PLAYER_Z - 0.01f &&
                playerY < TRAIN_ROOF_Y - 0.16f && invulnerableTimer <= 0f &&
                activePowerUp != PowerUpType.JETPACK &&
                activeBonusPowerUp != PowerUpType.SPEED_BOOST
            ) {
                hitTrainThisFrame = true
                onPlayerHitObstacle()
            }

            // Roof Ventilation Obstacle collision when running on top of a carriage
            if (!hitTrainThisFrame && c.hasRoofVent && c.laneIndex == playerLane &&
                playerY >= TRAIN_ROOF_Y - 0.08f && invulnerableTimer <= 0f &&
                activePowerUp != PowerUpType.JETPACK && activeBonusPowerUp != PowerUpType.SPEED_BOOST
            ) {
                val len = (nextFront - nextBack).coerceAtLeast(0.05f)
                val ventZ = nextFront - len * c.roofVentFrac
                val prevVentZ = prevFront - len * c.roofVentFrac
                if (ventZ >= PLAYER_Z - 0.022f && prevVentZ <= PLAYER_Z + 0.022f) {
                    if (playerY < TRAIN_ROOF_Y + ROOF_VENT_CLEARANCE) {
                        hitTrainThisFrame = true
                        onPlayerHitObstacle()
                    }
                }
            }

            // Count passed/avoided train locomotives cleanly
            if (!countedPassed && c.isLocomotive && nextBack > PLAYER_Z + 0.06f) {
                countedPassed = true
                trainsAvoided++
                if (c.movement == TrainMovement.INCOMING && trainPassSfxCooldown <= 0f) {
                    trainPassSfxCooldown = 1.8f
                    audioManager.playSoundEffect("train_passing")
                }
            }

            if (nextBack <= 1.25f) {
                updated.add(c.copy(zFront = nextFront, zBack = nextBack, countedPassed = countedPassed, warnedHorn = warnedHorn))
            }
        }
        trains = updated
        incomingTrainWarningLane = warnLane

        // Track roof state, roof meters & carriage gap jump detection
        val (supNow, carNow) = computeTrainSupport(trains, playerLane, PLAYER_Z)
        val currentlyOnRoof = carNow != null && supNow >= TRAIN_ROOF_Y - 0.04f && playerY >= TRAIN_ROOF_Y - 0.14f
        if (currentlyOnRoof && !onTrainRoof) {
            onTrainRoof = true
            lastCarriageGroupOnRoof = carNow!!.trainGroupId
            lastCarriageIdOnRoof = carNow.id
            if (trainRoofVoiceCooldown <= 0f) {
                trainRoofVoiceCooldown = 9.0f
                announceBangla("চমৎকার! ট্রেনের ছাদে উঠে গেছ!", duration = 2.0f)
                showEventBanner("TRAIN ROOF RUN!", 1.4f)
            }
        } else if (!currentlyOnRoof && onTrainRoof) {
            // Left carriage — check if airborne over a gap between carriages of same train!
            val prevCar = supportBefore.second
            if (prevCar != null && (isAirborneState(runnerState) || playerVelocityY > 0.1f || playerY > 0.45f)) {
                wasAirborneOverGap = true
                gapCandidateGroupId = prevCar.trainGroupId
                gapCandidatePrevCarriageId = prevCar.id
            } else {
                wasAirborneOverGap = false
            }
            onTrainRoof = false
        } else if (currentlyOnRoof) {
            carNow?.let {
                lastCarriageGroupOnRoof = it.trainGroupId
                lastCarriageIdOnRoof = it.id
            }
        }

        if (onTrainRoof) {
            roofRunMeters += dMeters
            onMovingTrain = carNow?.movement == TrainMovement.INCOMING || carNow?.movement == TrainMovement.STATION_ARRIVE
        } else {
            onMovingTrain = false
            if (playerY <= 0.02f) {
                wasAirborneOverGap = false
                gapCandidateGroupId = -1L
                gapCandidatePrevCarriageId = -1L
            }
        }
    }

    private fun spawnRailwayTrainPattern() {
        val kinds = TrainKind.entries
        // 1. Always spawn at least one accessible ramped train (3 carriages) so player can enjoy roof running!
        val rampLane = (0..2).random()
        val rampKind = if (specialChallenge == SpecialChallengeType.ROOF_RUNNER) {
            if (Random.nextFloat() < 0.5f) TrainKind.SPECIAL_EVENT else TrainKind.EXPRESS
        } else {
            kinds.random()
        }
        val groupId = nextTrainGroupId++
        val startZFront = -0.04f
        val newCarriages = ArrayList<TrainCarriage>(6)
        val newCoins = ArrayList<RunCoin>(14)
        val numCars = if (distanceMeters > 900f) 4 else 3

        for (i in 0 until numCars) {
            val zFront = startZFront - i * (TRAIN_CARRIAGE_LEN + TRAIN_CARRIAGE_GAP)
            val zBack = zFront - TRAIN_CARRIAGE_LEN
            val hasRamp = (i == 0)
            val hasVent = i >= 1 && Random.nextFloat() < 0.55f
            val car = TrainCarriage(
                id = nextCarriageId++,
                trainGroupId = groupId,
                laneIndex = rampLane,
                kind = rampKind,
                movement = TrainMovement.STATIONARY,
                zFront = zFront,
                zBack = zBack,
                hasRamp = hasRamp,
                isLocomotive = (i == numCars - 1),
                speedDelta = 0f,
                hasRoofVent = hasVent,
                roofVentFrac = 0.58f
            )
            newCarriages.add(car)

            // Coins leading right up the ramp & across the roof (plus golden star coin on final carriage!)
            if (hasRamp) {
                for (k in 0..2) {
                    val t = k / 3f
                    val cz = zFront - TRAIN_RAMP_LENGTH * (0.35f + t * 0.65f)
                    newCoins.add(RunCoin(nextCoinId++, rampLane, cz, heightOffset = TRAIN_ROOF_Y * (0.4f + t * 0.6f)))
                }
            } else {
                for (k in 0..2) {
                    val cz = zFront - 0.05f - k * 0.065f
                    val isGold = (i == numCars - 1 && k == 1) || Random.nextFloat() < 0.14f
                    val h = if (hasVent && k == 1) TRAIN_ROOF_Y + 0.34f else TRAIN_ROOF_Y + 0.04f
                    newCoins.add(RunCoin(nextCoinId++, rampLane, cz, heightOffset = h, isGolden = isGold))
                }
            }
        }

        // 2. Spawn a parallel INCOMING or STATION_ARRIVE train in a different lane (leaving 1 lane open!)
        val otherLanes = (0..2).filter { it != rampLane }
        val spawnMoving = Random.nextFloat() < (if (specialChallenge == SpecialChallengeType.RAILWAY_RUSH) 0.85f else 0.65f)
        if (spawnMoving) {
            val mLane = otherLanes.random()
            val mGroup = nextTrainGroupId++
            val mKind = kinds.filter { it != rampKind }.random()
            val mSpeed = 0.14f + (runSpeedZ - 0.38f) * 0.35f
            val mFront = -0.32f
            val mCars = 2
            for (j in 0 until mCars) {
                val zFront = mFront - j * (TRAIN_CARRIAGE_LEN + TRAIN_CARRIAGE_GAP * 0.6f)
                val zBack = zFront - TRAIN_CARRIAGE_LEN
                newCarriages.add(
                    TrainCarriage(
                        id = nextCarriageId++,
                        trainGroupId = mGroup,
                        laneIndex = mLane,
                        kind = mKind,
                        movement = if (Random.nextFloat() < 0.72f) TrainMovement.INCOMING else TrainMovement.STATION_ARRIVE,
                        zFront = zFront,
                        zBack = zBack,
                        hasRamp = false,
                        isLocomotive = (j == 0),
                        speedDelta = mSpeed,
                        hasRoofVent = j == 1
                    )
                )
                // Reward coins on moving train roof for daring roof-to-roof jumps!
                newCoins.add(
                    RunCoin(
                        nextCoinId++, mLane, zFront - 0.11f,
                        heightOffset = TRAIN_ROOF_Y + 0.05f,
                        isGolden = j == 1,
                        isOnMovingTrain = true
                    )
                )
            }
        }

        trains = trains + newCarriages
        coins = coins + newCoins

        // Spawn occasional railway power-up atop the train roof or in the open ground lane
        if (powerUps.isEmpty() && Random.nextFloat() < 0.36f) {
            val roofPup = Random.nextFloat() < 0.60f
            val pupType = if (roofPup) {
                listOf(PowerUpType.RAILWAY_BONUS, PowerUpType.COIN_MAGNET, PowerUpType.SUPER_JUMP, PowerUpType.SHIELD).random()
            } else {
                PowerUpType.entries.random()
            }
            val pupLane = if (roofPup) rampLane else otherLanes.random()
            powerUps = powerUps + RunPowerUp(
                id = nextPowerUpId++,
                laneIndex = pupLane,
                z = startZFront - TRAIN_CARRIAGE_LEN * 0.75f,
                type = pupType,
                heightOffset = if (roofPup) TRAIN_ROOF_Y + 0.06f else 0f
            )
        }

        // Occasional trackside ground obstacle on empty crossing lane (always fair!)
        val openLane = otherLanes.firstOrNull { l -> newCarriages.none { it.laneIndex == l } }
        if (openLane != null && Random.nextFloat() < 0.55f) {
            val obsType = listOf(ObstacleType.RAILWAY_BARRIER, ObstacleType.TRACK_CRATE, ObstacleType.STATION_OVERHEAD).random()
            obstacles = obstacles + RunObstacle(nextObstacleId++, openLane, -0.06f, obsType)
        }
    }

    private fun evaluateLiveMissions() {
        val updated = activeMissions.map { m ->
            if (m.completed) return@map m
            val prog = when (m.type) {
                RunMissionType.COLLECT_COINS -> coinsCollected
                RunMissionType.ROOF_RUN_METERS -> roofRunMeters.toInt()
                RunMissionType.JUMP_OBSTACLES -> obstaclesJumped
                RunMissionType.NO_HIT_DISTANCE -> noHitDistanceMeters.toInt()
                RunMissionType.COLLECT_GOLDEN_COINS -> goldenCoinsCollected
                RunMissionType.LANE_CHANGES -> laneChangeCount
                RunMissionType.REWARD_PATH_METERS -> rewardPathMeters.toInt()
                RunMissionType.JUMP_CARRIAGE_GAPS -> carriageGapsJumped
                RunMissionType.AVOID_INCOMING_TRAINS -> trainsAvoided
                RunMissionType.MOVING_TRAIN_COINS -> movingTrainCoins
            }.coerceAtMost(m.target)
            if (prog >= m.target) {
                val claimed = missionRepo.grantSingleReward(
                    rewardKey = "active_${runSeedCounter}_${m.id}",
                    coins = m.type.rewardCoins,
                    xp = m.type.rewardXp,
                    badge = m.type.badgeLabel
                )
                if (claimed) {
                    missionsCompletedThisRun++
                    xpEarnedThisRun += m.type.rewardXp
                    audioManager.playSoundEffect("mission_complete")
                    showEventBanner("MISSION DONE: ${m.type.title} (+${m.type.rewardCoins}c)", 2.2f)
                    announceBangla("দারুণ! মিশন সম্পন্ন!", duration = 2.0f, force = true)
                }
                m.copy(progress = prog, completed = true, rewardClaimed = true)
            } else {
                m.copy(progress = prog)
            }
        }
        activeMissions = updated

        // Special Challenge live completion (granted once persistently!)
        if (!specialChallengeCompleted && specialChallenge != SpecialChallengeType.NONE) {
            val met = when (specialChallenge) {
                SpecialChallengeType.RAILWAY_RUSH -> distanceMeters >= specialChallenge.targetValue
                SpecialChallengeType.COIN_FRENZY -> coinsCollected >= specialChallenge.targetValue
                SpecialChallengeType.ROOF_RUNNER -> roofRunMeters >= specialChallenge.targetValue
                SpecialChallengeType.PERFECT_ESCAPE -> !hadCollisionThisRun && trainsAvoided >= specialChallenge.targetValue
                SpecialChallengeType.LONG_DISTANCE -> distanceMeters >= specialChallenge.targetValue
                SpecialChallengeType.NONE -> false
            }
            if (met) {
                specialChallengeCompleted = true
                if (missionRepo.markSpecialChallengeCompletedOnce(specialChallenge)) {
                    missionsCompletedThisRun++
                    xpEarnedThisRun += specialChallenge.rewardXp
                    audioManager.playSoundEffect("mission_complete")
                    showEventBanner("CHALLENGE COMPLETE: +${specialChallenge.rewardCoins}c!", 2.6f)
                    announceBangla("দারুণ! মিশন সম্পন্ন!", duration = 2.2f, force = true)
                }
            }
        }
    }

    fun activatePowerUp(type: PowerUpType) {
        audioManager.playSoundEffect("powerup_pickup")
        spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 12)

        if (type.isVehicleOrFlight) {
            activePowerUp = type
            powerUpTimeRemaining = type.maxDuration
            isLandingFromFlight = false
            landingProtectionActive = false
            landingProtectionTimer = 0f
            protectedHitConsumed = false
            lastPowerUpHudLabel = type.displayName

            when (type) {
                PowerUpType.MOTORBIKE -> {
                    audioManager.playSoundEffect("motorcycle_horn")
                    announceBangla("বাইক নিয়ে দে!", duration = 2.0f, force = true)
                }
                PowerUpType.BICYCLE -> {
                    audioManager.playSoundEffect("bicycle_bell")
                    announceBangla("সাইকেল চালা!", duration = 2.0f, force = true)
                }
                PowerUpType.JETPACK -> {
                    audioManager.playSoundEffect("jetpack")
                    announceBangla("উড়ে যা!", duration = 2.0f, force = true)
                }
                else -> {}
            }
        } else {
            activeBonusPowerUp = type
            bonusPowerUpTimeRemaining = type.maxDuration
            if (type == PowerUpType.SHIELD) bonusShieldHitsLeft = 1
            showEventBanner("${type.displayName} ON!", 1.5f)
        }
    }

    fun deactivatePowerUp(instantDrop: Boolean = false) {
        val expiredType = activePowerUp ?: return
        activePowerUp = null
        powerUpTimeRemaining = 0f
        if (expiredType == PowerUpType.JETPACK && !instantDrop && playerY > 0.05f) {
            isLandingFromFlight = true
            landingProtectionActive = true
            landingProtectionTimer = LANDING_PROTECTION_DURATION
            protectedHitConsumed = false
            playerVelocityY = -1.2f
            lastPowerUpHudLabel = "LANDING SHIELD"
        } else {
            isLandingFromFlight = false
            if (expiredType == PowerUpType.JETPACK) {
                landingProtectionActive = true
                landingProtectionTimer = LANDING_PROTECTION_DURATION
                protectedHitConsumed = false
                lastPowerUpHudLabel = "LANDING SHIELD"
            }
            val (supY, _) = computeTrainSupport(trains, playerLane, PLAYER_Z)
            currentSupportY = supY
            playerY = supY
            playerVelocityY = 0f
            landingStateTimer = 0f
            duckTimer = 0f
        }
        audioManager.playSoundEffect("powerup_expire")
        spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 8)
    }

    fun triggerHorn() {
        if (hornCooldownTimer > 0f) return
        when (activePowerUp) {
            PowerUpType.MOTORBIKE -> {
                audioManager.playSoundEffect("motorcycle_horn")
                hornCooldownTimer = 0.45f
            }
            PowerUpType.BICYCLE -> {
                audioManager.playSoundEffect("bicycle_bell")
                hornCooldownTimer = 0.35f
            }
            else -> {}
        }
    }

    fun onPlayerHitObstacle() {
        hadCollisionThisRun = true
        noHitDistanceMeters = 0f

        // 0. Energy Shield utility power-up absorbs 1 valid hit
        if (activeBonusPowerUp == PowerUpType.SHIELD && bonusShieldHitsLeft > 0) {
            bonusShieldHitsLeft = 0
            activeBonusPowerUp = null
            bonusPowerUpTimeRemaining = 0f
            invulnerableTimer = 1.4f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFF00E5FF), 14)
            audioManager.playSoundEffect("shield_absorb")
            showEventBanner("ENERGY SHIELD SAVED YOU!", 1.4f)
            return
        }

        // 1. Vehicle / Flight ends safely
        if (activePowerUp != null) {
            val wasJetpack = activePowerUp == PowerUpType.JETPACK
            deactivatePowerUp(instantDrop = !wasJetpack)
            invulnerableTimer = if (!wasJetpack) 1.6f else 1.2f
            runnerState = if (wasJetpack && isLandingFromFlight) RunnerState.FALLING else RunnerState.RUNNING
            duckTimer = 0f
            landingStateTimer = 0f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 12)
            audioManager.playSoundEffect("shield_absorb")
            return
        }

        // 2. First-hit landing protection after flying finishes
        if (landingProtectionActive && !protectedHitConsumed) {
            protectedHitConsumed = true
            landingProtectionActive = false
            landingProtectionTimer = 0f
            landingHitFlashTimer = 1.0f
            invulnerableTimer = 1.4f
            runnerState = if (playerY > currentSupportY + GROUND_EPSILON) RunnerState.FALLING else RunnerState.RUNNING
            duckTimer = 0f
            landingStateTimer = 0f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFAB00), 14)
            audioManager.playSoundEffect("shield_absorb")
            announceBangla("সাবধানে!", duration = 1.6f, force = true)
            return
        }

        // 3. Subsequent valid collision -> defeat
        runnerState = RunnerState.TRIPPED
        duckTimer = 0f
        if (!dogChasingAtStart && dogZ > 1.18f) dogZ = 1.16f
        spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFF5252), 10)
        audioManager.playSoundEffect("hit")
        audioManager.playSoundEffect("dog_bark")
    }

    private fun spawnFairPattern() {
        val reachableSafeLanes = (0..2).filter { abs(it - lastSafeLane) <= 1 }
        val safeLane = reachableSafeLanes.random()
        lastSafeLane = safeLane

        val otherLanes = (0..2).filter { it != safeLane }
        val twoLaneChance = when {
            distanceMeters < 500f -> 0.28f
            distanceMeters < 1500f -> 0.40f
            distanceMeters < 3500f -> 0.49f
            else -> 0.56f
        }
        val blockCount = if (Random.nextFloat() < twoLaneChance) 2 else 1
        val blockedLanes = otherLanes.shuffled().take(blockCount)

        val newObstacles = ArrayList<RunObstacle>(3)
        blockedLanes.forEach { lane ->
            newObstacles.add(RunObstacle(nextObstacleId++, lane, 0.0f, pickCityObstacle()))
        }

        val safeRoll = Random.nextFloat()
        var coinJumpArc = false
        if (safeRoll < 0.22f) {
            newObstacles.add(RunObstacle(nextObstacleId++, safeLane, 0.0f, ObstacleType.BARRIER))
            coinJumpArc = true
        } else if (safeRoll < 0.36f) {
            newObstacles.add(RunObstacle(nextObstacleId++, safeLane, 0.0f, ObstacleType.OVERHEAD_SIGN))
        }
        obstacles = obstacles + newObstacles

        val isFrenzy = specialChallenge == SpecialChallengeType.COIN_FRENZY
        val coinCount = if (isFrenzy) 5 else 3
        val newCoins = ArrayList<RunCoin>(coinCount)
        for (i in 0 until coinCount) {
            val coinZ = -0.06f - i * 0.055f
            val hOffset = if (coinJumpArc && i == 0) 0.45f else 0f
            val gold = Random.nextFloat() < (if (isFrenzy) 0.28f else 0.10f)
            newCoins.add(RunCoin(nextCoinId++, safeLane, coinZ, heightOffset = hOffset, isGolden = gold))
        }
        coins = coins + newCoins

        if (powerUps.isEmpty() && Random.nextFloat() < 0.20f) {
            val unblockedLanes = (0..2).filter { l -> blockedLanes.none { it == l } }
            val powerUpLane = unblockedLanes.ifEmpty { listOf(safeLane) }.random()
            val powerUpType = PowerUpType.entries.random()
            powerUps = powerUps + RunPowerUp(nextPowerUpId++, powerUpLane, -0.14f, powerUpType)
        }
    }

    private fun pickCityObstacle(): ObstacleType {
        val r = Random.nextFloat()
        return when (city) {
            CityType.DHAKA -> when {
                r < 0.20f -> ObstacleType.RICKSHAW
                r < 0.40f -> ObstacleType.CNG
                r < 0.60f -> ObstacleType.CAR
                r < 0.78f -> ObstacleType.BUS
                r < 0.90f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BARRIER
            }
            CityType.RAJBARI -> when {
                r < 0.30f -> ObstacleType.RICKSHAW
                r < 0.50f -> ObstacleType.CNG
                r < 0.66f -> ObstacleType.CAR
                r < 0.80f -> ObstacleType.BARRIER
                r < 0.92f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BUS
            }
            CityType.GAZIPUR -> when {
                r < 0.24f -> ObstacleType.TRUCK
                r < 0.44f -> ObstacleType.BUS
                r < 0.62f -> ObstacleType.CAR
                r < 0.78f -> ObstacleType.CNG
                r < 0.90f -> ObstacleType.BARRIER
                else -> ObstacleType.OVERHEAD_SIGN
            }
            CityType.BANGLADESHI_VILLAGE -> when {
                r < 0.22f -> ObstacleType.BICYCLE
                r < 0.38f -> ObstacleType.MOTORCYCLE
                r < 0.54f -> ObstacleType.RICKSHAW
                r < 0.68f -> ObstacleType.CNG
                r < 0.80f -> ObstacleType.TRACTOR
                r < 0.90f -> ObstacleType.TRACK_CRATE
                else -> ObstacleType.BARRIER
            }
        }
    }

    private fun updateParticles(dt: Float) {
        if (particles.isEmpty()) return
        particles = particles.mapNotNull { p ->
            val nextLife = p.life - dt * 2.2f
            if (nextLife > 0f) {
                p.copy(lanePos = p.lanePos + p.vx * dt, yOffset = p.yOffset + p.vy * dt, life = nextLife)
            } else null
        }
    }

    private fun spawnDustParticles(lanePos: Float, z: Float, color: Color, count: Int) {
        val added = (0 until count).map {
            RunnerParticle(
                id = nextParticleId++,
                lanePos = lanePos + (Random.nextFloat() - 0.5f) * 0.25f,
                z = z,
                yOffset = Random.nextFloat() * 0.1f,
                vx = (Random.nextFloat() - 0.5f) * 1.4f,
                vy = 0.4f + Random.nextFloat() * 0.8f,
                life = 1f,
                color = color
            )
        }
        particles = (particles + added).takeLast(36)
    }

    private fun handleTouchdown(
        prevPlayerY: Float,
        supportY: Float,
        activeCarriage: TrainCarriage?,
        fireSound: Boolean
    ) {
        if (fireSound) {
            playSfx("land")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFBDBDBD), 5)
        }
        // Reward successful jump across carriage gap!
        if (wasAirborneOverGap && activeCarriage != null &&
            activeCarriage.trainGroupId == gapCandidateGroupId &&
            activeCarriage.id != gapCandidatePrevCarriageId
        ) {
            carriageGapsJumped++
            val gapPts = if (activeBonusPowerUp == PowerUpType.RAILWAY_BONUS) 150 else 50
            bonusScoreAccum += gapPts
            playSfx("gap_bonus")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 10)
            showEventBanner("GAP JUMP +$gapPts!", 1.4f)
            wasAirborneOverGap = false
            gapCandidateGroupId = -1L
            gapCandidatePrevCarriageId = -1L
        }
        if (isLandingFromFlight) {
            isLandingFromFlight = false
            landingProtectionActive = true
            landingProtectionTimer = LANDING_PROTECTION_DURATION
            protectedHitConsumed = false
            lastPowerUpHudLabel = "LANDING SHIELD"
        }
        // Mutually exclusive touchdown transition: SLIDING (if fast-fall duck queued) else brief LANDING -> RUNNING
        if (duckTimer > 0f) {
            landingStateTimer = 0f
            runnerState = RunnerState.DUCKING
        } else if (fireSound || prevPlayerY > supportY + 0.04f) {
            landingStateTimer = LANDING_DURATION
            runnerState = RunnerState.LANDING
        } else {
            landingStateTimer = 0f
            runnerState = RunnerState.RUNNING
        }
    }

    private fun isMovementEligibleState(): Boolean =
        runnerState == RunnerState.RUNNING ||
            runnerState == RunnerState.JUMPING ||
            runnerState == RunnerState.FALLING ||
            runnerState == RunnerState.LANDING ||
            runnerState == RunnerState.DUCKING

    // Strict Single-Lane Swipe Inputs (with train side-wall deflection protection)
    fun moveLeft() {
        if (!isMovementEligibleState()) return
        val target = (playerLane - 1).coerceIn(LANE_LEFT, LANE_RIGHT)
        if (target == playerLane) return
        if (isBlockedByTrainSideWall(trains, target, PLAYER_Z, playerY)) {
            audioManager.playSoundEffect("block")
            spawnDustParticles(playerLane - 0.35f, PLAYER_Z, Color(0xFFFFD54F), 5)
            return
        }
        playerLane = target
        laneChangeCount++
    }

    fun moveRight() {
        if (!isMovementEligibleState()) return
        val target = (playerLane + 1).coerceIn(LANE_LEFT, LANE_RIGHT)
        if (target == playerLane) return
        if (isBlockedByTrainSideWall(trains, target, PLAYER_Z, playerY)) {
            audioManager.playSoundEffect("block")
            spawnDustParticles(playerLane + 0.35f, PLAYER_Z, Color(0xFFFFD54F), 5)
            return
        }
        playerLane = target
        laneChangeCount++
    }

    fun jump() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if (runnerState == RunnerState.TRIPPED || runnerState == RunnerState.CAUGHT_BY_DOG || runnerState == RunnerState.GAME_OVER) return
        val (supY, _) = computeTrainSupport(trains, playerLane, PLAYER_Z)
        currentSupportY = supY
        val grounded = playerY <= supY + JUMP_GROUND_TOLERANCE && playerVelocityY <= 0.1f
        val eligibleState = runnerState == RunnerState.RUNNING ||
            runnerState == RunnerState.LANDING ||
            runnerState == RunnerState.DUCKING ||
            (runnerState == RunnerState.FALLING && grounded)
        if (eligibleState && grounded) {
            runnerState = RunnerState.JUMPING
            duckTimer = 0f
            landingStateTimer = 0f
            playerVelocityY = if (activeBonusPowerUp == PowerUpType.SUPER_JUMP) 5.15f else 3.92f
            playerY = supY + 0.015f
            playSfx("jump")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 6)
        }
    }

    fun duck() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if (runnerState == RunnerState.TRIPPED || runnerState == RunnerState.CAUGHT_BY_DOG || runnerState == RunnerState.GAME_OVER) return
        val (supY, _) = computeTrainSupport(trains, playerLane, PLAYER_Z)
        currentSupportY = supY
        if (playerY > supY + JUMP_GROUND_TOLERANCE) {
            // Fast-fall downward from jump or falling arc; transitions cleanly to SLIDING on touchdown
            playerVelocityY = -6.0f
            duckTimer = 0.65f
            landingStateTimer = 0f
            runnerState = RunnerState.FALLING
        } else {
            // Grounded (RUNNING, LANDING, DUCKING refresh, or touching ground on FALLING)
            playerY = supY
            playerVelocityY = 0f
            landingStateTimer = 0f
            runnerState = RunnerState.DUCKING
            duckTimer = 0.65f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFD7CCC8), 4)
        }
    }

    private fun triggerGameOver() {
        runnerState = RunnerState.GAME_OVER
        announceBangla("ওভি কুত্তা পায়ে কামড় দিয়েছে", duration = 3.5f, force = true)
        if (score > bestScore) {
            bestScore = score
            prefs.edit { putInt("city_run_best_score", score) }
        }
        val currentCoins = prefs.getInt("total_coins", 100)
        prefs.edit { putInt("total_coins", currentCoins + coinsCollected) }

        xpEarnedThisRun += (distanceMeters.toInt() / 25) + (roofRunMeters.toInt() / 15)
        newAchievements = missionRepo.recordRunSummary(
            distanceMeters = distanceMeters.toInt(),
            coins = coinsCollected,
            roofMeters = roofRunMeters.toInt(),
            jumps = obstaclesJumped,
            gapsJumped = carriageGapsJumped,
            trainsAvoided = trainsAvoided,
            hadCollision = hadCollisionThisRun,
            missionsCompletedThisRun = missionsCompletedThisRun
        )
    }

    fun stopRun() {
        audioManager.stopAmbientSound()
        audioManager.stopBackgroundMusic()
    }
}
