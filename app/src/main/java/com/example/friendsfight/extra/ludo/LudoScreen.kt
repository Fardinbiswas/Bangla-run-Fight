package com.example.friendsfight.extra.ludo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.extra.*
import com.example.friendsfight.game.AudioManager
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.multiplayer.ConnectionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class LudoMode(val label: String) {
    LOCAL_1P_AI("1P vs 3 AI"),
    LOCAL_2P("2 Players"),
    LOCAL_3P("3 Players"),
    LOCAL_4P("4 Players"),
    HOTSPOT_LAN("Hotspot LAN")
}

private data class TokenHopAnim(
    val color: LudoColor,
    val tokenIdx: Int,
    val fromStep: Int,
    val toStep: Int
)

private data class BurstEffect(
    val gridR: Float,
    val gridC: Float,
    val color: Color
)

@Composable
fun LudoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ExtraGameStore(context) }
    val audio = remember { AudioManager(context) }
    val playerRepo = remember { PlayerStatsRepository(context) }
    val localName = remember { playerRepo.getPlayerName() ?: "Player" }
    val lan = remember { ExtraGameLanManager() }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) { onDispose { lan.release() } }

    var mode by remember { mutableStateOf<LudoMode?>(null) }
    var state by remember { mutableStateOf(LudoState.createGame(1, fillWithAi = true, listOf(localName))) }
    var fillAi by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var lanPlaying by remember { mutableStateOf(false) }
    var recordedResult by remember { mutableStateOf(false) }

    // Synchronized animated dice rolling, tumbling glow & quadrant gliding
    var isRollingDice by remember { mutableStateOf(false) }
    var previewDiceFace by remember { mutableIntStateOf(1) }
    var diceSpinToggle by remember { mutableStateOf(false) }
    val diceAngle by animateFloatAsState(
        targetValue = if (diceSpinToggle) 360f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "diceSpin"
    )
    val targetBiasX = when (state.currentTurnSeat) {
        0, 3 -> -0.76f
        else -> 0.76f
    }
    val targetBiasY = when (state.currentTurnSeat) {
        0, 1 -> -0.76f
        else -> 0.76f
    }
    val animatedBiasX by animateFloatAsState(
        targetValue = targetBiasX,
        animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing),
        label = "diceBiasX"
    )
    val animatedBiasY by animateFloatAsState(
        targetValue = targetBiasY,
        animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing),
        label = "diceBiasY"
    )

    // Smooth step-by-step hopping animation & capture burst VFX!
    var activeHop by remember { mutableStateOf<TokenHopAnim?>(null) }
    val hopProgress = remember { Animatable(1f) }
    var burstEffect by remember { mutableStateOf<BurstEffect?>(null) }
    val burstProgress = remember { Animatable(1f) }

    val pulseTransition = rememberInfiniteTransition(label = "ludoPulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowPulse"
    )
    val sunDrift by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sunDrift"
    )
    val confettiPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Restart),
        label = "confetti"
    )

    // Track state deltas for synchronized Ludo audio + capture particle bursts + hop animation
    var prevStateSnapshot by remember { mutableStateOf(state) }

    LaunchedEffect(state, mode) {
        val prev = prevStateSnapshot
        prevStateSnapshot = state
        if (mode == null) return@LaunchedEffect

        // Detect which token moved for hop arc animation!
        var movedSeatIdx = -1
        var movedTokenIdx = -1
        var fromStep = -1
        var toStep = -1
        for (si in 0 until minOf(prev.seats.size, state.seats.size)) {
            val ps = prev.seats[si]; val ns = state.seats[si]
            for (ti in 0 until 4) {
                if (ns.tokens[ti] > ps.tokens[ti]) {
                    movedSeatIdx = si; movedTokenIdx = ti
                    fromStep = ps.tokens[ti]; toStep = ns.tokens[ti]
                    break
                }
            }
            if (movedSeatIdx >= 0) break
        }
        if (movedSeatIdx >= 0) {
            val col = state.seats[movedSeatIdx].color
            activeHop = TokenHopAnim(col, movedTokenIdx, fromStep, toStep)
            scope.launch {
                hopProgress.snapTo(0f)
                hopProgress.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
                activeHop = null
            }
        }

        val capNow = state.seats.sumOf { it.captures }
        val capPrev = prev.seats.sumOf { it.captures }
        val finNow = state.seats.sumOf { it.finishedCount }
        val finPrev = prev.seats.sumOf { it.finishedCount }

        if (state.matchOver && !prev.matchOver) {
            audio.playSoundEffect("ludo_win")
        } else if (capNow > capPrev) {
            audio.playSoundEffect("ludo_capture")
            if (movedSeatIdx >= 0) {
                val (br, bc) = LudoBoardGeometry.tokenGridCoord(state.seats[movedSeatIdx].color, movedTokenIdx, toStep)
                burstEffect = BurstEffect(br.toFloat(), bc.toFloat(), Color(state.seats[movedSeatIdx].color.colorHex))
                scope.launch {
                    burstProgress.snapTo(0f)
                    burstProgress.animateTo(1f, tween(durationMillis = 460))
                    burstEffect = null
                }
            }
        } else if (finNow > finPrev) {
            audio.playSoundEffect("ludo_home")
            burstEffect = BurstEffect(7f, 7f, Color(0xFFFFD700))
            scope.launch {
                burstProgress.snapTo(0f)
                burstProgress.animateTo(1f, tween(durationMillis = 520))
                burstEffect = null
            }
        } else if (state.currentTurnSeat != prev.currentTurnSeat && !state.matchOver) {
            audio.playSoundEffect("ludo_turn")
        }
    }

    LaunchedEffect(mode) {
        if (mode == LudoMode.HOTSPOT_LAN) {
            lan.hostActionValidator = { _, seat, action ->
                val cur = lan.roomState?.gamePayload?.let { LudoState.decode(it) }
                if (cur == null) null else {
                    if (action == "RESTART") {
                        val connected = lan.roomState?.players?.map { it.seat }?.toSet() ?: setOf(0)
                        val names = (0..3).map { s -> lan.roomState?.players?.firstOrNull { it.seat == s }?.name ?: "AI ${LudoColor.entries[s].label}" }
                        val fresh = LudoState.createGame(4, fillWithAi = false, names).let { st0 ->
                            st0.copy(seats = st0.seats.mapIndexed { idx, ls -> ls.copy(isActive = true, isAi = idx !in connected) })
                        }
                        fresh.encode() to ""
                    } else if (cur.currentTurnSeat != seat || cur.currentSeat.isAi) {
                        null
                    } else {
                        val next = when {
                            action == "ROLL" -> cur.rollDice()
                            action.startsWith("MOVE:") -> action.removePrefix("MOVE:").toIntOrNull()?.let { cur.moveToken(it) }
                            else -> null
                        }
                        if (next == null || next == cur) null else {
                            val winLbl = if (next.matchOver) (next.finishers.firstOrNull()?.label ?: "DONE") + " WINS!" else ""
                            next.encode() to winLbl
                        }
                    }
                }
            }
            lan.onStateUpdated = { rs ->
                if (rs.matchStarted && rs.gamePayload.isNotEmpty()) {
                    LudoState.decode(rs.gamePayload)?.let {
                        state = it
                        lanPlaying = true
                    }
                }
            }
        }
    }

    LaunchedEffect(state.matchOver, mode) {
        if (state.matchOver && !recordedResult && mode != null) {
            recordedResult = true
            val winnerColor = state.finishers.firstOrNull()
            val mySeat = if (mode == LudoMode.HOTSPOT_LAN) lan.localSeat.coerceIn(0, 3) else 0
            val won = state.seats.getOrNull(mySeat)?.color == winnerColor
            store.recordLudoResult(won, state.seats.getOrNull(mySeat)?.captures ?: 0)
        }
    }

    LaunchedEffect(state, mode, lanPlaying) {
        val activeGame = mode != null && (mode != LudoMode.HOTSPOT_LAN || (lanPlaying && lan.isHost))
        if (activeGame && !state.matchOver && state.currentSeat.isActive && state.currentSeat.isAi && !isRollingDice) {
            delay(440L)
            val next = if (!state.awaitingMove) {
                isRollingDice = true
                diceSpinToggle = !diceSpinToggle
                audio.playSoundEffect("ludo_dice_roll")
                repeat(4) { i ->
                    previewDiceFace = ((previewDiceFace + i + 1) % 6) + 1
                    delay(75L)
                }
                val rolled = state.rollDice()
                isRollingDice = false
                audio.playSoundEffect("ludo_dice_land")
                rolled
            } else {
                val chosen = state.chooseAiMove()
                if (chosen != null) {
                    audio.playSoundEffect("ludo_step")
                    state.moveToken(chosen)
                } else state
            }
            if (mode == LudoMode.HOTSPOT_LAN && lan.isHost) {
                val winLbl = if (next.matchOver) (next.finishers.firstOrNull()?.label ?: "") + " WINS!" else ""
                lan.hostPushState(next.encode(), winLbl)
            } else {
                state = next
            }
        }
    }

    val isMyTurn = if (mode == LudoMode.HOTSPOT_LAN) {
        state.currentTurnSeat == lan.localSeat && !state.currentSeat.isAi
    } else {
        !state.currentSeat.isAi
    }

    fun startLocal(m: LudoMode) {
        recordedResult = false
        isRollingDice = false
        activeHop = null
        burstEffect = null
        state = when (m) {
            LudoMode.LOCAL_1P_AI -> LudoState.createGame(1, fillWithAi = true, listOf(localName))
            LudoMode.LOCAL_2P -> LudoState.createGame(2, fillWithAi = fillAi, listOf(localName, "Friend 2", "Friend 3", "Friend 4"))
            LudoMode.LOCAL_3P -> LudoState.createGame(3, fillWithAi = fillAi, listOf(localName, "Friend 2", "Friend 3", "Friend 4"))
            LudoMode.LOCAL_4P -> LudoState.createGame(4, fillWithAi = false, listOf(localName, "Friend 2", "Friend 3", "Friend 4"))
            LudoMode.HOTSPOT_LAN -> LudoState.createGame(4, fillWithAi = true)
        }
        mode = m
    }

    fun onRollPressed() {
        if (!isMyTurn || state.awaitingMove || state.matchOver || isRollingDice) return
        scope.launch {
            isRollingDice = true
            diceSpinToggle = !diceSpinToggle
            audio.playSoundEffect("ludo_dice_roll")
            repeat(5) { i ->
                previewDiceFace = ((previewDiceFace + i + 2) % 6) + 1
                delay(70L)
            }
            if (mode == LudoMode.HOTSPOT_LAN) {
                lan.submitLocalAction("ROLL")
            } else {
                state = state.rollDice()
            }
            audio.playSoundEffect("ludo_dice_land")
            isRollingDice = false
        }
    }

    fun onTokenTapped(tokenIdx: Int) {
        if (!isMyTurn || !state.awaitingMove || state.matchOver || isRollingDice) return
        if (tokenIdx !in state.legalTokensForCurrentDice()) return
        audio.playSoundEffect("ludo_select")
        val steps = state.diceValue.coerceIn(1, 6)
        scope.launch {
            repeat(steps.coerceAtMost(3)) {
                delay(58L)
                audio.playSoundEffect("ludo_step")
            }
        }
        if (mode == LudoMode.HOTSPOT_LAN) {
            lan.submitLocalAction("MOVE:$tokenIdx")
        } else {
            state = state.moveToken(tokenIdx)
        }
    }

    // === SUNLIT COURTYARD GARDEN & WARM WOODEN TABLETOP ENVIRONMENT ===
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1E3F2E), // sunlit courtyard canopy green
                        Color(0xFF2D5339),
                        Color(0xFF5D3A24), // warm teak table horizon
                        Color(0xFF3A2316)  // deep walnut edge
                    )
                )
            )
    ) {
        // Subtle ambient dappled sunlight bokeh & courtyard terrace floor
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // Warm sunlit glow top-right
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x44FFE082), Color(0x00FFE082)),
                    center = Offset(w * (0.78f + sunDrift * 0.08f), h * 0.14f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * (0.78f + sunDrift * 0.08f), h * 0.14f)
            )
            // Soft bokeh garden lights
            val bokeh = listOf(
                Triple(0.14f, 0.12f, 44f), Triple(0.88f, 0.28f, 52f),
                Triple(0.08f, 0.72f, 64f), Triple(0.92f, 0.80f, 48f)
            )
            bokeh.forEachIndexed { idx, (fx, fy, r) ->
                drawCircle(
                    color = (if (idx % 2 == 0) Color(0x22FFD54F) else Color(0x22A5D6A7)),
                    radius = r,
                    center = Offset(w * fx, h * (fy + sin(sunDrift * PI.toFloat() + idx) * 0.015f))
                )
            }
            // Subtle wood plank seams across the lower tabletop
            val plankStep = h * 0.10f
            for (pi in 4..10) {
                val py = pi * plankStep
                drawLine(Color.Black.copy(alpha = 0.18f), Offset(0f, py), Offset(w, py), strokeWidth = 2.5f)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (mode != null) {
                            if (mode == LudoMode.HOTSPOT_LAN) lan.leaveRoom()
                            mode = null; lanPlaying = false
                        } else onBack()
                    },
                    modifier = Modifier.size(38.dp).background(Color(0xCC2D2016), CircleShape)
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color(0xFFFFD700)) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ROYAL LUDO • লুডু", fontSize = 18.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                    Text("Played: ${store.getLudoMatchesPlayed()}  •  Wins: ${store.getLudoWins()}  •  Captures: ${store.getLudoCaptures()}", fontSize = 9.5.sp, color = Color(0xFFE8F5E9), fontWeight = FontWeight.Bold)
                }
                if (mode != null && (mode != LudoMode.HOTSPOT_LAN || lanPlaying)) {
                    IconButton(
                        onClick = {
                            if (mode == LudoMode.HOTSPOT_LAN) lan.submitLocalAction("RESTART")
                            else mode?.let { startLocal(it) }
                        },
                        modifier = Modifier.size(38.dp).background(Color(0xCC2E7D32), CircleShape)
                    ) { Icon(Icons.Rounded.Refresh, contentDescription = "Restart", tint = Color.White) }
                } else Spacer(Modifier.size(38.dp))
            }

            if (mode == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fill empty seats with AI?", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = fillAi, onCheckedChange = { fillAi = it })
                }
                LudoModeCard("1 Player vs 3 AI", "Red (You) vs smart Green, Yellow & Blue AI", Icons.Rounded.SmartToy, Color(0xFFC62828)) { startLocal(LudoMode.LOCAL_1P_AI) }
                LudoModeCard("2 Players (Pass & Play)", "Balanced opposite-corner duel", Icons.Rounded.People, Color(0xFF2E7D32)) { startLocal(LudoMode.LOCAL_2P) }
                LudoModeCard("3 Players (Pass & Play)", "Red, Green & Yellow", Icons.Rounded.Groups, Color(0xFFF57F17)) { startLocal(LudoMode.LOCAL_3P) }
                LudoModeCard("4 Players (Pass & Play)", "Classic 4-color family courtyard table", Icons.Rounded.Casino, Color(0xFF1565C0)) { startLocal(LudoMode.LOCAL_4P) }
                LudoModeCard("Hotspot / Wi-Fi LAN", "1–4 Android devices, host-authoritative sync", Icons.Rounded.WifiTethering, Color(0xFF00695C)) {
                    mode = LudoMode.HOTSPOT_LAN; lanPlaying = false; lan.startDiscovery()
                }
            } else if (mode == LudoMode.HOTSPOT_LAN && !lanPlaying) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD1F1914), border = BorderStroke(1.5.dp, Color(0xFFFFD700)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LUDO HOTSPOT / LAN LOBBY", color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                        Text(lan.statusMessage.ifEmpty { "Same Hotspot or Wi-Fi • No internet required" }, color = Color(0xFF80D8FF), fontSize = 11.sp)
                        if (!lan.isHost && lan.connectionStatus != ConnectionStatus.CONNECTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { lan.hostRoom(localName, ExtraGameKind.LUDO, LudoState.createGame(1, true, listOf(localName)).encode()) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                    modifier = Modifier.weight(1f)
                                ) { Text("CREATE ROOM", fontSize = 11.sp, fontWeight = FontWeight.Black) }
                                Button(
                                    onClick = { lan.startDiscovery() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                    modifier = Modifier.weight(1f)
                                ) { Text("SCAN", fontSize = 11.sp, fontWeight = FontWeight.Black) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = joinInput, onValueChange = { joinInput = it }, placeholder = { Text("IP or BG-XXXX", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                Button(onClick = { lan.connectToHost(joinInput, localName) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8F00))) { Text("JOIN", color = Color.Black, fontWeight = FontWeight.Black) }
                            }
                            lan.discoveredRooms.filter { it.kind == ExtraGameKind.LUDO }.forEach { r ->
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF2E241C), border = BorderStroke(1.dp, Color(0xFF69F0AE)), modifier = Modifier.fillMaxWidth().clickable { lan.connectToHost(r.hostIp, localName, r.port) }) {
                                    Text("${r.roomCode} • ${r.hostName} (${r.playerCount}/4) — Join", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                                }
                            }
                        } else {
                            Text("Room Code: ${lan.roomCode} • IP: ${lan.localHostIp.ifEmpty { "connected" }}", color = Color(0xFF69F0AE), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            lan.roomState?.players?.forEach { p ->
                                Text("${LudoColor.entries.getOrNull(p.seat)?.label ?: "P"}: ${p.name} ${if (p.isReady) "✓" else ""} ${if (!p.isConnected) "(OFFLINE)" else ""}", color = Color.White, fontSize = 11.sp)
                            }
                            if (lan.isHost) {
                                Button(
                                    onClick = {
                                        val connectedSeats = lan.roomState?.players?.map { it.seat }?.toSet() ?: setOf(0)
                                        val names = (0..3).map { s -> lan.roomState?.players?.firstOrNull { it.seat == s }?.name ?: "AI ${LudoColor.entries[s].label}" }
                                        val initial = LudoState.createGame(4, fillWithAi = false, names).let { st0 ->
                                            st0.copy(seats = st0.seats.mapIndexed { idx, ls -> ls.copy(isActive = true, isAi = idx !in connectedSeats) })
                                        }
                                        lan.startHostMatch(initial.encode())
                                        lanPlaying = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("START LUDO (AI fills empty seats)", color = Color.Black, fontWeight = FontWeight.Black) }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { lan.setLocalReady(true) }, modifier = Modifier.weight(1f)) { Text("READY") }
                                    if (lan.connectionStatus == ConnectionStatus.DISCONNECTED || lan.connectionStatus == ConnectionStatus.ERROR) {
                                        Button(onClick = { lan.triggerManualReconnect() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8F00))) { Text("RECONNECT") }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Turn & Event Banner
                val curColor = Color(state.currentSeat.color.colorHex)
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xDD241B14), border = BorderStroke(2.dp, curColor), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${state.currentSeat.name} (${state.currentSeat.color.label})", color = curColor, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                            Text(state.lastEventText, color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                        if (mode == LudoMode.HOTSPOT_LAN && !lan.isHost && lan.connectionStatus != ConnectionStatus.CONNECTED) {
                            TextButton(onClick = { lan.triggerManualReconnect() }) { Text("RECONNECT", color = Color(0xFFFFD700), fontSize = 10.sp) }
                        }
                    }
                }

                // === CARVED WALNUT & BRASS-RIVETED MODERN COURTYARD LUDO BOARD ===
                val legalTokens = if (isMyTurn && state.awaitingMove && !isRollingDice) state.legalTokensForCurrentDice().toSet() else emptySet()
                val shownDie = if (isRollingDice) previewDiceFace else state.diceValue.coerceIn(1, 6)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF7B4F2C), Color(0xFF4E301B), Color(0xFF2D1B10))))
                        .border(3.5.dp, Color(0xFFD4AF37), RoundedCornerShape(18.dp))
                        .padding(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAF6EC))
                            .pointerInput(state, isMyTurn, isRollingDice) {
                                detectTapGestures { offset ->
                                    if (!isMyTurn || !state.awaitingMove || isRollingDice) return@detectTapGestures
                                    val cell = size.width / 15f
                                    val cur = state.currentSeat
                                    val hit = legalTokens.minByOrNull { tIdx ->
                                        val (r, c) = LudoBoardGeometry.tokenGridCoord(cur.color, tIdx, cur.tokens[tIdx])
                                        hypot(offset.x - (c + 0.5f) * cell, offset.y - (r + 0.5f) * cell)
                                    }
                                    if (hit != null) {
                                        val (r, c) = LudoBoardGeometry.tokenGridCoord(cur.color, hit, cur.tokens[hit])
                                        val dist = hypot(offset.x - (c + 0.5f) * cell, offset.y - (r + 0.5f) * cell)
                                        if (dist <= cell * 1.48f) onTokenTapped(hit)
                                    }
                                }
                            }
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val cell = size.width / 15f
                            // Four rich glossy enameled corner yards + embossed inner tray & circular pads
                            val yardDefs = listOf(
                                Triple(0f, 0f, Color(0xFFD32F2F)),
                                Triple(0f, 9f, Color(0xFF2E7D32)),
                                Triple(9f, 9f, Color(0xFFF9A825)),
                                Triple(9f, 0f, Color(0xFF1565C0))
                            )
                            yardDefs.forEachIndexed { idx, (r, c, col) ->
                                drawRect(
                                    Brush.linearGradient(listOf(col.copy(alpha = 0.92f), col, Color.Black.copy(alpha = 0.16f)), Offset(c * cell, r * cell), Offset((c + 6) * cell, (r + 6) * cell)),
                                    Offset(c * cell, r * cell),
                                    Size(6 * cell, 6 * cell)
                                )
                                if (idx == state.currentTurnSeat && !state.matchOver) {
                                    drawRect(Color(0xFFFFF59D).copy(alpha = 0.25f * glowPulse), Offset(c * cell, r * cell), Size(6 * cell, 6 * cell))
                                    drawRect(Color(0xFFFFD700).copy(alpha = 0.90f * glowPulse), Offset(c * cell + 3f, r * cell + 3f), Size(6 * cell - 6f, 6 * cell - 6f), style = Stroke(width = 6f))
                                }
                                drawRoundRect(Color(0xFFFFFDF7), Offset((c + 0.65f) * cell, (r + 0.65f) * cell), Size(4.7f * cell, 4.7f * cell), CornerRadius(cell * 0.55f))
                                drawRoundRect(col.copy(alpha = 0.35f), Offset((c + 0.65f) * cell, (r + 0.65f) * cell), Size(4.7f * cell, 4.7f * cell), CornerRadius(cell * 0.55f), style = Stroke(3.5f))
                                // 4 sculpted circular home rings matching classic tabletop look
                                val padOffsets = listOf(1.8f to 1.8f, 1.8f to 4.2f, 4.2f to 1.8f, 4.2f to 4.2f)
                                padOffsets.forEach { (pr, pc) ->
                                    drawCircle(col.copy(alpha = 0.14f), radius = cell * 0.68f, center = Offset((c + pc) * cell, (r + pr) * cell))
                                    drawCircle(col, radius = cell * 0.68f, center = Offset((c + pc) * cell, (r + pr) * cell), style = Stroke(width = 4f))
                                }
                            }
                            // Outer 52 ceramic tiles + star safe markers
                            LudoBoardGeometry.OUTER_RING.forEachIndexed { idx, (r, c) ->
                                val tileColor = when (idx) {
                                    0 -> Color(0xFFEF9A9A)
                                    13 -> Color(0xFFA5D6A7)
                                    26 -> Color(0xFFFFF59D)
                                    39 -> Color(0xFF90CAF9)
                                    in LudoBoardGeometry.SAFE_RING_INDICES -> Color(0xFFEBE4D4)
                                    else -> Color(0xFFFFFDF7)
                                }
                                drawRect(tileColor, Offset(c * cell, r * cell), Size(cell, cell))
                                drawRect(Color(0xFFB0A38D), Offset(c * cell, r * cell), Size(cell, cell), style = Stroke(1.3f))
                                if (idx in LudoBoardGeometry.SAFE_RING_INDICES) {
                                    val sc = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                                    val star = Path().apply {
                                        for (si in 0..9) {
                                            val ang = si * PI / 5.0 - PI / 2.0
                                            val rad = if (si % 2 == 0) cell * 0.30f else cell * 0.13f
                                            val px = sc.x + (cos(ang) * rad).toFloat()
                                            val py = sc.y + (sin(ang) * rad).toFloat()
                                            if (si == 0) moveTo(px, py) else lineTo(px, py)
                                        }
                                        close()
                                    }
                                    drawPath(star, Color(0xFFD4AF37))
                                    drawPath(star, Color(0xFF8C6D1F), style = Stroke(1.2f))
                                }
                            }
                            // Home columns
                            LudoColor.entries.forEach { lc ->
                                for (i in 0..4) {
                                    val (r, c) = LudoBoardGeometry.homeColumnCoord(lc, i)
                                    drawRect(Color(lc.colorHex), Offset(c * cell, r * cell), Size(cell, cell))
                                    drawRect(Color(0xFFFFFFFF).copy(alpha = 0.28f), Offset(c * cell, r * cell), Size(cell, cell), style = Stroke(1.6f))
                                }
                            }
                            // Center diamond courtyard medallion
                            val cx = 7.5f * cell; val cy = 7.5f * cell
                            val x0 = 6f * cell; val x1 = 9f * cell; val y0 = 6f * cell; val y1 = 9f * cell
                            drawPath(Path().apply { moveTo(x0, y0); lineTo(cx, cy); lineTo(x0, y1); close() }, Color(0xFFD32F2F))
                            drawPath(Path().apply { moveTo(x0, y0); lineTo(cx, cy); lineTo(x1, y0); close() }, Color(0xFF2E7D32))
                            drawPath(Path().apply { moveTo(x1, y0); lineTo(cx, cy); lineTo(x1, y1); close() }, Color(0xFFF9A825))
                            drawPath(Path().apply { moveTo(x0, y1); lineTo(cx, cy); lineTo(x1, y1); close() }, Color(0xFF1565C0))
                            drawCircle(Color(0xFFFFD700), radius = cell * 0.42f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFFFF8E1), radius = cell * 0.22f, center = Offset(cx, cy))

                            // All active 3D pawn tokens + smooth hop-arc animation!
                            val hop = activeHop
                            state.seats.forEachIndexed { sIdx, seat ->
                                if (!seat.isActive) return@forEachIndexed
                                val isActiveSeat = sIdx == state.currentTurnSeat && !state.matchOver
                                val tokenCol = Color(seat.color.colorHex)
                                seat.tokens.forEachIndexed { tIdx, step ->
                                    val isHopping = hop != null && hop.color == seat.color && hop.tokenIdx == tIdx && hopProgress.value < 0.99f
                                    val (endR, endC) = LudoBoardGeometry.tokenGridCoord(seat.color, tIdx, step)
                                    val jitterX = ((tIdx % 2) - 0.5f) * cell * (if (step in 0..55) 0.14f else 0f)
                                    var cxTok = (endC + 0.5f) * cell + jitterX
                                    var cyTok = (endR + 0.5f) * cell
                                    var hopLift = 0f
                                    if (isHopping) {
                                        val (stR, stC) = LudoBoardGeometry.tokenGridCoord(hop.color, hop.tokenIdx, hop.fromStep)
                                        val t = hopProgress.value
                                        cxTok = ((stC + (endC - stC) * t) + 0.5f) * cell + jitterX
                                        cyTok = ((stR + (endR - stR) * t) + 0.5f) * cell
                                        hopLift = sin(t * PI.toFloat()) * cell * 0.65f
                                    }
                                    val center = Offset(cxTok, cyTok - hopLift)
                                    val isLegal = isActiveSeat && tIdx in legalTokens

                                    if (isLegal) {
                                        drawCircle(Color(0xFFFFD700).copy(alpha = 0.45f * glowPulse), radius = cell * (0.50f + 0.12f * glowPulse), center = Offset(cxTok, cyTok))
                                        drawCircle(Color(0xFFFFD700), radius = cell * 0.46f, center = Offset(cxTok, cyTok), style = Stroke(width = 4.2f))
                                    } else if (isActiveSeat && step < 56) {
                                        drawCircle(tokenCol.copy(alpha = 0.30f * glowPulse), radius = cell * (0.43f + 0.06f * glowPulse), center = Offset(cxTok, cyTok))
                                    }

                                    // Contact drop shadow stays on board while pawn arcs overhead!
                                    val rScale = if (isLegal || isHopping) 1.12f else 1.0f
                                    val shAlpha = if (isHopping) 0.18f else 0.34f
                                    drawOval(Color.Black.copy(alpha = shAlpha), Offset(cxTok - cell * 0.32f * rScale, cyTok + cell * 0.14f), Size(cell * 0.64f * rScale, cell * 0.28f))
                                    // Glossy carved 3D pawn pedestal + sphere finial
                                    drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFD6CEC0)), center - Offset(cell * 0.08f, cell * 0.08f), cell * 0.36f * rScale), cell * 0.35f * rScale, center)
                                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), tokenCol, Color.Black.copy(alpha = 0.22f)), center - Offset(cell * 0.10f, cell * 0.12f), cell * 0.30f * rScale), cell * 0.28f * rScale, center)
                                    drawCircle(Color.White.copy(alpha = 0.72f), radius = cell * 0.085f, center = center - Offset(cell * 0.09f, cell * 0.10f))
                                }
                            }

                            // Capture / Home spark burst particle ring!
                            burstEffect?.let { b ->
                                val t = burstProgress.value
                                val bcx = (b.gridC + 0.5f) * cell
                                val bcy = (b.gridR + 0.5f) * cell
                                for (k in 0..11) {
                                    val a = (k * 30.0 * PI / 180.0)
                                    val dist = t * cell * 1.45f
                                    drawCircle(
                                        color = b.color.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                                        radius = cell * (0.14f * (1f - t * 0.5f)),
                                        center = Offset(bcx + (cos(a) * dist).toFloat(), bcy + (sin(a) * dist).toFloat())
                                    )
                                }
                            }

                            // Victory Confetti Shower!
                            if (state.matchOver) {
                                val confColors = listOf(Color(0xFFFFD700), Color(0xFFFF5252), Color(0xFF69F0AE), Color(0xFF40C4FF), Color(0xFFE040FB))
                                for (i in 0..24) {
                                    val cxConf = ((i * 61.3f) % size.width)
                                    val cyConf = (((confettiPhase + i * 0.17f) % 1f) * size.height)
                                    drawRect(confColors[i % confColors.size], Offset(cxConf, cyConf), Size(10f, 16f))
                                }
                            }
                        }

                        // Floating Glowing 3D Ivory Die gliding to active player's quadrant!
                        if (!state.matchOver) {
                            Box(
                                modifier = Modifier
                                    .align(BiasAlignment(animatedBiasX, animatedBiasY))
                                    .size(52.dp)
                                    .scale(if (isRollingDice) 1.24f else if (isMyTurn && !state.awaitingMove) 1.0f + 0.10f * glowPulse else 0.94f)
                                    .rotate(diceAngle)
                                    .clickable(enabled = isMyTurn && !state.awaitingMove && !isRollingDice) { onRollPressed() }
                            ) {
                                LudoDice3D(
                                    face = shownDie,
                                    highlightColor = if (isRollingDice) Color(0xFFFFEB3B) else curColor,
                                    isReadyGlow = isMyTurn && !state.awaitingMove && !isRollingDice || isRollingDice
                                )
                            }
                        }
                    }
                }

                // Bottom Dice + Quick Legal Token Buttons
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .rotate(diceAngle)
                            .clickable(enabled = isMyTurn && !state.awaitingMove && !state.matchOver && !isRollingDice) { onRollPressed() }
                    ) {
                        LudoDice3D(
                            face = shownDie,
                            highlightColor = if (isMyTurn && !state.awaitingMove && !state.matchOver) Color(0xFFFFD700) else Color(0xFF607D8B),
                            isReadyGlow = isMyTurn && !state.awaitingMove && !state.matchOver && !isRollingDice
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            onClick = { onRollPressed() },
                            enabled = isMyTurn && !state.awaitingMove && !state.matchOver && !isRollingDice,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isRollingDice) "ROLLING..." else if (!isMyTurn) "WAITING..." else if (state.awaitingMove) "TAP GLOWING TOKEN" else "ROLL DICE", fontWeight = FontWeight.Black) }
                        if (legalTokens.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                legalTokens.sorted().forEach { idx ->
                                    Button(
                                        onClick = { onTokenTapped(idx) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(state.currentSeat.color.colorHex)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("#${idx + 1}", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Black) }
                                }
                            }
                        }
                    }
                }

                // Compact scoreboard
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xCC241B14), border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.55f)), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        state.seats.filter { it.isActive }.forEach { s ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.color.label, color = Color(s.color.colorHex), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Text("${s.finishedCount}/4 • ⚔${s.captures}", color = Color.White, fontSize = 10.sp)
                            }
                        }
                    }
                }
                if (state.matchOver) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xEE1B5E20), border = BorderStroke(2.dp, Color(0xFFFFD700)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🏆 MATCH COMPLETE!", color = Color(0xFFFFD700), fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text(state.finishers.mapIndexed { i, c -> "${i + 1}. ${c.label}" }.joinToString("  •  "), color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Button(
                                onClick = { if (mode == LudoMode.HOTSPOT_LAN) lan.submitLocalAction("RESTART") else mode?.let { startLocal(it) } },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300))
                            ) { Text("PLAY AGAIN", color = Color.Black, fontWeight = FontWeight.Black) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LudoDice3D(face: Int, highlightColor: Color, isReadyGlow: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = w * 0.08f
        if (isReadyGlow) {
            // Golden energy aura burst behind die (matching courtyard reference style!)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x88FFD54F), Color(0x00FFD54F)),
                    Offset(w * 0.5f, h * 0.5f),
                    w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.42f),
            topLeft = Offset(pad + 2f, pad + 5f),
            size = Size(w - pad * 2f, h - pad * 2f),
            cornerRadius = CornerRadius(w * 0.22f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFFFFF), Color(0xFFF3ECE0), Color(0xFFD6C7AE)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            cornerRadius = CornerRadius(w * 0.20f)
        )
        drawRoundRect(
            color = highlightColor,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            cornerRadius = CornerRadius(w * 0.20f),
            style = Stroke(width = 2.8f)
        )
        val pipColor = if (face == 1) Color(0xFFD32F2F) else Color(0xFF1A1D24)
        val pipR = w * 0.085f
        val lo = w * 0.30f; val mid = w * 0.50f; val hi = w * 0.70f
        val coords = when (face.coerceIn(1, 6)) {
            1 -> listOf(Offset(mid, mid))
            2 -> listOf(Offset(lo, lo), Offset(hi, hi))
            3 -> listOf(Offset(lo, lo), Offset(mid, mid), Offset(hi, hi))
            4 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(lo, hi), Offset(hi, hi))
            5 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(mid, mid), Offset(lo, hi), Offset(hi, hi))
            else -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(lo, mid), Offset(hi, mid), Offset(lo, hi), Offset(hi, hi))
        }
        coords.forEach { pt ->
            drawCircle(pipColor, radius = pipR, center = pt)
            drawCircle(Color.White.copy(alpha = 0.28f), radius = pipR * 0.35f, center = pt - Offset(pipR * 0.22f, pipR * 0.22f))
        }
    }
}

@Composable
private fun LudoModeCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.88f),
        border = BorderStroke(1.6.dp, Color(0xFFFFD700).copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(subtitle, color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp)
            }
        }
    }
}
