package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.friendsfight.game.*

/**
 * Modern compact landscape Campaign Map preserving all 300 levels, 6 chapters,
 * stars, boss nodes, unlock rules, coins, and achievements.
 * Styled after a sunlit Bangladeshi scenic route with glowing circular digital level nodes.
 */
@Composable
fun CampaignMapScreen(
    onSelectLevel: (LevelConfig) -> Unit,
    onFreeBattleClick: () -> Unit,
    onOpenWeaponShop: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("friends_fight_prefs", android.content.Context.MODE_PRIVATE) }
    val repository = remember { LevelRepository(context) }
    var maxUnlocked by remember { mutableIntStateOf(repository.getMaxUnlockedLevel()) }
    var totalCoins by remember { mutableIntStateOf(repository.getTotalCoins()) }
    var selectedChapter by remember { mutableStateOf(ChapterInfo.forLevel(maxUnlocked)) }
    var showAchievements by remember { mutableStateOf(false) }
    var chapterIntroToShow by remember { mutableStateOf<ChapterInfo?>(null) }

    LaunchedEffect(Unit) {
        repository.evaluateAndAwardAchievements()
        maxUnlocked = repository.getMaxUnlockedLevel()
        totalCoins = repository.getTotalCoins()
    }

    LaunchedEffect(selectedChapter, maxUnlocked) {
        val unlocked = maxUnlocked >= selectedChapter.startLevel
        val key = "seen_chapter_intro_${selectedChapter.chapterNumber}"
        if (unlocked && selectedChapter.chapterNumber > 1 && !prefs.getBoolean(key, false)) {
            chapterIntroToShow = selectedChapter
            prefs.edit().putBoolean(key, true).apply()
        }
    }

    val levels = remember(selectedChapter) { repository.getLevelsForChapter(selectedChapter) }
    val worldThemes = remember(selectedChapter) {
        ArenaTheme.entries.filter { it.worldNumber == selectedChapter.chapterNumber }
    }
    var focusedLevel by remember(selectedChapter) {
        mutableStateOf(levels.firstOrNull { it.levelNumber == maxUnlocked } ?: levels.first())
    }
    val totalStars = remember(maxUnlocked, totalCoins) {
        (1..LevelRepository.MAX_LEVEL).sumOf { repository.getStarsEarned(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Distinct world-themed backdrop switching live with the selected chapter (Worlds 1..6)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val skyGradient = when (selectedChapter.chapterNumber) {
                1 -> listOf(Color(0xFF4A2545), Color(0xFFD96B43), Color(0xFFF6A254), Color(0xFF2B4C2C)) // Sunset Dhaka harbor & green riverside
                2 -> listOf(Color(0xFF0E1D33), Color(0xFF1F3B5C), Color(0xFF3E4C5E), Color(0xFF1C242B)) // Elite steel headquarters & stadium night
                3 -> listOf(Color(0xFF0B1026), Color(0xFF1D1B4B), Color(0xFF006064), Color(0xFF0A192F)) // Alien invasion sky & neon horizon
                4 -> listOf(Color(0xFF0B1E12), Color(0xFF1B3A24), Color(0xFF2D471F), Color(0xFF10190E)) // Primal dark jungle & misty swamp
                5 -> listOf(Color(0xFF1E081C), Color(0xFF521226), Color(0xFFB7361E), Color(0xFF21080B)) // Volcanic alien/monster legion
                else -> listOf(Color(0xFF090418), Color(0xFF1E0B42), Color(0xFF4A148C), Color(0xFF120624)) // Cosmic final boss dimension
            }
            drawRect(brush = Brush.verticalGradient(colors = skyGradient, startY = 0f, endY = h))

            val terrainColor = when (selectedChapter.chapterNumber) {
                1 -> Color(0xFF2C6B2F).copy(alpha = 0.72f)
                2 -> Color(0xFF263238).copy(alpha = 0.85f)
                3 -> Color(0xFF14213D).copy(alpha = 0.84f)
                4 -> Color(0xFF132A13).copy(alpha = 0.88f)
                5 -> Color(0xFF3E0A14).copy(alpha = 0.85f)
                else -> Color(0xFF190A2E).copy(alpha = 0.86f)
            }
            val hills = Path().apply {
                moveTo(0f, h * 0.44f)
                cubicTo(w * 0.25f, h * 0.22f, w * 0.55f, h * 0.44f, w * 0.80f, h * 0.24f)
                cubicTo(w * 0.90f, h * 0.18f, w * 0.96f, h * 0.26f, w, h * 0.28f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hills, color = terrainColor)

            // Chapter-unique iconic landmarks
            when (selectedChapter.chapterNumber) {
                1 -> {
                    val river = Path().apply {
                        moveTo(w * 0.62f, h * 0.34f)
                        cubicTo(w * 0.54f, h * 0.56f, w * 0.84f, h * 0.68f, w * 0.68f, h)
                        lineTo(w * 0.82f, h)
                        cubicTo(w * 0.96f, h * 0.66f, w * 0.64f, h * 0.54f, w * 0.70f, h * 0.34f)
                        close()
                    }
                    drawPath(river, color = Color(0xFFFFB74D).copy(alpha = 0.42f))
                    val mx = w * 0.72f; val my = h * 0.26f
                    drawRect(Color.White.copy(alpha = 0.32f), topLeft = Offset(mx - 12f, my - 34f), size = androidx.compose.ui.geometry.Size(5f, 38f))
                    drawRect(Color.White.copy(alpha = 0.32f), topLeft = Offset(mx - 2f, my - 46f), size = androidx.compose.ui.geometry.Size(6f, 50f))
                    drawRect(Color.White.copy(alpha = 0.32f), topLeft = Offset(mx + 10f, my - 34f), size = androidx.compose.ui.geometry.Size(5f, 38f))
                }
                2 -> {
                    // Stadium floodlight towers & steel girders
                    for (fx in floatArrayOf(0.18f, 0.82f)) {
                        drawRect(Color(0xFF90A4AE).copy(alpha = 0.40f), topLeft = Offset(w * fx, h * 0.14f), size = androidx.compose.ui.geometry.Size(8f, h * 0.36f))
                        drawCircle(Color(0xFFFFF59D).copy(alpha = 0.32f), radius = 34f, center = Offset(w * fx + 4f, h * 0.14f))
                    }
                }
                3 -> {
                    // Hovering alien saucer + cyan tractor beam
                    drawOval(Color(0xFF00E5FF).copy(alpha = 0.18f), topLeft = Offset(w * 0.62f, h * 0.14f), size = androidx.compose.ui.geometry.Size(170f, 34f))
                    drawRect(Color(0xFF00E5FF).copy(alpha = 0.12f), topLeft = Offset(w * 0.67f, h * 0.18f), size = androidx.compose.ui.geometry.Size(70f, h * 0.38f))
                }
                4 -> {
                    // Glowing moon & fireflies in dark primal jungle
                    drawCircle(Color(0xFFB2FF59).copy(alpha = 0.25f), radius = 42f, center = Offset(w * 0.78f, h * 0.18f))
                    for (i in 0..10) {
                        drawCircle(Color(0xFF76FF03).copy(alpha = 0.35f), radius = 4f, center = Offset(w * (0.1f + i * 0.08f), h * (0.30f + (i % 3) * 0.16f)))
                    }
                }
                5 -> {
                    // Volcanic caldera glow & floating embers
                    drawCircle(Color(0xFFFF5722).copy(alpha = 0.28f), radius = 68f, center = Offset(w * 0.22f, h * 0.28f))
                    for (i in 0..9) {
                        drawCircle(Color(0xFFFF9100).copy(alpha = 0.45f), radius = 3.5f, center = Offset(w * (0.08f + i * 0.09f), h * (0.20f + (i % 4) * 0.12f)))
                    }
                }
                else -> {
                    // Ringed cosmic planet & starfield
                    drawCircle(Color(0xFF7C4DFF).copy(alpha = 0.35f), radius = 56f, center = Offset(w * 0.76f, h * 0.22f))
                    drawOval(Color(0xFFFFD700).copy(alpha = 0.40f), topLeft = Offset(w * 0.66f, h * 0.20f), size = androidx.compose.ui.geometry.Size(170f, 24f), style = Stroke(width = 4f))
                    for (i in 0..18) {
                        drawCircle(Color.White.copy(alpha = 0.55f), radius = 2.2f, center = Offset(w * ((i * 53 % 100) / 100f), h * ((i * 29 % 45) / 100f)))
                    }
                }
            }

            // Winding glowing campaign route path
            val road = Path().apply {
                moveTo(w * 0.08f, h * 0.82f)
                cubicTo(w * 0.30f, h * 0.45f, w * 0.60f, h * 0.90f, w * 0.92f, h * 0.46f)
            }
            drawPath(road, color = selectedChapter.themeColor.copy(alpha = 0.24f), style = Stroke(width = 36f))
            drawPath(
                road,
                color = selectedChapter.themeColor.copy(alpha = 0.65f),
                style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 16f)))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Top Bar (matching Image 2 bottom-left)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(34.dp).background(Color(0xBB0D1B2A), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xBB0D1B2A),
                        border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Campaign Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${selectedChapter.title} (${selectedChapter.startLevel}-${selectedChapter.endLevel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Stars Badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xBB0D1B2A),
                        border = BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(15.dp))
                            Text("$totalStars", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    // Coins Badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xBB0D1B2A),
                        border = BorderStroke(1.dp, Color(0xFF69F0AE))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(15.dp))
                            Text("$totalCoins", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    IconButton(onClick = { showAchievements = true }, modifier = Modifier.size(32.dp).background(Color(0xCC283593), CircleShape)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "Achievements", tint = Color(0xFFFFD700), modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onOpenWeaponShop, modifier = Modifier.size(32.dp).background(Color(0xCC2E7D32), CircleShape)) {
                        Icon(Icons.Rounded.Store, contentDescription = "Weapon Shop", tint = Color(0xFFFFD700), modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onFreeBattleClick, modifier = Modifier.size(32.dp).background(Color(0xCCE94560), CircleShape)) {
                        Icon(Icons.Rounded.SportsKabaddi, contentDescription = "Quick Fight", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // Compact Sub-Environment Strip showing the 5 distinct zones inside this chapter
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                worldThemes.forEachIndexed { idx, theme ->
                    val rangeStart = selectedChapter.startLevel + idx * 10
                    val rangeEnd = rangeStart + 9
                    val isActiveBand = focusedLevel.arenaTheme == theme
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActiveBand) selectedChapter.themeColor.copy(alpha = 0.88f) else Color(0xAA0D1B2A),
                        border = BorderStroke(1.dp, if (isActiveBand) Color.White else selectedChapter.themeColor.copy(alpha = 0.55f)),
                        modifier = Modifier.clickable {
                            levels.firstOrNull { it.levelNumber == rangeStart }?.let { focusedLevel = it }
                        }
                    ) {
                        Text(
                            text = "$rangeStart-$rangeEnd: ${theme.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActiveBand) Color.Black else Color.White,
                            fontWeight = if (isActiveBand) FontWeight.ExtraBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Main Area: Compact Circular Digital Level Nodes Grid (10 columns in landscape!)
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = Color(0x450A1420),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(10),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(levels, key = { it.levelNumber }) { levelConfig ->
                        val isUnlocked = levelConfig.levelNumber <= maxUnlocked
                        val isCurrent = levelConfig.levelNumber == maxUnlocked
                        val isSelected = levelConfig.levelNumber == focusedLevel.levelNumber
                        val stars = repository.getStarsEarned(levelConfig.levelNumber)

                        CompactLevelNode(
                            config = levelConfig,
                            isUnlocked = isUnlocked,
                            isCurrent = isCurrent,
                            isSelected = isSelected,
                            stars = stars,
                            onClick = {
                                focusedLevel = levelConfig
                                if (isUnlocked) {
                                    onSelectLevel(levelConfig)
                                }
                            }
                        )
                    }
                }
            }

            // Bottom Strip: Selected Level Preview + Chapter Pagination (< 1 2 3 4 5 6 >)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Selected level quick-info pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC0E182B),
                    border = BorderStroke(1.dp, selectedChapter.themeColor.copy(alpha = 0.8f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isFocUnlocked = focusedLevel.levelNumber <= maxUnlocked
                        Text(
                            text = "Lv.${focusedLevel.levelNumber}: ${focusedLevel.villain.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${focusedLevel.arenaTheme.displayName} • +${focusedLevel.coinReward}c",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF80D8FF),
                            maxLines = 1
                        )
                        if (isFocUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFFB300),
                                modifier = Modifier.clickable { onSelectLevel(focusedLevel) }
                            ) {
                                Text(
                                    text = "PLAY ▶",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Chapter pagination arrows & numbered pills (matching Image 2/3!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val chList = ChapterInfo.entries
                    val curIdx = chList.indexOf(selectedChapter)
                    IconButton(
                        onClick = { if (curIdx > 0) selectedChapter = chList[curIdx - 1] },
                        enabled = curIdx > 0,
                        modifier = Modifier.size(28.dp).background(Color(0xBB0D1B2A), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Prev Chapter", tint = if (curIdx > 0) Color.White else Color.Gray, modifier = Modifier.size(14.dp))
                    }
                    chList.forEach { ch ->
                        val active = ch == selectedChapter
                        val unlocked = maxUnlocked >= ch.startLevel
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Color(0xFFFFB300) else Color(0xBB0D1B2A),
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) Color.White else if (unlocked) ch.themeColor else Color.DarkGray
                            ),
                            modifier = Modifier.clickable { selectedChapter = ch }
                        ) {
                            Text(
                                text = "${ch.chapterNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.Black else if (unlocked) Color.White else Color.Gray,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (curIdx < chList.lastIndex) selectedChapter = chList[curIdx + 1] },
                        enabled = curIdx < chList.lastIndex,
                        modifier = Modifier.size(28.dp).background(Color(0xBB0D1B2A), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next Chapter", tint = if (curIdx < chList.lastIndex) Color.White else Color.Gray, modifier = Modifier.size(14.dp))
                    }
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

    chapterIntroToShow?.let { ch ->
        Dialog(onDismissRequest = { chapterIntroToShow = null }) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1428)),
                border = BorderStroke(2.5.dp, ch.themeColor)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "NEW WORLD UNLOCKED!",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = ch.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ch.themeColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = ch.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Text(
                        text = "5 Distinct Sub-Arenas • Levels ${ch.startLevel}–${ch.endLevel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF80D8FF)
                    )
                    Button(
                        onClick = { chapterIntroToShow = null },
                        colors = ButtonDefaults.buttonColors(containerColor = ch.themeColor, contentColor = Color.Black)
                    ) {
                        Text("ENTER WORLD", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLevelNode(
    config: LevelConfig,
    isUnlocked: Boolean,
    isCurrent: Boolean,
    isSelected: Boolean,
    stars: Int,
    onClick: () -> Unit
) {
    val isBoss = config.isBossLevel || config.isChapterBoss
    val ringColor = when {
        isCurrent || isSelected -> Color(0xFFFFD700)
        config.isChapterBoss -> Color(0xFFFF1744)
        isBoss -> Color(0xFFFF5252)
        stars > 0 -> Color(0xFF69F0AE)
        isUnlocked -> Color(0xFF40C4FF)
        else -> Color(0xFF455A64)
    }
    val fillBrush = when {
        isBoss && isUnlocked -> Brush.radialGradient(listOf(Color(0xFFE53935), Color(0xFF6D0000)))
        isCurrent -> Brush.radialGradient(listOf(Color(0xFFFFD54F), Color(0xFFF57C00)))
        stars > 0 -> Brush.radialGradient(listOf(Color(0xFF2E7D32), Color(0xFF0E3311)))
        isUnlocked -> Brush.radialGradient(listOf(Color(0xFF1F4068), Color(0xFF0D1B2A)))
        else -> Brush.radialGradient(listOf(Color(0xFF263238), Color(0xFF12181C)))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (isBoss) 42.dp else 36.dp)
                .shadow(if (isCurrent || isBoss) 6.dp else 2.dp, CircleShape)
                .clip(CircleShape)
                .background(fillBrush)
                .border(if (isCurrent || isBoss || isSelected) 2.5.dp else 1.5.dp, ringColor, CircleShape)
        ) {
            if (!isUnlocked) {
                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.LightGray.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
            } else if (isBoss) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${config.levelNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "BOSS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.Black,
                        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.62f
                    )
                }
            } else {
                Text(
                    text = "${config.levelNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isCurrent) Color.Black else Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Compact 3-star progress row directly under each node
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.padding(top = 1.dp)) {
            repeat(3) { idx ->
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = if (idx < stars) Color(0xFFFFD700) else Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.size(9.dp)
                )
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
