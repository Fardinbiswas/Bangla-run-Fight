package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.friendsfight.engine3d.CityRunGLView
import com.example.friendsfight.engine3d.MultiFighterArenaGLView
import com.example.friendsfight.engine3d.RemoteRunnerAvatar
import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.*
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Friends Play RUN RACE reusing the EXACT existing CityRunEngine, CityRunGLView,
 * Dhaka, Rajbari, Gazipur & Bangladeshi Village worlds!
 */
@Composable
fun FriendsRunRaceScreen(
    mpManager: LanMultiplayerManager,
    initialSnapshot: RoomSnapshot,
    onExitToMenu: () -> Unit
) {
    val context = LocalContext.current
    val statsRepo = remember { PlayerStatsRepository(context) }
    val allChars = remember { getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes }
    val localChar = remember {
        val id = statsRepo.getSelectedCharacterId()
        allChars.find { it.id == id } ?: createRiya(0f)
    }
    val snap = mpManager.currentSnapshot ?: initialSnapshot
    val engine = remember(snap.sessionId) {
        CityRunEngine(
            city = snap.city,
            character = localChar,
            context = context,
            enableSoloAiRivals = false,
            worldSeed = snap.worldSeed
        )
    }
    val swipePx = with(LocalDensity.current) { 24.dp.toPx() }
    var rewardClaimed by remember(snap.sessionId) { mutableStateOf(false) }

    // Sync weather & time-of-day from host snapshot (zero GC!)
    LaunchedEffect(snap.weatherName, snap.timeOfDayName) {
        if (!mpManager.isHost) {
            engine.applyMultiplayerWeather(snap.timeOfDayName, snap.weatherName)
        }
    }

    LaunchedEffect(engine) {
        var lastRemoteSfxAt = 0L
        engine.onLocalSfxTriggered = { key ->
            mpManager.sendSfxEvent(key)
        }
        mpManager.onRemoteSfxReceived = { _, key ->
            val now = System.currentTimeMillis()
            // Throttle remote race SFX slightly so overlapping coin pickups never crackle
            if (now - lastRemoteSfxAt >= 90L && (key == "jump" || key == "land" || key == "coin" || key == "gap_bonus")) {
                lastRemoteSfxAt = now
                engine.audioManager.playSoundEffect(key)
            }
        }
        engine.startRun()
        var lastNs = 0L
        var syncAccum = 0f
        var wxAccum = 0f
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.updateGame(dt)
                    syncAccum += dt
                    wxAccum += dt
                    if (mpManager.isHost && wxAccum >= 4.0f) {
                        wxAccum = 0f
                        mpManager.hostPublishWeather(engine.timeOfDay.name, engine.weatherKind.name)
                    }
                    if (syncAccum >= 0.08f) {
                        syncAccum = 0f
                        mpManager.publishLocalRaceState(
                            lanePos = engine.visualLanePos,
                            playerY = engine.playerY,
                            distanceMeters = engine.distanceMeters,
                            score = engine.score,
                            coins = engine.coinsCollected,
                            eliminated = engine.runnerState == RunnerState.GAME_OVER
                        )
                    }
                }
                lastNs = ns
            }
        }
    }

    LaunchedEffect(snap.matchOver) {
        if (snap.matchOver && !rewardClaimed) {
            rewardClaimed = true
            statsRepo.claimMultiplayerRewardOnce(snap.sessionId, snap.rewardCoins.coerceAtLeast(100))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            engine.onLocalSfxTriggered = null
            mpManager.onRemoteSfxReceived = null
            engine.stopRun()
        }
    }

    val rivals = snap.raceStates
        .filter { it.id != mpManager.localPlayerId }
        .map { rs ->
            RemoteRunnerAvatar(
                id = rs.id,
                character = allChars.find { it.id == rs.characterId } ?: createRiya(0f),
                lanePos = rs.lanePos,
                distanceDeltaMeters = rs.distanceMeters - engine.distanceMeters,
                playerY = rs.playerY,
                isEliminated = rs.eliminated
            )
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(engine, swipePx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var gestureConsumed = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (!gestureConsumed) {
                            val dir = SwipeGestureClassifier.classify(ch.position.x - startPos.x, ch.position.y - startPos.y, swipePx)
                            if (dir != SwipeDirection.NONE) {
                                gestureConsumed = true
                                ch.consume()
                                when (dir) {
                                    SwipeDirection.LEFT -> engine.moveLeft()
                                    SwipeDirection.RIGHT -> engine.moveRight()
                                    SwipeDirection.UP -> engine.jump()
                                    SwipeDirection.DOWN -> engine.duck()
                                    SwipeDirection.NONE -> {}
                                }
                            }
                        } else {
                            ch.consume()
                        }
                    }
                }
            }
    ) {
        CityRunGLView(engine = engine, remoteRunners = rivals, modifier = Modifier.fillMaxSize())

        // Fixed Top HUD + Race Standings
        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(20f).systemBarsPadding().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.78f), border = BorderStroke(1.dp, Color(0xFFFFD700))) {
                    val distLabel = if (snap.runMatchType == RunMatchType.CLASSIC_RACE) {
                        "${engine.distanceMeters.toInt()}/${MultiplayerConstants.RACE_TARGET_METERS.toInt()}m"
                    } else {
                        "${engine.distanceMeters.toInt()}m"
                    }
                    Text(
                        text = "${snap.city.cityName} • ${snap.runMatchType.displayName} • $distLabel",
                        color = Color(0xFFFFD700), fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                IconButton(onClick = { mpManager.leaveRoom(); onExitToMenu() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Leave Race", tint = Color.White)
                }
            }

            // Live 2–4 Player Standings Card
            Surface(shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.72f)) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    snap.raceStates.sortedByDescending { it.distanceMeters }.forEachIndexed { idx, r ->
                        val status = when { r.finished -> "FINISH"; r.eliminated -> "OUT"; else -> "RUN" }
                        Text(
                            text = "${idx + 1}. ${r.name}  •  ${r.distanceMeters.toInt()}m  •  Pts ${r.score}  •  Coins ${r.coins}  [$status]",
                            color = if (r.id == mpManager.localPlayerId) Color(0xFF69F0AE) else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (snap.matchOver) {
            Box(modifier = Modifier.fillMaxSize().zIndex(30f).background(Color.Black.copy(alpha = 0.8f)), contentAlignment = Alignment.Center) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141B36)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(snap.winnerLabel.ifEmpty { "RACE FINISHED!" }, color = Color(0xFFFFD700), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("Reward: +${snap.rewardCoins} coins (saved safely)", color = Color(0xFF69F0AE))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (mpManager.isHost) {
                                Button(
                                    onClick = { mpManager.rematchMatch() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                                ) {
                                    Text("REMATCH", fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(onClick = { mpManager.leaveRoom(); onExitToMenu() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))) {
                                Text("BACK TO MENU", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Friends Play FRIENDS FIGHT (2P–4P FFA) & TEAM UP AGAINST ENEMIES (Co-op vs AI/Aliens/Creatures/Boss).
 * Reuses the EXACT existing MultiFighterArenaGLView, arenas, characters, weapons, and skills!
 */
@Composable
fun FriendsMultiCombatScreen(
    mpManager: LanMultiplayerManager,
    initialSnapshot: RoomSnapshot,
    onExitToMenu: () -> Unit
) {
    val context = LocalContext.current
    val statsRepo = remember { PlayerStatsRepository(context) }
    val audio = remember { AudioManager(context) }
    val snap = mpManager.currentSnapshot ?: initialSnapshot
    val hostEngine = remember(snap.sessionId) {
        if (mpManager.isHost) {
            MultiplayerCombatEngine(snap.mode, snap.arena, snap.players, snap.fightMatchType)
        } else null
    }
    var holdLeft by remember { mutableStateOf(false) }
    var holdRight by remember { mutableStateOf(false) }
    var holdBlock by remember { mutableStateOf(false) }
    var rewardClaimed by remember(snap.sessionId) { mutableStateOf(false) }

    // Start battle BGM + arena ambience on BOTH host and client devices (switches to BOSS_FIGHT on Wave 3)
    LaunchedEffect(snap.coopWave, snap.mode, snap.arena) {
        val bgmMode = if (snap.mode == MultiplayerMode.COOP_BATTLE && snap.coopWave >= 3) {
            AudioManager.AudioMode.BOSS_FIGHT
        } else {
            AudioManager.AudioMode.FIGHTING
        }
        audio.startBackgroundMusic(bgmMode)
        audio.startAmbientSound(snap.arena.name)
    }

    // Wire client remote SFX receiver so clients hear authoritative hits, weapon impacts, jumps, blocks & KO
    LaunchedEffect(mpManager.isHost) {
        if (!mpManager.isHost) {
            mpManager.onRemoteSfxReceived = { _, key ->
                audio.playSoundEffect(key)
            }
        }
        audio.speakBangla("মার! আরও জোরে মার!")
    }

    // Wire host authoritative action handling, audio broadcast & 60 Hz physics / 20 Hz snapshot broadcasts
    LaunchedEffect(hostEngine) {
        if (hostEngine != null) {
            hostEngine.onSoundEvent = { key ->
                audio.playSoundEffect(key)
                mpManager.sendSfxEvent(key)
            }
            mpManager.onCombatActionReceived = { pid, act, l, r, b ->
                hostEngine.applyInput(pid, act, l, r, b)
            }
            var lastNs = 0L
            var broadcastAccum = 0f
            while (true) {
                withFrameNanos { ns ->
                    if (lastNs != 0L) {
                        val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                        hostEngine.applyInput(mpManager.localPlayerId, "NONE", holdLeft, holdRight, holdBlock)
                        hostEngine.updatePhysics(dt)
                        broadcastAccum += dt
                        if (broadcastAccum >= 0.05f) {
                            broadcastAccum = 0f
                            mpManager.hostPublishCombatSnapshot(
                                combatStates = hostEngine.exportNetStates(),
                                roundTimer = hostEngine.roundTimer.toInt(),
                                bossPhase = hostEngine.bossPhase,
                                coopWave = hostEngine.coopWave,
                                matchOver = hostEngine.matchOver,
                                winnerLabel = hostEngine.winnerLabel,
                                rewardCoins = hostEngine.rewardCoins
                            )
                        }
                    }
                    lastNs = ns
                }
            }
        }
    }

    // Client sends continuous hold state
    LaunchedEffect(holdLeft, holdRight, holdBlock) {
        if (!mpManager.isHost) {
            while (true) {
                mpManager.sendCombatAction("NONE", holdLeft, holdRight, holdBlock)
                delay(70L)
            }
        }
    }

    LaunchedEffect(snap.matchOver) {
        if (snap.matchOver && !rewardClaimed) {
            rewardClaimed = true
            audio.playSoundEffect("ko")
            audio.speakBangla("জিতে গেছিস!")
            statsRepo.claimMultiplayerRewardOnce(snap.sessionId, snap.rewardCoins.coerceAtLeast(80))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            hostEngine?.onSoundEvent = null
            mpManager.onRemoteSfxReceived = null
            audio.stopBackgroundMusic()
            audio.stopAmbientSound()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A081D))) {
        MultiFighterArenaGLView(
            arenaTheme = snap.arena,
            fighters = snap.combatStates,
            modifier = Modifier.fillMaxSize()
        )

        // Top Player Health Bars + Shared Boss Bar
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(20f).systemBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val label = when {
                    snap.mode == MultiplayerMode.COOP_BATTLE -> "CO-OP WAVE ${snap.coopWave}/3 • ${snap.arena.displayName}"
                    snap.fightMatchType.isTeamBased -> "${snap.fightMatchType.displayName} TEAM • ${snap.arena.displayName}"
                    else -> "${snap.fightMatchType.displayName} • ${snap.arena.displayName}"
                }
                Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(1.dp, Color(0xFFFFD700))) {
                    Text("$label • ${snap.roundTimer}s", color = Color(0xFFFFD700), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                IconButton(onClick = { mpManager.leaveRoom(); onExitToMenu() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Leave", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                snap.combatStates.filter { !it.isAi }.forEach { f ->
                    val frac = (f.hp / f.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val teamTag = if (snap.fightMatchType.isTeamBased) if (f.teamId == 0) "[A] " else "[B] " else ""
                    val barCol = when {
                        frac < 0.25f -> Color(0xFFD32F2F)
                        snap.fightMatchType.isTeamBased && f.teamId == 1 -> Color(0xFFE53935)
                        snap.fightMatchType.isTeamBased -> Color(0xFF1E88E5)
                        else -> Color(0xFF2E7D32)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$teamTag${f.name} ${f.hp.toInt()}/${f.maxHp.toInt()}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        Box(modifier = Modifier.fillMaxWidth().height(12.dp).background(Color(0xFFFFD600), RoundedCornerShape(6.dp))) {
                            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(frac).background(barCol, RoundedCornerShape(6.dp)))
                        }
                    }
                }
            }
            // Co-op shared enemy / boss bars
            val aiList = snap.combatStates.filter { it.isAi && it.alive }
            if (aiList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    aiList.forEach { ai ->
                        val frac = (ai.hp / ai.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ai.isBoss) "BOSS P${snap.bossPhase}: ${ai.name} ${ai.hp.toInt()}/${ai.maxHp.toInt()}" else "${ai.name} ${ai.hp.toInt()}/${ai.maxHp.toInt()}",
                                color = if (ai.isBoss) Color(0xFFFFD700) else Color(0xFFFF8A80),
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1
                            )
                            Box(modifier = Modifier.fillMaxWidth().height(10.dp).background(Color(0xFFFFD600), RoundedCornerShape(5.dp))) {
                                Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(frac).background(Color(0xFFC62828), RoundedCornerShape(5.dp)))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls
        if (!snap.matchOver) {
            Box(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(14.dp).zIndex(20f)) {
                Row(modifier = Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PressHoldButton(Icons.AutoMirrored.Rounded.ArrowBack, "LEFT", Color(0xFF162447), size = 56.dp, onPressDown = { holdLeft = true }, onRelease = { holdLeft = false })
                    PressHoldButton(Icons.Rounded.KeyboardArrowUp, "JUMP", Color(0xFF162447), size = 56.dp, onPressDown = { mpManager.sendCombatAction("JUMP", holdLeft, holdRight, holdBlock) }, onRelease = {})
                    PressHoldButton(Icons.AutoMirrored.Rounded.ArrowForward, "RIGHT", Color(0xFF162447), size = 56.dp, onPressDown = { holdRight = true }, onRelease = { holdRight = false })
                }
                Column(modifier = Modifier.align(Alignment.BottomEnd), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PressHoldButton(Icons.Rounded.FlashOn, "PUNCH", Color(0xFFE94560), size = 50.dp, onPressDown = { mpManager.sendCombatAction("PUNCH", holdLeft, holdRight, holdBlock) }, onRelease = {})
                        PressHoldButton(Icons.Rounded.FitnessCenter, "H.PUNCH", Color(0xFFD32F2F), size = 50.dp, onPressDown = { mpManager.sendCombatAction("HEAVY_PUNCH", holdLeft, holdRight, holdBlock) }, onRelease = {})
                        PressHoldButton(Icons.Rounded.SportsMartialArts, "KICK", Color(0xFFFF9800), size = 50.dp, onPressDown = { mpManager.sendCombatAction("KICK", holdLeft, holdRight, holdBlock) }, onRelease = {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PressHoldButton(Icons.AutoMirrored.Rounded.DirectionsRun, "DODGE", Color(0xFF00897B), size = 50.dp, onPressDown = { mpManager.sendCombatAction("DODGE", holdLeft, holdRight, holdBlock) }, onRelease = {})
                        PressHoldButton(Icons.Rounded.Shield, "BLOCK", Color(0xFF2196F3), size = 50.dp, onPressDown = { holdBlock = true }, onRelease = { holdBlock = false })
                        PressHoldButton(Icons.Rounded.LocalFireDepartment, "SPCL", Color(0xFF00E5FF), size = 52.dp, onPressDown = { mpManager.sendCombatAction("SPECIAL", holdLeft, holdRight, holdBlock) }, onRelease = {})
                        PressHoldButton(Icons.Rounded.AutoAwesome, "ULT", Color(0xFFFFAB00), size = 52.dp, onPressDown = { mpManager.sendCombatAction("ULTIMATE", holdLeft, holdRight, holdBlock) }, onRelease = {})
                    }
                }
            }
        }

        if (snap.matchOver) {
            Box(modifier = Modifier.fillMaxSize().zIndex(30f).background(Color.Black.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF141B36)), border = BorderStroke(2.dp, Color(0xFFFFD700))) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(snap.winnerLabel.ifEmpty { "MATCH OVER" }, color = Color(0xFFFFD700), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("Reward: +${snap.rewardCoins} coins (saved safely)", color = Color(0xFF69F0AE))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (mpManager.isHost) {
                                Button(
                                    onClick = {
                                        val eng = MultiplayerCombatEngine(snap.mode, snap.arena, snap.players, snap.fightMatchType)
                                        mpManager.rematchMatch(eng.exportNetStates())
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                                ) {
                                    Text("REMATCH", fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(onClick = { mpManager.leaveRoom(); onExitToMenu() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))) {
                                Text("BACK TO MENU", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
