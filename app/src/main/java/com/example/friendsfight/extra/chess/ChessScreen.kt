package com.example.friendsfight.extra.chess

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.extra.*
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
                ChessMatchRecord(System.currentTimeMillis(), selectedMode!!.label, wName, bName, resCode, moveHistory.size),
                outcome
            )
        }
    }

    // Background AI move
    LaunchedEffect(position, selectedMode, isGameOver, aiDifficulty) {
        if (selectedMode == ChessPlayMode.VS_AI && !isGameOver && position.sideToMove == ChessColor.BLACK) {
            delay(280L)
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

    // Pawn promotion dialog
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
                            border = BorderStroke(1.dp, Color(0xFFFFD700)),
                            modifier = Modifier.clickable {
                                pendingPromo = null
                                executeMove(from, to, pt)
                            }
                        ) {
                            Text(p.glyph, fontSize = 32.sp, color = Color.White, modifier = Modifier.padding(12.dp))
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
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1726), Color(0xFF162C22), Color(0xFF0B141D))))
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
                    modifier = Modifier.size(38.dp).background(Color(0xFF1E324D), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CHESS • দাবা", fontSize = 18.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                    Text(
                        text = "W:${store.getChessWins()}  L:${store.getChessLosses()}  D:${store.getChessDraws()}",
                        fontSize = 10.sp,
                        color = Color(0xFF80CBC4),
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
                // Mode Selection Menu
                Text("Select Mode", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessAiDifficulty.entries.forEach { diff ->
                        val active = aiDifficulty == diff
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFFFFB300) else Color(0xFF1A2A42),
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
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD132238), border = BorderStroke(1.5.dp, Color(0xFFFFD700)), modifier = Modifier.fillMaxWidth()) {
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
                // Hotspot / Wi-Fi Lobby
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD132238), border = BorderStroke(1.5.dp, Color(0xFF80D8FF)), modifier = Modifier.fillMaxWidth()) {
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
                                    color = Color(0xFF1E324D),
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
                // Tournament banner & standings when in 4P mode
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
                    color = if (status == ChessGameStatus.CHECK || status == ChessGameStatus.CHECKMATE) Color(0xCC8E1C1C) else Color(0xCC132238),
                    border = BorderStroke(1.dp, if (isGameOver) Color(0xFFFFD700) else Color(0xFF69F0AE)),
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

                // 8x8 Standard Chessboard
                val checkKingSq = if (status == ChessGameStatus.CHECK || status == ChessGameStatus.CHECKMATE) position.findKing(position.sideToMove) else -1
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(3.dp, Color(0xFFD7A86E), RoundedCornerShape(10.dp))
                ) {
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
                                    val isLast = position.lastMove?.let { it.from == sq || it.to == sq } == true
                                    val isKingCheck = sq == checkKingSq
                                    val baseColor = if (isLight) Color(0xFFF0D9B5) else Color(0xFF769656)
                                    val bgColor = when {
                                        isKingCheck -> Color(0xFFE53935)
                                        isSelected -> Color(0xFFFBC02D)
                                        isLast -> if (isLight) Color(0xFFCDD26A) else Color(0xFFAAA23A)
                                        else -> baseColor
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(bgColor)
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
                                        if (isLegalTarget) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (piece != null) 34.dp else 13.dp)
                                                    .border(if (piece != null) 3.dp else 0.dp, Color(0xAA1B5E20), CircleShape)
                                                    .background(if (piece != null) Color.Transparent else Color(0x771B5E20), CircleShape)
                                            )
                                        }
                                        if (piece != null) {
                                            Text(
                                                text = piece.glyph,
                                                fontSize = 29.sp,
                                                color = if (piece.color == ChessColor.WHITE) Color(0xFFFFFFFF) else Color(0xFF141414),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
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
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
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
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0x990D1B2A)) {
                                Text(
                                    text = if (idx % 2 == 0) "${idx / 2 + 1}.$san" else san,
                                    color = if (idx % 2 == 0) Color.White else Color(0xFF80CBC4),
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
