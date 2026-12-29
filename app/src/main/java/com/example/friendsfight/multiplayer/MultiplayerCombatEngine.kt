package com.example.friendsfight.multiplayer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.friendsfight.game.*
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Host-authoritative multi-fighter combat simulation reused by:
 * - FRIENDS_FIGHT (2–4 players PvP / Free-For-All)
 * - COOP_BATTLE (2–4 players cooperating vs Human / Alien / Creature / Boss AI waves)
 *
 * Keeps every player's chosen character, unique CharacterSkillSet, and equipped weapon + level!
 */
class MultiplayerCombatEngine(
    val mode: MultiplayerMode,
    val arenaTheme: ArenaTheme,
    lobbyPlayers: List<LobbyPlayer>,
    val fightMatchType: FightMatchType = if (mode == MultiplayerMode.COOP_BATTLE) FightMatchType.COOP_BATTLE else FightMatchType.FREE_FOR_ALL
) {
    private val allTemplates = getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes +
        EnemyRoster300.alienEnemies + EnemyRoster300.creatureEnemies

    val fighters = ArrayList<Fighter>()
    private val teamById = HashMap<String, Int>()
    private val skillSets = HashMap<String, CharacterSkillSet>()
    private val holdLeft = HashMap<String, Boolean>()
    private val holdRight = HashMap<String, Boolean>()
    private val holdBlock = HashMap<String, Boolean>()
    private val punchStep = HashMap<String, Int>()
    private val kickStep = HashMap<String, Int>()
    private val cooldowns = HashMap<String, Float>()
    private val specialCooldowns = HashMap<String, Float>()
    private val ultCooldowns = HashMap<String, Float>()
    private val dodgeCooldowns = HashMap<String, Float>()
    private val isUltActive = HashMap<String, Boolean>()
    private val aiTimers = HashMap<String, Float>()

    var roundTimer: Float = 99f
        private set
    var coopWave: Int = 1
        private set
    var bossPhase: Int = 1
        private set
    var matchOver: Boolean = false
        private set
    var winnerLabel: String = ""
        private set
    var rewardCoins: Int = 0
        private set
    private val playerCount = lobbyPlayers.size.coerceIn(1, MultiplayerConstants.MAX_PLAYERS)
    var onSoundEvent: ((String) -> Unit)? = null

    init {
        val spacing = if (mode == MultiplayerMode.COOP_BATTLE) 120f else 185f
        val startBase = if (mode == MultiplayerMode.COOP_BATTLE) 200f else (500f - (playerCount - 1) * spacing * 0.5f)
        lobbyPlayers.forEachIndexed { idx, lp ->
            val template = allTemplates.firstOrNull { it.id == lp.characterId } ?: createRiya(0f)
            val f = template.copy(
                id = lp.id,
                name = lp.name,
                isPlayer = true,
                x = (startBase + idx * spacing).coerceIn(90f, 910f),
                y = 0f,
                health = template.maxHealth,
                maxHealth = template.maxHealth,
                energy = 0f,
                state = FighterState.IDLE,
                facingRight = idx < playerCount / 2 || mode == MultiplayerMode.COOP_BATTLE,
                equippedWeaponId = lp.weaponId,
                equippedWeaponLevel = lp.weaponLevel
            )
            fighters.add(f)
            teamById[f.id] = when (fightMatchType) {
                FightMatchType.COOP_BATTLE -> 0
                FightMatchType.ONE_V_TWO -> if (idx == 0) 0 else 1
                FightMatchType.TWO_V_TWO -> lp.teamId.coerceIn(0, 1)
                FightMatchType.PVP_1V1 -> idx
                FightMatchType.FREE_FOR_ALL -> idx
            }
            skillSets[f.id] = CharacterSkillRegistry.forFighter(template)
        }
        if (mode == MultiplayerMode.COOP_BATTLE) {
            spawnCoopWave(1)
        }
    }

    private fun spawnCoopWave(wave: Int) {
        coopWave = wave
        bossPhase = 1
        fighters.removeAll { !it.isPlayer }
        // Balanced co-op difficulty scaled by connected player count
        val scaleHp = 0.85f + playerCount * 0.30f
        when (wave) {
            1 -> {
                val e1 = EnemyRoster300.chapter1HumanEnemies[0].copy(equippedWeaponId = "wooden_stick", equippedWeaponLevel = 1)
                val e2 = EnemyRoster300.chapter2EliteHumanEnemies[0].copy(equippedWeaponId = "tactical_baton", equippedWeaponLevel = 2)
                addAiFighter(e1, "ai_w1_1", 700f, e1.maxHealth * scaleHp, false)
                addAiFighter(e2, "ai_w1_2", 830f, e2.maxHealth * scaleHp, false)
            }
            2 -> {
                val a1 = EnemyRoster300.alienEnemies[0].copy(equippedWeaponId = "plasma_saber", equippedWeaponLevel = 2)
                val c1 = EnemyRoster300.creatureEnemies[0]
                addAiFighter(a1, "ai_w2_1", 690f, a1.maxHealth * scaleHp, false)
                addAiFighter(c1, "ai_w2_2", 830f, c1.maxHealth * scaleHp, false)
            }
            else -> {
                val boss = EnemyRoster300.createFinalBossLevel300()
                val scaledBossHp = (boss.maxHealth * (0.45f + playerCount * 0.22f)).coerceAtLeast(900f)
                addAiFighter(boss, "ai_boss_3", 760f, scaledBossHp, true)
            }
        }
    }

    private fun addAiFighter(template: Fighter, uniqueId: String, x: Float, hp: Float, isBoss: Boolean) {
        val ai = template.copy(
            id = uniqueId,
            isPlayer = false,
            x = x,
            y = 0f,
            health = hp,
            maxHealth = hp,
            energy = 0f,
            state = FighterState.IDLE,
            facingRight = false,
            isBoss = isBoss,
            aiDifficulty = (0.52f + coopWave * 0.14f).coerceAtMost(0.95f)
        )
        fighters.add(ai)
        teamById[ai.id] = 1
        skillSets[ai.id] = CharacterSkillRegistry.forFighter(template)
    }

    fun applyInput(playerId: String, action: String, left: Boolean, right: Boolean, block: Boolean) {
        holdLeft[playerId] = left
        holdRight[playerId] = right
        holdBlock[playerId] = block
        val idx = fighters.indexOfFirst { it.id == playerId }
        if (idx < 0 || matchOver) return
        val f = fighters[idx]
        if (f.state == FighterState.KO || f.state == FighterState.HURT || f.state == FighterState.STAGGERED) return
        val skills = skillSets[playerId] ?: CharacterSkillRegistry.forFighter(f)

        when (action) {
            "JUMP" -> if (f.y <= 0f && !isAttacking(f.state)) {
                fighters[idx] = f.copy(y = 1f, velocityY = 17.5f * skills.jumpBoostMult, state = FighterState.JUMPING)
                onSoundEvent?.invoke("jump")
            }
            "PUNCH" -> if ((cooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state)) {
                val mv = if (!f.equippedWeaponId.isNullOrBlank()) {
                    WeaponCatalog.attackStateFor(f.equippedWeaponId, isHeavy = false)
                } else {
                    val st = punchStep[playerId] ?: 0
                    val next = skills.punchCombo[st % skills.punchCombo.size]
                    punchStep[playerId] = (st + 1) % skills.punchCombo.size
                    next
                }
                startAttack(idx, mv, skills)
            }
            "HEAVY_PUNCH" -> if ((cooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state)) {
                val mv = if (!f.equippedWeaponId.isNullOrBlank()) {
                    WeaponCatalog.attackStateFor(f.equippedWeaponId, isHeavy = true)
                } else {
                    FighterState.STRONG_PUNCH
                }
                startAttack(idx, mv, skills)
            }
            "KICK" -> if ((cooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state)) {
                val st = kickStep[playerId] ?: 0
                val mv = skills.kickCombo[st % skills.kickCombo.size]
                kickStep[playerId] = (st + 1) % skills.kickCombo.size
                startAttack(idx, mv, skills)
            }
            "HEAVY_KICK" -> if ((cooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state)) {
                startAttack(idx, FighterState.HEAVY_KICK, skills)
            }
            "DODGE" -> if ((dodgeCooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state)) {
                val away = if (f.facingRight) -1f else 1f
                fighters[idx] = f.copy(state = FighterState.DODGING, actionTimer = 14, velocityX = away * 11.5f * skills.moveSpeedMult)
                dodgeCooldowns[playerId] = skills.dodgeCooldownSec
                onSoundEvent?.invoke("dodge")
            }
            "SPECIAL" -> if ((specialCooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state) && f.energy >= skills.specialSkill.energyCost) {
                isUltActive[playerId] = false
                specialCooldowns[playerId] = skills.specialSkill.cooldownSec
                startAttack(idx, FighterState.SPECIAL, skills, energyCost = skills.specialSkill.energyCost)
            }
            "ULTIMATE" -> if ((ultCooldowns[playerId] ?: 0f) <= 0f && !isAttacking(f.state) && f.energy >= skills.ultimateSkill.energyCost) {
                isUltActive[playerId] = true
                ultCooldowns[playerId] = skills.ultimateSkill.cooldownSec
                startAttack(idx, FighterState.SPECIAL, skills, energyCost = skills.ultimateSkill.energyCost)
            }
        }
    }

    private fun startAttack(idx: Int, move: FighterState, skills: CharacterSkillSet, energyCost: Float = 0f) {
        val f = fighters[idx]
        val wSpd = WeaponCatalog.findById(f.equippedWeaponId)?.getStatsForLevel(f.equippedWeaponLevel.coerceAtLeast(1))?.attackSpeedMult ?: 1f
        val baseFrames = when (move) {
            FighterState.PUNCHING -> 14
            FighterState.KNIFE_SLASH -> 15
            FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 15
            FighterState.STICK_SWING -> 19
            FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> 20
            FighterState.SPEAR_THRUST -> 18
            FighterState.STAFF_SPIN -> 22
            FighterState.HAMMER_SLAM, FighterState.HEAVY_WEAPON_SWING -> 26
            FighterState.CHAIN_SPIN -> 24
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.COUNTERING -> 18
            FighterState.KICKING, FighterState.FRONT_KICK -> 18
            FighterState.ROUNDHOUSE_KICK -> 20
            FighterState.HEAVY_KICK -> 21
            FighterState.SPECIAL -> 28
            else -> 12
        }
        val adjFrames = (baseFrames / wSpd).roundToInt().coerceIn(8, 30)
        val dir = if (f.facingRight) 1f else -1f
        fighters[idx] = f.copy(
            state = move,
            actionTimer = adjFrames,
            hasAppliedHitThisAttack = false,
            energy = (f.energy - energyCost).coerceIn(0f, f.maxEnergy),
            velocityX = dir * if (move == FighterState.SPECIAL) 6.0f else 4.2f
        )
        cooldowns[f.id] = (6f / wSpd).coerceIn(3f, 8f)
        val swingSfx = when {
            move == FighterState.SPECIAL -> "special"
            WeaponCatalog.isWeaponAttackState(move) -> WeaponCatalog.swingSfxFor(f.equippedWeaponId)
            move == FighterState.STRONG_PUNCH || move == FighterState.HEAVY_KICK || move == FighterState.UPPERCUT -> "heavy"
            move == FighterState.KICKING || move == FighterState.FRONT_KICK || move == FighterState.ROUNDHOUSE_KICK -> "kick"
            else -> "punch"
        }
        onSoundEvent?.invoke(swingSfx)
    }

    fun updatePhysics(dtSec: Float) {
        if (matchOver) return
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val dt60 = dt * 60f
        roundTimer = (roundTimer - dt).coerceAtLeast(0f)

        // Tick cooldowns & energy recovery + player hold inputs
        for (i in fighters.indices) {
            var f = fighters[i]
            val id = f.id
            cooldowns[id] = ((cooldowns[id] ?: 0f) - dt60).coerceAtLeast(0f)
            specialCooldowns[id] = ((specialCooldowns[id] ?: 0f) - dt).coerceAtLeast(0f)
            ultCooldowns[id] = ((ultCooldowns[id] ?: 0f) - dt).coerceAtLeast(0f)
            dodgeCooldowns[id] = ((dodgeCooldowns[id] ?: 0f) - dt).coerceAtLeast(0f)
            if (f.state == FighterState.KO) continue

            val skills = skillSets[id] ?: CharacterSkillRegistry.forFighter(f)
            val newEnergy = (f.energy + skills.energyRecoveryPerSec * dt).coerceAtMost(f.maxEnergy)
            var vx = f.velocityX
            var vy = f.velocityY
            var x = f.x
            var y = f.y
            var st = f.state
            var timer = f.actionTimer

            if (f.isPlayer && !isAttacking(st) && st != FighterState.HURT && st != FighterState.STAGGERED && st != FighterState.DODGING) {
                val hl = holdLeft[id] == true
                val hr = holdRight[id] == true
                val hb = holdBlock[id] == true
                if (hb && y <= 0f) {
                    st = FighterState.BLOCKING; timer = 3; vx *= 0.5f
                } else {
                    if (st == FighterState.BLOCKING) { st = FighterState.IDLE; timer = 0 }
                    if (hl) { vx = -6.6f * skills.moveSpeedMult; if (y <= 0f) st = FighterState.WALKING }
                    else if (hr) { vx = 6.6f * skills.moveSpeedMult; if (y <= 0f) st = FighterState.WALKING }
                    else if (st == FighterState.WALKING && y <= 0f) { st = FighterState.IDLE }
                }
            }

            if (y > 0f || vy > 0f) {
                vy -= 0.92f * dt60
                y += vy * dt60
                if (y <= 0f) {
                    y = 0f; vy = 0f
                    if (st == FighterState.JUMPING) {
                        st = FighterState.IDLE
                        onSoundEvent?.invoke("land")
                    }
                }
            }
            x = (x + vx * dt60).coerceIn(75f, 925f)
            vx *= 0.80f.pow(dt60)
            if (abs(vx) < 0.05f) vx = 0f

            if (timer > 0) {
                timer = (timer - dt60.roundToInt().coerceAtLeast(1)).coerceAtLeast(0)
                if (timer == 0 && st != FighterState.KO) {
                    st = if (y > 0f) FighterState.JUMPING else FighterState.IDLE
                }
            }

            // Face nearest living enemy
            val target = findNearestTarget(i)
            val facing = if (target != null) x <= target.x else f.facingRight
            fighters[i] = f.copy(x = x, y = y, velocityX = vx, velocityY = vy, state = st, actionTimer = timer, energy = newEnergy, facingRight = facing)
        }

        // Intelligent AI for co-op waves (targets different players intelligently)
        if (mode == MultiplayerMode.COOP_BATTLE) {
            updateCoopAi(dt60)
        }

        // Resolve attacks against valid opponents
        resolveHits()

        // Boss phase & Win/Loss evaluation
        if (mode == MultiplayerMode.COOP_BATTLE) {
            val livingPlayers = fighters.count { it.isPlayer && it.state != FighterState.KO }
            val livingEnemies = fighters.filter { !it.isPlayer && it.state != FighterState.KO }
            livingEnemies.firstOrNull { it.isBoss }?.let { b ->
                val r = b.currentHealth / b.maxHealth.coerceAtLeast(1f)
                bossPhase = when { r <= 0.30f -> 3; r <= 0.65f -> 2; else -> 1 }
            }
            if (livingPlayers == 0 || roundTimer <= 0f && livingEnemies.isNotEmpty()) {
                matchOver = true
                winnerLabel = "ENEMIES DEFEATED THE TEAM"
                rewardCoins = 60
            } else if (livingEnemies.isEmpty()) {
                if (coopWave < 3) {
                    spawnCoopWave(coopWave + 1)
                    roundTimer = 99f
                } else {
                    matchOver = true
                    winnerLabel = "TEAM VICTORY! BOSS DEFEATED!"
                    rewardCoins = 320
                }
            }
        } else {
            val living = fighters.filter { it.state != FighterState.KO }
            if (fightMatchType.isTeamBased) {
                val aliveTeams = living.map { teamById[it.id] ?: 0 }.toSet()
                if (aliveTeams.size <= 1 || roundTimer <= 0f) {
                    matchOver = true
                    winnerLabel = when {
                        aliveTeams.size == 1 -> if (aliveTeams.first() == 0) "TEAM A WINS!" else "TEAM B WINS!"
                        living.isEmpty() -> "DRAW!"
                        else -> {
                            val hpA = living.filter { (teamById[it.id] ?: 0) == 0 }.sumOf { it.currentHealth.toInt() }
                            val hpB = living.filter { (teamById[it.id] ?: 0) == 1 }.sumOf { it.currentHealth.toInt() }
                            when {
                                hpA > hpB -> "TEAM A WINS!"
                                hpB > hpA -> "TEAM B WINS!"
                                else -> "DRAW!"
                            }
                        }
                    }
                    rewardCoins = 260
                }
            } else if (living.size <= 1 || roundTimer <= 0f) {
                matchOver = true
                val champ = living.maxByOrNull { it.currentHealth }
                winnerLabel = if (champ != null) "${champ.name.uppercase()} WINS!" else "DRAW!"
                rewardCoins = 240
            }
        }
    }

    private fun updateCoopAi(dt60: Float) {
        // Coordinated multi-enemy turn slot: prevent all enemies attacking simultaneously unfairly
        var activeAttackerCount = fighters.count { !it.isPlayer && isAttacking(it.state) }
        for (i in fighters.indices) {
            val ai = fighters[i]
            if (ai.isPlayer || ai.state == FighterState.KO || ai.state == FighterState.HURT || ai.state == FighterState.STAGGERED) continue
            if (isAttacking(ai.state) && ai.actionTimer > 2) continue
            val t = (aiTimers[ai.id] ?: 0f) + dt60
            if (t < 18f - ai.aiDifficulty * 10f) { aiTimers[ai.id] = t; continue }
            aiTimers[ai.id] = 0f

            val target = findNearestTarget(i) ?: continue
            val dist = abs(ai.x - target.x)
            val skills = skillSets[ai.id] ?: CharacterSkillRegistry.forFighter(ai)
            val style = EnemyCombatProfile.styleFor(ai)
            val hasWeapon = !ai.equippedWeaponId.isNullOrBlank()
            val prefRange = if (hasWeapon) style.preferredRange else 158f

            // If another enemy is already swinging, reposition or jump-over to flank from opposite side!
            if (activeAttackerCount >= 1 && dist < prefRange + 45f) {
                val sideDir = if (ai.x <= target.x) 1f else -1f
                if (ai.y == 0f && Random.nextFloat() < 0.35f) {
                    fighters[i] = ai.copy(y = 2f, velocityY = 22.0f, velocityX = sideDir * 10.8f, state = FighterState.JUMPING)
                } else {
                    fighters[i] = ai.copy(velocityX = -sideDir * 4.5f, state = FighterState.WALKING)
                }
                continue
            }

            if (dist > prefRange) {
                val spd = (4.2f + ai.aiDifficulty * 2.6f) * (if (style == EnemyCombatStyle.AGGRESSIVE) 1.12f else 1.0f)
                fighters[i] = ai.copy(velocityX = if (ai.x > target.x) -spd else spd, state = FighterState.WALKING)
            } else if ((cooldowns[ai.id] ?: 0f) <= 0f) {
                val roll = Random.nextFloat()
                if (hasWeapon && roll < style.weaponBias) {
                    val mv = WeaponCatalog.attackStateFor(ai.equippedWeaponId, isHeavy = roll < 0.28f)
                    startAttack(i, mv, skills)
                    activeAttackerCount++
                } else {
                    when {
                        roll < 0.24f -> { startAttack(i, FighterState.PUNCHING, skills); activeAttackerCount++ }
                        roll < 0.48f -> { startAttack(i, FighterState.STRONG_PUNCH, skills); activeAttackerCount++ }
                        roll < 0.70f -> { startAttack(i, FighterState.ROUNDHOUSE_KICK, skills); activeAttackerCount++ }
                        roll < 0.86f && ai.energy >= 45f -> { startAttack(i, FighterState.SPECIAL, skills, 45f); activeAttackerCount++ }
                        else -> fighters[i] = ai.copy(state = FighterState.BLOCKING, actionTimer = 14)
                    }
                }
            }
        }
    }

    private fun resolveHits() {
        for (aIdx in fighters.indices) {
            val atk = fighters[aIdx]
            if (!isAttacking(atk.state) || atk.hasAppliedHitThisAttack || atk.state == FighterState.KO) continue
            if (atk.actionTimer !in 2..18) continue

            val wStats = WeaponCatalog.findById(atk.equippedWeaponId)?.getStatsForLevel(atk.equippedWeaponLevel.coerceAtLeast(1))
            val atkSkills = skillSets[atk.id] ?: CharacterSkillRegistry.forFighter(atk)
            val isWeaponMove = WeaponCatalog.isWeaponAttackState(atk.state) && !atk.equippedWeaponId.isNullOrBlank()
            val actionTotal = when (atk.state) {
                FighterState.KNIFE_SLASH -> 15f
                FighterState.STICK_SWING -> 19f
                FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> 20f
                FighterState.SPEAR_THRUST -> 18f
                FighterState.STAFF_SPIN -> 22f
                FighterState.CHAIN_SPIN -> 24f
                FighterState.HAMMER_SLAM, FighterState.HEAVY_WEAPON_SWING -> 26f
                else -> 18f
            }
            val adjTotal = (actionTotal / (wStats?.attackSpeedMult ?: 1f)).coerceAtLeast(8f)
            val progress = (1f - (atk.actionTimer / adjTotal)).coerceIn(0f, 1f)
            val bladeSpan = if (isWeaponMove) {
                WeaponCatalog.computeActiveBladeSpan(atk.equippedWeaponId, atk.equippedWeaponLevel, progress, atk.state)
            } else null
            if (isWeaponMove && bladeSpan == null) continue
            val minRange = bladeSpan?.first ?: 0f
            val range = bladeSpan?.second ?: ((if (atk.state == FighterState.SPECIAL) 245f else 165f) + (wStats?.rangeBonus ?: 0f))

            for (dIdx in fighters.indices) {
                if (dIdx == aIdx) continue
                val def = fighters[dIdx]
                if (def.state == FighterState.KO) continue
                // Friendly fire OFF in Co-op, 2v2, and 1v2 team modes!
                if (areAllies(atk, def)) continue
                val dist = abs(atk.x - def.x)
                val facingHit = if (atk.facingRight) def.x >= atk.x - 16f else def.x <= atk.x + 16f
                if (dist in minRange..range && facingHit) {
                    fighters[aIdx] = fighters[aIdx].copy(hasAppliedHitThisAttack = true, energy = (atk.energy + 14f).coerceAtMost(atk.maxEnergy))
                    if (def.state == FighterState.DODGING) break
                    val baseDmg = when (atk.state) {
                        FighterState.PUNCHING -> CombatBalanceConfig.normalPunchDamage
                        FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> CombatBalanceConfig.hookDamage
                        FighterState.KNIFE_SLASH -> CombatBalanceConfig.hookDamage
                        FighterState.STICK_SWING -> CombatBalanceConfig.normalKickDamage + 1f
                        FighterState.SWORD_SLASH, FighterState.DUAL_SLASH -> CombatBalanceConfig.uppercutDamage
                        FighterState.SPEAR_THRUST -> CombatBalanceConfig.uppercutDamage + 1f
                        FighterState.STAFF_SPIN -> CombatBalanceConfig.heavyKickDamage
                        FighterState.CHAIN_SPIN -> CombatBalanceConfig.heavyKickDamage + 1f
                        FighterState.HAMMER_SLAM, FighterState.HEAVY_WEAPON_SWING -> CombatBalanceConfig.heavyKickDamage + 2f
                        FighterState.STRONG_PUNCH -> CombatBalanceConfig.heavyPunchDamage
                        FighterState.UPPERCUT -> CombatBalanceConfig.uppercutDamage
                        FighterState.KICKING -> CombatBalanceConfig.normalKickDamage
                        FighterState.FRONT_KICK -> CombatBalanceConfig.frontKickDamage
                        FighterState.ROUNDHOUSE_KICK -> CombatBalanceConfig.roundhouseKickDamage
                        FighterState.HEAVY_KICK -> CombatBalanceConfig.heavyKickDamage
                        FighterState.COUNTERING -> CombatBalanceConfig.counterDamage
                        FighterState.SPECIAL -> CombatBalanceConfig.specialAttackDamage *
                            if (isUltActive[atk.id] == true) atkSkills.ultimateSkill.damageMultiplier else atkSkills.specialSkill.damageMultiplier
                        else -> CombatBalanceConfig.normalPunchDamage
                    }
                    val weaponDmg = wStats?.damageBonus ?: 0f
                    var dmg = ((baseDmg + weaponDmg) * (atk.attackPower / 10f) - def.defense).coerceAtLeast(2f)
                    if (def.state == FighterState.BLOCKING) {
                        val defSkills = skillSets[def.id] ?: CharacterSkillRegistry.forFighter(def)
                        dmg = (dmg * 0.25f * (1f - defSkills.blockChipReduction)).coerceAtLeast(1f)
                    }
                    val newHp = (def.health - dmg).coerceIn(0f, def.maxHealth)
                    val push = if (atk.x < def.x) 9f else -9f
                    fighters[dIdx] = def.copy(
                        health = newHp,
                        state = if (newHp <= 0f) FighterState.KO else if (def.state == FighterState.BLOCKING) FighterState.BLOCKING else FighterState.HURT,
                        actionTimer = if (newHp <= 0f) 0 else 12,
                        velocityX = push
                    )
                    val impactSfx = when {
                        newHp <= 0f -> "ko"
                        def.state == FighterState.BLOCKING -> "block"
                        isWeaponMove -> WeaponCatalog.impactSfxFor(atk.equippedWeaponId)
                        atk.state == FighterState.STRONG_PUNCH || atk.state == FighterState.HEAVY_KICK || atk.state == FighterState.SPECIAL -> "heavy"
                        else -> "hit"
                    }
                    onSoundEvent?.invoke(impactSfx)
                    break
                }
            }
        }
    }

    private fun findNearestTarget(idx: Int): Fighter? {
        val me = fighters[idx]
        var best: Fighter? = null
        var bestScore = Float.MAX_VALUE
        for (j in fighters.indices) {
            if (j == idx) continue
            val cand = fighters[j]
            if (cand.state == FighterState.KO) continue
            if (areAllies(me, cand)) continue
            val score = abs(me.x - cand.x) + if (!me.isPlayer && cand.health < 90f) -40f else 0f
            if (score < bestScore) { bestScore = score; best = cand }
        }
        return best
    }

    private fun areAllies(a: Fighter, b: Fighter): Boolean {
        if (mode == MultiplayerMode.COOP_BATTLE) return a.isPlayer == b.isPlayer
        if (!fightMatchType.isTeamBased) return false
        return (teamById[a.id] ?: -1) == (teamById[b.id] ?: -2)
    }

    private fun isAttacking(s: FighterState): Boolean =
        s == FighterState.PUNCHING || s == FighterState.STRONG_PUNCH || s == FighterState.UPPERCUT ||
            s == FighterState.HOOK_LEFT || s == FighterState.HOOK_RIGHT || s == FighterState.KICKING ||
            s == FighterState.KNIFE_SLASH || s == FighterState.STICK_SWING ||
            s == FighterState.SWORD_SLASH || s == FighterState.DUAL_SLASH ||
            s == FighterState.SPEAR_THRUST || s == FighterState.STAFF_SPIN ||
            s == FighterState.HAMMER_SLAM || s == FighterState.CHAIN_SPIN ||
            s == FighterState.HEAVY_WEAPON_SWING ||
            s == FighterState.FRONT_KICK || s == FighterState.ROUNDHOUSE_KICK || s == FighterState.HEAVY_KICK ||
            s == FighterState.COUNTERING || s == FighterState.SPECIAL

    fun exportNetStates(): List<CombatFighterNetState> = fighters.map { f ->
        CombatFighterNetState(
            id = f.id, name = f.name, characterId = if (f.isPlayer) resolveCharId(f) else f.id,
            weaponId = f.equippedWeaponId, weaponLevel = f.equippedWeaponLevel,
            isAi = !f.isPlayer, isBoss = f.isBoss,
            x = f.x, y = f.y, hp = f.currentHealth, maxHp = f.maxHealth,
            energy = f.energy, maxEnergy = f.maxEnergy,
            stateName = f.state.name, facingRight = f.facingRight,
            actionTimer = f.actionTimer, alive = f.state != FighterState.KO,
            speciesName = f.species.name, archetypeName = f.archetype.name,
            primaryColorArgb = f.primaryColor.toArgb(),
            secondaryColorArgb = f.secondaryColor.toArgb(),
            accentColorArgb = f.accentColor.toArgb(),
            teamId = teamById[f.id] ?: 0
        )
    }

    private fun resolveCharId(f: Fighter): String =
        allTemplates.firstOrNull { it.clothingStyle == f.clothingStyle }?.id ?: "riya"
}
