package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.EnemyRoster300
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.LevelRepository
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.game.getAllPlayableCharacters

@Composable
fun CharacterSelectionScreen(
    onSelectVillain: ((Fighter) -> Unit)? = null,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val levelRepo = remember { LevelRepository(context) }
    var selectedHeroId by remember { mutableStateOf(repository.getSelectedCharacterId()) }
    val playableCharacters = remember {
        val unlockedIds = levelRepo.getUnlockedBonusCharacterIds()
        val unlockedBonus = EnemyRoster300.bonusUnlockableHeroes.filter { it.id in unlockedIds }
        val showcaseEnemies = if (onSelectVillain != null) {
            listOf(
                EnemyRoster300.alienEnemies[1],
                EnemyRoster300.creatureEnemies[6]
            )
        } else emptyList()
        getAllPlayableCharacters() + unlockedBonus + showcaseEnemies
    }
    var inspectedChar by remember {
        mutableStateOf(playableCharacters.find { it.id == selectedHeroId } ?: playableCharacters.first())
    }
    var manualRotationAngle by remember { mutableFloatStateOf(16f) }
    var previewAnim by remember { mutableStateOf(CharacterAnimState.IDLE) }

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
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            text = "3D CHARACTER STUDIO & FIGHT SELECT",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Active Hero: ${playableCharacters.find { it.id == selectedHeroId }?.name ?: "Riya"} • Drag 3D model to rotate 360°",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF69F0AE)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2E7D32)
                ) {
                    Text(
                        text = "${playableCharacters.size} FIGHTERS READY",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Landscape Split: Left 3D Turntable Stage | Right Character Grid + Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left: Real 3D OpenGL Preview Stage
                Card(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                manualRotationAngle += dragAmount * 0.5f
                            }
                        },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1326)),
                    border = BorderStroke(2.dp, inspectedChar.accentColor)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CharacterPreviewGLView(
                            character = inspectedChar,
                            rotationDegrees = manualRotationAngle,
                            animState = previewAnim,
                            isCombatStance = previewAnim == CharacterAnimState.IDLE,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Pose Toggle Row at top of 3D view
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                "IDLE" to CharacterAnimState.IDLE,
                                "RUN" to CharacterAnimState.RUNNING,
                                "KICK" to CharacterAnimState.KICKING,
                                "WIN" to CharacterAnimState.VICTORY
                            ).forEach { (label, state) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (previewAnim == state) Color(0xFFFFD700) else Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier.clickable { previewAnim = state }
                                ) {
                                    Text(
                                        text = label,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (previewAnim == state) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Name & Stats Footer on 3D Stage
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, Color(0xFFFFD700)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                                .fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = inspectedChar.name.uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "HP ${inspectedChar.maxHealth.toInt()} • ATK ${inspectedChar.attackPower.toInt()} • DEF ${inspectedChar.defense.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Right: Character Grid & Action Buttons
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(playableCharacters) { character ->
                            val isHero = character.id == selectedHeroId
                            val isInspected = character.id == inspectedChar.id
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .clickable {
                                        inspectedChar = character
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isInspected -> Color(0xFF1F4068)
                                        isHero -> Color(0xFF1B5E20)
                                        else -> character.primaryColor.copy(alpha = 0.28f)
                                    }
                                ),
                                border = BorderStroke(
                                    if (isInspected) 2.5.dp else 1.2.dp,
                                    if (isInspected) Color(0xFFFFD700) else character.accentColor.copy(alpha = 0.7f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CharacterAvatarBadge(character = character)

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = character.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = when {
                                                isHero -> "MY HERO"
                                                character.id == "fardin" || character.id == "riya" -> "CUSTOM 3D"
                                                else -> "3D FIGHTER"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isHero) Color(0xFF69F0AE) else Color(0xFFFFD700),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }

                                    if (isHero) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected Hero",
                                            tint = Color(0xFF69F0AE),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Action Bar: Set as My Hero / Start 1v1 Quick Fight vs Inspected Character
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedHeroId = inspectedChar.id
                                repository.setSelectedCharacterId(inspectedChar.id)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedHeroId == inspectedChar.id) Color(0xFF2E7D32) else Color(0xFF0F3460)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedHeroId == inspectedChar.id) "HERO ACTIVE" else "PLAY AS ${inspectedChar.name.uppercase()}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        if (onSelectVillain != null) {
                            Button(
                                onClick = { onSelectVillain(inspectedChar) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Icon(Icons.Rounded.SportsKabaddi, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "FIGHT VS ${inspectedChar.name.uppercase()}",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterAvatarBadge(character: Fighter, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = character.primaryColor,
        border = BorderStroke(2.dp, character.accentColor)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            character.accentColor.copy(alpha = 0.25f),
                            character.primaryColor
                        )
                    )
                )
        ) {
            Text(
                text = character.name.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = if (character.id == "riya") Color(0xFF1A1A1A) else Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
