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
import kotlin.random.Random

enum class CityType(val cityName: String, val description: String, val primaryColor: Color) {
    DHAKA("DHAKA", "Urban roads, busy traffic (rickshaws, CNGs, buses), city skyscrapers", Color(0xFFE94560)),
    RAJBARI("RAJBARI", "Semi-urban/rural roads, lush greenery, village trees & rivers", Color(0xFF2E7D32)),
    GAZIPUR("GAZIPUR", "Industrial outskirts, wide highways, factories & brick kilns", Color(0xFFFF9800))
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
) {
    BUS(requiresJump = false, requiresDuck = false, jumpClearance = 99f),
    CNG(requiresJump = true, requiresDuck = false, jumpClearance = 0.24f),
    RICKSHAW(requiresJump = true, requiresDuck = false, jumpClearance = 0.22f),
    BARRIER(requiresJump = true, requiresDuck = false, jumpClearance = 0.18f),
    OVERHEAD_SIGN(requiresJump = false, requiresDuck = true, jumpClearance = 99f)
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
    val laneIndex: Int, // Strictly 0, 1, 2
    val z: Float,
    val heightOffset: Float = 0f, // 0f = ground, >0f = jump arc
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
        const val COIN_HALF_DEPTH = 0.042f
        const val POWERUP_HALF_DEPTH = 0.045f
        const val MAX_POWERUP_DURATION = 25.0f
    }

    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)
    val audioManager = AudioManager(context)

    // Strict 3-lane integer (0 = LEFT, 1 = CENTER, 2 = RIGHT)
    var playerLane by mutableIntStateOf(LANE_CENTER)
    var visualLanePos by mutableFloatStateOf(LANE_CENTER.toFloat())
    var laneTilt by mutableFloatStateOf(0f) // -1..1 for leaning animation during lane switch

    // Jump & Slide physics (normalized units: 0f = ground, ~0.95f = peak jump)
    var playerY by mutableFloatStateOf(0f)
    var playerVelocityY by mutableFloatStateOf(0f)
    var runnerState by mutableStateOf(RunnerState.RUNNING)
    var duckTimer by mutableFloatStateOf(0f)

    // Special Vehicle & Flying Power-Up State
    var activePowerUp by mutableStateOf<PowerUpType?>(null)
    var powerUpTimeRemaining by mutableFloatStateOf(0f)
    var hornCooldownTimer by mutableFloatStateOf(0f)

    // River Bridge Procedural Environment State
    var bridgeSectionActive by mutableStateOf(false)
    var bridgeProgress by mutableFloatStateOf(0f)

    var distanceMeters by mutableFloatStateOf(0f)
    var score by mutableIntStateOf(0)
    var coinsCollected by mutableIntStateOf(0)
    var bestScore by mutableIntStateOf(prefs.getInt("city_run_best_score", 0))

    // Speed in normalized Z units per second (smooth delta-time progression)
    var runSpeedZ by mutableFloatStateOf(0.42f)
    var obstacles by mutableStateOf(listOf<RunObstacle>())
    var coins by mutableStateOf(listOf<RunCoin>())
    var powerUps by mutableStateOf(listOf<RunPowerUp>())
    var particles by mutableStateOf(listOf<RunnerParticle>())
    var animTime by mutableFloatStateOf(0f)
    var frameTick by mutableLongStateOf(0L)

    // AVI Dog System
    var dogZ by mutableFloatStateOf(PLAYER_Z + 0.11f)
    var dogChasingAtStart by mutableStateOf(value = true)
    var dogStartTimer by mutableFloatStateOf(4.5f) // ~4.5 seconds opening chase
    private var dogBarkCooldown = 1.4f
    private var dogCatchTimer = 0f

    // Bengali Speech Announcements
    var banglaAnnouncementText by mutableStateOf("")
    private var banglaTextTimer = 0f
    private var next10SecInterval = 10f

    private var nextObstacleId = 0L
    private var nextCoinId = 0L
    private var nextPowerUpId = 0L
    private var nextParticleId = 0L
    private var spawnDistanceAccum = 0f
    private var lastSafeLane = LANE_CENTER

    fun startRun() {
        playerLane = LANE_CENTER
        visualLanePos = LANE_CENTER.toFloat()
        laneTilt = 0f
        playerY = 0f
        playerVelocityY = 0f
        runnerState = RunnerState.RUNNING
        duckTimer = 0f

        activePowerUp = null
        powerUpTimeRemaining = 0f
        hornCooldownTimer = 0f

        bridgeSectionActive = false
        bridgeProgress = 0f

        distanceMeters = 0f
        score = 0
        coinsCollected = 0
        runSpeedZ = 0.42f

        obstacles = emptyList()
        coins = emptyList()
        powerUps = emptyList()
        particles = emptyList()
        animTime = 0f

        dogZ = PLAYER_Z + 0.10f
        dogChasingAtStart = true
        dogStartTimer = 4.5f
        dogBarkCooldown = 1.4f
        dogCatchTimer = 0f

        // Start announcement: "দৌড়া পাগলা, দৌড়া!"
        banglaAnnouncementText = "দৌড়া পাগলা, দৌড়া!"
        banglaTextTimer = 2.5f
        next10SecInterval = 10f
        audioManager.speakBangla("দৌড়া পাগলা, দৌড়া!")

        spawnDistanceAccum = 0.35f // Spawn first pattern quickly
        lastSafeLane = LANE_CENTER
        frameTick++

        audioManager.startBackgroundMusic()
        audioManager.playSoundEffect("dog_bark")
    }

    fun updateGame(deltaTimeSeconds: Float = 1f / 60f) {
        val dt = deltaTimeSeconds.coerceIn(0.001f, 0.05f)
        animTime += dt
        frameTick++

        if (banglaTextTimer > 0f) {
            banglaTextTimer -= dt
            if (banglaTextTimer <= 0f) {
                banglaAnnouncementText = ""
            }
        }

        if (hornCooldownTimer > 0f) {
            hornCooldownTimer -= dt
        }

        updateParticles(dt)

        if (runnerState == RunnerState.GAME_OVER) return

        // Power-Up Duration Management (Strict 25 Seconds limit)
        if (activePowerUp != null) {
            powerUpTimeRemaining -= dt
            if (activePowerUp == PowerUpType.JETPACK) {
                // Elevate player smoothly into flying height
                playerY = (playerY + 4.5f * dt).coerceAtMost(0.75f)
            }
            if (powerUpTimeRemaining <= 0f) {
                deactivatePowerUp()
            }
        }

        // Procedural River & Bridge Transition Loop
        val cycleDist = distanceMeters % 180f
        if (cycleDist in 60f..110f) {
            bridgeSectionActive = true
            bridgeProgress = (cycleDist - 60f) / 50f
        } else {
            bridgeSectionActive = false
            bridgeProgress = 0f
        }

        // 10-Second Interval Announcement: "আরও জোরে!"
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING || runnerState == RunnerState.DUCKING) {
            if (animTime >= next10SecInterval) {
                next10SecInterval += 10f
                banglaAnnouncementText = "আরও জোরে!"
                banglaTextTimer = 2.0f
                audioManager.speakBangla("আরও জোরে!")
            }
        }

        // 1. AVI Dog Initial Chase Sequence (~4.5s at start, then leaves normal gameplay)
        if (dogChasingAtStart && (runnerState != RunnerState.TRIPPED) && (runnerState != RunnerState.CAUGHT_BY_DOG)) {
            dogStartTimer -= dt
            dogBarkCooldown -= dt
            if (dogBarkCooldown <= 0f) {
                audioManager.playSoundEffect("dog_bark")
                dogBarkCooldown = 1.6f
            }
            dogZ = PLAYER_Z + 0.095f + kotlin.math.sin(animTime * 5f) * 0.012f
            if (dogStartTimer <= 0f) {
                dogChasingAtStart = false
            }
        } else if (!dogChasingAtStart && runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG) {
            // AVI falls behind and disappears offscreen
            if (dogZ < 1.35f) {
                dogZ += 0.35f * dt
            }
        }

        // 2. Tripped -> AVI returns from behind -> Runs toward player -> Catches player -> Game Over
        if (runnerState == RunnerState.TRIPPED) {
            dogZ -= 0.48f * dt
            if (dogZ <= PLAYER_Z + 0.03f) {
                dogZ = PLAYER_Z + 0.03f
                runnerState = RunnerState.CAUGHT_BY_DOG
                audioManager.playSoundEffect("dog_catch")
                dogCatchTimer = 0.65f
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

        // 3. Smooth Lane Visual Interpolation (strictly locked to playerLane 0..2)
        val targetLaneFloat = playerLane.toFloat()
        val smoothFactor = 1f - exp(-18f * dt)
        val laneDelta = targetLaneFloat - visualLanePos
        visualLanePos += laneDelta * smoothFactor
        if (abs(targetLaneFloat - visualLanePos) < 0.004f) {
            visualLanePos = targetLaneFloat
        }
        laneTilt = (laneDelta * 1.4f).coerceIn(-1f, 1f)

        // 4. Smooth Jump & Slide Physics (when not flying)
        if (activePowerUp != PowerUpType.JETPACK) {
            if (playerY > 0f || playerVelocityY > 0f) {
                playerVelocityY -= 7.8f * dt
                playerY += playerVelocityY * dt
                if (playerY <= 0f) {
                    playerY = 0f
                    playerVelocityY = 0f
                    audioManager.playSoundEffect("land")
                    spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFBDBDBD), 5)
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

        // 5. Distance & Speed Progression
        val speedBoost = when (activePowerUp) {
            PowerUpType.MOTORBIKE -> 0.14f
            PowerUpType.JETPACK -> 0.18f
            PowerUpType.BICYCLE -> 0.06f
            null -> 0f
        }
        val metersPerSecond = 12f + (runSpeedZ - 0.42f + speedBoost) * 28f
        distanceMeters += metersPerSecond * dt
        runSpeedZ = (0.42f + (distanceMeters / 950f)).coerceAtMost(0.82f)
        score = (distanceMeters * 2f).toInt() + (coinsCollected * 10)

        // 6. Fair Spawning based on Z-travel distance
        spawnDistanceAccum += (runSpeedZ + speedBoost) * dt
        val minSpawnGapZ = (0.46f - (runSpeedZ - 0.42f) * 0.16f).coerceIn(0.32f, 0.46f)
        if (spawnDistanceAccum >= minSpawnGapZ) {
            spawnDistanceAccum = 0f
            spawnFairPattern()
        }

        // 7. Update Obstacles & Accurate Collision Detection
        val dz = (runSpeedZ + speedBoost) * dt
        var collidedThisFrame = false

        val updatedObstacles = ArrayList<RunObstacle>(obstacles.size)
        for (obs in obstacles) {
            val nextZ = obs.z + dz
            var passed = obs.passed

            if (!collidedThisFrame && !passed) {
                if (obs.laneIndex == playerLane && abs(nextZ - PLAYER_Z) <= COLLISION_HALF_DEPTH) {
                    val hit = if (activePowerUp == PowerUpType.JETPACK) {
                        // Flying high avoids ground obstacles! Only overhead signs hit
                        obs.type == ObstacleType.OVERHEAD_SIGN && playerY < 0.60f
                    } else {
                        when (obs.type) {
                            ObstacleType.BUS -> true
                            ObstacleType.CNG, ObstacleType.RICKSHAW, ObstacleType.BARRIER -> {
                                playerY < obs.type.jumpClearance
                            }
                            ObstacleType.OVERHEAD_SIGN -> {
                                runnerState != RunnerState.DUCKING
                            }
                        }
                    }

                    if (hit) {
                        collidedThisFrame = true
                        onPlayerHitObstacle()
                    } else {
                        passed = true
                    }
                } else if (nextZ > PLAYER_Z + COLLISION_HALF_DEPTH) {
                    passed = true
                }
            }

            if (nextZ <= 1.20f) {
                updatedObstacles.add(obs.copy(z = nextZ, passed = passed))
            }
        }
        obstacles = updatedObstacles

        // 8. Update Coins & Collection
        val updatedCoins = ArrayList<RunCoin>(coins.size)
        for (coin in coins) {
            val nextZ = coin.z + dz
            var collected = coin.collected

            if (!collected && coin.laneIndex == playerLane && abs(nextZ - PLAYER_Z) <= COIN_HALF_DEPTH) {
                val verticalDist = abs(playerY - coin.heightOffset)
                if (verticalDist < 0.65f || activePowerUp == PowerUpType.JETPACK) {
                    collected = true
                    coinsCollected++
                    audioManager.playSoundEffect("coin")
                    spawnDustParticles(coin.laneIndex.toFloat(), nextZ, Color(0xFFFFD700), 6)
                }
            }

            if (!collected && nextZ <= 1.18f) {
                updatedCoins.add(coin.copy(z = nextZ, collected = false))
            }
        }
        coins = updatedCoins

        // 9. Update Power-Up Pickups & Collection
        val updatedPowerUps = ArrayList<RunPowerUp>(powerUps.size)
        for (pup in powerUps) {
            val nextZ = pup.z + dz
            var collected = pup.collected

            if (!collected && pup.laneIndex == playerLane && abs(nextZ - PLAYER_Z) <= POWERUP_HALF_DEPTH) {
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
        audioManager.playSoundEffect("powerup_pickup")
        spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 12)

        when (type) {
            PowerUpType.MOTORBIKE -> audioManager.playSoundEffect("motorcycle_horn")
            PowerUpType.BICYCLE -> audioManager.playSoundEffect("bicycle_bell")
            PowerUpType.JETPACK -> audioManager.playSoundEffect("jetpack")
        }
    }

    fun deactivatePowerUp() {
        if (activePowerUp != null) {
            activePowerUp = null
            powerUpTimeRemaining = 0f
            playerY = 0f
            playerVelocityY = 0f
            audioManager.playSoundEffect("powerup_expire")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 8)
        }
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

    private fun onPlayerHitObstacle() {
        // Hitting severe obstacle loses active vehicle/powerup
        if (activePowerUp != null) {
            deactivatePowerUp()
        }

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
        val blockCount = if (Random.nextFloat() < 0.55f) 1 else 2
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

        obstacles += newObstacles

        // Spawn 3 coins cleanly aligned inside safeLane
        val newCoins = ArrayList<RunCoin>(3)
        for (i in 0..2) {
            val coinZ = -i * 0.065f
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

        // Power-Up Spawn Chance (every ~400 meters or random roll)
        if (activePowerUp == null && powerUps.isEmpty() && Random.nextFloat() < 0.16f) {
            val powerUpLane = (0..2).random()
            val powerUpType = PowerUpType.entries.toTypedArray().random()
            powerUps = powerUps + RunPowerUp(
                id = nextPowerUpId++,
                laneIndex = powerUpLane,
                z = -0.12f,
                type = powerUpType
            )
        }
    }

    private fun pickCityObstacle(): ObstacleType {
        val r = Random.nextFloat()
        return when (city) {
            CityType.DHAKA -> when {
                r < 0.24f -> ObstacleType.RICKSHAW
                r < 0.48f -> ObstacleType.CNG
                r < 0.72f -> ObstacleType.BUS
                r < 0.86f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BARRIER
            }
            CityType.RAJBARI -> when {
                r < 0.34f -> ObstacleType.RICKSHAW
                r < 0.56f -> ObstacleType.CNG
                r < 0.76f -> ObstacleType.BARRIER
                r < 0.90f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BUS
            }
            CityType.GAZIPUR -> when {
                r < 0.30f -> ObstacleType.BUS
                r < 0.54f -> ObstacleType.CNG
                r < 0.74f -> ObstacleType.BARRIER
                r < 0.90f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.RICKSHAW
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
            playerVelocityY = 3.6f
            playerY = 0.01f
            audioManager.playSoundEffect("jump")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 6)
        }
    }

    fun duck() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if (runnerState == RunnerState.JUMPING && playerY > 0f) {
            playerVelocityY = -5.2f
            duckTimer = 0.65f
        } else if (runnerState == RunnerState.RUNNING && playerY <= 0.01f) {
            runnerState = RunnerState.DUCKING
            duckTimer = 0.65f
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFD7CCC8), 4)
        }
    }

    private fun triggerGameOver() {
        runnerState = RunnerState.GAME_OVER
        if (score > bestScore) {
            bestScore = score
            prefs.edit { putInt("city_run_best_score", score) }
        }
        val currentCoins = prefs.getInt("total_coins", 100)
        prefs.edit { putInt("total_coins", currentCoins + coinsCollected) }
    }

    fun stopRun() {
        audioManager.stopBackgroundMusic()
    }
}
