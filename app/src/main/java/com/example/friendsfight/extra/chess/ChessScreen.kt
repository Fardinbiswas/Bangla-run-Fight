package com.example.friendsfight.extra.chess

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.extra.*
import com.example.friendsfight.game.AudioManager
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.multiplayer.ConnectionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class ChessPlayMode(val label: String) {
    VS_AI("1P vs AI"),
    LOCAL_2P("2P Local"),
    TOURNAMENT_4P("4P Tourney"),
    HOTSPOT_LAN("Hotspot LAN")
}

@Composable
fun ChessScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ExtraGameStore(context) }
    val audio = remember { AudioManager(context) }
    val playerRepo = remember { PlayerStatsRepository(context) }
    val localName = remember { playerRepo.getPlayerName() ?: "Player" }
    val lan = remember { ExtraGameLanManager() }

    DisposableEffect(Unit) {
        onDispose { lan.release() }
    }

    var selectedMode by remember { mutableStateOf<ChessPlayMode?>(null) }
    var aiDifficulty by remember { mutableStateOf(ChessAiDifficulty.entries[store.getChessAiDifficulty()]) }
    var position by remember { mutableStateOf(ChessPosition.standardStart()) }
    var undoStack by remember { mutableStateOf(listOf<ChessPosition>()) }
    var moveHistory by remember { mutableStateOf(listOf<String>()) }
    var selectedSq by remember { mutableStateOf(-1) }
    var pendingPromo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var flipBoard by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }

    // Smooth piece arrival slide animation
    val slideProgress = remember { Animatable(1f) }
    var lastHistoryCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(moveHistory.size) {
        val count = moveHistory.size
        if (count > lastHistoryCount && count > 0) {
            val san = moveHistory.last()
            when {
                san.endsWith("#") || san.endsWith("+") -> audio.playSoundEffect("chess_check")
                san.contains("x") -> audio.playSoundEffect("chess_capture")
                else -> audio.playSoundEffect("chess_move")
            }
            slideProgress.snapTo(0f)
            slideProgress.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
        lastHistoryCount = count
    }

    // 4-player Round-Robin Tournament state
    var tNames by remember { mutableStateOf(listOf(localName, "Riya", "Joy", "Nakib")) }
    var tournament by remember { mutableStateOf<ChessTournamentState?>(null) }
    var tourneySetupActive by remember { mutableStateOf(false) }

    // LAN join form
    var joinInput by remember { mutableStateOf("") }
    var lanPlaying by remember { mutableStateOf(false) }

    fun encodeChessPayload(pos: ChessPosition, history: List<String>): String =
        pos.toFen() + "~" + history.joinToString(" ")

    fun decodeChessPayload(raw: String): Pair<ChessPosition, List<String>>? {
        val idx = raw.indexOf('~')
        val fen = if (idx >= 0) raw.substring(0, idx) else raw
        val hist = if (idx >= 0 && idx + 1 < raw.length) raw.substring(idx + 1).split(' ').filter { it.isNotBlank() } else emptyList()
        val p = ChessPosition.fromFen(fen) ?: return null
        return p to hist
    }

    // Wire host-authoritative Chess validator & state listener
    LaunchedEffect(selectedMode) {
        if (selectedMode == ChessPlayMode.HOTSPOT_LAN) {
            lan.hostActionValidator = { _, seat, action ->
                val cur = lan.roomState?.gamePayload?.let { decodeChessPayload(it) }
                if (cur == null) null else {
                    val (curPos, curHist) = cur
                    val allowedColor = if (seat == 0) ChessColor.WHITE else if (seat == 1) ChessColor.BLACK else null
                    if (allowedColor == null || curPos.sideToMove != allowedColor) {
                        null
                    } else if (action == "RESTART") {
                        encodeChessPayload(ChessPosition.standardStart(), emptyList()) to ""
                    } else {
                        val m = ChessMove.fromUci(action)
                        val res = if (m != null) curPos.tryMakeMove(m.from, m.to, m.promotion) else null
                        if (res == null) null else {
                            val (nextPos, san) = res
                            val nextHist = curHist + san
                            val st = nextPos.status()
                            val winLbl = when (st) {
                                ChessGameStatus.CHECKMATE -> if (nextPos.sideToMove == ChessColor.WHITE) "BLACK WINS!" else "WHITE WINS!"
                                ChessGameStatus.STALEMATE, ChessGameStatus.DRAW_FIFTY_MOVE, ChessGameStatus.DRAW_INSUFFICIENT -> "DRAW"
                                else -> ""
                            }
                            encodeChessPayload(nextPos, nextHist) to winLbl
                        }
                    }
                }
            }
            lan.onStateUpdated = { st ->
                if (st.matchStarted && st.gamePayload.isNotEmpty()) {
                    decodeChessPayload(st.gamePayload)?.let { (pos, hist) ->
                        position = pos
                        moveHistory = hist
                        selectedSq = -1
                        lanPlaying = true
                    }
                }
            }
        }
    }

    val status = position.status()
    val isGameOver = status == ChessGameStatus.CHECKMATE ||
        status == ChessGameStatus.STALEMATE ||
        status == ChessGameStatus.DRAW_FIFTY_MOVE ||
        status == ChessGameStatus.DRAW_INSUFFICIENT

    val legalTargets = remember(position, selectedSq) {
        if (selectedSq in 0..63) position.legalMovesFrom(selectedSq).map { it.to }.toSet() else emptySet()
    }

    // Record match result once per finished game
    LaunchedEffect(isGameOver, selectedMode) {
        if (isGameOver && !resultRecorded && selectedMode != null) {
            resultRecorded = true
            val resCode = when (status) {
                ChessGameStatus.CHECKMATE -> if (position.sideToMove == ChessColor.WHITE) "BLACK" else "WHITE"
                else -> "DRAW"
            }
            val wName = when (selectedMode) {
                ChessPlayMode.TOURNAMENT_4P -> tournament?.currentMatch?.let { tournament?.playerName(it.whiteId) } ?: "White"
                ChessPlayMode.HOTSPOT_LAN -> lan.roomState?.players?.firstOrNull { it.seat == 0 }?.name ?: "White"
                else -> localName
            }
            val bName = when (selectedMode) {
                ChessPlayMode.VS_AI -> "AI (${aiDifficulty.label})"
                ChessPlayMode.TOURNAMENT_4P -> tournament?.currentMatch?.let { tournament?.playerName(it.blackId) } ?: "Black"
                ChessPlayMode.HOTSPOT_LAN -> lan.roomState?.players?.firstOrNull { it.seat == 1 }?.name ?: "Black"
                else -> "Friend"
            }
            val outcome = when {
                resCode == "DRAW" -> "DRAW"
                selectedMode == ChessPlayMode.HOTSPOT_LAN && lan.localSeat == 1 -> if (resCode == "BLACK") "WIN" else "LOSS"
                else -> if (resCode == "WHITE") "WIN" else "LOSS"
            }
            store.recordChessMatch(
                ChessMatchRecord(System.currentTimeMillis(), selectedMode?.label ?: "Chess", wName, bName, resCode, moveHistory.size),
                outcome
            )
        }
    }

    // Background AI move
    LaunchedEffect(position, selectedMode, isGameOver, aiDifficulty) {
        if (selectedMode == ChessPlayMode.VS_AI && !isGameOver && position.sideToMove == ChessColor.BLACK) {
            delay(320L)
            val chosen = withContext(Dispatchers.Default) { ChessAi.chooseMove(position, aiDifficulty) }
            if (chosen != null) {
                val res = position.tryMakeMove(chosen.from, chosen.to, chosen.promotion)
                if (res != null) {
                    undoStack = undoStack + position
                    position = res.first
                    moveHistory = moveHistory + res.second
                    selectedSq = -1
                }
            }
        }
    }

    fun executeMove(from: Int, to: Int, promo: PieceType? = null) {
        if (selectedMode == ChessPlayMode.HOTSPOT_LAN) {
            val uci = ChessMove(from, to, promo).toUci()
            lan.submitLocalAction(uci)
            selectedSq = -1
            return
        }
        val res = position.tryMakeMove(from, to, promo) ?: return
        undoStack = undoStack + position
        position = res.first
        moveHistory = moveHistory + res.second
        selectedSq = -1
    }

    fun restartMatch() {
        resultRecorded = false
        selectedSq = -1
        pendingPromo = null
        undoStack = emptyList()
        lastHistoryCount = 0
        if (selectedMode == ChessPlayMode.HOTSPOT_LAN) {
            if (lan.isHost) {
                lan.hostPushState(encodeChessPayload(ChessPosition.standardStart(), emptyList()))
            } else {
                lan.submitLocalAction("RESTART")
            }
        } else {
            position = ChessPosition.standardStart()
            moveHistory = emptyList()
        }
    }

    val isMyTurnInLan = selectedMode != ChessPlayMode.HOTSPOT_LAN ||
        (lan.localSeat == 0 && position.sideToMove == ChessColor.WHITE) ||
        (lan.localSeat == 1 && position.sideToMove == ChessColor.BLACK)

    val canInteract = !isGameOver && isMyTurnInLan &&
        !(selectedMode == ChessPlayMode.VS_AI && position.sideToMove == ChessColor.BLACK)

    // Pawn promotion dialog featuring 3D-shaded pieces
    pendingPromo?.let { (from, to) ->
        AlertDialog(
            onDismissRequest = { pendingPromo = null },
            containerColor = Color(0xFF1A253D),
            title = { Text("Promote Pawn", color = Color(0xFFFFD700), fontWeight = FontWeight.Black) },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { pt ->
                        val p = ChessPiece(pt, position.sideToMove)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF283A5E),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                            modifier = Modifier
                                .size(56.dp)
                                .clickable {
                                    pendingPromo = null
                                    executeMove(from, to, pt)
                                }
                        ) {
                            ChessPiece3D(piece = p, modifier = Modifier.fillMaxSize().padding(6.dp))
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF16110D), Color(0xFF221A14), Color(0xFF0E1824))))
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
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedMode != null) {
                            if (selectedMode == ChessPlayMode.HOTSPOT_LAN) lan.leaveRoom()
                            selectedMode = null
                            lanPlaying = false
                            tourneySetupActive = false
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.size(38.dp).background(Color(0xFF2D2219), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CHESS • দাবা", fontSize = 18.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                    Text(
                        text = "W:${store.getChessWins()}  L:${store.getChessLosses()}  D:${store.getChessDraws()}",
                        fontSize = 10.sp,
                        color = Color(0xFFE0C08B),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (selectedMode != null && !tourneySetupActive && (selectedMode != ChessPlayMode.HOTSPOT_LAN || lanPlaying)) {
                    IconButton(
                        onClick = { restartMatch() },
                        modifier = Modifier.size(38.dp).background(Color(0xFF2E593D), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Restart", tint = Color.White)
                    }
                } else {
                    Spacer(Modifier.size(38.dp))
                }
            }

            if (selectedMode == null) {
                Text("Select Mode", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessAiDifficulty.entries.forEach { diff ->
                        val active = aiDifficulty == diff
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFFFFB300) else Color(0xFF28201A),
                            modifier = Modifier.weight(1f).clickable {
                                aiDifficulty = diff
                                store.setChessAiDifficulty(diff.ordinal)
                            }
                        ) {
                            Text(
                                "AI: ${diff.label}",
                                color = if (active) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp)
                            )
                        }
                    }
                }
                ChessModeButton("1 Player vs AI", "Smart alpha-beta opponent (${aiDifficulty.label})", Icons.Rounded.SmartToy, Color(0xFF2E7D32)) {
                    selectedMode = ChessPlayMode.VS_AI; restartMatch()
                }
                ChessModeButton("2 Players (Single Phone)", "Pass-and-play full standard rules", Icons.Rounded.People, Color(0xFF1565C0)) {
                    selectedMode = ChessPlayMode.LOCAL_2P; restartMatch()
                }
                ChessModeButton("4-Player Tournament", "Round-Robin 6-match rotation & points table", Icons.Rounded.EmojiEvents, Color(0xFF6A1B9A)) {
                    selectedMode = ChessPlayMode.TOURNAMENT_4P; tourneySetupActive = true
                }
                ChessModeButton("Hotspot / Wi-Fi LAN", "2 active players + spectators over local hotspot", Icons.Rounded.WifiTethering, Color(0xFF00695C)) {
                    selectedMode = ChessPlayMode.HOTSPOT_LAN; lanPlaying = false; lan.startDiscovery()
                }
                val history = remember { store.getChessHistory() }
                if (history.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0x990D1B2A), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("RECENT MATCHES", color = Color(0xFFFFD700), fontSize = 11.sp, fontWeight = FontWeight.Black)
                            history.take(5).forEach { rec ->
                                Text(
                                    "${rec.modeLabel}: ${rec.whiteName} vs ${rec.blackName} → ${rec.result} (${rec.movesCount} moves)",
                                    color = Color.LightGray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else if (selectedMode == ChessPlayMode.TOURNAMENT_4P && tourneySetupActive) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD1E1813), border = BorderStroke(1.5.dp, Color(0xFFFFD700)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("4-PLAYER ROUND-ROBIN SETUP", color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                        Text("Standard 2-player chess across 6 fair rotation matches.", color = Color.LightGray, fontSize = 11.sp)
                        tNames.forEachIndexed { idx, nm ->
                            OutlinedTextField(
                                value = nm,
                                onValueChange = { v -> tNames = tNames.toMutableList().also { it[idx] = v } },
                                label = { Text("Participant ${idx + 1}", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                tournament = ChessTournamentState.createFourPlayer(tNames)
                                tourneySetupActive = false
                                restartMatch()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("START TOURNAMENT", color = Color.White, fontWeight = FontWeight.Black) }
                    }
                }
            } else if (selectedMode == ChessPlayMode.HOTSPOT_LAN && !lanPlaying) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD1E1813), border = BorderStroke(1.5.dp, Color(0xFF80D8FF)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CHESS HOTSPOT / LAN LOBBY", color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                        Text(lan.statusMessage.ifEmpty { "No internet needed — same Wi-Fi or Hotspot" }, color = Color(0xFF80D8FF), fontSize = 11.sp)
                        if (!lan.isHost && lan.connectionStatus != ConnectionStatus.CONNECTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        lan.hostRoom(localName, ExtraGameKind.CHESS, encodeChessPayload(ChessPosition.standardStart(), emptyList()))
                                    },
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
                                OutlinedTextField(
                                    value = joinInput,
                                    onValueChange = { joinInput = it },
                                    placeholder = { Text("IP or BG-XXXX", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { lan.connectToHost(joinInput, localName) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8F00))
                                ) { Text("JOIN", color = Color.Black, fontWeight = FontWeight.Black) }
                            }
                            lan.discoveredRooms.filter { it.kind == ExtraGameKind.CHESS }.forEach { r ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF2E241C),
                                    border = BorderStroke(1.dp, Color(0xFF69F0AE)),
                                    modifier = Modifier.fillMaxWidth().clickable { lan.connectToHost(r.hostIp, localName, r.port) }
                                ) {
                                    Text("${r.roomCode} • ${r.hostName} (${r.playerCount}/${r.maxPlayers}) — Tap to Join", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                                }
                            }
                        } else {
                            Text("Room Code: ${lan.roomCode}  •  Host IP: ${lan.localHostIp.ifEmpty { "connected" }}", color = Color(0xFF69F0AE), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            lan.roomState?.players?.forEach { p ->
                                val role = when (p.seat) { 0 -> "WHITE"; 1 -> "BLACK"; else -> "SPECTATOR" }
                                Text("${p.name} — $role ${if (p.isReady) "✓ READY" else ""} ${if (!p.isConnected) "(OFFLINE)" else ""}", color = Color.White, fontSize = 11.sp)
                            }
                            if (lan.isHost) {
                                Button(
                                    onClick = {
                                        lan.startHostMatch(encodeChessPayload(ChessPosition.standardStart(), emptyList()))
                                        lanPlaying = true
                                    },
                                    enabled = (lan.roomState?.players?.size ?: 0) >= 2,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("START MATCH (2P+)", color = Color.Black, fontWeight = FontWeight.Black) }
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
                tournament?.let { t ->
                    val cm = t.currentMatch
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xCC1B1038), border = BorderStroke(1.dp, Color(0xFFCE93D8)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (cm != null) "Match ${cm.index + 1}/6: ${t.playerName(cm.whiteId)} (W) vs ${t.playerName(cm.blackId)} (B)"
                                else "TOURNAMENT CHAMPION: ${t.standings().first().name}!",
                                color = Color(0xFFFFD700), fontSize = 11.sp, fontWeight = FontWeight.Black
                            )
                            Text(
                                t.standings().joinToString("  •  ") { "${it.name}:${it.points}" },
                                color = Color.White, fontSize = 10.sp
                            )
                        }
                    }
                }

                // Turn / Status strip
                val statusText = when (status) {
                    ChessGameStatus.CHECKMATE -> "CHECKMATE! ${if (position.sideToMove == ChessColor.WHITE) "BLACK" else "WHITE"} WINS"
                    ChessGameStatus.STALEMATE -> "STALEMATE — DRAW"
                    ChessGameStatus.DRAW_FIFTY_MOVE -> "50-MOVE DRAW"
                    ChessGameStatus.DRAW_INSUFFICIENT -> "INSUFFICIENT MATERIAL DRAW"
                    ChessGameStatus.CHECK -> "${position.sideToMove.name} IS IN CHECK!"
                    ChessGameStatus.PLAYING -> "${position.sideToMove.name} TO MOVE" +
                        if (selectedMode == ChessPlayMode.HOTSPOT_LAN) (if (isMyTurnInLan) " (YOU)" else " (OPPONENT)") else ""
                }
                val adv = position.materialAdvantageWhite()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (status == ChessGameStatus.CHECK || status == ChessGameStatus.CHECKMATE) Color(0xCC8E1C1C) else Color(0xCC241C16),
                    border = BorderStroke(1.dp, if (isGameOver) Color(0xFFFFD700) else Color(0xFFD4AF37)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(statusText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = if (adv > 0) "W +$adv" else if (adv < 0) "B +${-adv}" else "EVEN",
                            color = Color(0xFFFFD700), fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (selectedMode == ChessPlayMode.HOTSPOT_LAN && lan.connectionStatus != ConnectionStatus.CONNECTED && !lan.isHost) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(lan.statusMessage, color = Color(0xFFFFAB91), fontSize = 10.sp)
                        TextButton(onClick = { lan.triggerManualReconnect() }) { Text("RECONNECT", color = Color(0xFFFFD700), fontSize = 10.sp) }
                    }
                }

                // === PREMIUM POLISHED WALNUT & MAPLE 3D-STYLED CHESSBOARD ===
                val checkKingSq = if (status == ChessGameStatus.CHECK || status == ChessGameStatus.CHECKMATE) position.findKing(position.sideToMove) else -1
                val lastMove = position.lastMove
                val slidingDest = if (lastMove != null && slideProgress.value < 0.999f) lastMove.to else -1

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF5D3A24), Color(0xFF3E2723), Color(0xFF281814))
                            )
                        )
                        .border(2.5.dp, Color(0xFFD4AF37), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.5.dp, Color(0xAAFFD700), RoundedCornerShape(6.dp))
                    ) {
                        val sqDp = maxWidth / 8f
                        Column(Modifier.fillMaxSize()) {
                            for (vr in 0..7) {
                                Row(Modifier.weight(1f).fillMaxWidth()) {
                                    for (vc in 0..7) {
                                        val r = if (flipBoard) 7 - vr else vr
                                        val c = if (flipBoard) 7 - vc else vc
                                        val sq = r * 8 + c
                                        val piece = position.board[sq]
                                        val isLight = (r + c) % 2 == 0
                                        val isSelected = sq == selectedSq
                                        val isLegalTarget = sq in legalTargets
                                        val isLast = lastMove?.let { it.from == sq || it.to == sq } == true
                                        val isKingCheck = sq == checkKingSq
                                        val sqBrush = when {
                                            isKingCheck -> Brush.radialGradient(listOf(Color(0xFFFF5252), Color(0xFFB71C1C)))
                                            isSelected -> Brush.linearGradient(listOf(Color(0xFFFFE066), Color(0xFFD4A017)))
                                            isLast && isLight -> Brush.linearGradient(listOf(Color(0xFFE6DC86), Color(0xFFCFC15E)))
                                            isLast -> Brush.linearGradient(listOf(Color(0xFFA99D42), Color(0xFF8C7E2D)))
                                            isLight -> Brush.linearGradient(listOf(Color(0xFFF3E4C6), Color(0xFFDCC39A)))
                                            else -> Brush.linearGradient(listOf(Color(0xFF8A5E3B), Color(0xFF623F26)))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(sqBrush)
                                                .clickable(enabled = canInteract) {
                                                    if (selectedSq in 0..63 && sq in legalTargets) {
                                                        val srcPiece = position.board[selectedSq]
                                                        val destRow = sq / 8
                                                        if (srcPiece?.type == PieceType.PAWN && (destRow == 0 || destRow == 7)) {
                                                            pendingPromo = selectedSq to sq
                                                        } else {
                                                            executeMove(selectedSq, sq)
                                                        }
                                                    } else if (piece != null && piece.color == position.sideToMove) {
                                                        selectedSq = if (selectedSq == sq) -1 else sq
                                                    } else {
                                                        selectedSq = -1
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (vc == 0) {
                                                Text(
                                                    text = "${8 - r}",
                                                    fontSize = 7.5.sp,
                                                    color = if (isLight) Color(0xFF6B4423) else Color(0xFFEAD4B1),
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                                )
                                            }
                                            if (vr == 7) {
                                                Text(
                                                    text = "${'a' + c}",
                                                    fontSize = 7.5.sp,
                                                    color = if (isLight) Color(0xFF6B4423) else Color(0xFFEAD4B1),
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                                )
                                            }
                                            if (isLegalTarget) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (piece != null) sqDp * 0.86f else sqDp * 0.34f)
                                                        .border(if (piece != null) 3.dp else 0.dp, Color(0xCCFFD700), CircleShape)
                                                        .background(if (piece != null) Color.Transparent else Color(0x88FFD700), CircleShape)
                                                )
                                            }
                                            if (piece != null && sq != slidingDest) {
                                                ChessPiece3D(
                                                    piece = piece,
                                                    isSelected = isSelected,
                                                    modifier = Modifier.fillMaxSize(0.90f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Smoothly sliding animated piece overlay during transitions!
                        if (lastMove != null && slidingDest >= 0) {
                            val movingPiece = position.board[lastMove.to]
                            if (movingPiece != null) {
                                val fromR = lastMove.from / 8; val fromC = lastMove.from % 8
                                val toR = lastMove.to / 8; val toC = lastMove.to % 8
                                val vFromR = if (flipBoard) 7 - fromR else fromR
                                val vFromC = if (flipBoard) 7 - fromC else fromC
                                val vToR = if (flipBoard) 7 - toR else toR
                                val vToC = if (flipBoard) 7 - toC else toC
                                val t = slideProgress.value
                                val curC = vFromC + (vToC - vFromC) * t
                                val curR = vFromR + (vToR - vFromR) * t
                                val arcLift = kotlin.math.sin(t * kotlin.math.PI.toFloat()) * 6f
                                Box(
                                    modifier = Modifier
                                        .offset(x = sqDp * curC, y = sqDp * curR - arcLift.dp)
                                        .size(sqDp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ChessPiece3D(piece = movingPiece, isSelected = false, isElevated = true, modifier = Modifier.fillMaxSize(0.92f))
                                }
                            }
                        }
                    }
                }

                // Controls row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedMode != ChessPlayMode.HOTSPOT_LAN) {
                        Button(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    val stepsBack = if (selectedMode == ChessPlayMode.VS_AI && undoStack.size >= 2) 2 else 1
                                    val targetIdx = (undoStack.size - stepsBack).coerceAtLeast(0)
                                    position = undoStack[targetIdx]
                                    undoStack = undoStack.take(targetIdx)
                                    moveHistory = moveHistory.dropLast(stepsBack).ifEmpty { emptyList() }
                                    selectedSq = -1
                                    resultRecorded = false
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E3129)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp)); Text("UNDO", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = { flipBoard = !flipBoard },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F4068)),
                        modifier = Modifier.weight(1f)
                    ) { Text("FLIP", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    if (isGameOver && selectedMode == ChessPlayMode.TOURNAMENT_4P && tournament?.isComplete == false) {
                        Button(
                            onClick = {
                                val resCode = when (status) {
                                    ChessGameStatus.CHECKMATE -> if (position.sideToMove == ChessColor.WHITE) "BLACK" else "WHITE"
                                    else -> "DRAW"
                                }
                                tournament = tournament?.recordResult(resCode)
                                restartMatch()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.weight(1.3f)
                        ) { Text("NEXT MATCH", fontSize = 11.sp, fontWeight = FontWeight.Black) }
                    } else if (isGameOver) {
                        Button(
                            onClick = { restartMatch() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.weight(1.3f)
                        ) { Text("REMATCH", fontSize = 11.sp, fontWeight = FontWeight.Black) }
                    }
                }

                // Move history strip
                if (moveHistory.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(moveHistory) { idx, san ->
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0x99241C16)) {
                                Text(
                                    text = if (idx % 2 == 0) "${idx / 2 + 1}.$san" else san,
                                    color = if (idx % 2 == 0) Color.White else Color(0xFFE0C08B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom 3D-shaded carved wood / ivory / obsidian vector chess pieces with pedestals,
 * ambient contact shadows, rim lighting, and gold royal accents.
 */
@Composable
private fun ChessPiece3D(
    piece: ChessPiece,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isElevated: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val isWhite = piece.color == ChessColor.WHITE

        val bodyBrush = if (isWhite) {
            Brush.linearGradient(
                listOf(Color(0xFFFFFDF7), Color(0xFFEDE0C8), Color(0xFFB3956C)),
                start = Offset(cx - w * 0.25f, h * 0.1f),
                end = Offset(cx + w * 0.28f, h * 0.9f)
            )
        } else {
            Brush.linearGradient(
                listOf(Color(0xFF6B7280), Color(0xFF282C34), Color(0xFF0C0E12)),
                start = Offset(cx - w * 0.25f, h * 0.1f),
                end = Offset(cx + w * 0.28f, h * 0.9f)
            )
        }
        val outlineCol = if (isSelected) Color(0xFFFFD700) else if (isWhite) Color(0xFF5D4037) else Color(0xFFD4AF37).copy(alpha = 0.65f)
        val goldAccent = Color(0xFFFFCA28)

        // Contact drop shadow
        val shadowAlpha = if (isElevated) 0.22f else 0.42f
        val shadowSpread = if (isElevated) 0.44f else 0.36f
        drawOval(
            Color.Black.copy(alpha = shadowAlpha),
            Offset(cx - w * shadowSpread, h * 0.78f),
            Size(w * shadowSpread * 2f, h * 0.17f)
        )

        // Shared sculpted pedestal base
        drawOval(
            bodyBrush,
            Offset(cx - w * 0.33f, h * 0.72f),
            Size(w * 0.66f, h * 0.17f)
        )
        drawOval(outlineCol, Offset(cx - w * 0.33f, h * 0.72f), Size(w * 0.66f, h * 0.17f), style = Stroke(1.8f))

        when (piece.type) {
            PieceType.PAWN -> {
                val torso = Path().apply {
                    moveTo(cx - w * 0.21f, h * 0.76f)
                    quadraticTo(cx - w * 0.10f, h * 0.50f, cx - w * 0.08f, h * 0.40f)
                    lineTo(cx + w * 0.08f, h * 0.40f)
                    quadraticTo(cx + w * 0.10f, h * 0.50f, cx + w * 0.21f, h * 0.76f)
                    close()
                }
                drawPath(torso, bodyBrush)
                drawPath(torso, outlineCol, style = Stroke(1.7f))
                drawOval(bodyBrush, Offset(cx - w * 0.16f, h * 0.37f), Size(w * 0.32f, h * 0.08f))
                drawCircle(bodyBrush, radius = w * 0.16f, center = Offset(cx, h * 0.28f))
                drawCircle(outlineCol, radius = w * 0.16f, center = Offset(cx, h * 0.28f), style = Stroke(1.7f))
                drawCircle(Color.White.copy(alpha = if (isWhite) 0.7f else 0.35f), radius = w * 0.05f, center = Offset(cx - w * 0.05f, h * 0.23f))
            }
            PieceType.ROOK -> {
                val tower = Path().apply {
                    moveTo(cx - w * 0.24f, h * 0.76f)
                    lineTo(cx - w * 0.18f, h * 0.30f)
                    lineTo(cx - w * 0.25f, h * 0.24f)
                    lineTo(cx - w * 0.25f, h * 0.13f)
                    lineTo(cx - w * 0.13f, h * 0.13f)
                    lineTo(cx - w * 0.13f, h * 0.20f)
                    lineTo(cx - w * 0.06f, h * 0.20f)
                    lineTo(cx - w * 0.06f, h * 0.13f)
                    lineTo(cx + w * 0.06f, h * 0.13f)
                    lineTo(cx + w * 0.06f, h * 0.20f)
                    lineTo(cx + w * 0.13f, h * 0.20f)
                    lineTo(cx + w * 0.13f, h * 0.13f)
                    lineTo(cx + w * 0.25f, h * 0.13f)
                    lineTo(cx + w * 0.25f, h * 0.24f)
                    lineTo(cx + w * 0.18f, h * 0.30f)
                    lineTo(cx + w * 0.24f, h * 0.76f)
                    close()
                }
                drawPath(tower, bodyBrush)
                drawPath(tower, outlineCol, style = Stroke(1.8f))
                drawLine(goldAccent.copy(alpha = 0.7f), Offset(cx - w * 0.18f, h * 0.31f), Offset(cx + w * 0.18f, h * 0.31f), strokeWidth = 2.2f)
            }
            PieceType.KNIGHT -> {
                val horse = Path().apply {
                    moveTo(cx - w * 0.23f, h * 0.76f)
                    quadraticTo(cx - w * 0.22f, h * 0.45f, cx - w * 0.05f, h * 0.27f)
                    lineTo(cx - w * 0.21f, h * 0.31f) // snout underside
                    lineTo(cx - w * 0.26f, h * 0.25f) // nose tip
                    lineTo(cx - w * 0.06f, h * 0.13f) // bridge of nose
                    lineTo(cx + w * 0.00f, h * 0.06f) // ear
                    lineTo(cx + w * 0.07f, h * 0.13f) // poll
                    quadraticTo(cx + w * 0.27f, h * 0.25f, cx + w * 0.25f, h * 0.76f) // mane sweep
                    close()
                }
                drawPath(horse, bodyBrush)
                drawPath(horse, outlineCol, style = Stroke(1.8f))
                drawCircle(if (isWhite) Color(0xFF4E342E) else goldAccent, radius = w * 0.032f, center = Offset(cx - w * 0.06f, h * 0.20f))
            }
            PieceType.BISHOP -> {
                val body = Path().apply {
                    moveTo(cx - w * 0.22f, h * 0.76f)
                    quadraticTo(cx - w * 0.11f, h * 0.48f, cx - w * 0.15f, h * 0.33f)
                    quadraticTo(cx - w * 0.18f, h * 0.16f, cx, h * 0.10f)
                    quadraticTo(cx + w * 0.18f, h * 0.16f, cx + w * 0.15f, h * 0.33f)
                    quadraticTo(cx + w * 0.11f, h * 0.48f, cx + w * 0.22f, h * 0.76f)
                    close()
                }
                drawPath(body, bodyBrush)
                drawPath(body, outlineCol, style = Stroke(1.8f))
                drawLine(goldAccent, Offset(cx - w * 0.06f, h * 0.26f), Offset(cx + w * 0.08f, h * 0.17f), strokeWidth = 2.6f)
                drawCircle(goldAccent, radius = w * 0.055f, center = Offset(cx, h * 0.09f))
            }
            PieceType.QUEEN -> {
                val body = Path().apply {
                    moveTo(cx - w * 0.25f, h * 0.76f)
                    quadraticTo(cx - w * 0.14f, h * 0.50f, cx - w * 0.12f, h * 0.36f)
                    lineTo(cx - w * 0.27f, h * 0.19f)
                    lineTo(cx - w * 0.13f, h * 0.28f)
                    lineTo(cx, h * 0.11f)
                    lineTo(cx + w * 0.13f, h * 0.28f)
                    lineTo(cx + w * 0.27f, h * 0.19f)
                    lineTo(cx + w * 0.12f, h * 0.36f)
                    quadraticTo(cx + w * 0.14f, h * 0.50f, cx + w * 0.25f, h * 0.76f)
                    close()
                }
                drawPath(body, bodyBrush)
                drawPath(body, outlineCol, style = Stroke(1.8f))
                drawOval(goldAccent, Offset(cx - w * 0.16f, h * 0.35f), Size(w * 0.32f, h * 0.06f))
                listOf(Offset(cx - w * 0.27f, h * 0.17f), Offset(cx, h * 0.09f), Offset(cx + w * 0.27f, h * 0.17f)).forEach {
                    drawCircle(goldAccent, radius = w * 0.048f, center = it)
                }
            }
            PieceType.KING -> {
                val body = Path().apply {
                    moveTo(cx - w * 0.26f, h * 0.76f)
                    quadraticTo(cx - w * 0.15f, h * 0.50f, cx - w * 0.18f, h * 0.32f)
                    lineTo(cx - w * 0.23f, h * 0.22f)
                    quadraticTo(cx, h * 0.16f, cx + w * 0.23f, h * 0.22f)
                    lineTo(cx + w * 0.18f, h * 0.32f)
                    quadraticTo(cx + w * 0.15f, h * 0.50f, cx + w * 0.26f, h * 0.76f)
                    close()
                }
                drawPath(body, bodyBrush)
                drawPath(body, outlineCol, style = Stroke(1.9f))
                drawOval(goldAccent, Offset(cx - w * 0.18f, h * 0.33f), Size(w * 0.36f, h * 0.065f))
                // Royal golden cross finial
                drawLine(goldAccent, Offset(cx, h * 0.04f), Offset(cx, h * 0.20f), strokeWidth = w * 0.075f)
                drawLine(goldAccent, Offset(cx - w * 0.10f, h * 0.11f), Offset(cx + w * 0.10f, h * 0.11f), strokeWidth = w * 0.075f)
            }
        }
        // Subtle specular side highlight on left flank
        drawLine(
            Color.White.copy(alpha = if (isWhite) 0.55f else 0.28f),
            Offset(cx - w * 0.13f, h * 0.42f),
            Offset(cx - w * 0.18f, h * 0.70f),
            strokeWidth = 2.4f
        )
    }
}

@Composable
private fun ChessModeButton(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg.copy(alpha = 0.85f),
        border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(32.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }
        }
    }
}
