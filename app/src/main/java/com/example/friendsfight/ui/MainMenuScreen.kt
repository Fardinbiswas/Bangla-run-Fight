package com.example.friendsfight.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.friendsfight.game.PlayerStatsRepository

@Composable
fun MainMenuScreen(
    onStartCityRun: () -> Unit,
    onPlayCampaign: () -> Unit,
    onQuickFight: () -> Unit,
    onOpenCharacterSelect: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFriendsPlay: () -> Unit = {},
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val levelRepo = remember { com.example.friendsfight.game.LevelRepository(context) }
    val playerName = repository.getPlayerName() ?: "Player"
    val totalCoins = repository.getTotalCoins()
    val selectedId = repository.getSelectedCharacterId()
    val selectedChar = remember(selectedId) {
        (com.example.friendsfight.game.getAllPlayableCharacters() + com.example.friendsfight.game.EnemyRoster300.bonusUnlockableHeroes)
            .find { it.id == selectedId }
            ?: com.example.friendsfight.game.createRiya()
    }
    val bestRunScore = remember {
        context.getSharedPreferences("friends_fight_prefs", android.content.Context.MODE_PRIVATE)
            .getInt("city_run_best_score", 0)
    }
    val unlockedLvl = remember { levelRepo.getMaxUnlockedLevel() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D1E),
                        Color(0xFF192244),
                        Color(0xFF121629)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Player Name Badge
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF161B33),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                        Text(
                            text = playerName.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Coins Badge
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF161B33),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                        Text(
                            text = totalCoins.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Center Title & Branding Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsKabaddi,
                        contentDescription = null,
                        tint = Color(0xFFE94560),
                        modifier = Modifier
                            .size(48.dp)
                            .scale(pulseScale)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier
                            .size(54.dp)
                            .scale(pulseScale)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "BANGLA RUN & FRIENDS FIGHT",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Next-Gen 3D Bangladeshi Runner & Combat Arena",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Active 3D Hero + Stats Strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF161D36),
                    border = BorderStroke(1.dp, selectedChar.accentColor.copy(alpha = 0.75f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CharacterAvatarBadge(character = selectedChar, modifier = Modifier.size(38.dp))
                        Column {
                            Text(
                                text = "HERO: ${selectedChar.name.uppercase()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Best Run: $bestRunScore  •  Campaign: Lv.$unlockedLvl/300",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF69F0AE)
                            )
                        }
                    }
                }
            }

            // Game Mode Buttons List
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Button 1: BANGLA CITY RUN
                Button(
                    onClick = onStartCityRun,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(28.dp)
                        )
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "BANGLA CITY RUN",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Dhaka • Rajbari • Gazipur • Village 3D",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFD700)
                            )
                        }
                    }
                }

                // Button 2: FIGHTING CAMPAIGN MODE
                Button(
                    onClick = onPlayCampaign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560)),
                    border = BorderStroke(2.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(28.dp)
                        )
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "FIGHTING CAMPAIGN",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "300 Levels • 13 Arenas • Weapons & Bosses",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                // Row: Friends Play (Offline LAN Multiplayer)
                Button(
                    onClick = onOpenFriendsPlay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)),
                    border = BorderStroke(2.dp, Color(0xFF00E5FF))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(26.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("FRIENDS PLAY", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("Offline Hotspot / Wi-Fi • 2–4P Race, Fight & Co-op", style = MaterialTheme.typography.labelSmall, color = Color(0xFF80D8FF))
                        }
                    }
                }

                // Row: Quick Fight & Character Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuRowButton(
                        text = "QUICK FIGHT",
                        subtitle = "1v1 Combat",
                        icon = Icons.Rounded.FlashOn,
                        containerColor = Color(0xFF0F3460),
                        modifier = Modifier.weight(1f),
                        onClick = onQuickFight
                    )

                    MenuRowButton(
                        text = "CHARACTER 3D",
                        subtitle = "Fardin & Runners",
                        icon = Icons.Rounded.Person,
                        containerColor = Color(0xFF1F4068),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCharacterSelect
                    )
                }

                // Row: Shop & Settings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuRowButton(
                        text = "WEAPON & SHOP",
                        subtitle = "Weapons & 7 Skills",
                        icon = Icons.Rounded.Store,
                        containerColor = Color(0xFF161B33),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenShop
                    )

                    MenuRowButton(
                        text = "SETTINGS",
                        subtitle = "Audio & Profile",
                        icon = Icons.Rounded.Settings,
                        containerColor = Color(0xFF24243E),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
fun MenuRowButton(
    text: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        border = borderColor?.let { BorderStroke(1.5.dp, it) }
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFFFD700),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.LightGray,
                    maxLines = 1
                )
            }
        }
    }
}
