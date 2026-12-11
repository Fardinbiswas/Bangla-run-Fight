package com.example.friendsfight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.friendsfight.game.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun CityRunScreen(
    city: CityType,
    character: Fighter,
    onBackToMenu: () -> Unit,
    onChangeCity: () -> Unit
) {
    val context = LocalContext.current
    val engine = remember(city, character) { CityRunEngine(city, character, context) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 26.dp.toPx() }

    LaunchedEffect(engine) {
        engine.startRun()
        var lastTime = 0L
        while (true) {
            withFrameNanos { time ->
                if (lastTime != 0L) {
                    val dt = ((time - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.updateGame(dt)
                }
                lastTime = time
            }
        }
    }

    DisposableEffect(engine) {
        onDispose {
            engine.stopRun()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(engine, swipeThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var triggered = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }

                        if (!triggered) {
                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            if (hypot(dx, dy) >= swipeThresholdPx) {
                                triggered = true
                                change.consume()
                                if (abs(dx) > abs(dy)) {
                                    if (dx < 0f) engine.moveLeft() else engine.moveRight()
                                } else {
                                    if (dy < 0f) engine.jump() else engine.duck()
                                }
                            }
                        } else {
                            change.consume()
                        }
                    }
                }
            }
    ) {
        // 1. Portrait 3-Lane Perspective Canvas
        CityRunCanvas(
            engine = engine,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Top HUD Bar (Distance, Score, Coins, Best, Exit)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CityRunHud(engine = engine, onExit = onBackToMenu)

            // Active Power-Up Banner & 25s Countdown Progress
            if (engine.activePowerUp != null && engine.runnerState != RunnerState.GAME_OVER) {
                val pType = engine.activePowerUp!!
                val pTime = engine.powerUpTimeRemaining.coerceIn(0f, CityRunEngine.MAX_POWERUP_DURATION)
                val progress = pTime / CityRunEngine.MAX_POWERUP_DURATION

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (pType) {
                                PowerUpType.MOTORBIKE -> Icons.Rounded.TwoWheeler
                                PowerUpType.BICYCLE -> Icons.Rounded.DirectionsBike
                                PowerUpType.JETPACK -> Icons.Rounded.Flight
                            },
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(20.dp)
                        )

                        Column(horizontalAlignment = Alignment.Start) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = pType.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${pTime.toInt()}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .width(110.dp)
                                    .height(5.dp),
                                color = Color(0xFFFFD700),
                                trackColor = Color.DarkGray,
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Vehicle Horn Button (visible ONLY when riding Motorcycle or Bicycle)
        if ((engine.activePowerUp == PowerUpType.MOTORBIKE || engine.activePowerUp == PowerUpType.BICYCLE) && engine.runnerState != RunnerState.GAME_OVER) {
            FloatingActionButton(
                onClick = { engine.triggerHorn() },
                containerColor = Color(0xFFFFD700),
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = 36.dp, end = 24.dp)
                    .size(68.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = "Vehicle Horn",
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = if (engine.activePowerUp == PowerUpType.MOTORBIKE) "HORN" else "BELL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Bengali Voice Announcement Overlay
        if (engine.banglaAnnouncementText.isNotEmpty() && engine.runnerState != RunnerState.GAME_OVER) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 110.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xEE2E7D32),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Text(
                        text = engine.banglaAnnouncementText,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Brief opening swipe hint
        AnimatedVisibility(
            visible = engine.animTime < 3.5f && engine.runnerState != RunnerState.GAME_OVER,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.7f))
            ) {
                Text(
                    text = "SWIPE  ← →  LANES   •   ↑ JUMP   •   ↓ SLIDE",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Game Over Overlay
        if (engine.runnerState == RunnerState.GAME_OVER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .wrapContentHeight(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B33)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Text(
                            text = "অভি কুত্তা পায়ে কামড় দিয়েছে!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFE94560),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "BANGLA RUN - GAME OVER",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0E1326),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Score: ${engine.score}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Distance: ${engine.distanceMeters.toInt()} m",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Coins Collected: +${engine.coinsCollected}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF69F0AE),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Best Score: ${engine.bestScore}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.LightGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = { engine.startRun() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("RETRY RUN", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onChangeCity,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F3460)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("SELECT CITY", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            Button(
                                onClick = onBackToMenu,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("MAIN MENU", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CityRunHud(engine: CityRunEngine, onExit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, Color(0xFFFFD700))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                    Text(
                        text = "${engine.distanceMeters.toInt()}m",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, Color(0xFF69F0AE))
            ) {
                Text(
                    text = "SCORE ${engine.score}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text(
                            text = "${engine.coinsCollected}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onExit,
                    modifier = Modifier
                        .size(34.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit Run", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "${engine.city.cityName} • ${engine.character.name}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "BEST: ${engine.bestScore}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.LightGray
                )
            }
        }
    }
}

// Perspective projection helpers
private fun perspectiveT(z: Float): Float {
    val clamped = z.coerceAtLeast(0f)
    return clamped * (0.50f + 0.50f * clamped)
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun roadWidthAt(t: Float, width: Float): Float = lerpF(width * 0.24f, width * 0.92f, t)

private fun roadLeftAt(t: Float, width: Float): Float = (width - roadWidthAt(t, width)) * 0.5f

private fun laneXAt(lanePos: Float, t: Float, width: Float): Float {
    val rw = roadWidthAt(t, width)
    val left = (width - rw) * 0.5f
    val laneW = rw / 3f
    return left + laneW * (lanePos + 0.5f)
}

private fun screenYAt(t: Float, horizonY: Float, groundY: Float): Float = lerpF(horizonY, groundY, t)

@Composable
fun CityRunCanvas(
    engine: CityRunEngine,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = engine.frameTick
        val width = size.width
        val height = size.height
        val horizonY = height * 0.34f
        val groundY = height
        val animTime = engine.animTime

        // 1. Sky & Environment Background
        drawCityEnvironment(engine.city, width, height, horizonY, groundY, engine.distanceMeters, animTime)

        // 2. River & Bridge Procedural Generation
        if (engine.bridgeSectionActive) {
            drawRiverAndBridgeStructure(width, horizonY, groundY, engine.distanceMeters, animTime)
        } else {
            // 3. 3-Lane Perspective Road
            drawPerspectiveRoad(engine.city, width, horizonY, groundY, engine.distanceMeters)
            drawScrollingRoadsideProps(engine.city, width, horizonY, groundY, engine.distanceMeters)
        }

        // 4. Depth-Sorted Collectibles & Power-Ups
        val sortedCoins = engine.coins.sortedBy { it.z }
        for (coin in sortedCoins) {
            if (coin.z in 0f..1.12f) {
                drawCoin(coin, width, horizonY, groundY, animTime)
            }
        }

        val sortedPowerUps = engine.powerUps.sortedBy { it.z }
        for (pup in sortedPowerUps) {
            if (pup.z in 0f..1.12f) {
                drawPowerUpPickup(pup, width, horizonY, groundY, animTime)
            }
        }

        val sortedObstacles = engine.obstacles.sortedBy { it.z }
        for (obs in sortedObstacles) {
            if (obs.z in 0f..CityRunEngine.PLAYER_Z) {
                drawObstacle(obs, width, horizonY, groundY)
            }
        }

        // 5. 3D Human Runner Character (or active vehicle/flight mode!)
        val playerT = perspectiveT(CityRunEngine.PLAYER_Z)
        val playerScreenX = laneXAt(engine.visualLanePos, playerT, width)
        val playerScreenY = screenYAt(playerT, horizonY, groundY)
        val playerScale = lerpF(0.32f, 1.15f, playerT)
        draw3DRunnerEngine(
            character = engine.character,
            screenX = playerScreenX,
            groundScreenY = playerScreenY,
            playerY = engine.playerY,
            laneTilt = engine.laneTilt,
            state = engine.runnerState,
            activePowerUp = engine.activePowerUp,
            scale = playerScale,
            animTime = animTime
        )

        // Obstacles in front of player
        for (obs in sortedObstacles) {
            if (obs.z > CityRunEngine.PLAYER_Z && obs.z <= 1.16f) {
                drawObstacle(obs, width, horizonY, groundY)
            }
        }

        // Particles
        for (p in engine.particles) {
            if (p.z in 0f..1.1f) {
                val pt = perspectiveT(p.z)
                val px = laneXAt(p.lanePos, pt, width)
                val py = screenYAt(pt, horizonY, groundY) - p.yOffset * 140f * pt
                drawCircle(
                    color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                    radius = (5f + 5f * pt) * p.life,
                    center = Offset(px, py)
                )
            }
        }

        // 6. AVI Dog Chase Sequence
        if (engine.dogZ < 1.24f) {
            val dogT = perspectiveT(engine.dogZ.coerceAtLeast(0.1f))
            val dogScreenX = laneXAt(engine.visualLanePos, dogT, width)
            val dogScreenY = screenYAt(dogT, horizonY, groundY)
            val dogScale = lerpF(0.35f, 1.22f, dogT)
            drawAviDog(
                screenX = dogScreenX,
                screenY = dogScreenY,
                scale = dogScale,
                runnerState = engine.runnerState,
                animTime = animTime
            )
        }
    }
}

private fun DrawScope.drawCityEnvironment(
    city: CityType,
    width: Float,
    height: Float,
    horizonY: Float,
    groundY: Float,
    distance: Float,
    animTime: Float
) {
    when (city) {
        CityType.DHAKA -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B0E2D), Color(0xFF28245E), Color(0xFF9C2C55), Color(0xFFE86A58)),
                    startY = 0f,
                    endY = horizonY
                ),
                size = Size(width, horizonY + 4f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x88FFD54F), Color(0x00FFD54F)),
                    center = Offset(width * 0.5f, horizonY * 0.85f),
                    radius = width * 0.34f
                ),
                radius = width * 0.34f,
                center = Offset(width * 0.5f, horizonY * 0.85f)
            )
            val bCount = 11
            val bWidth = width / bCount
            for (i in 0 until bCount) {
                val bHeight = height * (0.09f + ((i * 29 + 7) % 10) * 0.014f)
                val bx = i * bWidth
                drawRect(
                    color = if (i % 2 == 0) Color(0xFF151633) else Color(0xFF1E2146),
                    topLeft = Offset(bx, horizonY - bHeight),
                    size = Size(bWidth - 2f, bHeight + 2f)
                )
                val rows = (bHeight / 18f).toInt()
                for (r in 1 until rows) {
                    for (c in 0..1) {
                        if ((i + r + c) % 3 != 0) {
                            drawRect(
                                color = Color(0xFFFFD54F).copy(alpha = 0.55f),
                                topLeft = Offset(bx + 8f + c * (bWidth * 0.42f), horizonY - bHeight + r * 16f),
                                size = Size(bWidth * 0.24f, 8f)
                            )
                        }
                    }
                }
            }
            drawRect(
                color = Color(0xFF232536),
                topLeft = Offset(0f, horizonY),
                size = Size(width, groundY - horizonY)
            )
        }
        CityType.RAJBARI -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0277BD), Color(0xFF4FC3F7), Color(0xFFB3E5FC)),
                    startY = 0f,
                    endY = horizonY
                ),
                size = Size(width, horizonY + 4f)
            )
            val cloudOffset = (animTime * 8f) % width
            drawOval(color = Color.White.copy(alpha = 0.7f), topLeft = Offset((width * 0.15f + cloudOffset) % width - 60f, horizonY * 0.25f), size = Size(120f, 36f))
            drawOval(color = Color.White.copy(alpha = 0.6f), topLeft = Offset((width * 0.65f + cloudOffset * 0.7f) % width - 50f, horizonY * 0.38f), size = Size(100f, 30f))

            drawRect(
                color = Color(0xFF29B6F6).copy(alpha = 0.55f),
                topLeft = Offset(0f, horizonY - 14f),
                size = Size(width, 14f)
            )
            val hillCount = 9
            val hWidth = width / hillCount
            for (i in 0..hillCount) {
                val r = 42f + (i % 3) * 18f
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF388E3C),
                    radius = r,
                    center = Offset(i * hWidth, horizonY - 6f)
                )
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF33691E), Color(0xFF1B5E20)),
                    startY = horizonY,
                    endY = groundY
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(width, groundY - horizonY)
            )
        }
        CityType.GAZIPUR -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF263238), Color(0xFF546E7A), Color(0xFFFFB74D)),
                    startY = 0f,
                    endY = horizonY
                ),
                size = Size(width, horizonY + 4f)
            )
            for (i in 0..4) {
                val fx = width * (i / 4.2f)
                val fh = height * (0.08f + (i % 2) * 0.03f)
                drawRect(color = Color(0xFF37474F), topLeft = Offset(fx, horizonY - fh), size = Size(width * 0.17f, fh))
                val roof = Path().apply {
                    moveTo(fx, horizonY - fh)
                    lineTo(fx + width * 0.08f, horizonY - fh - 18f)
                    lineTo(fx + width * 0.17f, horizonY - fh)
                    close()
                }
                drawPath(roof, color = Color(0xFF455A64))
                val cx = fx + width * 0.13f
                drawRect(color = Color(0xFF6D4C41), topLeft = Offset(cx, horizonY - fh - 58f), size = Size(14f, fh + 58f))
                val drift = sin((animTime * 2f + i).toDouble()).toFloat() * 10f
                drawCircle(color = Color.White.copy(alpha = 0.25f), radius = 14f, center = Offset(cx + 7f + drift, horizonY - fh - 72f))
                drawCircle(color = Color.White.copy(alpha = 0.16f), radius = 20f, center = Offset(cx + 16f + drift * 1.4f, horizonY - fh - 90f))
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF4E342E), Color(0xFF3E2723)),
                    startY = horizonY,
                    endY = groundY
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(width, groundY - horizonY)
            )
        }
    }
}

private fun DrawScope.drawPerspectiveRoad(
    city: CityType,
    width: Float,
    horizonY: Float,
    groundY: Float,
    distance: Float
) {
    val topLeft = roadLeftAt(0f, width)
    val topRight = topLeft + roadWidthAt(0f, width)
    val botLeft = roadLeftAt(1f, width)
    val botRight = botLeft + roadWidthAt(1f, width)

    val curbWidthTop = width * 0.025f
    val curbWidthBot = width * 0.05f
    val leftCurb = Path().apply {
        moveTo(topLeft - curbWidthTop, horizonY)
        lineTo(topLeft, horizonY)
        lineTo(botLeft, groundY)
        lineTo(botLeft - curbWidthBot, groundY)
        close()
    }
    val rightCurb = Path().apply {
        moveTo(topRight, horizonY)
        lineTo(topRight + curbWidthTop, horizonY)
        lineTo(botRight + curbWidthBot, groundY)
        lineTo(botRight, groundY)
        close()
    }
    val curbColor = when (city) {
        CityType.DHAKA -> Color(0xFF9E9E9E)
        CityType.RAJBARI -> Color(0xFF8D6E63)
        CityType.GAZIPUR -> Color(0xFF78909C)
    }
    drawPath(leftCurb, color = curbColor)
    drawPath(rightCurb, color = curbColor)

    val roadPath = Path().apply {
        moveTo(topLeft, horizonY)
        lineTo(topRight, horizonY)
        lineTo(botRight, groundY)
        lineTo(botLeft, groundY)
        close()
    }
    drawPath(
        path = roadPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF37474F), Color(0xFF263238), Color(0xFF1A2024)),
            startY = horizonY,
            endY = groundY
        )
    )

    val segmentCount = 10
    val scrollPhase = (distance * 0.08f) % 1f
    for (i in 0 until segmentCount) {
        val z0 = ((i + scrollPhase) / segmentCount.toFloat()).coerceIn(0f, 1f)
        val z1 = ((i + 0.55f + scrollPhase) / segmentCount.toFloat()).coerceIn(0f, 1f)
        if (z1 <= z0) continue

        val t0 = perspectiveT(z0)
        val t1 = perspectiveT(z1)
        val y0 = screenYAt(t0, horizonY, groundY)
        val y1 = screenYAt(t1, horizonY, groundY)

        for (div in 1..2) {
            val frac = div / 3f
            val x0 = roadLeftAt(t0, width) + roadWidthAt(t0, width) * frac
            val x1 = roadLeftAt(t1, width) + roadWidthAt(t1, width) * frac
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(x0, y0),
                end = Offset(x1, y1),
                strokeWidth = lerpF(2f, 7f, t1),
                cap = StrokeCap.Round
            )
        }

        if (i % 2 == 0) {
            val l0 = roadLeftAt(t0, width)
            val l1 = roadLeftAt(t1, width)
            val r0 = l0 + roadWidthAt(t0, width)
            val r1 = l1 + roadWidthAt(t1, width)
            drawLine(color = Color(0xFFFFD700), start = Offset(l0, y0), end = Offset(l1, y1), strokeWidth = lerpF(2f, 8f, t1))
            drawLine(color = Color(0xFFFFD700), start = Offset(r0, y0), end = Offset(r1, y1), strokeWidth = lerpF(2f, 8f, t1))
        }
    }

    drawLine(color = Color.White.copy(alpha = 0.7f), start = Offset(topLeft, horizonY), end = Offset(botLeft, groundY), strokeWidth = 3f)
    drawLine(color = Color.White.copy(alpha = 0.7f), start = Offset(topRight, horizonY), end = Offset(botRight, groundY), strokeWidth = 3f)
}

private fun DrawScope.drawRiverAndBridgeStructure(
    width: Float,
    horizonY: Float,
    groundY: Float,
    distance: Float,
    animTime: Float
) {
    // Flowing River Water surface under bridge
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0288D1), Color(0xFF01579B), Color(0xFF002984)),
            startY = horizonY,
            endY = groundY
        ),
        topLeft = Offset(0f, horizonY),
        size = Size(width, groundY - horizonY)
    )

    // Animated water ripples
    val ripplePhase = (animTime * 4f) % 20f
    for (r in 1..8) {
        val ry = horizonY + (groundY - horizonY) * (r / 9f)
        val rx = (distance * 14f + r * 50f) % width
        drawLine(
            color = Color(0xFFB3E5FC).copy(alpha = 0.45f),
            start = Offset(rx - 30f, ry),
            end = Offset(rx + 30f, ry),
            strokeWidth = 2.5f
        )
    }

    // Concrete 3-Lane Bridge Deck
    drawPerspectiveRoad(CityType.RAJBARI, width, horizonY, groundY, distance)

    // 3D Bridge Truss Girders & Railings
    val topLeft = roadLeftAt(0f, width)
    val botLeft = roadLeftAt(1f, width)
    val topRight = topLeft + roadWidthAt(0f, width)
    val botRight = botLeft + roadWidthAt(1f, width)

    drawLine(color = Color(0xFF78909C), start = Offset(topLeft - 12f, horizonY - 40f), end = Offset(botLeft - 24f, groundY - 80f), strokeWidth = 8f)
    drawLine(color = Color(0xFF78909C), start = Offset(topRight + 12f, horizonY - 40f), end = Offset(botRight + 24f, groundY - 80f), strokeWidth = 8f)

    for (p in 1..6) {
        val pt = p / 6.5f
        val pxL = lerpF(topLeft - 12f, botLeft - 24f, pt)
        val pxR = lerpF(topRight + 12f, botRight + 24f, pt)
        val py = screenYAt(pt, horizonY - 40f, groundY - 80f)
        drawLine(color = Color(0xFF546E7A), start = Offset(pxL, py), end = Offset(pxL, py + 45f), strokeWidth = 4f)
        drawLine(color = Color(0xFF546E7A), start = Offset(pxR, py), end = Offset(pxR, py + 45f), strokeWidth = 4f)
    }
}

private fun DrawScope.drawScrollingRoadsideProps(
    city: CityType,
    width: Float,
    horizonY: Float,
    groundY: Float,
    distance: Float
) {
    val propCount = 5
    val phase = (distance * 0.045f) % 1f
    for (i in 0 until propCount) {
        val z = ((i + phase) / propCount.toFloat()).coerceIn(0.02f, 1.05f)
        val t = perspectiveT(z)
        val y = screenYAt(t, horizonY, groundY)
        val rw = roadWidthAt(t, width)
        val leftEdge = (width - rw) * 0.5f - rw * 0.14f
        val rightEdge = (width + rw) * 0.5f + rw * 0.14f
        val s = lerpF(0.28f, 1.15f, t)

        when (city) {
            CityType.DHAKA -> {
                drawRect(color = Color(0xFF455A64), topLeft = Offset(leftEdge - 4f * s, y - 95f * s), size = Size(6f * s, 95f * s))
                drawCircle(color = Color(0xFFFFE082), radius = 7f * s, center = Offset(leftEdge + 6f * s, y - 95f * s))
                drawRect(color = Color(0xFF455A64), topLeft = Offset(rightEdge - 2f * s, y - 95f * s), size = Size(6f * s, 95f * s))
                drawCircle(color = Color(0xFFFFE082), radius = 7f * s, center = Offset(rightEdge - 6f * s, y - 95f * s))
            }
            CityType.RAJBARI -> {
                drawRect(color = Color(0xFF5D4037), topLeft = Offset(leftEdge - 6f * s, y - 55f * s), size = Size(12f * s, 55f * s))
                drawCircle(color = Color(0xFF2E7D32), radius = 32f * s, center = Offset(leftEdge, y - 72f * s))
                drawCircle(color = Color(0xFF4CAF50), radius = 20f * s, center = Offset(leftEdge - 8f * s, y - 80f * s))

                drawRect(color = Color(0xFF5D4037), topLeft = Offset(rightEdge - 6f * s, y - 55f * s), size = Size(12f * s, 55f * s))
                drawCircle(color = Color(0xFF2E7D32), radius = 32f * s, center = Offset(rightEdge, y - 72f * s))
                drawCircle(color = Color(0xFF4CAF50), radius = 20f * s, center = Offset(rightEdge + 8f * s, y - 80f * s))
            }
            CityType.GAZIPUR -> {
                drawRect(color = Color(0xFF607D8B), topLeft = Offset(leftEdge - 5f * s, y - 40f * s), size = Size(10f * s, 40f * s))
                drawRect(color = Color(0xFFFF9800), topLeft = Offset(leftEdge - 5f * s, y - 36f * s), size = Size(10f * s, 8f * s))
                drawRect(color = Color(0xFF607D8B), topLeft = Offset(rightEdge - 5f * s, y - 40f * s), size = Size(10f * s, 40f * s))
                drawRect(color = Color(0xFFFF9800), topLeft = Offset(rightEdge - 5f * s, y - 36f * s), size = Size(10f * s, 8f * s))
            }
        }
    }
}

private fun DrawScope.drawCoin(
    coin: RunCoin,
    width: Float,
    horizonY: Float,
    groundY: Float,
    animTime: Float
) {
    if (coin.collected) return
    val t = perspectiveT(coin.z)
    val laneX = laneXAt(coin.laneIndex.toFloat(), t, width)
    val groundScreenY = screenYAt(t, horizonY, groundY)
    val scale = lerpF(0.32f, 1.15f, t)
    val radius = 19f * scale
    val floatY = (coin.heightOffset * 95f + sin((animTime * 6f + coin.id).toDouble()).toFloat() * 4f) * scale
    val coinCenterY = groundScreenY - 26f * scale - floatY

    drawOval(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(laneX - radius * 0.8f, groundScreenY - 4f * scale),
        size = Size(radius * 1.6f, 7f * scale)
    )

    val spinWidthFactor = abs(cos((animTime * 5.5f + coin.id * 0.7f).toDouble())).toFloat().coerceIn(0.28f, 1f)
    val rx = radius * spinWidthFactor

    drawOval(
        color = Color(0xFFFFD700),
        topLeft = Offset(laneX - rx, coinCenterY - radius),
        size = Size(rx * 2f, radius * 2f)
    )
    drawOval(
        color = Color(0xFFFF8F00),
        topLeft = Offset(laneX - rx * 0.68f, coinCenterY - radius * 0.68f),
        size = Size(rx * 1.36f, radius * 1.36f),
        style = Stroke(width = 2.5f * scale)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(laneX - rx * 0.45f, coinCenterY - radius * 0.55f),
        size = Size(rx * 0.4f, radius * 0.4f)
    )
}

private fun DrawScope.drawPowerUpPickup(
    pup: RunPowerUp,
    width: Float,
    horizonY: Float,
    groundY: Float,
    animTime: Float
) {
    if (pup.collected) return
    val t = perspectiveT(pup.z)
    val laneX = laneXAt(pup.laneIndex.toFloat(), t, width)
    val groundScreenY = screenYAt(t, horizonY, groundY)
    val scale = lerpF(0.35f, 1.20f, t)
    val radius = 26f * scale
    val floatY = (sin((animTime * 5f + pup.id).toDouble()).toFloat() * 6f) * scale
    val pupY = groundScreenY - 36f * scale - floatY

    drawOval(
        color = Color.Black.copy(alpha = 0.4f),
        topLeft = Offset(laneX - radius, groundScreenY - 5f * scale),
        size = Size(radius * 2f, 9f * scale)
    )

    // Outer spinning neon ring
    drawCircle(
        color = Color(0xFFFFD700),
        radius = radius,
        center = Offset(laneX, pupY),
        style = Stroke(width = 3.5f * scale)
    )
    drawCircle(
        color = when (pup.type) {
            PowerUpType.MOTORBIKE -> Color(0xFFE94560)
            PowerUpType.BICYCLE -> Color(0xFF2E7D32)
            PowerUpType.JETPACK -> Color(0xFF00E5FF)
        },
        radius = radius * 0.82f,
        center = Offset(laneX, pupY)
    )

    // Icon Badge inside
    val iconColor = Color.White
    when (pup.type) {
        PowerUpType.MOTORBIKE -> {
            drawRoundRect(color = iconColor, topLeft = Offset(laneX - 12f * scale, pupY - 6f * scale), size = Size(24f * scale, 12f * scale), cornerRadius = CornerRadius(3f * scale, 3f * scale))
            drawCircle(color = Color.Black, radius = 5f * scale, center = Offset(laneX - 8f * scale, pupY + 6f * scale))
            drawCircle(color = Color.Black, radius = 5f * scale, center = Offset(laneX + 8f * scale, pupY + 6f * scale))
        }
        PowerUpType.BICYCLE -> {
            drawCircle(color = iconColor, radius = 7f * scale, center = Offset(laneX - 8f * scale, pupY + 3f * scale), style = Stroke(width = 2.5f * scale))
            drawCircle(color = iconColor, radius = 7f * scale, center = Offset(laneX + 8f * scale, pupY + 3f * scale), style = Stroke(width = 2.5f * scale))
            drawLine(color = iconColor, start = Offset(laneX - 8f * scale, pupY + 3f * scale), end = Offset(laneX, pupY - 6f * scale), strokeWidth = 2.5f * scale)
            drawLine(color = iconColor, start = Offset(laneX + 8f * scale, pupY + 3f * scale), end = Offset(laneX, pupY - 6f * scale), strokeWidth = 2.5f * scale)
        }
        PowerUpType.JETPACK -> {
            drawRoundRect(color = iconColor, topLeft = Offset(laneX - 10f * scale, pupY - 12f * scale), size = Size(20f * scale, 18f * scale), cornerRadius = CornerRadius(4f * scale, 4f * scale))
            drawCircle(color = Color(0xFFFF5252), radius = 4f * scale, center = Offset(laneX - 5f * scale, pupY + 10f * scale))
            drawCircle(color = Color(0xFFFF5252), radius = 4f * scale, center = Offset(laneX + 5f * scale, pupY + 10f * scale))
        }
    }
}

private fun DrawScope.drawObstacle(
    obs: RunObstacle,
    width: Float,
    horizonY: Float,
    groundY: Float
) {
    val t = perspectiveT(obs.z)
    val laneX = laneXAt(obs.laneIndex.toFloat(), t, width)
    val currentY = screenYAt(t, horizonY, groundY)
    val laneW = roadWidthAt(t, width) / 3f
    val s = lerpF(0.26f, 1.12f, t)

    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(laneX - laneW * 0.38f, currentY - 7f * s),
        size = Size(laneW * 0.76f, 14f * s)
    )

    when (obs.type) {
        ObstacleType.BUS -> {
            val bW = (laneW * 0.78f)
            val bH = 128f * s
            val left = laneX - bW / 2f
            val top = currentY - bH

            drawRoundRect(color = Color(0xFF111111), topLeft = Offset(left + 4f * s, currentY - 14f * s), size = Size(16f * s, 16f * s), cornerRadius = CornerRadius(4f * s, 4f * s))
            drawRoundRect(color = Color(0xFF111111), topLeft = Offset(left + bW - 20f * s, currentY - 14f * s), size = Size(16f * s, 16f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

            drawRoundRect(
                color = Color(0xFFD32F2F),
                topLeft = Offset(left, top),
                size = Size(bW, bH - 8f * s),
                cornerRadius = CornerRadius(10f * s, 10f * s)
            )
            drawRect(
                color = Color(0xFF2E7D32),
                topLeft = Offset(left, top + bH * 0.56f),
                size = Size(bW, bH * 0.14f)
            )
            drawRoundRect(
                color = Color(0xFF80DEEA),
                topLeft = Offset(left + bW * 0.10f, top + bH * 0.14f),
                size = Size(bW * 0.80f, bH * 0.34f),
                cornerRadius = CornerRadius(5f * s, 5f * s)
            )
            drawRoundRect(
                color = Color(0xFFFFD700),
                topLeft = Offset(left + bW * 0.22f, top + 4f * s),
                size = Size(bW * 0.56f, 9f * s),
                cornerRadius = CornerRadius(3f * s, 3f * s)
            )
            drawCircle(color = Color(0xFFFFF59D), radius = 6f * s, center = Offset(left + bW * 0.18f, currentY - 22f * s))
            drawCircle(color = Color(0xFFFFF59D), radius = 6f * s, center = Offset(left + bW * 0.82f, currentY - 22f * s))
        }
        ObstacleType.CNG -> {
            val cW = laneW * 0.68f
            val cH = 74f * s
            val left = laneX - cW / 2f
            val top = currentY - cH

            drawCircle(color = Color(0xFF111111), radius = 9f * s, center = Offset(left + 6f * s, currentY - 6f * s))
            drawCircle(color = Color(0xFF111111), radius = 9f * s, center = Offset(left + cW - 6f * s, currentY - 6f * s))

            drawRoundRect(
                color = Color(0xFF2E7D32),
                topLeft = Offset(left, top + cH * 0.35f),
                size = Size(cW, cH * 0.58f),
                cornerRadius = CornerRadius(10f * s, 10f * s)
            )
            drawRoundRect(
                color = Color(0xFFFFD700),
                topLeft = Offset(left + cW * 0.06f, top),
                size = Size(cW * 0.88f, cH * 0.42f),
                cornerRadius = CornerRadius(12f * s, 12f * s)
            )
            drawRoundRect(
                color = Color(0xFFB2EBF2),
                topLeft = Offset(left + cW * 0.18f, top + cH * 0.14f),
                size = Size(cW * 0.64f, cH * 0.28f),
                cornerRadius = CornerRadius(4f * s, 4f * s)
            )
            drawCircle(color = Color(0xFFFFF59D), radius = 6.5f * s, center = Offset(laneX, currentY - cH * 0.28f))
        }
        ObstacleType.RICKSHAW -> {
            val rW = laneW * 0.64f
            val rH = 76f * s
            val left = laneX - rW / 2f
            val top = currentY - rH

            drawCircle(color = Color(0xFF212121), radius = 14f * s, center = Offset(left + 4f * s, currentY - 12f * s), style = Stroke(width = 4f * s))
            drawCircle(color = Color(0xFF212121), radius = 14f * s, center = Offset(left + rW - 4f * s, currentY - 12f * s), style = Stroke(width = 4f * s))

            drawRoundRect(
                color = Color(0xFFE64A19),
                topLeft = Offset(left + rW * 0.12f, top + rH * 0.36f),
                size = Size(rW * 0.76f, rH * 0.52f),
                cornerRadius = CornerRadius(8f * s, 8f * s)
            )
            drawArc(
                color = Color(0xFFFFC107),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(left + rW * 0.08f, top),
                size = Size(rW * 0.84f, rH * 0.72f)
            )
            drawArc(
                color = Color(0xFF00BCD4),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(left + rW * 0.16f, top + 6f * s),
                size = Size(rW * 0.68f, rH * 0.56f),
                style = Stroke(width = 4f * s)
            )
        }
        ObstacleType.BARRIER -> {
            val bW = laneW * 0.74f
            val bH = 44f * s
            val left = laneX - bW / 2f
            val top = currentY - bH

            drawRect(color = Color(0xFF424242), topLeft = Offset(left + bW * 0.15f, top + bH * 0.4f), size = Size(6f * s, bH * 0.6f))
            drawRect(color = Color(0xFF424242), topLeft = Offset(left + bW * 0.80f, top + bH * 0.4f), size = Size(6f * s, bH * 0.6f))

            drawRoundRect(
                color = Color(0xFFD32F2F),
                topLeft = Offset(left, top),
                size = Size(bW, bH * 0.56f),
                cornerRadius = CornerRadius(5f * s, 5f * s)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(left + bW * 0.22f, top + 2f * s),
                size = Size(bW * 0.18f, bH * 0.48f)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(left + bW * 0.60f, top + 2f * s),
                size = Size(bW * 0.18f, bH * 0.48f)
            )
            drawCircle(color = Color(0xFFFFAB00), radius = 5f * s, center = Offset(laneX, top - 3f * s))
        }
        ObstacleType.OVERHEAD_SIGN -> {
            val sW = laneW * 0.88f
            val sH = 42f * s
            val left = laneX - sW / 2f
            val signTop = currentY - 128f * s

            drawLine(color = Color(0xFF90A4AE), start = Offset(left + 4f * s, currentY), end = Offset(left + 4f * s, signTop), strokeWidth = 5.5f * s)
            drawLine(color = Color(0xFF90A4AE), start = Offset(left + sW - 4f * s, currentY), end = Offset(left + sW - 4f * s, signTop), strokeWidth = 5.5f * s)

            drawRoundRect(
                color = Color(0xFF0D47A1),
                topLeft = Offset(left, signTop),
                size = Size(sW, sH),
                cornerRadius = CornerRadius(6f * s, 6f * s)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(left + 3f * s, signTop + 3f * s),
                size = Size(sW - 6f * s, sH - 6f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s),
                style = Stroke(width = 2.5f * s)
            )
            drawRect(
                color = Color(0xFFFFD600),
                topLeft = Offset(left + 6f * s, signTop + sH - 7f * s),
                size = Size(sW - 12f * s, 4f * s)
            )
        }
    }
}

private fun DrawScope.draw3DRunnerEngine(
    character: Fighter,
    screenX: Float,
    groundScreenY: Float,
    playerY: Float,
    laneTilt: Float,
    state: RunnerState,
    activePowerUp: PowerUpType?,
    scale: Float,
    animTime: Float
) {
    val s = scale
    val isFardin = character.id == "fardin" || character.name.equals("Fardin", ignoreCase = true)

    // Motorcycle Riding Mode
    if (activePowerUp == PowerUpType.MOTORBIKE) {
        val bikeY = groundScreenY - 10f * s
        // 3D Motorcycle Body
        drawRoundRect(
            color = Color(0xFF111111),
            topLeft = Offset(screenX - 22f * s, bikeY - 22f * s),
            size = Size(44f * s, 26f * s),
            cornerRadius = CornerRadius(8f * s, 8f * s)
        )
        // Red Sports Tank & Fairing
        drawRoundRect(
            color = Color(0xFFD32F2F),
            topLeft = Offset(screenX - 18f * s, bikeY - 32f * s),
            size = Size(36f * s, 16f * s),
            cornerRadius = CornerRadius(6f * s, 6f * s)
        )
        // Spinning wheels
        drawCircle(color = Color(0xFF212121), radius = 14f * s, center = Offset(screenX - 16f * s, bikeY - 4f * s), style = Stroke(width = 5f * s))
        drawCircle(color = Color(0xFF212121), radius = 14f * s, center = Offset(screenX + 16f * s, bikeY - 4f * s), style = Stroke(width = 5f * s))
        // Headlight
        drawCircle(color = Color(0xFFFFD700), radius = 6f * s, center = Offset(screenX, bikeY - 24f * s))

        // Rider posture mounted on bike
        drawRunnerCharacter(character, screenX, bikeY - 14f * s, 0f, laneTilt, RunnerState.RUNNING, scale * 0.92f, animTime)
        return
    }

    // Bicycle Riding Mode
    if (activePowerUp == PowerUpType.BICYCLE) {
        val bikeY = groundScreenY - 6f * s
        // Bicycle frame & spoked wheels
        drawCircle(color = Color(0xFF37474F), radius = 16f * s, center = Offset(screenX - 16f * s, bikeY - 4f * s), style = Stroke(width = 3.5f * s))
        drawCircle(color = Color(0xFF37474F), radius = 16f * s, center = Offset(screenX + 16f * s, bikeY - 4f * s), style = Stroke(width = 3.5f * s))
        drawLine(color = Color(0xFF1976D2), start = Offset(screenX - 16f * s, bikeY - 4f * s), end = Offset(screenX, bikeY - 26f * s), strokeWidth = 3f * s)
        drawLine(color = Color(0xFF1976D2), start = Offset(screenX + 16f * s, bikeY - 4f * s), end = Offset(screenX, bikeY - 26f * s), strokeWidth = 3f * s)
        drawLine(color = Color(0xFF37474F), start = Offset(screenX - 8f * s, bikeY - 26f * s), end = Offset(screenX + 8f * s, bikeY - 26f * s), strokeWidth = 4f * s)

        // Rider pedaling on bicycle
        drawRunnerCharacter(character, screenX, bikeY - 18f * s, 0f, laneTilt, RunnerState.RUNNING, scale * 0.90f, animTime)
        return
    }

    // Jetpack Flying Mode
    if (activePowerUp == PowerUpType.JETPACK) {
        val flyY = groundScreenY - playerY * 180f * s
        // Thruster flame sparks trail
        val flamePhase = (sin((animTime * 25f).toDouble()).toFloat() * 6f) * s
        drawOval(color = Color(0xFFFF5252), topLeft = Offset(screenX - 14f * s, flyY - 10f * s), size = Size(10f * s, (24f + flamePhase) * s))
        drawOval(color = Color(0xFFFF5252), topLeft = Offset(screenX + 4f * s, flyY - 10f * s), size = Size(10f * s, (24f + flamePhase) * s))
        drawOval(color = Color(0xFFFFD700), topLeft = Offset(screenX - 11f * s, flyY - 10f * s), size = Size(4f * s, 14f * s))
        drawOval(color = Color(0xFFFFD700), topLeft = Offset(screenX + 7f * s, flyY - 10f * s), size = Size(4f * s, 14f * s))

        // Jetpack device on back
        drawRoundRect(color = Color(0xFF455A64), topLeft = Offset(screenX - 18f * s, flyY - 65f * s), size = Size(36f * s, 26f * s), cornerRadius = CornerRadius(6f * s, 6f * s))

        drawRunnerCharacter(character, screenX, flyY, 0f, laneTilt, RunnerState.RUNNING, scale, animTime)
        return
    }

    // Normal 3D Human Runner (photo-based details for Fardin!)
    if (isFardin) {
        drawFardin3DHumanModel(character, screenX, groundScreenY, playerY, laneTilt, state, scale, animTime)
    } else {
        drawRunnerCharacter(character, screenX, groundScreenY, playerY, laneTilt, state, scale, animTime)
    }
}

private fun DrawScope.drawFardin3DHumanModel(
    character: Fighter,
    screenX: Float,
    groundScreenY: Float,
    playerY: Float,
    laneTilt: Float,
    state: RunnerState,
    scale: Float,
    animTime: Float
) {
    val s = scale
    val jumpPx = playerY * 180f * s
    val drawY = groundScreenY - jumpPx

    // Ground shadow
    val shadowScale = (1f - (playerY * 0.5f)).coerceIn(0.35f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.45f * shadowScale),
        topLeft = Offset(screenX - 32f * s * shadowScale, groundScreenY - 7f * s),
        size = Size(64f * s * shadowScale, 14f * s * shadowScale)
    )

    // Fardin Exact Colors from IMG_7455.PNG:
    // Black Track Jacket, Black Cargo Pants, White Side Stripes, Natural Skin, Curly Black Hair, Black Sneakers, Smartwatch
    val skin = Color(0xFFE0AC69)
    val jacketBlack = Color(0xFF151515)
    val pantsBlack = Color(0xFF1C1C1C)
    val whiteStripe = Color(0xFFFFFFFF)
    val hairBlack = Color(0xFF111111)

    if (state == RunnerState.TRIPPED || state == RunnerState.CAUGHT_BY_DOG || state == RunnerState.GAME_OVER) {
        drawRoundRect(color = pantsBlack, topLeft = Offset(screenX - 42f * s, drawY - 18f * s), size = Size(46f * s, 18f * s), cornerRadius = CornerRadius(7f * s, 7f * s))
        drawRoundRect(color = jacketBlack, topLeft = Offset(screenX - 4f * s, drawY - 24f * s), size = Size(42f * s, 24f * s), cornerRadius = CornerRadius(7f * s, 7f * s))
        drawCircle(color = skin, radius = 15f * s, center = Offset(screenX + 46f * s, drawY - 12f * s))
        return
    }

    withTransform({
        rotate(degrees = laneTilt * 10f, pivot = Offset(screenX, drawY - 60f * s))
    }) {
        val isDucking = state == RunnerState.DUCKING
        val isJumping = state == RunnerState.JUMPING || playerY > 0.02f

        if (isDucking) {
            drawRoundRect(
                color = pantsBlack,
                topLeft = Offset(screenX - 26f * s, drawY - 24f * s),
                size = Size(52f * s, 20f * s),
                cornerRadius = CornerRadius(8f * s, 8f * s)
            )
            drawRoundRect(
                color = jacketBlack,
                topLeft = Offset(screenX - 22f * s, drawY - 50f * s),
                size = Size(44f * s, 32f * s),
                cornerRadius = CornerRadius(10f * s, 10f * s)
            )
            // White stripes down side
            drawRect(color = whiteStripe, topLeft = Offset(screenX - 20f * s, drawY - 48f * s), size = Size(3f * s, 26f * s))
            drawRect(color = whiteStripe, topLeft = Offset(screenX + 17f * s, drawY - 48f * s), size = Size(3f * s, 26f * s))
            drawCircle(color = skin, radius = 15f * s, center = Offset(screenX, drawY - 62f * s))
            return@withTransform
        }

        val runPhase = animTime * 15f
        val legCycle = if (isJumping) 0.8f else sin(runPhase)
        val armCycle = if (isJumping) -0.8f else -sin(runPhase)

        val hipY = drawY - 60f * s
        val shoulderY = hipY - 54f * s
        val headY = shoulderY - 22f * s

        // 1. Legs (Black Cargo Pants with White Side Stripes)
        val leftKneeY = hipY + (27f - legCycle * 10f) * s
        val leftFootY = drawY - (if (isJumping) 14f else (4f + maxOf(0f, legCycle) * 14f)) * s
        drawLine(color = pantsBlack, start = Offset(screenX - 11f * s, hipY), end = Offset(screenX - 14f * s, leftKneeY), strokeWidth = 14f * s, cap = StrokeCap.Round)
        drawLine(color = pantsBlack, start = Offset(screenX - 14f * s, leftKneeY), end = Offset(screenX - 13f * s, leftFootY), strokeWidth = 12f * s, cap = StrokeCap.Round)
        // White stripe on outer pant leg
        drawLine(color = whiteStripe, start = Offset(screenX - 17f * s, hipY + 4f * s), end = Offset(screenX - 19f * s, leftKneeY), strokeWidth = 2.5f * s)
        drawRoundRect(color = Color(0xFF111111), topLeft = Offset(screenX - 21f * s, leftFootY - 4f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

        val rightKneeY = hipY + (27f + legCycle * 10f) * s
        val rightFootY = drawY - (if (isJumping) 18f else (4f + maxOf(0f, -legCycle) * 14f)) * s
        drawLine(color = pantsBlack, start = Offset(screenX + 11f * s, hipY), end = Offset(screenX + 14f * s, rightKneeY), strokeWidth = 14f * s, cap = StrokeCap.Round)
        drawLine(color = pantsBlack, start = Offset(screenX + 14f * s, rightKneeY), end = Offset(screenX + 13f * s, rightFootY), strokeWidth = 12f * s, cap = StrokeCap.Round)
        // White stripe on outer pant leg
        drawLine(color = whiteStripe, start = Offset(screenX + 17f * s, hipY + 4f * s), end = Offset(screenX + 19f * s, rightKneeY), strokeWidth = 2.5f * s)
        drawRoundRect(color = Color(0xFF111111), topLeft = Offset(screenX + 5f * s, rightFootY - 4f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

        // 2. Arms (Black Jacket Sleeves with White Double Stripes + Smartwatch on Left Wrist)
        val leftElbowX = screenX - 28f * s
        val leftElbowY = shoulderY + (26f + armCycle * 14f) * s
        drawLine(color = jacketBlack, start = Offset(screenX - 21f * s, shoulderY + 6f * s), end = Offset(leftElbowX, leftElbowY), strokeWidth = 11.5f * s, cap = StrokeCap.Round)
        // Dual white sleeve stripes
        drawLine(color = whiteStripe, start = Offset(screenX - 24f * s, shoulderY + 8f * s), end = Offset(leftElbowX - 2f * s, leftElbowY), strokeWidth = 2f * s)
        // Smartwatch on left wrist (from IMG_7455)
        drawCircle(color = Color(0xFF212121), radius = 5.5f * s, center = Offset(leftElbowX, leftElbowY))
        drawCircle(color = skin, radius = 6.5f * s, center = Offset(leftElbowX - 2f * s, leftElbowY + 3f * s))

        val rightElbowX = screenX + 28f * s
        val rightElbowY = shoulderY + (26f - armCycle * 14f) * s
        drawLine(color = jacketBlack, start = Offset(screenX + 21f * s, shoulderY + 6f * s), end = Offset(rightElbowX, rightElbowY), strokeWidth = 11.5f * s, cap = StrokeCap.Round)
        drawLine(color = whiteStripe, start = Offset(screenX + 24f * s, shoulderY + 8f * s), end = Offset(rightElbowX + 2f * s, rightElbowY), strokeWidth = 2f * s)
        drawCircle(color = skin, radius = 6.5f * s, center = Offset(rightElbowX + 2f * s, rightElbowY + 3f * s))

        // 3. Black Track Jacket Torso with White Zipper & Trim
        drawRoundRect(
            color = jacketBlack,
            topLeft = Offset(screenX - 22f * s, shoulderY),
            size = Size(44f * s, 56f * s),
            cornerRadius = CornerRadius(10f * s, 10f * s)
        )
        // White center zipper line
        drawLine(color = whiteStripe.copy(alpha = 0.9f), start = Offset(screenX, shoulderY + 4f * s), end = Offset(screenX, shoulderY + 54f * s), strokeWidth = 2.5f * s)

        // 4. Head, Facial Structure & Textured Curly Black Hair (from IMG_7455)
        drawCircle(color = skin, radius = 17.5f * s, center = Offset(screenX, headY))
        // Curly hair volume & texture
        for (h in 0..7) {
            val ha = (h / 7f) * 3.14f
            val hx = screenX + cos(ha.toDouble()).toFloat() * 16f * s
            val hy = headY - 6f * s - sin(ha.toDouble()).toFloat() * 14f * s
            drawCircle(color = hairBlack, radius = 7.5f * s, center = Offset(hx, hy))
        }
        drawCircle(color = hairBlack, radius = 18f * s, center = Offset(screenX, headY - 4f * s))
        // Sunglasses (IMG_7455 cool shades)
        drawRoundRect(color = Color(0xFF111111), topLeft = Offset(screenX - 14f * s, headY - 2f * s), size = Size(28f * s, 8f * s), cornerRadius = CornerRadius(2f * s, 2f * s))
    }
}

private fun DrawScope.drawRunnerCharacter(
    character: Fighter,
    screenX: Float,
    groundScreenY: Float,
    playerY: Float,
    laneTilt: Float,
    state: RunnerState,
    scale: Float,
    animTime: Float
) {
    val s = scale
    val jumpPx = playerY * 180f * s
    val drawY = groundScreenY - jumpPx

    val shadowScale = (1f - (playerY * 0.5f)).coerceIn(0.35f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.45f * shadowScale),
        topLeft = Offset(screenX - 30f * s * shadowScale, groundScreenY - 7f * s),
        size = Size(60f * s * shadowScale, 14f * s * shadowScale)
    )

    val skin = character.skinTone
    val isRiya = character.clothingStyle == "riya_brazil" || character.id == "riya"
    val topColor = if (isRiya) Color(0xFFFFD700) else character.shirtColor
    val pantsColor = if (isRiya) Color(0xFF5D4037) else character.pantsColor
    val accentColor = if (isRiya) Color(0xFF009C3B) else character.accentColor

    if (state == RunnerState.TRIPPED || state == RunnerState.CAUGHT_BY_DOG || state == RunnerState.GAME_OVER) {
        drawRoundRect(color = pantsColor, topLeft = Offset(screenX - 40f * s, drawY - 18f * s), size = Size(44f * s, 18f * s), cornerRadius = CornerRadius(7f * s, 7f * s))
        drawRoundRect(color = topColor, topLeft = Offset(screenX - 2f * s, drawY - 22f * s), size = Size(40f * s, 22f * s), cornerRadius = CornerRadius(7f * s, 7f * s))
        drawCircle(color = skin, radius = 14f * s, center = Offset(screenX + 44f * s, drawY - 12f * s))
        return
    }

    withTransform({
        rotate(degrees = laneTilt * 10f, pivot = Offset(screenX, drawY - 60f * s))
    }) {
        val isDucking = state == RunnerState.DUCKING
        val isJumping = state == RunnerState.JUMPING || playerY > 0.02f

        if (isDucking) {
            drawRoundRect(
                color = pantsColor,
                topLeft = Offset(screenX - 26f * s, drawY - 24f * s),
                size = Size(52f * s, 20f * s),
                cornerRadius = CornerRadius(8f * s, 8f * s)
            )
            drawRoundRect(
                color = topColor,
                topLeft = Offset(screenX - 22f * s, drawY - 50f * s),
                size = Size(44f * s, 32f * s),
                cornerRadius = CornerRadius(10f * s, 10f * s)
            )
            drawCircle(color = skin, radius = 15f * s, center = Offset(screenX, drawY - 62f * s))
            drawArc(
                color = character.hairColor,
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(screenX - 15f * s, drawY - 77f * s),
                size = Size(30f * s, 30f * s)
            )
            return@withTransform
        }

        val runPhase = animTime * 15f
        val legCycle = if (isJumping) 0.8f else sin(runPhase)
        val armCycle = if (isJumping) -0.8f else -sin(runPhase)

        val hipY = drawY - 58f * s
        val shoulderY = hipY - 52f * s
        val headY = shoulderY - 21f * s

        val leftKneeY = hipY + (26f - legCycle * 10f) * s
        val leftFootY = drawY - (if (isJumping) 14f else (4f + maxOf(0f, legCycle) * 14f)) * s
        drawLine(color = pantsColor, start = Offset(screenX - 10f * s, hipY), end = Offset(screenX - 13f * s, leftKneeY), strokeWidth = 14f * s, cap = StrokeCap.Round)
        drawLine(color = pantsColor, start = Offset(screenX - 13f * s, leftKneeY), end = Offset(screenX - 12f * s, leftFootY), strokeWidth = 12f * s, cap = StrokeCap.Round)
        drawRoundRect(color = Color(0xFF1A1A1A), topLeft = Offset(screenX - 20f * s, leftFootY - 4f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

        val rightKneeY = hipY + (26f + legCycle * 10f) * s
        val rightFootY = drawY - (if (isJumping) 18f else (4f + maxOf(0f, -legCycle) * 14f)) * s
        drawLine(color = pantsColor, start = Offset(screenX + 10f * s, hipY), end = Offset(screenX + 13f * s, rightKneeY), strokeWidth = 14f * s, cap = StrokeCap.Round)
        drawLine(color = pantsColor, start = Offset(screenX + 13f * s, rightKneeY), end = Offset(screenX + 12f * s, rightFootY), strokeWidth = 12f * s, cap = StrokeCap.Round)
        drawRoundRect(color = Color(0xFF1A1A1A), topLeft = Offset(screenX + 4f * s, rightFootY - 4f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

        drawLine(
            color = topColor,
            start = Offset(screenX - 20f * s, shoulderY + 6f * s),
            end = Offset(screenX - 28f * s, shoulderY + (26f + armCycle * 14f) * s),
            strokeWidth = 11f * s,
            cap = StrokeCap.Round
        )
        drawCircle(color = skin, radius = 6f * s, center = Offset(screenX - 28f * s, shoulderY + (28f + armCycle * 14f) * s))

        drawLine(
            color = topColor,
            start = Offset(screenX + 20f * s, shoulderY + 6f * s),
            end = Offset(screenX + 28f * s, shoulderY + (26f - armCycle * 14f) * s),
            strokeWidth = 11f * s,
            cap = StrokeCap.Round
        )
        drawCircle(color = skin, radius = 6f * s, center = Offset(screenX + 28f * s, shoulderY + (28f - armCycle * 14f) * s))

        drawRoundRect(
            color = topColor,
            topLeft = Offset(screenX - 21f * s, shoulderY),
            size = Size(42f * s, 54f * s),
            cornerRadius = CornerRadius(10f * s, 10f * s)
        )
        drawRect(
            color = accentColor,
            topLeft = Offset(screenX - 5f * s, shoulderY + 6f * s),
            size = Size(10f * s, 42f * s)
        )

        drawCircle(color = skin, radius = 17f * s, center = Offset(screenX, headY))
        drawCircle(color = character.hairColor, radius = 17.5f * s, center = Offset(screenX, headY - 2f * s))
        if (isRiya) {
            drawRect(color = Color(0xFFFFD700), topLeft = Offset(screenX - 16f * s, headY - 6f * s), size = Size(32f * s, 5f * s))
            drawOval(color = character.hairColor, topLeft = Offset(screenX - 7f * s, headY + 2f * s), size = Size(14f * s, 26f * s))
        }
    }
}

private fun DrawScope.drawAviDog(
    screenX: Float,
    screenY: Float,
    scale: Float,
    runnerState: RunnerState,
    animTime: Float
) {
    val s = scale
    val bodyColor = Color(0xFF8D6E63)
    val darkBrown = Color(0xFF4E342E)
    val legSwing = sin((animTime * 20f).toDouble()).toFloat() * 8f * s
    val tailWag = sin((animTime * 16f).toDouble()).toFloat() * 10f * s

    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(screenX - 26f * s, screenY - 5f * s),
        size = Size(52f * s, 11f * s)
    )

    drawLine(color = darkBrown, start = Offset(screenX - 15f * s, screenY - 18f * s), end = Offset(screenX - 18f * s, screenY - 2f * s + legSwing * 0.4f), strokeWidth = 6f * s, cap = StrokeCap.Round)
    drawLine(color = darkBrown, start = Offset(screenX + 15f * s, screenY - 18f * s), end = Offset(screenX + 18f * s, screenY - 2f * s - legSwing * 0.4f), strokeWidth = 6f * s, cap = StrokeCap.Round)

    drawOval(
        color = bodyColor,
        topLeft = Offset(screenX - 22f * s, screenY - 38f * s),
        size = Size(44f * s, 26f * s)
    )
    drawRoundRect(
        color = Color(0xFFD32F2F),
        topLeft = Offset(screenX - 13f * s, screenY - 40f * s),
        size = Size(26f * s, 6f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawCircle(color = bodyColor, radius = 15f * s, center = Offset(screenX, screenY - 46f * s))
    drawOval(color = darkBrown, topLeft = Offset(screenX - 17f * s, screenY - 52f * s), size = Size(9f * s, 16f * s))
    drawOval(color = darkBrown, topLeft = Offset(screenX + 8f * s, screenY - 52f * s), size = Size(9f * s, 16f * s))
    drawCircle(color = Color.Black, radius = 2.4f * s, center = Offset(screenX - 5f * s, screenY - 48f * s))
    drawCircle(color = Color.Black, radius = 2.4f * s, center = Offset(screenX + 5f * s, screenY - 48f * s))
    drawCircle(color = Color.Black, radius = 3.5f * s, center = Offset(screenX, screenY - 42f * s))
    drawLine(
        color = bodyColor,
        start = Offset(screenX, screenY - 22f * s),
        end = Offset(screenX + tailWag, screenY - 36f * s),
        strokeWidth = 5f * s,
        cap = StrokeCap.Round
    )

    if (runnerState == RunnerState.TRIPPED || runnerState == RunnerState.CAUGHT_BY_DOG) {
        drawCircle(
            color = Color(0xFFFFD700).copy(alpha = 0.35f),
            radius = 28f * s,
            center = Offset(screenX, screenY - 36f * s),
            style = Stroke(width = 3f * s)
        )
    }
}
