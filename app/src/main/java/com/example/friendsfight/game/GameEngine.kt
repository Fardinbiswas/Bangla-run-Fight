package com.example.friendsfight.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.*
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

enum class MatchStatus {
    READY, FIGHTING, ROUND_OVER
}

data class HitEffect(
    val id: Long,
    val x: Float,
    val y: Float,
    val text: String,
    val color: Color = Color(0xFFFFD700),
    var alpha: Float = 1f,
    var scale: Float = 1f,
    val isBossImpact: Boolean = false,
)

class GameEngine(selectedVillain: Fighter, context: Context) {
    private val statsRepo = PlayerStatsRepository(context)
    val audioManager = AudioManager(context)

    private val arenaCenterX = 500f
    private val spawnOffset = 150f

    private val initialPlayer = statsRepo.createUpgradedPlayerFighter(arenaCenterX - spawnOffset)
    private val initialOpponent = selectedVillain.copy(
        x = arenaCenterX + spawnOffset,
        y = 0f,
        health = selectedVillain.maxHealth,
        maxHealth = selectedVillain.maxHealth,
        energy = 0f,
        state = FighterState.IDLE,
        facingRight = false,
        hasAppliedHitThisAttack = false,
        actionTimer = 0
    )

    var player by mutableStateOf(initialPlayer, referentialEqualityPolicy())
    var opponent by mutableStateOf(initialOpponent, referentialEqualityPolicy())

    // Frame tick for smooth 60/120Hz canvas animation
    var frameTick by mutableLongStateOf(0L)

    var matchStatus by mutableStateOf(MatchStatus.READY)
    var roundTimer by mutableIntStateOf(99)
    var roundMessage by mutableStateOf("READY?")
    var winnerText by mutableStateOf("")

    // Bengali Speech Overlay State
    var banglaAnnouncementText by mutableStateOf("")
    private var banglaTextTimer = 0f
    private var consecutivePunchHits = 0
    private var banglaSpeechCooldownTimer = 0f

    var isHoldingLeft by mutableStateOf(value = false)
    var isHoldingRight by mutableStateOf(value = false)
    var isHoldingBlock by mutableStateOf(value = false)

    var hitEffects by mutableStateOf(listOf<HitEffect>())
    var screenShakeAmount by mutableFloatStateOf(0f)
    private var nextEffectId = 0L

    private var timerJob: Job? = null
    private var aiDecisionTimer = 0f
    private var aiComboQueued = 0
    private var aiCounterPending = false
    private var playerActionAccum = 0f
    private var opponentActionAccum = 0f
    private var attackCooldownPlayer = 0f
    private var attackCooldownOpponent = 0f
    @Volatile var isPaused: Boolean = false
        private set

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            audioManager.pauseBackgroundMusic()
        } else if (matchStatus != MatchStatus.ROUND_OVER) {
            audioManager.startBackgroundMusic(AudioManager.AudioMode.FIGHTING)
        }
    }

    private fun announceBangla(text: String, duration: Float = 2.0f, cooldown: Float = 3.5f, force: Boolean = false) {
        if (!force && banglaSpeechCooldownTimer > 0f) return
        banglaAnnouncementText = text
        banglaTextTimer = duration
        banglaSpeechCooldownTimer = cooldown
        audioManager.speakBangla(text)
    }

    fun startMatch() {
        matchStatus = MatchStatus.READY
        roundTimer = 99
        roundMessage = "READY?"
        winnerText = ""

        player = initialPlayer.copy(
            health = initialPlayer.maxHealth,
            energy = 0f,
            x = arenaCenterX - spawnOffset,
            y = 0f,
            velocityX = 0f,
            velocityY = 0f,
            state = FighterState.IDLE,
            facingRight = true,
            actionTimer = 0,
            hasAppliedHitThisAttack = false
        )

        opponent = initialOpponent.copy(
            health = initialOpponent.maxHealth,
            energy = 0f,
            x = arenaCenterX + spawnOffset,
            y = 0f,
            velocityX = 0f,
            velocityY = 0f,
            state = FighterState.IDLE,
            facingRight = false,
            actionTimer = 0,
            hasAppliedHitThisAttack = false
        )

        isHoldingLeft = false
        isHoldingRight = false
        isHoldingBlock = false
        hitEffects = emptyList()
        screenShakeAmount = 0f
        aiDecisionTimer = 0f
        aiComboQueued = 0
        aiCounterPending = false
        playerActionAccum = 0f
        opponentActionAccum = 0f
        attackCooldownPlayer = 0f
        attackCooldownOpponent = 0f
        banglaAnnouncementText = ""
        banglaTextTimer = 0f
        consecutivePunchHits = 0
        banglaSpeechCooldownTimer = 0f
        isPaused = false
        frameTick++

        audioManager.startBackgroundMusic(AudioManager.AudioMode.FIGHTING)

        timerJob?.cancel()
        timerJob = CoroutineScope(Dispatchers.Default).launch {
            delay(1100.milliseconds)
            if (matchStatus == MatchStatus.READY && !isPaused) {
                matchStatus = MatchStatus.FIGHTING
                roundMessage = "FIGHT!"
                announceBangla("মার!", duration = 1.8f, cooldown = 3.0f, force = true)
                delay(750.milliseconds)
                if (roundMessage == "FIGHT!") {
                    roundMessage = ""
                }
            }

            while ((matchStatus == MatchStatus.FIGHTING) && (roundTimer > 0)) {
                delay(1000.milliseconds)
                if (matchStatus == MatchStatus.FIGHTING && !isPaused) {
                    roundTimer--
                    if (roundTimer in 1..10) {
                        roundMessage = roundTimer.toString()
                    } else if (roundTimer == 0) {
                        evaluateTimeout()
                    }
                }
            }
        }
    }

    fun updatePhysics(deltaTimeSeconds: Float = 1f / 60f) {
        if (isPaused) return
        val dt60 = (deltaTimeSeconds * 60f).coerceIn(0.25f, 2.5f)
        val dtReal = deltaTimeSeconds.coerceIn(0.001f, 0.05f)
        frameTick++

        if (screenShakeAmount > 0f) {
            screenShakeAmount = (screenShakeAmount - 1.35f * dt60).coerceAtLeast(0f)
        }

        if (banglaSpeechCooldownTimer > 0f) {
            banglaSpeechCooldownTimer = (banglaSpeechCooldownTimer - dtReal).coerceAtLeast(0f)
        }

        if (banglaTextTimer > 0f) {
            banglaTextTimer -= dtReal
            if (banglaTextTimer <= 0f) {
                banglaAnnouncementText = ""
            }
        }

        if (attackCooldownPlayer > 0f) attackCooldownPlayer = (attackCooldownPlayer - dt60).coerceAtLeast(0f)
        if (attackCooldownOpponent > 0f) attackCooldownOpponent = (attackCooldownOpponent - dt60).coerceAtLeast(0f)

        if (matchStatus != MatchStatus.FIGHTING && matchStatus != MatchStatus.READY) {
            updateHitEffects(dt60)
            return
        }

        if (matchStatus == MatchStatus.FIGHTING) {
            if (isHoldingBlock) {
                if (player.y == 0f && (player.state == FighterState.IDLE || player.state == FighterState.WALKING || player.state == FighterState.BLOCKING)) {
                    player.state = FighterState.BLOCKING
                    player.actionTimer = 3
                    player.velocityX *= 0.5f
                }
            } else {
                if (player.state == FighterState.BLOCKING) {
                    player.state = FighterState.IDLE
                    player.actionTimer = 0
                }
                if (isHoldingLeft) {
                    playerMoveLeft()
                } else if (isHoldingRight) {
                    playerMoveRight()
                } else if (player.state == FighterState.WALKING && player.y == 0f) {
                    player.state = FighterState.IDLE
                }
            }
        }

        if (player.state != FighterState.KO) {
            player.facingRight = player.x <= opponent.x
        }
        if (opponent.state != FighterState.KO) {
            opponent.facingRight = opponent.x <= player.x
        }

        playerActionAccum = updateFighterPhysics(player, dt60, playerActionAccum)
        opponentActionAccum = updateFighterPhysics(opponent, dt60, opponentActionAccum)

        player.x = player.x.coerceIn(75f, 925f)
        opponent.x = opponent.x.coerceIn(75f, 925f)

        // Prevent fighters from overlapping awkwardly
        val minSpacing = 92f
        val gap = player.x - opponent.x
        if (abs(gap) < minSpacing) {
            val push = (minSpacing - abs(gap)) * 0.5f
            if (player.x <= opponent.x) {
                player.x = (player.x - push).coerceIn(75f, 925f)
                opponent.x = (opponent.x + push).coerceIn(75f, 925f)
            } else {
                player.x = (player.x + push).coerceIn(75f, 925f)
                opponent.x = (opponent.x - push).coerceIn(75f, 925f)
            }
        }

        if (matchStatus == MatchStatus.FIGHTING) {
            updateAiBehavior(dt60)
            checkCombatCollisions()
        }

        updateHitEffects(dt60)
    }

    private fun updateHitEffects(dt60: Float) {
        if (hitEffects.isNotEmpty()) {
            hitEffects = hitEffects.mapNotNull { effect ->
                val nextAlpha = effect.alpha - 0.026f * dt60
                if (nextAlpha > 0f) {
                    effect.copy(
                        alpha = nextAlpha,
                        scale = effect.scale + 0.012f * dt60
                    )
                } else {
                    null
                }
            }
        }
    }

    private fun updateFighterPhysics(fighter: Fighter, dt60: Float, accumIn: Float): Float {
        if (fighter.y > 0f || fighter.velocityY > 0f) {
            fighter.velocityY -= 0.92f * dt60
            fighter.y += fighter.velocityY * dt60
            if (fighter.y <= 0f) {
                fighter.y = 0f
                fighter.velocityY = 0f
                audioManager.playSoundEffect("land")
                if (fighter.state == FighterState.JUMPING) {
                    fighter.state = FighterState.IDLE
                }
            }
        }

        fighter.x += fighter.velocityX * dt60
        fighter.velocityX *= 0.80f.pow(dt60)
        if (abs(fighter.velocityX) < 0.05f) {
            fighter.velocityX = 0f
            if (!fighter.isPlayer && fighter.state == FighterState.WALKING && fighter.y == 0f) {
                fighter.state = FighterState.IDLE
            }
        }

        var accum = accumIn
        if (fighter.actionTimer > 0) {
            accum += dt60
            val steps = accum.toInt()
            if (steps > 0) {
                accum -= steps
                fighter.actionTimer = (fighter.actionTimer - steps).coerceAtLeast(0)
                if (fighter.actionTimer == 0 && fighter.state != FighterState.KO && fighter.state != FighterState.VICTORY) {
                    fighter.state = if (fighter.y > 0f) FighterState.JUMPING else FighterState.IDLE
                }
            }
        } else {
            accum = 0f
        }
        return accum
    }

    private fun updateAiBehavior(dt60: Float) {
        if (opponent.state == FighterState.KO || opponent.state == FighterState.HURT || opponent.state == FighterState.VICTORY) {
            aiComboQueued = 0
            return
        }
        if (isAttackingState(opponent.state) && opponent.actionTimer > 2) return

        val dist = abs(player.x - opponent.x)
        val diff = opponent.aiDifficulty.coerceIn(0.15f, 1.0f)

        // Execute immediate counterattack after blocking or queued combo strike
        if (aiCounterPending && attackCooldownOpponent <= 0f && dist <= 165f) {
            aiCounterPending = false
            val counterMove = if (Random.nextFloat() < 0.55f) FighterState.HEAVY_KICK else FighterState.STRONG_PUNCH
            executeAttack(opponent, counterMove, getActionFrames(counterMove))
            return
        }

        if (aiComboQueued > 0 && attackCooldownOpponent <= 0f && dist <= 170f) {
            aiComboQueued--
            val nextMove = when (Random.nextInt(3)) {
                0 -> FighterState.KICKING
                1 -> FighterState.STRONG_PUNCH
                else -> FighterState.HEAVY_KICK
            }
            executeAttack(opponent, nextMove, getActionFrames(nextMove))
            return
        }

        aiDecisionTimer += dt60
        val decisionInterval = (24f - diff * 17f).coerceIn(5.5f, 24f)

        if (aiDecisionTimer >= decisionInterval) {
            aiDecisionTimer = 0f
            val rand = Random.nextFloat()

            // Defensive reaction scales smoothly from Beginner (~10%) to Extreme (~75%)
            val playerAttackingNear = isAttackingState(player.state) && dist < 185f
            if (playerAttackingNear && rand < diff * 0.72f && opponent.y == 0f) {
                if (player.state == FighterState.KICKING && rand < diff * 0.30f) {
                    opponent.velocityY = 16.5f
                    opponent.y = 1f
                    opponent.state = FighterState.JUMPING
                    audioManager.playSoundEffect("jump")
                } else {
                    opponent.state = FighterState.BLOCKING
                    opponent.actionTimer = (14 + (diff * 10).toInt())
                    opponent.velocityX = 0f
                }
                if (player.state == FighterState.STRONG_PUNCH || player.state == FighterState.SPECIAL) {
                    announceBangla("ব্লক কর!", duration = 1.6f, cooldown = 4.5f)
                }
                return
            }

            if (dist > 152f) {
                val moveSpeed = 3.8f + diff * 3.0f
                opponent.velocityX = if (opponent.x > player.x) -moveSpeed else moveSpeed
                if (opponent.y == 0f) opponent.state = FighterState.WALKING
            } else {
                opponent.velocityX = 0f
                if (attackCooldownOpponent > 0f) return

                // Beginner levels attack less frequently so player can learn controls comfortably
                if (rand > 0.38f + diff * 0.58f) {
                    opponent.state = FighterState.IDLE
                    return
                }

                // Queue combo chain on Normal+ difficulties
                if (rand < diff * 0.55f) {
                    aiComboQueued = if (diff > 0.80f) 2 else 1
                }

                when {
                    rand < 0.22f -> executeAttack(opponent, FighterState.PUNCHING, 14)
                    rand < 0.42f -> executeAttack(opponent, FighterState.KICKING, 18)
                    rand < 0.60f -> executeAttack(opponent, FighterState.STRONG_PUNCH, 18)
                    rand < 0.76f -> executeAttack(opponent, FighterState.HEAVY_KICK, 21)
                    rand < 0.88f && opponent.energy >= 50f -> executeAttack(opponent, FighterState.SPECIAL, 30, costEnergy = 50f)
                    rand < 0.94f && opponent.y == 0f -> {
                        opponent.state = FighterState.BLOCKING
                        opponent.actionTimer = 18
                    }
                    opponent.y == 0f -> {
                        opponent.velocityY = 16.5f
                        opponent.y = 1f
                        opponent.state = FighterState.JUMPING
                        opponent.velocityX = if (opponent.x < player.x) 5.5f else -5.5f
                        audioManager.playSoundEffect("jump")
                    }
                }
            }
        }
    }

    fun playerMoveLeft() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.state == FighterState.IDLE || player.state == FighterState.WALKING || player.state == FighterState.JUMPING) {
            val speedBonus = statsRepo.getSpeedLevel() * 0.45f
            player.velocityX = -(6.6f + speedBonus)
            if (player.y == 0f) player.state = FighterState.WALKING
        }
    }

    fun playerMoveRight() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.state == FighterState.IDLE || player.state == FighterState.WALKING || player.state == FighterState.JUMPING) {
            val speedBonus = statsRepo.getSpeedLevel() * 0.45f
            player.velocityX = 6.6f + speedBonus
            if (player.y == 0f) player.state = FighterState.WALKING
        }
    }

    fun playerJump() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.y == 0f && !isAttackingState(player.state)) {
            val jumpBoost = statsRepo.getSpeedLevel() * 0.35f
            player.velocityY = 17.5f + jumpBoost
            player.y = 1f
            player.state = FighterState.JUMPING
            audioManager.playSoundEffect("jump")
        }
    }

    fun playerDuck() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.y == 0f && !isAttackingState(player.state)) {
            player.state = FighterState.DUCKING
            player.actionTimer = 22
            player.velocityX = 0f
        }
    }

    fun playerPunch() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        executeAttack(player, FighterState.PUNCHING, 14)
    }

    fun playerStrongPunch() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        executeAttack(player, FighterState.STRONG_PUNCH, 18)
    }

    fun playerKick() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        executeAttack(player, FighterState.KICKING, 18)
    }

    fun playerHeavyKick() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        executeAttack(player, FighterState.HEAVY_KICK, 21)
    }

    fun playerBlock(isBlocking: Boolean) {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.y == 0f && !isAttackingState(player.state)) {
            player.state = if (isBlocking) FighterState.BLOCKING else FighterState.IDLE
            if (isBlocking) player.actionTimer = 30
        }
    }

    fun playerSpecial() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (isAttackingState(player.state)) return
        if (player.energy >= 50f) {
            executeAttack(player, FighterState.SPECIAL, 30, costEnergy = 50f)
        }
    }

    private fun executeAttack(attacker: Fighter, attackState: FighterState, frames: Int, costEnergy: Float = 0f) {
        if (costEnergy > 0f) {
            if (attacker.energy < costEnergy) return
        }

        val dir = if (attacker.facingRight) 1f else -1f
        val lunge = when (attackState) {
            FighterState.PUNCHING -> 3.5f * dir
            FighterState.STRONG_PUNCH -> 5.0f * dir
            FighterState.KICKING -> 4.5f * dir
            FighterState.HEAVY_KICK -> 5.6f * dir
            FighterState.SPECIAL -> 6.0f * dir
            else -> 0f
        }

        val updated = attacker.copy(
            energy = (attacker.energy - costEnergy).coerceIn(0f, attacker.maxEnergy),
            state = attackState,
            actionTimer = frames,
            hasAppliedHitThisAttack = false,
            velocityX = lunge
        )
        if (attacker.isPlayer) {
            player = updated
            attackCooldownPlayer = 6f
            if (attackState == FighterState.SPECIAL) {
                announceBangla("স্পেশাল অ্যাটাক!", duration = 2.0f, cooldown = 3.5f, force = true)
            } else if (attackState == FighterState.KICKING && banglaSpeechCooldownTimer <= 0f && Random.nextFloat() < 0.35f) {
                announceBangla("কিক মার!", duration = 1.5f, cooldown = 4.5f)
            }
        } else {
            opponent = updated
            attackCooldownOpponent = (13f - attacker.aiDifficulty * 6f).coerceIn(6f, 13f)
        }

        when (attackState) {
            FighterState.PUNCHING -> audioManager.playSoundEffect("punch")
            FighterState.KICKING, FighterState.HEAVY_KICK -> audioManager.playSoundEffect("kick")
            FighterState.STRONG_PUNCH -> audioManager.playSoundEffect("heavy")
            FighterState.SPECIAL -> audioManager.playSoundEffect("special")
            else -> {}
        }
    }

    private fun checkCombatCollisions() {
        val p = player
        val o = opponent

        if (isAttackingState(p.state) && !p.hasAppliedHitThisAttack) {
            val frames = getActionFrames(p.state)
            if (p.actionTimer in 3..(frames - 2)) {
                val dist = abs(p.x - o.x)
                val range = getAttackRange(p.state)
                val isFacing = if (p.facingRight) o.x >= p.x - 15f else o.x <= p.x + 15f
                if (dist <= range && isFacing) {
                    checkAndApplyHit(attacker = p, defender = o)
                }
            }
        }

        // Re-read current references in case KO happened
        val pNow = player
        val oNow = opponent
        if (matchStatus == MatchStatus.FIGHTING && isAttackingState(oNow.state) && !oNow.hasAppliedHitThisAttack) {
            val frames = getActionFrames(oNow.state)
            if (oNow.actionTimer in 3..(frames - 2)) {
                val dist = abs(pNow.x - oNow.x)
                val range = getAttackRange(oNow.state)
                val isFacing = if (oNow.facingRight) pNow.x >= oNow.x - 15f else pNow.x <= oNow.x + 15f
                if (dist <= range && isFacing) {
                    checkAndApplyHit(attacker = oNow, defender = pNow)
                }
            }
        }
    }

    private fun checkAndApplyHit(attacker: Fighter, defender: Fighter) {
        val markedAttacker = attacker.copy(hasAppliedHitThisAttack = true)

        if ((attacker.state == FighterState.PUNCHING || attacker.state == FighterState.STRONG_PUNCH) && defender.state == FighterState.DUCKING) {
            assignFighters(markedAttacker, defender)
            if (attacker.isPlayer) consecutivePunchHits = 0
            addHitEffect(defender.x, 150f, "DUCKED!", Color(0xFF00E5FF))
            return
        }

        if ((attacker.state == FighterState.KICKING || attacker.state == FighterState.HEAVY_KICK) &&
            (defender.state == FighterState.JUMPING || defender.y > 30f)) {
            assignFighters(markedAttacker, defender)
            if (attacker.isPlayer) consecutivePunchHits = 0
            addHitEffect(defender.x, 150f, "EVADED!", Color(0xFF69F0AE))
            return
        }

        if (defender.state == FighterState.BLOCKING) {
            if (attacker.isPlayer) consecutivePunchHits = 0
            val blockDamage = when (attacker.state) {
                FighterState.PUNCHING -> 1f
                FighterState.STRONG_PUNCH -> 2f
                FighterState.KICKING -> 2f
                FighterState.HEAVY_KICK -> 3f
                FighterState.SPECIAL -> if (attacker.id == "fardin") 6f else 5f
                else -> 0f
            }
            if (!defender.isPlayer && Random.nextFloat() < defender.aiDifficulty * 0.75f) {
                aiCounterPending = true
            }
            val newDefenderHp = (defender.health - blockDamage).coerceIn(0f, defender.maxHealth)
            val newAttackerEnergy = (markedAttacker.energy + 8f).coerceAtMost(markedAttacker.maxEnergy)
            val updatedAttacker = markedAttacker.copy(energy = newAttackerEnergy)
            val updatedDefender = defender.copy(
                health = newDefenderHp,
                velocityX = if (attacker.x < defender.x) 4f else -4f
            )
            assignFighters(updatedAttacker, updatedDefender)

            val blockLabel = if (blockDamage <= 0f) "BLOCKED!" else "BLOCKED -${blockDamage.toInt()}"
            addHitEffect(defender.x, 150f, blockLabel, Color(0xFF448AFF))
            audioManager.playSoundEffect("block")

            if (newDefenderHp <= 0f) {
                handleKo(updatedAttacker, updatedDefender)
            }
            return
        }

        // Authoritative balanced damage calculation (Normal Punch=5, Heavy Punch=9, Normal Kick=8, Heavy Kick=12, Special=20)
        val baseMoveDamage = when (attacker.state) {
            FighterState.PUNCHING -> CombatBalanceConfig.normalPunchDamage
            FighterState.STRONG_PUNCH -> CombatBalanceConfig.heavyPunchDamage
            FighterState.KICKING -> CombatBalanceConfig.normalKickDamage
            FighterState.HEAVY_KICK -> CombatBalanceConfig.heavyKickDamage
            FighterState.SPECIAL -> CombatBalanceConfig.specialAttackDamage
            else -> CombatBalanceConfig.normalPunchDamage
        }
        val specialMult = if (attacker.state == FighterState.SPECIAL) attacker.specialDamageMultiplier else 1.0f
        val playerSpecialUpgradeBoost = if (attacker.isPlayer && attacker.state == FighterState.SPECIAL) {
            1f + statsRepo.getSpecialLevel() * 0.05f
        } else {
            1f
        }
        val rawDamage = baseMoveDamage * (attacker.attackPower / 10f) * specialMult * playerSpecialUpgradeBoost
        val actualDamage = (rawDamage - defender.defense).coerceAtLeast(2f).roundToInt()

        // Consecutive punch & skill reaction Bengali fighting announcements
        if (attacker.isPlayer) {
            if (attacker.state == FighterState.PUNCHING || attacker.state == FighterState.STRONG_PUNCH) {
                consecutivePunchHits++
                if (consecutivePunchHits >= 2 && banglaSpeechCooldownTimer <= 0f) {
                    announceBangla("আরও জোরে মার!", duration = 2.0f, cooldown = 4.5f)
                    consecutivePunchHits = 0
                } else if (attacker.state == FighterState.STRONG_PUNCH && banglaSpeechCooldownTimer <= 0f) {
                    announceBangla("দারুণ চাল!", duration = 1.8f, cooldown = 4.2f)
                }
            } else if (attacker.state == FighterState.KICKING && banglaSpeechCooldownTimer <= 0f) {
                announceBangla("দারুণ চাল!", duration = 1.8f, cooldown = 4.2f)
                consecutivePunchHits = 0
            } else {
                consecutivePunchHits = 0
            }
        } else {
            consecutivePunchHits = 0
            if (defender.currentHealth < defender.maxHealth * 0.45f && banglaSpeechCooldownTimer <= 0f) {
                announceBangla("ব্লক কর!", duration = 1.6f, cooldown = 5.0f)
            }
        }

        // Single authoritative HP update & clamp
        val newDefenderHp = (defender.health - actualDamage.toFloat()).coerceIn(0f, defender.maxHealth)
        val energyGain = if (attacker.isPlayer) 16f + statsRepo.getSpecialLevel() * 2f else 18f
        val newAttackerEnergy = (markedAttacker.energy + energyGain).coerceAtMost(markedAttacker.maxEnergy)

        val knockback = when (attacker.state) {
            FighterState.SPECIAL -> 16f
            FighterState.STRONG_PUNCH -> 13f
            FighterState.KICKING -> 11f
            else -> 8f
        }
        val updatedAttacker = markedAttacker.copy(energy = newAttackerEnergy)
        val updatedDefender = defender.copy(
            health = newDefenderHp,
            state = if (newDefenderHp <= 0f) FighterState.KO else FighterState.HURT,
            actionTimer = if (newDefenderHp <= 0f) 0 else 13,
            velocityX = if (attacker.x < defender.x) knockback else -knockback
        )
        assignFighters(updatedAttacker, updatedDefender)

        val isBossMove = attacker.id == "fardin" && (attacker.state == FighterState.SPECIAL || attacker.state == FighterState.STRONG_PUNCH)
        screenShakeAmount = when {
            isBossMove -> 18f
            attacker.state == FighterState.SPECIAL || attacker.state == FighterState.STRONG_PUNCH || attacker.state == FighterState.KICKING -> 13f
            else -> 7f
        }

        audioManager.playSoundEffect("hit")

        addHitEffect(
            x = defender.x,
            y = 175f,
            text = "-$actualDamage",
            color = when {
                isBossMove -> Color(0xFFFFD700)
                attacker.state == FighterState.SPECIAL -> Color(0xFFFFD700)
                else -> Color(0xFFFF5252)
            },
            isBossImpact = isBossMove
        )

        if (newDefenderHp <= 0f) {
            handleKo(updatedAttacker, updatedDefender)
        }
    }

    private fun assignFighters(attacker: Fighter, defender: Fighter) {
        if (attacker.isPlayer) {
            player = attacker
            opponent = defender
        } else {
            opponent = attacker
            player = defender
        }
    }

    private fun handleKo(winner: Fighter, loser: Fighter) {
        val koLoser = loser.copy(health = 0f, state = FighterState.KO, actionTimer = 0)
        val victoryWinner = winner.copy(state = FighterState.VICTORY, actionTimer = 0, velocityX = 0f)
        assignFighters(victoryWinner, koLoser)

        matchStatus = MatchStatus.ROUND_OVER
        audioManager.playSoundEffect("ko")
        if (koLoser.isPlayer) {
            winnerText = "${opponent.name} WINS!"
            roundMessage = "K.O. / DEFEAT"
        } else {
            winnerText = "${player.name.uppercase()} WINS!"
            roundMessage = "K.O. / VICTORY"
            announceBangla("জিতে গেছিস!", duration = 2.4f, cooldown = 2.0f, force = true)
        }
    }

    private fun isAttackingState(state: FighterState): Boolean {
        return state == FighterState.PUNCHING || state == FighterState.STRONG_PUNCH ||
            state == FighterState.KICKING || state == FighterState.HEAVY_KICK || state == FighterState.SPECIAL
    }

    private fun getActionFrames(state: FighterState): Int {
        return when (state) {
            FighterState.PUNCHING -> 14
            FighterState.STRONG_PUNCH -> 18
            FighterState.KICKING -> 18
            FighterState.HEAVY_KICK -> 21
            FighterState.SPECIAL -> 30
            else -> 10
        }
    }

    private fun getAttackRange(state: FighterState): Float {
        return when (state) {
            FighterState.PUNCHING -> 135f
            FighterState.STRONG_PUNCH -> 145f
            FighterState.KICKING -> 165f
            FighterState.HEAVY_KICK -> 175f
            FighterState.SPECIAL -> 235f
            else -> 100f
        }
    }

    private fun evaluateTimeout() {
        matchStatus = MatchStatus.ROUND_OVER
        audioManager.playSoundEffect("ko")
        if (player.health > opponent.health) {
            winnerText = "${player.name.uppercase()} WINS BY TIMEOUT!"
            roundMessage = "VICTORY!"
            player = player.copy(state = FighterState.VICTORY)
        } else if (opponent.health > player.health) {
            winnerText = "${opponent.name} WINS BY TIMEOUT!"
            roundMessage = "DEFEAT"
            opponent = opponent.copy(state = FighterState.VICTORY)
        } else {
            winnerText = "DRAW!"
            roundMessage = "DRAW"
        }
    }

    private fun addHitEffect(x: Float, y: Float, text: String, color: Color, isBossImpact: Boolean = false) {
        hitEffects += HitEffect(nextEffectId++, x, y, text, color, isBossImpact = isBossImpact)
    }

    fun stopGame() {
        timerJob?.cancel()
        audioManager.stopBackgroundMusic()
    }
}
