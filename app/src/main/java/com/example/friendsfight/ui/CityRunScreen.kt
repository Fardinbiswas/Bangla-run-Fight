package com.example.friendsfight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    // Clamp game HUD fontScale locally (does NOT touch Android system accessibility settings)
    // so Android 11–16 devices render identical, non-overlapping HUD proportions.
    val clampedDensity = remember(density.density, density.fontScale) {
        Density(density.density, fontScale = density.fontScale.coerceIn(0.85f, 1.00f))
    }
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

        // 2. Compact Portrait Safe-Area HUD (clamped fontScale, single-line pills — consistent Android 11–16!)
        CompositionLocalProvider(LocalDensity provides clampedDensity) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(20f)
                .systemBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CityRunHud(
                engine = engine,
                onPause = {
                    showPauseMenu = true
                    engine.setPaused(true)
                }
            )

            // Compact Bengali Location Banner — crisp pill below mission bar, never covers view or clips!
            AnimatedVisibility(
                visible = engine.locationBannerTitleBn.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC0B3D2E),
                    border = BorderStroke(1.2.dp, Color(0xFFFFD700)),
                    modifier = Modifier.widthIn(max = 296.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = engine.locationBannerTitleBn,
                            fontSize = 13.sp,
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                        if (engine.locationBannerSubtitleBn.isNotEmpty()) {
                            Text(
                                text = engine.locationBannerSubtitleBn,
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Compact Solo Rank + Adrenaline Flow + Weather/Time + Police Chase pills (zero virtual buttons!)
            if (engine.hudRunnerState != RunnerState.GAME_OVER && engine.interactiveMission == InteractiveMissionMode.NONE) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (engine.hudFlowMultiplier > 1 || engine.hudFlowMomentum > 0.12f) {
                        val flowColor = when (engine.hudFlowMultiplier) {
                            5 -> Color(0xFFFFD700)
                            3 -> Color(0xFFFF6D00)
                            2 -> Color(0xFF00E5FF)
                            else -> Color(0xFF80D8FF)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xCC0D1B2A),
                            border = BorderStroke(1.2.dp, flowColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (engine.hudFlowMultiplier > 1) "FLOW ×${engine.hudFlowMultiplier}" else "FLOW",
                                    fontSize = 9.5.sp,
                                    color = flowColor,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                                LinearProgressIndicator(
                                    progress = { engine.hudFlowMomentum },
                                    modifier = Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = flowColor,
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }
                    }
                    if (engine.enableSoloAiRivals) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xBB0D47A1),
                            border = BorderStroke(1.dp, Color(0xFF80D8FF))
                        ) {
                            Text(
                                text = "SOLO #${engine.soloRank}/4",
                                fontSize = 10.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xAA14213D),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${engine.timeOfDay.label} • ${engine.weatherKind.label}",
                            fontSize = 10.sp,
                            color = if (engine.weatherKind == WeatherKind.RAIN) Color(0xFF80D8FF) else Color(0xFFFFE082),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (engine.policeChaseActive) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xDDB71C1C),
                            border = BorderStroke(1.dp, Color(0xFF40C4FF))
                        ) {
                            Text(
                                text = "POLICE CHASE!",
                                fontSize = 10.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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
                        fontSize = 11.sp,
                        color = Color(0xFFFFEB3B),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Optional unobtrusive FPS badge (ONLY when enabled in Settings — zero intrusive popups!)
            if (engine.showFpsIndicator && engine.hudRunnerState != RunnerState.GAME_OVER) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(0.8.dp, Color(0xFF69F0AE).copy(alpha = 0.7f))
                ) {
                    val gLabel = if (engine.graphicsMode == GraphicsQualityMode.SUPER) engine.effectiveSuperTier.label else "Existing"
                    Text(
                        text = "${engine.currentFps} FPS • $gLabel",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        fontSize = 9.sp,
                        color = Color(0xFF69F0AE),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        } // end CompositionLocalProvider(LocalDensity provides clampedDensity)

        // 3. Temporary non-clickable swipe instructions (auto-hides after 5s OR during vehicle missions)
        AnimatedVisibility(
            visible = !tutorialComplete && engine.tutorialActive && engine.interactiveMission == InteractiveMissionMode.NONE && engine.hudRunnerState != RunnerState.GAME_OVER && !showPauseMenu,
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

        // 3.2 Station-Based Train/Vehicle Mission Availability Prompt (natural approach — player chooses!)
        if (engine.interactiveMission == InteractiveMissionMode.NONE &&
            engine.pendingVehicleMission != InteractiveMissionMode.NONE &&
            engine.hudRunnerState != RunnerState.GAME_OVER &&
            !showPauseMenu
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xEE0B2E22),
                border = BorderStroke(2.dp, Color(0xFFFFD700)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 22.dp)
                    .zIndex(26f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = engine.pendingMissionLabelBn,
                        color = Color(0xFFFFEB3B),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = engine.pendingVehicleMission.storyBn,
                        color = Color.White,
                        fontSize = 10.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { engine.acceptPendingVehicleMission() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                        ) { Text("শুরু করুন ▶", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Black) }
                        Button(
                            onClick = { engine.dismissPendingVehicleMission() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) { Text("এড়িয়ে যান", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // 3.5 Contextual Vehicle Mission Controls (VISIBLE ONLY during Train / Bus / Car / Boat missions!)
        // Ordinary Run Mode remains 100% swipe-only with ZERO permanent movement buttons.
        if (engine.interactiveMission != InteractiveMissionMode.NONE && engine.hudRunnerState != RunnerState.GAME_OVER && !showPauseMenu) {
            val mode = engine.interactiveMission
            val progRatio = (engine.missionDrivingProgress / mode.goalMeters.coerceAtLeast(1f)).coerceIn(0f, 1f)
            CompositionLocalProvider(LocalDensity provides clampedDensity) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .zIndex(25f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val warnPulse = rememberInfiniteTransition(label = "brakeWarnPulse")
                    val warnBlink by warnPulse.animateFloat(
                        initialValue = 0.0f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(260, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "brakeBlink"
                    )
                    val showBrakeAlert = engine.brakeWarningActive
                    if (showBrakeAlert && engine.brakeWarningTextBn.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = lerp(Color(0xDD9B0000), Color(0xFFFF1744), warnBlink),
                            border = BorderStroke(1.8.dp, Color(0xFFFFEB3B)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠ ${engine.brakeWarningTextBn}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 10.dp)
                            )
                        }
                    }

                    if (engine.missionOvershotStop) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xEE5D1010),
                            border = BorderStroke(2.dp, Color(0xFFFF5252)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "আপনি স্টপেজ পার হয়ে গেছেন! সঠিক জায়গায় ব্রেক করুন।",
                                    color = Color(0xFFFFEBEE),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { engine.retryInteractiveMission() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) { Text("আবার চেষ্টা", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                                    Button(
                                        onClick = { engine.skipInteractiveMission() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) { Text("বাদ দিন", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xDD0D1B2A),
                        border = BorderStroke(
                            1.8.dp,
                            when {
                                engine.missionStopZoneState == StopZoneState.INSIDE_STOP_ZONE -> Color(0xFF00E676)
                                showBrakeAlert -> Color(0xFFFF5252)
                                else -> Color(0xFFFFD700)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mode.titleBn,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1A3252),
                                    border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "${engine.missionSpeedKmh.toInt()} km/h  •  G${engine.missionGear}",
                                        fontSize = 11.5.sp,
                                        color = if (showBrakeAlert && engine.missionSpeedKmh > VehicleScaleConfig.STOP_MAX_SPEED_KMH) Color(0xFFFF5252) else Color(0xFF69F0AE),
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            // Progress bar with visible golden STOP-ZONE tick near target!
                            Box(modifier = Modifier.fillMaxWidth().height(7.dp)) {
                                LinearProgressIndicator(
                                    progress = { progRatio },
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)),
                                    color = when {
                                        engine.missionStopZoneState == StopZoneState.INSIDE_STOP_ZONE -> Color(0xFF00E676)
                                        showBrakeAlert -> Color(0xFFFF5252)
                                        else -> Color(0xFF69F0AE)
                                    },
                                    trackColor = Color(0xFF263238)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxWidth(0.08f)
                                        .fillMaxHeight()
                                        .background(Color(0xFFFFEB3B).copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        engine.missionOvershotStop -> "স্টপেজ মিস! আবার চেষ্টা করুন।"
                                        engine.missionStopZoneState == StopZoneState.INSIDE_STOP_ZONE -> "STOP ZONE! BRAKE চেপে থামান!"
                                        showBrakeAlert -> engine.brakeWarningTextBn
                                        mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE && engine.missionSafeDockActive ->
                                            "সবাই উদ্ধার! নিরাপদ জেটিতে পৌঁছাও!"
                                        mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE ->
                                            "উদ্ধার: ${engine.missionRescuedCount}/${engine.missionStrandedTarget}"
                                        mode == InteractiveMissionMode.DHAKA_BUS_RESCUE ->
                                            "যাত্রী: ${engine.missionRescuedCount}/${engine.missionStrandedTarget} • ${engine.missionDrivingProgress.toInt()}/${mode.goalMeters.toInt()}m"
                                        else -> "${engine.missionDrivingProgress.toInt()} / ${mode.goalMeters.toInt()} m"
                                    },
                                    fontSize = 10.sp,
                                    color = when {
                                        engine.missionStopZoneState == StopZoneState.INSIDE_STOP_ZONE -> Color(0xFF00E676)
                                        engine.missionAwaitingBrakeStop || showBrakeAlert -> Color(0xFFFF5252)
                                        else -> Color.White
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "থামতে: ${engine.missionDistanceToStopMeters.toInt()}m",
                                    fontSize = 10.sp,
                                    color = Color(0xFFFFEB3B),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // === RESPONSIVE TWO-TIER CONTROLS (ZERO clipping on 320dp portrait OR landscape!) ===
                    // Tier 1: Compact Utility Strip (GEAR shifter + HORN/RESCUE + EXIT)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xEE1565C0),
                            border = BorderStroke(1.2.dp, Color(0xFF80D8FF)),
                            modifier = Modifier
                                .weight(1.1f)
                                .clickable { engine.cycleMissionGear() }
                        ) {
                            Text(
                                text = "GEAR: G${engine.missionGear} ↻",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                        if (mode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE) {
                            Button(
                                onClick = { engine.triggerMissionRescue() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("RESCUE", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1) }
                        } else {
                            Button(
                                onClick = { engine.triggerMissionHorn() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8F00)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("HORN", color = Color.Black, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1) }
                        }
                        Button(
                            onClick = { engine.requestExitVehicle() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(0.9f)
                        ) { Text("EXIT", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1) }
                    }

                    // Tier 2: Primary Thumb Pedals (LEFT/RIGHT steer + always-visible BRAKE & DRIVE!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { engine.moveLeft() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xDD1F4068)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("◀ LEFT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1) }
                        Button(
                            onClick = { engine.moveRight() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xDD1F4068)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("RIGHT ▶", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1) }

                        val brakeColor = if (showBrakeAlert) {
                            lerp(Color(0xFFD50000), Color(0xFFFF5252), warnBlink)
                        } else {
                            Color(0xDDD32F2F)
                        }
                        val brakeScale = if (showBrakeAlert) 1.0f + 0.08f * warnBlink else 1.0f
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = brakeColor,
                            border = BorderStroke(if (showBrakeAlert) 2.2.dp else 1.dp, if (showBrakeAlert) Color(0xFFFFEB3B) else Color.White.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1.05f)
                                .scale(brakeScale)
                                .pointerInput(engine) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        engine.setMissionBrake(true)
                                        waitForUpOrCancellation()
                                        engine.setMissionBrake(false)
                                    }
                                }
                        ) {
                            Text(
                                "BRAKE",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (engine.missionAccelHeld) Color(0xFF00C853) else Color(0xEE2E7D32),
                            border = BorderStroke(1.6.dp, Color(0xFFA5D6A7)),
                            modifier = Modifier
                                .weight(1.15f)
                                .pointerInput(engine) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        engine.setMissionAccelerate(true)
                                        waitForUpOrCancellation()
                                        engine.setMissionAccelerate(false)
                                    }
                                }
                        ) {
                            Text(
                                "DRIVE ▶",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp)
                            )
                        }
                    }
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
                        // Live mid-run Graphics Switcher (preserves position, coins, distance & missions!)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GraphicsQualityMode.entries.forEach { gMode ->
                                val isSel = engine.graphicsMode == gMode
                                Button(
                                    onClick = { engine.setGraphicsQuality(gMode) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSel) Color(0xFFFFB300) else Color(0xFF1A2746)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (gMode == GraphicsQualityMode.SUPER) "SUPER GFX" else "EXISTING",
                                        color = if (isSel) Color.Black else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        // Quick Super Quality sub-tier chips (Low / Medium / High / Auto) inside Pause when SUPER is active
                        if (engine.graphicsMode == GraphicsQualityMode.SUPER) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    SuperQualityTier.AUTO,
                                    SuperQualityTier.SUPER_LOW,
                                    SuperQualityTier.SUPER_MEDIUM,
                                    SuperQualityTier.SUPER_HIGH
                                ).forEach { tier ->
                                    val active = engine.superQualityTier == tier
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (active) Color(0xFF2E7D32) else Color(0xFF15203A),
                                        border = BorderStroke(1.dp, if (active) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.2f)),
                                        modifier = Modifier.weight(1f).clickable { engine.applySuperQualityTier(tier) }
                                    ) {
                                        Text(
                                            text = tier.label.replace("Super ", ""),
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.padding(vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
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
                                if (engine.isNewBestRecord) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFD700)) {
                                        Text(
                                            text = "NEW BEST RECORD!",
                                            fontSize = 10.sp,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                        )
                                    }
                                }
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
                                    text = "Coins: +${engine.coinsCollected}  •  Max Flow: ×${engine.flowController.maxMultiplierReached}  •  Near-Miss: ${engine.nearMissCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF80D8FF),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Stunts: ${engine.stuntJumpCount}  •  Police Escapes: ${engine.policeEscapeCount}  •  Roof: ${engine.roofRunMeters.toInt()}m",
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

        // Compact Biome / Mission Progress / Best Score bar (prevents vertical BEST wrap on Android 16!)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.52f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    else if (engine.datePalmRoadActive) append(" • Palms")
                    else if (engine.paddyFieldSectionActive) append(" • Paddy")
                }
                Text(
                    text = biomeText,
                    fontSize = 10.sp,
                    color = if (engine.onTrainRoof) Color(0xFFFFD700) else Color.White.copy(alpha = 0.94f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${engine.missionTargetMeters}m",
                        fontSize = 10.sp,
                        color = Color(0xFF69F0AE),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    LinearProgressIndicator(
                        progress = { engine.missionProgress },
                        modifier = Modifier.width(34.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = Color(0xFF69F0AE),
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                    Text(
                        text = "BEST ${engine.bestScore}",
                        fontSize = 10.sp,
                        color = Color(0xFFFFE082),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Ultra-compact Active Run Missions Strip (3 equal cards, strictly single-line text)
        if (engine.activeMissions.isNotEmpty() && engine.hudRunnerState != RunnerState.GAME_OVER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                engine.activeMissions.take(3).forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (m.completed) Color(0xCC1B5E20) else Color.Black.copy(alpha = 0.48f),
                        border = BorderStroke(0.8.dp, if (m.completed) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)) {
                            Text(
                                text = m.type.title,
                                fontSize = 8.5.sp,
                                color = if (m.completed) Color(0xFF69F0AE) else Color(0xFFFFE082),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                            Text(
                                text = if (m.completed) "DONE!" else m.displayProgress,
                                fontSize = 9.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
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
