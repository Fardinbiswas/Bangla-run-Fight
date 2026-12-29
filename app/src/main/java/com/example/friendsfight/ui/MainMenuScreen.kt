package com.example.friendsfight.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.*

/**
 * Shared scenic Bangladeshi skyline, Padma Bridge silhouette, green hills & National Flag glow
 * inspired by the Bangla Run visual showcase.
 */
@Composable
fun BanglaRunScenicBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Rich tropical daylight-to-twilight horizon gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0A2458),
                    Color(0xFF174A8C),
                    Color(0xFF3A82C4),
                    Color(0xFF1B4332),
                    Color(0xFF091A14)
                )
            )
        )
        // Luminous sun halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x55FFF1C1), Color(0x00000000)),
                center = Offset(w * 0.72f, h * 0.16f),
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.72f, h * 0.16f)
        )
        // Distant Padma Bridge steel pylon & cable silhouette on horizon right
        val deckY = h * 0.44f
        drawRect(Color(0xFF1A3A5C).copy(alpha = 0.65f), Offset(w * 0.48f, deckY), Size(w * 0.55f, 6f))
        for (px in listOf(0.60f, 0.80f)) {
            val x = w * px
            drawRect(Color(0xFF284F78).copy(alpha = 0.72f), Offset(x - 4f, deckY - 58f), Size(8f, 70f))
            drawLine(Color(0xFF90CAF9).copy(alpha = 0.35f), Offset(x, deckY - 54f), Offset(x - 46f, deckY), strokeWidth = 2f)
            drawLine(Color(0xFF90CAF9).copy(alpha = 0.35f), Offset(x, deckY - 54f), Offset(x + 46f, deckY), strokeWidth = 2f)
        }
        // Distant misty hills & emerald foreground
        val backMtn = Path().apply {
            moveTo(0f, h * 0.50f)
            cubicTo(w * 0.22f, h * 0.36f, w * 0.48f, h * 0.48f, w * 0.74f, h * 0.34f)
            lineTo(w, h * 0.42f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(backMtn, color = Color(0xFF133652).copy(alpha = 0.75f))
        val frontHill = Path().apply {
            moveTo(0f, h * 0.60f)
            cubicTo(w * 0.28f, h * 0.50f, w * 0.56f, h * 0.64f, w * 0.86f, h * 0.50f)
            lineTo(w, h * 0.58f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(frontHill, color = Color(0xFF0E2B1E).copy(alpha = 0.94f))
    }
}

@Composable
private fun BangladeshFlagAccent(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
    ) {
        drawRect(Color(0xFF006A4E))
        drawCircle(Color(0xFFF42A41), radius = size.minDimension * 0.32f, center = Offset(size.width * 0.46f, size.height * 0.5f))
    }
}

@Composable
fun MainMenuScreen(
    onStartCityRun: () -> Unit,
    onStartSpecificCity: (CityType) -> Unit = { onStartCityRun() },
    onPlayCampaign: () -> Unit,
    onQuickFight: () -> Unit,
    onOpenCharacterSelect: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenWeaponShop: () -> Unit = onOpenShop,
    onOpenCustomization: () -> Unit = {},
    onOpenMissions: () -> Unit = onStartCityRun,
    onOpenSettings: () -> Unit,
    onOpenFriendsPlay: () -> Unit = {},
    onOpenChess: () -> Unit = {},
    onOpenLudo: () -> Unit = {},
    onOpenBounce: () -> Unit = {},
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val levelRepo = remember { LevelRepository(context) }
    val weaponRepo = remember { WeaponRepository(context) }
    val customRepo = remember { CustomizationRepository(context) }
    val playerName = repository.getPlayerName() ?: "Player"
    var totalCoins by remember { mutableIntStateOf(repository.getTotalCoins()) }
    var canClaimGift by remember { mutableStateOf(repository.canClaimDailyGift()) }
    var giftBanner by remember { mutableStateOf("") }
    var showSoloDialog by remember { mutableStateOf(false) }

    val selectedId = repository.getSelectedCharacterId()
    val playerOutfit = remember { customRepo.getOutfit() }
    val equippedWeaponId = remember { weaponRepo.getEquippedWeaponId() }
    val equippedWeaponLevel = remember { weaponRepo.getEquippedWeaponLevel() }
    val selectedChar = remember(selectedId, playerOutfit, equippedWeaponId, equippedWeaponLevel) {
        val base = (getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes)
            .find { it.id == selectedId }
            ?: createFardin(0f)
        CustomizationRepository.applyOutfitToFighter(
            base.copy(equippedWeaponId = equippedWeaponId, equippedWeaponLevel = equippedWeaponLevel),
            playerOutfit
        )
    }
    val bestRunScore = remember {
        context.getSharedPreferences("friends_fight_prefs", android.content.Context.MODE_PRIVATE)
            .getInt("city_run_best_score", 0)
    }
    val unlockedLvl = remember { levelRepo.getMaxUnlockedLevel() }

    Box(modifier = Modifier.fillMaxSize()) {
        BanglaRunScenicBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Utility Row (Player badge | Coins | Settings)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xBB0D1B2A),
                    border = BorderStroke(1.2.dp, Color(0xFFFFD700).copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        BangladeshFlagAccent(modifier = Modifier.size(width = 20.dp, height = 13.dp))
                        Text(playerName.uppercase(), style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xBB0D1B2A),
                        border = BorderStroke(1.4.dp, Color(0xFFFFD700)),
                        modifier = Modifier.clickable { onOpenShop() }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(17.dp))
                            Text("$totalCoins", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Box(
                                modifier = Modifier.size(19.dp).background(Color(0xFF4CAF50), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Shop", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xBB0D1B2A), CircleShape)
                            .border(1.2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Stylized "BANGLA RUN" Brand Emblem + Offline Badge
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.scale(pulseScale)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "BANGLA",
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFF69F0AE)
                        )
                        Text(
                            text = "RUN",
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFFFF5252)
                        )
                    }
                    Text(
                        text = "Run • Fight • Win",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = Color(0xFFFFE082)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xAA0C1E30),
                    border = BorderStroke(1.dp, Color(0xFFFFCA28))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Play Solo or Together", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("OFFLINE!", fontSize = 12.sp, color = Color(0xFFFFCA28), fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                    }
                }
            }

            // === HERO STAGE + PRIMARY STACKED ACTION PILLS (matches reference layout!) ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Live 3D Hero Preview Card (real 3D character, no photos!)
                Box(
                    modifier = Modifier
                        .weight(0.46f)
                        .height(238.dp)
                        .shadow(10.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF0E223D), Color(0xFF143D32))))
                        .border(2.dp, selectedChar.accentColor.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                        .clickable { onOpenCharacterSelect() }
                ) {
                    CharacterPreviewGLView(
                        character = selectedChar,
                        rotationDegrees = 18f,
                        animState = CharacterAnimState.IDLE,
                        isCombatStance = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(topEnd = 10.dp),
                        color = Color(0xCC091624),
                        modifier = Modifier.align(Alignment.BottomStart)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(selectedChar.name.uppercase(), fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Black, maxLines = 1)
                            Text("Lv.$unlockedLvl/350 • Best $bestRunScore", fontSize = 8.5.sp, color = Color(0xFF69F0AE), maxLines = 1)
                        }
                    }
                }

                // Right Stacked Glossy Buttons: RUN | FIGHT | SOLO | LOCAL MULTIPLAYER
                Column(
                    modifier = Modifier.weight(0.54f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    MainActionPillButton(
                        title = "RUN",
                        subtitle = "8 Maps • AI Rivals & Missions",
                        icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                        colors = listOf(Color(0xFF43A047), Color(0xFF1B5E20)),
                        border = Color(0xFFA5D6A7),
                        onClick = onStartCityRun
                    )
                    MainActionPillButton(
                        title = "FIGHT",
                        subtitle = "350 Levels • Bosses & Weapons",
                        icon = Icons.Rounded.SportsKabaddi,
                        colors = listOf(Color(0xFFE53935), Color(0xFF8E0000)),
                        border = Color(0xFFFF8A80),
                        onClick = onPlayCampaign
                    )
                    MainActionPillButton(
                        title = "SOLO",
                        subtitle = "Play Offline vs Smart AI",
                        icon = Icons.Rounded.Person,
                        colors = listOf(Color(0xFF1E88E5), Color(0xFF0D47A1)),
                        border = Color(0xFF80D8FF),
                        onClick = { showSoloDialog = true }
                    )
                    MainActionPillButton(
                        title = "LOCAL MULTIPLAYER",
                        subtitle = "2–4P Hotspot / Wi-Fi LAN",
                        icon = Icons.Rounded.Groups,
                        colors = listOf(Color(0xFF8E24AA), Color(0xFF4A148C)),
                        border = Color(0xFFEA80FC),
                        onClick = onOpenFriendsPlay
                    )
                }
            }

            // === Bottom Icon Dock: CHARACTER | GARAGE | MISSIONS | SETTINGS ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickDockPill(Icons.Rounded.Checkroom, "CHARACTER", Color(0xFFFFCA28), Modifier.weight(1f), onOpenCustomization)
                QuickDockPill(Icons.Rounded.Store, "GARAGE", Color(0xFF69F0AE), Modifier.weight(1f), onOpenWeaponShop)
                QuickDockPill(Icons.Rounded.EmojiEvents, "MISSIONS", Color(0xFF40C4FF), Modifier.weight(1f), onOpenMissions)
                QuickDockPill(Icons.Rounded.Settings, "SETTINGS", Color(0xFFE0E0E0), Modifier.weight(1f), onOpenSettings)
            }

            // === Explore Bangladesh Maps Strip (Padma Bridge + all 7 existing maps!) ===
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Explore Bangladesh • ৮টি ম্যাপ",
                    color = Color(0xFFFFD700),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapHighlightChip("Padma Bridge", Color(0xFF0288D1), Icons.Rounded.DirectionsCar) { onStartSpecificCity(CityType.PADMA_BRIDGE) }
                    MapHighlightChip("Dhaka City", Color(0xFFE94560), Icons.Rounded.DirectionsBus) { onStartSpecificCity(CityType.DHAKA) }
                    MapHighlightChip("Village", Color(0xFF43A047), Icons.Rounded.Agriculture) { onStartSpecificCity(CityType.BANGLADESHI_VILLAGE) }
                    MapHighlightChip("Rajbari", Color(0xFF2E7D32), Icons.Rounded.Train) { onStartSpecificCity(CityType.RAJBARI) }
                    MapHighlightChip("Gazipur", Color(0xFFFF9800), Icons.Rounded.Factory) { onStartSpecificCity(CityType.GAZIPUR) }
                    MapHighlightChip("Chattogram", Color(0xFF00ACC1), Icons.Rounded.Waves) { onStartSpecificCity(CityType.CHATTOGRAM) }
                    MapHighlightChip("Rangpur", Color(0xFF8E24AA), Icons.Rounded.LocationCity) { onStartSpecificCity(CityType.RANGPUR) }
                    MapHighlightChip("Rangamati", Color(0xFF00897B), Icons.Rounded.Sailing) { onStartSpecificCity(CityType.RANGAMATI) }
                }
            }

            // === EXTRA GAMES SECTION (Preserved Independent Games: Chess, Ludo, Bounce!) ===
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("EXTRA GAMES • বাড়তি খেলা", color = Color(0xFFFFD700), fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("Offline & Hotspot", color = Color(0xFF80D8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtraGamePreviewCard(
                        title = "Chess",
                        subtitle = "AI • 2P • 4P Tourney\nHotspot LAN",
                        accent = Color(0xFF81C784),
                        modifier = Modifier.weight(1f),
                        preview = {
                            Canvas(Modifier.fillMaxSize()) {
                                val cell = size.width / 4f
                                for (r in 0..3) for (c in 0..3) {
                                    drawRect(
                                        if ((r + c) % 2 == 0) Color(0xFFF0D9B5) else Color(0xFF769656),
                                        Offset(c * cell, r * cell), Size(cell, cell)
                                    )
                                }
                                drawCircle(Color(0xFF212121), radius = cell * 0.3f, center = Offset(cell * 1.5f, cell * 1.5f))
                                drawCircle(Color.White, radius = cell * 0.3f, center = Offset(cell * 2.5f, cell * 2.5f))
                            }
                        },
                        onClick = onOpenChess
                    )
                    ExtraGamePreviewCard(
                        title = "Ludo",
                        subtitle = "1–4P • AI Fill\nHotspot LAN",
                        accent = Color(0xFFFFD54F),
                        modifier = Modifier.weight(1f),
                        preview = {
                            Canvas(Modifier.fillMaxSize()) {
                                val hw = size.width / 2f; val hh = size.height / 2f
                                drawRect(Color(0xFFE53935), Offset.Zero, Size(hw, hh))
                                drawRect(Color(0xFF43A047), Offset(hw, 0f), Size(hw, hh))
                                drawRect(Color(0xFF1E88E5), Offset(0f, hh), Size(hw, hh))
                                drawRect(Color(0xFFFDD835), Offset(hw, hh), Size(hw, hh))
                                drawCircle(Color.White, radius = size.minDimension * 0.22f, center = Offset(hw, hh))
                                drawCircle(Color(0xFF212121), radius = size.minDimension * 0.06f, center = Offset(hw, hh))
                            }
                        },
                        onClick = onOpenLudo
                    )
                    ExtraGamePreviewCard(
                        title = "Bounce",
                        subtitle = "7 Worlds • 36 Levels\nClassic Red Ball",
                        accent = Color(0xFFFF5252),
                        modifier = Modifier.weight(1f),
                        preview = {
                            Canvas(Modifier.fillMaxSize()) {
                                drawRect(Brush.verticalGradient(listOf(Color(0xFF29B6F6), Color(0xFFB3E5FC))))
                                drawRect(Color(0xFF66BB6A), Offset(0f, size.height * 0.72f), Size(size.width, size.height * 0.28f))
                                drawOval(
                                    Color(0xFFFFD700),
                                    Offset(size.width * 0.62f, size.height * 0.22f),
                                    Size(size.width * 0.18f, size.height * 0.44f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
                                )
                                drawCircle(
                                    Brush.radialGradient(listOf(Color(0xFFFF6E6E), Color(0xFFD50000))),
                                    radius = size.minDimension * 0.20f,
                                    center = Offset(size.width * 0.32f, size.height * 0.56f)
                                )
                            }
                        },
                        onClick = onOpenBounce
                    )
                }
            }

            if (giftBanner.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xCC1B5E20), border = BorderStroke(1.dp, Color(0xFF69F0AE))) {
                    Text(giftBanner, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            }

            // Bottom Footer: Skill Upgrades | Daily Gift
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC101D35),
                    border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.65f)),
                    modifier = Modifier.clickable { onOpenShop() }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(17.dp))
                        Text("Skill Upgrades", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (canClaimGift) Color(0xDD281845) else Color(0xAA162030),
                    border = BorderStroke(1.4.dp, if (canClaimGift) Color(0xFFFFD700) else Color.Gray.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable(enabled = canClaimGift) {
                        if (repository.claimDailyGift(150)) {
                            totalCoins = repository.getTotalCoins()
                            canClaimGift = false
                            giftBanner = "Daily Gift claimed! +150 coins added."
                        }
                    }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = if (canClaimGift) Color(0xFFFFCA28) else Color.Gray, modifier = Modifier.size(17.dp))
                        Text(
                            text = if (canClaimGift) "Daily Gift (+150)" else "Claimed Today",
                            color = if (canClaimGift) Color.White else Color.LightGray,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // === SOLO MODE CHOOSER DIALOG (Solo Run vs AI | Solo Fight vs AI) ===
        if (showSoloDialog) {
            Dialog(onDismissRequest = { showSoloDialog = false }) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1D34)),
                    border = BorderStroke(2.dp, Color(0xFF40C4FF))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("SOLO MODE • OFFLINE AI", color = Color(0xFFFFD700), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        Text("Play against smart offline AI opponents — no internet needed!", color = Color.LightGray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        MainActionPillButton(
                            title = "SOLO RUN",
                            subtitle = "Race 3 AI rivals • Police chase • Stunts",
                            icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                            colors = listOf(Color(0xFF2E7D32), Color(0xFF00695C)),
                            border = Color(0xFF69F0AE),
                            onClick = { showSoloDialog = false; onStartCityRun() }
                        )
                        MainActionPillButton(
                            title = "SOLO FIGHT",
                            subtitle = "Smart AI duels • Blocking & Combos",
                            icon = Icons.Rounded.FlashOn,
                            colors = listOf(Color(0xFFD84315), Color(0xFF8E0000)),
                            border = Color(0xFFFFAB91),
                            onClick = { showSoloDialog = false; onQuickFight() }
                        )
                        TextButton(onClick = { showSoloDialog = false }) {
                            Text("CLOSE", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainActionPillButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    border: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(6.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(colors))
            .border(1.6.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color.White.copy(alpha = 0.88f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MapHighlightChip(
    name: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xCC0D1B2A),
        border = BorderStroke(1.2.dp, accent),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(name, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun ExtraGamePreviewCard(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xCC0D1B2A),
        border = BorderStroke(1.4.dp, accent.copy(alpha = 0.85f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(9.dp))
            ) { preview() }
            Text(title, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(subtitle, color = accent, fontSize = 8.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun QuickDockPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xCC111C2D),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            Text(label, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
fun GlowingModeCard(
    title: String,
    banglaSubtitle: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    glowBorder: Color,
    buttonText: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(2.2.dp, glowBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.30f),
                    border = BorderStroke(1.5.dp, glowBorder.copy(alpha = 0.8f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                    Text(
                        text = banglaSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFEA70), Color(0xFFFFA000))), RoundedCornerShape(20.dp))
                    .border(1.5.dp, Color(0xFFFFF8E1), RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = buttonText,
                    color = Color(0xFF211200),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
