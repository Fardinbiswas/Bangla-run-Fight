package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.*

@Composable
fun FriendsPlayLobbyScreen(
    mpManager: LanMultiplayerManager,
    onMatchStart: (RoomSnapshot) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val statsRepo = remember { PlayerStatsRepository(context) }
    val weaponRepo = remember { WeaponRepository(context) }
    val levelRepo = remember { LevelRepository(context) }

    val availableChars = remember {
        val unlockedIds = levelRepo.getUnlockedBonusCharacterIds()
        getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes.filter { it.id in unlockedIds }
    }

    var localName by remember { mutableStateOf(statsRepo.getPlayerName() ?: "Player") }
    var selectedCharId by remember { mutableStateOf(statsRepo.getSelectedCharacterId()) }
    var isReady by remember { mutableStateOf(false) }
    var manualAddress by remember { mutableStateOf("") }
    var subView by remember { mutableStateOf("ROOT") } // ROOT, HOST, JOIN

    val equippedWeaponId = remember { weaponRepo.getEquippedWeaponId() }
    val equippedWeaponLevel = remember { weaponRepo.getEquippedWeaponLevel() }
    val previewHero = remember(selectedCharId, equippedWeaponId, equippedWeaponLevel) {
        (availableChars.find { it.id == selectedCharId } ?: availableChars.first()).copy(
            equippedWeaponId = equippedWeaponId,
            equippedWeaponLevel = equippedWeaponLevel
        )
    }

    val snapshot = mpManager.currentSnapshot

    // React when match starts on host or client
    LaunchedEffect(snapshot?.matchStarted, snapshot?.sessionId) {
        if (snapshot?.matchStarted == true) {
            onMatchStart(snapshot)
        }
    }

    // Move to LOBBY panel once connected or hosting
    LaunchedEffect(mpManager.connectionStatus) {
        if (mpManager.connectionStatus == ConnectionStatus.HOSTING || mpManager.connectionStatus == ConnectionStatus.CONNECTED) {
            subView = "LOBBY"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0D1E), Color(0xFF17274D), Color(0xFF101528))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = {
                            if (subView == "LOBBY") {
                                mpManager.leaveRoom()
                                subView = "ROOT"
                            } else {
                                mpManager.stopAll()
                                onBack()
                            }
                        },
                        modifier = Modifier.size(40.dp).background(Color(0xFF1F4068), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "FRIENDS PLAY (OFFLINE LAN)",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "2–4 Players • Mobile Hotspot or Local Wi-Fi • No Internet Needed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF69F0AE)
                        )
                    }
                }
            }

            // Connection Status Banner
            if (mpManager.statusMessage.isNotEmpty()) {
                val bannerColor = when (mpManager.connectionStatus) {
                    ConnectionStatus.HOSTING, ConnectionStatus.CONNECTED -> Color(0xFF1B5E20)
                    ConnectionStatus.ERROR, ConnectionStatus.HOST_LEFT, ConnectionStatus.DISCONNECTED -> Color(0xFFB71C1C)
                    else -> Color(0xFF0F3460)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bannerColor.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFFFFD700)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${mpManager.connectionStatus.name}: ${mpManager.statusMessage}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (subView == "ROOT") {
                // Live 3D Character Preview
                Card(
                    modifier = Modifier.fillMaxWidth().height(175.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1326)),
                    border = BorderStroke(2.dp, previewHero.accentColor)
                ) {
                    CharacterPreviewGLView(
                        character = previewHero,
                        rotationDegrees = 18f,
                        animState = CharacterAnimState.IDLE,
                        isCombatStance = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Quick Hero Selector Strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableChars.forEach { c ->
                        val active = c.id == selectedCharId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) Color(0xFF2E7D32) else Color(0xFF141B36),
                            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Color(0xFFFFD700) else c.accentColor.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable {
                                selectedCharId = c.id
                                statsRepo.setSelectedCharacterId(c.id)
                            }
                        ) {
                            Text(
                                text = c.name,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Primary Entry Buttons: HOST GAME & CONNECT TO GAME
                Button(
                    onClick = {
                        val lp = LobbyPlayer(
                            id = MultiplayerConstants.newId(),
                            name = localName,
                            characterId = selectedCharId,
                            weaponId = equippedWeaponId,
                            weaponLevel = equippedWeaponLevel,
                            isHost = true,
                            isReady = true
                        )
                        if (mpManager.hostRoom(lp, MultiplayerMode.RUN_RACE, CityType.BANGLADESHI_VILLAGE, ArenaTheme.CITY_ARENA)) {
                            subView = "LOBBY"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                ) {
                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("HOST GAME", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text("Turn on Hotspot / Wi-Fi & invite 1–3 friends", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFD700))
                    }
                }

                Button(
                    onClick = {
                        subView = "JOIN"
                        mpManager.startDiscovery()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F3460)),
                    border = BorderStroke(2.dp, Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("CONNECT TO GAME", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text("Auto-discover local hosts or enter Room Code / IP", style = MaterialTheme.typography.labelSmall, color = Color(0xFF80D8FF))
                    }
                }
            } else if (subView == "JOIN") {
                Text("Available Local Rooms (UDP Auto-Discovery)", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold)
                if (mpManager.discoveredRooms.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF141B36),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Searching Hotspot / Wi-Fi... Ensure host tapped HOST GAME.",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    mpManager.discoveredRooms.forEach { beacon ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val lp = LobbyPlayer(
                                    id = MultiplayerConstants.newId(),
                                    name = localName,
                                    characterId = selectedCharId,
                                    weaponId = equippedWeaponId,
                                    weaponLevel = equippedWeaponLevel
                                )
                                mpManager.connectToHost(beacon.hostIp, lp, beacon.port)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF162447)),
                            border = BorderStroke(1.5.dp, Color(0xFF00E5FF))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${beacon.hostName} • ${beacon.roomCode}", color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("${beacon.mode.displayName} • ${beacon.hostIp} (${beacon.playerCount}/${beacon.maxPlayers})", color = Color(0xFF80D8FF), style = MaterialTheme.typography.labelSmall)
                                }
                                Text("JOIN", color = Color(0xFF69F0AE), fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                Text("Manual Join (Room Code or Local IPv4)", color = Color.White, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = manualAddress,
                    onValueChange = { manualAddress = it },
                    placeholder = { Text("e.g. 192.168.43.1 or BR-2B01", color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFFD700),
                        unfocusedBorderColor = Color.Gray
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val lp = LobbyPlayer(
                                id = MultiplayerConstants.newId(),
                                name = localName,
                                characterId = selectedCharId,
                                weaponId = equippedWeaponId,
                                weaponLevel = equippedWeaponLevel
                            )
                            mpManager.connectToHost(manualAddress, lp)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        modifier = Modifier.weight(1f)
                    ) { Text("CONNECT", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { mpManager.startDiscovery() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F4068))
                    ) { Text("RESCAN") }
                    Button(
                        onClick = { mpManager.stopAll(); subView = "ROOT" },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64))
                    ) { Text("BACK") }
                }
            } else if (subView == "LOBBY" && snapshot != null) {
                // Active Room Lobby
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF101B36),
                    border = BorderStroke(2.dp, Color(0xFFFFD700)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ROOM CODE: ${snapshot.roomCode}", color = Color(0xFFFFD700), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        if (mpManager.isHost) {
                            Text("Host IP: ${mpManager.localHostIp}  •  Port: ${mpManager.tcpPort}", color = Color(0xFF80D8FF), style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Players: ${snapshot.players.size} / ${MultiplayerConstants.MAX_PLAYERS}", color = Color(0xFF69F0AE), fontWeight = FontWeight.Bold)
                    }
                }

                // Game Mode Picker (Host editable, Client view-only)
                Text("Game Mode", color = Color.White, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    MultiplayerMode.entries.forEach { m ->
                        val active = snapshot.mode == m
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFFE94560) else Color(0xFF141B36),
                            border = BorderStroke(1.5.dp, if (active) Color(0xFFFFD700) else Color.Gray.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).clickable(enabled = mpManager.isHost) {
                                mpManager.updateHostLobbySettings(m, snapshot.city, snapshot.arena)
                            }
                        ) {
                            Text(
                                text = m.displayName,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }

                // Shared Map / Arena Selector (reuses existing upgraded maps!)
                if (snapshot.mode == MultiplayerMode.RUN_RACE) {
                    Text("Run Map (Existing Cities & Village)", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CityType.entries.forEach { city ->
                            val sel = snapshot.city == city
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) city.primaryColor else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    mpManager.updateHostLobbySettings(snapshot.mode, city, snapshot.arena)
                                }
                            ) {
                                Text(city.cityName, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                            }
                        }
                    }
                } else {
                    Text("Combat Arena (Existing 13 Arenas)", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArenaTheme.entries.forEach { arena ->
                            val sel = snapshot.arena == arena
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) Color(0xFFE94560) else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    mpManager.updateHostLobbySettings(snapshot.mode, snapshot.city, arena)
                                }
                            ) {
                                Text(arena.displayName, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                            }
                        }
                    }
                }

                // Connected Players List
                Text("Connected Players", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold)
                snapshot.players.forEach { p ->
                    val statusColor = when {
                        !p.isConnected -> Color(0xFFE53935)
                        p.isReady || p.isHost -> Color(0xFF69F0AE)
                        else -> Color(0xFFFFCA28)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF141B36),
                        border = BorderStroke(1.dp, statusColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${p.name} ${if (p.isHost) "(HOST)" else ""}",
                                    color = Color.White, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Hero: ${p.characterId.uppercase()}${if (p.weaponId != null) " • ${p.weaponId} Lv.${p.weaponLevel}" else ""}",
                                    color = Color.LightGray, style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(
                                text = when {
                                    !p.isConnected -> "DISCONNECTED"
                                    p.isHost -> "HOST READY"
                                    p.isReady -> "READY"
                                    else -> "WAITING"
                                },
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Actions: Ready / Start Game / Leave Room
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (mpManager.isHost) {
                        Button(
                            onClick = {
                                val startCombat = if (snapshot.mode == MultiplayerMode.RUN_RACE) emptyList() else {
                                    val eng = MultiplayerCombatEngine(snapshot.mode, snapshot.arena, snapshot.players)
                                    eng.exportNetStates()
                                }
                                mpManager.startHostMatch(startCombat)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text("START MATCH (${snapshot.players.size}P)", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Button(
                            onClick = {
                                isReady = !isReady
                                mpManager.updateLocalCharacter(selectedCharId, equippedWeaponId, equippedWeaponLevel, isReady)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isReady) Color(0xFF455A64) else Color(0xFF2E7D32)),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text(if (isReady) "NOT READY" else "READY UP", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Button(
                        onClick = {
                            mpManager.leaveRoom()
                            subView = "ROOT"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                        modifier = Modifier.height(50.dp)
                    ) { Text("LEAVE", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
