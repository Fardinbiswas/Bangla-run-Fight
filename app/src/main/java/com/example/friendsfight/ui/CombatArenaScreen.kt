package com.example.friendsfight.ui

import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.game.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CombatArenaScreen(
    selectedVillain: Fighter,
    levelConfig: LevelConfig? = null,
    onBackToMenu: () -> Unit,
    onMatchOver: (isWinner: Boolean, stars: Int, coins: Int) -> Unit
) {
    val context = LocalContext.current
    val engine = remember(selectedVillain) { GameEngine(selectedVillain, context) }
    val levelRepository = remember { LevelRepository(context) }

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

    DisposableEffect(engine) {
        onDispose {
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
        ArenaCanvas(
            player = engine.player,
            opponent = engine.opponent,
            hitEffects = engine.hitEffects,
            screenShake = engine.screenShakeAmount,
            frameTick = engine.frameTick,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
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
                opponentIsBoss = engine.opponent.id == "fardin",
                roundTimer = engine.roundTimer,
                onRestart = { engine.startMatch() },
                onBack = onBackToMenu
            )
        }

        if (engine.banglaAnnouncementText.isNotEmpty() && engine.matchStatus == MatchStatus.FIGHTING) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 85.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEE880E4F),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Text(
                        text = engine.banglaAnnouncementText,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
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
                    color = Color.Black.copy(alpha = 0.68f),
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
                LeftDPad(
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
                    .background(Color.Black.copy(alpha = 0.76f)),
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
                                    if (isPlayerWinner && levelConfig != null) {
                                        levelRepository.setLevelUnlocked(levelConfig.levelNumber + 1)
                                        levelRepository.setStarsEarned(levelConfig.levelNumber, stars)
                                        levelRepository.addCoins(coins)
                                    } else if (isPlayerWinner) {
                                        levelRepository.addCoins(50)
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
    roundTimer: Int,
    onRestart: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FighterHudInfo(
            name = playerName,
            health = playerHealth,
            maxHealth = playerMaxHealth,
            energy = playerEnergy,
            maxEnergy = playerMaxEnergy,
            isBoss = false,
            isLeft = true,
            modifier = Modifier.weight(1f)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF162447),
                modifier = Modifier.size(50.dp),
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
                    Icon(Icons.Rounded.ExitToApp, contentDescription = "Exit", tint = Color.White)
                }
            }
        }

        FighterHudInfo(
            name = opponentName,
            health = opponentHealth,
            maxHealth = opponentMaxHealth,
            energy = opponentEnergy,
            maxEnergy = opponentMaxEnergy,
            isBoss = opponentIsBoss,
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
    isBoss: Boolean,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    val safeMax = maxHealth.coerceAtLeast(1f)
    val currentHp = health.coerceIn(0f, safeMax)
    val healthFraction = (currentHp / safeMax).coerceIn(0f, 1f)
    val energyFraction = (energy / maxEnergy.coerceAtLeast(1f)).coerceIn(0f, 1f)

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
                    color = Color(0xFFFFD700)
                ) {
                    Text(
                        text = "BOSS",
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(
                text = "$name ${currentHp.toInt()} / ${safeMax.toInt()} HP",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Two-layer HP bar:
        // Base layer (full width) = YELLOW (lost HP)
        // Top layer (healthFraction width) = GREEN (remaining HP)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFFD600))
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp)),
            contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(healthFraction)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF2E7D32), Color(0xFF4CAF50), Color(0xFF66BB6A))
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF141828))
                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp)),
            contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(energyFraction)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF00B0FF), Color(0xFF00E5FF), Color(0xFF80D8FF))
                        )
                    )
            )
        }
    }
}

@Composable
fun ArenaCanvas(
    player: Fighter,
    opponent: Fighter,
    hitEffects: List<HitEffect>,
    screenShake: Float,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Read frameTick so Canvas invalidates smoothly at 60/120Hz
        val animPhase = (frameTick % 10000L).toFloat()
        val canvasWidth = size.width
        val canvasHeight = size.height
        val groundY = canvasHeight * 0.86f
        val unitScale = (canvasHeight / 540f).coerceIn(0.75f, 3.0f)

        val shakeX = if (screenShake > 0f) (Random.nextFloat() - 0.5f) * screenShake * 2f else 0f
        val shakeY = if (screenShake > 0f) (Random.nextFloat() - 0.5f) * screenShake * 2f else 0f

        withTransform({
            translate(left = shakeX, top = shakeY)
        }) {
            drawHighDetailArena(canvasWidth, canvasHeight, groundY)

            val playerScreenX = (player.x / 1000f) * canvasWidth
            val opponentScreenX = (opponent.x / 1000f) * canvasWidth

            drawFighterDropShadow(playerScreenX, player.y * unitScale, groundY, unitScale * (player.scaleFactor / 2.8f))
            drawFighterDropShadow(opponentScreenX, opponent.y * unitScale, groundY, unitScale * (opponent.scaleFactor / 2.8f))

            drawDetailedHumanFighter(
                fighter = player,
                screenX = playerScreenX,
                groundY = groundY,
                unitScale = unitScale * (player.scaleFactor / 2.8f),
                animPhase = animPhase
            )
            drawDetailedHumanFighter(
                fighter = opponent,
                screenX = opponentScreenX,
                groundY = groundY,
                unitScale = unitScale * (opponent.scaleFactor / 2.8f),
                animPhase = animPhase
            )

            hitEffects.forEach { effect ->
                val effectScreenX = (effect.x / 1000f) * canvasWidth
                drawHitFeedbackFX(effect, effectScreenX, groundY, unitScale)
            }
        }
    }
}

private fun DrawScope.drawHighDetailArena(width: Float, height: Float, groundY: Float) {
    // Rich stadium night sky
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF060412),
                Color(0xFF151232),
                Color(0xFF281C4D)
            ),
            startY = 0f,
            endY = groundY
        ),
        size = Size(width, groundY)
    )

    // Stadium floodlights & spotlight beams
    val spotColors = listOf(Color(0x2EFFD700), Color(0x00FFD700))
    val pathLeftSpot = Path().apply {
        moveTo(width * 0.16f, 0f)
        lineTo(width * 0.02f, groundY)
        lineTo(width * 0.48f, groundY)
        close()
    }
    drawPath(pathLeftSpot, brush = Brush.verticalGradient(spotColors, startY = 0f, endY = groundY))

    val pathRightSpot = Path().apply {
        moveTo(width * 0.84f, 0f)
        lineTo(width * 0.52f, groundY)
        lineTo(width * 0.98f, groundY)
        close()
    }
    drawPath(pathRightSpot, brush = Brush.verticalGradient(spotColors, startY = 0f, endY = groundY))

    // Distant Dhaka city skyline silhouette
    val buildingCount = 16
    val bWidth = width / buildingCount
    for (i in 0 until buildingCount) {
        val bHeight = height * (0.14f + ((i * 37) % 15) * 0.014f)
        drawRect(
            color = Color(0xFF110E28),
            topLeft = Offset(i * bWidth, groundY - bHeight - height * 0.10f),
            size = Size(bWidth - 3f, bHeight)
        )
        // Subtle lit building windows
        if (i % 2 == 0) {
            drawRect(
                color = Color(0xFFFFD700).copy(alpha = 0.25f),
                topLeft = Offset(i * bWidth + bWidth * 0.25f, groundY - bHeight - height * 0.06f),
                size = Size(bWidth * 0.22f, bWidth * 0.22f)
            )
        }
    }

    // Arena ring pillars
    drawRect(color = Color(0xFF1F1B3A), topLeft = Offset(width * 0.08f, 0f), size = Size(width * 0.018f, groundY))
    drawCircle(color = Color(0xFFFFD700), radius = width * 0.015f, center = Offset(width * 0.089f, height * 0.07f))

    drawRect(color = Color(0xFF1F1B3A), topLeft = Offset(width * 0.902f, 0f), size = Size(width * 0.018f, groundY))
    drawCircle(color = Color(0xFFFFD700), radius = width * 0.015f, center = Offset(width * 0.911f, height * 0.07f))

    // Crowd silhouette
    val crowdPath = Path().apply {
        moveTo(0f, groundY - height * 0.12f)
        var currX = 0f
        val step = width / 40f
        while (currX <= width + step) {
            val bumpHeight = (height * 0.025f) + (sin(currX * 0.05f) * (height * 0.015f))
            lineTo(currX, groundY - height * 0.12f - bumpHeight)
            currX += step
        }
        lineTo(width, groundY)
        lineTo(0f, groundY)
        close()
    }
    drawPath(crowdPath, color = Color(0xFF0C091C))

    // Arena ring ropes
    drawLine(color = Color(0xFFE94560), start = Offset(0f, groundY - height * 0.18f), end = Offset(width, groundY - height * 0.18f), strokeWidth = 4f)
    drawLine(color = Color(0xFF00E5FF), start = Offset(0f, groundY - height * 0.10f), end = Offset(width, groundY - height * 0.10f), strokeWidth = 3f)

    // Arena floor with perspective grid
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF232949), Color(0xFF111528)),
            startY = groundY,
            endY = height
        ),
        topLeft = Offset(0f, groundY),
        size = Size(width, height - groundY)
    )

    drawLine(color = Color(0xFFFFD700), start = Offset(0f, groundY), end = Offset(width, groundY), strokeWidth = 5f)

    for (i in 0..12) {
        val posX = width * (i / 12f)
        drawLine(
            color = Color.White.copy(alpha = 0.09f),
            start = Offset(posX, groundY),
            end = Offset(width * 0.5f + (posX - width * 0.5f) * 1.45f, height),
            strokeWidth = 2f
        )
    }
}

private fun DrawScope.drawFighterDropShadow(screenX: Float, jumpHeightPx: Float, groundY: Float, s: Float) {
    val heightFactor = (1f - (jumpHeightPx / (320f * s)).coerceIn(0f, 0.65f))
    val shadowWidth = (118f * s * heightFactor).coerceAtLeast(44f)
    val shadowHeight = (22f * s * heightFactor).coerceAtLeast(8f)
    val alpha = (0.50f * heightFactor).coerceIn(0.12f, 0.50f)

    drawOval(
        color = Color.Black.copy(alpha = alpha),
        topLeft = Offset(screenX - shadowWidth / 2f, groundY - shadowHeight / 2f + 4f),
        size = Size(shadowWidth, shadowHeight)
    )
}

/**
 * High-detail articulated human fighter renderer (~310-340px tall on 1080p landscape)
 * with realistic human proportions, shaded skin, hair styles, articulated limbs, clothing details,
 * boss aura for Fardin, and expressive combat poses.
 */
private fun DrawScope.drawDetailedHumanFighter(
    fighter: Fighter,
    screenX: Float,
    groundY: Float,
    unitScale: Float,
    animPhase: Float
) {
    val s = unitScale
    val drawX = screenX
    val drawY = groundY - fighter.y * unitScale
    val facingRight = fighter.facingRight
    val dir = if (facingRight) 1f else -1f

    val skin = fighter.skinTone
    val skinShade = Color(
        (skin.red * 0.78f).coerceIn(0f, 1f),
        (skin.green * 0.78f).coerceIn(0f, 1f),
        (skin.blue * 0.78f).coerceIn(0f, 1f),
        1f
    )
    val isRiya = fighter.clothingStyle == "riya_brazil" || fighter.isPlayer
    val isFardin = fighter.id == "fardin"
    val topColor = if (isRiya) Color(0xFFFFD700) else fighter.shirtColor
    val topShade = Color(
        (topColor.red * 0.72f).coerceIn(0f, 1f),
        (topColor.green * 0.72f).coerceIn(0f, 1f),
        (topColor.blue * 0.72f).coerceIn(0f, 1f),
        1f
    )
    val pantsColor = if (isRiya) Color(0xFF5D4037) else fighter.pantsColor
    val accentColor = if (isRiya) Color(0xFF009C3B) else fighter.accentColor

    // Boss aura behind Fardin
    if (isFardin && fighter.state != FighterState.KO) {
        val pulse = 0.85f + 0.15f * sin(animPhase * 0.14f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x55FFD700),
                    Color(0x33D32F2F),
                    Color.Transparent
                ),
                center = Offset(drawX, drawY - 135f * s),
                radius = 125f * s * pulse
            ),
            topLeft = Offset(drawX - 110f * s, drawY - 260f * s),
            size = Size(220f * s, 260f * s)
        )
    }

    // Knocked-out pose
    if (fighter.state == FighterState.KO) {
        drawRoundRect(
            color = pantsColor,
            topLeft = Offset(drawX - 88f * s, drawY - 24f * s),
            size = Size(92f * s, 22f * s),
            cornerRadius = CornerRadius(10f * s, 10f * s)
        )
        drawRoundRect(
            color = topColor,
            topLeft = Offset(drawX - 8f * s, drawY - 30f * s),
            size = Size(72f * s, 28f * s),
            cornerRadius = CornerRadius(12f * s, 12f * s)
        )
        drawCircle(color = skin, radius = 19f * s, center = Offset(drawX + 76f * s * dir, drawY - 18f * s))
        val eyeCenter = Offset(drawX + 79f * s * dir, drawY - 20f * s)
        drawLine(color = Color.Black, start = eyeCenter - Offset(4f * s, 4f * s), end = eyeCenter + Offset(4f * s, 4f * s), strokeWidth = 2.8f * s)
        drawLine(color = Color.Black, start = eyeCenter - Offset(-4f * s, 4f * s), end = eyeCenter + Offset(-4f * s, 4f * s), strokeWidth = 2.8f * s)
        return
    }

    val isDucking = fighter.state == FighterState.DUCKING
    val isWalking = fighter.state == FighterState.WALKING
    val isHurt = fighter.state == FighterState.HURT
    val isVictory = fighter.state == FighterState.VICTORY
    val isJumping = fighter.state == FighterState.JUMPING || fighter.y > 4f

    val breathe = if (fighter.state == FighterState.IDLE) sin(animPhase * 0.10f) * 3.0f * s else 0f
    val walkSwing = if (isWalking) sin(animPhase * 0.28f) * 26f * s else 0f
    val recoilLean = if (isHurt) -14f * s * dir else if (fighter.state == FighterState.STRONG_PUNCH || fighter.state == FighterState.SPECIAL) 10f * s * dir else 0f

    val crouchFactor = if (isDucking) 0.66f else 1.0f
    val hipY = drawY - (if (isJumping) 96f else 108f * crouchFactor) * s
    val shoulderY = hipY - 94f * crouchFactor * s + breathe
    val headCenterY = shoulderY - 34f * s
    val torsoCenterX = drawX + recoilLean

    // --- 1. BACK LEG (with thigh, knee, shin, and sneaker) ---
    val backHip = Offset(torsoCenterX - 16f * s * dir, hipY)
    val backKnee = Offset(
        torsoCenterX - (20f + walkSwing * 0.5f / s) * s * dir,
        hipY + (drawY - hipY) * 0.5f
    )
    val backAnkle = Offset(
        drawX - (24f * dir + walkSwing * 0.9f / s * dir) * s,
        drawY - (if (isJumping) 26f else 14f) * s
    )
    drawArticulatedLeg(backHip, backKnee, backAnkle, pantsColor, accentColor, isRiya, s, dir)

    // --- 2. FRONT LEG (or High Kick!) ---
    if (fighter.state == FighterState.KICKING) {
        val kickHip = Offset(torsoCenterX + 10f * s * dir, hipY - 6f * s)
        val kickKnee = Offset(torsoCenterX + 74f * s * dir, hipY - 26f * s)
        val kickFoot = Offset(torsoCenterX + 142f * s * dir, hipY - 46f * s)
        drawArticulatedLeg(kickHip, kickKnee, kickFoot, pantsColor, accentColor, isRiya, s, dir)

        // Dynamic kick sweep arc
        drawArc(
            color = (if (isFardin) Color(0xFFFF5252) else Color(0xFFFFD700)).copy(alpha = 0.85f),
            startAngle = if (facingRight) 295f else 125f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(torsoCenterX + dir * 48f * s - 65f * s, hipY - 95f * s),
            size = Size(135f * s, 125f * s),
            style = Stroke(width = 9f * s, cap = StrokeCap.Round)
        )
    } else {
        val frontHip = Offset(torsoCenterX + 16f * s * dir, hipY)
        val frontKnee = Offset(
            torsoCenterX + (22f + walkSwing * 0.5f / s) * s * dir,
            hipY + (drawY - hipY) * 0.48f - (if (isJumping) 14f * s else 0f)
        )
        val frontAnkle = Offset(
            drawX + (26f * dir + walkSwing * 0.9f / s * dir) * s,
            drawY - (if (isJumping) 20f else 14f) * s
        )
        drawArticulatedLeg(frontHip, frontKnee, frontAnkle, pantsColor, accentColor, isRiya, s, dir)
    }

    // --- 3. BACK ARM (behind torso) ---
    val backShoulder = Offset(torsoCenterX - 24f * s * dir, shoulderY + 8f * s)
    when (fighter.state) {
        FighterState.PUNCHING, FighterState.STRONG_PUNCH -> {
            val elbow = Offset(torsoCenterX - 34f * s * dir, shoulderY + 34f * s)
            val fist = Offset(torsoCenterX - 10f * s * dir, shoulderY + 38f * s)
            drawArticulatedArm(backShoulder, elbow, fist, topShade, skinShade, accentColor, s)
        }
        FighterState.VICTORY -> {
            val elbow = Offset(torsoCenterX - 36f * s * dir, shoulderY + 30f * s)
            val fist = Offset(torsoCenterX - 24f * s * dir, shoulderY + 60f * s)
            drawArticulatedArm(backShoulder, elbow, fist, topShade, skinShade, accentColor, s)
        }
        else -> {
            val elbow = Offset(torsoCenterX - 26f * s * dir - walkSwing * 0.4f, shoulderY + 38f * s)
            val fist = Offset(torsoCenterX - 6f * s * dir - walkSwing * 0.5f, shoulderY + 26f * s)
            drawArticulatedArm(backShoulder, elbow, fist, topShade, skinShade, accentColor, s)
        }
    }

    // --- 4. TORSO & CLOTHING ---
    val torsoPath = Path().apply {
        moveTo(torsoCenterX - 34f * s, shoulderY)
        lineTo(torsoCenterX + 34f * s, shoulderY)
        lineTo(torsoCenterX + 26f * s, hipY + 4f * s)
        lineTo(torsoCenterX - 26f * s, hipY + 4f * s)
        close()
    }
    drawPath(
        path = torsoPath,
        brush = Brush.horizontalGradient(
            colors = if (isHurt) listOf(Color(0xFFFF5252), Color(0xFFD32F2F))
            else listOf(topShade, topColor, topColor)
        )
    )

    // Collar & Outfit Detailing
    drawOval(
        color = skinShade,
        topLeft = Offset(torsoCenterX - 13f * s, shoulderY - 5f * s),
        size = Size(26f * s, 11f * s)
    )
    if (isRiya) {
        // Brazil jersey green trim & crest
        drawLine(color = accentColor, start = Offset(torsoCenterX - 32f * s, shoulderY + 6f * s), end = Offset(torsoCenterX - 25f * s, hipY), strokeWidth = 5f * s)
        drawLine(color = accentColor, start = Offset(torsoCenterX + 32f * s, shoulderY + 6f * s), end = Offset(torsoCenterX + 25f * s, hipY), strokeWidth = 5f * s)
        drawCircle(color = accentColor, radius = 12f * s, center = Offset(torsoCenterX + 4f * s * dir, shoulderY + 30f * s))
        drawCircle(color = Color(0xFF002776), radius = 6.5f * s, center = Offset(torsoCenterX + 4f * s * dir, shoulderY + 30f * s))
    } else if (isFardin) {
        // Fardin golden boss V-collar, armored vest lines & emblem
        drawLine(color = Color(0xFFFFD700), start = Offset(torsoCenterX - 24f * s, shoulderY + 4f * s), end = Offset(torsoCenterX, shoulderY + 38f * s), strokeWidth = 4.5f * s)
        drawLine(color = Color(0xFFFFD700), start = Offset(torsoCenterX + 24f * s, shoulderY + 4f * s), end = Offset(torsoCenterX, shoulderY + 38f * s), strokeWidth = 4.5f * s)
        drawCircle(color = Color(0xFFFFD700), radius = 10f * s, center = Offset(torsoCenterX, shoulderY + 46f * s))
    } else {
        drawLine(color = accentColor, start = Offset(torsoCenterX - 22f * s, shoulderY + 20f * s), end = Offset(torsoCenterX + 22f * s, shoulderY + 20f * s), strokeWidth = 7f * s, cap = StrokeCap.Round)
    }

    // Belt / Waistband
    drawRoundRect(
        color = accentColor,
        topLeft = Offset(torsoCenterX - 28f * s, hipY - 8f * s),
        size = Size(56f * s, 12f * s),
        cornerRadius = CornerRadius(4f * s, 4f * s)
    )
    drawRect(
        color = Color(0xFFFFD700),
        topLeft = Offset(torsoCenterX - 7f * s, hipY - 8f * s),
        size = Size(14f * s, 12f * s)
    )

    // --- 5. NECK & DETAILED HUMAN HEAD ---
    drawRoundRect(
        color = skinShade,
        topLeft = Offset(torsoCenterX - 9f * s, headCenterY + 14f * s),
        size = Size(18f * s, 18f * s),
        cornerRadius = CornerRadius(5f * s, 5f * s)
    )

    val headR = 25f * s
    // Ear (back side of head)
    drawCircle(color = skinShade, radius = 6f * s, center = Offset(torsoCenterX - dir * (headR - 2f * s), headCenterY + 2f * s))
    // Head base + chin contour
    drawOval(
        color = skin,
        topLeft = Offset(torsoCenterX - headR, headCenterY - headR),
        size = Size(headR * 2f, headR * 2.15f)
    )

    // Facial features
    val eyeX = torsoCenterX + dir * 10f * s
    val eyeY = headCenterY - 2f * s
    when {
        isHurt -> {
            drawLine(color = Color.Black, start = Offset(eyeX - 4f * s, eyeY - 4f * s), end = Offset(eyeX + 4f * s, eyeY + 4f * s), strokeWidth = 3f * s)
            drawLine(color = Color.Black, start = Offset(eyeX - 4f * s, eyeY + 4f * s), end = Offset(eyeX + 4f * s, eyeY - 4f * s), strokeWidth = 3f * s)
            drawOval(color = Color(0xFF8D4040), topLeft = Offset(torsoCenterX + dir * 5f * s, headCenterY + 10f * s), size = Size(9f * s, 7f * s))
        }
        isVictory -> {
            drawCircle(color = Color.White, radius = 5f * s, center = Offset(eyeX, eyeY))
            drawCircle(color = Color(0xFF1A1A1A), radius = 3f * s, center = Offset(eyeX + dir * 1f * s, eyeY))
            drawArc(color = Color(0xFF4E342E), startAngle = 10f, sweepAngle = 160f, useCenter = false, topLeft = Offset(torsoCenterX + dir * 3f * s, headCenterY + 7f * s), size = Size(14f * s, 10f * s), style = Stroke(width = 2.8f * s))
        }
        else -> {
            // Eye white, iris, highlight, fierce eyebrow, nose, determined mouth
            drawOval(color = Color.White, topLeft = Offset(eyeX - 5f * s, eyeY - 3.5f * s), size = Size(10f * s, 7f * s))
            drawCircle(color = Color(0xFF1A1A1A), radius = 2.8f * s, center = Offset(eyeX + dir * 1.2f * s, eyeY))
            drawCircle(color = Color.White, radius = 1f * s, center = Offset(eyeX + dir * 2f * s, eyeY - 1f * s))
            drawLine(
                color = fighter.hairColor,
                start = Offset(eyeX - 6f * s, eyeY - 7f * s),
                end = Offset(eyeX + 6f * s, eyeY - 5f * s),
                strokeWidth = 3f * s,
                cap = StrokeCap.Round
            )
            // Nose hint
            drawLine(
                color = skinShade,
                start = Offset(torsoCenterX + dir * 17f * s, headCenterY),
                end = Offset(torsoCenterX + dir * 20f * s, headCenterY + 6f * s),
                strokeWidth = 2.2f * s,
                cap = StrokeCap.Round
            )
            // Mouth
            drawLine(
                color = Color(0xFF5D4037),
                start = Offset(torsoCenterX + dir * 5f * s, headCenterY + 13f * s),
                end = Offset(torsoCenterX + dir * 15f * s, headCenterY + 12f * s),
                strokeWidth = 2.6f * s,
                cap = StrokeCap.Round
            )
        }
    }

    // Distinct Hairstyles
    drawFighterHair(
        hairStyle = fighter.hairStyle,
        hairColor = fighter.hairColor,
        centerX = torsoCenterX,
        headCenterY = headCenterY,
        headR = headR,
        dir = dir,
        s = s
    )

    // --- 6. FRONT ARM & ATTACK ANIMATIONS ---
    val frontShoulder = Offset(torsoCenterX + 18f * s * dir, shoulderY + 10f * s)
    when (fighter.state) {
        FighterState.PUNCHING -> {
            val elbow = Offset(torsoCenterX + 66f * s * dir, shoulderY + 14f * s)
            val fist = Offset(torsoCenterX + 124f * s * dir, shoulderY + 14f * s)
            drawArticulatedArm(frontShoulder, elbow, fist, topColor, skin, accentColor, s)
            drawCircle(
                color = Color(0xFFFFD700).copy(alpha = 0.85f),
                radius = 24f * s,
                center = fist + Offset(dir * 6f * s, 0f),
                style = Stroke(width = 5f * s)
            )
        }
        FighterState.STRONG_PUNCH -> {
            val elbow = Offset(torsoCenterX + 74f * s * dir, shoulderY + 6f * s)
            val fist = Offset(torsoCenterX + 136f * s * dir, shoulderY + 4f * s)
            drawArticulatedArm(frontShoulder, elbow, fist, topColor, skin, Color(0xFFFF5252), s)
            val impactColor = if (isFardin) Color(0xFFFFD700) else Color(0xFFFF9800)
            drawCircle(
                color = impactColor.copy(alpha = 0.9f),
                radius = 34f * s,
                center = fist + Offset(dir * 8f * s, 0f),
                style = Stroke(width = 7f * s)
            )
            drawCircle(color = Color.White.copy(alpha = 0.65f), radius = 16f * s, center = fist)
        }
        FighterState.SPECIAL -> {
            val elbow = Offset(torsoCenterX + 54f * s * dir, shoulderY + 14f * s)
            val hand = Offset(torsoCenterX + 92f * s * dir, shoulderY + 16f * s)
            drawArticulatedArm(frontShoulder, elbow, hand, topColor, skin, Color(0xFFFFD700), s)

            val ballCenter = hand + Offset(dir * 30f * s, 0f)
            val outerColor = if (isFardin) Color(0xFFD32F2F) else Color(0xFF00E5FF)
            val coreColor = if (isFardin) Color(0xFFFFD700) else Color(0xFF80D8FF)
            val blastRadius = (if (isFardin) 58f else 44f) * s

            drawCircle(color = outerColor.copy(alpha = 0.45f), radius = blastRadius * 1.45f, center = ballCenter)
            drawCircle(color = coreColor.copy(alpha = 0.9f), radius = blastRadius, center = ballCenter)
            drawCircle(color = Color.White, radius = blastRadius * 0.52f, center = ballCenter)
        }
        FighterState.BLOCKING -> {
            val elbow = Offset(torsoCenterX + 26f * s * dir, shoulderY + 34f * s)
            val fist = Offset(torsoCenterX + 32f * s * dir, shoulderY + 2f * s)
            drawArticulatedArm(frontShoulder, elbow, fist, topColor, skin, Color(0xFF00E5FF), s)

            val shieldX = torsoCenterX + dir * 24f * s
            drawRoundRect(
                color = Color(0xFF00E5FF).copy(alpha = 0.55f),
                topLeft = Offset(if (facingRight) shieldX else shieldX - 28f * s, shoulderY - 18f * s),
                size = Size(28f * s, 128f * s),
                cornerRadius = CornerRadius(14f * s, 14f * s)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(if (facingRight) shieldX + 4f * s else shieldX - 24f * s, shoulderY - 12f * s),
                size = Size(20f * s, 116f * s),
                cornerRadius = CornerRadius(10f * s, 10f * s),
                style = Stroke(width = 3f * s)
            )
        }
        FighterState.VICTORY -> {
            val elbow = Offset(torsoCenterX + 28f * s * dir, shoulderY - 18f * s)
            val fist = Offset(torsoCenterX + 34f * s * dir, headCenterY - 46f * s)
            drawArticulatedArm(frontShoulder, elbow, fist, topColor, skin, Color(0xFFFFD700), s)
            drawCircle(color = Color(0xFFFFD700).copy(alpha = 0.45f), radius = 20f * s, center = fist)
        }
        else -> {
            // Fighting guard stance
            val guardBob = if (fighter.state == FighterState.IDLE) sin(animPhase * 0.14f) * 3f * s else 0f
            val elbow = Offset(torsoCenterX + 20f * s * dir + walkSwing * 0.4f, shoulderY + 38f * s)
            val fist = Offset(torsoCenterX + 36f * s * dir + walkSwing * 0.5f, shoulderY + 14f * s + guardBob)
            drawArticulatedArm(frontShoulder, elbow, fist, topColor, skin, accentColor, s)
        }
    }
}

private fun DrawScope.drawArticulatedLeg(
    hip: Offset,
    knee: Offset,
    ankle: Offset,
    pantsColor: Color,
    accentColor: Color,
    isRiya: Boolean,
    s: Float,
    dir: Float
) {
    // Thigh
    drawLine(color = pantsColor, start = hip, end = knee, strokeWidth = 24f * s, cap = StrokeCap.Round)
    // Shin
    drawLine(color = pantsColor, start = knee, end = ankle, strokeWidth = 20f * s, cap = StrokeCap.Round)
    if (isRiya) {
        drawLine(color = accentColor, start = hip, end = knee, strokeWidth = 4f * s)
        drawLine(color = accentColor, start = knee, end = ankle, strokeWidth = 3.5f * s)
    }
    // Athletic sneaker / combat boot
    val shoeLeft = if (dir > 0) ankle.x - 10f * s else ankle.x - 24f * s
    drawRoundRect(
        color = Color(0xFF1A1A1A),
        topLeft = Offset(shoeLeft, ankle.y - 3f * s),
        size = Size(34f * s, 17f * s),
        cornerRadius = CornerRadius(7f * s, 7f * s)
    )
    drawRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(shoeLeft + 2f * s, ankle.y + 10f * s),
        size = Size(30f * s, 4f * s)
    )
}

private fun DrawScope.drawArticulatedArm(
    shoulder: Offset,
    elbow: Offset,
    fist: Offset,
    sleeveColor: Color,
    skinColor: Color,
    gloveAccent: Color,
    s: Float
) {
    // Upper arm (sleeve)
    drawLine(color = sleeveColor, start = shoulder, end = elbow, strokeWidth = 18f * s, cap = StrokeCap.Round)
    // Forearm (skin)
    drawLine(color = skinColor, start = elbow, end = fist, strokeWidth = 15f * s, cap = StrokeCap.Round)
    // Wrist wrap + Fist / Glove
    drawCircle(color = gloveAccent, radius = 12f * s, center = fist)
    drawCircle(color = skinColor.copy(alpha = 0.35f), radius = 7f * s, center = fist + Offset(0f, -2f * s))
}

private fun DrawScope.drawFighterHair(
    hairStyle: String,
    hairColor: Color,
    centerX: Float,
    headCenterY: Float,
    headR: Float,
    dir: Float,
    s: Float
) {
    when (hairStyle) {
        "ponytail_headband" -> {
            // Riya ponytail + yellow/green headband
            drawArc(
                color = hairColor,
                startAngle = 165f,
                sweepAngle = 210f,
                useCenter = true,
                topLeft = Offset(centerX - headR - 2f * s, headCenterY - headR - 4f * s),
                size = Size((headR + 2f * s) * 2f, (headR + 2f * s) * 2f)
            )
            // Flowing ponytail
            val tailPath = Path().apply {
                moveTo(centerX - dir * 18f * s, headCenterY - 8f * s)
                quadraticTo(
                    centerX - dir * 48f * s, headCenterY - 4f * s,
                    centerX - dir * 42f * s, headCenterY + 34f * s
                )
                quadraticTo(
                    centerX - dir * 26f * s, headCenterY + 20f * s,
                    centerX - dir * 18f * s, headCenterY + 4f * s
                )
                close()
            }
            drawPath(tailPath, color = hairColor)
            drawRect(color = Color(0xFFFFD700), topLeft = Offset(centerX - headR, headCenterY - 13f * s), size = Size(headR * 2f, 7f * s))
            drawCircle(color = Color(0xFF009C3B), radius = 5.5f * s, center = Offset(centerX - dir * 19f * s, headCenterY - 10f * s))
        }
        "spiky" -> {
            // Fardin spiky boss hair
            drawArc(
                color = hairColor,
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(centerX - headR, headCenterY - headR - 2f * s),
                size = Size(headR * 2f, headR * 1.9f)
            )
            for (i in -2..2) {
                val spikeX = centerX + i * 9f * s
                val spikePath = Path().apply {
                    moveTo(spikeX - 7f * s, headCenterY - headR * 0.7f)
                    lineTo(spikeX + dir * 4f * s, headCenterY - headR - 14f * s)
                    lineTo(spikeX + 7f * s, headCenterY - headR * 0.7f)
                    close()
                }
                drawPath(spikePath, color = hairColor)
            }
        }
        "ponytail", "long", "braids" -> {
            drawArc(
                color = hairColor,
                startAngle = 165f,
                sweepAngle = 210f,
                useCenter = true,
                topLeft = Offset(centerX - headR - 2f * s, headCenterY - headR - 2f * s),
                size = Size((headR + 2f * s) * 2f, (headR + 2f * s) * 2f)
            )
            drawRoundRect(
                color = hairColor,
                topLeft = Offset(centerX - dir * 24f * s - (if (dir > 0) 10f * s else 4f * s), headCenterY - 6f * s),
                size = Size(14f * s, 38f * s),
                cornerRadius = CornerRadius(7f * s, 7f * s)
            )
        }
        else -> {
            drawArc(
                color = hairColor,
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(centerX - headR, headCenterY - headR - 2f * s),
                size = Size(headR * 2f, headR * 1.9f)
            )
        }
    }
}

private fun DrawScope.drawHitFeedbackFX(
    effect: HitEffect,
    screenX: Float,
    groundY: Float,
    unitScale: Float
) {
    val floatOffset = (1f - effect.alpha) * 85f * unitScale
    val effectY = groundY - effect.y * unitScale - floatOffset
    val fxScale = effect.scale * unitScale * (if (effect.isBossImpact) 1.22f else 1f)

    drawCircle(
        color = effect.color.copy(alpha = (effect.alpha * 0.85f).coerceIn(0f, 1f)),
        radius = 38f * fxScale,
        center = Offset(screenX, effectY),
        style = Stroke(width = 5f * unitScale)
    )

    for (i in 0..7) {
        val angle = i * 45f * (3.14159f / 180f)
        val startDist = 18f * fxScale
        val endDist = 48f * fxScale
        drawLine(
            color = effect.color.copy(alpha = effect.alpha),
            start = Offset(screenX + cos(angle) * startDist, effectY + sin(angle) * startDist),
            end = Offset(screenX + cos(angle) * endDist, effectY + sin(angle) * endDist),
            strokeWidth = 3.5f * unitScale
        )
    }

    val textPaint = android.graphics.Paint().apply {
        color = effect.color.toArgb()
        textSize = (42f * fxScale).coerceAtLeast(32f)
        isFakeBoldText = true
        alpha = (effect.alpha * 255).toInt().coerceIn(0, 255)
        textAlign = android.graphics.Paint.Align.CENTER
        setShadowLayer(8f, 0f, 0f, android.graphics.Color.BLACK)
    }
    drawContext.canvas.nativeCanvas.drawText(effect.text, screenX, effectY - 18f * unitScale, textPaint)
}

@Composable
fun LeftDPad(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PressHoldButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            label = "JUMP",
            color = Color(0xFF162447),
            size = 62.dp,
            onPressDown = { engine.playerJump() },
            onRelease = {}
        )

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            PressHoldButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = "LEFT",
                color = Color(0xFF162447),
                size = 64.dp,
                onPressDown = { engine.isHoldingLeft = true },
                onRelease = { engine.isHoldingLeft = false }
            )

            PressHoldButton(
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                label = "RIGHT",
                color = Color(0xFF162447),
                size = 64.dp,
                onPressDown = { engine.isHoldingRight = true },
                onRelease = { engine.isHoldingRight = false }
            )
        }

        PressHoldButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            label = "DUCK",
            color = Color(0xFF162447),
            size = 62.dp,
            onPressDown = { engine.playerDuck() },
            onRelease = {}
        )
    }
}

@Composable
fun RightActionCluster(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val canSpecial = engine.player.energy >= 50f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PressHoldButton(
                icon = Icons.Rounded.FlashOn,
                label = "PUNCH",
                color = Color(0xFFE94560),
                size = 60.dp,
                onPressDown = { engine.playerPunch() },
                onRelease = {}
            )

            PressHoldButton(
                icon = Icons.Rounded.FitnessCenter,
                label = "HEAVY",
                color = Color(0xFFD32F2F),
                size = 60.dp,
                onPressDown = { engine.playerStrongPunch() },
                onRelease = {}
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PressHoldButton(
                icon = Icons.Rounded.Shield,
                label = "BLOCK",
                color = Color(0xFF2196F3),
                size = 60.dp,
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
                size = 60.dp,
                onPressDown = { engine.playerKick() },
                onRelease = {}
            )
        }

        PressHoldButton(
            icon = Icons.Rounded.LocalFireDepartment,
            label = "SPECIAL",
            color = if (canSpecial) Color(0xFF00E5FF) else Color(0xFF3E4259),
            size = 66.dp,
            enabled = true,
            isGlowing = canSpecial,
            onPressDown = { engine.playerSpecial() },
            onRelease = {}
        )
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
        color = if (isPressed) Color.White.copy(alpha = 0.30f).compositeOver(color) else color.copy(alpha = 0.92f),
        border = BorderStroke(
            width = if (isGlowing || isPressed) 3.dp else 2.dp,
            color = if (isGlowing) Color(0xFFFFD700) else Color.White.copy(alpha = if (isPressed) 0.95f else 0.55f)
        ),
        shadowElevation = if (isPressed) 2.dp else 8.dp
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
