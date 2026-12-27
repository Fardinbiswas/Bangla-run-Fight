package com.example.friendsfight.extra.bounce

import kotlin.math.*

enum class BounceWorld(
    val index: Int,
    val title: String,
    val skyTopHex: Long,
    val skyBottomHex: Long,
    val hillColorHex: Long,
    val platformTopHex: Long,
    val platformBodyHex: Long,
    val accentHex: Long,
    val defaultFriction: Float = 6.2f
) {
    GREEN_HILLS(0, "Green Hills", 0xFF29B6F6, 0xFFB3E5FC, 0xFF388E3C, 0xFF66BB6A, 0xFF6D4C41, 0xFFFFD54F, 6.2f),
    UNDERGROUND_CAVES(1, "Underground Caves", 0xFF1B1F2A, 0xFF2E3440, 0xFF232732, 0xFF78909C, 0xFF37474F, 0xFF4DD0E1, 6.5f),
    DESERT_ADVENTURE(2, "Desert Adventure", 0xFFE65100, 0xFFFFCC80, 0xFFBF6E2E, 0xFFFFB74D, 0xFF8D5524, 0xFFFFEB3B, 5.4f),
    ICE_WORLD(3, "Ice World", 0xFF0277BD, 0xFFE1F5FE, 0xFF4FC3F7, 0xFFE0F7FA, 0xFF457B9D, 0xFF80D8FF, 1.35f),
    INDUSTRIAL_WORLD(4, "Industrial World", 0xFF263238, 0xFF546E7A, 0xFF37474F, 0xFFFFB300, 0xFF455A64, 0xFFFF7043, 6.8f),
    WATER_WORLD(5, "Water World", 0xFF006064, 0xFF80DEEA, 0xFF00838F, 0xFF4DB6AC, 0xFF004D40, 0xFF69F0AE, 5.8f),
    GRAND_MARATHON(6, "Grand Marathon", 0xFF1A237E, 0xFF90CAF9, 0xFF283593, 0xFFFFCA28, 0xFF3949AB, 0xFFFF5252, 5.8f)
}

enum class BounceAbility(val label: String, val durationSec: Float, val unlockWorldIndex: Int) {
    SUPER_BOUNCE("SUPER JUMP", 12f, 0),
    SPEED_BOOST("SPEED", 10f, 0),
    SHIELD("SHIELD", 15f, 1),
    MAGNET("MAGNET", 12f, 2),
    DOUBLE_JUMP("DOUBLE", 15f, 3),
    SLOW_MO("SLOW-MO", 9f, 4)
}

enum class PlatformKind { SOLID, ICE, MOVING, FALLING, GATE }

data class BouncePlatform(
    val id: Int,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: PlatformKind = PlatformKind.SOLID,
    val moveDx: Float = 0f,
    val moveDy: Float = 0f,
    val moveSpeed: Float = 0f,
    val gateId: Int = -1
)

data class BounceSpring(val x: Float, val y: Float, val power: Float = 17.6f)
data class BounceSpike(val x: Float, val y: Float, val w: Float, val h: Float = 0.65f, val inverted: Boolean = false)
data class BounceRotatingHazard(val cx: Float, val cy: Float, val armLength: Float, val speedRad: Float)
data class BounceRing(val id: Int, val x: Float, val y: Float, val isSecret: Boolean = false)
data class BounceKey(val id: Int, val x: Float, val y: Float, val gateId: Int)
data class BounceSwitch(val id: Int, val x: Float, val y: Float, val gateId: Int)
data class BounceCheckpoint(val x: Float, val y: Float)
data class BounceWaterZone(val x: Float, val y: Float, val w: Float, val h: Float)
data class BounceGravityZone(val x: Float, val y: Float, val w: Float, val h: Float, val gravityScale: Float)

data class BounceLevelDef(
    val number: Int,
    val world: BounceWorld,
    val name: String,
    val worldWidth: Float,
    val worldHeight: Float,
    val spawnX: Float,
    val spawnY: Float,
    val exitX: Float,
    val exitY: Float,
    val parTimeSec: Float,
    val platforms: List<BouncePlatform>,
    val springs: List<BounceSpring> = emptyList(),
    val spikes: List<BounceSpike> = emptyList(),
    val rotatingHazards: List<BounceRotatingHazard> = emptyList(),
    val rings: List<BounceRing> = emptyList(),
    val keys: List<BounceKey> = emptyList(),
    val switches: List<BounceSwitch> = emptyList(),
    val checkpoints: List<BounceCheckpoint> = emptyList(),
    val waterZones: List<BounceWaterZone> = emptyList(),
    val gravityZones: List<BounceGravityZone> = emptyList()
) {
    val requiredRings: Int get() = rings.count { !it.isSecret }.coerceAtLeast(1)
}

data class BounceParticle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.5f,
    var radius: Float = 0.1f,
    var colorHex: Long = 0xFFFFD54F
)

enum class BounceState {
    PLAYING,
    PAUSED,
    LEVEL_COMPLETED,
    GAME_OVER
}

enum class BounceSoundEvent {
    JUMP,
    FALL,
    LAND,
    BOUNCE,
    HIT_OBSTACLE,
    COLLECT_RING,
    KEY_UNLOCK,
    SWITCH_UNLOCK,
    CHECKPOINT,
    DEATH,
    LEVEL_COMPLETE
}

data class BounceCompletionSummary(
    val levelNumber: Int,
    val stars: Int,
    val ringsCollected: Int,
    val totalRings: Int,
    val timeMs: Long,
    val deaths: Int
)

/**
 * Pure Kotlin classic Nokia Bounce-style side-view physics simulation.
 * World coordinates: X right, Y UP (ground baseline y = 0f, ball radius = 0.42f).
 */
class BounceGameEngine(val level: BounceLevelDef) {
    companion object {
        const val BALL_RADIUS = 0.42f
        const val GRAVITY = 28.0f
        const val JUMP_VY = 12.6f
        const val MAX_SPEED_X = 9.2f
        const val ACCEL_GROUND = 36.0f
        const val ACCEL_AIR = 21.0f
        const val PARTICLE_POOL_SIZE = 32
    }

    var ballX = level.spawnX
    var ballY = level.spawnY
    var vx = 0f
    var vy = 0f
    var rollAngle = 0f
    var squashX = 1f
    var squashY = 1f
    var grounded = false
    var inWater = false
    var coyoteTimer = 0f
    var jumpBufferTimer = 0f
    var doubleJumpReady = false

    var lives = 3
    var deaths = 0
    var elapsedSec = 0f
    var simTime = 0f
    var camX = level.spawnX
    var camY = level.spawnY

    var holdLeft = false
    var holdRight = false
    private var prevJumpHeld = false

    var checkpointX = level.spawnX
    var checkpointY = level.spawnY
    var activatedCheckpointIdx = -1

    val collectedRingIds = mutableSetOf<Int>()
    val collectedKeyIds = mutableSetOf<Int>()
    val pressedSwitchIds = mutableSetOf<Int>()
    val openGateIds = mutableSetOf<Int>()
    private val fallingStateMap = HashMap<Int, Float>() // platformId -> timer since touched (>0 shaking, >0.45 fallen)
    private val movingOffsets = HashMap<Int, Pair<Float, Float>>()

    var activeAbility: BounceAbility? = null
    var abilityTimer = 0f
    var shieldActive = false

    var gameOver = false
    var levelComplete: BounceCompletionSummary? = null
    var state: BounceState = BounceState.PLAYING
    var invulnTimer = 0f
    private var damagedThisStep = false
    private var fallSfxPlayed = false
    var springAnimTimer = 0f
    var onSoundEvent: ((BounceSoundEvent) -> Unit)? = null

    val particlePool = Array(PARTICLE_POOL_SIZE) { BounceParticle() }

    val requiredRingsCollected: Int
        get() = level.rings.count { !it.isSecret && it.id in collectedRingIds }
    val exitUnlocked: Boolean
        get() = requiredRingsCollected >= level.requiredRings

    fun activateAbility(ability: BounceAbility) {
        if (gameOver || levelComplete != null) return
        activeAbility = ability
        abilityTimer = ability.durationSec
        if (ability == BounceAbility.SHIELD) shieldActive = true
        if (ability == BounceAbility.DOUBLE_JUMP) doubleJumpReady = true
        spawnBurst(ballX, ballY, 0xFF80D8FF, 8)
    }

    fun triggerJumpPressed() {
        jumpBufferTimer = 0.14f
        if (!prevJumpHeld) {
            // Immediate jump attempt for instant responsiveness on taps & double-jump
            tryConsumeJump()
        }
        prevJumpHeld = true
    }

    fun releaseJump() {
        prevJumpHeld = false
    }

    fun resetFullLevel() {
        ballX = level.spawnX; ballY = level.spawnY
        vx = 0f; vy = 0f; rollAngle = 0f
        squashX = 1f; squashY = 1f
        grounded = false; inWater = false
        coyoteTimer = 0f; jumpBufferTimer = 0f
        checkpointX = level.spawnX; checkpointY = level.spawnY
        activatedCheckpointIdx = -1
        lives = 3; deaths = 0; elapsedSec = 0f; simTime = 0f
        collectedRingIds.clear(); collectedKeyIds.clear()
        pressedSwitchIds.clear(); openGateIds.clear()
        fallingStateMap.clear(); movingOffsets.clear()
        activeAbility = null; abilityTimer = 0f; shieldActive = false; doubleJumpReady = false
        invulnTimer = 0f; damagedThisStep = false; fallSfxPlayed = false
        gameOver = false; levelComplete = null
        state = BounceState.PLAYING
        camX = ballX; camY = ballY
        particlePool.forEach { it.active = false }
    }

    private fun respawnAtCheckpoint() {
        ballX = checkpointX
        ballY = checkpointY + 0.35f
        vx = 0f; vy = 0f
        squashX = 1f; squashY = 1f
        coyoteTimer = 0f; jumpBufferTimer = 0f
        invulnTimer = 1.45f
        fallSfxPlayed = false
        fallingStateMap.clear()
        spawnBurst(ballX, ballY, 0xFFFF5252, 12)
    }

    fun damageBall() {
        if (gameOver || levelComplete != null || damagedThisStep || invulnTimer > 0f) return
        damagedThisStep = true
        if (shieldActive) {
            shieldActive = false
            invulnTimer = 0.85f
            if (activeAbility == BounceAbility.SHIELD) { activeAbility = null; abilityTimer = 0f }
            vy = 10.5f
            vx = -vx * 0.4f
            onSoundEvent?.invoke(BounceSoundEvent.HIT_OBSTACLE)
            spawnBurst(ballX, ballY, 0xFF40C4FF, 12)
            return
        }
        deaths++
        lives = (lives - 1).coerceAtLeast(0)
        onSoundEvent?.invoke(BounceSoundEvent.DEATH)
        if (lives <= 0) {
            gameOver = true
            state = BounceState.GAME_OVER
            holdLeft = false; holdRight = false
            spawnBurst(ballX, ballY, 0xFFE53935, 16)
        } else {
            respawnAtCheckpoint()
        }
    }

    fun platformCurrentRect(p: BouncePlatform, t: Float = simTime): FloatArray {
        val (ox, oy) = if (p.kind == PlatformKind.MOVING) {
            val wave = sin(t * p.moveSpeed)
            (p.moveDx * wave) to (p.moveDy * wave)
        } else 0f to 0f
        val fallDrop = if (p.kind == PlatformKind.FALLING) {
            val ft = fallingStateMap[p.id] ?: -1f
            if (ft > 0.45f) (ft - 0.45f) * (ft - 0.45f) * 14f else 0f
        } else 0f
        return floatArrayOf(p.x + ox, p.y + oy - fallDrop, p.w, p.h)
    }

    fun isPlatformSolidNow(p: BouncePlatform): Boolean {
        if (p.kind == PlatformKind.GATE && p.gateId in openGateIds) return false
        if (p.kind == PlatformKind.FALLING) {
            val ft = fallingStateMap[p.id] ?: -1f
            if (ft > 0.60f) return false
        }
        return true
    }

    private fun tryConsumeJump(): Boolean {
        val superMult = if (activeAbility == BounceAbility.SUPER_BOUNCE) 1.38f else 1.0f
        if (grounded || coyoteTimer > 0f) {
            vy = JUMP_VY * superMult
            grounded = false
            coyoteTimer = 0f
            jumpBufferTimer = 0f
            squashX = 0.80f; squashY = 1.24f
            doubleJumpReady = activeAbility == BounceAbility.DOUBLE_JUMP
            fallSfxPlayed = false
            onSoundEvent?.invoke(BounceSoundEvent.JUMP)
            spawnBurst(ballX, ballY - BALL_RADIUS, 0xFFE0E0E0, 5)
            return true
        }
        if (inWater) {
            vy = JUMP_VY * 0.78f * superMult
            jumpBufferTimer = 0f
            squashX = 0.84f; squashY = 1.18f
            onSoundEvent?.invoke(BounceSoundEvent.JUMP)
            spawnBurst(ballX, ballY - BALL_RADIUS, 0xFF81D4FA, 6)
            return true
        }
        if (doubleJumpReady) {
            vy = JUMP_VY * 0.92f * superMult
            doubleJumpReady = false
            jumpBufferTimer = 0f
            squashX = 0.78f; squashY = 1.25f
            fallSfxPlayed = false
            onSoundEvent?.invoke(BounceSoundEvent.JUMP)
            spawnBurst(ballX, ballY - BALL_RADIUS, 0xFFFFD54F, 8)
            return true
        }
        return false
    }

    fun step(rawDt: Float) {
        if (gameOver || levelComplete != null || state == BounceState.PAUSED) {
            updateParticles(rawDt.coerceIn(0f, 0.05f))
            return
        }
        val dt = rawDt.coerceIn(0.001f, 0.035f)
        damagedThisStep = false
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        elapsedSec += dt
        val worldTimeScale = if (activeAbility == BounceAbility.SLOW_MO) 0.45f else 1.0f
        val prevSimTime = simTime
        val prevGrounded = grounded
        simTime += dt * worldTimeScale

        if (abilityTimer > 0f) {
            abilityTimer -= dt
            if (abilityTimer <= 0f) {
                if (activeAbility == BounceAbility.SHIELD) shieldActive = false
                activeAbility = null
                abilityTimer = 0f
            }
        }
        if (springAnimTimer > 0f) springAnimTimer = (springAnimTimer - dt).coerceAtLeast(0f)

        // Advance falling platform timers (respawn after 3.5s so players are never soft-locked)
        val keysCopy = fallingStateMap.keys.toList()
        for (id in keysCopy) {
            val nt = (fallingStateMap[id] ?: 0f) + dt
            if (nt > 3.6f) fallingStateMap.remove(id) else fallingStateMap[id] = nt
        }

        // Check water & special gravity zones
        val wasInWater = inWater
        inWater = level.waterZones.any { wz ->
            ballX in wz.x..(wz.x + wz.w) && ballY in wz.y..(wz.y + wz.h)
        }
        if (inWater && !wasInWater) spawnBurst(ballX, ballY, 0xFF4FC3F7, 10)
        val gravZoneScale = level.gravityZones.firstOrNull { gz ->
            ballX in gz.x..(gz.x + gz.w) && ballY in gz.y..(gz.y + gz.h)
        }?.gravityScale ?: 1f

        // Compute surface friction beneath ball
        var surfaceFriction = level.world.defaultFriction
        var carryingPlatformDx = 0f
        var carryingPlatformDy = 0f

        // Horizontal movement with momentum & air control
        val speedMult = if (activeAbility == BounceAbility.SPEED_BOOST) 1.52f else 1.0f
        val moveInput = (if (holdRight) 1f else 0f) - (if (holdLeft) 1f else 0f)
        val accel = if (grounded) ACCEL_GROUND else ACCEL_AIR
        if (moveInput != 0f) {
            vx += moveInput * accel * speedMult * dt
        } else {
            val drag = if (inWater) 4.2f else if (grounded) surfaceFriction else 1.4f
            vx *= exp(-drag * dt)
            if (abs(vx) < 0.08f) vx = 0f
        }
        val maxVx = MAX_SPEED_X * speedMult * (if (inWater) 0.72f else 1f)
        vx = vx.coerceIn(-maxVx, maxVx)

        // Gravity & water buoyancy
        val effGrav = GRAVITY * gravZoneScale * (if (inWater) 0.25f else 1.0f)
        vy -= effGrav * dt
        if (inWater) {
            vy += 4.6f * dt // gentle upward buoyancy
            vy = vy.coerceIn(-5.5f, 9.5f)
        } else {
            vy = vy.coerceAtLeast(-22f)
        }

        // Update jump buffer / coyote time
        if (jumpBufferTimer > 0f) {
            jumpBufferTimer -= dt
            tryConsumeJump()
        }
        if (grounded) coyoteTimer = 0.11f else coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)

        // Move ball X & Y with circle-vs-AABB resolution
        ballX += vx * dt
        ballY += vy * dt
        ballX = ballX.coerceIn(BALL_RADIUS, level.worldWidth - BALL_RADIUS)

        var nowGrounded = false
        for (p in level.platforms) {
            if (!isPlatformSolidNow(p)) continue
            val rect = platformCurrentRect(p, simTime)
            val rx = rect[0]; val ry = rect[1]; val rw = rect[2]; val rh = rect[3]
            val closestX = ballX.coerceIn(rx, rx + rw)
            val closestY = ballY.coerceIn(ry, ry + rh)
            val dx = ballX - closestX
            val dy = ballY - closestY
            val distSq = dx * dx + dy * dy
            if (distSq < BALL_RADIUS * BALL_RADIUS) {
                val dist = sqrt(distSq.coerceAtLeast(0.00001f))
                val nx = if (dist > 0.001f) dx / dist else 0f
                val ny = if (dist > 0.001f) dy / dist else 1f
                val overlap = BALL_RADIUS - dist
                ballX += nx * overlap
                ballY += ny * overlap
                if (ny > 0.6f && vy <= 0.1f) {
                    val impactVy = -vy
                    nowGrounded = true
                    surfaceFriction = if (p.kind == PlatformKind.ICE) 0.9f else level.world.defaultFriction
                    if (p.kind == PlatformKind.MOVING) {
                        val prevRect = platformCurrentRect(p, prevSimTime)
                        carryingPlatformDx = rect[0] - prevRect[0]
                        carryingPlatformDy = rect[1] - prevRect[1]
                    }
                    if (p.kind == PlatformKind.FALLING && !fallingStateMap.containsKey(p.id)) {
                        fallingStateMap[p.id] = 0.01f
                    }
                    // Classic Nokia Bounce elastic bounce on hard landings!
                    if (impactVy > 7.4f && !inWater) {
                        vy = impactVy * 0.34f
                        squashX = 1.24f; squashY = 0.78f
                        onSoundEvent?.invoke(BounceSoundEvent.BOUNCE)
                        spawnBurst(ballX, ballY - BALL_RADIUS, 0xFFD7CCC8, 4)
                    } else {
                        if (!prevGrounded && impactVy > 2.2f) {
                            onSoundEvent?.invoke(BounceSoundEvent.LAND)
                        }
                        vy = 0f
                    }
                    fallSfxPlayed = false
                    if (activeAbility == BounceAbility.DOUBLE_JUMP) doubleJumpReady = true
                } else if (ny < -0.6f && vy > 0f) {
                    vy = -vy * 0.2f
                } else if (abs(nx) > 0.6f) {
                    vx = -vx * 0.25f
                }
            }
        }
        ballX += carryingPlatformDx
        ballY += carryingPlatformDy
        grounded = nowGrounded
        if (!grounded && vy < -7.5f && !fallSfxPlayed && !inWater) {
            fallSfxPlayed = true
            onSoundEvent?.invoke(BounceSoundEvent.FALL)
        }

        // Apply slight surface friction if on ICE after resolving grounded
        if (grounded && moveInput == 0f && surfaceFriction < 2f) {
            vx *= exp(surfaceFriction * 0.3f * dt) // keeps sleek sliding glide
        }

        // Smooth rolling rotation & squash/stretch recovery
        rollAngle += (vx * dt) / BALL_RADIUS
        squashX += (1f - squashX) * (1f - exp(-12f * dt))
        squashY += (1f - squashY) * (1f - exp(-12f * dt))

        // Springs
        for (sp in level.springs) {
            if (abs(ballX - sp.x) < 0.72f && ballY - BALL_RADIUS <= sp.y + 0.42f && ballY >= sp.y - 0.1f && vy <= 3f) {
                val boost = if (activeAbility == BounceAbility.SUPER_BOUNCE) 1.22f else 1.0f
                vy = sp.power * boost
                grounded = false
                springAnimTimer = 0.28f
                squashX = 0.74f; squashY = 1.32f
                fallSfxPlayed = false
                onSoundEvent?.invoke(BounceSoundEvent.BOUNCE)
                spawnBurst(sp.x, sp.y + 0.2f, 0xFFFFEB3B, 9)
            }
        }

        // Spikes
        for (spk in level.spikes) {
            if (ballX + BALL_RADIUS * 0.7f > spk.x && ballX - BALL_RADIUS * 0.7f < spk.x + spk.w &&
                ballY + BALL_RADIUS * 0.7f > spk.y && ballY - BALL_RADIUS * 0.7f < spk.y + spk.h
            ) {
                damageBall()
                break
            }
        }

        // Rotating saw/bar hazards
        for (rh in level.rotatingHazards) {
            val angle = simTime * rh.speedRad
            val ex = rh.cx + cos(angle) * rh.armLength
            val ey = rh.cy + sin(angle) * rh.armLength
            val sx = rh.cx - cos(angle) * rh.armLength
            val sy = rh.cy - sin(angle) * rh.armLength
            if (pointToSegmentDist(ballX, ballY, sx, sy, ex, ey) < BALL_RADIUS + 0.16f) {
                damageBall()
                break
            }
        }

        // Collectible golden rings (magnet pulls nearby rings!)
        val magnetOn = activeAbility == BounceAbility.MAGNET
        for (ring in level.rings) {
            if (ring.id in collectedRingIds) continue
            val d = hypot(ballX - ring.x, ballY - ring.y)
            val pickupRadius = if (magnetOn) 3.4f else 0.95f
            if (d <= pickupRadius) {
                collectedRingIds.add(ring.id)
                onSoundEvent?.invoke(BounceSoundEvent.COLLECT_RING)
                spawnBurst(ring.x, ring.y, if (ring.isSecret) 0xFFEA80FC else 0xFFFFD700, 10)
            }
        }

        // Keys -> Unlock matching gates
        for (k in level.keys) {
            if (k.id in collectedKeyIds) continue
            if (hypot(ballX - k.x, ballY - k.y) <= 0.92f) {
                collectedKeyIds.add(k.id)
                openGateIds.add(k.gateId)
                onSoundEvent?.invoke(BounceSoundEvent.KEY_UNLOCK)
                spawnBurst(k.x, k.y, 0xFF69F0AE, 12)
            }
        }

        // Pressure Switches -> Toggle/open matching gates
        for (sw in level.switches) {
            if (sw.id in pressedSwitchIds) continue
            if (abs(ballX - sw.x) < 0.72f && abs(ballY - BALL_RADIUS - sw.y) < 0.45f) {
                pressedSwitchIds.add(sw.id)
                openGateIds.add(sw.gateId)
                onSoundEvent?.invoke(BounceSoundEvent.SWITCH_UNLOCK)
                spawnBurst(sw.x, sw.y + 0.1f, 0xFF40C4FF, 10)
            }
        }

        // Checkpoints
        level.checkpoints.forEachIndexed { idx, cp ->
            if (idx > activatedCheckpointIdx && abs(ballX - cp.x) < 0.9f && abs(ballY - cp.y) < 1.5f) {
                activatedCheckpointIdx = idx
                checkpointX = cp.x
                checkpointY = cp.y + 0.45f
                onSoundEvent?.invoke(BounceSoundEvent.CHECKPOINT)
                spawnBurst(cp.x, cp.y + 0.9f, 0xFF69F0AE, 10)
            }
        }

        // Pit fall death
        if (ballY < -4.5f) {
            damageBall()
        }

        // Exit gate completion check
        if (!gameOver && exitUnlocked && abs(ballX - level.exitX) < 1.05f && abs(ballY - level.exitY) < 1.45f) {
            val allRings = collectedRingIds.size == level.rings.size
            val stars = when {
                deaths == 0 && (allRings || elapsedSec <= level.parTimeSec) -> 3
                deaths <= 1 -> 2
                else -> 1
            }
            levelComplete = BounceCompletionSummary(
                levelNumber = level.number,
                stars = stars,
                ringsCollected = collectedRingIds.size,
                totalRings = level.rings.size,
                timeMs = (elapsedSec * 1000f).toLong(),
                deaths = deaths
            )
            state = BounceState.LEVEL_COMPLETED
            holdLeft = false; holdRight = false
            onSoundEvent?.invoke(BounceSoundEvent.LEVEL_COMPLETE)
            spawnBurst(level.exitX, level.exitY + 0.6f, 0xFFFFD700, 18)
        }

        // Smooth side-view camera following ball with gentle forward lead
        val targetCamX = (ballX + vx * 0.25f).coerceIn(4f, (level.worldWidth - 4f).coerceAtLeast(4f))
        val targetCamY = (ballY + 1.1f).coerceIn(1.2f, (level.worldHeight - 1f).coerceAtLeast(1.2f))
        val camLerp = 1f - exp(-7.5f * dt)
        camX += (targetCamX - camX) * camLerp
        camY += (targetCamY - camY) * camLerp

        updateParticles(dt)
    }

    private fun spawnBurst(x: Float, y: Float, colorHex: Long, count: Int) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val a = (spawned.toFloat() / count.coerceAtLeast(1)) * 2f * PI.toFloat()
                val spd = 2.2f + (spawned % 3) * 1.4f
                p.active = true; p.x = x; p.y = y
                p.vx = cos(a) * spd; p.vy = sin(a) * spd + 1.8f
                p.life = 0.45f; p.maxLife = 0.45f; p.radius = 0.11f; p.colorHex = colorHex
                spawned++
                if (spawned >= count) break
            }
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particlePool) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) { p.active = false; continue }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= 14f * dt
        }
    }

    private fun pointToSegmentDist(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1; val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 0.0001f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }
}
