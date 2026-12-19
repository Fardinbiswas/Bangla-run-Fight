package com.example.friendsfight.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.friendsfight.engine3d.CityRunGLView
import com.example.friendsfight.game.*

/**
 * Portrait-only, 100% gesture-controlled Run Mode screen.
 * ZERO virtual movement or gameplay buttons are shown during active gameplay.
 * Supports consecutive rapid swipes, axis dominance protection, and mission HUD.
 */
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
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPauseMenu by remember { mutableStateOf(false) }
    var didSwipeLane by remember { mutableStateOf(false) }
    var didSwipeUp by remember { mutableStateOf(false) }
    var didSwipeDown by remember { mutableStateOf(false) }

    val tutorialComplete = didSwipeLane && didSwipeUp && didSwipeDown

    // Android Back pauses Run Mode instead of immediately quitting
    BackHandler(enabled = engine.runnerState != RunnerState.GAME_OVER) {
        val next = !showPauseMenu
        showPauseMenu = next
        engine.setPaused(next)
    }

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
                Lifecycle.Event.ON_PAUSE -> {
                    engine.setPaused(true)
                    if (engine.runnerState != RunnerState.GAME_OVER) {
                        showPauseMenu = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!showPauseMenu) engine.setPaused(false)
                }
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
            .background(Color(0xFF0A1424))
            .pointerInput(engine, swipeThresholdPx, showPauseMenu) {
                if (showPauseMenu) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var gestureConsumed = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            // Subtle tap triggers vehicle horn/bell while riding (no button needed!)
                            if (!gestureConsumed && (engine.activePowerUp == PowerUpType.MOTORBIKE || engine.activePowerUp == PowerUpType.BICYCLE)) {
                                engine.triggerHorn()
                            }
                            break
                        }

                        if (!gestureConsumed) {
                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            val dir = SwipeGestureClassifier.classify(dx, dy, swipeThresholdPx)
                            if (dir != SwipeDirection.NONE) {
                                // Strictly ONE movement per complete finger gesture (lift finger before next swipe)
                                gestureConsumed = true
                                change.consume()
                                when (dir) {
                                    SwipeDirection.LEFT -> {
                                        engine.moveLeft()
                                        didSwipeLane = true
                                    }
                                    SwipeDirection.RIGHT -> {
                                        engine.moveRight()
                                        didSwipeLane = true
                                    }
                                    SwipeDirection.UP -> {
                                        engine.jump()
                                        didSwipeUp = true
                                    }
                                    SwipeDirection.DOWN -> {
                                        engine.duck()
                                        didSwipeDown = true
                                    }
                                    SwipeDirection.NONE -> {}
                                }
                            }
                        } else {
                            // Consume remaining drag events so fast swipes can NEVER move 2 lanes
                            change.consume()
                        }
                    }
                }
            }
    ) {
        // 1. Real 3D OpenGL ES 3.0 Runner Scene (Portrait framed)
        CityRunGLView(
            engine = engine,
            modifier = Modifier.fillMaxSize()
        )

        // 1.5 Protected Landing Hit Flash (first hit after flying absorbed safely)
        if (engine.landingHitFlashTimer > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(8f)
                    .background(Color(0xFFFF6D00).copy(alpha = (engine.landingHitFlashTimer * 0.34f).coerceIn(0f, 0.34f)))
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEEE65100),
                border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .systemBarsPadding()
                    .padding(top = 128.dp)
                    .zIndex(12f)
            ) {
                Text(
                    text = "SHIELD HIT! SAFE — NEXT HIT KO!",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }
        }

        // 2. Compact Portrait Safe-Area HUD (informational + tiny Pause icon only)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(20f)
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CityRunHud(
                engine = engine,
                onPause = {
                    showPauseMenu = true
                    engine.setPaused(true)
                }
            )

            // Compact Bengali announcement notification bar BELOW top HUD (never covers runner!)
            AnimatedVisibility(
                visible = engine.banglaAnnouncementText.isNotEmpty() && engine.runnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC0D2418),
                    border = BorderStroke(1.2.dp, Color(0xFFFFD700).copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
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
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Persistent Power-Up / Flight Descent / Landing Shield Countdown Timer
            val showPowerUpTimer = engine.runnerState != RunnerState.GAME_OVER &&
                (engine.activePowerUp != null || engine.isLandingFromFlight || engine.landingProtectionActive)
            if (showPowerUpTimer) {
                val isShieldMode = engine.activePowerUp == null
                val pType = engine.activePowerUp
                val pTime = if (!isShieldMode) {
                    engine.powerUpTimeRemaining.coerceIn(0f, CityRunEngine.MAX_POWERUP_DURATION)
                } else {
                    engine.landingProtectionTimer.coerceIn(0f, CityRunEngine.LANDING_PROTECTION_DURATION)
                }
                val maxT = if (!isShieldMode) CityRunEngine.MAX_POWERUP_DURATION else CityRunEngine.LANDING_PROTECTION_DURATION
                val progress = (pTime / maxT).coerceIn(0f, 1f)
                val barColor = if (isShieldMode) Color(0xFF00E5FF) else Color(0xFFFFD700)
                val labelText = when {
                    pType != null -> pType.displayName
                    engine.isLandingFromFlight -> "LANDING • SHIELD ON"
                    else -> "LANDING SHIELD (1 HIT)"
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.80f),
                    border = BorderStroke(1.5.dp, barColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isShieldMode -> Icons.Rounded.Shield
                                pType == PowerUpType.MOTORBIKE -> Icons.Rounded.TwoWheeler
                                pType == PowerUpType.BICYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
                                else -> Icons.Rounded.Flight
                            },
                            contentDescription = null,
                            tint = barColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(horizontalAlignment = Alignment.Start) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = String.format("%.1fs", pTime),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = barColor,
                                trackColor = Color.DarkGray
                            )
                        }
                    }
                }
            }
        }

        // 3. Temporary non-clickable swipe instructions (auto-hides after 5s OR once gestures performed)
        AnimatedVisibility(
            visible = !tutorialComplete && engine.animTime < 5.0f && engine.runnerState != RunnerState.GAME_OVER && !showPauseMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
                .zIndex(15f)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Swipe LEFT / RIGHT – Change lanes",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (didSwipeLane) Color(0xFF69F0AE) else Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Swipe UP – Jump",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (didSwipeUp) Color(0xFF69F0AE) else Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Swipe DOWN – Slide",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (didSwipeDown) Color(0xFF69F0AE) else Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 4. Pause Modal (triggered by Android Back or tiny top-right Pause icon)
        if (showPauseMenu && engine.runnerState != RunnerState.GAME_OVER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(30f)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(0.80f),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131D38)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PAUSED",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${engine.city.cityName} • ${engine.distanceMeters.toInt()}m • Score ${engine.score}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                        Button(
                            onClick = {
                                showPauseMenu = false
                                engine.setPaused(false)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) { Text("RESUME RUN", color = Color.White, fontWeight = FontWeight.ExtraBold) }
                        Button(
                            onClick = {
                                showPauseMenu = false
                                didSwipeLane = false; didSwipeUp = false; didSwipeDown = false
                                engine.startRun()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F3460)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) { Text("RESTART", color = Color.White, fontWeight = FontWeight.Bold) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    engine.stopRun()
                                    onChangeCity()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3949AB)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("MAPS", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1) }
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    engine.stopRun()
                                    onBackToMenu()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("EXIT", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                }
            }
        }

        // 5. Game Over Overlay
        if (engine.runnerState == RunnerState.GAME_OVER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(35f)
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
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFE94560),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "BANGLA RUN - GAME OVER",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0E1326),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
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

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                didSwipeLane = false; didSwipeUp = false; didSwipeDown = false
                                engine.startRun()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("RETRY RUN", color = Color.White, fontWeight = FontWeight.ExtraBold) }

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
                            ) { Text("SELECT MAP", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1) }
                            Button(
                                onClick = onBackToMenu,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("MAIN MENU", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CityRunHud(engine: CityRunEngine, onPause: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Distance pill (matching Image 2 Run Mode top-left)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.2.dp, Color(0xFFFFD700).copy(alpha = 0.85f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                    Text(
                        text = "${engine.distanceMeters.toInt()} m",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Score pill
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.2.dp, Color(0xFF69F0AE).copy(alpha = 0.85f))
            ) {
                Text(
                    text = "${engine.score}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Coins + subtle Pause icon (matching Image 2)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.2.dp, Color(0xFFFFD700).copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text(
                            text = "${engine.coinsCollected}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .size(34.dp)
                        .background(Color.Black.copy(alpha = 0.56f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Compact Biome / Mission Progress / Best Score bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val biomeText = buildString {
                    append(engine.city.cityName)
                    if (engine.datePalmRoadActive) append(" • Date Palms")
                    else if (engine.paddyFieldSectionActive) append(" • Paddy Fields")
                    else if (engine.bridgeSectionActive) append(" • Bridge")
                }
                Text(
                    text = biomeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Goal ${engine.missionTargetMeters}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF69F0AE),
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { engine.missionProgress },
                        modifier = Modifier.width(48.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = Color(0xFF69F0AE),
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                    Text(
                        text = "BEST ${engine.bestScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFE082),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
