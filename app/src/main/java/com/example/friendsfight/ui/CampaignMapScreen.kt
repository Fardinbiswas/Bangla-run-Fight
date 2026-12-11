package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.unit.dp
import com.example.friendsfight.game.LevelConfig
import com.example.friendsfight.game.LevelRepository

@Composable
fun CampaignMapScreen(
    onSelectLevel: (LevelConfig) -> Unit,
    onFreeBattleClick: () -> Unit,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { LevelRepository(context) }
    var maxUnlocked by remember { mutableIntStateOf(repository.getMaxUnlockedLevel()) }
    var totalCoins by remember { mutableIntStateOf(repository.getTotalCoins()) }

    LaunchedEffect(Unit) {
        maxUnlocked = repository.getMaxUnlockedLevel()
        totalCoins = repository.getTotalCoins()
    }

    val levels = remember { (1..100).map { repository.getLevelConfig(it) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F0C29),
                        Color(0xFF302B63),
                        Color(0xFF24243E)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp)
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
                            .background(Color(0xFF1f4068), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "CAMPAIGN MAP",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Progress: $maxUnlocked / 100 Levels Unlocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Coins Badge
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1f4068),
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

                    // Free Battle button
                    IconButton(
                        onClick = onFreeBattleClick,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFFe94560), CircleShape)
                    ) {
                        Icon(Icons.Rounded.SportsKabaddi, contentDescription = "Free Battle", tint = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 100 Levels Scrollable Grid (Optimized 6 columns for Landscape)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(levels) { levelConfig ->
                    val isUnlocked = levelConfig.levelNumber <= maxUnlocked
                    val stars = repository.getStarsEarned(levelConfig.levelNumber)
                    val isBoss = levelConfig.levelNumber == 100

                    LevelCard(
                        config = levelConfig,
                        isUnlocked = isUnlocked,
                        stars = stars,
                        isBoss = isBoss,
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
}

@Composable
fun LevelCard(
    config: LevelConfig,
    isUnlocked: Boolean,
    stars: Int,
    isBoss: Boolean,
    onClick: () -> Unit
) {
    val cardColor = when {
        isBoss -> Color(0xFFD32F2F).copy(alpha = 0.4f)
        isUnlocked -> config.villain.primaryColor.copy(alpha = 0.3f)
        else -> Color.DarkGray.copy(alpha = 0.2f)
    }

    val borderColor = when {
        isBoss -> Color(0xFFFF5252)
        isUnlocked -> Color(0xFFFFD700)
        else -> Color.Gray.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clickable(enabled = isUnlocked, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (isBoss) 3.dp else 2.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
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
                        text = config.difficultyTier.label.take(4).uppercase(),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnlocked) Color(0xFFFFD700) else Color.Gray,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!isUnlocked) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(16.dp))
                } else if (isBoss) {
                    Icon(Icons.Rounded.Whatshot, contentDescription = "Boss", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = config.villain.name.substringBefore(" "),
                style = MaterialTheme.typography.bodySmall,
                color = if (isUnlocked) Color.LightGray else Color.DarkGray,
                maxLines = 1
            )

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(3) { index ->
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (index < stars) Color(0xFFFFD700) else Color.DarkGray.copy(alpha = 0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
