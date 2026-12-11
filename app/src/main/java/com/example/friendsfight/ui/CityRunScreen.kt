package com.example.friendsfight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.friendsfight.engine3d.CityRunGLView
import com.example.friendsfight.game.*
import kotlin.math.abs
import kotlin.math.hypot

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
    val swipeThresholdPx = with(density) { 24.dp.toPx() }
    val lifecycleOwner = LocalLifecycleOwner.current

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
        // 1. Real 3D OpenGL ES 3.0 Runner Scene
        CityRunGLView(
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
                    color = Color.Black.copy(alpha = 0.78f),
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
                                PowerUpType.BICYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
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
                                    .width(120.dp)
                                    .height(5.dp),
                                color = Color(0xFFFFD700),
                                trackColor = Color.DarkGray,
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Vehicle Horn / Bell Button (visible when riding Motorcycle or Bicycle)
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
                    .padding(top = 122.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xEE1B5E20),
                    border = BorderStroke(2.dp, Color(0xFFFFD700)),
                    shadowElevation = 8.dp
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
                color = Color.Black.copy(alpha = 0.65f),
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
                            text = "ওভি কুত্তা পায়ে কামড় দিয়েছে",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFE94560),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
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
                color = Color.Black.copy(alpha = 0.68f),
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
                color = Color.Black.copy(alpha = 0.68f),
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
                    color = Color.Black.copy(alpha = 0.68f),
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
                        .background(Color.Black.copy(alpha = 0.68f), CircleShape)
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
                color = Color.Black.copy(alpha = 0.50f)
            ) {
                Text(
                    text = "${engine.city.cityName} • ${engine.character.name}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.50f)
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
