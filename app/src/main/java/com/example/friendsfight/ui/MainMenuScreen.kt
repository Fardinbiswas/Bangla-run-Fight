package com.example.friendsfight.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.game.*

/**
 * Shared scenic Bangladeshi twilight sky, distant hills, forest & lake atmosphere
 * matching the Image 3 visual reference. Reused across MainMenu & FriendsPlay (Hotspot/Connect).
 */
@Composable
fun BanglaRunScenicBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Rich twilight-blue sky transitioning into misty horizon
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0B1F47),
                    Color(0xFF1A4B8C),
                    Color(0xFF3E84C2),
                    Color(0xFF1B4332),
                    Color(0xFF0C1E17)
                )
            )
        )
        // Soft luminous moon/horizon glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x6690CAF9), Color(0x00000000)),
                center = Offset(w * 0.55f, h * 0.24f),
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.55f, h * 0.24f)
        )
        // Distant misty mountain range
        val backMtn = Path().apply {
            moveTo(0f, h * 0.50f)
            cubicTo(w * 0.22f, h * 0.34f, w * 0.48f, h * 0.48f, w * 0.72f, h * 0.32f)
            cubicTo(w * 0.86f, h * 0.26f, w * 0.94f, h * 0.38f, w, h * 0.36f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(backMtn, color = Color(0xFF163A59).copy(alpha = 0.78f))
        // Foreground emerald Bangladeshi forest hills
        val frontHill = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.26f, h * 0.50f, w * 0.52f, h * 0.64f, w * 0.82f, h * 0.50f)
            lineTo(w, h * 0.58f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(frontHill, color = Color(0xFF0F2D20).copy(alpha = 0.92f))
        // Stylized tree silhouettes along lower left & right edges
        for (tx in listOf(0.06f, 0.14f, 0.86f, 0.94f)) {
            val cx = w * tx
            val baseY = h * 0.66f
            drawRect(Color(0xFF091B12), Offset(cx - 5f, baseY - 38f), androidx.compose.ui.geometry.Size(10f, 52f))
            drawCircle(Color(0xFF0E3320), radius = 32f, center = Offset(cx, baseY - 48f))
            drawCircle(Color(0xFF144229), radius = 22f, center = Offset(cx - 14f, baseY - 32f))
            drawCircle(Color(0xFF144229), radius = 22f, center = Offset(cx + 14f, baseY - 32f))
        }
    }
}

@Composable
fun MainMenuScreen(
    onStartCityRun: () -> Unit,
    onPlayCampaign: () -> Unit,
    onQuickFight: () -> Unit,
    onOpenCharacterSelect: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenWeaponShop: () -> Unit = onOpenShop,
    onOpenCustomization: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenFriendsPlay: () -> Unit = {},
    onOpenChess: () -> Unit = {},
    onOpenLudo: () -> Unit = {},
    onOpenBounce: () -> Unit = {},
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val levelRepo = remember { LevelRepository(context) }
    val playerName = repository.getPlayerName() ?: "Player"
    var totalCoins by remember { mutableIntStateOf(repository.getTotalCoins()) }
    var canClaimGift by remember { mutableStateOf(repository.canClaimDailyGift()) }
    var giftBanner by remember { mutableStateOf("") }

    val selectedId = repository.getSelectedCharacterId()
    val selectedChar = remember(selectedId) {
        (getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes)
            .find { it.id == selectedId }
            ?: createFardin(0f)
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
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Utility Row (Coins + Settings + Player Pill, matching Image 3)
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text(playerName.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xBB0D1B2A),
                        border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                        modifier = Modifier.clickable { onOpenShop() }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                            Text("$totalCoins", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Box(
                                modifier = Modifier.size(20.dp).background(Color(0xFF4CAF50), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Shop", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xBB0D1B2A), CircleShape)
                            .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Stylized Golden "Bangla Run" Title Emblem (matching Image 3!)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(pulseScale)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Bangla",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = Color(0xFFFFCA28)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                        contentDescription = null,
                        tint = Color(0xFFFF9800),
                        modifier = Modifier.size(40.dp)
                    )
                }
                Text(
                    text = "RUN",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 4.sp,
                    color = Color.White
                )
            }

            // Active Hero Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0x990C1829),
                border = BorderStroke(1.dp, selectedChar.accentColor.copy(alpha = 0.8f)),
                modifier = Modifier.clickable { onOpenCharacterSelect() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CharacterAvatarBadge(character = selectedChar, modifier = Modifier.size(32.dp))
                    Column {
                        Text(
                            text = "${selectedChar.name.uppercase()} • Lv.$unlockedLvl/300",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Best Run: $bestRunScore  •  Tap to switch 3D Hero",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF69F0AE)
                        )
                    }
                }
            }

            // Quick Action Mini-Pills (Achievements / Weapons / Skills — inspired by Image 3 left dock!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickDockPill(Icons.Rounded.EmojiEvents, "Campaign", Color(0xFFFFCA28), Modifier.weight(1f), onPlayCampaign)
                QuickDockPill(Icons.Rounded.FlashOn, "Quick 1v1", Color(0xFFFF7043), Modifier.weight(1f), onQuickFight)
                QuickDockPill(Icons.Rounded.Store, "Weapons", Color(0xFF69F0AE), Modifier.weight(1f), onOpenWeaponShop)
                QuickDockPill(Icons.Rounded.Checkroom, "পোশাক", Color(0xFFFF80AB), Modifier.weight(1f), onOpenCustomization)
                QuickDockPill(Icons.Rounded.Person, "3D Heroes", Color(0xFF40C4FF), Modifier.weight(1f), onOpenCharacterSelect)
            }

            // Glowing Mode Card 1: Fight Mode (Image 3 Red/Amber Glow!)
            GlowingModeCard(
                title = "Fight Mode",
                banglaSubtitle = "শক্তির লড়াই! • 300 Levels & Bosses",
                icon = Icons.Rounded.SportsKabaddi,
                gradientColors = listOf(Color(0xFF7B1113), Color(0xFFD84315), Color(0xFF4A0A0C)),
                glowBorder = Color(0xFFFF7043),
                buttonText = "Play ▶",
                onClick = onPlayCampaign
            )

            // Glowing Mode Card 2: Run Mode (Image 3 Emerald/Cyan Glow!)
            GlowingModeCard(
                title = "Run Mode",
                banglaSubtitle = "দৌড়াও, এগিয়ে যাও! • Village, Dhaka, Rajbari, Gazipur",
                icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                gradientColors = listOf(Color(0xFF0B4F3A), Color(0xFF2E7D32), Color(0xFF0D3347)),
                glowBorder = Color(0xFF69F0AE),
                buttonText = "Play ▶",
                onClick = onStartCityRun
            )

            // Glowing Mode Card 3: Friends Play (Hotspot / Wi-Fi Offline LAN Multiplayer — same Image 3 graphics!)
            GlowingModeCard(
                title = "Friends Play",
                banglaSubtitle = "হটস্পট ও ওয়াই-ফাই! • 2–4P Race, Fight & Co-op",
                icon = Icons.Rounded.WifiTethering,
                gradientColors = listOf(Color(0xFF2E1A59), Color(0xFF00695C), Color(0xFF1A1038)),
                glowBorder = Color(0xFF80D8FF),
                buttonText = "Host / Join ▶",
                onClick = onOpenFriendsPlay
            )

            // === EXTRA GAMES SECTION (Independent Classic Games with Previews!) ===
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EXTRA GAMES • বাড়তি খেলা",
                        color = Color(0xFFFFD700),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Offline & Hotspot",
                        color = Color(0xFF80D8FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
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
                                        Offset(c * cell, r * cell),
                                        androidx.compose.ui.geometry.Size(cell, cell)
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
                                drawRect(Color(0xFFE53935), Offset.Zero, androidx.compose.ui.geometry.Size(hw, hh))
                                drawRect(Color(0xFF43A047), Offset(hw, 0f), androidx.compose.ui.geometry.Size(hw, hh))
                                drawRect(Color(0xFF1E88E5), Offset(0f, hh), androidx.compose.ui.geometry.Size(hw, hh))
                                drawRect(Color(0xFFFDD835), Offset(hw, hh), androidx.compose.ui.geometry.Size(hw, hh))
                                drawCircle(Color.White, radius = size.minDimension * 0.22f, center = Offset(hw, hh))
                                drawCircle(Color(0xFF212121), radius = size.minDimension * 0.06f, center = Offset(hw, hh))
                            }
                        },
                        onClick = onOpenLudo
                    )
                    ExtraGamePreviewCard(
                        title = "Bounce",
                        subtitle = "6 Worlds • 30 Levels\nClassic Red Ball",
                        accent = Color(0xFFFF5252),
                        modifier = Modifier.weight(1f),
                        preview = {
                            Canvas(Modifier.fillMaxSize()) {
                                drawRect(Brush.verticalGradient(listOf(Color(0xFF29B6F6), Color(0xFFB3E5FC))))
                                drawRect(Color(0xFF66BB6A), Offset(0f, size.height * 0.72f), androidx.compose.ui.geometry.Size(size.width, size.height * 0.28f))
                                drawOval(
                                    Color(0xFFFFD700),
                                    Offset(size.width * 0.62f, size.height * 0.22f),
                                    androidx.compose.ui.geometry.Size(size.width * 0.18f, size.height * 0.44f),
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

            // Daily Gift & Skills Footer Row (matching Image 3 bottom bar!)
            if (giftBanner.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xCC1B5E20), border = BorderStroke(1.dp, Color(0xFF69F0AE))) {
                    Text(giftBanner, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            }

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
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                        Text("Skill Upgrades", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                // Real Daily Gift Claim Button (matching Image 3!)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (canClaimGift) Color(0xDD281845) else Color(0xAA162030),
                    border = BorderStroke(1.5.dp, if (canClaimGift) Color(0xFFFFD700) else Color.Gray.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable(enabled = canClaimGift) {
                        if (repository.claimDailyGift(150)) {
                            totalCoins = repository.getTotalCoins()
                            canClaimGift = false
                            giftBanner = "Daily Gift claimed! +150 coins added."
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = if (canClaimGift) Color(0xFFFFCA28) else Color.Gray, modifier = Modifier.size(18.dp))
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
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC0D1B2A),
        border = BorderStroke(1.6.dp, accent.copy(alpha = 0.85f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            ) {
                preview()
            }
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(subtitle, color = accent, fontSize = 8.5.sp, lineHeight = 10.5.sp, textAlign = TextAlign.Center, maxLines = 2)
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
        shape = RoundedCornerShape(14.dp),
        color = Color(0xBB0D1B2A),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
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

            // Glossy Golden Play Button (matching Image 3!)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFFFEA70), Color(0xFFFFA000))),
                        RoundedCornerShape(20.dp)
                    )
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
