package com.example.friendsfight.multiplayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.friendsfight.game.ArenaTheme
import com.example.friendsfight.game.CityType
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Host-authoritative offline LAN / Mobile Hotspot multiplayer manager supporting 2–4 players:
 * - Automatic UDP host beacon broadcast & discovery (port 45455)
 * - Manual IPv4 or room-code (BR-XXXX) TCP fallback (port 45456)
 * - TCP_NODELAY low-latency packet streaming
 * - Heartbeat monitoring, disconnect detection, reconnect attempts, and host-departure alerts
 * - Zero internet or external server required
 */
class LanMultiplayerManager(
    val tcpPort: Int = MultiplayerConstants.TCP_PORT,
    val discoveryPort: Int = MultiplayerConstants.DISCOVERY_PORT
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var connectionStatus by mutableStateOf(ConnectionStatus.IDLE)
    var statusMessage by mutableStateOf("")
    var isHost by mutableStateOf(false)
    var localPlayerId by mutableStateOf(MultiplayerConstants.newId())
    var localHostIp by mutableStateOf("")
    var roomCode by mutableStateOf("")
    var discoveredRooms by mutableStateOf<List<RoomBeacon>>(emptyList())
    var currentSnapshot by mutableStateOf<RoomSnapshot?>(null)

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var udpSocket: DatagramSocket? = null
    private var discoveryJob: Job? = null
    private var beaconJob: Job? = null
    private var acceptJob: Job? = null
    private var heartbeatJob: Job? = null
    private var clientReadJob: Job? = null
    private var countdownJob: Job? = null

    private var lastHostTargetIp: String? = null
    private var lastLocalPlayer: LobbyPlayer? = null

    private class ClientSession(
        val playerId: String,
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var lastSeenMs: Long = System.currentTimeMillis()
    )

    private val clientSessions = ConcurrentHashMap<String, ClientSession>()
    private val discoveredMap = ConcurrentHashMap<String, RoomBeacon>()
    private val lobbyPlayers = ConcurrentHashMap<String, LobbyPlayer>()
    private val raceMap = ConcurrentHashMap<String, RacePlayerNetState>()

    // Host hooks for synchronized gameplay engines
    var onCombatActionReceived: ((playerId: String, action: String, holdLeft: Boolean, holdRight: Boolean, holdBlock: Boolean) -> Unit)? = null
    var onHostGameStarted: ((RoomSnapshot) -> Unit)? = null
    var onClientSnapshotReceived: ((RoomSnapshot) -> Unit)? = null
    // Lightweight SFX sync callback (excludes local sender so audio never doubles)
    var onRemoteSfxReceived: ((senderId: String, effectKey: String) -> Unit)? = null

    fun hostRoom(
        hostPlayer: LobbyPlayer,
        mode: MultiplayerMode = MultiplayerMode.RUN_RACE,
        city: CityType = CityType.BANGLADESHI_VILLAGE,
        arena: ArenaTheme = ArenaTheme.CITY_ARENA,
        runMatchType: RunMatchType = RunMatchType.CLASSIC_RACE,
        fightMatchType: FightMatchType = if (mode == MultiplayerMode.COOP_BATTLE) FightMatchType.COOP_BATTLE else FightMatchType.FREE_FOR_ALL
    ): Boolean {
        stopAll()
        isHost = true
        localPlayerId = hostPlayer.id
        val ip = MultiplayerConstants.detectLocalIpv4() ?: "127.0.0.1"
        localHostIp = ip
        roomCode = MultiplayerConstants.makeRoomCode(ip)
        val sessionId = MultiplayerConstants.newId()
        val worldSeed = System.currentTimeMillis() xor sessionId.hashCode().toLong()

        val readyHost = hostPlayer.copy(isHost = true, isReady = true, isConnected = true, teamId = 0)
        lobbyPlayers.clear()
        raceMap.clear()
        lobbyPlayers[readyHost.id] = readyHost

        return try {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(tcpPort))
            serverSocket = srv

            val initialSnap = RoomSnapshot(
                sessionId = sessionId,
                roomCode = roomCode,
                hostName = readyHost.name,
                mode = mode,
                city = city,
                arena = arena,
                players = listOf(readyHost),
                runMatchType = runMatchType,
                fightMatchType = fightMatchType,
                worldSeed = worldSeed,
                countdownSec = 0
            )
            currentSnapshot = initialSnap
            connectionStatus = ConnectionStatus.HOSTING
            statusMessage = "Hosting Room $roomCode ($ip)"

            startAcceptLoop(srv)
            startUdpBeaconLoop()
            startHostHeartbeatLoop()
            true
        } catch (e: Exception) {
            connectionStatus = ConnectionStatus.ERROR
            statusMessage = "Host failed: ${e.message ?: "port busy"}"
            isHost = false
            false
        }
    }

    fun updateHostLobbySettings(
        mode: MultiplayerMode,
        city: CityType,
        arena: ArenaTheme,
        runMatchType: RunMatchType? = null,
        fightMatchType: FightMatchType? = null
    ) {
        if (!isHost) return
        val snap = currentSnapshot ?: return
        val nextFight = fightMatchType ?: if (mode == MultiplayerMode.COOP_BATTLE) FightMatchType.COOP_BATTLE else snap.fightMatchType
        val nextRun = runMatchType ?: snap.runMatchType
        val next = snap.copy(mode = mode, city = city, arena = arena, runMatchType = nextRun, fightMatchType = nextFight)
        currentSnapshot = next
        broadcastSnapshot(next)
    }

    fun updateLocalTeam(teamId: Int) {
        val clamped = teamId.coerceIn(0, 1)
        if (isHost) {
            assignPlayerTeam(localPlayerId, clamped)
        } else {
            sendToHost(listOf("TEAM", WireCodec.esc(localPlayerId), clamped.toString()).joinToString("|"))
        }
    }

    fun assignPlayerTeam(playerId: String, teamId: Int) {
        if (!isHost) return
        val existing = lobbyPlayers[playerId] ?: return
        lobbyPlayers[playerId] = existing.copy(teamId = teamId.coerceIn(0, 1))
        pushLobbySnapshot()
    }

    fun autoBalanceTeams(fightMatchType: FightMatchType) {
        if (!isHost) return
        val ordered = lobbyPlayers.values.toList().sortedByDescending { it.isHost }
        ordered.forEachIndexed { idx, p ->
            val team = when (fightMatchType) {
                FightMatchType.COOP_BATTLE -> 0
                FightMatchType.ONE_V_TWO -> if (idx == 0) 0 else 1
                else -> idx % 2
            }
            lobbyPlayers[p.id] = p.copy(teamId = team)
        }
        pushLobbySnapshot()
    }

    fun hostPublishWeather(timeOfDayName: String, weatherName: String) {
        if (!isHost) return
        val snap = currentSnapshot ?: return
        val next = snap.copy(timeOfDayName = timeOfDayName, weatherName = weatherName)
        currentSnapshot = next
        broadcastSnapshot(next)
    }

    /**
     * Synchronized 3 -> 2 -> 1 -> GO lobby countdown before launching match on all peers.
     */
    fun startHostMatchWithCountdown(
        initialCombatStates: List<CombatFighterNetState> = emptyList(),
        seconds: Int = 3
    ) {
        if (!isHost) return
        countdownJob?.cancel()
        countdownJob = scope.launch {
            for (sec in seconds downTo 1) {
                val snap = currentSnapshot ?: return@launch
                val ticking = snap.copy(countdownSec = sec, players = lobbyPlayers.values.toList().sortedByDescending { it.isHost })
                currentSnapshot = ticking
                broadcastSnapshot(ticking)
                delay(900L)
            }
            startHostMatch(initialCombatStates)
        }
    }

    /**
     * Rematches immediately inside the same room without dropping any connected players.
     */
    fun rematchMatch(initialCombatStates: List<CombatFighterNetState> = emptyList()) {
        if (!isHost) return
        val snap = currentSnapshot ?: return
        raceMap.clear()
        val playersList = lobbyPlayers.values.toList().sortedByDescending { it.isHost }
        if (snap.mode == MultiplayerMode.RUN_RACE) {
            playersList.forEach { p ->
                raceMap[p.id] = RacePlayerNetState(p.id, p.name, p.characterId)
            }
        }
        val newSession = MultiplayerConstants.newId()
        val newSeed = System.currentTimeMillis() xor newSession.hashCode().toLong()
        val restarted = snap.copy(
            sessionId = newSession,
            worldSeed = newSeed,
            rematchCount = snap.rematchCount + 1,
            matchStarted = true,
            matchOver = false,
            winnerLabel = "",
            roundTimer = 99,
            countdownSec = 0,
            bossPhase = 1,
            coopWave = 1,
            rewardCoins = 0,
            players = playersList,
            raceStates = raceMap.values.toList(),
            combatStates = initialCombatStates
        )
        currentSnapshot = restarted
        broadcastSnapshot(restarted)
        onHostGameStarted?.invoke(restarted)
    }

    fun updateLocalCharacter(characterId: String, weaponId: String?, weaponLevel: Int, ready: Boolean) {
        if (isHost) {
            val existing = lobbyPlayers[localPlayerId] ?: return
            lobbyPlayers[localPlayerId] = existing.copy(
                characterId = characterId,
                weaponId = weaponId,
                weaponLevel = weaponLevel,
                isReady = ready
            )
            pushLobbySnapshot()
        } else {
            val lp = lastLocalPlayer?.copy(
                characterId = characterId,
                weaponId = weaponId,
                weaponLevel = weaponLevel,
                isReady = ready
            )
            lastLocalPlayer = lp
            sendToHost(
                listOf(
                    "LOBBY",
                    WireCodec.esc(localPlayerId),
                    WireCodec.esc(characterId),
                    WireCodec.esc(weaponId ?: ""),
                    weaponLevel.toString(),
                    if (ready) "1" else "0"
                ).joinToString("|")
            )
        }
    }

    fun startHostMatch(initialCombatStates: List<CombatFighterNetState> = emptyList()) {
        if (!isHost) return
        val snap = currentSnapshot ?: return
        raceMap.clear()
        val playersList = lobbyPlayers.values.toList().sortedByDescending { it.isHost }
        if (snap.mode == MultiplayerMode.RUN_RACE) {
            playersList.forEach { p ->
                raceMap[p.id] = RacePlayerNetState(p.id, p.name, p.characterId)
            }
        }
        val started = snap.copy(
            matchStarted = true,
            matchOver = false,
            winnerLabel = "",
            roundTimer = 99,
            countdownSec = 0,
            players = playersList,
            raceStates = raceMap.values.toList(),
            combatStates = initialCombatStates
        )
        currentSnapshot = started
        broadcastSnapshot(started)
        onHostGameStarted?.invoke(started)
    }

    fun hostPublishCombatSnapshot(
        combatStates: List<CombatFighterNetState>,
        roundTimer: Int,
        bossPhase: Int,
        coopWave: Int,
        matchOver: Boolean,
        winnerLabel: String,
        rewardCoins: Int
    ) {
        if (!isHost) return
        val snap = currentSnapshot ?: return
        val next = snap.copy(
            combatStates = combatStates,
            roundTimer = roundTimer,
            bossPhase = bossPhase,
            coopWave = coopWave,
            matchOver = matchOver,
            winnerLabel = winnerLabel,
            rewardCoins = rewardCoins,
            players = lobbyPlayers.values.toList().sortedByDescending { it.isHost }
        )
        currentSnapshot = next
        broadcastSnapshot(next)
    }

    fun publishLocalRaceState(
        lanePos: Float,
        playerY: Float,
        distanceMeters: Float,
        score: Int,
        coins: Int,
        eliminated: Boolean
    ) {
        val snap = currentSnapshot ?: return
        val me = snap.players.firstOrNull { it.id == localPlayerId } ?: lastLocalPlayer ?: return
        val finished = snap.runMatchType == RunMatchType.CLASSIC_RACE && distanceMeters >= MultiplayerConstants.RACE_TARGET_METERS
        val state = RacePlayerNetState(
            id = me.id, name = me.name, characterId = me.characterId,
            lanePos = lanePos, playerY = playerY, distanceMeters = distanceMeters,
            score = score, coins = coins, eliminated = eliminated, finished = finished
        )
        if (isHost) {
            raceMap[me.id] = state
            evaluateAndBroadcastRace()
        } else {
            sendToHost("RACE|" + WireCodec.encodeRaceState(state))
        }
    }

    fun sendCombatAction(action: String, holdLeft: Boolean, holdRight: Boolean, holdBlock: Boolean) {
        if (isHost) {
            onCombatActionReceived?.invoke(localPlayerId, action, holdLeft, holdRight, holdBlock)
        } else {
            sendToHost(
                listOf(
                    "ACT",
                    WireCodec.esc(localPlayerId),
                    action,
                    if (holdLeft) "1" else "0",
                    if (holdRight) "1" else "0",
                    if (holdBlock) "1" else "0"
                ).joinToString("|")
            )
        }
    }

    /**
     * Broadcasts a lightweight SFX cue to other connected peers (never back to sender).
     */
    fun sendSfxEvent(effectKey: String, senderIdOverride: String = localPlayerId) {
        if (effectKey.isBlank()) return
        val line = WireCodec.encodeSfx(senderIdOverride, effectKey)
        if (isHost) {
            broadcastLine(line, excludePlayerId = senderIdOverride)
        } else {
            sendToHost(line)
        }
    }

    fun startDiscovery() {
        if (isHost) return
        discoveryJob?.cancel()
        discoveredMap.clear()
        discoveredRooms = emptyList()
        connectionStatus = ConnectionStatus.DISCOVERING
        statusMessage = "Scanning local Wi-Fi / Hotspot for hosts..."
        discoveryJob = scope.launch {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket(null)
                ds.reuseAddress = true
                ds.broadcast = true
                ds.soTimeout = 1000
                ds.bind(InetSocketAddress(discoveryPort))
                udpSocket = ds
                val buf = ByteArray(1024)
                while (isActive && !isHost) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        ds.receive(pkt)
                        val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val beacon = WireCodec.decodeBeacon(msg)
                        if (beacon != null) {
                            val ip = if (beacon.hostIp == "127.0.0.1" || beacon.hostIp.isBlank()) {
                                pkt.address.hostAddress ?: beacon.hostIp
                            } else beacon.hostIp
                            val normalized = beacon.copy(hostIp = ip, lastSeenMs = System.currentTimeMillis())
                            discoveredMap[normalized.sessionId] = normalized
                        }
                    } catch (_: SocketTimeoutException) {
                    }
                    val now = System.currentTimeMillis()
                    discoveredMap.entries.removeIf { now - it.value.lastSeenMs > 6000L }
                    discoveredRooms = discoveredMap.values.toList().sortedBy { it.roomCode }
                }
            } catch (e: Exception) {
                if (isActive && connectionStatus == ConnectionStatus.DISCOVERING) {
                    statusMessage = "Auto-discovery unavailable — enter Room Code or IP."
                }
            } finally {
                try { ds?.close() } catch (_: Exception) {}
            }
        }
    }

    fun connectToHost(hostInput: String, localPlayer: LobbyPlayer, portOverride: Int = tcpPort) {
        val resolvedIp = MultiplayerConstants.resolveHostAddress(hostInput)
        if (resolvedIp == null) {
            connectionStatus = ConnectionStatus.ERROR
            statusMessage = "Invalid IP or Room Code (use e.g. 192.168.43.1 or BR-2B01)"
            return
        }
        stopDiscoveryOnly()
        isHost = false
        localPlayerId = localPlayer.id
        lastHostTargetIp = resolvedIp
        lastLocalPlayer = localPlayer.copy(isHost = false, isConnected = true)
        connectionStatus = ConnectionStatus.CONNECTING
        statusMessage = "Connecting to $resolvedIp:$portOverride..."

        clientReadJob?.cancel()
        clientReadJob = scope.launch {
            var attempt = 0
            while (isActive && attempt < 3) {
                attempt++
                try {
                    val sock = Socket()
                    sock.tcpNoDelay = true
                    sock.connect(InetSocketAddress(resolvedIp, portOverride), 3500)
                    clientSocket = sock
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    clientWriter = writer

                    // Send JOIN handshake
                    val lp = lastLocalPlayer!!
                    writer.write("JOIN|" + WireCodec.encodePlayer(lp))
                    writer.newLine()
                    writer.flush()

                    connectionStatus = ConnectionStatus.CONNECTED
                    statusMessage = "Connected to $resolvedIp"
                    attempt = 0 // reset retry counter once connected

                    startClientHeartbeatLoop()

                    while (isActive) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith("SNAP|") -> {
                                WireCodec.decodeSnapshot(line)?.let { snap ->
                                    roomCode = snap.roomCode
                                    currentSnapshot = snap
                                    onClientSnapshotReceived?.invoke(snap)
                                }
                            }
                            line.startsWith("FULL") -> {
                                connectionStatus = ConnectionStatus.ERROR
                                statusMessage = "Room is full (max ${MultiplayerConstants.MAX_PLAYERS} players)"
                                sock.close()
                                return@launch
                            }
                            line.startsWith("HOST_BYE") -> {
                                connectionStatus = ConnectionStatus.HOST_LEFT
                                statusMessage = "Host closed the room."
                                sock.close()
                                return@launch
                            }
                            line.startsWith("SFX|") -> {
                                WireCodec.decodeSfx(line)?.let { (senderId, key) ->
                                    if (senderId != localPlayerId) {
                                        onRemoteSfxReceived?.invoke(senderId, key)
                                    }
                                }
                            }
                            line.startsWith("PONG") -> { /* alive */ }
                        }
                    }
                    // Transient EOF -> attempt brief reconnect
                    if (isActive && connectionStatus == ConnectionStatus.CONNECTED) {
                        connectionStatus = ConnectionStatus.RECONNECTING
                        statusMessage = "Connection dropped — reconnecting..."
                        delay(900L)
                    } else {
                        break
                    }
                } catch (e: Exception) {
                    if (!isActive) break
                    if (attempt >= 3) {
                        connectionStatus = ConnectionStatus.ERROR
                        statusMessage = "Unable to connect to $resolvedIp: ${e.message ?: "unreachable"}"
                        break
                    } else {
                        connectionStatus = ConnectionStatus.RECONNECTING
                        statusMessage = "Retrying connection ($attempt/3)..."
                        delay(900L)
                    }
                }
            }
            if (isActive && connectionStatus == ConnectionStatus.RECONNECTING) {
                connectionStatus = ConnectionStatus.DISCONNECTED
                statusMessage = "Disconnected from host."
            }
        }
    }

    private fun startAcceptLoop(srv: ServerSocket) {
        acceptJob = scope.launch {
            while (isActive && !srv.isClosed) {
                try {
                    val sock = srv.accept()
                    sock.tcpNoDelay = true
                    handleIncomingClient(sock)
                } catch (_: Exception) {
                    if (srv.isClosed) break
                }
            }
        }
    }

    private fun handleIncomingClient(sock: Socket) {
        scope.launch {
            var assignedId: String? = null
            try {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                val joinLine = reader.readLine() ?: return@launch
                if (!joinLine.startsWith("JOIN|")) return@launch
                val joining = WireCodec.decodePlayer(joinLine.removePrefix("JOIN|")) ?: return@launch
                if (lobbyPlayers.size >= MultiplayerConstants.MAX_PLAYERS && !lobbyPlayers.containsKey(joining.id)) {
                    writer.write("FULL")
                    writer.newLine()
                    writer.flush()
                    sock.close()
                    return@launch
                }
                assignedId = joining.id
                val cleanPlayer = joining.copy(isHost = false, isConnected = true)
                lobbyPlayers[cleanPlayer.id] = cleanPlayer
                val session = ClientSession(cleanPlayer.id, sock, writer)
                clientSessions[cleanPlayer.id] = session
                pushLobbySnapshot()

                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    session.lastSeenMs = System.currentTimeMillis()
                    when {
                        line.startsWith("PING") -> {
                            synchronized(writer) {
                                writer.write("PONG")
                                writer.newLine()
                                writer.flush()
                            }
                        }
                        line.startsWith("LOBBY|") -> {
                            val parts = line.split('|')
                            if (parts.size >= 6) {
                                val pid = WireCodec.unesc(parts[1])
                                val existing = lobbyPlayers[pid]
                                if (existing != null) {
                                    lobbyPlayers[pid] = existing.copy(
                                        characterId = WireCodec.unesc(parts[2]),
                                        weaponId = WireCodec.unesc(parts[3]).ifEmpty { null },
                                        weaponLevel = parts[4].toIntOrNull() ?: 0,
                                        isReady = parts[5] == "1",
                                        isConnected = true
                                    )
                                    pushLobbySnapshot()
                                }
                            }
                        }
                        line.startsWith("TEAM|") -> {
                            val parts = line.split('|')
                            if (parts.size >= 3) {
                                assignPlayerTeam(WireCodec.unesc(parts[1]), parts[2].toIntOrNull() ?: 0)
                            }
                        }
                        line.startsWith("RACE|") -> {
                            WireCodec.decodeRaceState(line.removePrefix("RACE|"))?.let { rs ->
                                raceMap[rs.id] = rs
                                evaluateAndBroadcastRace()
                            }
                        }
                        line.startsWith("ACT|") -> {
                            val parts = line.split('|')
                            if (parts.size >= 6) {
                                onCombatActionReceived?.invoke(
                                    WireCodec.unesc(parts[1]),
                                    parts[2],
                                    parts[3] == "1",
                                    parts[4] == "1",
                                    parts[5] == "1"
                                )
                            }
                        }
                        line.startsWith("SFX|") -> {
                            WireCodec.decodeSfx(line)?.let { (senderId, key) ->
                                if (senderId != localPlayerId) {
                                    onRemoteSfxReceived?.invoke(senderId, key)
                                }
                                // Relay to other clients excluding the original sender
                                broadcastLine(line, excludePlayerId = senderId)
                            }
                        }
                        line.startsWith("LEAVE") -> break
                    }
                }
            } catch (_: Exception) {
            } finally {
                assignedId?.let { pid ->
                    clientSessions.remove(pid)
                    lobbyPlayers[pid]?.let { old ->
                        if (currentSnapshot?.matchStarted == true) {
                            lobbyPlayers[pid] = old.copy(isConnected = false)
                        } else {
                            lobbyPlayers.remove(pid)
                        }
                    }
                    pushLobbySnapshot()
                }
                try { sock.close() } catch (_: Exception) {}
            }
        }
    }

    private fun evaluateAndBroadcastRace() {
        val snap = currentSnapshot ?: return
        val states = raceMap.values.toList().sortedByDescending { it.distanceMeters }
        val playersList = lobbyPlayers.values.toList().sortedByDescending { it.isHost }
        val living = states.filter { !it.eliminated }
        val (isOver, label) = when (snap.runMatchType) {
            RunMatchType.SURVIVAL -> {
                if (states.size >= 2 && living.size <= 1) {
                    val champ = living.firstOrNull() ?: states.firstOrNull()
                    true to (if (champ != null) "${champ.name.uppercase()} SURVIVED!" else "DRAW!")
                } else if (states.size == 1 && living.isEmpty()) {
                    true to "RUN ENDED"
                } else {
                    false to ""
                }
            }
            RunMatchType.TEAM_RUN -> {
                val allDone = states.isNotEmpty() && states.all { it.finished || it.eliminated }
                if (allDone) {
                    val teamById = playersList.associate { it.id to it.teamId }
                    val scoreA = states.filter { (teamById[it.id] ?: 0) == 0 }.sumOf { it.distanceMeters.toInt() + it.coins * 5 }
                    val scoreB = states.filter { (teamById[it.id] ?: 0) == 1 }.sumOf { it.distanceMeters.toInt() + it.coins * 5 }
                    val winText = when {
                        scoreA > scoreB -> "TEAM A WINS! ($scoreA vs $scoreB)"
                        scoreB > scoreA -> "TEAM B WINS! ($scoreB vs $scoreA)"
                        else -> "TEAM DRAW! ($scoreA)"
                    }
                    true to winText
                } else {
                    false to ""
                }
            }
            RunMatchType.ENDLESS_RACE -> {
                val allOut = states.isNotEmpty() && states.all { it.eliminated }
                if (allOut) {
                    val winner = states.firstOrNull()
                    true to (if (winner != null) "${winner.name.uppercase()} #1 (${winner.distanceMeters.toInt()}m)!" else "DONE!")
                } else {
                    false to ""
                }
            }
            RunMatchType.CLASSIC_RACE -> {
                val allDone = states.isNotEmpty() && states.all { it.finished || it.eliminated }
                if (allDone) {
                    val winner = states.firstOrNull { it.finished } ?: states.firstOrNull()
                    true to (if (winner != null) "${winner.name.uppercase()} WINS!" else "RACE DONE!")
                } else {
                    false to ""
                }
            }
        }
        val matchOver = snap.matchOver || isOver
        val next = snap.copy(
            raceStates = states,
            matchOver = matchOver,
            winnerLabel = if (matchOver) (label.ifEmpty { snap.winnerLabel }) else "",
            rewardCoins = if (matchOver) 220 else 0,
            players = playersList
        )
        currentSnapshot = next
        broadcastSnapshot(next)
    }

    private fun pushLobbySnapshot() {
        val snap = currentSnapshot ?: return
        val next = snap.copy(
            players = lobbyPlayers.values.toList().sortedByDescending { it.isHost },
            raceStates = raceMap.values.toList()
        )
        currentSnapshot = next
        broadcastSnapshot(next)
    }

    private fun broadcastSnapshot(snap: RoomSnapshot) {
        broadcastLine(WireCodec.encodeSnapshot(snap), excludePlayerId = null)
    }

    private fun broadcastLine(line: String, excludePlayerId: String?) {
        clientSessions.forEach { (pid, sess) ->
            if (excludePlayerId != null && pid == excludePlayerId) return@forEach
            scope.launch {
                try {
                    synchronized(sess.writer) {
                        sess.writer.write(line)
                        sess.writer.newLine()
                        sess.writer.flush()
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun sendToHost(line: String) {
        val w = clientWriter ?: return
        scope.launch {
            try {
                synchronized(w) {
                    w.write(line)
                    w.newLine()
                    w.flush()
                }
            } catch (_: Exception) {}
        }
    }

    private fun startUdpBeaconLoop() {
        beaconJob = scope.launch {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket()
                ds.broadcast = true
                val bcastIp = MultiplayerConstants.detectBroadcastAddress(localHostIp)
                val targetGlobal = InetAddress.getByName("255.255.255.255")
                val targetSubnet = runCatching { InetAddress.getByName(bcastIp) }.getOrNull()
                while (isActive && isHost) {
                    val snap = currentSnapshot
                    if (snap != null && !snap.matchStarted) {
                        val beacon = RoomBeacon(
                            roomCode = snap.roomCode,
                            hostName = snap.hostName,
                            hostIp = localHostIp,
                            port = tcpPort,
                            playerCount = lobbyPlayers.size,
                            maxPlayers = MultiplayerConstants.MAX_PLAYERS,
                            mode = snap.mode,
                            city = snap.city,
                            arena = snap.arena,
                            sessionId = snap.sessionId
                        )
                        val bytes = WireCodec.encodeBeacon(beacon).toByteArray(Charsets.UTF_8)
                        runCatching { ds.send(DatagramPacket(bytes, bytes.size, targetGlobal, discoveryPort)) }
                        if (targetSubnet != null && bcastIp != "255.255.255.255") {
                            runCatching { ds.send(DatagramPacket(bytes, bytes.size, targetSubnet, discoveryPort)) }
                        }
                    }
                    delay(1200L)
                }
            } catch (_: Exception) {
            } finally {
                try { ds?.close() } catch (_: Exception) {}
            }
        }
    }

    private fun startHostHeartbeatLoop() {
        heartbeatJob = scope.launch {
            while (isActive && isHost) {
                delay(MultiplayerConstants.HEARTBEAT_INTERVAL_MS)
                val now = System.currentTimeMillis()
                clientSessions.entries.forEach { (pid, sess) ->
                    if (now - sess.lastSeenMs > MultiplayerConstants.DISCONNECT_TIMEOUT_MS) {
                        try { sess.socket.close() } catch (_: Exception) {}
                        clientSessions.remove(pid)
                        lobbyPlayers[pid]?.let { old ->
                            lobbyPlayers[pid] = old.copy(isConnected = false)
                        }
                        pushLobbySnapshot()
                    }
                }
            }
        }
    }

    private fun startClientHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !isHost && connectionStatus == ConnectionStatus.CONNECTED) {
                delay(MultiplayerConstants.HEARTBEAT_INTERVAL_MS)
                sendToHost("PING")
            }
        }
    }

    private fun stopDiscoveryOnly() {
        discoveryJob?.cancel()
        discoveryJob = null
        try { udpSocket?.close() } catch (_: Exception) {}
        udpSocket = null
    }

    fun leaveRoom() {
        if (isHost) {
            clientSessions.values.forEach { sess ->
                runCatching {
                    synchronized(sess.writer) {
                        sess.writer.write("HOST_BYE")
                        sess.writer.newLine()
                        sess.writer.flush()
                    }
                }
                runCatching { sess.socket.close() }
            }
        } else {
            runCatching {
                clientWriter?.let { w ->
                    synchronized(w) {
                        w.write("LEAVE")
                        w.newLine()
                        w.flush()
                    }
                }
            }
        }
        stopAll()
    }

    fun stopAll() {
        countdownJob?.cancel()
        countdownJob = null
        beaconJob?.cancel()
        acceptJob?.cancel()
        heartbeatJob?.cancel()
        clientReadJob?.cancel()
        stopDiscoveryOnly()
        clientSessions.values.forEach { runCatching { it.socket.close() } }
        clientSessions.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        isHost = false
        connectionStatus = ConnectionStatus.IDLE
        statusMessage = ""
        currentSnapshot = null
    }

    fun release() {
        leaveRoom()
        scope.cancel()
    }
}
