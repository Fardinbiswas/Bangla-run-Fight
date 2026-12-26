package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.R
import com.example.friendsfight.game.AudioManager
import com.example.friendsfight.game.GraphicsQualityMode
import com.example.friendsfight.game.GraphicsSettingsRepository
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.game.SuperQualityTier
import com.example.friendsfight.update.GitHubUpdateChecker
import com.example.friendsfight.update.UpdateCheckResult
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val audioManager = remember { AudioManager(context) }
    val graphicsRepo = remember { GraphicsSettingsRepository(context) }
    var selectedGraphicsMode by remember { mutableStateOf(graphicsRepo.getMode()) }
    var selectedSuperTier by remember { mutableStateOf(graphicsRepo.getSuperTier()) }
    var showFpsIndicator by remember { mutableStateOf(graphicsRepo.isShowFpsEnabled()) }
    val resolvedAutoTier = remember { graphicsRepo.resolveEffectiveSuperTier(SuperQualityTier.AUTO) }
    val lowRamWarning = remember { graphicsRepo.getLowEndWarning() }

    var musicMuted by remember { mutableStateOf(audioManager.isMusicMuted()) }
    var soundMuted by remember { mutableStateOf(audioManager.isSoundMuted()) }
    var voiceEnabled by remember { mutableStateOf(audioManager.isVoiceAnnouncementsEnabled()) }
    var musicVolume by remember { mutableFloatStateOf(audioManager.getMusicVolume()) }
    var sfxVolume by remember { mutableFloatStateOf(audioManager.getSfxVolume()) }
    var voiceVolume by remember { mutableFloatStateOf(audioManager.getVoiceVolume()) }

    var playerName by remember { mutableStateOf(repository.getPlayerName() ?: "Player") }
    var showEditDialog by remember { mutableStateOf(false) }
    var editedNameInput by remember { mutableStateOf("") }

    val installedVersion = remember { GitHubUpdateChecker.getInstalledVersion(context) }
    val scope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }
    var manualUpdateAvailable by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }

    if (manualUpdateAvailable != null) {
        UpdateDialog(
            update = manualUpdateAvailable!!,
            onSkip = { manualUpdateAvailable = null }
        )
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = Color(0xFF161B33),
            title = {
                Text(
                    text = "EDIT PLAYER NAME",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your display name throughout the game:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.LightGray
                    )
                    OutlinedTextField(
                        value = editedNameInput,
                        onValueChange = { editedNameInput = it },
                        singleLine = true,
                        placeholder = { Text("e.g. Fardin, Riya") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFFD700),
                            unfocusedBorderColor = Color.Gray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editedNameInput.trim().isNotBlank()) {
                            val newName = editedNameInput.trim()
                            repository.setPlayerName(newName)
                            playerName = newName
                            showEditDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("CANCEL", color = Color.LightGray)
                }
            }
        )
    }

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
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF1F4068), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    text = "SETTINGS & AUDIO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Player Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161D36)),
                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF2E7D32)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PLAYER PROFILE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = playerName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            editedNameInput = playerName
                            showEditDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F3460)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("EDIT", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Graphics Settings Card: Existing Graphics vs Super Graphics (with real preview images!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161D36)),
                border = BorderStroke(1.2.dp, Color(0xFFFFD700).copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFFD700))
                        Column {
                            Text(
                                text = "GRAPHICS SETTINGS",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Switch anytime • Saves permanently without losing game progress",
                                fontSize = 11.sp,
                                color = Color.LightGray
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GraphicsModeOptionCard(
                            mode = GraphicsQualityMode.EXISTING,
                            previewResId = R.drawable.graphics_preview_existing,
                            selected = selectedGraphicsMode == GraphicsQualityMode.EXISTING,
                            onClick = {
                                selectedGraphicsMode = GraphicsQualityMode.EXISTING
                                graphicsRepo.setMode(GraphicsQualityMode.EXISTING)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GraphicsModeOptionCard(
                            mode = GraphicsQualityMode.SUPER,
                            previewResId = R.drawable.graphics_preview_super,
                            selected = selectedGraphicsMode == GraphicsQualityMode.SUPER,
                            onClick = {
                                selectedGraphicsMode = GraphicsQualityMode.SUPER
                                graphicsRepo.setMode(GraphicsQualityMode.SUPER)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (selectedGraphicsMode == GraphicsQualityMode.SUPER) {
                        Text(
                            text = "SUPER QUALITY TIER (Device RAM Auto: ${resolvedAutoTier.label})",
                            fontSize = 10.sp,
                            color = Color(0xFF80D8FF),
                            fontWeight = FontWeight.Bold
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SuperQualityTier.entries.forEach { tier ->
                                val isSel = selectedSuperTier == tier
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) Color(0xFF2E7D32) else Color(0xFF0E1528),
                                    border = BorderStroke(1.dp, if (isSel) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f).clickable {
                                        selectedSuperTier = tier
                                        graphicsRepo.setSuperTier(tier)
                                    }
                                ) {
                                    Text(
                                        text = tier.label,
                                        fontSize = 9.5.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Optional FPS Indicator", fontSize = 11.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = showFpsIndicator,
                            onCheckedChange = {
                                showFpsIndicator = it
                                graphicsRepo.setShowFpsEnabled(it)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700), checkedTrackColor = Color(0xFF2E7D32))
                        )
                    }

                    if (selectedGraphicsMode == GraphicsQualityMode.SUPER && lowRamWarning != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x55FF8F00),
                            border = BorderStroke(1.dp, Color(0xFFFFCA28)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠ $lowRamWarning",
                                fontSize = 11.sp,
                                color = Color(0xFFFFE082),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Audio Controls & Volume Sliders
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161D36)),
                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (musicMuted) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color(0xFFFFD700)
                            )
                            Column {
                                Text(text = "Background Music", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(text = "Action & running soundtracks", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                        Switch(
                            checked = !musicMuted,
                            onCheckedChange = { isChecked ->
                                musicMuted = !isChecked
                                audioManager.setMusicMuted(musicMuted)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700), checkedTrackColor = Color(0xFFE94560))
                        )
                    }

                    VolumeSliderRow(
                        label = "Music Volume",
                        value = musicVolume,
                        enabled = !musicMuted,
                        onValueChange = {
                            musicVolume = it
                            audioManager.setMusicVolume(it)
                        }
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (soundMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = Color(0xFFFFD700)
                            )
                            Column {
                                Text(text = "Sound Effects & Voice", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(text = "Combat hits, horns & Bengali voice", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                        Switch(
                            checked = !soundMuted,
                            onCheckedChange = { isChecked ->
                                soundMuted = !isChecked
                                audioManager.setSoundMuted(soundMuted)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700), checkedTrackColor = Color(0xFFE94560))
                        )
                    }

                    VolumeSliderRow(
                        label = "SFX Volume",
                        value = sfxVolume,
                        enabled = !soundMuted,
                        onValueChange = {
                            sfxVolume = it
                            audioManager.setSfxVolume(it)
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(imageVector = Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Color(0xFFFFD700))
                            Column {
                                Text(text = "Bengali Voice Announcements", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(text = "Natural bn-BD voice + human clip support", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                        Switch(
                            checked = voiceEnabled && !soundMuted,
                            enabled = !soundMuted,
                            onCheckedChange = { isChecked ->
                                voiceEnabled = isChecked
                                audioManager.setVoiceAnnouncementsEnabled(isChecked)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700), checkedTrackColor = Color(0xFF2E7D32))
                        )
                    }

                    VolumeSliderRow(
                        label = "Bengali Voice Volume",
                        value = voiceVolume,
                        enabled = !soundMuted && voiceEnabled,
                        onValueChange = {
                            voiceVolume = it
                            audioManager.setVoiceVolume(it)
                        }
                    )

                    Button(
                        onClick = {
                            audioManager.playSoundEffect("powerup_pickup")
                            audioManager.speakBangla("দৌড়া পাগলা, দৌড়া!")
                        },
                        enabled = !soundMuted && voiceEnabled,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("TEST BENGALI VOICE & SFX", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // App Version & Manual GitHub Update Check
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131D38)),
                border = BorderStroke(1.2.dp, Color(0xFF40C4FF).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Bangla City Protector",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Version ${installedVersion.versionName} (build ${installedVersion.versionCode})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.LightGray
                            )
                        }
                        Button(
                            onClick = {
                                checkingUpdate = true
                                updateStatusText = "Checking GitHub releases..."
                                scope.launch {
                                    when (val res = GitHubUpdateChecker.checkForUpdate(context)) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            manualUpdateAvailable = res
                                            updateStatusText = "Update ${res.release.tagName} available!"
                                        }
                                        is UpdateCheckResult.UpToDate -> {
                                            updateStatusText = "You are on the latest version (v${res.currentVersion})."
                                        }
                                        is UpdateCheckResult.IgnoredNonStable -> {
                                            updateStatusText = "No new stable release available."
                                        }
                                        is UpdateCheckResult.Error -> {
                                            updateStatusText = res.message
                                        }
                                    }
                                    checkingUpdate = false
                                }
                            },
                            enabled = !checkingUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (checkingUpdate) "CHECKING..." else "CHECK UPDATE", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (updateStatusText.isNotEmpty()) {
                        Text(
                            text = updateStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF80D8FF)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphicsModeOptionCard(
    mode: GraphicsQualityMode,
    previewResId: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) Color(0xFFFFD700) else Color.White.copy(alpha = 0.22f)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF1E2D52) else Color(0xFF0E1528),
        border = BorderStroke(if (selected) 2.2.dp else 1.dp, borderColor),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(9.dp))) {
                Image(
                    painter = painterResource(id = previewResId),
                    contentDescription = mode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (mode == GraphicsQualityMode.SUPER) Color(0xFFE94560) else Color(0xCC263238),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                ) {
                    Text(
                        text = mode.badge,
                        fontSize = 8.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) Color(0xFF69F0AE) else Color.Gray,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = mode.title,
                    fontSize = 12.sp,
                    color = if (selected) Color(0xFFFFD700) else Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = mode.subtitle,
                fontSize = 9.5.sp,
                color = Color.LightGray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 12.sp
            )
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = if (enabled) Color.White else Color.Gray)
            Text(text = "${(value * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFFD700))
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFFFD700),
                activeTrackColor = Color(0xFFE94560),
                inactiveTrackColor = Color.DarkGray
            )
        )
    }
}
