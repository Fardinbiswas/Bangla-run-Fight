package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.friendsfight.game.*

@Composable
fun CampaignMapScreen(
    onSelectLevel: (LevelConfig) -> Unit,
    onFreeBattleClick: () -> Unit,
    onOpenWeaponShop: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { LevelRepository(context) }
    var maxUnlocked by remember { mutableIntStateOf(repository.getMaxUnlockedLevel()) }
    var totalCoins by remember { mutableIntStateOf(repository.getTotalCoins()) }
    var selectedChapter by remember { mutableStateOf(ChapterInfo.forLevel(maxUnlocked)) }
    var showAchievements by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        repository.evaluateAndAwardAchievements()
        maxUnlocked = repository.getMaxUnlockedLevel()
        totalCoins = repository.getTotalCoins()
    }

    // Load only the 50 levels of the active chapter (memory-optimized)
    val levels = remember(selectedChapter) { repository.getLevelsForChapter(selectedChapter) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D1E),
                        Color(0xFF1E2248),
                        Color(0xFF14182C)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFF1F4068), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "300-LEVEL CAMPAIGN MAP",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Unlocked: $maxUnlocked / ${LevelRepository.MAX_LEVEL} • ${selectedChapter.title} (${selectedChapter.subtitle})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.LightGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Achievements Button
                    IconButton(
                        onClick = { showAchievements = true },
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFF283593), CircleShape)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "Achievements", tint = Color(0xFFFFD700))
                    }

                    // Coins Badge
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1F4068),
                        border = BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                            Text(text = "$totalCoins", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Weapon Shop Button in Fighting Mode
                    IconButton(
                        onClick = onOpenWeaponShop,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFF2E7D32), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Store, contentDescription = "Weapon Shop", tint = Color(0xFFFFD700))
                    }

                    // Free Battle button
                    IconButton(
                        onClick = onFreeBattleClick,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFFE94560), CircleShape)
                    ) {
                        Icon(Icons.Rounded.SportsKabaddi, contentDescription = "Free Battle", tint = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 6 Chapter Selector Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChapterInfo.entries.forEach { chapter ->
                    val isSelected = chapter == selectedChapter
                    val chapterUnlocked = maxUnlocked >= chapter.startLevel
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) chapter.themeColor.copy(alpha = 0.28f) else Color(0xFF141A33),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) chapter.themeColor else if (chapterUnlocked) Color.White.copy(alpha = 0.25f) else Color.DarkGray
                        ),
                        modifier = Modifier.clickable { selectedChapter = chapter }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                text = "CH ${chapter.chapterNumber}: ${chapter.startLevel}-${chapter.endLevel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) Color(0xFFFFD700) else Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = chapter.title.substringAfter(": "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chapterUnlocked) Color.LightGray else Color.Gray
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 50 Levels per Chapter Grid (6 columns in landscape)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(levels, key = { it.levelNumber }) { levelConfig ->
                    val isUnlocked = levelConfig.levelNumber <= maxUnlocked
                    val stars = repository.getStarsEarned(levelConfig.levelNumber)

                    LevelCard(
                        config = levelConfig,
                        isUnlocked = isUnlocked,
                        stars = stars,
                        isBoss = levelConfig.isBossLevel,
                        isChapterBoss = levelConfig.isChapterBoss,
                        onClick = {
                            if (isUnlocked) {
                                onSelectLevel(levelConfig)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAchievements) {
        AchievementsDialog(
            achievements = repository.getAchievements(),
            onDismiss = { showAchievements = false }
        )
    }
}

@Composable
fun LevelCard(
    config: LevelConfig,
    isUnlocked: Boolean,
    stars: Int,
    isBoss: Boolean,
    isChapterBoss: Boolean = false,
    onClick: () -> Unit
) {
    val cardColor = when {
        isChapterBoss -> Color(0xFFB71C1C).copy(alpha = 0.55f)
        isBoss -> Color(0xFFD32F2F).copy(alpha = 0.38f)
        isUnlocked -> config.villain.primaryColor.copy(alpha = 0.30f)
        else -> Color.DarkGray.copy(alpha = 0.22f)
    }

    val borderColor = when {
        isChapterBoss -> Color(0xFFFFD700)
        isBoss -> Color(0xFFFF5252)
        isUnlocked -> config.chapter.themeColor
        else -> Color.Gray.copy(alpha = 0.4f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clickable(enabled = isUnlocked, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (isBoss) 2.5.dp else 1.5.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${config.levelNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isUnlocked) Color.White else Color.Gray,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isBoss) Color(0xFFFF5252) else Color.Black.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = when {
                            isChapterBoss -> "CH.BOSS"
                            isBoss -> "BOSS"
                            else -> config.villain.species.name.take(3)
                        },
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnlocked) Color(0xFFFFD700) else Color.Gray,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!isUnlocked) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(15.dp))
                } else if (isBoss) {
                    Icon(Icons.Rounded.Whatshot, contentDescription = "Boss", tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                }
            }

            Text(
                text = config.villain.name.substringBefore(" ("),
                style = MaterialTheme.typography.labelSmall,
                color = if (isUnlocked) Color.White else Color.DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = config.arenaTheme.displayName.substringBefore(" "),
                style = MaterialTheme.typography.labelSmall,
                color = if (isUnlocked) Color(0xFF80D8FF) else Color.DarkGray,
                maxLines = 1
            )

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(3) { index ->
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (index < stars) Color(0xFFFFD700) else Color.DarkGray.copy(alpha = 0.5f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementsDialog(
    achievements: List<AchievementDef>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF141B36)),
            border = BorderStroke(2.dp, Color(0xFFFFD700))
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACHIEVEMENTS & REWARDS",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(achievements) { ach ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (ach.unlocked) Color(0xFF1B5E20).copy(alpha = 0.35f) else Color(0xFF0E1326),
                            border = BorderStroke(1.dp, if (ach.unlocked) Color(0xFF69F0AE) else Color.Gray.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ach.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (ach.unlocked) Color(0xFF69F0AE) else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = ach.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.LightGray
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (ach.unlocked) Color(0xFFFFD700) else Color(0xFF1F2B4D)
                                ) {
                                    Text(
                                        text = if (ach.unlocked) "CLAIMED +${ach.rewardCoins}" else "+${ach.rewardCoins}",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ach.unlocked) Color.Black else Color(0xFFFFD700),
                                        fontWeight = FontWeight.Bold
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
