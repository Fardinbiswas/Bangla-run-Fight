package com.example.friendsfight.multiplayer

import com.example.friendsfight.game.ArenaTheme
import com.example.friendsfight.game.CityType
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

enum class MultiplayerMode(val displayName: String, val subtitle: String) {
    RUN_RACE("RUN RACE", "2–4 friends race on Dhaka, Padma Bridge, Rajbari & Village"),
    FRIENDS_FIGHT("FRIENDS FIGHT", "1v1, 1v2, 2v2 or 4P free-for-all in existing arenas"),
    COOP_BATTLE("TEAM UP VS ENEMIES", "Co-op against AI humans, aliens, creatures & bosses")
}

enum class RunMatchType(val displayName: String, val subtitle: String) {
    CLASSIC_RACE("Classic Race", "First to 1500m wins"),
    ENDLESS_RACE("Endless Race", "Run furthest before crashing"),
    SURVIVAL("Survival", "Last runner standing wins"),
    TEAM_RUN("Team Run", "2v2 combined distance & coins")
}

enum class FightMatchType(val displayName: String, val subtitle: String, val isTeamBased: Boolean) {
    PVP_1V1("1v1", "Classic duel", false),
    ONE_V_TWO("1v2", "One vs Two team battle", true),
    TWO_V_TWO("2v2", "Two vs Two squad battle", true),
    FREE_FOR_ALL("Free For All", "Every fighter for themselves", false),
    COOP_BATTLE("Co-op", "Squad vs AI waves & Boss", true)
}

enum class ConnectionStatus {
    IDLE,
    HOSTING,
    DISCOVERING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED,
    HOST_LEFT,
    ERROR
}

data class RoomBeacon(
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val mode: MultiplayerMode,
    val city: CityType,
    val arena: ArenaTheme,
    val sessionId: String,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class LobbyPlayer(
    val id: String,
    val name: String,
    val characterId: String,
    val weaponId: String? = null,
    val weaponLevel: Int = 0,
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val isConnected: Boolean = true,
    val teamId: Int = 0
)

data class RacePlayerNetState(
    val id: String,
    val name: String,
    val characterId: String,
    val lanePos: Float = 1f,
    val playerY: Float = 0f,
    val distanceMeters: Float = 0f,
    val score: Int = 0,
    val coins: Int = 0,
    val eliminated: Boolean = false,
    val finished: Boolean = false
)

data class CombatFighterNetState(
    val id: String,
    val name: String,
    val characterId: String,
    val weaponId: String? = null,
    val weaponLevel: Int = 0,
    val isAi: Boolean = false,
    val isBoss: Boolean = false,
    val x: Float = 500f,
    val y: Float = 0f,
    val hp: Float = 300f,
    val maxHp: Float = 300f,
    val energy: Float = 0f,
    val maxEnergy: Float = 100f,
    val stateName: String = "IDLE",
    val facingRight: Boolean = true,
    val actionTimer: Int = 0,
    val alive: Boolean = true,
    val speciesName: String = "HUMAN",
    val archetypeName: String = "STREET_FIGHTER",
    val primaryColorArgb: Int = 0xFF1976D2.toInt(),
    val secondaryColorArgb: Int = 0xFF212121.toInt(),
    val accentColorArgb: Int = 0xFFFFD700.toInt(),
    val teamId: Int = 0
)

data class RoomSnapshot(
    val sessionId: String,
    val roomCode: String,
    val hostName: String,
    val mode: MultiplayerMode,
    val city: CityType,
    val arena: ArenaTheme,
    val matchStarted: Boolean = false,
    val matchOver: Boolean = false,
    val winnerLabel: String = "",
    val roundTimer: Int = 99,
    val bossPhase: Int = 1,
    val coopWave: Int = 1,
    val rewardCoins: Int = 0,
    val players: List<LobbyPlayer> = emptyList(),
    val raceStates: List<RacePlayerNetState> = emptyList(),
    val combatStates: List<CombatFighterNetState> = emptyList(),
    val runMatchType: RunMatchType = RunMatchType.CLASSIC_RACE,
    val fightMatchType: FightMatchType = FightMatchType.FREE_FOR_ALL,
    val worldSeed: Long = 0L,
    val countdownSec: Int = 0,
    val weatherName: String = "CLEAR",
    val timeOfDayName: String = "DAY",
    val rematchCount: Int = 0
)

object MultiplayerConstants {
    const val DISCOVERY_PORT = 45455
    const val TCP_PORT = 45456
    const val MAX_PLAYERS = 4
    const val PROTOCOL_VERSION = 1
    const val HEARTBEAT_INTERVAL_MS = 1500L
    const val DISCONNECT_TIMEOUT_MS = 6500L
    const val RACE_TARGET_METERS = 1500f

    fun newId(): String = UUID.randomUUID().toString().take(8)

    fun makeRoomCode(hostIp: String): String {
        val parts = hostIp.split('.')
        return if (parts.size == 4) {
            val o2 = parts[2].toIntOrNull()?.coerceIn(0, 255) ?: 0
            val o3 = parts[3].toIntOrNull()?.coerceIn(0, 255) ?: 0
            "BR-%02X%02X".format(o2, o3)
        } else {
            "BR-0001"
        }
    }

    /**
     * Resolves a manual room code (BR-XXXX) using the local device's subnet prefix,
     * or returns the trimmed IPv4 address directly.
     */
    fun resolveHostAddress(input: String, localIp: String? = detectLocalIpv4()): String? {
        val clean = input.trim().uppercase()
        if (clean.isEmpty()) return null
        val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        if (ipv4Regex.matches(clean)) return clean
        val hexPart = clean.removePrefix("BR-").removePrefix("BR")
        if (hexPart.length == 4 && hexPart.all { it in "0123456789ABCDEF" }) {
            val o2 = hexPart.substring(0, 2).toInt(16)
            val o3 = hexPart.substring(2, 4).toInt(16)
            val prefix = localIp?.split('.')?.take(2)?.joinToString(".") ?: "192.168"
            return "$prefix.$o2.$o3"
        }
        return null
    }

    fun detectLocalIpv4(): String? {
        return try {
            val candidates = mutableListOf<Pair<Int, String>>()
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val n = iface.name.lowercase()
                val prio = when {
                    n.startsWith("ap") || n.startsWith("swlan") || n.contains("softap") -> 0 // Hotspot host
                    n.startsWith("wlan") || n.startsWith("wifi") -> 1
                    n.startsWith("eth") || n.startsWith("rndis") -> 2
                    else -> 5
                }
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        candidates.add(prio to (addr.hostAddress ?: continue))
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        } catch (_: Exception) {
            null
        }
    }

    fun detectBroadcastAddress(localIp: String?): String {
        val parts = localIp?.split('.')
        return if (parts != null && parts.size == 4) {
            "${parts[0]}.${parts[1]}.${parts[2]}.255"
        } else {
            "255.255.255.255"
        }
    }
}

/**
 * Dependency-free escaping line codec so networking is fast, compact,
 * and unit-testable on standard JVM without Robolectric.
 */
object WireCodec {
    fun esc(s: String): String = s
        .replace("\\", "\\\\")
        .replace("|", "\\p")
        .replace(";", "\\s")
        .replace(",", "\\c")
        .replace("\n", "\\n")
        .replace("\r", "")

    fun unesc(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> sb.append('\\')
                    'p' -> sb.append('|')
                    's' -> sb.append(';')
                    'c' -> sb.append(',')
                    'n' -> sb.append('\n')
                    else -> sb.append(s[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    fun encodeBeacon(b: RoomBeacon): String = listOf(
        "BEACON",
        MultiplayerConstants.PROTOCOL_VERSION.toString(),
        esc(b.roomCode),
        esc(b.hostName),
        esc(b.hostIp),
        b.port.toString(),
        b.playerCount.toString(),
        b.maxPlayers.toString(),
        b.mode.name,
        b.city.name,
        b.arena.name,
        esc(b.sessionId)
    ).joinToString("|")

    fun decodeBeacon(line: String): RoomBeacon? {
        val p = line.trim().split('|')
        if (p.size < 12 || p[0] != "BEACON") return null
        return try {
            RoomBeacon(
                roomCode = unesc(p[2]),
                hostName = unesc(p[3]),
                hostIp = unesc(p[4]),
                port = p[5].toInt(),
                playerCount = p[6].toInt(),
                maxPlayers = p[7].toInt(),
                mode = MultiplayerMode.valueOf(p[8]),
                city = CityType.valueOf(p[9]),
                arena = ArenaTheme.valueOf(p[10]),
                sessionId = unesc(p[11])
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodePlayer(pl: LobbyPlayer): String = listOf(
        esc(pl.id), esc(pl.name), esc(pl.characterId),
        esc(pl.weaponId ?: ""), pl.weaponLevel.toString(),
        if (pl.isHost) "1" else "0",
        if (pl.isReady) "1" else "0",
        if (pl.isConnected) "1" else "0",
        pl.teamId.toString()
    ).joinToString(",")

    fun decodePlayer(s: String): LobbyPlayer? {
        val f = s.split(',')
        if (f.size < 8) return null
        return try {
            val wId = unesc(f[3]).ifEmpty { null }
            LobbyPlayer(
                id = unesc(f[0]),
                name = unesc(f[1]),
                characterId = unesc(f[2]),
                weaponId = wId,
                weaponLevel = f[4].toInt(),
                isHost = f[5] == "1",
                isReady = f[6] == "1",
                isConnected = f[7] == "1",
                teamId = f.getOrNull(8)?.toIntOrNull() ?: 0
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeRaceState(r: RacePlayerNetState): String = listOf(
        esc(r.id), esc(r.name), esc(r.characterId),
        "%.2f".format(java.util.Locale.US, r.lanePos),
        "%.2f".format(java.util.Locale.US, r.playerY),
        "%.1f".format(java.util.Locale.US, r.distanceMeters),
        r.score.toString(),
        r.coins.toString(),
        if (r.eliminated) "1" else "0",
        if (r.finished) "1" else "0"
    ).joinToString(",")

    fun decodeRaceState(s: String): RacePlayerNetState? {
        val f = s.split(',')
        if (f.size < 10) return null
        return try {
            RacePlayerNetState(
                id = unesc(f[0]), name = unesc(f[1]), characterId = unesc(f[2]),
                lanePos = f[3].toFloat(), playerY = f[4].toFloat(), distanceMeters = f[5].toFloat(),
                score = f[6].toInt(), coins = f[7].toInt(),
                eliminated = f[8] == "1", finished = f[9] == "1"
            )
        } catch (_: Exception) { null }
    }

    fun encodeCombatState(c: CombatFighterNetState): String = listOf(
        esc(c.id), esc(c.name), esc(c.characterId), esc(c.weaponId ?: ""), c.weaponLevel.toString(),
        if (c.isAi) "1" else "0", if (c.isBoss) "1" else "0",
        "%.1f".format(java.util.Locale.US, c.x), "%.1f".format(java.util.Locale.US, c.y),
        "%.1f".format(java.util.Locale.US, c.hp), "%.1f".format(java.util.Locale.US, c.maxHp),
        "%.1f".format(java.util.Locale.US, c.energy), "%.1f".format(java.util.Locale.US, c.maxEnergy),
        c.stateName, if (c.facingRight) "1" else "0", c.actionTimer.toString(),
        if (c.alive) "1" else "0", c.speciesName, c.archetypeName,
        c.primaryColorArgb.toString(), c.secondaryColorArgb.toString(), c.accentColorArgb.toString(),
        c.teamId.toString()
    ).joinToString(",")

    fun decodeCombatState(s: String): CombatFighterNetState? {
        val f = s.split(',')
        if (f.size < 22) return null
        return try {
            CombatFighterNetState(
                id = unesc(f[0]), name = unesc(f[1]), characterId = unesc(f[2]),
                weaponId = unesc(f[3]).ifEmpty { null }, weaponLevel = f[4].toInt(),
                isAi = f[5] == "1", isBoss = f[6] == "1",
                x = f[7].toFloat(), y = f[8].toFloat(),
                hp = f[9].toFloat(), maxHp = f[10].toFloat(),
                energy = f[11].toFloat(), maxEnergy = f[12].toFloat(),
                stateName = f[13], facingRight = f[14] == "1", actionTimer = f[15].toInt(),
                alive = f[16] == "1", speciesName = f[17], archetypeName = f[18],
                primaryColorArgb = f[19].toInt(), secondaryColorArgb = f[20].toInt(), accentColorArgb = f[21].toInt(),
                teamId = f.getOrNull(22)?.toIntOrNull() ?: 0
            )
        } catch (_: Exception) { null }
    }

    fun encodeSnapshot(snap: RoomSnapshot): String {
        val playersStr = snap.players.joinToString(";") { encodePlayer(it) }
        val raceStr = snap.raceStates.joinToString(";") { encodeRaceState(it) }
        val combatStr = snap.combatStates.joinToString(";") { encodeCombatState(it) }
        return listOf(
            "SNAP",
            esc(snap.sessionId),
            esc(snap.roomCode),
            esc(snap.hostName),
            snap.mode.name,
            snap.city.name,
            snap.arena.name,
            if (snap.matchStarted) "1" else "0",
            if (snap.matchOver) "1" else "0",
            esc(snap.winnerLabel),
            snap.roundTimer.toString(),
            snap.bossPhase.toString(),
            snap.coopWave.toString(),
            snap.rewardCoins.toString(),
            playersStr,
            raceStr,
            combatStr,
            snap.runMatchType.name,
            snap.fightMatchType.name,
            snap.worldSeed.toString(),
            snap.countdownSec.toString(),
            esc(snap.weatherName),
            esc(snap.timeOfDayName),
            snap.rematchCount.toString()
        ).joinToString("|")
    }

    fun decodeSnapshot(line: String): RoomSnapshot? {
        val p = line.trim().split('|')
        if (p.size < 17 || p[0] != "SNAP") return null
        return try {
            val mode = MultiplayerMode.valueOf(p[4])
            val players = if (p[14].isEmpty()) emptyList() else p[14].split(';').mapNotNull { decodePlayer(it) }
            val races = if (p[15].isEmpty()) emptyList() else p[15].split(';').mapNotNull { decodeRaceState(it) }
            val combats = if (p[16].isEmpty()) emptyList() else p[16].split(';').mapNotNull { decodeCombatState(it) }
            val runType = p.getOrNull(17)?.let { runCatching { RunMatchType.valueOf(it) }.getOrNull() } ?: RunMatchType.CLASSIC_RACE
            val defaultFight = if (mode == MultiplayerMode.COOP_BATTLE) FightMatchType.COOP_BATTLE else FightMatchType.FREE_FOR_ALL
            val fightType = p.getOrNull(18)?.let { runCatching { FightMatchType.valueOf(it) }.getOrNull() } ?: defaultFight
            RoomSnapshot(
                sessionId = unesc(p[1]),
                roomCode = unesc(p[2]),
                hostName = unesc(p[3]),
                mode = mode,
                city = CityType.valueOf(p[5]),
                arena = ArenaTheme.valueOf(p[6]),
                matchStarted = p[7] == "1",
                matchOver = p[8] == "1",
                winnerLabel = unesc(p[9]),
                roundTimer = p[10].toInt(),
                bossPhase = p[11].toInt(),
                coopWave = p[12].toInt(),
                rewardCoins = p[13].toInt(),
                players = players,
                raceStates = races,
                combatStates = combats,
                runMatchType = runType,
                fightMatchType = fightType,
                worldSeed = p.getOrNull(19)?.toLongOrNull() ?: 0L,
                countdownSec = p.getOrNull(20)?.toIntOrNull() ?: 0,
                weatherName = p.getOrNull(21)?.let { unesc(it) }?.ifEmpty { "CLEAR" } ?: "CLEAR",
                timeOfDayName = p.getOrNull(22)?.let { unesc(it) }?.ifEmpty { "DAY" } ?: "DAY",
                rematchCount = p.getOrNull(23)?.toIntOrNull() ?: 0
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Lightweight SFX event packet so Hotspot / LAN multiplayer devices hear
     * combat and race sound effects without streaming raw audio.
     */
    fun encodeSfx(senderId: String, effectKey: String): String =
        listOf("SFX", esc(senderId), esc(effectKey)).joinToString("|")

    fun decodeSfx(line: String): Pair<String, String>? {
        val p = line.trim().split('|')
        if (p.size < 3 || p[0] != "SFX") return null
        val sender = unesc(p[1])
        val key = unesc(p[2])
        if (sender.isEmpty() || key.isEmpty()) return null
        return sender to key
    }
}
