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
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.CheckCircle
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
import com.example.friendsfight.game.CharacterOutfit
import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.CustomizationRepository
import com.example.friendsfight.game.EnemyRoster300
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.LevelRepository
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.game.getAllPlayableCharacters

@Composable
fun CityRunCharacterSelectScreen(
    city: CityType,
    onSelectCharacter: (Fighter) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    val levelRepo = remember { LevelRepository(context) }
    val customRepo = remember { CustomizationRepository(context) }
    val outfit = remember { customRepo.getOutfit() }
    val characters = remember {
        val unlockedIds = levelRepo.getUnlockedBonusCharacterIds()
        val unlockedBonus = EnemyRoster300.bonusUnlockableHeroes.filter { it.id in unlockedIds }
        getAllPlayableCharacters() + unlockedBonus
    }
    var selectedChar by remember {
        val savedId = repository.getSelectedCharacterId()
        mutableStateOf(characters.find { it.id == savedId } ?: characters.first())
    }
    var rotationAngle by remember { mutableFloatStateOf(20f) }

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
            horizontalAlignment = Alignment.CenterHorizontally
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

                Column {
                    Text(
                        text = "RUNNER FOR ${city.cityName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Drag 3D preview to inspect • All ${characters.size} runners FREE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF69F0AE)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live 3D Runner Preview Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            rotationAngle += dragAmount * 0.55f
                        }
                    },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1326)),
                border = BorderStroke(2.dp, selectedChar.accentColor)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CharacterPreviewGLView(
                        character = CustomizationRepository.applyOutfitToFighter(selectedChar, outfit),
                        rotationDegrees = rotationAngle,
                        animState = CharacterAnimState.RUNNING,
                        outfit = outfit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color(0xFFFFD700)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = selectedChar.name.uppercase(),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFFFD700),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(characters) { character ->
                    val isSelected = character.id == selectedChar.id
                    RunnerCard(
                        character = character,
                        isSelected = isSelected
                    ) {
                        selectedChar = character
                        repository.setSelectedCharacterId(character.id)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    repository.setSelectedCharacterId(selectedChar.id)
                    onSelectCharacter(CustomizationRepository.applyOutfitToFighter(selectedChar, outfit))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color(0xFFFFD700)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "START 3D RUN AS ${selectedChar.name.uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun RunnerCard(character: Fighter, isSelected: Boolean = false, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF1B5E20) else character.primaryColor.copy(alpha = 0.28f)
        ),
        border = BorderStroke(
            if (isSelected) 2.5.dp else 1.5.dp,
            if (isSelected) Color(0xFFFFD700) else character.accentColor.copy(alpha = 0.8f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    text = if (character.id == "fardin" || character.id == "riya") "CUSTOM 3D MODEL" else "3D RUNNER",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (character.id == "fardin" || character.id == "riya") Color(0xFFFFD700) else Color(0xFF69F0AE),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            if (isSelected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = Color(0xFFFFD700),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
