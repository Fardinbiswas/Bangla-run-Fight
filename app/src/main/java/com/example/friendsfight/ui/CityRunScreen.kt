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
    specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE,
    onBackToMenu: () -> Unit,
    onChangeCity: () -> Unit
) {
    val context = LocalContext.current
    val engine = remember(city, character, specialChallenge) { CityRunEngine(city, character, context, specialChallenge) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPauseMenu by remember { mutableStateOf(false) }
    var didSwipeLane by remember { mutableStateOf(false) }
    var didSwipeUp by remember { mutableStateOf(false) }
    var didSwipeDown by remember { mutableStateOf(false) }

    val tutorialComplete = didSwipeLane && didSwipeUp && didSwipeDown

    // Android Back pauses Run Mode instead of immediately quitting
    BackHandler(enabled = engine.hudRunnerState != RunnerState.GAME_OVER) {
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
                    if (engine.hudRunnerState != RunnerState.GAME_OVER) {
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

            // Authentic Bengali Location Banner (responsive width & padding — never clipped at screen edges!)
            AnimatedVisibility(
                visible = engine.locationBannerTitleBn.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEE0B3D2E),
                    border = BorderStroke(2.dp, Color(0xFFFFD700)),
                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(0.92f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = engine.locationBannerTitleBn,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true
                        )
                        if (engine.locationBannerSubtitleBn.isNotEmpty()) {
                            Text(
                                text = engine.locationBannerSubtitleBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = true
                            )
                        }
                    }
                }
            }

            // Rajbari Station Rescue Mission Strip (active during station rescue!)
            AnimatedVisibility(
                visible = engine.stationMissionActive && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD1A237E),
                    border = BorderStroke(1.5.dp, Color(0xFF69F0AE))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "মিশন: ${engine.stationMissionTitleBn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Text(
                            text = "${engine.stationMissionProgress}/${engine.stationMissionTarget}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF69F0AE),
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Alive Village NPC Bengali speech bubble (rare, non-repetitive!)
            AnimatedVisibility(
                visible = engine.npcDialogueText.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xEEFFF8E1),
                    border = BorderStroke(1.5.dp, Color(0xFF795548))
                ) {
                    Text(
                        text = "গ্রামবাসী: \"${engine.npcDialogueText}\"",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF3E2723),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Compact Bengali announcement notification bar BELOW top HUD (never covers runner!)
            AnimatedVisibility(
                visible = engine.banglaAnnouncementText.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER,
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

            // Persistent Power-Up / Flight Descent / Landing Shield / Bonus Power-Up Timers
            val showPowerUpTimer = engine.hudRunnerState != RunnerState.GAME_OVER &&
                (engine.activePowerUp != null || engine.isLandingFromFlight || engine.landingProtectionActive || engine.activeBonusPowerUp != null)
            if (showPowerUpTimer) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (engine.activePowerUp != null || engine.isLandingFromFlight || engine.landingProtectionActive) {
                        val isShieldMode = engine.activePowerUp == null
                        val pType = engine.activePowerUp
                        val pTime = if (!isShieldMode) {
                            engine.hudPowerUpTime.coerceIn(0f, pType?.maxDuration ?: CityRunEngine.MAX_POWERUP_DURATION)
                        } else {
                            engine.hudLandingProtTime.coerceIn(0f, CityRunEngine.LANDING_PROTECTION_DURATION)
                        }
                        val maxT = if (!isShieldMode) (pType?.maxDuration ?: CityRunEngine.MAX_POWERUP_DURATION) else CityRunEngine.LANDING_PROTECTION_DURATION
                        val progress = (pTime / maxT).coerceIn(0f, 1f)
                        val barColor = if (isShieldMode) Color(0xFF00E5FF) else Color(0xFFFFD700)
                        val labelText = when {
                            pType != null -> pType.displayName
                            engine.isLandingFromFlight -> "LANDING • SHIELD"
                            else -> "LANDING SHIELD"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.2.dp, barColor)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when {
                                            isShieldMode -> Icons.Rounded.Shield
                                            pType == PowerUpType.MOTORBIKE -> Icons.Rounded.TwoWheeler
                                            pType == PowerUpType.BICYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
                                            else -> Icons.Rounded.Flight
                                        },
                                        contentDescription = null, tint = barColor, modifier = Modifier.size(14.dp)
                                    )
                                    Text("$labelText ${String.format("%.1fs", pTime)}", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.width(108.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = barColor, trackColor = Color.DarkGray
                                )
                            }
                        }
                    }

                    engine.activeBonusPowerUp?.let { bp ->
                        val bpTime = engine.hudBonusTime.coerceIn(0f, bp.maxDuration)
                        val bpCol = Color(0xFF69F0AE)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.2.dp, bpCol)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("${bp.displayName} ${String.format("%.1fs", bpTime)}", style = MaterialTheme.typography.labelSmall, color = bpCol, fontWeight = FontWeight.ExtraBold)
                                Spacer(modifier = Modifier.height(2.dp))
                                LinearProgressIndicator(
                                    progress = { (bpTime / bp.maxDuration).coerceIn(0f, 1f) },
                                    modifier = Modifier.width(100.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = bpCol, trackColor = Color.DarkGray
                                )
                            }
                        }
                    }
                }
            }

            // Incoming Train Warning Alert Strip (clear fair reaction cue!)
            AnimatedVisibility(
                visible = engine.incomingTrainWarningLane >= 0 && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val laneLabel = when (engine.incomingTrainWarningLane) {
                    0 -> "LEFT TRACK"
                    1 -> "CENTER TRACK"
                    else -> "RIGHT TRACK"
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xDDD50000),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD700))
                ) {
                    Text(
                        text = "⚠ TRAIN INCOMING: $laneLabel!",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Compact Mission Complete / Gap Bonus Popup Banner
            AnimatedVisibility(
                visible = engine.eventBannerText.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xDD1B5E20),
                    border = BorderStroke(1.2.dp, Color(0xFFFFD700))
                ) {
                    Text(
                        text = engine.eventBannerText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFEB3B),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // 3. Temporary non-clickable swipe instructions (auto-hides after 5s OR once gestures performed)
        AnimatedVisibility(
            visible = !tutorialComplete && engine.tutorialActive && engine.hudRunnerState != RunnerState.GAME_OVER && !showPauseMenu,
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
        if (showPauseMenu && engine.hudRunnerState != RunnerState.GAME_OVER) {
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
        if (engine.hudRunnerState == RunnerState.GAME_OVER) {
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
                                    text = "Coins: +${engine.coinsCollected}  •  Roof: ${engine.roofRunMeters.toInt()}m  •  Gaps: ${engine.carriageGapsJumped}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF69F0AE),
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Trains Avoided: ${engine.trainsAvoided}  •  Missions Done: ${engine.missionsCompletedThisRun}  •  +${engine.xpEarnedThisRun} XP",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF80D8FF),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (engine.newAchievements.isNotEmpty()) {
                                    Text(
                                        text = "Unlocked: ${engine.newAchievements.joinToString { it.title }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFD700),
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Text(
                                    text = "Best Score: ${engine.bestScore}  •  Rank ${engine.missionRepo.getRank()}",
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
                        text = "${engine.hudDistanceMeters} m",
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
                    text = "${engine.hudScore}",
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
                            text = "${engine.hudCoins}",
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
                    if (engine.isSwimming) {
                        append("সাঁতার • ${engine.activeLocationBn}")
                    } else if (engine.activeLocationBn.isNotEmpty()) {
                        append(engine.activeLocationBn)
                    } else {
                        append(engine.currentEnvironmentKind.displayName)
                    }
                    if (engine.onTrainRoof) append(" • TRAIN ROOF")
                    else if (engine.datePalmRoadActive) append(" • Date Palms")
                    else if (engine.paddyFieldSectionActive) append(" • Paddy Fields")
                }
                Text(
                    text = biomeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (engine.onTrainRoof) Color(0xFFFFD700) else Color.White.copy(alpha = 0.92f),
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
                        modifier = Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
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

        // Ultra-compact Active Run Missions Strip (3 objectives, top-edge safe area, never covers character!)
        if (engine.activeMissions.isNotEmpty() && engine.runnerState != RunnerState.GAME_OVER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                engine.activeMissions.take(3).forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (m.completed) Color(0xCC1B5E20) else Color.Black.copy(alpha = 0.46f),
                        border = BorderStroke(0.8.dp, if (m.completed) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text(
                                text = m.type.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (m.completed) Color(0xFF69F0AE) else Color(0xFFFFE082),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.78f
                            )
                            Text(
                                text = if (m.completed) "DONE!" else m.displayProgress,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.76f
                            )
                            LinearProgressIndicator(
                                progress = { m.ratio },
                                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                color = if (m.completed) Color(0xFF69F0AE) else Color(0xFFFFD700),
                                trackColor = Color.White.copy(alpha = 0.18f)
                            )
                        }
                    }
                }
            }
        }
    }
}
