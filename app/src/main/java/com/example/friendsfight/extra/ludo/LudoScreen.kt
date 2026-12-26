package com.example.friendsfight.extra.ludo

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.multiplayer.ConnectionStatus
import kotlinx.coroutines.delay
import kotlin.math.hypot

enum class LudoMode(val label: String) {
    LOCAL_1P_AI("1P vs 3 AI"),
    LOCAL_2P("2 Players"),
    LOCAL_3P("3 Players"),
    LOCAL_4P("4 Players"),
    HOTSPOT_LAN("Hotspot LAN")
}

@Composable
fun LudoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ExtraGameStore(context) }
    val playerRepo = remember { PlayerStatsRepository(context) }
    val localName = remember { playerRepo.getPlayerName() ?: "Player" }
    val lan = remember { ExtraGameLanManager() }

    DisposableEffect(Unit) { onDispose { lan.release() } }

    var mode by remember { mutableStateOf<LudoMode?>(null) }
    var state by remember { mutableStateOf(LudoState.createGame(1, fillWithAi = true, listOf(localName))) }
    var fillAi by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var lanPlaying by remember { mutableStateOf(false) }
    var recordedResult by remember { mutableStateOf(false) }
    var diceSpinToggle by remember { mutableStateOf(false) }
    val diceAngle by animateFloatAsState(if (diceSpinToggle) 360f else 0f, label = "diceSpin")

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

    // Record Ludo stats once per match finish
    LaunchedEffect(state.matchOver, mode) {
        if (state.matchOver && !recordedResult && mode != null) {
            recordedResult = true
            val winnerColor = state.finishers.firstOrNull()
            val mySeat = if (mode == LudoMode.HOTSPOT_LAN) lan.localSeat.coerceIn(0, 3) else 0
            val won = state.seats.getOrNull(mySeat)?.color == winnerColor
            store.recordLudoResult(won, state.seats.getOrNull(mySeat)?.captures ?: 0)
        }
    }

    // Host runs AI seats automatically in both local & Hotspot LAN games!
    LaunchedEffect(state, mode, lanPlaying) {
        val activeGame = mode != null && (mode != LudoMode.HOTSPOT_LAN || (lanPlaying && lan.isHost))
        if (activeGame && !state.matchOver && state.currentSeat.isActive && state.currentSeat.isAi) {
            delay(520L)
            val next = if (!state.awaitingMove) {
                diceSpinToggle = !diceSpinToggle
                state.rollDice()
            } else {
                val chosen = state.chooseAiMove()
                if (chosen != null) state.moveToken(chosen) else state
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
        if (!isMyTurn || state.awaitingMove || state.matchOver) return
        diceSpinToggle = !diceSpinToggle
        if (mode == LudoMode.HOTSPOT_LAN) {
            lan.submitLocalAction("ROLL")
        } else {
            state = state.rollDice()
        }
    }

    fun onTokenTapped(tokenIdx: Int) {
        if (!isMyTurn || !state.awaitingMove || state.matchOver) return
        if (tokenIdx !in state.legalTokensForCurrentDice()) return
        if (mode == LudoMode.HOTSPOT_LAN) {
            lan.submitLocalAction("MOVE:$tokenIdx")
        } else {
            state = state.moveToken(tokenIdx)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF102033), Color(0xFF1D3557), Color(0xFF0E1826))))
    ) {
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
                    modifier = Modifier.size(38.dp).background(Color(0xFF213C5E), CircleShape)
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("LUDO • লুডু", fontSize = 18.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                    Text("Played: ${store.getLudoMatchesPlayed()}  •  Wins: ${store.getLudoWins()}  •  Captures: ${store.getLudoCaptures()}", fontSize = 9.5.sp, color = Color(0xFF80D8FF), fontWeight = FontWeight.Bold)
                }
                if (mode != null && (mode != LudoMode.HOTSPOT_LAN || lanPlaying)) {
                    IconButton(
                        onClick = {
                            if (mode == LudoMode.HOTSPOT_LAN) lan.submitLocalAction("RESTART")
                            else startLocal(mode!!)
                        },
                        modifier = Modifier.size(38.dp).background(Color(0xFF2E7D32), CircleShape)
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
                LudoModeCard("1 Player vs 3 AI", "Red (You) vs smart Green, Yellow & Blue AI", Icons.Rounded.SmartToy, Color(0xFFE53935)) { startLocal(LudoMode.LOCAL_1P_AI) }
                LudoModeCard("2 Players (Pass & Play)", "Balanced opposite-corner duel", Icons.Rounded.People, Color(0xFF43A047)) { startLocal(LudoMode.LOCAL_2P) }
                LudoModeCard("3 Players (Pass & Play)", "Red, Green & Yellow", Icons.Rounded.Groups, Color(0xFFF9A825)) { startLocal(LudoMode.LOCAL_3P) }
                LudoModeCard("4 Players (Pass & Play)", "Classic 4-color family table", Icons.Rounded.Casino, Color(0xFF1E88E5)) { startLocal(LudoMode.LOCAL_4P) }
                LudoModeCard("Hotspot / Wi-Fi LAN", "1–4 Android devices, host-authoritative sync", Icons.Rounded.WifiTethering, Color(0xFF00897B)) {
                    mode = LudoMode.HOTSPOT_LAN; lanPlaying = false; lan.startDiscovery()
                }
            } else if (mode == LudoMode.HOTSPOT_LAN && !lanPlaying) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD132238), border = BorderStroke(1.5.dp, Color(0xFF80D8FF)), modifier = Modifier.fillMaxWidth()) {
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
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E324D), border = BorderStroke(1.dp, Color(0xFF69F0AE)), modifier = Modifier.fillMaxWidth().clickable { lan.connectToHost(r.hostIp, localName, r.port) }) {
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
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xDD0D1B2A), border = BorderStroke(2.dp, curColor), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${state.currentSeat.name} (${state.currentSeat.color.label})", color = curColor, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text(state.lastEventText, color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                        if (mode == LudoMode.HOTSPOT_LAN && !lan.isHost && lan.connectionStatus != ConnectionStatus.CONNECTED) {
                            TextButton(onClick = { lan.triggerManualReconnect() }) { Text("RECONNECT", color = Color(0xFFFFD700), fontSize = 10.sp) }
                        }
                    }
                }

                // 15x15 Interactive Classic Ludo Board
                val legalTokens = if (isMyTurn && state.awaitingMove) state.legalTokensForCurrentDice().toSet() else emptySet()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(3.dp, Color(0xFFFFD700), RoundedCornerShape(10.dp))
                        .background(Color(0xFFFAFAFA))
                        .pointerInput(state, isMyTurn) {
                            detectTapGestures { offset ->
                                if (!isMyTurn || !state.awaitingMove) return@detectTapGestures
                                val cell = size.width / 15f
                                val cur = state.currentSeat
                                val hit = legalTokens.minByOrNull { tIdx ->
                                    val (r, c) = LudoBoardGeometry.tokenGridCoord(cur.color, tIdx, cur.tokens[tIdx])
                                    hypot(offset.x - (c + 0.5f) * cell, offset.y - (r + 0.5f) * cell)
                                }
                                if (hit != null) {
                                    val (r, c) = LudoBoardGeometry.tokenGridCoord(cur.color, hit, cur.tokens[hit])
                                    val dist = hypot(offset.x - (c + 0.5f) * cell, offset.y - (r + 0.5f) * cell)
                                    if (dist <= cell * 1.4f) onTokenTapped(hit)
                                }
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cell = size.width / 15f
                        // Four corner yards
                        val yardDefs = listOf(
                            Triple(0f, 0f, Color(0xFFE53935)),
                            Triple(0f, 9f, Color(0xFF43A047)),
                            Triple(9f, 9f, Color(0xFFFDD835)),
                            Triple(9f, 0f, Color(0xFF1E88E5))
                        )
                        yardDefs.forEach { (r, c, col) ->
                            drawRect(col, Offset(c * cell, r * cell), Size(6 * cell, 6 * cell))
                            drawRoundRect(Color.White, Offset((c + 0.7f) * cell, (r + 0.7f) * cell), Size(4.6f * cell, 4.6f * cell), CornerRadius(cell * 0.4f))
                        }
                        // Outer 52-cell path + stars on safe squares
                        LudoBoardGeometry.OUTER_RING.forEachIndexed { idx, (r, c) ->
                            val tileColor = when (idx) {
                                0 -> Color(0xFFEF9A9A)
                                13 -> Color(0xFFA5D6A7)
                                26 -> Color(0xFFFFF59D)
                                39 -> Color(0xFF90CAF9)
                                in LudoBoardGeometry.SAFE_RING_INDICES -> Color(0xFFE0E0E0)
                                else -> Color.White
                            }
                            drawRect(tileColor, Offset(c * cell, r * cell), Size(cell, cell))
                            drawRect(Color(0xFF90A4AE), Offset(c * cell, r * cell), Size(cell, cell), style = Stroke(1.2f))
                            if (idx in LudoBoardGeometry.SAFE_RING_INDICES) {
                                drawCircle(Color(0xFF455A64), radius = cell * 0.14f, center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell))
                            }
                        }
                        // Home columns
                        LudoColor.entries.forEach { lc ->
                            for (i in 0..4) {
                                val (r, c) = LudoBoardGeometry.homeColumnCoord(lc, i)
                                drawRect(Color(lc.colorHex), Offset(c * cell, r * cell), Size(cell, cell))
                                drawRect(Color(0xFF546E7A), Offset(c * cell, r * cell), Size(cell, cell), style = Stroke(1f))
                            }
                        }
                        // Center finishing triangles
                        val cx = 7.5f * cell; val cy = 7.5f * cell
                        val x0 = 6f * cell; val x1 = 9f * cell; val y0 = 6f * cell; val y1 = 9f * cell
                        drawPath(Path().apply { moveTo(x0, y0); lineTo(cx, cy); lineTo(x0, y1); close() }, Color(0xFFE53935))
                        drawPath(Path().apply { moveTo(x0, y0); lineTo(cx, cy); lineTo(x1, y0); close() }, Color(0xFF43A047))
                        drawPath(Path().apply { moveTo(x1, y0); lineTo(cx, cy); lineTo(x1, y1); close() }, Color(0xFFFDD835))
                        drawPath(Path().apply { moveTo(x0, y1); lineTo(cx, cy); lineTo(x1, y1); close() }, Color(0xFF1E88E5))

                        // Render all active tokens with legal-move glowing rings
                        state.seats.forEachIndexed { sIdx, seat ->
                            if (!seat.isActive) return@forEachIndexed
                            val tokenCol = Color(seat.color.colorHex)
                            seat.tokens.forEachIndexed { tIdx, step ->
                                val (r, c) = LudoBoardGeometry.tokenGridCoord(seat.color, tIdx, step)
                                val jitterX = ((tIdx % 2) - 0.5f) * cell * (if (step >= 0 && step < 56) 0.14f else 0f)
                                val center = Offset((c + 0.5f) * cell + jitterX, (r + 0.5f) * cell)
                                val isLegal = sIdx == state.currentTurnSeat && tIdx in legalTokens
                                if (isLegal) {
                                    drawCircle(Color(0xFFFFD700), radius = cell * 0.48f, center = center)
                                }
                                drawCircle(Color.Black.copy(alpha = 0.25f), radius = cell * 0.36f, center = center + Offset(0f, 3f))
                                drawCircle(Color.White, radius = cell * 0.36f, center = center)
                                drawCircle(tokenCol, radius = cell * 0.29f, center = center)
                                drawCircle(Color.White.copy(alpha = 0.45f), radius = cell * 0.10f, center = center - Offset(cell * 0.08f, cell * 0.08f))
                            }
                        }
                    }
                }

                // Dice + Quick Legal Token Buttons
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isMyTurn && !state.awaitingMove && !state.matchOver) Color(0xFFFFD700) else Color(0xFF2B3A52),
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier
                            .size(64.dp)
                            .rotate(diceAngle)
                            .clickable(enabled = isMyTurn && !state.awaitingMove && !state.matchOver) { onRollPressed() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (state.diceValue > 0) "${state.diceValue}" else "🎲",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isMyTurn && !state.awaitingMove) Color.Black else Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            onClick = { onRollPressed() },
                            enabled = isMyTurn && !state.awaitingMove && !state.matchOver,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (!isMyTurn) "WAITING..." else if (state.awaitingMove) "TAP TOKEN" else "ROLL DICE", fontWeight = FontWeight.Black) }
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
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xBB0D1B2A), modifier = Modifier.fillMaxWidth()) {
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
                                onClick = { if (mode == LudoMode.HOTSPOT_LAN) lan.submitLocalAction("RESTART") else startLocal(mode!!) },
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
private fun LudoModeCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.85f),
        border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
            }
        }
    }
}
