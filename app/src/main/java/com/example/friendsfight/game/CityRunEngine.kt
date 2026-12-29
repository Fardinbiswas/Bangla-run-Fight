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
        "কাটাখালি বাজার, বিশ্বাস বাড়ি, ছব্দার/আব্দুল ভিলা, পদ্মা ও জুলা নদী",
        Color(0xFF43A047)
    ),
    CHATTOGRAM(
        "CHATTOGRAM",
        "আগ্রাবাদ, জিইসি মোড়, চকবাজার, পতেঙ্গা সমুদ্রসৈকত ও ফয়েজ লেক",
        Color(0xFF00ACC1)
    ),
    RANGPUR(
        "RANGPUR",
        "জাহাজ কোম্পানি মোড়, সিটি বাজার, ধাপ ও মেডিকেল মোড়",
        Color(0xFF8E24AA)
    ),
    RANGAMATI(
        "RANGAMATI",
        "কাপ্তাই লেক, ঝুলন্ত সেতু, সবুজ পাহাড় ও নৌকা উদ্ধার মিশন",
        Color(0xFF00897B)
    ),
    PADMA_BRIDGE(
        "PADMA BRIDGE",
        "মাওয়া প্রান্ত, বিশাল পদ্মা সেতু, মাঝনদী পাইলন ও জাজিরা প্রান্ত",
        Color(0xFF0288D1)
    )
}

object VehicleScaleConfig {
    // Consistent world-space dimensions anchored to ROAD_WIDTH=7.4m, LANE_SPACING=2.4m, RAIL_HALF_GAUGE=0.68m
    const val LANE_SPACING = 2.4f
    const val ROAD_WIDTH = 7.4f
    const val RAIL_HALF_GAUGE = 0.68f
    const val RAIL_TOP_Y = 0.11f
    const val WATER_SURFACE_Y = 0.01f

    // Passenger Bus (Dhaka BRTC-inspired): ~65% of 2.4m lane width so road & adjacent lanes remain visible
    const val BUS_SCALE = 0.78f
    const val BUS_WIDTH = 2.02f * BUS_SCALE       // ~1.58m
    const val BUS_LENGTH = 5.25f * BUS_SCALE      // ~4.10m
    const val BUS_WHEEL_RADIUS = 0.36f
    const val BUS_HIT_HALF_Z = 0.032f

    // Bangladesh Railway Diesel Locomotive + 4 Coupled Passenger Coaches: exact gauge match to steel rails (±0.68m)
    const val TRAIN_CARRIAGE_COUNT = 4            // 1 locomotive + 4 passenger carriages = 5 connected units
    const val TRAIN_SCALE = 0.72f
    const val TRAIN_BODY_WIDTH = 1.48f
    const val TRAIN_WHEEL_RADIUS = 0.23f
    const val TRAIN_WHEEL_CENTER_Y = RAIL_TOP_Y + TRAIN_WHEEL_RADIUS // 0.34f — rests flush on top of rail!
    const val TRAIN_LOCO_LENGTH = 3.40f
    const val TRAIN_COACH_LENGTH = 2.85f
    const val TRAIN_COUPLER_GAP = 0.22f
    const val TRAIN_UNIT_PITCH = TRAIN_COACH_LENGTH + TRAIN_COUPLER_GAP // 3.07m between coach centers
    const val TRAIN_HIT_HALF_Z = 0.044f

    // Rangamati Kaptai Lake Rescue Launch: balanced draft sitting right in the water surface
    const val BOAT_SCALE = 0.82f
    const val BOAT_WIDTH = 2.08f * BOAT_SCALE     // ~1.71m
    const val BOAT_LENGTH = 5.40f * BOAT_SCALE    // ~4.43m
    const val BOAT_WATERLINE_Y = -0.08f           // keel submerged ~6.4cm, chine flush at +0.01m water surface
    const val BOAT_HIT_HALF_Z = 0.034f

    // Smart Brake Warning thresholds (distance-based, visible stopping trigger box!)
    const val STOP_WARNING_LEAD_METERS = 85f
    const val STOP_ZONE_BEFORE_METERS = 22f
    const val STOP_OVERSHOOT_METERS = 18f
    const val STOP_MAX_SPEED_KMH = 18f
    const val STOP_APPROACH_ASSIST_METERS = 42f
    const val MISSION_WORLD_Z_PER_METER = 0.028f * 58f // matches CityRunGLView Z_SCALE=58f

    // Consistent hero proportions inside each vehicle cabin/cockpit
    const val HERO_BUS_SCALE = 0.76f
    const val HERO_TRAIN_SCALE = 0.72f
    const val HERO_BOAT_SCALE = 0.82f
}

data class TrainCarriagePose(
    val x: Float,
    val zOffset: Float,
    val yawDeg: Float,
    val bobY: Float
)

/**
 * Breadcrumb arc-length follower so all 4 coupled passenger carriages smoothly trace
 * the exact rail curve/lane trajectory taken by the front locomotive without drifting or overlapping.
 */
class TrainFollowBuffer(private val capacity: Int = 128) {
    private val dists = FloatArray(capacity)
    private val xs = FloatArray(capacity)
    private var head = 0
    private var count = 0

    fun reset(startX: Float, startDist: Float = 0f) {
        head = 0
        count = 0
        record(startDist, startX)
    }

    fun record(distanceMeters: Float, worldX: Float) {
        if (count > 0) {
            val prevIdx = (head - 1 + capacity) % capacity
            if (distanceMeters - dists[prevIdx] < 0.15f && abs(worldX - xs[prevIdx]) < 0.01f) {
                return
            }
        }
        dists[head] = distanceMeters
        xs[head] = worldX
        head = (head + 1) % capacity
        if (count < capacity) count++
    }

    fun sample(currentDistMeters: Float, behindMeters: Float, fallbackX: Float): Pair<Float, Float> {
        if (count <= 1) return fallbackX to 0f
        val targetDist = currentDistMeters - behindMeters
        var newestIdx = (head - 1 + capacity) % capacity
        if (targetDist >= dists[newestIdx]) {
            return xs[newestIdx] to 0f
        }
        var olderIdx = newestIdx
        for (step in 1 until count) {
            val idx = (head - 1 - step + capacity) % capacity
            if (dists[idx] <= targetDist) {
                val d0 = dists[idx]
                val d1 = dists[olderIdx]
                val span = (d1 - d0).coerceAtLeast(0.0001f)
                val t = ((targetDist - d0) / span).coerceIn(0f, 1f)
                val x = xs[idx] + (xs[olderIdx] - xs[idx]) * t
                val dx = xs[olderIdx] - xs[idx]
                val yawDeg = (kotlin.math.atan2(dx, span * VehicleScaleConfig.MISSION_WORLD_Z_PER_METER) * 180.0 / kotlin.math.PI)
                    .toFloat().coerceIn(-18f, 18f)
                return x to yawDeg
            }
            olderIdx = idx
        }
        // Fallback smoothly clamps to oldest recorded point
        val oldestIdx = (head - count + capacity) % capacity
        return xs[oldestIdx] to 0f
    }
}

data class SmashedVehicle(
    val active: Boolean = false,
    val type: ObstacleType = ObstacleType.CNG,
    val variant: Int = 0,
    val x: Float = 0f,          // world X (m), road spans -3.7..+3.7, roadside curbs beyond ±3.8
    val y: Float = 0f,          // world Y height above road
    val z: Float = 0f,          // normalized Z matching CityRunEngine PLAYER_Z
    val vx: Float = 0f,         // lateral m/s toward roadside
    val vy: Float = 0f,         // upward pop m/s
    val vz: Float = 0f,         // forward normalized Z delta/s
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val yawDeg: Float = 0f,
    val vPitch: Float = 0f,
    val vRoll: Float = 0f,
    val vYaw: Float = 0f,
    val life: Float = 0f
)

/**
 * Pure Kotlin rigid-body impulse physics for small traffic vehicles hit by the Dhaka Rescue Bus.
 * Mass-scaled impulse launches vehicles cleanly toward the roadside with tumbling, ground bounce & curb deflection.
 */
object BusSmashPhysics {
    const val POOL_SIZE = 12
    const val GRAVITY = -22.0f
    const val ROADSIDE_WALL_X = 5.4f

    fun isSmashableSmallVehicle(type: ObstacleType): Boolean = when (type) {
        ObstacleType.CNG,
        ObstacleType.RICKSHAW,
        ObstacleType.CAR,
        ObstacleType.MOTORCYCLE,
        ObstacleType.BICYCLE -> true
        else -> false
    }

    fun massFor(type: ObstacleType): Float = when (type) {
        ObstacleType.BICYCLE -> 50f
        ObstacleType.MOTORCYCLE -> 160f
        ObstacleType.RICKSHAW -> 190f
        ObstacleType.CNG -> 420f
        ObstacleType.CAR -> 1050f
        else -> 320f
    }

    fun launchFromBus(
        type: ObstacleType,
        busWorldX: Float,
        vehicleWorldX: Float,
        vehicleZ: Float,
        busSpeedKmh: Float,
        variant: Int
    ): SmashedVehicle {
        val mass = massFor(type)
        val busMass = 9500f
        val impactRatio = (busMass / (busMass + mass)).coerceIn(0.75f, 1.0f)
        val speedFactor = (busSpeedKmh / 48f).coerceIn(0.55f, 1.55f)
        val lightBoost = (420f / mass).coerceIn(0.68f, 1.75f)
        // Push outward away from bus center toward nearest roadside edge
        val sideSign = when {
            vehicleWorldX - busWorldX > 0.08f -> 1f
            vehicleWorldX - busWorldX < -0.08f -> -1f
            vehicleWorldX >= 0f -> 1f
            else -> -1f
        }
        val vx = sideSign * (7.2f + 2.8f * lightBoost) * impactRatio * speedFactor
        val vy = (4.6f + 2.6f * lightBoost) * speedFactor.coerceAtMost(1.35f)
        val vz = -0.18f * speedFactor * impactRatio // tossed slightly ahead & off-line
        return SmashedVehicle(
            active = true,
            type = type,
            variant = variant,
            x = vehicleWorldX,
            y = 0.08f,
            z = vehicleZ,
            vx = vx,
            vy = vy,
            vz = vz,
            pitchDeg = 0f,
            rollDeg = 0f,
            yawDeg = sideSign * 14f,
            vPitch = 210f * lightBoost,
            vRoll = -sideSign * 340f * lightBoost,
            vYaw = sideSign * 260f * lightBoost,
            life = 2.6f
        )
    }

    fun step(v: SmashedVehicle, dt: Float, roadDz: Float): SmashedVehicle {
        if (!v.active) return v
        val life = v.life - dt
        if (life <= 0f) return v.copy(active = false, life = 0f)

        var vx = v.vx * exp(-1.15f * dt)
        var vy = v.vy + GRAVITY * dt
        val vz = v.vz * exp(-2.0f * dt)
        var x = v.x + vx * dt
        var y = v.y + vy * dt
        val z = v.z + roadDz + vz * dt
        var vPitch = v.vPitch
        var vRoll = v.vRoll
        var vYaw = v.vYaw

        // Ground bounce & friction damping
        if (y <= 0f) {
            y = 0f
            if (vy < -1.2f) {
                vy = -vy * 0.36f
                vx *= 0.72f
                vPitch *= 0.65f
                vRoll *= 0.65f
                vYaw *= 0.68f
            } else {
                vy = 0f
                vx *= 0.86f
                vPitch *= 0.80f
                vRoll *= 0.80f
                vYaw *= 0.82f
            }
        }
        // Roadside curb / barrier bounce so vehicles visibly settle along the roadside instead of flying infinitely off-world
        if (x > ROADSIDE_WALL_X) {
            x = ROADSIDE_WALL_X
            vx = -abs(vx) * 0.32f
            vYaw *= -0.5f
        } else if (x < -ROADSIDE_WALL_X) {
            x = -ROADSIDE_WALL_X
            vx = abs(vx) * 0.32f
            vYaw *= -0.5f
        }
        if (z > 1.28f) return v.copy(active = false, life = 0f)

        return v.copy(
            x = x,
            y = y,
            z = z,
            vx = vx,
            vy = vy,
            vz = vz,
            pitchDeg = v.pitchDeg + vPitch * dt,
            rollDeg = v.rollDeg + vRoll * dt,
            yawDeg = v.yawDeg + vYaw * dt,
            vPitch = vPitch,
            vRoll = vRoll,
            vYaw = vYaw,
            life = life
        )
    }
}

enum class VehicleTransitionPhase {
    NONE,
    BOARDING,
    DRIVING,
    EXITING
}

enum class StopZoneState {
    NONE,
    APPROACHING,
    INSIDE_STOP_ZONE,
    OVERSHOT
}

enum class InteractiveMissionMode(
    val titleBn: String,
    val storyBn: String,
    val goalMeters: Float,
    val rewardCoins: Int
) {
    NONE("", "", 0f, 0),
    RAJBARI_TRAIN_RESCUE(
        "ট্রেন উদ্ধার মিশন",
        "শত্রুরা চালককে আক্রমণ করেছে! ট্রেনটি চালিয়ে পরবর্তী স্টেশনে থামাও!",
        420f,
        240
    ),
    DHAKA_BUS_RESCUE(
        "জরুরি বাস উদ্ধার",
        "যাত্রীরা বিপদে! বাস চালিয়ে নিরাপদ স্টপেজে পৌঁছে দাও!",
        420f,
        220
    ),
    DHAKA_CAR_ESCAPE(
        "গাড়ি এস্কেপ মিশন",
        "গাড়ির দরজা খুলে ভেতরে ওঠো! ট্রাফিক সরিয়ে সামনে এগিয়ে যাও!",
        360f,
        200
    ),
    RANGAMATI_BOAT_RESCUE(
        "নৌকা উদ্ধার মিশন",
        "কাপ্তাই লেকে আটকে পড়া মানুষদের নৌকায় করে উদ্ধার করো!",
        380f,
        260
    )
}

enum class RunnerState {
    RUNNING, JUMPING, FALLING, LANDING, DUCKING, SWIMMING, TRIPPED, CAUGHT_BY_DOG, GAME_OVER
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
    STATION_OVERHEAD(requiresJump = false, requiresDuck = true, jumpClearance = 99f, halfDepthZ = 0.022f),
    // River swimming hazards (Padma & Jula crossings)
    FLOATING_LOG(requiresJump = true, requiresDuck = false, jumpClearance = 0.18f, halfDepthZ = 0.024f),
    RIVER_BOAT(requiresJump = false, requiresDuck = false, jumpClearance = 99f, halfDepthZ = 0.032f)
}

data class RescueMarker(
    val id: Long,
    val laneIndex: Int,
    val z: Float,
    val collected: Boolean = false
)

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
    val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE,
    val enableSoloAiRivals: Boolean = true,
    val worldSeed: Long = 0L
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
        // Connected passenger coaches have ZERO gap and completely flat obstacle-free roofs.
        const val TRAIN_ROOF_Y = 1.08f
        const val TRAIN_CARRIAGE_LEN = 0.25f
        const val TRAIN_CARRIAGE_GAP = 0.0f
        const val TRAIN_SEAM_EPSILON = 0.012f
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
         * Uses [TRAIN_SEAM_EPSILON] so connected coaches form one continuous, seamless
         * running surface with zero possibility of falling through coach joints.
         */
        fun computeTrainSupport(
            carriages: List<TrainCarriage>,
            lane: Int,
            z: Float
        ): Pair<Float, TrainCarriage?> {
            for (c in carriages) {
                if (c.laneIndex != lane) continue
                if (z <= c.zFront + TRAIN_SEAM_EPSILON && z >= c.zBack - TRAIN_SEAM_EPSILON) {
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
    val customRepo = CustomizationRepository(context)
    val graphicsRepo = GraphicsSettingsRepository(context)
    var graphicsMode by mutableStateOf(graphicsRepo.getMode())
    var superQualityTier by mutableStateOf(graphicsRepo.getSuperTier())
        private set
    var effectiveSuperTier by mutableStateOf(graphicsRepo.resolveEffectiveSuperTier(superQualityTier))
        private set
    var showFpsIndicator by mutableStateOf(graphicsRepo.isShowFpsEnabled())
    var currentFps by mutableIntStateOf(60)
    var showLowFpsGraphicsWarning by mutableStateOf(false)
    @Volatile var missionWheelSpinDeg: Float = 0f

    fun setGraphicsQuality(mode: GraphicsQualityMode) {
        graphicsRepo.setMode(mode)
        graphicsMode = mode
        effectiveSuperTier = graphicsRepo.resolveEffectiveSuperTier(superQualityTier)
        showLowFpsGraphicsWarning = false
    }

    fun applySuperQualityTier(tier: SuperQualityTier) {
        graphicsRepo.setSuperTier(tier)
        superQualityTier = tier
        effectiveSuperTier = graphicsRepo.resolveEffectiveSuperTier(tier)
    }

    fun stepDownEffectiveSuperTier() {
        val next = effectiveSuperTier.stepDown()
        if (next != effectiveSuperTier) {
            effectiveSuperTier = next
        }
    }
    val audioManager = AudioManager(context)
    var playerOutfit by mutableStateOf(customRepo.getOutfit())

    // Authentic Bengali Location Progression (Katakhali Bazar -> Biswas Bari -> Chobdar/Abdul Villa -> Padma -> ...)
    val locationTracker = LocationProgressionTracker(city)
    var activeLocationDef by mutableStateOf<BanglaLocationDef?>(null)
    var activeLocationBn by mutableStateOf("")
    var nextLocationBn by mutableStateOf(locationTracker.nextLocation.banglaName)
    var locationBannerTitleBn by mutableStateOf("")
    var locationBannerSubtitleBn by mutableStateOf("")
    private var locationBannerTimer = 0f

    // Rajbari Railway Station Rescue Mission System (seamless, zero loading screens!)
    var stationMissionActive by mutableStateOf(false)
    var stationMissionTitleBn by mutableStateOf("")
    var stationMissionProgress by mutableIntStateOf(0)
    var stationMissionTarget by mutableIntStateOf(4)
    private var stationMissionRewardCoins = 160
    private var nextRescueId = 1L
    val rescueMarkerList = ArrayList<RescueMarker>(8)

    // Padma & Jula River Swimming state
    var isSwimming by mutableStateOf(false)
    private var swimSplashTimer = 0f

    // Alive Village NPC random Bengali dialogue (rare, non-repetitive, paired with VISIBLE running NPC!)
    var npcDialogueText by mutableStateOf("")
    private var npcDialogueTimer = 0f
    private var npcDialogueCooldown = 14f
    @Volatile var companionNpcActive: Boolean = false
    @Volatile var companionNpcLanePos: Float = 0f
    @Volatile var companionNpcZ: Float = 1.25f
    private var companionNpcTimer = 0f
    private val npcDialoguePool = listOf(
        "কিরে, কই যাস?",
        "এই! এত জোরে দৌড়াস কেন?",
        "দাঁড়া, আমিও আসতেছি!",
        "সাবধানে যাস!"
    )
    private val npcBag = ArrayDeque<String>()

    // Interactive Player-Controlled Vehicle Missions (Rajbari Train / Dhaka Bus / Rangamati Boat)
    var interactiveMission by mutableStateOf(InteractiveMissionMode.NONE)
    var missionDrivingProgress by mutableFloatStateOf(0f)
    var missionSpeedKmh by mutableFloatStateOf(0f)
    var missionGear by mutableIntStateOf(2)
    var missionDistanceToStopMeters by mutableFloatStateOf(0f)
    var missionStopZoneState by mutableStateOf(StopZoneState.NONE)
    var pendingVehicleMission by mutableStateOf(InteractiveMissionMode.NONE)
    var pendingMissionLabelBn by mutableStateOf("")
    private var pendingMissionTimer = 0f
    private var offeredStationIds = mutableSetOf<String>()
    private var midRouteOfferCooldownMeters = 320f
    var missionRescuedCount by mutableIntStateOf(0)
    var missionStrandedTarget by mutableIntStateOf(3)
    var missionAwaitingBrakeStop by mutableStateOf(false)
    var brakeWarningActive by mutableStateOf(false)
    var brakeWarningTextBn by mutableStateOf("")
    var missionOvershotStop by mutableStateOf(false)
    var vehicleTransitionPhase by mutableStateOf(VehicleTransitionPhase.NONE)
    @Volatile var vehicleTransitionProgress: Float = 0f
    @Volatile var carDoorOpenFraction: Float = 0f
    private val carsKnockedAwayIds = mutableSetOf<Long>()
    var threeCarCrashVoiceTriggered by mutableStateOf(false)
    val knockedAwayCarCount: Int get() = carsKnockedAwayIds.size
    @Volatile var missionAccelHeld: Boolean = false
    @Volatile var missionBrakeHeld: Boolean = false
    @Volatile var missionSafeDockActive: Boolean = false
    @Volatile var missionDestinationZ: Float = -0.35f
    private var missionHazardSpawnAccum = 0f
    private val triggeredStoryMissionIds = mutableSetOf<String>()
    private var boatVelocityX = 0f

    // Pooled Bus-Smash flying small vehicles (zero GC allocations during gameplay!)
    val smashedVehiclePool = ArrayList<SmashedVehicle>(BusSmashPhysics.POOL_SIZE).apply {
        repeat(BusSmashPhysics.POOL_SIZE) { add(SmashedVehicle()) }
    }
    // Path-following buffer keeping all 4 passenger carriages locked behind the locomotive along curves
    val trainFollowBuffer = TrainFollowBuffer()
    val trainCarriagePoses = ArrayList<TrainCarriagePose>(VehicleScaleConfig.TRAIN_CARRIAGE_COUNT).apply {
        repeat(VehicleScaleConfig.TRAIN_CARRIAGE_COUNT) { idx ->
            val zOff = (VehicleScaleConfig.TRAIN_LOCO_LENGTH * 0.5f + VehicleScaleConfig.TRAIN_COUPLER_GAP +
                VehicleScaleConfig.TRAIN_COACH_LENGTH * 0.5f) + idx * VehicleScaleConfig.TRAIN_UNIT_PITCH
            add(TrainCarriagePose(0f, zOff, 0f, 0f))
        }
    }

    // Strict 3-lane integer (0 = LEFT, 1 = CENTER, 2 = RIGHT) — volatile for smooth GL thread read
    @Volatile var playerLane: Int = LANE_CENTER
    @Volatile var visualLanePos: Float = LANE_CENTER.toFloat()
    @Volatile var laneTilt: Float = 0f

    // Jump, Fall, Land & Slide physics + jump buffer / coyote time for zero dropped swipes
    @Volatile var playerY: Float = 0f
    @Volatile var playerVelocityY: Float = 0f
    @Volatile var currentSupportY: Float = 0f
    @Volatile var runnerState: RunnerState = RunnerState.RUNNING
    var duckTimer: Float = 0f
    var landingStateTimer: Float = 0f
    var invulnerableTimer: Float = 0f
    private var jumpBufferTimer: Float = 0f
    private var coyoteTimer: Float = 0f
    var tutorialActive by mutableStateOf(true)
    // Observable UI snapshot mirror (updated at ~12 Hz instead of 60 Hz to kill recomposition lag!)
    var hudRunnerState by mutableStateOf(RunnerState.RUNNING)
    var hudDistanceMeters by mutableIntStateOf(0)
    var hudScore by mutableIntStateOf(0)
    var hudCoins by mutableIntStateOf(0)
    var hudPowerUpTime by mutableFloatStateOf(0f)
    var hudBonusTime by mutableFloatStateOf(0f)
    var hudLandingProtTime by mutableFloatStateOf(0f)
    private var hudSyncAccum = 0f
    // Thread-safe lock protecting zero-GC pooled entity lists read by GL thread
    val entityLock = Any()

    // Train & Railway live state (zero-GC backing list shared cleanly with GL thread)
    val trainList = ArrayList<TrainCarriage>(16)
    var trains: List<TrainCarriage>
        get() = trainList
        set(value) {
            synchronized(entityLock) {
                trainList.clear()
                trainList.addAll(value)
            }
        }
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

    // Core Metrics & Mission Tracking (non-Compose hot-loop fields + throttled Compose HUD mirrors)
    @Volatile var distanceMeters: Float = 0f
    @Volatile var score: Int = 0
    var bonusScoreAccum: Int = 0
    @Volatile var coinsCollected: Int = 0
    var goldenCoinsCollected: Int = 0
    var roofRunMeters: Float = 0f
    var obstaclesJumped: Int = 0
    var laneChangeCount: Int = 0
    var rewardPathMeters: Float = 0f
    private var rewardPathActiveTimer = 0f
    var carriageGapsJumped: Int = 0
    var trainsAvoided: Int = 0
    var movingTrainCoins: Int = 0
    var hadCollisionThisRun: Boolean = false
    var noHitDistanceMeters: Float = 0f
    var missionsCompletedThisRun: Int = 0
    var xpEarnedThisRun: Int = 0
    var specialChallengeCompleted by mutableStateOf(false)
    var newAchievements by mutableStateOf(listOf<RunAchievementDef>())

    var activeMissions by mutableStateOf(listOf<ActiveRunMission>())
    var eventBannerText by mutableStateOf("")
    private var eventBannerTimer = 0f

    var bestScore by mutableIntStateOf(prefs.getInt("city_run_best_score", 0))
    var missionTargetMeters by mutableIntStateOf(500)
    val missionProgress: Float get() = (hudDistanceMeters.toFloat() / missionTargetMeters.coerceAtLeast(1)).coerceIn(0f, 1f)

    @Volatile var runSpeedZ: Float = 0.38f
    // Pooled zero-GC entity backing lists (never triggers 60 Hz Compose recomposition!)
    val obstacleList = ArrayList<RunObstacle>(24)
    val coinList = ArrayList<RunCoin>(64)
    val powerUpList = ArrayList<RunPowerUp>(8)
    val particleList = ArrayList<RunnerParticle>(40)
    var obstacles: List<RunObstacle>
        get() = obstacleList
        set(value) { synchronized(entityLock) { obstacleList.clear(); obstacleList.addAll(value) } }
    var coins: List<RunCoin>
        get() = coinList
        set(value) { synchronized(entityLock) { coinList.clear(); coinList.addAll(value) } }
    var powerUps: List<RunPowerUp>
        get() = powerUpList
        set(value) { synchronized(entityLock) { powerUpList.clear(); powerUpList.addAll(value) } }
    var particles: List<RunnerParticle>
        get() = particleList
        set(value) { synchronized(entityLock) { particleList.clear(); particleList.addAll(value) } }
    @Volatile var animTime: Float = 0f
    @Volatile var frameTick: Long = 0L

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
    private var runRng: Random = if (worldSeed != 0L) Random(worldSeed) else Random.Default

    // Solo AI Rivals, Dynamic Weather/Time-of-Day, Police Chase, Near-Miss & Stunt Systems
    val soloAiManager = SoloAiRunnerManager()
    val weatherController = WeatherCycleController(phaseSeconds = 52f, seed = worldSeed)
    val policeChase = PoliceChaseController()
    var soloRank by mutableIntStateOf(1)
    var weatherKind by mutableStateOf(WeatherKind.CLEAR)
    var timeOfDay by mutableStateOf(TimeOfDay.DAY)
    var policeChaseActive by mutableStateOf(false)
    var policeEscapeCount by mutableIntStateOf(0)
    var nearMissCount by mutableIntStateOf(0)
    var stuntJumpCount by mutableIntStateOf(0)
    val flowController = RunFlowController()
    val rainLightning = RainLightningController()
    var hudFlowMultiplier by mutableIntStateOf(1)
    var hudFlowMomentum by mutableFloatStateOf(0f)
    var hudFlowLabel by mutableStateOf("")
    var isNewBestRecord by mutableStateOf(false)
    @Volatile var cameraShakeAmount: Float = 0f
    @Volatile var thunderFlashAmount: Float = 0f
    private var prevBestScoreBeforeRun = 0
    private val nearMissAwardedIds = HashSet<Long>()
    private var recentCollisionTimer = 0f
    private var policeSirenWarned = false

    fun applyMultiplayerWeather(timeName: String, weatherName: String) {
        weatherController.applyRemoteOverride(timeName, weatherName)
        timeOfDay = weatherController.timeOfDay
        weatherKind = weatherController.weatherKind
    }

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
        if (!AudioManager.isAllowedVoiceDialogue(text)) return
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
        jumpBufferTimer = 0f
        coyoteTimer = 0f
        tutorialActive = true
        hudRunnerState = RunnerState.RUNNING
        hudDistanceMeters = 0
        hudScore = 0
        hudCoins = 0
        hudPowerUpTime = 0f
        hudBonusTime = 0f
        hudLandingProtTime = 0f
        hudSyncAccum = 0f

        playerOutfit = customRepo.getOutfit()
        locationTracker.reset()
        activeLocationDef = null
        activeLocationBn = ""
        nextLocationBn = locationTracker.nextLocation.banglaName
        locationBannerTitleBn = ""
        locationBannerSubtitleBn = ""
        locationBannerTimer = 0f

        stationMissionActive = false
        stationMissionTitleBn = ""
        stationMissionProgress = 0
        stationMissionTarget = 4
        stationMissionRewardCoins = 160
        synchronized(entityLock) { rescueMarkerList.clear() }

        isSwimming = false
        swimSplashTimer = 0f
        npcDialogueText = ""
        npcDialogueTimer = 0f
        npcDialogueCooldown = 12f
        npcBag.clear()
        companionNpcActive = false
        companionNpcZ = 1.25f
        companionNpcTimer = 0f
        interactiveMission = InteractiveMissionMode.NONE
        missionDrivingProgress = 0f
        missionSpeedKmh = 0f
        missionGear = 2
        missionDistanceToStopMeters = 0f
        missionStopZoneState = StopZoneState.NONE
        pendingVehicleMission = InteractiveMissionMode.NONE
        pendingMissionLabelBn = ""
        pendingMissionTimer = 0f
        offeredStationIds.clear()
        midRouteOfferCooldownMeters = 320f
        missionRescuedCount = 0
        missionAwaitingBrakeStop = false
        vehicleTransitionPhase = VehicleTransitionPhase.NONE
        vehicleTransitionProgress = 0f
        carDoorOpenFraction = 0f
        carsKnockedAwayIds.clear()
        threeCarCrashVoiceTriggered = false
        missionAccelHeld = false
        missionBrakeHeld = false
        boatVelocityX = 0f
        triggeredStoryMissionIds.clear()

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
        runRng = if (worldSeed != 0L) Random(worldSeed) else Random.Default
        if (enableSoloAiRivals) {
            soloAiManager.reset(character.id, 0f)
        } else {
            soloAiManager.runners.clear()
        }
        weatherController.reset(worldSeed)
        weatherKind = weatherController.weatherKind
        timeOfDay = weatherController.timeOfDay
        policeChase.reset()
        policeChaseActive = false
        policeEscapeCount = 0
        policeSirenWarned = false
        nearMissCount = 0
        stuntJumpCount = 0
        flowController.reset()
        rainLightning.reset()
        hudFlowMultiplier = 1
        hudFlowMomentum = 0f
        hudFlowLabel = ""
        isNewBestRecord = false
        cameraShakeAmount = 0f
        thunderFlashAmount = 0f
        prevBestScoreBeforeRun = bestScore
        nearMissAwardedIds.clear()
        recentCollisionTimer = 0f
        soloRank = if (enableSoloAiRivals) soloAiManager.computePlayerRank(0f) else 1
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
        if (tutorialActive && animTime >= 5.0f) tutorialActive = false
        if (jumpBufferTimer > 0f) jumpBufferTimer = (jumpBufferTimer - dt).coerceAtLeast(0f)
        if (coyoteTimer > 0f) coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)

        if (banglaTextTimer > 0f) {
            banglaTextTimer -= dt
            if (banglaTextTimer <= 0f) banglaAnnouncementText = ""
        }
        if (eventBannerTimer > 0f) {
            eventBannerTimer -= dt
            if (eventBannerTimer <= 0f) eventBannerText = ""
        }
        if (locationBannerTimer > 0f) {
            locationBannerTimer -= dt
            if (locationBannerTimer <= 0f) {
                locationBannerTitleBn = ""
                locationBannerSubtitleBn = ""
            }
        }
        if (npcDialogueTimer > 0f) {
            npcDialogueTimer -= dt
            if (npcDialogueTimer <= 0f) npcDialogueText = ""
        }
        if (pendingMissionTimer > 0f && interactiveMission == InteractiveMissionMode.NONE) {
            pendingMissionTimer -= dt
            if (pendingMissionTimer <= 0f) {
                pendingVehicleMission = InteractiveMissionMode.NONE
                pendingMissionLabelBn = ""
            }
        }
        if (npcDialogueCooldown > 0f) npcDialogueCooldown = (npcDialogueCooldown - dt).coerceAtLeast(0f)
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
        if (recentCollisionTimer > 0f) recentCollisionTimer = (recentCollisionTimer - dt).coerceAtLeast(0f)

        // Advance Time-of-Day & Weather Cycle (Day/Sunset/Night + Clear/Fog/Rain)
        weatherController.update(dt)
        weatherKind = weatherController.weatherKind
        timeOfDay = weatherController.timeOfDay
        if (rainLightning.update(dt, weatherKind == WeatherKind.RAIN, Random.nextFloat())) {
            playSfx("thunder")
        }
        thunderFlashAmount = rainLightning.flashIntensity
        if (cameraShakeAmount > 0f) {
            cameraShakeAmount = (cameraShakeAmount - dt * 2.8f).coerceAtLeast(0f)
        }
        flowController.update(dt)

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
        updateLocationsMissionsAndSwimming(dt)

        // Update interactive player-controlled vehicle mission physics (Train / Bus / Boat)
        if (interactiveMission != InteractiveMissionMode.NONE) {
            updateInteractiveMission(dt)
            return
        }

        // Sparse interval reminder (natural only, NO coin/power-up spam!)
        if (runnerState == RunnerState.RUNNING || runnerState == RunnerState.JUMPING ||
            runnerState == RunnerState.FALLING || runnerState == RunnerState.LANDING ||
            runnerState == RunnerState.DUCKING
        ) {
            if (animTime >= next10SecInterval) {
                next10SecInterval += 20f
                announceBangla("আরও জোরে!", duration = 1.6f)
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
                coyoteTimer = 0.09f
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
                    coyoteTimer = 0.09f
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
                coyoteTimer = 0.09f
                // Safeguard: never stay trapped in JUMPING or FALLING while grounded!
                if (isSwimming && playerY <= 0.04f && duckTimer <= 0f) {
                    runnerState = RunnerState.SWIMMING
                } else if (isAirborneState(runnerState)) {
                    runnerState = resolveGroundedRecoveryState(runnerState, duckTimer, landingStateTimer)
                    if (isSwimming && runnerState == RunnerState.RUNNING) runnerState = RunnerState.SWIMMING
                }
            }

            // Consume buffered UP swipe immediately on touchdown so rapid jumps NEVER feel delayed/dropped!
            if (jumpBufferTimer > 0f && playerY <= supportY + JUMP_GROUND_TOLERANCE && playerVelocityY <= 0.1f &&
                runnerState != RunnerState.TRIPPED && runnerState != RunnerState.CAUGHT_BY_DOG && runnerState != RunnerState.GAME_OVER
            ) {
                jumpBufferTimer = 0f
                executeJumpNow(supportY)
            }

            if (landingStateTimer > 0f) {
                landingStateTimer = (landingStateTimer - dt).coerceAtLeast(0f)
                if (landingStateTimer <= 0f && runnerState == RunnerState.LANDING) {
                    runnerState = when {
                        duckTimer > 0f -> RunnerState.DUCKING
                        isSwimming -> RunnerState.SWIMMING
                        else -> RunnerState.RUNNING
                    }
                }
            }

            if (duckTimer > 0f) {
                duckTimer = (duckTimer - dt).coerceAtLeast(0f)
                if (duckTimer <= 0f && runnerState == RunnerState.DUCKING) {
                    runnerState = if (isSwimming) RunnerState.SWIMMING else RunnerState.RUNNING
                }
            }
        } else {
            // Jetpack flight clears stale jump/land timers cleanly
            landingStateTimer = 0f
            duckTimer = 0f
            runnerState = RunnerState.RUNNING
        }

        // Update Score (with 2X Score Multiplier & Adrenaline Flow Multiplier!)
        val scoreMult = (if (activeBonusPowerUp == PowerUpType.SCORE_MULTIPLIER) 2 else 1) * flowController.multiplier
        score = ((distanceMeters * 2f).toInt() + (coinsCollected * 10) + bonusScoreAccum) * scoreMult

        // 7. Fair Obstacle / Train Spawning (respects finite train exit buffer!)
        spawnDistanceAccum += dz
        val minSpawnGapZ = (0.56f - (runSpeedZ - 0.38f) * 0.28f).coerceIn(0.42f, 0.56f)
        if (envManager.canSpawnTrains(distanceMeters)) {
            if (trainSpawnCooldown <= 0f && trains.size < 12) {
                spawnRailwayTrainPattern()
                trainSpawnCooldown = when {
                    specialChallenge == SpecialChallengeType.RAILWAY_RUSH ||
                        specialChallenge == SpecialChallengeType.ROOF_RUNNER -> 2.8f
                    city == CityType.RAJBARI -> 3.6f
                    else -> 3.8f
                }
            }
        } else if (!railwaySectionActive && spawnDistanceAccum >= minSpawnGapZ) {
            spawnDistanceAccum = 0f
            spawnFairPattern()
        }

        // 8. Swept Obstacle Collision Detection (in-place zero-GC compaction)
        var collidedThisFrame = false
        synchronized(entityLock) {
            var writeObs = 0
            for (i in 0 until obstacleList.size) {
                val obs = obstacleList[i]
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
                                ObstacleType.BUS, ObstacleType.CAR, ObstacleType.TRUCK, ObstacleType.TRACTOR, ObstacleType.RIVER_BOAT -> true
                                ObstacleType.CNG, ObstacleType.RICKSHAW, ObstacleType.BICYCLE,
                                ObstacleType.MOTORCYCLE, ObstacleType.BARRIER, ObstacleType.RAILWAY_BARRIER,
                                ObstacleType.TRACK_CRATE, ObstacleType.FLOATING_LOG -> playerY < obs.type.jumpClearance
                                ObstacleType.OVERHEAD_SIGN, ObstacleType.STATION_OVERHEAD -> runnerState != RunnerState.DUCKING
                            }
                        }

                        if (hit) {
                            collidedThisFrame = true
                            passed = true
                            if (obs.type == ObstacleType.CAR) {
                                // Count every qualifying CAR collision in Run Mode toward the 3-car Bengali reaction!
                                registerKnockedAwayCar(obs.id, obs.type, (runSpeedZ * 120f).coerceAtLeast(35f))
                            }
                            onPlayerHitObstacle()
                        } else if (obs.type == ObstacleType.CAR && activeBonusPowerUp == PowerUpType.SPEED_BOOST) {
                            // Speed boost smashes right through cars!
                            passed = true
                            registerKnockedAwayCar(obs.id, obs.type, 72f)
                        }
                    } else if (nextZ > maxZ) {
                        passed = true
                        if (obs.laneIndex == playerLane && obs.type.requiresJump && playerY >= obs.type.jumpClearance) {
                            obstaclesJumped++
                            chargeFlow(10f)
                        }
                    } else if (abs(obs.laneIndex - playerLane) == 1 && nextZ in (PLAYER_Z - 0.015f)..(PLAYER_Z + 0.025f) &&
                        !onTrainRoof && obs.id !in nearMissAwardedIds && invulnerableTimer <= 0f
                    ) {
                        // Thrilling Near-Miss Bonus when skimming right past traffic/barriers!
                        nearMissAwardedIds.add(obs.id)
                        nearMissCount++
                        bonusScoreAccum += 25 * flowController.multiplier
                        chargeFlow(16f)
                        playSfx("near_miss")
                        spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFF00E5FF), 4)
                        showEventBanner("NEAR MISS +${25 * flowController.multiplier}", 0.95f)
                    }
                }
                if (nextZ <= 1.20f) {
                    obstacleList[writeObs++] = obs.copy(z = nextZ, passed = passed)
                }
            }
            while (obstacleList.size > writeObs) obstacleList.removeAt(obstacleList.lastIndex)
        }

        // 9. Swept Coin Collection (in-place zero-GC compaction)
        val magnetActive = activeBonusPowerUp == PowerUpType.COIN_MAGNET
        val railBonusMult = if (activeBonusPowerUp == PowerUpType.RAILWAY_BONUS) 3 else 1
        synchronized(entityLock) {
            var writeCoin = 0
            for (i in 0 until coinList.size) {
                val coin = coinList[i]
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
                    chargeFlow(if (coin.isGolden) 8f else 2.2f)
                    playSfx("coin")
                    spawnDustParticles(
                        if (magnetActive) visualLanePos else coin.laneIndex.toFloat(),
                        nextZ,
                        if (coin.isGolden) Color(0xFFFFF176) else Color(0xFFFFD700),
                        if (coin.isGolden) 10 else 6
                    )
                    if (coinSpeechCooldown <= 0f && coinsCollected in 20..120 && coinsCollected % 25 == 0) {
                        coinSpeechCooldown = 14.0f
                        // Prohibited coin voice prompt removed intentionally
                    }
                }
                if (!collected && nextZ <= 1.18f) {
                    coinList[writeCoin++] = coin.copy(z = nextZ, collected = false)
                }
            }
            while (coinList.size > writeCoin) coinList.removeAt(coinList.lastIndex)
        }

        // 10. Swept Power-Up Pickup Collection (in-place zero-GC compaction)
        synchronized(entityLock) {
            var writePup = 0
            for (i in 0 until powerUpList.size) {
                val pup = powerUpList[i]
                val prevZ = pup.z
                val nextZ = prevZ + dz
                var collected = pup.collected
                val overlapsPupZ = (nextZ >= PLAYER_Z - POWERUP_HALF_DEPTH) && (prevZ <= PLAYER_Z + POWERUP_HALF_DEPTH)
                val verticalOk = abs(playerY - pup.heightOffset) < 0.72f || activePowerUp == PowerUpType.JETPACK
                if (!collected && pup.laneIndex == playerLane && overlapsPupZ && verticalOk) {
                    collected = true
                    activatePowerUp(pup.type)
                }
                if (!collected && nextZ <= 1.18f) {
                    powerUpList[writePup++] = pup.copy(z = nextZ, collected = false)
                }
            }
            while (powerUpList.size > writePup) powerUpList.removeAt(powerUpList.lastIndex)
        }

        // 10.5 Rajbari Station Rescue Marker Collection (seamless rescue gameplay!)
        if (stationMissionActive || rescueMarkerList.isNotEmpty()) {
            var completedRescue = false
            synchronized(entityLock) {
                var writeRm = 0
                for (i in 0 until rescueMarkerList.size) {
                    val rm = rescueMarkerList[i]
                    val prevZ = rm.z
                    val nextZ = prevZ + dz
                    var col = rm.collected
                    val overlaps = (nextZ >= PLAYER_Z - POWERUP_HALF_DEPTH) && (prevZ <= PLAYER_Z + POWERUP_HALF_DEPTH)
                    if (!col && rm.laneIndex == playerLane && overlaps) {
                        col = true
                        stationMissionProgress++
                        bonusScoreAccum += 120
                        playSfx("powerup_pickup")
                        spawnDustParticles(visualLanePos, nextZ, Color(0xFF69F0AE), 12)
                        showEventBanner("যাত্রী উদ্ধার: $stationMissionProgress / $stationMissionTarget", 1.6f)
                        if (stationMissionActive && stationMissionProgress >= stationMissionTarget) {
                            completedRescue = true
                        }
                    }
                    if (!col && nextZ <= 1.18f) {
                        rescueMarkerList[writeRm++] = rm.copy(z = nextZ, collected = false)
                    }
                }
                while (rescueMarkerList.size > writeRm) rescueMarkerList.removeAt(rescueMarkerList.lastIndex)
            }
            if (completedRescue) {
                completeStationRescueMission()
            }
        }

        // 11. Solo AI Competing Runners & Dynamic Police Chase (only in offline Solo Run)
        if (enableSoloAiRivals && interactiveMission == InteractiveMissionMode.NONE && runnerState != RunnerState.GAME_OVER) {
            val diffScale = (1.0f + distanceMeters / 2600f).coerceIn(1.0f, 1.32f)
            synchronized(entityLock) {
                soloAiManager.update(dt, distanceMeters, metersPerSecond, obstacleList, playerLane, diffScale)
            }
            soloRank = soloAiManager.computePlayerRank(distanceMeters)
            val (chaseStarted, chaseEscaped) = policeChase.update(
                dt = dt,
                distanceMeters = distanceMeters,
                nearMissCount = nearMissCount,
                speedRatio = (runSpeedZ - 0.38f) / 0.36f,
                hadCollisionRecently = recentCollisionTimer > 0f
            )
            policeChaseActive = policeChase.active
            if (chaseStarted) {
                policeSirenWarned = true
                showEventBanner("POLICE CHASE! DODGE & ESCAPE!", 2.2f)
                announceBangla("সাবধানে!", duration = 1.4f)
                playSfx("warning")
            }
            if (chaseEscaped) {
                policeEscapeCount = policeChase.escapesCompleted
                bonusScoreAccum += 150
                coinsCollected += 25
                chargeFlow(24f)
                showEventBanner("ESCAPED POLICE! +150 PTS +25 COINS", 2.4f)
                playSfx("mission_complete")
            }
        }

        // 12. Live Active Mission & Special Challenge evaluation + throttled 12 Hz HUD snapshot sync
        hudSyncAccum += dt
        if (hudSyncAccum >= 0.08f || hudRunnerState != runnerState) {
            hudSyncAccum = 0f
            hudRunnerState = runnerState
            hudDistanceMeters = distanceMeters.toInt()
            hudScore = score
            hudCoins = coinsCollected
            hudPowerUpTime = powerUpTimeRemaining
            hudBonusTime = bonusPowerUpTimeRemaining
            hudLandingProtTime = landingProtectionTimer
            hudFlowMultiplier = flowController.multiplier
            hudFlowMomentum = flowController.momentumFraction
            hudFlowLabel = flowController.tierLabel
            evaluateLiveMissions()
        }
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
        if (city == CityType.BANGLADESHI_VILLAGE && kind == RunEnvironmentKind.VILLAGE_ROAD && !isSwimming) {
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

    private fun updateLocationsMissionsAndSwimming(dt: Float) {
        val entered = locationTracker.update(distanceMeters)
        val curLoc = locationTracker.activeLocation
        activeLocationDef = curLoc
        activeLocationBn = curLoc?.banglaName ?: ""
        nextLocationBn = locationTracker.nextLocation.banglaName

        if (entered != null) {
            locationBannerTitleBn = entered.fullBannerBn
            locationBannerSubtitleBn = "পরবর্তী গন্তব্য: ${locationTracker.nextLocation.banglaName}"
            locationBannerTimer = 4.2f
            if (entered.style == LocationStyle.MARKET_BAZAR || entered.style == LocationStyle.RAILWAY_STATION) {
                announceBangla(entered.fullBannerBn, duration = 2.2f)
            }

        // Natural Station-Based Train/Bus/Car/Boat Mission Offer (NO sudden track teleport!)
            if (interactiveMission == InteractiveMissionMode.NONE &&
                pendingVehicleMission == InteractiveMissionMode.NONE &&
                entered.id !in triggeredStoryMissionIds &&
                entered.id !in offeredStationIds
            ) {
                val modeToOffer = resolveNaturalMissionOffer(entered)
                if (modeToOffer != InteractiveMissionMode.NONE) {
                    offeredStationIds.add(entered.id)
                    pendingVehicleMission = modeToOffer
                    pendingMissionLabelBn = "${entered.banglaName} • ${modeToOffer.titleBn}"
                    pendingMissionTimer = 14.0f
                    showEventBanner("${entered.banglaName}: ${modeToOffer.titleBn} প্রস্তুত!", 3.2f)
                    audioManager.playSoundEffect(if (modeToOffer == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) "train_horn" else "gap_bonus")
                }
            }

            // Trigger Rajbari Station Rescue Mission seamlessly right along the corridor!
            if (entered.hasStationMission && city == CityType.RAJBARI && !stationMissionActive) {
                stationMissionActive = true
                stationMissionTitleBn = entered.missionTitleBn
                stationMissionProgress = 0
                stationMissionTarget = 4
                stationMissionRewardCoins = entered.missionRewardCoins
                announceBangla("মিশন শুরু: ${entered.missionTitleBn}", duration = 2.6f, force = true)
                showEventBanner("মিশন শুরু: ${entered.missionTitleBn}", 2.6f)
                synchronized(entityLock) {
                    rescueMarkerList.clear()
                    for (k in 0 until stationMissionTarget) {
                        val lane = (k + playerLane) % 3
                        rescueMarkerList.add(RescueMarker(nextRescueId++, lane, -0.05f - k * 0.22f))
                    }
                }
            }
        }

        // Padma River (পদ্মা নদী) & Jula River (জুলা নদী) Swimming State Transitions
        val shouldSwim = curLoc?.isSwimmingZone == true &&
            activePowerUp != PowerUpType.JETPACK &&
            runnerState != RunnerState.TRIPPED &&
            runnerState != RunnerState.CAUGHT_BY_DOG &&
            runnerState != RunnerState.GAME_OVER
        if (shouldSwim && !isSwimming) {
            isSwimming = true
            onTrainRoof = false
            synchronized(entityLock) {
                obstacleList.clear()
                trainList.clear()
            }
            if (playerY <= currentSupportY + 0.05f) {
                runnerState = RunnerState.SWIMMING
            }
            announceBangla("${curLoc?.banglaName ?: "নদী"} — সাঁতরে পার হোন!", duration = 2.4f, force = true)
            showEventBanner("সাঁতার শুরু: ${curLoc?.banglaName ?: "নদী"}!", 2.2f)
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFF4FC3F7), 14)
        } else if (!shouldSwim && isSwimming) {
            isSwimming = false
            if (runnerState == RunnerState.SWIMMING) {
                runnerState = RunnerState.RUNNING
            }
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFE082), 10)
            showEventBanner("নদী পার! দৌড় চালু!", 1.8f)
        }

        if (isSwimming) {
            swimSplashTimer -= dt
            if (swimSplashTimer <= 0f) {
                swimSplashTimer = 0.22f
                spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFB3E5FC), 2)
            }
        }

        // Animate synchronized companion NPC running alongside hero before falling behind!
        if (companionNpcActive) {
            companionNpcTimer -= dt
            if (companionNpcTimer > 0f) {
                // Keep visible alongside hero
                companionNpcZ += ((PLAYER_Z + 0.01f) - companionNpcZ) * (1f - exp(-5f * dt))
            } else {
                // Gradually fall behind off-screen
                companionNpcZ += 0.16f * dt
                if (companionNpcZ > 1.24f) {
                    companionNpcActive = false
                }
            }
        }

        // Alive Village NPC random Bengali dialogue — ONLY fires alongside a VISIBLE running NPC!
        if ((city == CityType.BANGLADESHI_VILLAGE || city == CityType.RAJBARI || city == CityType.RANGAMATI) &&
            !isSwimming &&
            !onTrainRoof &&
            !companionNpcActive &&
            npcDialogueCooldown <= 0f &&
            npcDialogueText.isEmpty() &&
            distanceMeters > 45f &&
            runnerState == RunnerState.RUNNING
        ) {
            if (npcBag.isEmpty()) npcBag.addAll(npcDialoguePool.shuffled())
            val line = npcBag.removeFirst()
            val sideLane = if (playerLane == LANE_LEFT) LANE_CENTER.toFloat() else if (playerLane == LANE_RIGHT) LANE_CENTER.toFloat() else (if (Random.nextBoolean()) 0f else 2f)
            companionNpcActive = true
            companionNpcLanePos = sideLane
            companionNpcZ = PLAYER_Z + 0.12f
            companionNpcTimer = 4.2f
            npcDialogueText = line
            npcDialogueTimer = 2.8f
            npcDialogueCooldown = 19f + Random.nextFloat() * 7f
            audioManager.speakBangla(line)
        }
    }

    /**
     * Progression-weighted natural station/location mission selector.
     * Ensures train missions appear naturally at SOME railway stations (not every station!),
     * plus occasional mid-route track/city missions as distance progresses.
     */
    fun resolveNaturalMissionOffer(entered: BanglaLocationDef): InteractiveMissionMode {
        return when {
            city == CityType.RAJBARI && entered.style == LocationStyle.RAILWAY_STATION -> {
                val eligible = entered.hasStationMission || entered.id == "rb_rajbari" || entered.id == "rb_pachuria"
                if (eligible && (distanceMeters >= 55f)) InteractiveMissionMode.RAJBARI_TRAIN_RESCUE else InteractiveMissionMode.NONE
            }
            city == CityType.DHAKA && entered.id == "dh_motijheel" -> InteractiveMissionMode.DHAKA_CAR_ESCAPE
            city == CityType.DHAKA && entered.id == "dh_gulistan" -> InteractiveMissionMode.DHAKA_BUS_RESCUE
            city == CityType.DHAKA && entered.id == "dh_mirpur" -> InteractiveMissionMode.DHAKA_CAR_ESCAPE
            city == CityType.RANGAMATI && entered.id == "rm_kaptai" -> InteractiveMissionMode.RANGAMATI_BOAT_RESCUE
            city == CityType.GAZIPUR && entered.id == "gz_tongi" -> InteractiveMissionMode.DHAKA_CAR_ESCAPE
            city == CityType.GAZIPUR && entered.id == "gz_joydebpur" -> InteractiveMissionMode.RAJBARI_TRAIN_RESCUE
            else -> InteractiveMissionMode.NONE
        }
    }

    fun acceptPendingVehicleMission() {
        val m = pendingVehicleMission
        if (m == InteractiveMissionMode.NONE) return
        activeLocationDef?.id?.let { triggeredStoryMissionIds.add(it) }
        pendingVehicleMission = InteractiveMissionMode.NONE
        pendingMissionLabelBn = ""
        pendingMissionTimer = 0f
        startInteractiveMission(m)
    }

    fun dismissPendingVehicleMission() {
        pendingVehicleMission = InteractiveMissionMode.NONE
        pendingMissionLabelBn = ""
        pendingMissionTimer = 0f
    }

    fun cycleMissionGear() {
        missionGear = (missionGear % 4) + 1
        playSfx("ludo_select")
    }

    fun shiftMissionGearUp() {
        if (missionGear < 4) {
            missionGear++
            playSfx("ludo_select")
        }
    }

    fun shiftMissionGearDown() {
        if (missionGear > 1) {
            missionGear--
            playSfx("ludo_select")
        }
    }

    fun gearMaxSpeedMultiplier(gear: Int): Float = when (gear.coerceIn(1, 4)) {
        1 -> 0.42f
        2 -> 0.66f
        3 -> 0.86f
        else -> 1.0f
    }

    fun gearAccelMultiplier(gear: Int): Float = when (gear.coerceIn(1, 4)) {
        1 -> 1.25f
        2 -> 1.05f
        3 -> 0.88f
        else -> 0.72f
    }

    fun startInteractiveMission(mode: InteractiveMissionMode) {
        if (mode == InteractiveMissionMode.NONE) return
        pendingVehicleMission = InteractiveMissionMode.NONE
        pendingMissionLabelBn = ""
        pendingMissionTimer = 0f
        interactiveMission = mode
        missionDrivingProgress = 0f
        missionGear = 2
        missionDistanceToStopMeters = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) mode.goalMeters * 0.65f else mode.goalMeters
        missionStopZoneState = StopZoneState.APPROACHING
        missionSpeedKmh = when (mode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 22f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 18f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 20f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> 14f
            InteractiveMissionMode.NONE -> 0f
        }
        vehicleTransitionPhase = VehicleTransitionPhase.BOARDING
        vehicleTransitionProgress = 0f
        carDoorOpenFraction = 0f
        if (mode == InteractiveMissionMode.DHAKA_CAR_ESCAPE || mode == InteractiveMissionMode.DHAKA_BUS_RESCUE) {
            playSfx("car_door")
        } else if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
            playSfx("boat_splash")
        } else if (mode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) {
            playSfx("train_horn")
        }
        missionRescuedCount = 0
        missionStrandedTarget = 3
        missionAwaitingBrakeStop = false
        brakeWarningActive = false
        brakeWarningTextBn = ""
        missionOvershotStop = false
        missionAccelHeld = false
        missionBrakeHeld = false
        missionSafeDockActive = false
        missionDestinationZ = -0.45f
        missionHazardSpawnAccum = 0f
        boatVelocityX = 0f
        trainFollowBuffer.reset(0f, 0f)
        updateTrainCarriagePoses(0f, 0f, 0f)
        synchronized(entityLock) {
            for (i in 0 until smashedVehiclePool.size) smashedVehiclePool[i] = SmashedVehicle()
        }
        // Clear any leftover run/jump/power-up state so hero NEVER stays stuck in JUMPING/arms-up!
        runnerState = RunnerState.RUNNING
        hudRunnerState = RunnerState.RUNNING
        duckTimer = 0f
        landingStateTimer = 0f
        jumpBufferTimer = 0f
        coyoteTimer = 0f
        activePowerUp = null
        powerUpTimeRemaining = 0f
        activeBonusPowerUp = null
        bonusPowerUpTimeRemaining = 0f
        bonusShieldHitsLeft = 0
        isLandingFromFlight = false
        landingProtectionActive = false
        landingProtectionTimer = 0f
        isSwimming = false
        onTrainRoof = false
        companionNpcActive = false
        playerLane = LANE_CENTER
        visualLanePos = LANE_CENTER.toFloat()
        laneTilt = 0f
        playerY = 0f
        playerVelocityY = 0f
        currentSupportY = 0f
        synchronized(entityLock) {
            obstacleList.clear()
            trainList.clear()
            coinList.clear()
            powerUpList.clear()
            rescueMarkerList.clear()
            when (mode) {
                InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> {
                    // Place first stranded passenger immediately visible ahead on Kaptai Lake!
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_CENTER, 0.36f))
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_LEFT, 0.04f))
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_RIGHT, -0.28f))
                }
                InteractiveMissionMode.DHAKA_BUS_RESCUE -> {
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_RIGHT, 0.30f))
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_LEFT, -0.05f))
                    rescueMarkerList.add(RescueMarker(nextRescueId++, LANE_CENTER, -0.40f))
                }
                else -> {}
            }
        }
        showEventBanner(mode.storyBn, 3.6f)
        announceBangla("সাবধানে!", duration = 1.6f, force = true)
    }

    fun setMissionAccelerate(held: Boolean) {
        missionAccelHeld = held
    }

    fun setMissionBrake(held: Boolean) {
        missionBrakeHeld = held
    }

    fun triggerMissionHorn() {
        if (interactiveMission == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) {
            audioManager.playSoundEffect("train_horn")
        } else {
            audioManager.playSoundEffect("motorcycle_horn")
        }
    }

    fun triggerMissionRescue() {
        if (interactiveMission != InteractiveMissionMode.RANGAMATI_BOAT_RESCUE &&
            interactiveMission != InteractiveMissionMode.DHAKA_BUS_RESCUE
        ) return
        synchronized(entityLock) {
            for (i in 0 until rescueMarkerList.size) {
                val rm = rescueMarkerList[i]
                val laneDist = abs(rm.laneIndex - playerLane)
                val inRange = (laneDist == 0 && rm.z in (PLAYER_Z - 0.30f)..(PLAYER_Z + 0.14f)) ||
                    (laneDist == 1 && rm.z in (PLAYER_Z - 0.18f)..(PLAYER_Z + 0.10f))
                if (!rm.collected && inRange) {
                    rescueMarkerList[i] = rm.copy(collected = true)
                    missionRescuedCount++
                    bonusScoreAccum += 150
                    playSfx("powerup_pickup")
                    spawnDustParticles(visualLanePos, rm.z, Color(0xFF69F0AE), 12)
                    val verb = if (interactiveMission == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) "উদ্ধার" else "যাত্রী উঠলো"
                    showEventBanner("$verb: $missionRescuedCount / $missionStrandedTarget", 1.8f)
                    break
                }
            }
        }
    }

    fun skipInteractiveMission() {
        if (interactiveMission != InteractiveMissionMode.NONE) {
            finishInteractiveMission(completed = false)
        }
    }

    /**
     * Smoothly slows down, opens door/steps out onto running lane, and resumes normal Run Mode!
     */
    fun requestExitVehicle() {
        if (interactiveMission == InteractiveMissionMode.NONE || vehicleTransitionPhase == VehicleTransitionPhase.EXITING) return
        missionAccelHeld = false
        missionBrakeHeld = true
        vehicleTransitionPhase = VehicleTransitionPhase.EXITING
        vehicleTransitionProgress = 0f
        if (interactiveMission == InteractiveMissionMode.DHAKA_CAR_ESCAPE || interactiveMission == InteractiveMissionMode.DHAKA_BUS_RESCUE) {
            playSfx("vehicle_skid")
            playSfx("car_door")
        } else if (interactiveMission == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
            playSfx("boat_splash")
        }
    }

    /**
     * Registers a unique car knock-away impact (never double-counts the same car ID!).
     * On the 3rd unique car knock-away during a single Run Mode session, triggers the
     * humorous Bengali line "সব জয় বাংলা করে দিলি!" once with fast energetic delivery.
     */
    fun registerKnockedAwayCar(vehicleId: Long, vehicleType: ObstacleType, impactSpeedKmh: Float): Boolean {
        val isHeavy = impactSpeedKmh >= 48f || vehicleType == ObstacleType.CAR
        playSfx(if (isHeavy) "car_crash_heavy" else "car_crash_light")
        playSfx("car_knock_away")
        if (impactSpeedKmh >= 36f) playSfx("vehicle_skid")

        if (vehicleType != ObstacleType.CAR) return false
        val added = carsKnockedAwayIds.add(vehicleId)
        if (added && carsKnockedAwayIds.size >= 3 && !threeCarCrashVoiceTriggered) {
            threeCarCrashVoiceTriggered = true
            val line = "সব জয় বাংলা করে দিলি!"
            banglaAnnouncementText = line
            banglaTextTimer = 3.2f
            showEventBanner(line, 3.2f)
            audioManager.speakBanglaExpressive(line, speechRate = 1.42f, pitch = 1.14f)
            return true
        }
        return false
    }

    fun retryInteractiveMission() {
        val current = interactiveMission
        if (current != InteractiveMissionMode.NONE) {
            startInteractiveMission(current)
        }
    }

    private fun spawnSmashedVehicle(type: ObstacleType, busWorldX: Float, vehicleWorldX: Float, z: Float, variant: Int) {
        val launched = BusSmashPhysics.launchFromBus(
            type = type,
            busWorldX = busWorldX,
            vehicleWorldX = vehicleWorldX,
            vehicleZ = z,
            busSpeedKmh = missionSpeedKmh,
            variant = variant
        )
        synchronized(entityLock) {
            var slot = smashedVehiclePool.indexOfFirst { !it.active }
            if (slot < 0) slot = smashedVehiclePool.indices.minByOrNull { smashedVehiclePool[it].life } ?: 0
            smashedVehiclePool[slot] = launched
        }
    }

    private fun updateTrainCarriagePoses(locoWorldX: Float, animTime: Float, speedKmh: Float) {
        val firstCenter = VehicleScaleConfig.TRAIN_LOCO_LENGTH * 0.5f +
            VehicleScaleConfig.TRAIN_COUPLER_GAP +
            VehicleScaleConfig.TRAIN_COACH_LENGTH * 0.5f
        val zToMeters = 1f / VehicleScaleConfig.MISSION_WORLD_Z_PER_METER
        val bobAmp = if (speedKmh > 1f) 0.012f else 0f
        synchronized(entityLock) {
            for (i in 0 until VehicleScaleConfig.TRAIN_CARRIAGE_COUNT) {
                val zOff = firstCenter + i * VehicleScaleConfig.TRAIN_UNIT_PITCH
                val (cx, cyaw) = trainFollowBuffer.sample(
                    currentDistMeters = missionDrivingProgress,
                    behindMeters = zOff * zToMeters,
                    fallbackX = locoWorldX
                )
                val bob = sin(animTime * (10.5f + speedKmh * 0.16f) - i * 0.9f) * bobAmp
                trainCarriagePoses[i] = TrainCarriagePose(cx, zOff, cyaw, bob)
            }
        }
    }

    private fun updateInteractiveMission(dt: Float) {
        val mode = interactiveMission
        // Smooth cinematic BOARDING / EXITING animation phases synchronized with vehicle doors & hero position
        if (vehicleTransitionPhase == VehicleTransitionPhase.BOARDING) {
            vehicleTransitionProgress = (vehicleTransitionProgress + dt / 0.55f).coerceIn(0f, 1f)
            carDoorOpenFraction = kotlin.math.sin(vehicleTransitionProgress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f)
            if (vehicleTransitionProgress >= 1f) {
                vehicleTransitionPhase = VehicleTransitionPhase.DRIVING
                carDoorOpenFraction = 0f
                if (mode == InteractiveMissionMode.DHAKA_CAR_ESCAPE || mode == InteractiveMissionMode.DHAKA_BUS_RESCUE) {
                    playSfx("car_door")
                }
            }
        } else if (vehicleTransitionPhase == VehicleTransitionPhase.EXITING) {
            missionSpeedKmh = (missionSpeedKmh - 65f * dt).coerceAtLeast(0f)
            vehicleTransitionProgress = (vehicleTransitionProgress + dt / 0.78f).coerceIn(0f, 1f)
            carDoorOpenFraction = kotlin.math.sin(vehicleTransitionProgress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f)
            if (vehicleTransitionProgress >= 1f) {
                finishInteractiveMission(completed = false)
                return
            }
        }

        val baseMaxSpeed = when (mode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 92f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 76f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 88f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> 56f
            InteractiveMissionMode.NONE -> 0f
        }
        val maxSpeed = baseMaxSpeed * gearMaxSpeedMultiplier(missionGear)
        val accelRate = (if (mode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) 28f else 36f) * gearAccelMultiplier(missionGear)
        val targetStopForAssist = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) mode.goalMeters * 0.65f else mode.goalMeters
        val remPre = targetStopForAssist - missionDrivingProgress
        val approachAssistDrag = if (remPre in -8f..VehicleScaleConfig.STOP_APPROACH_ASSIST_METERS) {
            // Gradual realistic deceleration approaching the station/stop so players never randomly fly past!
            10f + (1f - (remPre.coerceAtLeast(0f) / VehicleScaleConfig.STOP_APPROACH_ASSIST_METERS)) * 14f
        } else 0f
        val brakeBoost = if (remPre in -VehicleScaleConfig.STOP_OVERSHOOT_METERS..VehicleScaleConfig.STOP_ZONE_BEFORE_METERS) 1.65f else 1.0f
        val brakeRate = (if (mode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) 48f else 58f) * brakeBoost
        val coastDrag = 6.5f + approachAssistDrag

        when {
            missionBrakeHeld -> missionSpeedKmh = (missionSpeedKmh - brakeRate * dt).coerceAtLeast(0f)
            missionAccelHeld -> {
                val targetCap = if (remPre in -6f..VehicleScaleConfig.STOP_APPROACH_ASSIST_METERS && approachAssistDrag > 16f) {
                    maxSpeed * 0.72f
                } else maxSpeed
                missionSpeedKmh = (missionSpeedKmh + accelRate * dt).coerceAtMost(targetCap)
            }
            else -> missionSpeedKmh = (missionSpeedKmh - coastDrag * dt).coerceAtLeast(0f)
        }

        // Boat inertia steering vs crisp lane steering for train/bus
        val targetLaneFloat = playerLane.toFloat()
        if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
            val delta = targetLaneFloat - visualLanePos
            boatVelocityX += delta * 18f * dt
            boatVelocityX *= exp(-6.2f * dt)
            visualLanePos = (visualLanePos + boatVelocityX * dt).coerceIn(0f, 2f)
            laneTilt = (boatVelocityX * 0.45f).coerceIn(-1f, 1f)
        } else {
            visualLanePos += (targetLaneFloat - visualLanePos) * (1f - exp(-10f * dt))
            laneTilt = ((targetLaneFloat - visualLanePos) * 0.7f).coerceIn(-0.6f, 0.6f)
        }

        val metersPerSec = missionSpeedKmh / 3.6f
        val dMeters = metersPerSec * dt
        val dz = dMeters * 0.028f
        distanceMeters += dMeters
        missionDrivingProgress += dMeters
        missionWheelSpinDeg = (missionWheelSpinDeg + dMeters * 145f) % 360f
        runSpeedZ = if (dt > 0f) (dz / dt).coerceIn(0f, 0.72f) else 0f
        score = ((distanceMeters * 2f).toInt() + (coinsCollected * 10) + bonusScoreAccum)

        val playerWorldX = (visualLanePos - 1f) * VehicleScaleConfig.LANE_SPACING
        if (mode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE) {
            trainFollowBuffer.record(missionDrivingProgress, playerWorldX)
            updateTrainCarriagePoses(playerWorldX, animTime, missionSpeedKmh)
        }

        val targetStopMeters = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
            mode.goalMeters * 0.65f
        } else {
            mode.goalMeters
        }
        val remaining = targetStopMeters - missionDrivingProgress
        missionDistanceToStopMeters = remaining.coerceAtLeast(0f)
        missionDestinationZ = (PLAYER_Z - remaining * 0.028f).coerceIn(-0.45f, PLAYER_Z + 0.16f)

        // Spawn steering/smashable vehicles during Bus, Car Escape & Boat rescue
        if ((mode == InteractiveMissionMode.DHAKA_BUS_RESCUE ||
                mode == InteractiveMissionMode.DHAKA_CAR_ESCAPE ||
                mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) && dz > 0f
        ) {
            missionHazardSpawnAccum += dz
            if (missionHazardSpawnAccum >= 0.40f && obstacleList.size < 5 && remaining > 40f) {
                missionHazardSpawnAccum = 0f
                val hazardLane = (0..2).random()
                val hType = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
                    ObstacleType.FLOATING_LOG
                } else {
                    listOf(
                        ObstacleType.CAR,
                        ObstacleType.CAR,
                        ObstacleType.CNG,
                        ObstacleType.RICKSHAW,
                        ObstacleType.MOTORCYCLE,
                        ObstacleType.BICYCLE
                    ).random()
                }
                synchronized(entityLock) {
                    val busyNear = rescueMarkerList.any { !it.collected && it.laneIndex == hazardLane && it.z < 0.24f }
                    if (!busyNear) obstacleList.add(RunObstacle(nextObstacleId++, hazardLane, -0.06f, hType))
                }
            }
        }

        // Advance pooled flying/tumbling smashed vehicles toward the roadside!
        synchronized(entityLock) {
            for (i in 0 until smashedVehiclePool.size) {
                val sv = smashedVehiclePool[i]
                if (sv.active) {
                    smashedVehiclePool[i] = BusSmashPhysics.step(sv, dt, dz)
                }
            }
        }

        // Move stranded passengers, boarding stops & hazards strictly at player-driven speed dz
        if (dz > 0.0001f) {
            synchronized(entityLock) {
                if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE || mode == InteractiveMissionMode.DHAKA_BUS_RESCUE) {
                    for (i in 0 until rescueMarkerList.size) {
                        val rm = rescueMarkerList[i]
                        if (rm.collected) continue
                        var nextZ = rm.z + dz
                        if (nextZ > 1.08f && missionRescuedCount < missionStrandedTarget) {
                            nextZ = -0.18f
                        }
                        val col = rm.laneIndex == playerLane && nextZ in (PLAYER_Z - 0.06f)..(PLAYER_Z + 0.06f)
                        if (col) {
                            missionRescuedCount++
                            bonusScoreAccum += 150
                            playSfx("powerup_pickup")
                            spawnDustParticles(visualLanePos, nextZ, Color(0xFF69F0AE), 12)
                            val verb = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) "উদ্ধার" else "যাত্রী উঠলো"
                            showEventBanner("$verb: $missionRescuedCount / $missionStrandedTarget", 1.8f)
                        }
                        rescueMarkerList[i] = rm.copy(z = nextZ, collected = col)
                    }
                }
                var writeObs = 0
                for (i in 0 until obstacleList.size) {
                    val obs = obstacleList[i]
                    val nextZ = obs.z + dz
                    var passed = obs.passed
                    var smashedOut = false
                    if (!passed && obs.laneIndex == playerLane) {
                        val hitHalfZ = if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
                            VehicleScaleConfig.BOAT_HIT_HALF_Z
                        } else {
                            VehicleScaleConfig.BUS_HIT_HALF_Z
                        }
                        if (nextZ in (PLAYER_Z - hitHalfZ)..(PLAYER_Z + hitHalfZ)) {
                            passed = true
                            if ((mode == InteractiveMissionMode.DHAKA_BUS_RESCUE || mode == InteractiveMissionMode.DHAKA_CAR_ESCAPE) &&
                                BusSmashPhysics.isSmashableSmallVehicle(obs.type)
                            ) {
                                // BUS/CAR SMASH: launch small vehicle toward roadside; player vehicle stays 100% UNDAMAGED!
                                smashedOut = true
                                val vehicleWorldX = (obs.laneIndex - 1f) * VehicleScaleConfig.LANE_SPACING
                                spawnSmashedVehicle(obs.type, playerWorldX, vehicleWorldX, nextZ, (obs.id % 4L).toInt())
                                bonusScoreAccum += 40
                                registerKnockedAwayCar(obs.id, obs.type, missionSpeedKmh)
                                spawnDustParticles(obs.laneIndex.toFloat(), nextZ, Color(0xFFFFD54F), 14)
                                if (!threeCarCrashVoiceTriggered || obs.type != ObstacleType.CAR) {
                                    showEventBanner(if (mode == InteractiveMissionMode.DHAKA_BUS_RESCUE) "বাস ধাক্কা! +40" else "গাড়ি ধাক্কা! +40", 0.9f)
                                }
                            } else {
                                missionSpeedKmh = (missionSpeedKmh * 0.45f).coerceAtLeast(6f)
                                playSfx("hit")
                                spawnDustParticles(visualLanePos, nextZ, Color(0xFFFFAB00), 8)
                            }
                        }
                    }
                    if (!smashedOut && nextZ <= 1.18f) {
                        obstacleList[writeObs++] = obs.copy(z = nextZ, passed = passed)
                    }
                }
                while (obstacleList.size > writeObs) obstacleList.removeAt(obstacleList.lastIndex)
            }
        }

        // Smart Brake Warning System (strictly distance-based, ZERO auto-braking!)
        when (mode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE,
            InteractiveMissionMode.DHAKA_BUS_RESCUE,
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> {
                val warnText = when (mode) {
                    InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> "সামনে স্টেশন! ব্রেক চাপুন!"
                    InteractiveMissionMode.DHAKA_CAR_ESCAPE -> "গাড়ি থামান! ব্রেক চাপুন!"
                    else -> "সামনে বাস স্টপেজ! ব্রেক চাপুন!"
                }
                val inStopWindow = remaining in -VehicleScaleConfig.STOP_OVERSHOOT_METERS..VehicleScaleConfig.STOP_ZONE_BEFORE_METERS
                val approaching = remaining in -VehicleScaleConfig.STOP_OVERSHOOT_METERS..VehicleScaleConfig.STOP_WARNING_LEAD_METERS
                missionStopZoneState = when {
                    remaining < -VehicleScaleConfig.STOP_OVERSHOOT_METERS -> StopZoneState.OVERSHOT
                    inStopWindow -> StopZoneState.INSIDE_STOP_ZONE
                    else -> StopZoneState.APPROACHING
                }
                brakeWarningActive = approaching && !missionOvershotStop && missionSpeedKmh > VehicleScaleConfig.STOP_MAX_SPEED_KMH
                brakeWarningTextBn = when {
                    inStopWindow && brakeWarningActive -> "STOP ZONE! এখনই ব্রেক চাপুন!"
                    brakeWarningActive -> warnText
                    else -> ""
                }
                missionAwaitingBrakeStop = inStopWindow && !missionOvershotStop

                if (remaining < -VehicleScaleConfig.STOP_OVERSHOOT_METERS) {
                    missionOvershotStop = true
                    brakeWarningActive = false
                    brakeWarningTextBn = ""
                    missionAwaitingBrakeStop = false
                } else if (inStopWindow && (missionSpeedKmh <= VehicleScaleConfig.STOP_MAX_SPEED_KMH || (missionBrakeHeld && missionSpeedKmh <= 26f))) {
                    missionSpeedKmh = 0f
                    brakeWarningActive = false
                    brakeWarningTextBn = ""
                    missionStopZoneState = StopZoneState.NONE
                    finishInteractiveMission(completed = true)
                }
            }
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> {
                if (missionRescuedCount >= missionStrandedTarget) {
                    if (!missionSafeDockActive) {
                        missionSafeDockActive = true
                        showEventBanner("সবাই উদ্ধার! নিরাপদ জেটিতে পৌঁছাও!", 2.4f)
                    }
                    val approachingDock = remaining in -VehicleScaleConfig.STOP_OVERSHOOT_METERS..VehicleScaleConfig.STOP_WARNING_LEAD_METERS
                    brakeWarningActive = approachingDock && !missionOvershotStop && missionSpeedKmh > VehicleScaleConfig.STOP_MAX_SPEED_KMH
                    brakeWarningTextBn = if (brakeWarningActive) "নিরাপদ জেটি সামনে! ব্রেক চাপুন!" else ""
                    val inDockWindow = remaining in -VehicleScaleConfig.STOP_OVERSHOOT_METERS..VehicleScaleConfig.STOP_ZONE_BEFORE_METERS
                    missionAwaitingBrakeStop = inDockWindow && !missionOvershotStop
                    if (remaining < -VehicleScaleConfig.STOP_OVERSHOOT_METERS) {
                        missionOvershotStop = true
                        brakeWarningActive = false
                    } else if (inDockWindow && missionSpeedKmh <= VehicleScaleConfig.STOP_MAX_SPEED_KMH) {
                        brakeWarningActive = false
                        finishInteractiveMission(completed = true)
                    }
                } else {
                    brakeWarningActive = false
                    brakeWarningTextBn = ""
                }
            }
            InteractiveMissionMode.NONE -> {}
        }

        hudSyncAccum += dt
        if (hudSyncAccum >= 0.08f) {
            hudSyncAccum = 0f
            hudRunnerState = runnerState
            hudDistanceMeters = distanceMeters.toInt()
            hudScore = score
            hudCoins = coinsCollected
        }
    }

    private fun finishInteractiveMission(completed: Boolean) {
        val finished = interactiveMission
        interactiveMission = InteractiveMissionMode.NONE
        missionAccelHeld = false
        missionBrakeHeld = false
        missionAwaitingBrakeStop = false
        brakeWarningActive = false
        brakeWarningTextBn = ""
        missionOvershotStop = false
        vehicleTransitionPhase = VehicleTransitionPhase.NONE
        vehicleTransitionProgress = 0f
        carDoorOpenFraction = 0f
        missionSafeDockActive = false
        missionDrivingProgress = 0f
        missionSpeedKmh = 0f
        runSpeedZ = computeSpeedForDistance(distanceMeters)
        runnerState = RunnerState.RUNNING
        hudRunnerState = RunnerState.RUNNING
        playerY = 0f
        playerVelocityY = 0f
        currentSupportY = 0f
        visualLanePos = playerLane.toFloat()
        laneTilt = 0f
        invulnerableTimer = 1.6f
        spawnDistanceAccum = 0f
        synchronized(entityLock) {
            rescueMarkerList.clear()
            obstacleList.clear()
            for (i in 0 until smashedVehiclePool.size) smashedVehiclePool[i] = SmashedVehicle()
        }
        if (completed) {
            val totalCoins = prefs.getInt("total_coins", 100) + finished.rewardCoins
            prefs.edit { putInt("total_coins", totalCoins) }
            coinsCollected += finished.rewardCoins
            xpEarnedThisRun += 120
            missionsCompletedThisRun++
            audioManager.playSoundEffect("mission_complete")
            showEventBanner("${finished.titleBn} সম্পন্ন! +${finished.rewardCoins} কয়েন!", 3.0f)
            announceBangla("দারুণ! মিশন সম্পন্ন!", duration = 2.0f, force = true)
        }
    }

    private fun completeStationRescueMission() {
        stationMissionActive = false
        val currentCoins = prefs.getInt("total_coins", 100)
        prefs.edit { putInt("total_coins", currentCoins + stationMissionRewardCoins) }
        coinsCollected += stationMissionRewardCoins
        xpEarnedThisRun += 80
        missionsCompletedThisRun++
        val gift = customRepo.grantGiftBoxReward()
        playerOutfit = customRepo.getOutfit()
        val msg = if (gift != null) {
            "মিশন সম্পন্ন! +${stationMissionRewardCoins} কয়েন ও গিফট: ${gift.nameBn}"
        } else {
            "মিশন সম্পন্ন! +${stationMissionRewardCoins + 150} বোনাস কয়েন!"
        }
        showEventBanner(msg, 3.6f)
        announceBangla("দারুণ! যাত্রী উদ্ধার সম্পন্ন!", duration = 2.4f, force = true)
        audioManager.playSoundEffect("mission_complete")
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
        synchronized(entityLock) {
            var writeIdx = 0
            for (i in 0 until trainList.size) {
                val c = trainList[i]
                val extra = c.speedDelta * dt
                val prevFront = c.zFront
                val nextFront = c.zFront + dz + extra
                val nextBack = c.zBack + dz + extra
                var countedPassed = c.countedPassed
                var warnedHorn = c.warnedHorn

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

                if (!hitTrainThisFrame && !c.hasRamp && c.laneIndex == playerLane &&
                    prevFront < PLAYER_Z - 0.01f && nextFront >= PLAYER_Z - 0.01f &&
                    playerY < TRAIN_ROOF_Y - 0.16f && invulnerableTimer <= 0f &&
                    activePowerUp != PowerUpType.JETPACK &&
                    activeBonusPowerUp != PowerUpType.SPEED_BOOST
                ) {
                    hitTrainThisFrame = true
                    onPlayerHitObstacle()
                }

                if (!countedPassed && c.isLocomotive && nextBack > PLAYER_Z + 0.06f) {
                    countedPassed = true
                    trainsAvoided++
                    if (c.movement == TrainMovement.INCOMING && trainPassSfxCooldown <= 0f) {
                        trainPassSfxCooldown = 1.8f
                        audioManager.playSoundEffect("train_passing")
                    }
                }

                if (nextBack <= 1.25f) {
                    trainList[writeIdx++] = c.copy(zFront = nextFront, zBack = nextBack, countedPassed = countedPassed, warnedHorn = warnedHorn)
                }
            }
            while (trainList.size > writeIdx) trainList.removeAt(trainList.lastIndex)
        }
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
        val kinds = if (city == CityType.RAJBARI) {
            listOf(TrainKind.PASSENGER, TrainKind.EXPRESS, TrainKind.COMMUTER)
        } else {
            TrainKind.entries
        }
        // 1. Spawn a long, seamlessly connected, completely smooth & obstacle-free passenger train
        //    (4–5 coaches flush end-to-end with ZERO gaps and ZERO roof obstacles!)
        val rampLane = LANE_CENTER // center track frames Rajbari station platform left & BR diesel train right
        val rampKind = when {
            specialChallenge == SpecialChallengeType.ROOF_RUNNER ->
                if (Random.nextFloat() < 0.5f) TrainKind.SPECIAL_EVENT else TrainKind.EXPRESS
            city == CityType.RAJBARI ->
                if (envManager.currentVariantIndex % 2 == 0) TrainKind.EXPRESS else TrainKind.PASSENGER
            else -> kinds.random()
        }
        val groupId = nextTrainGroupId++
        val startZFront = -0.04f
        val numCars = if (city == CityType.RAJBARI) 5 else 4
        val newCarriages = ArrayList<TrainCarriage>(numCars + 4)
        val newCoins = ArrayList<RunCoin>(numCars * 3 + 4)

        for (i in 0 until numCars) {
            // Strictly flush connected coaches (TRAIN_CARRIAGE_GAP = 0f)
            val zFront = startZFront - i * TRAIN_CARRIAGE_LEN
            val zBack = zFront - TRAIN_CARRIAGE_LEN
            val hasRamp = (i == 0)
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
                hasRoofVent = false, // STRICT: absolutely NO obstacles on train roofs
                roofVentFrac = 0.5f
            )
            newCarriages.add(car)

            // Smooth center line of coins leading right up the ramp & across the flat coach roofs
            if (hasRamp) {
                for (k in 0..2) {
                    val t = k / 3f
                    val cz = zFront - TRAIN_RAMP_LENGTH * (0.35f + t * 0.65f)
                    newCoins.add(RunCoin(nextCoinId++, rampLane, cz, heightOffset = TRAIN_ROOF_Y * (0.4f + t * 0.6f)))
                }
            } else {
                for (k in 0..2) {
                    val cz = zFront - 0.045f - k * 0.072f
                    val isGold = (i == numCars - 1 && k == 1) || (k == 1 && i % 2 == 0)
                    newCoins.add(RunCoin(nextCoinId++, rampLane, cz, heightOffset = TRAIN_ROOF_Y + 0.05f, isGolden = isGold))
                }
            }
        }

        // 2. Spawn a parallel INCOMING or STATION_ARRIVE connected BR diesel train on a side lane
        val otherLanes = (0..2).filter { it != rampLane }
        val spawnMoving = Random.nextFloat() < (if (specialChallenge == SpecialChallengeType.RAILWAY_RUSH) 0.85f else 0.72f)
        if (spawnMoving) {
            val mLane = if (city == CityType.RAJBARI) LANE_RIGHT else otherLanes.random()
            val mGroup = nextTrainGroupId++
            val mKind = if (city == CityType.RAJBARI) TrainKind.PASSENGER else kinds.filter { it != rampKind }.random()
            val mSpeed = 0.14f + (runSpeedZ - 0.38f) * 0.35f
            val mFront = -0.34f
            val mCars = 3
            for (j in 0 until mCars) {
                // Strictly flush connected coaches (ZERO gaps)
                val zFront = mFront - j * TRAIN_CARRIAGE_LEN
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
                        hasRoofVent = false // STRICT: NO obstacles on parallel train roofs either
                    )
                )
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
            val roofPup = Random.nextFloat() < 0.65f
            val pupType = if (roofPup) {
                listOf(PowerUpType.RAILWAY_BONUS, PowerUpType.COIN_MAGNET, PowerUpType.SUPER_JUMP, PowerUpType.SHIELD).random()
            } else {
                PowerUpType.entries.random()
            }
            val pupLane = if (roofPup) rampLane else otherLanes.random()
            powerUps = powerUps + RunPowerUp(
                id = nextPowerUpId++,
                laneIndex = pupLane,
                z = startZFront - TRAIN_CARRIAGE_LEN * 1.15f,
                type = pupType,
                heightOffset = if (roofPup) TRAIN_ROOF_Y + 0.06f else 0f
            )
        }

        // Occasional trackside ground obstacle ONLY on an empty ground lane (NEVER on train roofs!)
        val openLane = otherLanes.firstOrNull { l -> newCarriages.none { it.laneIndex == l } }
        if (openLane != null && Random.nextFloat() < 0.45f) {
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
                }
                PowerUpType.BICYCLE -> {
                    audioManager.playSoundEffect("bicycle_bell")
                }
                PowerUpType.JETPACK -> {
                    audioManager.playSoundEffect("jetpack")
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
        recentCollisionTimer = 4.0f
        cameraShakeAmount = 0.85f
        flowController.breakFlow()
        hudFlowMultiplier = 1
        hudFlowMomentum = 0f
        hudFlowLabel = ""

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
        if (isSwimming) {
            // River swimming hazards: floating logs (jumpable) & small river boats (lane swipe!)
            val safeLane = (0..2).filter { abs(it - lastSafeLane) <= 1 }.random()
            lastSafeLane = safeLane
            val blocked = (0..2).filter { it != safeLane }.shuffled().take(1)
            val obsType = if (Random.nextFloat() < 0.55f) ObstacleType.FLOATING_LOG else ObstacleType.RIVER_BOAT
            synchronized(entityLock) {
                obstacleList.add(RunObstacle(nextObstacleId++, blocked.first(), 0.0f, obsType))
                for (i in 0..2) {
                    coinList.add(RunCoin(nextCoinId++, safeLane, -0.05f - i * 0.06f, isGolden = i == 1))
                }
            }
            return
        }
        val reachableSafeLanes = (0..2).filter { abs(it - lastSafeLane) <= 1 }
        val safeLane = reachableSafeLanes.random(runRng)
        lastSafeLane = safeLane

        val otherLanes = (0..2).filter { it != safeLane }
        val twoLaneChance = when {
            distanceMeters < 500f -> 0.28f
            distanceMeters < 1500f -> 0.40f
            distanceMeters < 3500f -> 0.49f
            else -> 0.56f
        }
        val blockCount = if (runRng.nextFloat() < twoLaneChance) 2 else 1
        val blockedLanes = otherLanes.shuffled(runRng).take(blockCount)

        val newObstacles = ArrayList<RunObstacle>(3)
        blockedLanes.forEach { lane ->
            newObstacles.add(RunObstacle(nextObstacleId++, lane, 0.0f, pickCityObstacle()))
        }

        val safeRoll = runRng.nextFloat()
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
        val r = runRng.nextFloat()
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
            CityType.CHATTOGRAM -> when {
                r < 0.22f -> ObstacleType.CAR
                r < 0.42f -> ObstacleType.BUS
                r < 0.60f -> ObstacleType.CNG
                r < 0.78f -> ObstacleType.RICKSHAW
                r < 0.90f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BARRIER
            }
            CityType.RANGPUR -> when {
                r < 0.24f -> ObstacleType.RICKSHAW
                r < 0.44f -> ObstacleType.BICYCLE
                r < 0.62f -> ObstacleType.CNG
                r < 0.78f -> ObstacleType.CAR
                r < 0.90f -> ObstacleType.TRACTOR
                else -> ObstacleType.BARRIER
            }
            CityType.RANGAMATI -> when {
                r < 0.24f -> ObstacleType.BICYCLE
                r < 0.44f -> ObstacleType.RICKSHAW
                r < 0.62f -> ObstacleType.CNG
                r < 0.80f -> ObstacleType.TRACK_CRATE
                else -> ObstacleType.BARRIER
            }
            CityType.PADMA_BRIDGE -> when {
                r < 0.24f -> ObstacleType.CAR
                r < 0.46f -> ObstacleType.BUS
                r < 0.64f -> ObstacleType.TRUCK
                r < 0.78f -> ObstacleType.MOTORCYCLE
                r < 0.90f -> ObstacleType.OVERHEAD_SIGN
                else -> ObstacleType.BARRIER
            }
        }
    }

    private fun updateParticles(dt: Float) {
        if (particleList.isEmpty()) return
        synchronized(entityLock) {
            var writeIdx = 0
            for (i in 0 until particleList.size) {
                val p = particleList[i]
                val nextLife = p.life - dt * 2.2f
                if (nextLife > 0f) {
                    particleList[writeIdx++] = p.copy(
                        lanePos = p.lanePos + p.vx * dt,
                        yOffset = p.yOffset + p.vy * dt,
                        life = nextLife
                    )
                }
            }
            while (particleList.size > writeIdx) particleList.removeAt(particleList.lastIndex)
        }
    }

    private fun spawnDustParticles(lanePos: Float, z: Float, color: Color, count: Int) {
        synchronized(entityLock) {
            for (i in 0 until count) {
                if (particleList.size >= 36) particleList.removeAt(0)
                particleList.add(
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
                )
            }
        }
    }

    private fun handleTouchdown(
        prevPlayerY: Float,
        supportY: Float,
        activeCarriage: TrainCarriage?,
        fireSound: Boolean
    ) {
        if (fireSound) {
            playSfx("land")
            if (prevPlayerY - supportY > 0.35f) {
                cameraShakeAmount = cameraShakeAmount.coerceAtLeast(0.28f)
            }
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
            chargeFlow(18f)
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
            runnerState = if (isSwimming) RunnerState.SWIMMING else RunnerState.RUNNING
        }
    }

    private fun isMovementEligibleState(): Boolean =
        runnerState == RunnerState.RUNNING ||
            runnerState == RunnerState.SWIMMING ||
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

    private fun executeJumpNow(supY: Float) {
        runnerState = RunnerState.JUMPING
        hudRunnerState = RunnerState.JUMPING
        duckTimer = 0f
        landingStateTimer = 0f
        coyoteTimer = 0f
        playerVelocityY = if (activeBonusPowerUp == PowerUpType.SUPER_JUMP) 5.15f else 3.92f
        playerY = supY + 0.015f
        if (activePowerUp == PowerUpType.MOTORBIKE || activePowerUp == PowerUpType.BICYCLE || onTrainRoof) {
            stuntJumpCount++
            bonusScoreAccum += 60 * flowController.multiplier
            chargeFlow(18f)
            playSfx("stunt_jump")
            spawnDustParticles(visualLanePos, PLAYER_Z, Color(0xFFFFD700), 8)
            showEventBanner("STUNT JUMP +${60 * flowController.multiplier}!", 1.2f)
        }
        playSfx("jump")
        spawnDustParticles(visualLanePos, PLAYER_Z, Color.White, 6)
    }

    fun jump() {
        if (activePowerUp == PowerUpType.JETPACK) return
        if (runnerState == RunnerState.TRIPPED || runnerState == RunnerState.CAUGHT_BY_DOG || runnerState == RunnerState.GAME_OVER) return
        val (supY, _) = computeTrainSupport(trains, playerLane, PLAYER_Z)
        currentSupportY = supY
        val grounded = (playerY <= supY + JUMP_GROUND_TOLERANCE && playerVelocityY <= 0.1f) || coyoteTimer > 0f
        val eligibleState = runnerState == RunnerState.RUNNING ||
            runnerState == RunnerState.SWIMMING ||
            runnerState == RunnerState.LANDING ||
            runnerState == RunnerState.DUCKING ||
            (runnerState == RunnerState.FALLING && grounded)
        if (eligibleState && grounded) {
            jumpBufferTimer = 0f
            executeJumpNow(supY)
        } else {
            // Buffer swipe UP for 130ms so jumping right before touchdown fires instantly on landing!
            jumpBufferTimer = 0.13f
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

    private fun chargeFlow(amount: Float) {
        if (flowController.addMomentum(amount)) {
            playSfx("flow_up")
            showEventBanner(flowController.lastTierChangeBanner, 1.5f)
        }
    }

    private fun triggerGameOver() {
        runnerState = RunnerState.GAME_OVER
        hudRunnerState = RunnerState.GAME_OVER
        hudDistanceMeters = distanceMeters.toInt()
        hudScore = score
        hudCoins = coinsCollected
        announceBangla("ওভি কুত্তা পায়ে কামড় দিয়েছে", duration = 3.5f, force = true)
        if (score > bestScore) {
            bestScore = score
            isNewBestRecord = score > prevBestScoreBeforeRun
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
