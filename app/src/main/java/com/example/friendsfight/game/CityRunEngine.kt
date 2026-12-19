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
        "Dirt roads, green paddy fields, Date Palm Road, mud & tin houses, ponds & rural traffic",
        Color(0xFF43A047)
    )
}

enum class RunnerState {
    RUNNING, JUMPING, DUCKING, TRIPPED, CAUGHT_BY_DOG, GAME_OVER
}

enum class PowerUpType(val displayName: String, val maxDuration: Float = 25.0f) {
    MOTORBIKE("MOTORCYCLE"),
    BICYCLE("BICYCLE"),
    JETPACK("JETPACK FLYING")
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
    OVERHEAD_SIGN(requiresJump = false, requiresDuck = true, jumpClearance = 99f, halfDepthZ = 0.022f)
}

data class RunObstacle(
    val id: Long,
    val laneIndex: Int, // Strictly 0 (LEFT), 1 (CENTER), 2 (RIGHT)
    val z: Float, // 0f = horizon, PLAYER_Z = player line, > 1.15f = offscreen
    val type: ObstacleType,
    val passed: Boolean = false
)

data class RunCoin(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val heightOffset: Float = 0f,
    val collected: Boolean = false
)

data class RunPowerUp(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val type: PowerUpType,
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

class CityRunEngine(val city: CityType, val character: Fighter, context: Context) {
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

        /**
         * Smooth, fair speed curve so 500m..10,000m runs remain playable with generous reaction time:
         * 0m: 0.38, 500m: ~0.44, 1000m: ~0.48, 2000m: ~0.54, 3000m: ~0.59, 5000m: ~0.64, 10000m: ~0.70
         */
        fun computeSpeedForDistance(distanceMeters: Float): Float {
            val d = distanceMeters.coerceAtLeast(0f)
            val curve = d / (d + 2600f)
            val mildTail = (d / 18000f).coerceAtMost(0.06f)
            return (0.38f + 0.31f * curve + mildTail).coerceIn(0.38f, 0.74f)
        }
    }

    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)
    val audioManager = AudioManager(context)

    // Strict 3-lane integer (0 = LEFT, 1 = CENTER, 2 = RIGHT)
    var playerLane by mutableIntStateOf(LANE_CENTER)
    var visualLanePos by mutableFloatStateOf(LANE_CENTER.toFloat())
    var laneTilt by mutableFloatStateOf(0f)

    // Jump & Slide physics
    var playerY by mutableFloatStateOf(0f)
    var playerVelocityY by mutableFloatStateOf(0f)
    var runnerState by mutableStateOf(RunnerState.RUNNING)
    var duckTimer by mutableFloatStateOf(0f)
    var invulnerableTimer by mutableFloatStateOf(0f)

    // Vehicle & Flying Power-Up State (25s duration + smooth landing + first-hit landing protection)
    var activePowerUp by mutableStateOf<PowerUpType?>(null)
    var powerUpTimeRemaining by mutableFloatStateOf(0f)
    var isLandingFromFlight by mutableStateOf(false)
    var landingProtectionActive by mutableStateOf(false)
    var landingProtectionTimer by mutableFloatStateOf(0f)
    var protectedHitConsumed by mutableStateOf(false)
    var landingHitFlashTimer by mutableFloatStateOf(0f)
    var lastPowerUpHudLabel by mutableStateOf("")
    var hornCooldownTimer by mutableFloatStateOf(0f)

    // River Bridge & Village Biome Procedural Environment State
    var bridgeSectionActive by mutableStateOf(false)
    var bridgeProgress by mutableFloatStateOf(0f)
    var datePalmRoadActive by mutableStateOf(false)
    var paddyFieldSectionActive by mutableStateOf(false)

    var distanceMeters by mutableFloatStateOf(0f)
    var score by mutableIntStateOf(0)
    var coinsCollected by mutableIntStateOf(0)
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
        banglaSpeechCooldown = 3.2f
        audioManager.speakBangla(text)
    }

    fun startRun() {
        playerLane = LANE_CENTER
        visualLanePos = LANE_CENTER.toFloat()
        laneTilt = 0f
        playerY = 0f
        playerVelocityY = 0f
        runnerState = RunnerState.RUNNING
        duckTimer = 0f
        invulnerableTimer = 0f

        activePowerUp = null
        powerUpTimeRemaining = 0f
        isLandingFromFlight = false
        landingProtectionActive = false
        landingProtectionTimer = 0f
        protectedHitConsumed = false
        landingHitFlashTimer = 0f
        lastPowerUpHudLabel = ""
        hornCooldownTimer = 0f

        bridgeSectionActive = false
        bridgeProgress = 0f
        datePalmRoadActive = false
        paddyFieldSectionActive = false

        distanceMeters = 0f
        score = 0
        coinsCollected = 0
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
        coinSpeechCooldown = 2.5f
        dangerSpeechCooldown = 3.0f
        next10SecInterval = 10f
        announceBangla("দৌড়া পাগলা, দৌড়া!", duration = 2.4f, force = true)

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
            if (banglaTextTimer <= 0f) {
                banglaAnnouncementText = ""
            }
        }
        if (banglaSpeechCooldown > 0f) banglaSpeechCooldown = (banglaSpeechCooldown - dt).coerceAtLeast(0f)
        if (coinSpeechCooldown > 0f) coinSpeechCooldown = (coinSpeechCooldown - dt).coerceAtLeast(0f)
        if (dangerSpeechCooldown > 0f) dangerSpeechCooldown = (dangerSpeechCooldown - dt).coerceAtLeast(0f)
        if (invulnerableTimer > 0f) invulnerableTimer = (invulnerableTimer - dt).coerceAtLeast(0f)
        if (hornCooldownTimer > 0f) hornCooldownTimer = (hornCooldownTimer - dt).coerceAtLeast(0f)
        if (landingHitFlashTimer > 0f) landingHitFlashTimer = (landingHitFlashTimer - dt).coerceAtLeast(0f)
        if (landingProtectionActive && !isLandingFromFlight) {
            landingProtectionTimer = (landingProtectionTimer - dt).coerceAtLeast(0f)
            if (landingProtectionTimer <= 0f) {
                landingProtectionActive = false
            }
        }

        updateParticles(dt)

        if (runnerState == RunnerState.GAME_OVER) return

        // Power-Up Duration Management (25 seconds)
        if (activePowerUp != null) {
            powerUpTimeRemaining -= dt
            if (activePowerUp == PowerUpType.JETPACK) {
                playerY = (playerY + 4.5f * dt).coerceAtMost(0.75f)
            }
            if (powerUpTimeRemaining <= 0f) {
                deactivatePowerUp()
            }
        }

        // Procedural River Bridge & Bangladeshi Village Biomes (Date Palm Road + Paddy Fields + Rural Bridge)
        if (city == CityType.BANGLADESHI_VILLAGE) {
            val vCycle = distanceMeters % 260f
            datePalmRoadActive = vCycle in 60f..125f
            paddyFieldSectionActive = vCycle in 125f..195f
            if (vCycle in 195f..245f) {
                bridgeSectionActive = true
                bridgeProgress = (vCycle - 195f) / 50f
            } else {
                bridgeSectionActive = false
                bridgeProgress = 0f
            }
            if (Random.nextFloat() < 0.22f && runnerState == RunnerState.RUNNING && playerY <= 0.02f) {
                spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFC4A070), 1)
            }
        } else {
            datePalmRoadActive = false
            paddyFieldSectionActive = false
            val cycleDist = distanceMeters % 180f
            if (cycleDist in 60f..110f) {
                bridgeSectionActive = true
                bridgeProgress = (cycleDist - 60f) / 50f
            } else {
                bridgeSectionActive = false
                bridgeProgress = 0f
            }
        }

        // 10-Second Interval Announcement: "আরও জোরে দৌড়াও!"
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING || runnerState == RunnerState.DUCKING) {
            if (animTime >= next10SecInterval) {
                next10SecInterval += 12f
                announceBangla("আরও জোরে দৌড়াও!", duration = 2.0f)
            }
        }

        // 1. AVI Dog Initial Chase Sequence (~4.5s at start, then falls behind)
        if (dogChasingAtStart && runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG) {
            dogStartTimer -= dt
            dogBarkCooldown -= dt
            if (dogBarkCooldown <= 0f) {
                audioManager.playSoundEffect("dog_bark")
                dogBarkCooldown = 1.6f
            }
            dogZ = PLAYER_Z + 0.095f + sin(animTime * 5f) * 0.012f
            if (dogStartTimer <= 0f) {
                dogChasingAtStart = false
            }
        } else if (!dogChasingAtStart && runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG) {
            if (dogZ < 1.35f) {
                dogZ += 0.35f * dt
            }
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
            if (dogCatchTimer <= 0f) {
                triggerGameOver()
            }
            return
        }

        // 3. Smooth Lane Visual Interpolation
        val targetLaneFloat = playerLane.toFloat()
        val smoothFactor = 1f - exp(-22f * dt)
        val laneDelta = targetLaneFloat - visualLanePos
        visualLanePos += laneDelta * smoothFactor
        if (abs(targetLaneFloat - visualLanePos) < 0.004f) {
            visualLanePos = targetLaneFloat
        }
        laneTilt = (laneDelta * 1.4f).coerceIn(-1f, 1f)

        // 4. Smooth Jump, Flight Descent & Slide Physics
        if (activePowerUp != PowerUpType.JETPACK) {
            if (playerY > 0f || playerVelocityY > 0f) {
                val gravity = if (isLandingFromFlight) 2.2f else 8.2f
                playerVelocityY -= gravity * dt
                playerY += playerVelocityY * dt
                if (playerY <= 0f) {
                    playerY = 0f
                    playerVelocityY = 0f
                    audioManager.playSoundEffect("land")
                    spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFBDBDBD), 5)
                    if (isLandingFromFlight) {
                        isLandingFromFlight = false
                        // Landing Protection stays visible and active for 5s (first valid hit absorbed)
                        landingProtectionActive = true
                        landingProtectionTimer = LANDING_PROTECTION_DURATION
                        protectedHitConsumed = false
                        lastPowerUpHudLabel = "LANDING SHIELD"
                    }
                    if (runnerState == RunnerState.JUMPING) {
                        runnerState = if (duckTimer > 0f) RunnerState.DUCKING else RunnerState.RUNNING
                    }
                }
            }

            if (duckTimer > 0f) {
                duckTimer -= dt
                if (duckTimer <= 0f) {
                    duckTimer = 0f
                    if (runnerState == RunnerState.DUCKING) {
                        runnerState = RunnerState.RUNNING
                    }
                }
            }
        }

        // 5. Smooth Distance & Speed Progression (fair across 500m..10,000m)
        val speedBoost = when (activePowerUp) {
            PowerUpType.MOTORBIKE -> 0.10f
            PowerUpType.JETPACK -> 0.14f
            PowerUpType.BICYCLE -> 0.05f
            null -> 0f
        }
        val metersPerSecond = 11.5f + (runSpeedZ - 0.38f + speedBoost) * 24f
        distanceMeters += metersPerSecond * dt
        while (distanceMeters >= missionTargetMeters) {
            missionTargetMeters += 500
        }
        runSpeedZ = computeSpeedForDistance(distanceMeters)
        score = (distanceMeters * 2f).toInt() + (coinsCollected * 10)

        // 6. Fair Spawning based on Z-travel distance (generous reaction gaps at high distance)
        spawnDistanceAccum += (runSpeedZ + speedBoost) * dt
        val minSpawnGapZ = (0.54f - (runSpeedZ - 0.38f) * 0.30f).coerceIn(0.41f, 0.54f)
        if (spawnDistanceAccum >= minSpawnGapZ) {
            spawnDistanceAccum = 0f
            spawnFairPattern()
        }

        // 7. Swept Obstacle Collision Detection (eliminates tunneling & false deaths)
        val dz = (runSpeedZ + speedBoost) * dt
        var collidedThisFrame = false

        val updatedObstacles = ArrayList<RunObstacle>(obstacles.size)
        for (obs in obstacles) {
            val prevZ = obs.z
            val nextZ = prevZ + dz
            var passed = obs.passed

            // Approaching danger Bengali alert: "সামনে বাধা! সাবধান!"
            if (!passed && dangerSpeechCooldown <= 0f && obs.laneIndex == playerLane && nextZ in 0.46f..0.60f && invulnerableTimer <= 0f) {
                dangerSpeechCooldown = 8.5f
                announceBangla("সামনে বাধা! সাবধান!", duration = 1.6f)
            }

            if (!collidedThisFrame && !passed) {
                val minZ = PLAYER_Z - obs.type.halfDepthZ
                val maxZ = PLAYER_Z + obs.type.halfDepthZ
                val overlapsPlayerZ = (nextZ >= minZ) && (prevZ <= maxZ)

                if (obs.laneIndex == playerLane && overlapsPlayerZ && invulnerableTimer <= 0f) {
                    val hit = if (activePowerUp == PowerUpType.JETPACK) {
                        obs.type == ObstacleType.OVERHEAD_SIGN && playerY < 0.58f
                    } else {
                        when (obs.type) {
                            ObstacleType.BUS, ObstacleType.CAR, ObstacleType.TRUCK, ObstacleType.TRACTOR -> true
                            ObstacleType.CNG, ObstacleType.RICKSHAW, ObstacleType.BICYCLE, ObstacleType.MOTORCYCLE, ObstacleType.BARRIER -> {
                                playerY < obs.type.jumpClearance
                            }
                            ObstacleType.OVERHEAD_SIGN -> {
                                runnerState != RunnerState.DUCKING
                            }
                        }
                    }

                    if (hit) {
                        collidedThisFrame = true
                        passed = true
                        onPlayerHitObstacle()
                    }
                } else if (nextZ > maxZ) {
                    passed = true
                }
            }

            if (nextZ <= 1.20f) {
                updatedObstacles.add(obs.copy(z = nextZ, passed = passed))
            }
        }
        obstacles = updatedObstacles

        // 8. Swept Coin Collection
        val updatedCoins = ArrayList<RunCoin>(coins.size)
        for (coin in coins) {
            val prevZ = coin.z
            val nextZ = prevZ + dz
            var collected = coin.collected

            val overlapsCoinZ = (nextZ >= PLAYER_Z - COIN_HALF_DEPTH) && (prevZ <= PLAYER_Z + COIN_HALF_DEPTH)
            if (!collected && coin.laneIndex == playerLane && overlapsCoinZ) {
                val verticalDist = abs(playerY - coin.heightOffset)
                if (verticalDist < 0.65f || activePowerUp == PowerUpType.JETPACK) {
                    collected = true
                    coinsCollected++
                    audioManager.playSoundEffect("coin")
                    spawnDustParticles(coin.laneIndex.toFloat(), nextZ, Color(0xFFFFD700), 6)
                    if (coinSpeechCooldown <= 0f && coinsCollected % 10 == 1) {
                        coinSpeechCooldown = 11.0f
                        announceBangla("কয়েনগুলো সংগ্রহ করো!", duration = 1.6f)
                    }
                }
            }

            if (!collected && nextZ <= 1.18f) {
                updatedCoins.add(coin.copy(z = nextZ, collected = false))
            }
        }
        coins = updatedCoins

        // 9. Swept Power-Up Pickup Collection
        val updatedPowerUps = ArrayList<RunPowerUp>(powerUps.size)
        for (pup in powerUps) {
            val prevZ = pup.z
            val nextZ = prevZ + dz
            var collected = pup.collected

            val overlapsPupZ = (nextZ >= PLAYER_Z - POWERUP_HALF_DEPTH) && (prevZ <= PLAYER_Z + POWERUP_HALF_DEPTH)
            if (!collected && pup.laneIndex == playerLane && overlapsPupZ) {
                collected = true
                activatePowerUp(pup.type)
            }

            if (!collected && nextZ <= 1.18f) {
                updatedPowerUps.add(pup.copy(z = nextZ, collected = false))
            }
        }
        powerUps = updatedPowerUps
    }

    fun activatePowerUp(type: PowerUpType) {
        activePowerUp = type
        powerUpTimeRemaining = MAX_POWERUP_DURATION
        isLandingFromFlight = false
        landingProtectionActive = false
        landingProtectionTimer = 0f
        protectedHitConsumed = false
        lastPowerUpHudLabel = type.displayName
        audioManager.playSoundEffect("powerup_pickup")
        spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 12)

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
        }
    }

    fun deactivatePowerUp(instantDrop: Boolean = false) {
        val expiredType = activePowerUp ?: return
        activePowerUp = null
        powerUpTimeRemaining = 0f
        if (expiredType == PowerUpType.JETPACK && !instantDrop && playerY > 0.05f) {
            // Smooth visible descent + active landing protection while descending and after landing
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
            playerY = 0f
            playerVelocityY = 0f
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
        // 1. Valid collision ends active vehicle/flying power-up and returns player safely to running
        if (activePowerUp != null) {
            val wasJetpack = activePowerUp == PowerUpType.JETPACK
            deactivatePowerUp(instantDrop = !wasJetpack)
            if (!wasJetpack) {
                invulnerableTimer = 1.6f
            } else {
                // First hit while flying already dropped shield to landing; debounce this frame
                invulnerableTimer = 1.2f
            }
            runnerState = RunnerState.RUNNING
            duckTimer = 0f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 12)
            audioManager.playSoundEffect("shield_absorb")
            return
        }

        // 2. First-hit landing protection after flying finishes (absorbs first valid collision safely)
        if (landingProtectionActive && !protectedHitConsumed) {
            protectedHitConsumed = true
            landingProtectionActive = false
            landingProtectionTimer = 0f
            landingHitFlashTimer = 1.0f
            invulnerableTimer = 1.4f
            runnerState = RunnerState.RUNNING
            duckTimer = 0f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFAB00), 14)
            audioManager.playSoundEffect("shield_absorb")
            announceBangla("সাবধানে!", duration = 1.6f, force = true)
            return
        }

        // 3. Subsequent valid collision causes normal defeat
        runnerState = RunnerState.TRIPPED
        duckTimer = 0f
        if (!dogChasingAtStart && dogZ > 1.18f) {
            dogZ = 1.16f
        }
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
            val obsType = pickCityObstacle()
            newObstacles.add(
                RunObstacle(
                    id = nextObstacleId++,
                    laneIndex = lane,
                    z = 0.0f,
                    type = obsType
                )
            )
        }

        val safeRoll = Random.nextFloat()
        var coinJumpArc = false
        if (safeRoll < 0.22f) {
            newObstacles.add(
                RunObstacle(
                    id = nextObstacleId++,
                    laneIndex = safeLane,
                    z = 0.0f,
                    type = ObstacleType.BARRIER
                )
            )
            coinJumpArc = true
        } else if (safeRoll < 0.36f) {
            newObstacles.add(
                RunObstacle(
                    id = nextObstacleId++,
                    laneIndex = safeLane,
                    z = 0.0f,
                    type = ObstacleType.OVERHEAD_SIGN
                )
            )
        }

        obstacles = obstacles + newObstacles

        // Spawn 3 coins cleanly aligned inside safeLane (never inside obstacles)
        val newCoins = ArrayList<RunCoin>(3)
        for (i in 0..2) {
            val coinZ = -0.08f - i * 0.065f
            val hOffset = if (coinJumpArc && i == 0) 0.45f else 0f
            newCoins.add(
                RunCoin(
                    id = nextCoinId++,
                    laneIndex = safeLane,
                    z = coinZ,
                    heightOffset = hOffset
                )
            )
        }
        coins = coins + newCoins

        // Power-Up Spawn Chance (guaranteed in safeLane or unblocked lane so it NEVER overlaps a bus/truck!)
        if (activePowerUp == null && powerUps.isEmpty() && Random.nextFloat() < 0.16f) {
            val unblockedLanes = (0..2).filter { l -> blockedLanes.none { it == l } }
            val powerUpLane = unblockedLanes.ifEmpty { listOf(safeLane) }.random()
            val powerUpType = PowerUpType.entries.toTypedArray().random()
            powerUps = powerUps + RunPowerUp(
                id = nextPowerUpId++,
                laneIndex = powerUpLane,
                z = -0.14f,
                type = powerUpType
            )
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
                r < 0.40f -> ObstacleType.MOTORCYCLE
                r < 0.58f -> ObstacleType.RICKSHAW
                r < 0.72f -> ObstacleType.CNG
                r < 0.84f -> ObstacleType.TRACTOR
                else -> ObstacleType.BARRIER
            }
        }
    }

    private fun updateParticles(dt: Float) {
        if (particles.isEmpty()) return
        particles = particles.mapNotNull { p ->
            val nextLife = p.life - dt * 2.2f
            if (nextLife > 0f) {
                p.copy(
                    lanePos = p.lanePos + p.vx * dt,
                    yOffset = p.yOffset + p.vy * dt,
                    life = nextLife
                )
            } else {
                null
            }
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
        particles = (particles + added).takeLast(32)
    }

    // Swipe Inputs
    fun moveLeft() {
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING || runnerState == RunnerState.DUCKING) {
            playerLane = (playerLane - 1).coerceIn(LANE_LEFT, LANE_RIGHT)
        }
    }

    fun moveRight() {
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING || runnerState == RunnerState.DUCKING) {
            playerLane = (playerLane + 1).coerceIn(LANE_LEFT, LANE_RIGHT)
        }
    }

    fun jump() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if ((runnerState == RunnerState.RUNNING || runnerState == RunnerState.DUCKING) && playerY <= 0.01f) {
            runnerState = RunnerState.JUMPING
            duckTimer = 0f
            playerVelocityY = 3.85f
            playerY = 0.01f
            audioManager.playSoundEffect("jump")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 6)
        }
    }

    fun duck() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if (runnerState == RunnerState.JUMPING && playerY > 0f) {
            playerVelocityY = -6.0f
            duckTimer = 0.65f
        } else if (runnerState == RunnerState.RUNNING && playerY <= 0.01f) {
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
    }

    fun stopRun() {
        audioManager.stopAmbientSound()
        audioManager.stopBackgroundMusic()
    }
}
