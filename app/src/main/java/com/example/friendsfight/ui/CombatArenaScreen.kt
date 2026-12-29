package com.example.friendsfight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.friendsfight.engine3d.FightingArenaGLView
import com.example.friendsfight.game.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CombatArenaScreen(
    selectedVillain: Fighter,
    levelConfig: LevelConfig? = null,
    onBackToMenu: () -> Unit,
    onMatchOver: (isWinner: Boolean, stars: Int, coins: Int) -> Unit
) {
    val context = LocalContext.current
    val arenaTheme = levelConfig?.arenaTheme ?: ArenaTheme.CITY_ARENA
    val fightLocationBn = levelConfig?.locationNameBn ?: BanglaLocationCatalog.fightLocationForLevel(1)
    val engine = remember(selectedVillain, arenaTheme, fightLocationBn) { GameEngine(selectedVillain, context, arenaTheme, fightLocationBn) }
    val levelRepository = remember { LevelRepository(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(engine) {
        engine.startMatch()
        var lastTime = 0L
        while (true) {
            withFrameNanos { time ->
                if (lastTime != 0L) {
                    val dt = ((time - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.updatePhysics(dt)
                }
                lastTime = time
            }
        }
    }

    DisposableEffect(lifecycleOwner, engine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> engine.setPaused(true)
                Lifecycle.Event.ON_RESUME -> engine.setPaused(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.stopGame()
        }
    }

    val isPlayerWinner = engine.matchStatus == MatchStatus.ROUND_OVER &&
        engine.player.currentHealth >= engine.opponent.currentHealth

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A081D))
    ) {
        // Real 3D OpenGL ES 3.0 Fighting Arena & Skeletal Fighters
        FightingArenaGLView(
            engine = engine,
            arenaTheme = levelConfig?.arenaTheme ?: ArenaTheme.CITY_ARENA,
            modifier = Modifier.fillMaxSize()
        )

        // Lightweight floating damage numbers & impact rings overlay
        HitEffectsOverlay(
            hitEffects = engine.hitEffects,
            frameTick = engine.frameTick,
            modifier = Modifier.fillMaxSize()
        )

        // Compact translucent Bengali notification bar BELOW health bars (never covers fighters!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CombatHud(
                playerName = engine.player.name,
                playerHealth = engine.player.currentHealth,
                playerMaxHealth = engine.player.maxHealth,
                playerEnergy = engine.player.energy,
                playerMaxEnergy = engine.player.maxEnergy,
                opponentName = engine.opponent.name,
                opponentHealth = engine.opponent.currentHealth,
                opponentMaxHealth = engine.opponent.maxHealth,
                opponentEnergy = engine.opponent.energy,
                opponentMaxEnergy = engine.opponent.maxEnergy,
                opponentIsBoss = engine.opponent.isBoss || engine.opponent.id == "fardin",
                bossPhase = engine.bossPhase,
                difficultyLabel = levelConfig?.let { "CH.${it.chapter.chapterNumber} • ${it.difficultyTier.label}" },
                arenaLabel = buildString {
                    append(fightLocationBn)
                    append(" • ")
                    append(engine.playerSkillSet.fightingStyleName)
                    engine.player.equippedWeaponId?.let { wId ->
                        WeaponCatalog.findById(wId)?.let { append(" • ${it.name} Lv.${engine.player.equippedWeaponLevel}") }
                    }
                },
                comboCount = engine.playerComboCount,
                playerStaminaRatio = engine.playerStaminaRatio,
                playerBalanceRatio = engine.playerBalanceRatio,
                opponentStaminaRatio = engine.opponentStaminaRatio,
                opponentBalanceRatio = engine.opponentBalanceRatio,
                counterReady = engine.playerCounterReady,
                roundTimer = engine.roundTimer,
                onRestart = { engine.startMatch() },
                onBack = onBackToMenu
            )

            AnimatedVisibility(
                visible = engine.banglaAnnouncementText.isNotEmpty() && engine.matchStatus == MatchStatus.FIGHTING,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xBB101624),
                    border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.72f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = engine.banglaAnnouncementText,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (engine.roundMessage.isNotEmpty() && engine.matchStatus != MatchStatus.ROUND_OVER) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Text(
                        text = engine.roundMessage,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.displayMedium,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        if (engine.matchStatus == MatchStatus.FIGHTING || engine.matchStatus == MatchStatus.READY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                VirtualAnalogJoystick(
                    engine = engine,
                    modifier = Modifier.align(Alignment.BottomStart)
                )

                RightActionCluster(
                    engine = engine,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
        }

        if (engine.matchStatus == MatchStatus.ROUND_OVER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .wrapContentHeight(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B33)),
                    border = BorderStroke(2.dp, if (isPlayerWinner) Color(0xFFFFD700) else Color(0xFFE94560))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Text(
                            text = engine.roundMessage,
                            style = MaterialTheme.typography.displaySmall,
                            color = if (isPlayerWinner) Color(0xFFFFD700) else Color(0xFFE94560),
                            fontWeight = FontWeight.ExtraBold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = engine.winnerText,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        val healthPercent = (engine.player.currentHealth / engine.player.maxHealth).coerceIn(0f, 1f)
                        val stars = when {
                            healthPercent >= 0.7f -> 3
                            healthPercent >= 0.35f -> 2
                            else -> 1
                        }
                        val coins = levelConfig?.coinReward ?: 50

                        if (isPlayerWinner) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(3) { index ->
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (index < stars) Color(0xFFFFD700) else Color.Gray,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Reward: +$coins Coins",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { engine.startMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F3460)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("REMATCH", color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (isPlayerWinner) {
                                        levelRepository.recordMatchVictory(levelConfig, stars, coins)
                                    }
                                    onMatchOver(isPlayerWinner, stars, if (levelConfig != null) coins else 50)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isPlayerWinner) Color(0xFFFFD700) else Color(0xFFE94560)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = if (isPlayerWinner) "CONTINUE" else "EXIT MATCH",
                                    color = if (isPlayerWinner) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HitEffectsOverlay(
    hitEffects: List<HitEffect>,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        android.graphics.Paint().apply {
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
            setShadowLayer(8f, 0f, 0f, android.graphics.Color.BLACK)
        }
    }
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val canvasWidth = size.width
        val canvasHeight = size.height
        val groundY = canvasHeight * 0.78f
        val unitScale = (canvasHeight / 540f).coerceIn(0.75f, 3.0f)

        for (effect in hitEffects) {
            val screenX = (effect.x / 1000f) * canvasWidth
            val floatOffset = (1f - effect.alpha) * 85f * unitScale
            val effectY = groundY - effect.y * unitScale - floatOffset
            val fxScale = effect.scale * unitScale * (if (effect.isBossImpact) 1.24f else 1f)

            drawCircle(
                color = effect.color.copy(alpha = (effect.alpha * 0.85f).coerceIn(0f, 1f)),
                radius = 36f * fxScale,
                center = Offset(screenX, effectY),
                style = Stroke(width = 4.5f * unitScale)
            )
            for (i in 0..7) {
                val angle = i * 45f * (3.14159f / 180f)
                val startDist = 16f * fxScale
                val endDist = 44f * fxScale
                drawLine(
                    color = effect.color.copy(alpha = effect.alpha),
                    start = Offset(screenX + cos(angle) * startDist, effectY + sin(angle) * startDist),
                    end = Offset(screenX + cos(angle) * endDist, effectY + sin(angle) * endDist),
                    strokeWidth = 3.2f * unitScale
                )
            }

            textPaint.color = effect.color.toArgb()
            textPaint.textSize = (42f * fxScale).coerceAtLeast(32f)
            textPaint.alpha = (effect.alpha * 255).toInt().coerceIn(0, 255)
            drawContext.canvas.nativeCanvas.drawText(effect.text, screenX, effectY - 18f * unitScale, textPaint)
        }
    }
}

@Composable
fun CombatHud(
    playerName: String,
    playerHealth: Float,
    playerMaxHealth: Float,
    playerEnergy: Float,
    playerMaxEnergy: Float,
    opponentName: String,
    opponentHealth: Float,
    opponentMaxHealth: Float,
    opponentEnergy: Float,
    opponentMaxEnergy: Float,
    opponentIsBoss: Boolean,
    bossPhase: Int = 1,
    difficultyLabel: String? = null,
    arenaLabel: String? = null,
    comboCount: Int = 0,
    playerStaminaRatio: Float = 1f,
    playerBalanceRatio: Float = 1f,
    opponentStaminaRatio: Float = 1f,
    opponentBalanceRatio: Float = 1f,
    counterReady: Boolean = false,
    roundTimer: Int,
    onRestart: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            FighterHudInfo(
                name = playerName,
                health = playerHealth,
                maxHealth = playerMaxHealth,
                energy = playerEnergy,
                maxEnergy = playerMaxEnergy,
                staminaRatio = playerStaminaRatio,
                balanceRatio = playerBalanceRatio,
                isBoss = false,
                isLeft = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp)) {
                if (comboCount >= 2) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCCFF6F00),
                        border = BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Text(
                            text = "$comboCount HIT COMBO!",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                if (counterReady) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xDD00838F),
                        border = BorderStroke(1.dp, Color(0xFF00E5FF))
                    ) {
                        Text(
                            text = "COUNTER!",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            if (difficultyLabel != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xAA0F3460),
                    border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.7f)),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = difficultyLabel.uppercase(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (arenaLabel != null) {
                Text(
                    text = arenaLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF80D8FF),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF162447),
                modifier = Modifier.size(48.dp),
                border = BorderStroke(2.dp, Color(0xFFFFD700))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$roundTimer",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                IconButton(onClick = onRestart, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Restart", tint = Color.White)
                }
                IconButton(onClick = onBack, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "Exit", tint = Color.White)
                }
            }
        }

        FighterHudInfo(
            name = opponentName,
            health = opponentHealth,
            maxHealth = opponentMaxHealth,
            energy = opponentEnergy,
            maxEnergy = opponentMaxEnergy,
            staminaRatio = opponentStaminaRatio,
            balanceRatio = opponentBalanceRatio,
            isBoss = opponentIsBoss,
            bossPhase = bossPhase,
            isLeft = false,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun FighterHudInfo(
    name: String,
    health: Float,
    maxHealth: Float,
    energy: Float,
    maxEnergy: Float,
    staminaRatio: Float = 1f,
    balanceRatio: Float = 1f,
    isBoss: Boolean,
    bossPhase: Int = 1,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    val safeMax = maxHealth.coerceAtLeast(1f)
    val currentHp = health.coerceIn(0f, safeMax)
    val healthFraction = (currentHp / safeMax).coerceIn(0f, 1f)
    val energyFraction = (energy / maxEnergy.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val isCritical = healthFraction in 0.001f..0.25f
    val isSpecialReady = energy >= 50f

    val hpPrimaryColor by animateColorAsState(
        targetValue = if (isCritical) Color(0xFFD32F2F) else Color(0xFF2E7D32),
        label = "hpPrimary"
    )
    val hpHighlightColor by animateColorAsState(
        targetValue = if (isCritical) Color(0xFFFF5252) else Color(0xFF66BB6A),
        label = "hpHighlight"
    )
    // Classic fighting-game trailing damage ghost bar (lags cleanly behind sudden chunk hits!)
    val trailingHealthFraction by animateFloatAsState(
        targetValue = healthFraction,
        animationSpec = tween(durationMillis = 520, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "trailingHp"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isBoss) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (bossPhase >= 3) Color(0xFFFF1744) else Color(0xFFFFD700)
                ) {
                    Text(
                        text = if (bossPhase > 1) "BOSS P$bossPhase" else "BOSS",
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bossPhase >= 3) Color.White else Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            if (isCritical && isLeft) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFFD50000)
                ) {
                    Text(
                        text = "CRITICAL!",
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(
                text = "$name ${currentHp.toInt()} / ${safeMax.toInt()} HP",
                style = MaterialTheme.typography.titleMedium,
                color = if (isCritical) Color(0xFFFF8A80) else Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Segmented Health Bar:
        // Lost-health background = YELLOW (#FFD600)
        // Remaining health = GREEN (transitions to RED at critical <=25%)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFFD600))
                .border(
                    1.5.dp,
                    if (isCritical) Color(0xFFFF5252) else Color.White.copy(alpha = 0.85f),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
        ) {
            // Trailing ghost damage bar showing recent chunk lost
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(trailingHealthFraction.coerceAtLeast(healthFraction))
                    .background(Color(0xFFFF5252).copy(alpha = 0.72f))
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(healthFraction)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(hpPrimaryColor, hpHighlightColor)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isLeft) Arrangement.Start else Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(9.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF141828))
                    .border(
                        0.8.dp,
                        if (isSpecialReady) Color(0xFFFFD700) else Color.White.copy(alpha = 0.25f),
                        RoundedCornerShape(4.dp)
                    ),
                contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(energyFraction)
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isSpecialReady) {
                                    listOf(Color(0xFF00E5FF), Color(0xFFFFD700))
                                } else {
                                    listOf(Color(0xFF00B0FF), Color(0xFF00E5FF))
                                }
                            )
                        )
                )
            }
            if (isSpecialReady) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "SPECIAL!",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        // Compact Stamina & Guard/Balance dual micro-bars so players read fatigue & knockdown risk clearly
        Row(
            modifier = Modifier.fillMaxWidth(0.72f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xAA141828)),
                contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(staminaRatio.coerceIn(0f, 1f)).background(Color(0xFF69F0AE)))
            }
            Box(
                modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xAA141828)),
                contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(balanceRatio.coerceIn(0f, 1f))
                        .background(if (balanceRatio < 0.35f) Color(0xFFFF5252) else Color(0xFFFFB300))
                )
            }
        }
    }
}

@Composable
fun VirtualAnalogJoystick(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val outerSize = 132.dp
    val maxRadiusPxRef = remember { mutableFloatStateOf(120f) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(outerSize)
            .pointerInput(engine) {
                maxRadiusPxRef.floatValue = (size.width * 0.34f).coerceAtLeast(36f)
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val center = Offset(size.width / 2f, size.height / 2f)
                        isDragging = true

                        var verticalLatched = false

                        fun updateStick(pos: Offset) {
                            val delta = pos - center
                            val dist = kotlin.math.hypot(delta.x, delta.y)
                            val maxR = maxRadiusPxRef.floatValue
                            val clamped = if (dist > maxR) delta * (maxR / dist) else delta
                            knobOffset = clamped
                            val nx = (clamped.x / maxR).coerceIn(-1f, 1f)
                            val ny = (clamped.y / maxR).coerceIn(-1f, 1f)
                            // Deadzone prevents unintended jitter when tapping near center
                            if (kotlin.math.abs(nx) < 0.22f) {
                                engine.analogMoveX = 0f
                                engine.isHoldingLeft = false
                                engine.isHoldingRight = false
                            } else {
                                engine.analogMoveX = nx
                                engine.isHoldingLeft = nx < 0f
                                engine.isHoldingRight = nx > 0f
                            }
                            // Edge-triggered vertical tilt so holding diagonal-up never spams jump/duck
                            if (!verticalLatched) {
                                if (ny < -0.64f) {
                                    verticalLatched = true
                                    engine.playerJump()
                                } else if (ny > 0.64f) {
                                    verticalLatched = true
                                    engine.playerDuck()
                                }
                            } else if (kotlin.math.abs(ny) < 0.35f) {
                                verticalLatched = false
                            }
                        }

                        updateStick(down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == pointerId }
                            if (change == null || !change.pressed) {
                                isDragging = false
                                knobOffset = Offset.Zero
                                engine.analogMoveX = 0f
                                engine.isHoldingLeft = false
                                engine.isHoldingRight = false
                                break
                            }
                            updateStick(change.position)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            drawCircle(Color(0x660B1D33), radius = r, center = c)
            drawCircle(
                if (isDragging) Color(0xFF40C4FF) else Color(0x9980D8FF),
                radius = r - 3f,
                center = c,
                style = Stroke(width = 4f)
            )
            // Subtle compass ticks
            for (angle in intArrayOf(0, 90, 180, 270)) {
                val rad = angle * kotlin.math.PI / 180.0
                val tx = c.x + (kotlin.math.cos(rad) * (r * 0.78f)).toFloat()
                val ty = c.y + (kotlin.math.sin(rad) * (r * 0.78f)).toFloat()
                drawCircle(Color(0xAA80D8FF), radius = 4f, center = Offset(tx, ty))
            }
            // Inner glowing analog thumbstick knob
            val knobPos = c + knobOffset
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFF80D8FF), Color(0xFF0288D1), Color(0xFF0D47A1)),
                    center = knobPos,
                    radius = r * 0.42f
                ),
                radius = r * 0.36f,
                center = knobPos
            )
            drawCircle(Color.White.copy(alpha = 0.85f), radius = r * 0.36f, center = knobPos, style = Stroke(3f))
        }
    }
}

@Composable
fun RightActionCluster(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val sp = engine.playerSkillSet.specialSkill
    val ult = engine.playerSkillSet.ultimateSkill
    val canSpecial = engine.player.energy >= sp.energyCost && engine.playerSpecialCooldown <= 0f
    val canUltimate = engine.player.energy >= ult.energyCost && engine.playerUltimateCooldown <= 0f
    val spLabel = if (engine.playerSpecialCooldown > 0.1f) "${engine.playerSpecialCooldown.toInt() + 1}s" else "SPECIAL"
    val ultLabel = if (engine.playerUltimateCooldown > 0.1f) "${engine.playerUltimateCooldown.toInt() + 1}s" else "ULT"

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PressHoldButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                label = "JUMP",
                color = Color(0xFF1F4068),
                size = 54.dp,
                onPressDown = { engine.playerJump() },
                onRelease = {}
            )
            PressHoldButton(
                icon = Icons.Rounded.FlashOn,
                label = "ATTACK",
                color = Color(0xFFE94560),
                size = 62.dp,
                onPressDown = { engine.playerPunch() },
                onRelease = {}
            )
            PressHoldButton(
                icon = Icons.Rounded.FitnessCenter,
                label = "HEAVY",
                color = Color(0xFFD32F2F),
                size = 58.dp,
                onPressDown = { engine.playerStrongPunch() },
                onRelease = {}
            )
            PressHoldButton(
                icon = Icons.Rounded.AutoAwesome,
                label = ultLabel,
                color = if (canUltimate) Color(0xFFFFAB00) else Color(0xFF2D2F45),
                size = 50.dp,
                enabled = true,
                isGlowing = canUltimate,
                onPressDown = { engine.playerUltimate() },
                onRelease = {}
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PressHoldButton(
                icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                label = "DASH",
                color = Color(0xFF00897B),
                size = 54.dp,
                onPressDown = { engine.playerDodge() },
                onRelease = {}
            )
            PressHoldButton(
                icon = Icons.Rounded.Shield,
                label = "BLOCK",
                color = Color(0xFF2196F3),
                size = 56.dp,
                onPressDown = { engine.isHoldingBlock = true },
                onRelease = {
                    engine.isHoldingBlock = false
                    engine.playerBlock(false)
                }
            )
            PressHoldButton(
                icon = Icons.Rounded.SportsMartialArts,
                label = "KICK",
                color = Color(0xFFFF9800),
                size = 54.dp,
                onPressDown = { engine.playerKick() },
                onRelease = {}
            )
            PressHoldButton(
                icon = Icons.Rounded.LocalFireDepartment,
                label = spLabel,
                color = if (canSpecial) Color(0xFF00E5FF) else Color(0xFF3E4259),
                size = 62.dp,
                enabled = true,
                isGlowing = canSpecial,
                onPressDown = { engine.playerSpecial() },
                onRelease = {}
            )
        }
    }
}

@Composable
fun PressHoldButton(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 62.dp,
    enabled: Boolean = true,
    isGlowing: Boolean = false,
    onPressDown: () -> Unit,
    onRelease: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "pressScale"
    )

    Surface(
        modifier = modifier
            .size(size)
            .scale(scale)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        onPressDown()
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                            if (change == null || !change.pressed) {
                                isPressed = false
                                onRelease()
                                break
                            }
                        }
                    }
                }
            },
        shape = CircleShape,
        color = if (isPressed) Color.White.copy(alpha = 0.36f).compositeOver(color) else color.copy(alpha = 0.62f),
        border = BorderStroke(
            width = if (isGlowing || isPressed) 2.5.dp else 1.5.dp,
            color = if (isGlowing) Color(0xFFFFD700) else Color.White.copy(alpha = if (isPressed) 0.95f else 0.62f)
        ),
        shadowElevation = if (isPressed) 1.dp else 4.dp
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size((size.value * 0.42f).dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = (size.value * 0.16f).sp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
