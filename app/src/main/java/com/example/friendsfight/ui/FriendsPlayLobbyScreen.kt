package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.*

@Composable
fun SignalStrengthBars(strength: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (bar in 1..4) {
            val active = bar <= strength.coerceIn(0, 4)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((5 + bar * 4).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (active) Color(0xFF4CAF50) else Color.White.copy(alpha = 0.22f))
            )
        }
    }
}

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
    val customRepo = remember { CustomizationRepository(context) }

    val availableChars = remember {
        val unlockedIds = levelRepo.getUnlockedBonusCharacterIds()
        getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes.filter { it.id in unlockedIds }
    }

    val localName = remember { statsRepo.getPlayerName() ?: "Player" }
    var selectedCharId by remember { mutableStateOf(statsRepo.getSelectedCharacterId()) }
    var isReady by remember { mutableStateOf(false) }
    var manualAddress by remember { mutableStateOf("") }
    // Tabs: CREATE | FIND | CODE | LOBBY
    var subView by remember { mutableStateOf("FIND") }
    val playerOutfit = remember { customRepo.getOutfit() }

    val equippedWeaponId = remember { weaponRepo.getEquippedWeaponId() }
    val equippedWeaponLevel = remember { weaponRepo.getEquippedWeaponLevel() }
    val previewHero = remember(selectedCharId, equippedWeaponId, equippedWeaponLevel, playerOutfit) {
        val base = (availableChars.find { it.id == selectedCharId } ?: availableChars.first()).copy(
            equippedWeaponId = equippedWeaponId,
            equippedWeaponLevel = equippedWeaponLevel
        )
        CustomizationRepository.applyOutfitToFighter(base, playerOutfit)
    }

    val snapshot = mpManager.currentSnapshot

    LaunchedEffect(Unit) {
        if (mpManager.connectionStatus == ConnectionStatus.IDLE) {
            mpManager.startDiscovery()
        }
    }

    LaunchedEffect(snapshot?.matchStarted, snapshot?.sessionId) {
        if (snapshot?.matchStarted == true) {
            onMatchStart(snapshot)
        }
    }

    LaunchedEffect(mpManager.connectionStatus) {
        if (mpManager.connectionStatus == ConnectionStatus.HOSTING || mpManager.connectionStatus == ConnectionStatus.CONNECTED) {
            subView = "LOBBY"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BanglaRunScenicBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            if (subView == "LOBBY") {
                                mpManager.leaveRoom()
                                subView = "FIND"
                            } else {
                                mpManager.stopAll()
                                onBack()
                            }
                        },
                        modifier = Modifier.size(38.dp).background(Color(0xCC162447), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "LOCAL MULTIPLAYER",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic
                        )
                        Text(
                            text = "Play with Friends • Hotspot / Wi-Fi LAN • Offline!",
                            color = Color(0xFF80D8FF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Status / Error Banner
            if (mpManager.statusMessage.isNotEmpty()) {
                val bannerColor = when (mpManager.connectionStatus) {
                    ConnectionStatus.HOSTING, ConnectionStatus.CONNECTED -> Color(0xFF1B5E20)
                    ConnectionStatus.ERROR, ConnectionStatus.HOST_LEFT, ConnectionStatus.DISCONNECTED -> Color(0xFFB71C1C)
                    else -> Color(0xFF0F3460)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bannerColor.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color(0xFFFFD700)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${mpManager.connectionStatus.name}: ${mpManager.statusMessage}",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // === Reference Tabs: Create Room | Find Rooms | Join with Code ===
            if (subView != "LOBBY") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LobbyTabPill("Create Room", subView == "CREATE", Modifier.weight(1f)) {
                        subView = "CREATE"
                    }
                    LobbyTabPill("Find Rooms", subView == "FIND", Modifier.weight(1f)) {
                        subView = "FIND"
                        mpManager.startDiscovery()
                    }
                    LobbyTabPill("Join with Code", subView == "CODE", Modifier.weight(1f)) {
                        subView = "CODE"
                    }
                }

                // Live 3D Squad Preview + Hero Selector Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(126.dp)
                            .height(152.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF0D1B2A), Color(0xFF1A3A4A))))
                            .border(2.dp, previewHero.accentColor, RoundedCornerShape(16.dp))
                    ) {
                        CharacterPreviewGLView(
                            character = previewHero,
                            rotationDegrees = 18f,
                            animState = CharacterAnimState.IDLE,
                            isCombatStance = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(topStart = 8.dp),
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        ) {
                            Text("✓ Ready", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Choose Your 3D Hero", color = Color(0xFFFFD700), fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableChars.forEach { c ->
                                val active = c.id == selectedCharId
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) Color(0xFF2E7D32) else Color(0xCC141B36),
                                    border = BorderStroke(if (active) 1.8.dp else 1.dp, if (active) Color(0xFFFFD700) else c.accentColor.copy(alpha = 0.5f)),
                                    modifier = Modifier.clickable {
                                        selectedCharId = c.id
                                        statsRepo.setSelectedCharacterId(c.id)
                                    }
                                ) {
                                    Text(
                                        text = c.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Weapon: ${WeaponCatalog.findById(equippedWeaponId)?.name ?: "Unarmed"}${if (equippedWeaponLevel > 0) " Lv.$equippedWeaponLevel" else ""}",
                            color = Color(0xFF69F0AE),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Turn on Mobile Hotspot or join the same Wi-Fi network.",
                            color = Color.LightGray,
                            fontSize = 9.sp
                        )
                    }
                }

                when (subView) {
                    "CREATE" -> {
                        var pickMode by remember { mutableStateOf(MultiplayerMode.RUN_RACE) }
                        var pickCity by remember { mutableStateOf(CityType.PADMA_BRIDGE) }
                        var pickArena by remember { mutableStateOf(ArenaTheme.CITY_ARENA) }
                        var pickRunType by remember { mutableStateOf(RunMatchType.CLASSIC_RACE) }
                        var pickFightType by remember { mutableStateOf(FightMatchType.PVP_1V1) }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC0D1B2A),
                            border = BorderStroke(1.2.dp, Color(0xFF80D8FF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Select Mode", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    MultiplayerMode.entries.forEach { m ->
                                        val act = pickMode == m
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (act) Color(0xFF7B1FA2) else Color(0xFF14213D),
                                            border = BorderStroke(1.dp, if (act) Color(0xFFFFD700) else Color.White.copy(alpha = 0.25f)),
                                            modifier = Modifier.weight(1f).clickable { pickMode = m }
                                        ) {
                                            Text(
                                                m.displayName,
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }

                                if (pickMode == MultiplayerMode.RUN_RACE) {
                                    Text("Race Type", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        RunMatchType.entries.forEach { rt ->
                                            val act = pickRunType == rt
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (act) Color(0xFF2E7D32) else Color(0xFF14213D),
                                                border = BorderStroke(1.dp, if (act) Color(0xFFFFD700) else Color.Gray),
                                                modifier = Modifier.clickable { pickRunType = rt }
                                            ) {
                                                Text(rt.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                    Text("Select Map", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CityType.entries.forEach { city ->
                                            val act = pickCity == city
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (act) city.primaryColor else Color(0xFF14213D),
                                                border = BorderStroke(1.dp, if (act) Color(0xFFFFD700) else Color.Gray),
                                                modifier = Modifier.clickable { pickCity = city }
                                            ) {
                                                Text(city.cityName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                } else {
                                    Text("Fight Format", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FightMatchType.entries.forEach { ft ->
                                            val act = pickFightType == ft
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (act) Color(0xFFD32F2F) else Color(0xFF14213D),
                                                border = BorderStroke(1.dp, if (act) Color(0xFFFFD700) else Color.Gray),
                                                modifier = Modifier.clickable {
                                                    pickFightType = ft
                                                    pickMode = if (ft == FightMatchType.COOP_BATTLE) MultiplayerMode.COOP_BATTLE else MultiplayerMode.FRIENDS_FIGHT
                                                }
                                            ) {
                                                Text(ft.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                    Text("Select Arena", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ArenaTheme.entries.forEach { arena ->
                                            val act = pickArena == arena
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (act) Color(0xFFE94560) else Color(0xFF14213D),
                                                border = BorderStroke(1.dp, if (act) Color(0xFFFFD700) else Color.Gray),
                                                modifier = Modifier.clickable { pickArena = arena }
                                            ) {
                                                Text(arena.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                }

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
                                        if (mpManager.hostRoom(lp, pickMode, pickCity, pickArena, pickRunType, pickFightType)) {
                                            subView = "LOBBY"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                    border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Text("CREATE ROOM & HOST ▶", color = Color.White, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    "FIND" -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC0D1B2A),
                            border = BorderStroke(1.2.dp, Color(0xFF40C4FF).copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Nearby Rooms (Auto-Discovery)", color = Color(0xFFFFD700), fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                                    TextButton(onClick = { mpManager.startDiscovery() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                        Text("RESCAN", color = Color(0xFF80D8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (mpManager.discoveredRooms.isEmpty()) {
                                    Text(
                                        text = "Searching Hotspot / Wi-Fi...\nAsk your friend to tap Create Room, or enter Room Code below.",
                                        color = Color.LightGray,
                                        fontSize = 10.5.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    mpManager.discoveredRooms.forEach { beacon ->
                                        val ageMs = (System.currentTimeMillis() - beacon.lastSeenMs).coerceAtLeast(0L)
                                        val bars = when {
                                            ageMs < 1800L -> 4
                                            ageMs < 3200L -> 3
                                            ageMs < 4800L -> 2
                                            else -> 1
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF162447),
                                            border = BorderStroke(1.2.dp, Color(0xFF00E5FF).copy(alpha = 0.75f)),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                val lp = LobbyPlayer(
                                                    id = MultiplayerConstants.newId(),
                                                    name = localName,
                                                    characterId = selectedCharId,
                                                    weaponId = equippedWeaponId,
                                                    weaponLevel = equippedWeaponLevel
                                                )
                                                mpManager.connectToHost(beacon.hostIp, lp, beacon.port)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${beacon.hostName}'s Room • ${beacon.roomCode}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${beacon.mode.displayName} • ${beacon.city.cityName}", color = Color(0xFF80D8FF), fontSize = 9.5.sp)
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text("${beacon.playerCount}/${beacon.maxPlayers}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                                    SignalStrengthBars(bars)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Inline Room Code + Bright Green Join Button (matches reference image!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualAddress,
                                onValueChange = { manualAddress = it },
                                label = { Text("Room Code / IP", color = Color(0xFFFFD700), fontSize = 10.sp) },
                                placeholder = { Text("e.g. BR-2B01 / 192.168.43.1", color = Color.Gray, fontSize = 10.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF69F0AE),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43A047)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Join", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            }
                        }
                    }

                    "CODE" -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC0D1B2A),
                            border = BorderStroke(1.2.dp, Color(0xFFFFD700)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Join with Room Code or Host IPv4", color = Color(0xFFFFD700), fontWeight = FontWeight.Black, fontSize = 13.sp)
                                Text("Ask the Host for the BR-XXXX code or IP shown on their room card.", color = Color.LightGray, fontSize = 10.5.sp)
                                OutlinedTextField(
                                    value = manualAddress,
                                    onValueChange = { manualAddress = it },
                                    placeholder = { Text("BR-2B01 or 192.168.43.1", color = Color.Gray) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFFFFD700),
                                        unfocusedBorderColor = Color.Gray
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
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
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43A047)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("JOIN ROOM", color = Color.White, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            } else if (snapshot != null) {
                // === ACTIVE ROOM LOBBY ===
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD101B36),
                    border = BorderStroke(2.dp, Color(0xFFFFD700)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ROOM CODE: ${snapshot.roomCode}", color = Color(0xFFFFD700), fontSize = 18.sp, fontWeight = FontWeight.Black)
                            if (mpManager.isHost) {
                                Text("Host IP: ${mpManager.localHostIp} • Port ${mpManager.tcpPort}", color = Color(0xFF80D8FF), fontSize = 10.sp)
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1B5E20)) {
                            Text("${snapshot.players.size}/${MultiplayerConstants.MAX_PLAYERS}", color = Color.White, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }

                // Mode Picker
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    MultiplayerMode.entries.forEach { m ->
                        val active = snapshot.mode == m
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFF8E24AA) else Color(0xFF141B36),
                            border = BorderStroke(1.5.dp, if (active) Color(0xFFFFD700) else Color.Gray.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).clickable(enabled = mpManager.isHost) {
                                mpManager.updateHostLobbySettings(m, snapshot.city, snapshot.arena)
                            }
                        ) {
                            Text(
                                text = m.displayName,
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                // Sub-mode & Map/Arena selector
                if (snapshot.mode == MultiplayerMode.RUN_RACE) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RunMatchType.entries.forEach { rt ->
                            val sel = snapshot.runMatchType == rt
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (sel) Color(0xFF2E7D32) else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    mpManager.updateHostLobbySettings(snapshot.mode, snapshot.city, snapshot.arena, runMatchType = rt)
                                }
                            ) {
                                Text(rt.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CityType.entries.forEach { city ->
                            val sel = snapshot.city == city
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (sel) city.primaryColor else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    mpManager.updateHostLobbySettings(snapshot.mode, city, snapshot.arena)
                                }
                            ) {
                                Text(city.cityName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FightMatchType.entries.forEach { ft ->
                            val sel = snapshot.fightMatchType == ft
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (sel) Color(0xFFD32F2F) else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    val m = if (ft == FightMatchType.COOP_BATTLE) MultiplayerMode.COOP_BATTLE else MultiplayerMode.FRIENDS_FIGHT
                                    mpManager.updateHostLobbySettings(m, snapshot.city, snapshot.arena, fightMatchType = ft)
                                    if (ft.isTeamBased) mpManager.autoBalanceTeams(ft)
                                }
                            ) {
                                Text(ft.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArenaTheme.entries.forEach { arena ->
                            val sel = snapshot.arena == arena
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (sel) Color(0xFFE94560) else Color(0xFF141B36),
                                border = BorderStroke(1.dp, if (sel) Color(0xFFFFD700) else Color.Gray),
                                modifier = Modifier.clickable(enabled = mpManager.isHost) {
                                    mpManager.updateHostLobbySettings(snapshot.mode, snapshot.city, arena)
                                }
                            ) {
                                Text(arena.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }

                // === Squad Cards with Ready Badges & Team Switcher ===
                val showTeams = (snapshot.mode == MultiplayerMode.RUN_RACE && snapshot.runMatchType == RunMatchType.TEAM_RUN) ||
                    (snapshot.mode != MultiplayerMode.RUN_RACE && snapshot.fightMatchType.isTeamBased)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Squad Lineup", color = Color(0xFFFFD700), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    if (showTeams && mpManager.isHost) {
                        TextButton(onClick = { mpManager.autoBalanceTeams(snapshot.fightMatchType) }, contentPadding = PaddingValues(4.dp)) {
                            Text("Auto Balance", color = Color(0xFF80D8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                snapshot.players.forEach { p ->
                    val statusColor = when {
                        !p.isConnected -> Color(0xFFE53935)
                        p.isReady || p.isHost -> Color(0xFF69F0AE)
                        else -> Color(0xFFFFCA28)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xDD141B36),
                        border = BorderStroke(1.4.dp, statusColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(if (p.teamId == 1 && showTeams) Color(0xFFD32F2F) else Color(0xFF1976D2)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(p.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black)
                                }
                                Column {
                                    Text(
                                        text = "${p.name}${if (p.isHost) " (HOST)" else ""}${if (showTeams) if (p.teamId == 0) " • TEAM A" else " • TEAM B" else ""}",
                                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${p.characterId.uppercase()}${if (p.weaponId != null) " • ${p.weaponId} Lv.${p.weaponLevel}" else ""}",
                                        color = Color.LightGray, fontSize = 9.5.sp
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showTeams && p.id == mpManager.localPlayerId) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF37474F),
                                        modifier = Modifier.clickable { mpManager.updateLocalTeam(if (p.teamId == 0) 1 else 0) }
                                    ) {
                                        Text("Switch", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.2f), border = BorderStroke(1.dp, statusColor)) {
                                    Text(
                                        text = when {
                                            !p.isConnected -> "OFFLINE"
                                            p.isReady || p.isHost -> "✓ Ready"
                                            else -> "Waiting"
                                        },
                                        color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Actions: Start Match (with 3-2-1 Countdown!) | Ready Up | Leave
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (mpManager.isHost) {
                        Button(
                            onClick = {
                                val startCombat = if (snapshot.mode == MultiplayerMode.RUN_RACE) emptyList() else {
                                    MultiplayerCombatEngine(snapshot.mode, snapshot.arena, snapshot.players, snapshot.fightMatchType).exportNetStates()
                                }
                                mpManager.startHostMatchWithCountdown(startCombat, seconds = 3)
                            },
                            enabled = snapshot.countdownSec == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text(
                                text = if (snapshot.countdownSec > 0) "STARTING IN ${snapshot.countdownSec}..." else "START (${snapshot.players.size}P)",
                                color = Color.White, fontWeight = FontWeight.Black
                            )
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
                            Text(if (isReady) "NOT READY" else "READY UP", color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }
                    Button(
                        onClick = { mpManager.leaveRoom(); subView = "FIND" },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                        modifier = Modifier.height(50.dp)
                    ) { Text("LEAVE", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // === SYNCHRONIZED 3-2-1 COUNTDOWN OVERLAY ===
        if (snapshot != null && snapshot.countdownSec > 0 && !snapshot.matchStarted) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xEE1B5E20),
                    border = BorderStroke(4.dp, Color(0xFFFFD700)),
                    modifier = Modifier.size(150.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${snapshot.countdownSec}",
                            color = Color(0xFFFFD700),
                            fontSize = 68.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyTabPill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color(0xFF1E88E5) else Color(0xCC0D1B2A),
        border = BorderStroke(1.2.dp, if (active) Color(0xFFFFD700) else Color.White.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        )
    }
}
