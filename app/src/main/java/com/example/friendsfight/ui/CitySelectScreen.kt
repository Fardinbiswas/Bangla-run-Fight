package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.friendsfight.game.*

@Composable
fun CitySelectScreen(
    initialTab: Int = 0,
    onSelectCity: (CityType, SpecialChallengeType) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val missionRepo = remember { RunMissionRepository(context) }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) } // 0=Cities, 1=Daily, 2=Challenges, 3=Achievements
    var dailyMissions by remember { mutableStateOf(missionRepo.getDailyMissions()) }
    var achievements by remember { mutableStateOf(missionRepo.getAchievements()) }
    var totalCoins by remember { mutableIntStateOf(missionRepo.getTotalCoins()) }
    var totalXp by remember { mutableIntStateOf(missionRepo.getTotalXp()) }
    var badges by remember { mutableStateOf(missionRepo.getBadges()) }
    val rank = RunMissionLogic.rankForXp(totalXp)

    fun refreshRepo() {
        dailyMissions = missionRepo.getDailyMissions()
        achievements = missionRepo.getAchievements()
        totalCoins = missionRepo.getTotalCoins()
        totalXp = missionRepo.getTotalXp()
        badges = missionRepo.getBadges()
    }

    LaunchedEffect(Unit) { refreshRepo() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D1B2A), Color(0xFF1B263B), Color(0xFF284B63))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Bar + Rank & Coins
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(38.dp).background(Color(0xFF1B263B), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "BANGLA RUN HUB",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Rank $rank • $totalXp XP • ${badges.size} Badges",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF80D8FF)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xAA0A1624),
                    border = BorderStroke(1.dp, Color(0xFFFFD700))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text("$totalCoins", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Compact Hub Tabs: Cities | Daily | Challenges | Badges
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tabs = listOf("Maps", "Daily", "Challenges", "Trophies")
                tabs.forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) Color(0xFFFFB300) else Color(0xFF132238),
                        border = BorderStroke(1.dp, if (active) Color.White else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1f).clickable { selectedTab = idx }
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.Black else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 8.dp).wrapContentWidth(Alignment.CenterHorizontally)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        CityCard(CityType.PADMA_BRIDGE, Icons.Rounded.DirectionsCar, Color(0xFF0288D1), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.PADMA_BRIDGE, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.BANGLADESHI_VILLAGE, Icons.Rounded.Agriculture, Color(0xFF66BB6A), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.BANGLADESHI_VILLAGE, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.DHAKA, Icons.Rounded.DirectionsBus, Color(0xFFE94560), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.DHAKA, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.RAJBARI, Icons.Rounded.Park, Color(0xFF4CAF50), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.RAJBARI, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.GAZIPUR, Icons.Rounded.Factory, Color(0xFFFF9800), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.GAZIPUR, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.CHATTOGRAM, Icons.Rounded.Waves, Color(0xFF00ACC1), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.CHATTOGRAM, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.RANGPUR, Icons.Rounded.LocationCity, Color(0xFF8E24AA), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.RANGPUR, SpecialChallengeType.NONE)
                        }
                        CityCard(CityType.RANGAMATI, Icons.Rounded.Sailing, Color(0xFF00897B), Modifier.fillMaxWidth().height(138.dp)) {
                            onSelectCity(CityType.RANGAMATI, SpecialChallengeType.NONE)
                        }
                    }
                    1 -> {
                        Text(
                            text = "DAILY MISSIONS • Refreshes Daily (${missionRepo.todayKey()})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )
                        dailyMissions.forEach { m ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF101C2C),
                                border = BorderStroke(1.5.dp, if (m.isComplete) Color(0xFF69F0AE) else Color(0xFF3949AB))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(m.kind.title, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                                        Text("+${m.kind.rewardCoins}c • +${m.kind.rewardXp} XP", color = Color(0xFFFFD700), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    LinearProgressIndicator(
                                        progress = { m.ratio },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = if (m.isComplete) Color(0xFF69F0AE) else Color(0xFF40C4FF),
                                        trackColor = Color.DarkGray
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${m.progress} / ${m.kind.target} ${m.kind.unit}", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                                        when {
                                            m.claimed -> Text("CLAIMED ✓", color = Color(0xFF69F0AE), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall)
                                            m.isComplete -> Button(
                                                onClick = {
                                                    if (missionRepo.claimDailyMission(m.slotIndex)) refreshRepo()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                            ) { Text("CLAIM", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall) }
                                            else -> Text("IN PROGRESS", color = Color(0xFF80D8FF), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        Text(
                            text = "SPECIAL RAILWAY & COIN CHALLENGES",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )
                        SpecialChallengeType.entries.filter { it != SpecialChallengeType.NONE }.forEach { ch ->
                            val done = missionRepo.isSpecialChallengeCompleted(ch)
                            val mapCity = if (ch == SpecialChallengeType.RAILWAY_RUSH || ch == SpecialChallengeType.ROOF_RUNNER) {
                                CityType.BANGLADESHI_VILLAGE
                            } else CityType.DHAKA
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF101C2C),
                                border = BorderStroke(1.5.dp, if (done) Color(0xFF69F0AE) else Color(0xFFFF9800))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(ch.title, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                                        Text(ch.subtitle, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                                        Text("Goal: ${ch.targetLabel} • +${ch.rewardCoins}c • +${ch.rewardXp} XP", color = Color(0xFFFFD700), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { onSelectCity(mapCity, ch) },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (done) Color(0xFF2E7D32) else Color(0xFFFF9800)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(if (done) "REPLAY" else "PLAY", color = Color.Black, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = "RUN MODE ACHIEVEMENTS (${achievements.count { it.unlocked }}/${achievements.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )
                        achievements.forEach { ach ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF101C2C),
                                border = BorderStroke(1.dp, if (ach.unlocked) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.2f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(ach.title, color = if (ach.unlocked) Color(0xFF69F0AE) else Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                        Text(if (ach.claimed) "CLAIMED" else "+${ach.rewardCoins}c", color = Color(0xFFFFD700), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("${ach.description} (${ach.current}/${ach.target})", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                                    LinearProgressIndicator(
                                        progress = { ach.ratio },
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                        color = if (ach.unlocked) Color(0xFF69F0AE) else Color(0xFFFFB300),
                                        trackColor = Color.DarkGray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CityCard(
    city: CityType,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101C2C)),
        border = BorderStroke(2.dp, accentColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.2f),
                border = BorderStroke(2.dp, accentColor),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(city.cityName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(city.description, style = MaterialTheme.typography.bodySmall, color = Color.LightGray, maxLines = 2)
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onSelect,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text("RUN IN ${city.cityName}", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

