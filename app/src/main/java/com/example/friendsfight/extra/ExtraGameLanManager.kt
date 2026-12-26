package com.example.friendsfight.extra

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.friendsfight.multiplayer.ConnectionStatus
import com.example.friendsfight.multiplayer.MultiplayerConstants
import com.example.friendsfight.multiplayer.WireCodec
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.*
import java.util.Collections
import java.util.LinkedHashMap
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class ExtraGameKind(val displayName: String) {
    CHESS("CHESS"),
    LUDO("LUDO")
}

data class ExtraLobbyPlayer(
    val id: String,
    val name: String,
    val seat: Int, // 0..3
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val isConnected: Boolean = true
)

data class ExtraRoomBeacon(
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val kind: ExtraGameKind,
    val playerCount: Int,
    val maxPlayers: Int,
    val sessionId: String,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class ExtraRoomState(
    val sessionId: String,
    val roomCode: String,
    val kind: ExtraGameKind,
    val stateVersion: Long,
    val matchStarted: Boolean,
    val matchOver: Boolean,
    val winnerLabel: String,
    val players: List<ExtraLobbyPlayer>,
    val gamePayload: String
)

/**
 * Host-authoritative offline LAN / Android Wi-Fi Hotspot networking for Chess & Ludo.
 * Zero internet required — dedicated ports (45457 UDP discovery, 45458 TCP transport).
 *
 * Guarantees:
 * - Room creation, UDP auto-discovery & manual IPv4 / BG-XXXX room code join
 * - Seat-preserving reconnect tokens (temporary disconnect reclaims exact seat + syncs state)
 * - Duplicate-action prevention via bounded LRU processed action IDs on host
 * - Monotonic stateVersion rejecting stale/out-of-order updates on clients
 * - Authoritative host move/roll validation before broadcasting state to all peers
 */
class ExtraGameLanManager(
    val tcpPort: Int = DEFAULT_TCP_PORT,
    val discoveryPort: Int = DEFAULT_DISCOVERY_PORT
) {
    companion object {
        const val DEFAULT_DISCOVERY_PORT = 45457
        const val DEFAULT_TCP_PORT = 45458
        const val MAX_SEATS = 4
        const val HEARTBEAT_MS = 1600L
        const val DISCONNECT_TIMEOUT_MS = 7000L

        fun makeRoomCode(ip: String): String {
            val parts = ip.split('.')
            return if (parts.size == 4) {
                val o2 = parts[2].toIntOrNull()?.coerceIn(0, 255) ?: 0
                val o3 = parts[3].toIntOrNull()?.coerceIn(0, 255) ?: 0
                "BG-%02X%02X".format(o2, o3)
            } else {
                "BG-0001"
            }
        }

        fun resolveHostIp(input: String, localIp: String? = MultiplayerConstants.detectLocalIpv4()): String? {
            val clean = input.trim().uppercase()
            if (clean.isEmpty()) return null
            if (Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(clean)) return clean
            val hex = clean.removePrefix("BG-").removePrefix("BR-").removePrefix("BG").removePrefix("BR")
            if (hex.length == 4 && hex.all { it in "0123456789ABCDEF" }) {
                val o2 = hex.substring(0, 2).toInt(16)
                val o3 = hex.substring(2, 4).toInt(16)
                val prefix = localIp?.split('.')?.take(2)?.joinToString(".") ?: "192.168"
                return "$prefix.$o2.$o3"
            }
            return null
        }

        fun encodePlayers(list: List<ExtraLobbyPlayer>): String = list.joinToString(";") { p ->
            listOf(
                WireCodec.esc(p.id),
                WireCodec.esc(p.name),
                p.seat.toString(),
                if (p.isHost) "1" else "0",
                if (p.isReady) "1" else "0",
                if (p.isConnected) "1" else "0"
            ).joinToString(",")
        }

        fun decodePlayers(raw: String): List<ExtraLobbyPlayer> {
            if (raw.isEmpty()) return emptyList()
            return raw.split(';').mapNotNull { entry ->
                val f = entry.split(',')
                if (f.size < 6) return@mapNotNull null
                runCatching {
                    ExtraLobbyPlayer(
                        id = WireCodec.unesc(f[0]),
                        name = WireCodec.unesc(f[1]),
                        seat = f[2].toInt(),
                        isHost = f[3] == "1",
                        isReady = f[4] == "1",
                        isConnected = f[5] == "1"
                    )
                }.getOrNull()
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateVersionGen = AtomicLong(0L)
    private val actionIdGen = AtomicLong(0L)

    var connectionStatus by mutableStateOf(ConnectionStatus.IDLE)
    var statusMessage by mutableStateOf("")
    var isHost by mutableStateOf(false)
    var localPlayerId by mutableStateOf(UUID.randomUUID().toString().take(8))
    var localToken by mutableStateOf(UUID.randomUUID().toString().take(12))
    var localSeat by mutableIntStateOf(-1)
    var localHostIp by mutableStateOf("")
    var roomCode by mutableStateOf("")
    var discoveredRooms by mutableStateOf<List<ExtraRoomBeacon>>(emptyList())
    var roomState by mutableStateOf<ExtraRoomState?>(null)
    var lastRejectReason by mutableStateOf("")

    // Host-side authoritative validator: returns Pair(newGamePayload, optionalWinnerLabelIfOver) or null if illegal
    var hostActionValidator: ((playerId: String, seat: Int, actionPayload: String) -> Pair<String, String>?)? = null
    var onStateUpdated: ((ExtraRoomState) -> Unit)? = null

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var udpSocket: DatagramSocket? = null
    private var acceptJob: Job? = null
    private var beaconJob: Job? = null
    private var discoveryJob: Job? = null
    private var heartbeatJob: Job? = null
    private var clientReadJob: Job? = null

    private var lastJoinTargetIp: String? = null
    private var lastJoinName: String = "Player"
    private var lastJoinPort: Int = tcpPort

    private class PeerSession(
        val playerId: String,
        val token: String,
        val seat: Int,
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var lastSeenMs: Long = System.currentTimeMillis()
    )

    private val peerByPlayerId = ConcurrentHashMap<String, PeerSession>()
    private val seatByToken = ConcurrentHashMap<String, Int>()
    private val playerById = ConcurrentHashMap<String, ExtraLobbyPlayer>()
    private val discoveredMap = ConcurrentHashMap<String, ExtraRoomBeacon>()

    // Bounded LRU set rejecting duplicate retried action packets on host
    private val processedActionIds: MutableSet<String> = Collections.synchronizedSet(
        Collections.newSetFromMap(object : LinkedHashMap<String, Boolean>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean = size > 512
        })
    )

    @Volatile var rejectedDuplicateCount: Int = 0
        private set

    fun hostRoom(hostName: String, kind: ExtraGameKind, initialPayload: String = "", bindHost: String? = null): Boolean {
        stopAll()
        isHost = true
        rejectedDuplicateCount = 0
        processedActionIds.clear()
        seatByToken.clear()
        playerById.clear()

        val id = UUID.randomUUID().toString().take(8)
        val tok = UUID.randomUUID().toString().take(12)
        localPlayerId = id
        localToken = tok
        localSeat = 0
        val ip = bindHost ?: MultiplayerConstants.detectLocalIpv4() ?: "127.0.0.1"
        localHostIp = ip
        roomCode = makeRoomCode(ip)
        val sessionId = UUID.randomUUID().toString().take(8)
        stateVersionGen.set(1L)

        val hostPlayer = ExtraLobbyPlayer(id = id, name = hostName.ifBlank { "Host" }, seat = 0, isHost = true, isReady = true, isConnected = true)
        playerById[id] = hostPlayer
        seatByToken[tok] = 0

        return try {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(tcpPort))
            serverSocket = srv

            val state = ExtraRoomState(
                sessionId = sessionId,
                roomCode = roomCode,
                kind = kind,
                stateVersion = 1L,
                matchStarted = false,
                matchOver = false,
                winnerLabel = "",
                players = listOf(hostPlayer),
                gamePayload = initialPayload
            )
            roomState = state
            connectionStatus = ConnectionStatus.HOSTING
            statusMessage = "Room $roomCode ($ip)"
            onStateUpdated?.invoke(state)

            startAcceptLoop(srv)
            startBeaconLoop()
            startHostHeartbeat()
            true
        } catch (e: Exception) {
            isHost = false
            connectionStatus = ConnectionStatus.ERROR
            statusMessage = "Host error: ${e.message ?: "port busy"}"
            false
        }
    }

    fun startHostMatch(initialPayload: String) {
        if (!isHost) return
        val cur = roomState ?: return
        val next = cur.copy(
            stateVersion = stateVersionGen.incrementAndGet(),
            matchStarted = true,
            matchOver = false,
            winnerLabel = "",
            players = sortedPlayers(),
            gamePayload = initialPayload
        )
        roomState = next
        onStateUpdated?.invoke(next)
        broadcastState(next)
    }

    fun hostPushState(newPayload: String, winnerLabel: String = "") {
        if (!isHost) return
        val cur = roomState ?: return
        val next = cur.copy(
            stateVersion = stateVersionGen.incrementAndGet(),
            matchOver = winnerLabel.isNotEmpty(),
            winnerLabel = winnerLabel,
            players = sortedPlayers(),
            gamePayload = newPayload
        )
        roomState = next
        onStateUpdated?.invoke(next)
        broadcastState(next)
    }

    fun submitLocalAction(actionPayload: String, explicitActionId: String? = null): Boolean {
        val actionId = explicitActionId ?: "${localPlayerId}-${actionIdGen.incrementAndGet()}"
        return if (isHost) {
            processAuthoritativeAction(localPlayerId, localSeat, actionId, actionPayload)
        } else {
            sendToHost("ACT|${WireCodec.esc(localPlayerId)}|${WireCodec.esc(actionId)}|${WireCodec.esc(actionPayload)}")
            true
        }
    }

    fun setLocalReady(ready: Boolean) {
        if (isHost) {
            playerById[localPlayerId]?.let { playerById[localPlayerId] = it.copy(isReady = ready) }
            pushLobbyState()
        } else {
            sendToHost("READY|${WireCodec.esc(localPlayerId)}|${if (ready) "1" else "0"}")
        }
    }

    fun startDiscovery() {
        if (isHost) return
        discoveryJob?.cancel()
        discoveredMap.clear()
        discoveredRooms = emptyList()
        connectionStatus = ConnectionStatus.DISCOVERING
        statusMessage = "Scanning local Wi-Fi / Hotspot..."
        discoveryJob = scope.launch {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 900
                    bind(InetSocketAddress(discoveryPort))
                }
                udpSocket = ds
                val buf = ByteArray(1024)
                while (isActive && !isHost) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        ds.receive(pkt)
                        val line = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        decodeBeacon(line)?.let { b ->
                            val ip = if (b.hostIp == "127.0.0.1" || b.hostIp.isBlank()) {
                                pkt.address.hostAddress ?: b.hostIp
                            } else b.hostIp
                            discoveredMap[b.sessionId] = b.copy(hostIp = ip, lastSeenMs = System.currentTimeMillis())
                        }
                    } catch (_: SocketTimeoutException) {}
                    val now = System.currentTimeMillis()
                    discoveredMap.entries.removeIf { now - it.value.lastSeenMs > 6500L }
                    discoveredRooms = discoveredMap.values.toList().sortedBy { it.roomCode }
                }
            } catch (_: Exception) {
                if (isActive) statusMessage = "Enter Host IP or Room Code (BG-XXXX)"
            } finally {
                runCatching { ds?.close() }
            }
        }
    }

    fun connectToHost(
        hostInput: String,
        playerName: String,
        portOverride: Int = tcpPort,
        reconnectTokenOverride: String? = null
    ) {
        val resolved = resolveHostIp(hostInput)
        if (resolved == null) {
            connectionStatus = ConnectionStatus.ERROR
            statusMessage = "Invalid IP or Room Code (e.g. 192.168.43.1 or BG-2B01)"
            return
        }
        stopDiscoveryOnly()
        isHost = false
        lastJoinTargetIp = resolved
        lastJoinName = playerName.ifBlank { "Player" }
        lastJoinPort = portOverride
        if (reconnectTokenOverride != null) localToken = reconnectTokenOverride

        connectionStatus = ConnectionStatus.CONNECTING
        statusMessage = "Connecting to $resolved:$portOverride..."
        clientReadJob?.cancel()
        clientReadJob = scope.launch {
            var attempts = 0
            while (isActive && attempts < 4) {
                attempts++
                try {
                    val sock = Socket()
                    sock.tcpNoDelay = true
                    sock.connect(InetSocketAddress(resolved, portOverride), 3500)
                    clientSocket = sock
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    clientWriter = writer

                    writer.write("JOIN|${WireCodec.esc(localPlayerId)}|${WireCodec.esc(localToken)}|${WireCodec.esc(lastJoinName)}")
                    writer.newLine()
                    writer.flush()

                    attempts = 0
                    connectionStatus = ConnectionStatus.CONNECTED
                    statusMessage = "Connected to $resolved"
                    startClientHeartbeat()

                    while (isActive) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith("WELCOME|") -> {
                                val p = line.split('|')
                                if (p.size >= 3) {
                                    localPlayerId = WireCodec.unesc(p[1])
                                    localSeat = p[2].toIntOrNull() ?: localSeat
                                }
                            }
                            line.startsWith("STATE|") -> {
                                decodeState(line)?.let { st ->
                                    val curVer = roomState?.stateVersion ?: 0L
                                    // Reject stale/out-of-order snapshots (except fresh session ID)
                                    if (roomState?.sessionId != st.sessionId || st.stateVersion >= curVer) {
                                        roomCode = st.roomCode
                                        roomState = st
                                        lastRejectReason = ""
                                        onStateUpdated?.invoke(st)
                                    }
                                }
                            }
                            line.startsWith("REJECT|") -> {
                                lastRejectReason = WireCodec.unesc(line.removePrefix("REJECT|"))
                            }
                            line.startsWith("FULL") -> {
                                connectionStatus = ConnectionStatus.ERROR
                                statusMessage = "Room is full (4/4)"
                                runCatching { sock.close() }
                                return@launch
                            }
                            line.startsWith("HOST_BYE") -> {
                                connectionStatus = ConnectionStatus.HOST_LEFT
                                statusMessage = "Host closed room."
                                runCatching { sock.close() }
                                return@launch
                            }
                            line.startsWith("PONG") -> { /* heartbeat ok */ }
                        }
                    }
                    if (isActive && connectionStatus == ConnectionStatus.CONNECTED) {
                        connectionStatus = ConnectionStatus.RECONNECTING
                        statusMessage = "Connection lost — reconnecting..."
                        delay(800L)
                    } else {
                        break
                    }
                } catch (e: Exception) {
                    if (!isActive) break
                    if (attempts >= 4) {
                        connectionStatus = ConnectionStatus.ERROR
                        statusMessage = "Unable to connect: ${e.message ?: "unreachable"}"
                        break
                    } else {
                        connectionStatus = ConnectionStatus.RECONNECTING
                        statusMessage = "Reconnecting ($attempts/4)..."
                        delay(800L)
                    }
                }
            }
            if (isActive && connectionStatus == ConnectionStatus.RECONNECTING) {
                connectionStatus = ConnectionStatus.DISCONNECTED
                statusMessage = "Disconnected from host."
            }
        }
    }

    fun triggerManualReconnect() {
        val ip = lastJoinTargetIp ?: return
        if (!isHost) connectToHost(ip, lastJoinName, lastJoinPort, localToken)
    }

    private fun processAuthoritativeAction(playerId: String, seat: Int, actionId: String, actionPayload: String): Boolean {
        if (!isHost) return false
        if (!processedActionIds.add(actionId)) {
            rejectedDuplicateCount++
            return false
        }
        val validator = hostActionValidator ?: return false
        val result = validator(playerId, seat, actionPayload) ?: return false
        val (newPayload, winnerLabel) = result
        hostPushState(newPayload, winnerLabel)
        return true
    }

    private fun startAcceptLoop(srv: ServerSocket) {
        acceptJob = scope.launch {
            while (isActive && !srv.isClosed) {
                try {
                    val sock = srv.accept()
                    sock.tcpNoDelay = true
                    handlePeer(sock)
                } catch (_: Exception) {
                    if (srv.isClosed) break
                }
            }
        }
    }

    private fun handlePeer(sock: Socket) {
        scope.launch {
            var assignedId: String? = null
            var assignedSeat = -1
            try {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                val joinLine = reader.readLine() ?: return@launch
                val jp = joinLine.split('|')
                if (jp.size < 4 || jp[0] != "JOIN") return@launch
                val reqId = WireCodec.unesc(jp[1]).ifBlank { UUID.randomUUID().toString().take(8) }
                val token = WireCodec.unesc(jp[2]).ifBlank { UUID.randomUUID().toString().take(12) }
                val name = WireCodec.unesc(jp[3]).ifBlank { "Player" }

                // Check seat reclaim by reconnect token first!
                val reclaimedSeat = seatByToken[token]
                val seat = if (reclaimedSeat != null) {
                    reclaimedSeat
                } else {
                    val usedSeats = playerById.values.map { it.seat }.toSet()
                    (0 until MAX_SEATS).firstOrNull { it !in usedSeats } ?: -1
                }
                if (seat < 0) {
                    writer.write("FULL"); writer.newLine(); writer.flush()
                    sock.close()
                    return@launch
                }

                // Remove old disconnected entry on the same seat if reclaimed by token
                playerById.entries.removeIf { it.value.seat == seat && it.key != reqId }
                assignedId = reqId
                assignedSeat = seat
                seatByToken[token] = seat
                val lobbyPlayer = ExtraLobbyPlayer(
                    id = reqId,
                    name = name,
                    seat = seat,
                    isHost = false,
                    isReady = roomState?.matchStarted == true,
                    isConnected = true
                )
                playerById[reqId] = lobbyPlayer
                val sess = PeerSession(reqId, token, seat, sock, writer)
                peerByPlayerId[reqId] = sess

                synchronized(writer) {
                    writer.write("WELCOME|${WireCodec.esc(reqId)}|$seat")
                    writer.newLine()
                    writer.flush()
                }
                pushLobbyState()

                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    sess.lastSeenMs = System.currentTimeMillis()
                    when {
                        line.startsWith("PING") -> {
                            synchronized(writer) { writer.write("PONG"); writer.newLine(); writer.flush() }
                        }
                        line.startsWith("READY|") -> {
                            val p = line.split('|')
                            if (p.size >= 3) {
                                val pid = WireCodec.unesc(p[1])
                                playerById[pid]?.let { playerById[pid] = it.copy(isReady = p[2] == "1") }
                                pushLobbyState()
                            }
                        }
                        line.startsWith("ACT|") -> {
                            val p = line.split('|')
                            if (p.size >= 4) {
                                val pid = WireCodec.unesc(p[1])
                                val actId = WireCodec.unesc(p[2])
                                val payload = WireCodec.unesc(p[3])
                                val ok = processAuthoritativeAction(pid, assignedSeat, actId, payload)
                                if (!ok) {
                                    synchronized(writer) {
                                        writer.write("REJECT|Illegal or duplicate move")
                                        writer.newLine()
                                        writer.flush()
                                    }
                                }
                            }
                        }
                        line.startsWith("LEAVE") -> break
                    }
                }
            } catch (_: Exception) {
            } finally {
                assignedId?.let { pid ->
                    peerByPlayerId.remove(pid)
                    playerById[pid]?.let { old ->
                        if (roomState?.matchStarted == true) {
                            playerById[pid] = old.copy(isConnected = false)
                        } else {
                            playerById.remove(pid)
                        }
                    }
                    pushLobbyState()
                }
                runCatching { sock.close() }
            }
        }
    }

    private fun sortedPlayers(): List<ExtraLobbyPlayer> = playerById.values.toList().sortedBy { it.seat }

    private fun pushLobbyState() {
        val cur = roomState ?: return
        val next = cur.copy(stateVersion = stateVersionGen.incrementAndGet(), players = sortedPlayers())
        roomState = next
        onStateUpdated?.invoke(next)
        broadcastState(next)
    }

    private fun broadcastState(state: ExtraRoomState) {
        val encoded = encodeState(state)
        peerByPlayerId.values.forEach { sess ->
            scope.launch {
                runCatching {
                    synchronized(sess.writer) {
                        sess.writer.write(encoded)
                        sess.writer.newLine()
                        sess.writer.flush()
                    }
                }
            }
        }
    }

    private fun sendToHost(line: String) {
        val w = clientWriter ?: return
        scope.launch {
            runCatching {
                synchronized(w) {
                    w.write(line)
                    w.newLine()
                    w.flush()
                }
            }
        }
    }

    private fun encodeState(s: ExtraRoomState): String = listOf(
        "STATE",
        WireCodec.esc(s.sessionId),
        WireCodec.esc(s.roomCode),
        s.kind.name,
        s.stateVersion.toString(),
        if (s.matchStarted) "1" else "0",
        if (s.matchOver) "1" else "0",
        WireCodec.esc(s.winnerLabel),
        encodePlayers(s.players),
        WireCodec.esc(s.gamePayload)
    ).joinToString("|")

    private fun decodeState(line: String): ExtraRoomState? {
        val p = line.split('|')
        if (p.size < 10 || p[0] != "STATE") return null
        return runCatching {
            ExtraRoomState(
                sessionId = WireCodec.unesc(p[1]),
                roomCode = WireCodec.unesc(p[2]),
                kind = ExtraGameKind.valueOf(p[3]),
                stateVersion = p[4].toLong(),
                matchStarted = p[5] == "1",
                matchOver = p[6] == "1",
                winnerLabel = WireCodec.unesc(p[7]),
                players = decodePlayers(p[8]),
                gamePayload = WireCodec.unesc(p[9])
            )
        }.getOrNull()
    }

    private fun encodeBeacon(b: ExtraRoomBeacon): String = listOf(
        "BG_BEACON",
        WireCodec.esc(b.roomCode),
        WireCodec.esc(b.hostName),
        WireCodec.esc(b.hostIp),
        b.port.toString(),
        b.kind.name,
        b.playerCount.toString(),
        b.maxPlayers.toString(),
        WireCodec.esc(b.sessionId)
    ).joinToString("|")

    private fun decodeBeacon(line: String): ExtraRoomBeacon? {
        val p = line.trim().split('|')
        if (p.size < 9 || p[0] != "BG_BEACON") return null
        return runCatching {
            ExtraRoomBeacon(
                roomCode = WireCodec.unesc(p[1]),
                hostName = WireCodec.unesc(p[2]),
                hostIp = WireCodec.unesc(p[3]),
                port = p[4].toInt(),
                kind = ExtraGameKind.valueOf(p[5]),
                playerCount = p[6].toInt(),
                maxPlayers = p[7].toInt(),
                sessionId = WireCodec.unesc(p[8])
            )
        }.getOrNull()
    }

    private fun startBeaconLoop() {
        beaconJob = scope.launch {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket().apply { broadcast = true }
                val targetGlobal = InetAddress.getByName("255.255.255.255")
                val bcastSubnet = runCatching { InetAddress.getByName(MultiplayerConstants.detectBroadcastAddress(localHostIp)) }.getOrNull()
                while (isActive && isHost) {
                    val cur = roomState
                    if (cur != null && !cur.matchStarted) {
                        val b = ExtraRoomBeacon(
                            roomCode = cur.roomCode,
                            hostName = cur.players.firstOrNull { it.isHost }?.name ?: "Host",
                            hostIp = localHostIp,
                            port = tcpPort,
                            kind = cur.kind,
                            playerCount = playerById.size,
                            maxPlayers = if (cur.kind == ExtraGameKind.CHESS) 4 else MAX_SEATS,
                            sessionId = cur.sessionId
                        )
                        val bytes = encodeBeacon(b).toByteArray(Charsets.UTF_8)
                        runCatching { ds.send(DatagramPacket(bytes, bytes.size, targetGlobal, discoveryPort)) }
                        if (bcastSubnet != null) {
                            runCatching { ds.send(DatagramPacket(bytes, bytes.size, bcastSubnet, discoveryPort)) }
                        }
                    }
                    delay(1200L)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { ds?.close() }
            }
        }
    }

    private fun startHostHeartbeat() {
        heartbeatJob = scope.launch {
            while (isActive && isHost) {
                delay(HEARTBEAT_MS)
                val now = System.currentTimeMillis()
                peerByPlayerId.entries.forEach { (pid, sess) ->
                    if (now - sess.lastSeenMs > DISCONNECT_TIMEOUT_MS) {
                        runCatching { sess.socket.close() }
                        peerByPlayerId.remove(pid)
                        playerById[pid]?.let { old -> playerById[pid] = old.copy(isConnected = false) }
                        pushLobbyState()
                    }
                }
            }
        }
    }

    private fun startClientHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !isHost && connectionStatus == ConnectionStatus.CONNECTED) {
                delay(HEARTBEAT_MS)
                sendToHost("PING")
            }
        }
    }

    private fun stopDiscoveryOnly() {
        discoveryJob?.cancel()
        discoveryJob = null
        runCatching { udpSocket?.close() }
        udpSocket = null
    }

    fun leaveRoom() {
        if (isHost) {
            peerByPlayerId.values.forEach { sess ->
                runCatching {
                    synchronized(sess.writer) { sess.writer.write("HOST_BYE"); sess.writer.newLine(); sess.writer.flush() }
                    sess.socket.close()
                }
            }
        } else {
            runCatching {
                clientWriter?.let { w -> synchronized(w) { w.write("LEAVE"); w.newLine(); w.flush() } }
            }
        }
        stopAll()
    }

    fun stopAll() {
        beaconJob?.cancel()
        acceptJob?.cancel()
        heartbeatJob?.cancel()
        clientReadJob?.cancel()
        stopDiscoveryOnly()
        peerByPlayerId.values.forEach { runCatching { it.socket.close() } }
        peerByPlayerId.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        isHost = false
        localSeat = -1
        connectionStatus = ConnectionStatus.IDLE
        statusMessage = ""
        roomState = null
    }

    fun release() {
        leaveRoom()
        scope.cancel()
    }
}
