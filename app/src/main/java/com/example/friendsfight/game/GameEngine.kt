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

enum class AiCombatState {
    IDLE,
    APPROACH,
    ATTACK,
    BLOCK,
    DODGE,
    JUMP_ESCAPE,
    COUNTERATTACK,
    STAGGER,
    KNOCKDOWN,
    RECOVERY,
    REPOSITION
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

class GameEngine(
    selectedVillain: Fighter,
    context: Context,
    val arenaTheme: ArenaTheme = ArenaTheme.CITY_ARENA,
    val locationNameBn: String = BanglaLocationCatalog.fightLocationForLevel(1)
) {
    private val statsRepo = PlayerStatsRepository(context)
    val playerOutfit: CharacterOutfit = CustomizationRepository(context).getOutfit()
    val audioManager = AudioManager(context)
    @Volatile var crowdExcitement: Float = 0.15f

    private val arenaCenterX = 500f
    private val spawnOffset = 150f
    private val arenaMinX = 75f
    private val arenaMaxX = 925f
    private val cornerZoneWidth = 135f
    val heroSpawnX: Float get() = arenaCenterX - spawnOffset   // STRICT LEFT = 350f
    val enemySpawnX: Float get() = arenaCenterX + spawnOffset  // STRICT RIGHT = 650f

    private val initialPlayer = CustomizationRepository.applyOutfitToFighter(
        statsRepo.createUpgradedPlayerFighter(heroSpawnX),
        playerOutfit
    ).copy(
        facingRight = true
    )
    private val initialOpponent = selectedVillain.copy(
        x = enemySpawnX,
        y = 0f,
        health = selectedVillain.maxHealth,
        maxHealth = selectedVillain.maxHealth,
        energy = 0f,
        state = FighterState.IDLE,
        facingRight = false,
        hasAppliedHitThisAttack = false,
        actionTimer = 0
    )

    val playerSkillSet: CharacterSkillSet = CharacterSkillRegistry.forFighter(initialPlayer)
    val opponentSkillSet: CharacterSkillSet = CharacterSkillRegistry.forFighter(initialOpponent)
    val opponentCombatStyle: EnemyCombatStyle = EnemyCombatProfile.styleFor(initialOpponent)
    var currentAiState: AiCombatState = AiCombatState.IDLE
    private var opponentJumpOverActive = false
    private var opponentJumpOverDir = -1f
    private var opponentJumpOverCooldown = 0f
    private var opponentJumpOverFollowUp = false
    private var opponentWeaponVoiceCooldown = 0f
    private var aiRepositionTimer = 0f
    private var aiPostRecoveryGuardTimer = 0f
    private var playerRecentPunchCount = 0
    private var playerRecentPunchWindow = 0f
    // Realistic balance, stamina, anti-stunlock hit streak & knockdown recovery with i-frames
    var playerBalance: Float = 100f
    var opponentBalance: Float = 100f
    var playerStamina: Float = 100f
    var opponentStamina: Float = 100f
    private var opponentHitStreak = 0
    private var playerHitStreak = 0
    private var opponentHitStreakTimer = 0f
    private var playerHitStreakTimer = 0f
    var opponentKnockedDown = false
    var playerKnockedDown = false
    @Volatile var knifeBloodBurstTimer: Float = 0f
    @Volatile var knifeBloodX: Float = 0f
    @Volatile var knifeBloodY: Float = 1.2f

    var player by mutableStateOf(initialPlayer, referentialEqualityPolicy())
    var opponent by mutableStateOf(initialOpponent, referentialEqualityPolicy())

    // Frame tick for smooth 60/120Hz canvas animation
    var frameTick by mutableLongStateOf(0L)

    var matchStatus by mutableStateOf(MatchStatus.READY)
    var roundTimer by mutableIntStateOf(99)
    var roundMessage by mutableStateOf("READY?")
    var winnerText by mutableStateOf("")

    // Event-Driven Bengali Voice State (NO spam on ordinary hits!)
    var banglaAnnouncementText by mutableStateOf("")
    private var banglaTextTimer = 0f
    private var banglaSpeechCooldownTimer = 0f
    private var firstImpressiveHitAnnounced = false
    private var lastSpokenPhrase = ""
    private var superPunchVoiceCooldown = 0f

    var isHoldingLeft by mutableStateOf(value = false)
    var isHoldingRight by mutableStateOf(value = false)
    var isHoldingBlock by mutableStateOf(value = false)
    @Volatile var analogMoveX: Float = 0f

    var hitEffects by mutableStateOf(listOf<HitEffect>())
    var screenShakeAmount by mutableFloatStateOf(0f)
    var playerComboCount by mutableIntStateOf(0)
    var bossPhase by mutableIntStateOf(1)
    @Volatile var hitstopTimer: Float = 0f
    @Volatile var cameraZoomPulse: Float = 0f
    @Volatile var impactRingTimer: Float = 0f
    @Volatile var impactRingWorldX: Float = 0f
    @Volatile var impactRingColorRgb: Int = 0xFFFFD700.toInt()
    val playerCounterReady: Boolean get() = playerCounterWindowTimer > 0f
    val playerBalanceRatio: Float get() = (playerBalance / 100f).coerceIn(0f, 1f)
    val opponentBalanceRatio: Float get() = (opponentBalance / 100f).coerceIn(0f, 1f)
    val playerStaminaRatio: Float get() = (playerStamina / 100f).coerceIn(0f, 1f)
    val opponentStaminaRatio: Float get() = (opponentStamina / 100f).coerceIn(0f, 1f)
    private var nextEffectId = 0L

    private var timerJob: Job? = null
    private var aiDecisionTimer = 0f
    private var aiComboQueued = 0
    private var aiCounterPending = false
    private var playerActionAccum = 0f
    private var opponentActionAccum = 0f
    private var attackCooldownPlayer = 0f
    private var attackCooldownOpponent = 0f
    private var playerPunchChainStep = 0
    private var playerKickChainStep = 0
    private var playerComboChainTimer = 0f
    private var playerCounterWindowTimer = 0f
    private var playerDodgeCooldown = 0f
    var playerSpecialCooldown by mutableFloatStateOf(0f)
    var playerUltimateCooldown by mutableFloatStateOf(0f)
    private var opponentSpecialCooldown = 0f
    private var playerActiveSkillIsUltimate = false
    private var opponentActiveSkillIsUltimate = false
    private var announcedFinishHim = false
    @Volatile var isPaused: Boolean = false
        private set

    private val battleMusicMode: AudioManager.AudioMode
        get() = if (initialOpponent.isBoss) AudioManager.AudioMode.BOSS_FIGHT else AudioManager.AudioMode.FIGHTING

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            audioManager.pauseBackgroundMusic()
        } else if (matchStatus != MatchStatus.ROUND_OVER) {
            audioManager.startBackgroundMusic(battleMusicMode)
        }
    }

    private fun announceBangla(text: String, duration: Float = 2.0f, cooldown: Float = 4.5f, force: Boolean = false) {
        if (!AudioManager.isAllowedVoiceDialogue(text)) return
        if (!force && (banglaSpeechCooldownTimer > 0f || text == lastSpokenPhrase)) return
        lastSpokenPhrase = text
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
            x = heroSpawnX,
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
            x = enemySpawnX,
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
        analogMoveX = 0f
        hitEffects = emptyList()
        screenShakeAmount = 0f
        hitstopTimer = 0f
        cameraZoomPulse = 0f
        impactRingTimer = 0f
        playerComboCount = 0
        bossPhase = 1
        aiDecisionTimer = 0f
        aiComboQueued = 0
        aiCounterPending = false
        currentAiState = AiCombatState.IDLE
        opponentJumpOverActive = false
        opponentJumpOverDir = -1f
        opponentJumpOverCooldown = 2.2f
        opponentJumpOverFollowUp = false
        opponentWeaponVoiceCooldown = 0f
        aiRepositionTimer = 0f
        aiPostRecoveryGuardTimer = 0f
        playerRecentPunchCount = 0
        playerRecentPunchWindow = 0f
        playerBalance = 100f
        opponentBalance = 100f
        playerStamina = 100f
        opponentStamina = 100f
        opponentHitStreak = 0
        playerHitStreak = 0
        opponentHitStreakTimer = 0f
        playerHitStreakTimer = 0f
        opponentKnockedDown = false
        playerKnockedDown = false
        knifeBloodBurstTimer = 0f
        playerActionAccum = 0f
        opponentActionAccum = 0f
        attackCooldownPlayer = 0f
        attackCooldownOpponent = 0f
        playerPunchChainStep = 0
        playerKickChainStep = 0
        playerComboChainTimer = 0f
        playerCounterWindowTimer = 0f
        playerDodgeCooldown = 0f
        playerSpecialCooldown = 0f
        playerUltimateCooldown = 0f
        opponentSpecialCooldown = 0f
        playerActiveSkillIsUltimate = false
        opponentActiveSkillIsUltimate = false
        announcedFinishHim = false
        firstImpressiveHitAnnounced = false
        lastSpokenPhrase = ""
        superPunchVoiceCooldown = 0f
        banglaAnnouncementText = ""
        banglaTextTimer = 0f
        banglaSpeechCooldownTimer = 0f
        isPaused = false
        frameTick++

        audioManager.startBackgroundMusic(battleMusicMode)
        audioManager.startAmbientSound(arenaTheme.name)
        if (initialOpponent.isBoss) {
            audioManager.playSoundEffect(if (initialOpponent.species == EnemySpecies.CREATURE) "roar" else "boss_intro")
            announceBangla("সাবধান! বস চলে এসেছে!", duration = 2.2f, cooldown = 4.5f, force = true)
        }

        timerJob?.cancel()
        timerJob = CoroutineScope(Dispatchers.Default).launch {
            delay(1100.milliseconds)
            if (matchStatus == MatchStatus.READY && !isPaused) {
                matchStatus = MatchStatus.FIGHTING
                roundMessage = "FIGHT!"
                if (!initialOpponent.isBoss) {
                    // Subtle match start cue without repeating during combat
                    announceBangla("মার! আরও জোরে মার!", duration = 1.6f, cooldown = 5.0f, force = true)
                }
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
        if (cameraZoomPulse > 0f) {
            cameraZoomPulse = (cameraZoomPulse - 2.6f * dtReal).coerceAtLeast(0f)
        }
        if (impactRingTimer > 0f) {
            impactRingTimer = (impactRingTimer - dtReal).coerceAtLeast(0f)
        }
        // Arcade Hitstop (impact freeze-frames): keeps shake/VFX alive while briefly freezing fighter poses
        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dtReal).coerceAtLeast(0f)
            return
        }
        if (crowdExcitement > 0.12f) {
            crowdExcitement = (crowdExcitement - 0.36f * dtReal).coerceAtLeast(0.12f)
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
        if (playerComboChainTimer > 0f) {
            playerComboChainTimer = (playerComboChainTimer - dtReal).coerceAtLeast(0f)
            if (playerComboChainTimer <= 0f) {
                playerPunchChainStep = 0
                playerKickChainStep = 0
            }
        }
        if (playerCounterWindowTimer > 0f) playerCounterWindowTimer = (playerCounterWindowTimer - dtReal).coerceAtLeast(0f)
        if (playerDodgeCooldown > 0f) playerDodgeCooldown = (playerDodgeCooldown - dtReal).coerceAtLeast(0f)
        if (playerSpecialCooldown > 0f) playerSpecialCooldown = (playerSpecialCooldown - dtReal).coerceAtLeast(0f)
        if (playerUltimateCooldown > 0f) playerUltimateCooldown = (playerUltimateCooldown - dtReal).coerceAtLeast(0f)
        if (opponentSpecialCooldown > 0f) opponentSpecialCooldown = (opponentSpecialCooldown - dtReal).coerceAtLeast(0f)
        if (superPunchVoiceCooldown > 0f) superPunchVoiceCooldown = (superPunchVoiceCooldown - dtReal).coerceAtLeast(0f)
        if (opponentJumpOverCooldown > 0f) opponentJumpOverCooldown = (opponentJumpOverCooldown - dtReal).coerceAtLeast(0f)
        if (opponentWeaponVoiceCooldown > 0f) opponentWeaponVoiceCooldown = (opponentWeaponVoiceCooldown - dtReal).coerceAtLeast(0f)
        if (knifeBloodBurstTimer > 0f) knifeBloodBurstTimer = (knifeBloodBurstTimer - dtReal).coerceAtLeast(0f)
        if (opponentHitStreakTimer > 0f) {
            opponentHitStreakTimer -= dtReal
            if (opponentHitStreakTimer <= 0f) opponentHitStreak = 0
        }
        if (playerHitStreakTimer > 0f) {
            playerHitStreakTimer -= dtReal
            if (playerHitStreakTimer <= 0f) playerHitStreak = 0
        }
        if (aiRepositionTimer > 0f) aiRepositionTimer = (aiRepositionTimer - dtReal).coerceAtLeast(0f)
        if (aiPostRecoveryGuardTimer > 0f) aiPostRecoveryGuardTimer = (aiPostRecoveryGuardTimer - dtReal).coerceAtLeast(0f)
        if (playerRecentPunchWindow > 0f) {
            playerRecentPunchWindow -= dtReal
            if (playerRecentPunchWindow <= 0f) playerRecentPunchCount = 0
        }
        if (playerBalance < 100f && player.state != FighterState.HURT && player.state != FighterState.STAGGERED) {
            playerBalance = (playerBalance + 12f * dtReal).coerceAtMost(100f)
        }
        if (opponentBalance < 100f && opponent.state != FighterState.HURT && opponent.state != FighterState.STAGGERED) {
            opponentBalance = (opponentBalance + 14f * dtReal).coerceAtMost(100f)
        }
        // Stamina recovery when not actively attacking
        if (!isAttackingState(player.state)) {
            playerStamina = (playerStamina + 26f * dtReal).coerceAtMost(100f)
        }
        if (!isAttackingState(opponent.state)) {
            opponentStamina = (opponentStamina + 28f * dtReal).coerceAtMost(100f)
        }

        // Passive Energy Recovery (unique per character + upgrade)
        if (matchStatus == MatchStatus.FIGHTING) {
            val pRec = (playerSkillSet.energyRecoveryPerSec + statsRepo.getEnergyRecoveryLevel() * 0.6f) * dtReal
            if (player.energy < player.maxEnergy) {
                player = player.copy(energy = (player.energy + pRec).coerceAtMost(player.maxEnergy))
            }
            val oRec = opponentSkillSet.energyRecoveryPerSec * dtReal
            if (opponent.energy < opponent.maxEnergy) {
                opponent = opponent.copy(energy = (opponent.energy + oRec).coerceAtMost(opponent.maxEnergy))
            }
        }

        // Check Boss Phase transitions as Boss HP decreases
        if (opponent.isBoss && matchStatus == MatchStatus.FIGHTING) {
            val hpRatio = opponent.currentHealth / opponent.maxHealth.coerceAtLeast(1f)
            if (bossPhase == 1 && hpRatio <= 0.65f) {
                bossPhase = 2
                opponent = opponent.copy(energy = (opponent.energy + 35f).coerceAtMost(opponent.maxEnergy))
                audioManager.playSoundEffect(if (opponent.species == EnemySpecies.CREATURE) "roar" else "boss_intro")
                announceBangla("সাবধান! শত্রু আক্রমণ করছে!", duration = 1.9f, cooldown = 3.5f, force = true)
            } else if (bossPhase == 2 && hpRatio <= 0.30f) {
                bossPhase = 3
                opponent = opponent.copy(energy = opponent.maxEnergy)
                audioManager.playSoundEffect(if (opponent.species == EnemySpecies.CREATURE) "roar" else "boss_intro")
                announceBangla("আরও জোরে আক্রমণ কর!", duration = 2.2f, cooldown = 3.0f, force = true)
            }
        }
        if (!announcedFinishHim && matchStatus == MatchStatus.FIGHTING && opponent.currentHealth > 0f && opponent.currentHealth <= opponent.maxHealth * 0.20f) {
            announcedFinishHim = true
            announceBangla("শত্রুকে শেষ করে দাও!", duration = 2.0f, cooldown = 3.2f, force = true)
        }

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
                if (isHoldingLeft || analogMoveX < -0.18f) {
                    val mag = if (isHoldingLeft) 1f else (-analogMoveX).coerceIn(0.25f, 1f)
                    playerMoveLeft(mag)
                } else if (isHoldingRight || analogMoveX > 0.18f) {
                    val mag = if (isHoldingRight) 1f else analogMoveX.coerceIn(0.25f, 1f)
                    playerMoveRight(mag)
                } else if (player.state == FighterState.WALKING && player.y == 0f) {
                    player.state = FighterState.IDLE
                }
            }
        }

        if (player.state != FighterState.KO) {
            player.facingRight = if (player.x == opponent.x) true else player.x < opponent.x
        }
        if (opponent.state != FighterState.KO) {
            opponent.facingRight = if (opponent.x == player.x) false else opponent.x < player.x
        }

        playerActionAccum = updateFighterPhysics(player, dt60, playerActionAccum)
        opponentActionAccum = updateFighterPhysics(opponent, dt60, opponentActionAccum)

        player.x = player.x.coerceIn(arenaMinX, arenaMaxX)
        opponent.x = opponent.x.coerceIn(arenaMinX, arenaMaxX)

        // Prevent fighters from overlapping awkwardly (SKIP lateral push while enemy is actively jumping OVER player!)
        val airborneClearance = (opponentJumpOverActive && opponent.y > 55f) || (player.y > 85f && opponent.y < 10f)
        val minSpacing = 92f
        val gap = player.x - opponent.x
        if (!airborneClearance && abs(gap) < minSpacing) {
            val push = (minSpacing - abs(gap)) * 0.5f
            if (player.x <= opponent.x) {
                player.x = (player.x - push).coerceIn(arenaMinX, arenaMaxX)
                opponent.x = (opponent.x + push).coerceIn(arenaMinX, arenaMaxX)
            } else {
                player.x = (player.x + push).coerceIn(arenaMinX, arenaMaxX)
                opponent.x = (opponent.x - push).coerceIn(arenaMinX, arenaMaxX)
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
                if (!fighter.isPlayer && opponentJumpOverActive) {
                    opponentJumpOverActive = false
                    opponentJumpOverFollowUp = true
                    // Flip immediately to face hero from the opposite side
                    fighter.facingRight = fighter.x <= player.x
                }
            }
        }

        fighter.x += fighter.velocityX * dt60
        // Keep steady forward arc speed while mid-air jumping over player so enemy cleanly clears hero
        val drag = if (!fighter.isPlayer && opponentJumpOverActive && fighter.y > 0f) 0.96f else 0.80f
        fighter.velocityX *= drag.pow(dt60)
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
                    if (fighter.state == FighterState.STAGGERED) {
                        fighter.state = FighterState.RECOVERING
                        fighter.actionTimer = 16
                        if (fighter.isPlayer) {
                            playerKnockedDown = false
                            playerBalance = 100f
                            playerHitStreak = 0
                        } else {
                            opponentKnockedDown = false
                            opponentBalance = 100f
                            opponentHitStreak = 0
                        }
                    } else if (fighter.state == FighterState.RECOVERING) {
                        // Brief escape hop toward arena center after standing up so nobody stays trapped in a corner!
                        val centerDir = if (fighter.x < arenaCenterX) 1f else -1f
                        val awayDir = if (fighter.isPlayer) {
                            if (isNearCorner(fighter.x)) centerDir else if (player.x <= opponent.x) -1f else 1f
                        } else {
                            if (isNearCorner(fighter.x)) centerDir else if (opponent.x >= player.x) 1f else -1f
                        }
                        fighter.velocityX = awayDir * 9.8f
                        fighter.state = FighterState.IDLE
                        if (!fighter.isPlayer) {
                            aiPostRecoveryGuardTimer = 0.45f
                            aiRepositionTimer = 0.60f
                            currentAiState = AiCombatState.REPOSITION
                        }
                    } else {
                        fighter.state = if (fighter.y > 0f) FighterState.JUMPING else FighterState.IDLE
                    }
                }
            }
        } else {
            accum = 0f
        }
        return accum
    }

    private fun isNearCorner(x: Float): Boolean =
        x <= arenaMinX + cornerZoneWidth || x >= arenaMaxX - cornerZoneWidth

    private fun updateAiBehavior(dt60: Float) {
        if (opponent.state == FighterState.KO || opponent.state == FighterState.VICTORY) {
            aiComboQueued = 0
            currentAiState = AiCombatState.IDLE
            return
        }
        if (opponent.state == FighterState.HURT) {
            aiComboQueued = 0
            currentAiState = AiCombatState.STAGGER
            return
        }
        if (opponent.state == FighterState.STAGGERED) {
            aiComboQueued = 0
            currentAiState = if (opponentKnockedDown) AiCombatState.KNOCKDOWN else AiCombatState.STAGGER
            return
        }
        if (opponent.state == FighterState.RECOVERING) {
            aiComboQueued = 0
            currentAiState = AiCombatState.RECOVERY
            return
        }
        if (isAttackingState(opponent.state) && opponent.actionTimer > 2) {
            currentAiState = AiCombatState.ATTACK
            return
        }

        val dist = abs(player.x - opponent.x)
        val inCorner = isNearCorner(opponent.x)
        val phaseBonus = if (opponent.isBoss) (bossPhase - 1) * 0.08f else 0f
        val diff = (opponent.aiDifficulty + phaseBonus).coerceIn(0.22f, 1.0f)
        val style = opponentCombatStyle
        val hasWeapon = !opponent.equippedWeaponId.isNullOrBlank()
        val engageRange = when {
            opponent.species == EnemySpecies.CREATURE -> 172f
            hasWeapon -> style.preferredRange
            else -> style.preferredRange.coerceAtMost(162f)
        }

        // Continue active jump-over side-switch cleanly without cutting off mid-air arc
        if (opponentJumpOverActive && opponent.y > 0f) {
            currentAiState = AiCombatState.JUMP_ESCAPE
            return
        }

        // Anti-corner-lock immediate escape: NEVER stay trapped getting punched in a corner!
        if (inCorner && dist <= engageRange + 36f && opponent.y == 0f &&
            (opponentHitStreak >= 1 || playerRecentPunchCount >= 2 || isAttackingState(player.state))
        ) {
            if (triggerEnemyCornerEscape()) return
        }

        // Tactical counter kick immediately after landing behind player from a jump-over!
        if (opponentJumpOverFollowUp && opponent.y == 0f && attackCooldownOpponent <= 0f) {
            opponentJumpOverFollowUp = false
            opponent.facingRight = if (opponent.x == player.x) false else opponent.x < player.x
            currentAiState = AiCombatState.COUNTERATTACK
            val followMove = when {
                hasWeapon -> WeaponCatalog.attackStateFor(opponent.equippedWeaponId, isHeavy = Random.nextFloat() < 0.45f)
                Random.nextFloat() < 0.65f -> FighterState.ROUNDHOUSE_KICK
                else -> FighterState.HEAVY_KICK
            }
            executeAttack(opponent, followMove, getAdjustedActionFrames(opponent, followMove))
            return
        }

        // Reposition smoothly back toward arena center after escaping a corner
        if (aiRepositionTimer > 0f && opponent.y == 0f && abs(opponent.x - arenaCenterX) > 105f && dist > 110f) {
            currentAiState = AiCombatState.REPOSITION
            val toCenter = if (opponent.x < arenaCenterX) 1f else -1f
            opponent.velocityX = toCenter * (6.2f + diff * 2.4f)
            opponent.state = FighterState.WALKING
            return
        }

        // Execute immediate counterattack after blocking or recognizing repeated player punches!
        if ((aiCounterPending || (playerRecentPunchCount >= 3 && dist <= engageRange + 28f)) &&
            attackCooldownOpponent <= 0f && opponent.y == 0f
        ) {
            aiCounterPending = false
            playerRecentPunchCount = 0
            currentAiState = AiCombatState.COUNTERATTACK
            val counterMove = when {
                hasWeapon -> WeaponCatalog.attackStateFor(opponent.equippedWeaponId, isHeavy = true)
                opponent.isBoss && bossPhase >= 2 -> FighterState.UPPERCUT
                Random.nextFloat() < 0.65f -> FighterState.ROUNDHOUSE_KICK
                else -> FighterState.HEAVY_KICK
            }
            executeAttack(opponent, counterMove, getAdjustedActionFrames(opponent, counterMove))
            return
        }

        if (aiComboQueued > 0 && attackCooldownOpponent <= 0f && dist <= engageRange + 24f) {
            aiComboQueued--
            currentAiState = AiCombatState.ATTACK
            val nextMove = if (hasWeapon && Random.nextFloat() < style.weaponBias) {
                WeaponCatalog.attackStateFor(opponent.equippedWeaponId, isHeavy = aiComboQueued == 0 && Random.nextFloat() < 0.55f)
            } else {
                when (Random.nextInt(5)) {
                    0 -> FighterState.HOOK_LEFT
                    1 -> FighterState.HOOK_RIGHT
                    2 -> FighterState.UPPERCUT
                    3 -> FighterState.ROUNDHOUSE_KICK
                    else -> FighterState.HEAVY_KICK
                }
            }
            executeAttack(opponent, nextMove, getAdjustedActionFrames(opponent, nextMove))
            return
        }

        aiDecisionTimer += dt60
        val decisionInterval = (18f - diff * 12f).coerceIn(4.5f, 18f)

        if (aiDecisionTimer >= decisionInterval) {
            aiDecisionTimer = 0f
            val rand = Random.nextFloat()

            // Defensive reaction scaled by combat style + recent player spam recognition!
            val playerAttackingNear = (isAttackingState(player.state) || aiPostRecoveryGuardTimer > 0f) && dist < engageRange + 44f
            if (playerAttackingNear && rand < (diff * (0.48f + style.blockBias * 0.42f) + if (playerRecentPunchCount >= 2) 0.25f else 0f) && opponent.y == 0f) {
                if (opponentJumpOverCooldown <= 0f && (inCorner || playerRecentPunchCount >= 2 || rand < diff * 0.36f)) {
                    triggerEnemyJumpOver()
                    return
                } else if ((player.state == FighterState.KICKING || player.state == FighterState.FRONT_KICK) && rand < diff * 0.32f) {
                    currentAiState = AiCombatState.JUMP_ESCAPE
                    opponent.velocityY = 17.5f
                    opponent.y = 1f
                    opponent.state = FighterState.JUMPING
                    audioManager.playSoundEffect("jump")
                } else if (rand < diff * 0.42f) {
                    currentAiState = AiCombatState.DODGE
                    val awayDir = if (inCorner) (if (opponent.x < arenaCenterX) 1f else -1f) else (if (opponent.x > player.x) 1f else -1f)
                    opponent.state = FighterState.DODGING
                    opponent.actionTimer = 14
                    opponent.velocityX = awayDir * 10.5f
                    audioManager.playSoundEffect("dodge")
                } else {
                    currentAiState = AiCombatState.BLOCK
                    opponent.state = FighterState.BLOCKING
                    opponent.actionTimer = (14 + (diff * 12).toInt())
                    opponent.velocityX = 0f
                    aiCounterPending = true
                }
                return
            }

            // Proactive Jump-Over & Side-Switching maneuver when player holds guard or at mid-range!
            val canJumpOver = opponentJumpOverCooldown <= 0f && opponent.y == 0f && dist in 100f..255f
            if (canJumpOver && (inCorner || rand < EnemyCombatProfile.jumpOverProbability((diff * 200).toInt(), style, opponent.isBoss) * 0.60f)) {
                triggerEnemyJumpOver()
                return
            }

            if (dist > engageRange) {
                currentAiState = AiCombatState.APPROACH
                val speedMult = (if (opponent.archetype == EnemyArchetype.ALIEN_SCOUT || opponent.archetype == EnemyArchetype.CREATURE_QUADRUPED) 1.22f else 1.0f) *
                    (if (style == EnemyCombatStyle.AGGRESSIVE) 1.12f else 1.0f)
                val moveSpeed = (4.2f + diff * 3.1f) * speedMult
                opponent.velocityX = if (opponent.x > player.x) -moveSpeed else moveSpeed
                if (opponent.y == 0f) opponent.state = FighterState.WALKING
            } else {
                opponent.velocityX = 0f
                if (attackCooldownOpponent > 0f) {
                    currentAiState = AiCombatState.IDLE
                    return
                }

                if (rand > 0.56f + diff * style.aggression * 0.44f) {
                    currentAiState = AiCombatState.IDLE
                    opponent.state = FighterState.IDLE
                    return
                }

                // Queue multi-hit combo chain
                if (rand < diff * 0.62f) {
                    aiComboQueued = if (opponent.isBoss && bossPhase >= 2) 2 else if (diff > 0.72f) 2 else 1
                }

                currentAiState = AiCombatState.ATTACK
                // Weapon Specialist / armed enemies use REAL weapon animations & blade hitboxes!
                if (hasWeapon && rand < style.weaponBias) {
                    val isHeavySwing = (style == EnemyCombatStyle.HEAVY_WEAPON && Random.nextFloat() < 0.65f) || Random.nextFloat() < 0.36f
                    val wMove = WeaponCatalog.attackStateFor(opponent.equippedWeaponId, isHeavy = isHeavySwing)
                    executeAttack(opponent, wMove, getAdjustedActionFrames(opponent, wMove))
                    if (isHeavySwing && opponentWeaponVoiceCooldown <= 0f) {
                        opponentWeaponVoiceCooldown = 9.0f
                        announceBangla("সাবধান! শত্রু আক্রমণ করছে!", duration = 1.6f, cooldown = 5.5f)
                    }
                    return
                }

                when {
                    rand < 0.16f -> executeAttack(opponent, FighterState.PUNCHING, 14)
                    rand < 0.28f -> executeAttack(opponent, FighterState.HOOK_LEFT, 15)
                    rand < 0.40f -> executeAttack(opponent, FighterState.FRONT_KICK, 18)
                    rand < 0.54f -> executeAttack(opponent, FighterState.STRONG_PUNCH, 18)
                    rand < 0.66f -> executeAttack(opponent, FighterState.UPPERCUT, 18)
                    rand < 0.78f -> executeAttack(opponent, FighterState.ROUNDHOUSE_KICK, 20)
                    rand < 0.86f -> executeAttack(opponent, FighterState.HEAVY_KICK, 21)
                    rand < 0.94f && opponent.energy >= opponentSkillSet.specialSkill.energyCost && opponentSpecialCooldown <= 0f -> {
                        opponentActiveSkillIsUltimate = false
                        opponentSpecialCooldown = opponentSkillSet.specialSkill.cooldownSec
                        executeAttack(opponent, FighterState.SPECIAL, 30, costEnergy = opponentSkillSet.specialSkill.energyCost)
                    }
                    rand < 0.97f && opponent.y == 0f -> {
                        opponent.state = FighterState.BLOCKING
                        opponent.actionTimer = 18
                    }
                    opponent.y == 0f -> triggerEnemyJumpOver()
                }
            }
        }
    }

    private fun triggerEnemyCornerEscape(): Boolean {
        val dirToCenter = if (opponent.x < arenaCenterX) 1f else -1f
        // Primary escape: vault OVER the hero toward the center of the arena (never clips through walls!)
        if (opponentJumpOverCooldown <= 0f) {
            opponentJumpOverActive = true
            opponentJumpOverDir = dirToCenter
            opponentJumpOverCooldown = 1.8f
            opponentJumpOverFollowUp = true
            aiRepositionTimer = 0.65f
            currentAiState = AiCombatState.JUMP_ESCAPE
            opponent = opponent.copy(
                y = 3f,
                velocityY = 23.6f,
                velocityX = dirToCenter * 15.2f,
                state = FighterState.JUMPING,
                actionTimer = 0
            )
            audioManager.playSoundEffect("jump")
            return true
        }
        // Fallback when jump-over is cooling down: block & queue immediate counter-kick!
        currentAiState = AiCombatState.BLOCK
        opponent = opponent.copy(state = FighterState.BLOCKING, actionTimer = 14, velocityX = 0f)
        aiCounterPending = true
        return true
    }

    private fun triggerEnemyJumpOver() {
        val dirToPlayer = if (opponent.x <= player.x) 1f else -1f
        val dist = abs(player.x - opponent.x)
        // Always allow jump-over back TOWARD arena center even from tight corners!
        val projectedLandX = player.x + dirToPlayer * 150f
        if (projectedLandX !in (arenaMinX + 18f)..(arenaMaxX - 18f)) {
            val centerDir = if (opponent.x < arenaCenterX) 1f else -1f
            opponentJumpOverActive = true
            opponentJumpOverDir = centerDir
            opponentJumpOverCooldown = 2.4f
            aiRepositionTimer = 0.6f
            currentAiState = AiCombatState.JUMP_ESCAPE
            opponent.y = 3f
            opponent.velocityY = 23.4f
            opponent.velocityX = centerDir * 14.2f
            opponent.state = FighterState.JUMPING
            audioManager.playSoundEffect("jump")
            return
        }
        opponentJumpOverActive = true
        opponentJumpOverDir = dirToPlayer
        opponentJumpOverCooldown = (4.2f - opponent.aiDifficulty * 1.8f).coerceIn(2.0f, 4.2f)
        currentAiState = AiCombatState.JUMP_ESCAPE
        opponent.y = 2f
        opponent.velocityY = 22.8f // Clears hero head cleanly without clipping!
        opponent.velocityX = dirToPlayer * (((dist + 145f) * 0.04f) / 0.86f).coerceIn(9.8f, 16.8f)
        opponent.state = FighterState.JUMPING
        audioManager.playSoundEffect("jump")
    }

    fun playerMoveLeft(speedScale: Float = 1f) {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.state == FighterState.IDLE || player.state == FighterState.WALKING || player.state == FighterState.JUMPING) {
            val speedBonus = statsRepo.getSpeedLevel() * 0.45f
            player.velocityX = -(6.6f + speedBonus) * playerSkillSet.moveSpeedMult * speedScale.coerceIn(0.25f, 1f)
            if (player.y == 0f) player.state = FighterState.WALKING
        }
    }

    fun playerMoveRight(speedScale: Float = 1f) {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.state == FighterState.IDLE || player.state == FighterState.WALKING || player.state == FighterState.JUMPING) {
            val speedBonus = statsRepo.getSpeedLevel() * 0.45f
            player.velocityX = (6.6f + speedBonus) * playerSkillSet.moveSpeedMult * speedScale.coerceIn(0.25f, 1f)
            if (player.y == 0f) player.state = FighterState.WALKING
        }
    }

    fun playerJump() {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.y == 0f && !isAttackingState(player.state)) {
            val jumpBoost = statsRepo.getSpeedLevel() * 0.35f
            player.velocityY = (17.5f + jumpBoost) * playerSkillSet.jumpBoostMult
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
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        if (playerCounterWindowTimer > 0f) {
            playerCounterWindowTimer = 0f
            executeAttack(player, FighterState.COUNTERING, getAdjustedActionFrames(player, FighterState.COUNTERING))
            return
        }
        // When a weapon is equipped, ALWAYS execute weapon-specific attack animation (never unarmed punch!)
        val move = if (!player.equippedWeaponId.isNullOrBlank()) {
            WeaponCatalog.attackStateFor(player.equippedWeaponId, isHeavy = false)
        } else {
            val combo = playerSkillSet.punchCombo
            combo[playerPunchChainStep % combo.size].also {
                playerPunchChainStep = (playerPunchChainStep + 1) % combo.size
            }
        }
        playerComboChainTimer = 1.15f
        executeAttack(player, move, getAdjustedActionFrames(player, move))
    }

    fun playerStrongPunch() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        val move = if (!player.equippedWeaponId.isNullOrBlank()) {
            WeaponCatalog.attackStateFor(player.equippedWeaponId, isHeavy = true)
        } else {
            if (playerPunchChainStep >= 2) FighterState.UPPERCUT else FighterState.STRONG_PUNCH
        }
        playerPunchChainStep = 0
        executeAttack(player, move, getAdjustedActionFrames(player, move))
        // Dedicated event-driven announcement for Super Punch (unarmed power punch, cooldown gated)
        if (player.equippedWeaponId.isNullOrBlank() && superPunchVoiceCooldown <= 0f) {
            superPunchVoiceCooldown = 6.5f
            announceBangla("সুপার পাঞ্চ!", duration = 1.6f, cooldown = 4.5f, force = true)
        }
    }

    fun playerKick() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        if (playerCounterWindowTimer > 0f) {
            playerCounterWindowTimer = 0f
            executeAttack(player, FighterState.COUNTERING, getAdjustedActionFrames(player, FighterState.COUNTERING))
            return
        }
        val combo = playerSkillSet.kickCombo
        val move = combo[playerKickChainStep % combo.size]
        playerKickChainStep = (playerKickChainStep + 1) % combo.size
        playerComboChainTimer = 1.25f
        executeAttack(player, move, getAdjustedActionFrames(player, move))
    }

    fun playerHeavyKick() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (attackCooldownPlayer > 0f || isAttackingState(player.state)) return
        val move = if (playerKickChainStep >= 2) FighterState.ROUNDHOUSE_KICK else FighterState.HEAVY_KICK
        playerKickChainStep = 0
        executeAttack(player, move, getAdjustedActionFrames(player, move))
    }

    fun playerDodge() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (playerDodgeCooldown > 0f || isAttackingState(player.state)) return
        val awayDir = if (player.x <= opponent.x) -1f else 1f
        player = player.copy(
            state = FighterState.DODGING,
            actionTimer = 14,
            velocityX = awayDir * (11.5f * playerSkillSet.moveSpeedMult)
        )
        playerDodgeCooldown = playerSkillSet.dodgeCooldownSec
        audioManager.playSoundEffect("dodge")
    }

    private fun isPlayerIncapacitated(): Boolean =
        player.state == FighterState.HURT ||
            player.state == FighterState.STAGGERED ||
            player.state == FighterState.RECOVERING ||
            player.state == FighterState.KO

    fun playerBlock(isBlocking: Boolean) {
        if (matchStatus != MatchStatus.FIGHTING || player.state == FighterState.HURT || player.state == FighterState.KO) return
        if (player.y == 0f && !isAttackingState(player.state)) {
            player.state = if (isBlocking) FighterState.BLOCKING else FighterState.IDLE
            if (isBlocking) player.actionTimer = 30
        }
    }

    fun playerSpecial() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (isAttackingState(player.state) || playerSpecialCooldown > 0f) return
        val skill = playerSkillSet.specialSkill
        if (player.energy >= skill.energyCost) {
            playerActiveSkillIsUltimate = false
            playerSpecialCooldown = skill.cooldownSec
            executeAttack(player, FighterState.SPECIAL, 28, costEnergy = skill.energyCost)
        }
    }

    fun playerUltimate() {
        if (matchStatus != MatchStatus.FIGHTING || isPlayerIncapacitated()) return
        if (isAttackingState(player.state) || playerUltimateCooldown > 0f) return
        val ult = playerSkillSet.ultimateSkill
        if (player.energy >= ult.energyCost) {
            playerActiveSkillIsUltimate = true
            playerUltimateCooldown = ult.cooldownSec
            executeAttack(player, FighterState.SPECIAL, 36, costEnergy = ult.energyCost)
        }
    }

    private fun getWeaponStats(fighter: Fighter): WeaponLevelStats? {
        val def = WeaponCatalog.findById(fighter.equippedWeaponId) ?: return null
        return def.getStatsForLevel(fighter.equippedWeaponLevel.coerceAtLeast(1))
    }

    private fun getAdjustedActionFrames(fighter: Fighter, state: FighterState): Int {
        val base = getActionFrames(state)
        val spd = getWeaponStats(fighter)?.attackSpeedMult ?: 1.0f
        return (base / spd).roundToInt().coerceIn(8, 36)
    }

    private fun executeAttack(attacker: Fighter, attackState: FighterState, frames: Int, costEnergy: Float = 0f) {
        if (costEnergy > 0f) {
            if (attacker.energy < costEnergy) return
        }

        val dir = if (attacker.facingRight) 1f else -1f
        val lunge = when (attackState) {
            FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 3.8f * dir
            FighterState.KNIFE_SLASH -> 4.6f * dir
            FighterState.STICK_SWING, FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> 5.0f * dir
            FighterState.SPEAR_THRUST -> 6.0f * dir
            FighterState.STAFF_SPIN -> 4.4f * dir
            FighterState.HAMMER_SLAM -> 5.8f * dir
            FighterState.CHAIN_SPIN -> 3.6f * dir
            FighterState.HEAVY_WEAPON_SWING -> 5.6f * dir
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.COUNTERING -> 5.4f * dir
            FighterState.KICKING, FighterState.FRONT_KICK -> 4.6f * dir
            FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK -> 5.8f * dir
            FighterState.SPECIAL -> 6.2f * dir
            else -> 0f
        }

        val updated = attacker.copy(
            energy = (attacker.energy - costEnergy).coerceIn(0f, attacker.maxEnergy),
            state = attackState,
            actionTimer = frames,
            hasAppliedHitThisAttack = false,
            velocityX = lunge
        )
        val staminaCost = when (attackState) {
            FighterState.SPECIAL, FighterState.HEAVY_WEAPON_SWING, FighterState.HAMMER_SLAM, FighterState.CHAIN_SPIN -> 16f
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK, FighterState.SPEAR_THRUST, FighterState.STAFF_SPIN -> 12f
            else -> 7f
        }
        if (attacker.isPlayer) {
            player = updated
            playerStamina = (playerStamina - staminaCost).coerceAtLeast(0f)
            playerRecentPunchCount++
            playerRecentPunchWindow = 1.6f
            val wSpd = getWeaponStats(attacker)?.attackSpeedMult ?: 1.0f
            val fatiguePenalty = if (playerStamina < 10f) 8f else 0f
            attackCooldownPlayer = ((8.5f / wSpd) + fatiguePenalty).coerceIn(4f, 16f)
            // No robotic "Special Attack" / "Ultimate Attack" voice spam!
        } else {
            opponent = updated
            opponentStamina = (opponentStamina - staminaCost * 0.8f).coerceAtLeast(0f)
            val fatiguePenalty = if (opponentStamina < 10f) 6f else 0f
            attackCooldownOpponent = ((12f - attacker.aiDifficulty * 5.5f) + fatiguePenalty).coerceIn(5.5f, 18f)
        }

        when (attackState) {
            FighterState.KNIFE_SLASH, FighterState.STICK_SWING, FighterState.SWORD_SLASH, FighterState.HEAVY_WEAPON_SWING,
            FighterState.DUAL_SLASH, FighterState.SPEAR_THRUST, FighterState.STAFF_SPIN, FighterState.HAMMER_SLAM, FighterState.CHAIN_SPIN ->
                audioManager.playSoundEffect(WeaponCatalog.swingSfxFor(attacker.equippedWeaponId))
            FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> audioManager.playSoundEffect("punch")
            FighterState.KICKING, FighterState.FRONT_KICK, FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK -> audioManager.playSoundEffect("kick")
            FighterState.STRONG_PUNCH -> audioManager.playSoundEffect("heavy")
            FighterState.UPPERCUT -> audioManager.playSoundEffect("uppercut")
            FighterState.COUNTERING -> audioManager.playSoundEffect("counter")
            FighterState.SPECIAL -> audioManager.playSoundEffect(
                when (attacker.species) {
                    EnemySpecies.ALIEN -> "laser"
                    EnemySpecies.CREATURE -> "roar"
                    EnemySpecies.HUMAN -> "special"
                }
            )
            else -> {}
        }
    }

    private fun checkCombatCollisions() {
        checkSingleAttackerHit(player, opponent)
        if (matchStatus == MatchStatus.FIGHTING) {
            checkSingleAttackerHit(opponent, player)
        }
    }

    private fun checkSingleAttackerHit(atk: Fighter, def: Fighter) {
        if (!isAttackingState(atk.state) || atk.hasAppliedHitThisAttack) return
        val frames = getAdjustedActionFrames(atk, atk.state)
        val progress = (1f - (atk.actionTimer.toFloat() / frames.coerceAtLeast(1))).coerceIn(0f, 1f)
        val dist = abs(atk.x - def.x)
        val isFacing = if (atk.facingRight) def.x >= atk.x - 15f else def.x <= atk.x + 15f
        if (!isFacing) return

        // Weapon attacks use the ACTUAL swept weapon blade/tip segment during active swing frames!
        val hit = if (WeaponCatalog.isWeaponAttackState(atk.state) && !atk.equippedWeaponId.isNullOrBlank()) {
            val bladeSpan = WeaponCatalog.computeActiveBladeSpan(atk.equippedWeaponId, atk.equippedWeaponLevel, progress, atk.state)
            bladeSpan != null && dist in bladeSpan.first..bladeSpan.second
        } else {
            val range = getAttackRange(atk.state, atk)
            atk.actionTimer in 2..(frames - 2) && dist <= range
        }
        if (hit) {
            checkAndApplyHit(attacker = atk, defender = def)
        }
    }

    private fun checkAndApplyHit(attacker: Fighter, defender: Fighter) {
        val markedAttacker = attacker.copy(hasAppliedHitThisAttack = true)

        // Recovery & knockdown immunity: prevents infinite ground-punching or corner stun-locks!
        val isKnockedDownOrRecovering = defender.state == FighterState.RECOVERING ||
            (defender.state == FighterState.STAGGERED && (if (defender.isPlayer) playerKnockedDown else opponentKnockedDown))
        if (isKnockedDownOrRecovering) {
            assignFighters(markedAttacker, defender)
            addHitEffect(defender.x, 150f, "PROTECTED", Color(0xFF80D8FF))
            return
        }

        if (defender.state == FighterState.DODGING) {
            assignFighters(markedAttacker, defender)
            if (attacker.isPlayer) {
                playerComboCount = 0
            }
            addHitEffect(defender.x, 155f, "DODGED!", Color(0xFF00E5FF))
            return
        }

        if ((attacker.state == FighterState.PUNCHING || attacker.state == FighterState.STRONG_PUNCH ||
                attacker.state == FighterState.HOOK_LEFT || attacker.state == FighterState.HOOK_RIGHT) &&
            defender.state == FighterState.DUCKING
        ) {
            assignFighters(markedAttacker, defender)
            addHitEffect(defender.x, 150f, "DUCKED!", Color(0xFF00E5FF))
            return
        }

        if ((attacker.state == FighterState.KICKING || attacker.state == FighterState.HEAVY_KICK ||
                attacker.state == FighterState.FRONT_KICK || attacker.state == FighterState.ROUNDHOUSE_KICK) &&
            (defender.state == FighterState.JUMPING || defender.y > 30f)
        ) {
            assignFighters(markedAttacker, defender)
            addHitEffect(defender.x, 150f, "EVADED!", Color(0xFF69F0AE))
            return
        }

        if (defender.state == FighterState.BLOCKING) {
            val baseChip = when (attacker.state) {
                FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 1f
                FighterState.KNIFE_SLASH -> 2f
                FighterState.STICK_SWING, FighterState.SWORD_SLASH, FighterState.DUAL_SLASH, FighterState.STAFF_SPIN -> 3f
                FighterState.SPEAR_THRUST, FighterState.CHAIN_SPIN -> 3.5f
                FighterState.HEAVY_WEAPON_SWING, FighterState.HAMMER_SLAM -> 4f
                FighterState.STRONG_PUNCH, FighterState.UPPERCUT -> 2f
                FighterState.KICKING, FighterState.FRONT_KICK -> 2f
                FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK -> 3f
                FighterState.COUNTERING -> 3f
                FighterState.SPECIAL -> if (attacker.isBoss) 6f else 5f
                else -> 0f
            }
            val defSkill = if (defender.isPlayer) playerSkillSet else opponentSkillSet
            val blockDamage = (baseChip * (1f - defSkill.blockChipReduction)).coerceAtLeast(0f).roundToInt().toFloat()
            if (defender.isPlayer) {
                playerCounterWindowTimer = 0.90f
            } else if (Random.nextFloat() < defender.aiDifficulty * 0.75f) {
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
            FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> CombatBalanceConfig.hookDamage
            FighterState.KNIFE_SLASH -> CombatBalanceConfig.hookDamage
            FighterState.STICK_SWING -> CombatBalanceConfig.normalKickDamage + 1f
            FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> CombatBalanceConfig.uppercutDamage
            FighterState.SPEAR_THRUST -> CombatBalanceConfig.uppercutDamage + 1f
            FighterState.STAFF_SPIN -> CombatBalanceConfig.frontKickDamage + 1f
            FighterState.CHAIN_SPIN -> CombatBalanceConfig.heavyKickDamage + 1f
            FighterState.HEAVY_WEAPON_SWING, FighterState.HAMMER_SLAM -> CombatBalanceConfig.heavyKickDamage + 2f
            FighterState.STRONG_PUNCH -> CombatBalanceConfig.heavyPunchDamage
            FighterState.UPPERCUT -> CombatBalanceConfig.uppercutDamage
            FighterState.KICKING -> CombatBalanceConfig.normalKickDamage
            FighterState.FRONT_KICK -> CombatBalanceConfig.frontKickDamage
            FighterState.ROUNDHOUSE_KICK -> CombatBalanceConfig.roundhouseKickDamage
            FighterState.HEAVY_KICK -> CombatBalanceConfig.heavyKickDamage
            FighterState.COUNTERING -> CombatBalanceConfig.counterDamage
            FighterState.SPECIAL -> CombatBalanceConfig.specialAttackDamage
            else -> CombatBalanceConfig.normalPunchDamage
        }
        val atkSkillSet = if (attacker.isPlayer) playerSkillSet else opponentSkillSet
        val activeSkill = if (attacker.isPlayer && playerActiveSkillIsUltimate) {
            atkSkillSet.ultimateSkill
        } else {
            atkSkillSet.specialSkill
        }
        val weaponStats = getWeaponStats(attacker)
        val weaponBonus = weaponStats?.damageBonus ?: 0f
        val specialMult = if (attacker.state == FighterState.SPECIAL) {
            attacker.specialDamageMultiplier * activeSkill.damageMultiplier
        } else if (attacker.state == FighterState.COUNTERING) {
            atkSkillSet.counterDamageMult
        } else {
            1.0f
        }
        val playerSpecialUpgradeBoost = if (attacker.isPlayer && attacker.state == FighterState.SPECIAL) {
            1f + statsRepo.getSpecialLevel() * 0.05f
        } else {
            1f
        }
        val rawDamage = (baseMoveDamage + weaponBonus) * (attacker.attackPower / 10f) * specialMult * playerSpecialUpgradeBoost
        val actualDamage = (rawDamage - defender.defense).coerceAtLeast(2f).roundToInt()

        // STRICT EVENT-DRIVEN BENGALI VOICE LOGIC:
        // Normal punches/kicks/combos = NO voice & NO text!
        // First impressive hit = ONE short announcement ("দারুণ আঘাত!") per match opening sequence.
        if (attacker.isPlayer) {
            playerComboCount++
            val isImpressiveHit = attacker.state == FighterState.HEAVY_WEAPON_SWING ||
                attacker.state == FighterState.HAMMER_SLAM ||
                attacker.state == FighterState.CHAIN_SPIN ||
                attacker.state == FighterState.SPEAR_THRUST ||
                attacker.state == FighterState.SWORD_SLASH ||
                attacker.state == FighterState.DUAL_SLASH ||
                attacker.state == FighterState.ROUNDHOUSE_KICK ||
                attacker.state == FighterState.HEAVY_KICK ||
                attacker.state == FighterState.UPPERCUT ||
                attacker.state == FighterState.COUNTERING ||
                playerComboCount >= 3
            if (!firstImpressiveHitAnnounced && isImpressiveHit) {
                firstImpressiveHitAnnounced = true
                announceBangla("দারুণ আঘাত!", duration = 1.8f, cooldown = 5.0f, force = true)
            }
        } else {
            playerComboCount = 0
        }

        // Single authoritative HP update & clamp
        val newDefenderHp = (defender.health - actualDamage.toFloat()).coerceIn(0f, defender.maxHealth)
        val energyGain = if (attacker.isPlayer) 16f + statsRepo.getSpecialLevel() * 2f else 18f
        val newAttackerEnergy = (markedAttacker.energy + energyGain).coerceAtMost(markedAttacker.maxEnergy)

        val isHeavyStrike = attacker.state == FighterState.UPPERCUT ||
            attacker.state == FighterState.HEAVY_WEAPON_SWING ||
            attacker.state == FighterState.HAMMER_SLAM ||
            attacker.state == FighterState.CHAIN_SPIN ||
            attacker.state == FighterState.SPEAR_THRUST ||
            attacker.state == FighterState.SWORD_SLASH ||
            attacker.state == FighterState.DUAL_SLASH ||
            attacker.state == FighterState.ROUNDHOUSE_KICK ||
            attacker.state == FighterState.STRONG_PUNCH ||
            attacker.state == FighterState.HEAVY_KICK ||
            attacker.state == FighterState.COUNTERING ||
            attacker.state == FighterState.SPECIAL

        // Balance/Stamina depletion knockdown (only after MULTIPLE strong hits, never after 1-2 punches!)
        val balanceLoss = when {
            attacker.state == FighterState.SPECIAL || attacker.state == FighterState.HEAVY_WEAPON_SWING || attacker.state == FighterState.HAMMER_SLAM -> 36f
            attacker.state == FighterState.CHAIN_SPIN -> 30f
            isHeavyStrike -> 26f
            attacker.state == FighterState.KNIFE_SLASH -> 16f
            else -> 12f
        }
        var shouldKnockdown = false
        var shouldEscapeBack = false
        if (defender.isPlayer) {
            playerBalance = (playerBalance - balanceLoss).coerceAtLeast(0f)
            playerHitStreak++
            playerHitStreakTimer = 1.6f
            // Strong kicks knock hero back & down when balance breaks!
            if (playerBalance <= 0f && newDefenderHp > 0f) {
                shouldKnockdown = true
                playerKnockedDown = true
                isHoldingLeft = false
                isHoldingRight = false
            }
        } else {
            opponentBalance = (opponentBalance - balanceLoss).coerceAtLeast(0f)
            opponentHitStreak++
            opponentHitStreakTimer = 1.7f
            val cornerHitsLimit = if (isNearCorner(defender.x)) 2 else 3
            if (opponentHitStreak >= cornerHitsLimit && newDefenderHp > 0f) {
                // Guaranteed corner/anti-stunlock escape jump toward arena center!
                shouldEscapeBack = true
                opponentHitStreak = 0
            } else if (opponentBalance <= 0f && newDefenderHp > 0f) {
                shouldKnockdown = true
                opponentKnockedDown = true
                opponentHitStreak = 0
            }
        }

        val centerDir = if (defender.x < arenaCenterX) 1f else -1f
        val awayDir = if (shouldEscapeBack && isNearCorner(defender.x)) {
            centerDir
        } else if (attacker.x < defender.x) {
            1f
        } else {
            -1f
        }
        val knockback = when {
            shouldKnockdown -> 21f
            shouldEscapeBack -> 17.5f
            attacker.state == FighterState.SPECIAL || attacker.state == FighterState.HEAVY_WEAPON_SWING || attacker.state == FighterState.HAMMER_SLAM -> 17f
            attacker.state == FighterState.UPPERCUT || attacker.state == FighterState.ROUNDHOUSE_KICK || attacker.state == FighterState.SWORD_SLASH || attacker.state == FighterState.CHAIN_SPIN -> 15.5f
            attacker.state == FighterState.STRONG_PUNCH || attacker.state == FighterState.HEAVY_KICK || attacker.state == FighterState.COUNTERING || attacker.state == FighterState.STICK_SWING || attacker.state == FighterState.DUAL_SLASH || attacker.state == FighterState.SPEAR_THRUST -> 14.5f
            attacker.state == FighterState.KICKING || attacker.state == FighterState.HOOK_LEFT || attacker.state == FighterState.HOOK_RIGHT || attacker.state == FighterState.KNIFE_SLASH || attacker.state == FighterState.STAFF_SPIN -> 12f
            else -> 9f
        }
        if (shouldEscapeBack && !defender.isPlayer) {
            opponentJumpOverActive = true
            opponentJumpOverDir = awayDir
            opponentJumpOverFollowUp = true
            opponentJumpOverCooldown = 1.8f
            aiRepositionTimer = 0.65f
            currentAiState = AiCombatState.JUMP_ESCAPE
        } else if (shouldKnockdown && !defender.isPlayer) {
            currentAiState = AiCombatState.KNOCKDOWN
        }
        val updatedAttacker = markedAttacker.copy(energy = newAttackerEnergy)
        val updatedDefender = defender.copy(
            health = newDefenderHp,
            state = when {
                newDefenderHp <= 0f -> FighterState.KO
                shouldKnockdown -> FighterState.STAGGERED
                shouldEscapeBack -> FighterState.JUMPING
                isHeavyStrike -> FighterState.STAGGERED
                else -> FighterState.HURT
            },
            actionTimer = when {
                newDefenderHp <= 0f -> 0
                shouldKnockdown -> 30
                shouldEscapeBack -> 0
                isHeavyStrike -> 18
                else -> 11
            },
            velocityX = awayDir * knockback,
            velocityY = if (shouldEscapeBack && defender.y == 0f) 21.8f else defender.velocityY
        )
        assignFighters(updatedAttacker, updatedDefender)

        val isBossMove = (attacker.isBoss || attacker.id == "fardin") &&
            (attacker.state == FighterState.SPECIAL || attacker.state == FighterState.STRONG_PUNCH || attacker.state == FighterState.UPPERCUT)
        screenShakeAmount = when {
            isBossMove -> 18f
            attacker.state == FighterState.SPECIAL || attacker.state == FighterState.STRONG_PUNCH || attacker.state == FighterState.KICKING -> 13f
            else -> 7f
        }
        // Arcade Hitstop + Dynamic Camera Zoom Punch + Grounded Impact Shockwave Ring
        hitstopTimer = when {
            newDefenderHp <= 0f -> 0.14f
            isBossMove || attacker.state == FighterState.SPECIAL -> 0.072f
            isHeavyStrike || attacker.state == FighterState.HAMMER_SLAM || attacker.state == FighterState.CHAIN_SPIN -> 0.052f
            else -> 0.024f
        }
        cameraZoomPulse = when {
            newDefenderHp <= 0f -> 1.0f
            isBossMove || attacker.state == FighterState.SPECIAL -> 0.85f
            isHeavyStrike -> 0.45f
            else -> 0.14f
        }
        if (isHeavyStrike || isBossMove || newDefenderHp <= 0f) {
            impactRingTimer = 0.34f
            impactRingWorldX = (defender.x - 500f) / 105f
            impactRingColorRgb = if (isBossMove || attacker.state == FighterState.SPECIAL) 0xFFFFD700.toInt() else 0xFF00E5FF.toInt()
        }
        if (isBossMove || attacker.state == FighterState.HAMMER_SLAM || attacker.state == FighterState.CHAIN_SPIN) {
            audioManager.playSoundEffect("hitstop_heavy")
        }
        crowdExcitement = when {
            isBossMove || attacker.state == FighterState.SPECIAL -> 1.0f
            isHeavyStrike -> (crowdExcitement + 0.52f).coerceAtMost(1.0f)
            else -> (crowdExcitement + 0.25f).coerceAtMost(1.0f)
        }

        val isWeaponHit = WeaponCatalog.isWeaponAttackState(attacker.state) && !attacker.equippedWeaponId.isNullOrBlank()
        if (attacker.state == FighterState.KNIFE_SLASH || attacker.state == FighterState.SWORD_SLASH) {
            // Brief, non-graphic crimson impact burst for blade strikes
            knifeBloodBurstTimer = 0.28f
            knifeBloodX = (defender.x - 500f) / 105f
            knifeBloodY = 1.22f + defender.y / 115f
        }
        audioManager.playSoundEffect(if (isWeaponHit) WeaponCatalog.impactSfxFor(attacker.equippedWeaponId) else "hit")

        val impactColor = when {
            isBossMove || attacker.state == FighterState.SPECIAL -> Color(0xFFFFD700)
            attacker.state == FighterState.KNIFE_SLASH -> Color(0xFFFF1744)
            attacker.state == FighterState.SWORD_SLASH || attacker.state == FighterState.DUAL_SLASH || attacker.state == FighterState.SPEAR_THRUST -> Color(0xFF00E5FF)
            attacker.state == FighterState.CHAIN_SPIN -> Color(0xFFFF6D00)
            attacker.state == FighterState.STICK_SWING || attacker.state == FighterState.STAFF_SPIN -> Color(0xFFFFB74D)
            attacker.state == FighterState.HEAVY_WEAPON_SWING || attacker.state == FighterState.HAMMER_SLAM -> Color(0xFFFFD700)
            else -> Color(0xFFFF5252)
        }
        addHitEffect(
            x = defender.x,
            y = 175f,
            text = "-$actualDamage",
            color = impactColor,
            isBossImpact = isBossMove || attacker.state == FighterState.HEAVY_WEAPON_SWING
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
        crowdExcitement = 1.0f
        audioManager.playSoundEffect("ko")
        if (koLoser.isPlayer) {
            winnerText = "${opponent.name} WINS!"
            roundMessage = "K.O. / DEFEAT"
        } else {
            audioManager.playSoundEffect("enemy_death")
            winnerText = "${player.name.uppercase()} WINS!"
            roundMessage = "K.O. / VICTORY"
            announceBangla("জিতে গেছিস!", duration = 2.4f, cooldown = 2.0f, force = true)
        }
    }

    private fun isAttackingState(state: FighterState): Boolean {
        return state == FighterState.PUNCHING ||
            state == FighterState.STRONG_PUNCH ||
            state == FighterState.UPPERCUT ||
            state == FighterState.HOOK_LEFT ||
            state == FighterState.HOOK_RIGHT ||
            state == FighterState.KNIFE_SLASH ||
            state == FighterState.STICK_SWING ||
            state == FighterState.SWORD_SLASH ||
            state == FighterState.HEAVY_WEAPON_SWING ||
            state == FighterState.DUAL_SLASH ||
            state == FighterState.SPEAR_THRUST ||
            state == FighterState.STAFF_SPIN ||
            state == FighterState.HAMMER_SLAM ||
            state == FighterState.CHAIN_SPIN ||
            state == FighterState.KICKING ||
            state == FighterState.FRONT_KICK ||
            state == FighterState.ROUNDHOUSE_KICK ||
            state == FighterState.HEAVY_KICK ||
            state == FighterState.COUNTERING ||
            state == FighterState.SPECIAL
    }

    private fun getActionFrames(state: FighterState): Int {
        return when (state) {
            FighterState.PUNCHING -> 14
            FighterState.KNIFE_SLASH -> 15
            FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 15
            FighterState.STICK_SWING -> 19
            FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> 20
            FighterState.SPEAR_THRUST -> 18
            FighterState.STAFF_SPIN -> 22
            FighterState.HAMMER_SLAM -> 26
            FighterState.CHAIN_SPIN -> 28
            FighterState.HEAVY_WEAPON_SWING -> 26
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT -> 18
            FighterState.KICKING, FighterState.FRONT_KICK -> 18
            FighterState.ROUNDHOUSE_KICK -> 20
            FighterState.HEAVY_KICK -> 21
            FighterState.COUNTERING -> 16
            FighterState.SPECIAL -> 30
            else -> 10
        }
    }

    private fun getAttackRange(state: FighterState, attacker: Fighter? = null): Float {
        val weaponReach = attacker?.let { getWeaponStats(it)?.rangeBonus } ?: 0f
        val skillReach = if (state == FighterState.SPECIAL && attacker != null) {
            val s = if (attacker.isPlayer) playerSkillSet else opponentSkillSet
            val act = if (attacker.isPlayer && playerActiveSkillIsUltimate) s.ultimateSkill else s.specialSkill
            act.rangeBonus
        } else 0f
        val base = when (state) {
            FighterState.PUNCHING, FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 142f
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.COUNTERING -> 158f
            FighterState.KICKING, FighterState.FRONT_KICK -> 170f
            FighterState.ROUNDHOUSE_KICK, FighterState.HEAVY_KICK -> 185f
            FighterState.DUAL_SLASH -> 178f
            FighterState.SPEAR_THRUST -> 225f
            FighterState.STAFF_SPIN -> 195f
            FighterState.HAMMER_SLAM -> 195f
            FighterState.CHAIN_SPIN -> 260f
            FighterState.SPECIAL -> 245f
            else -> 100f
        }
        return base + weaponReach + skillReach
    }

    private fun evaluateTimeout() {
        matchStatus = MatchStatus.ROUND_OVER
        crowdExcitement = 1.0f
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
        audioManager.stopAmbientSound()
        audioManager.stopBackgroundMusic()
    }
}
