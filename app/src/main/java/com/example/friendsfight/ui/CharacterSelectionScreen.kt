package com.example.friendsfight.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.game.getAllPlayableCharacters
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CharacterSelectionScreen(
    onSelectVillain: ((Fighter) -> Unit)? = null,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { PlayerStatsRepository(context) }
    var selectedCharId by remember { mutableStateOf(repository.getSelectedCharacterId()) }
    val playableCharacters = remember { getAllPlayableCharacters() }
    val selectedCharacter = playableCharacters.find { it.id == selectedCharId } ?: playableCharacters.first()
    val playerName = repository.getPlayerName() ?: "Player"

    var manualRotationAngle by remember { mutableFloatStateOf(0f) }

    // Idle rotation animation when not dragging
    val infiniteTransition = rememberInfiniteTransition(label = "char_rotate")
    val idleRotAngle by infiniteTransition.animateFloat(
        initialValue = -15f,
        targetValue = 15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rot"
    )

    val currentRotationDegrees = manualRotationAngle + idleRotAngle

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
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF1f4068), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CHARACTER SELECTION",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Player: $playerName • Touch & Drag to rotate 3D Model",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF69F0AE)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2E7D32)
                ) {
                    Text(
                        text = "100% FREE",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3D Interactive Rotating Character Preview Canvas
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            manualRotationAngle += dragAmount * 0.5f
                        }
                    },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121629)),
                border = BorderStroke(2.dp, selectedCharacter.accentColor)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        draw3DCharacterPreview(
                            character = selectedCharacter,
                            rotationDegrees = currentRotationDegrees
                        )
                    }

                    // Character Title Overlay Badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.70f),
                        border = BorderStroke(1.dp, Color(0xFFFFD700)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                            Text(
                                text = selectedCharacter.name.uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "CHOOSE YOUR BANGLA RUNNER",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFFFD700),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Character Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(playableCharacters) { character ->
                    val isSelected = character.id == selectedCharId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(85.dp)
                            .clickable {
                                selectedCharId = character.id
                                repository.setSelectedCharacterId(character.id)
                                if (onSelectVillain != null) {
                                    onSelectVillain(character)
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0xFF2E7D32) else character.primaryColor.copy(alpha = 0.30f)
                        ),
                        border = BorderStroke(
                            if (isSelected) 2.5.dp else 1.5.dp,
                            if (isSelected) Color(0xFFFFD700) else character.accentColor
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = character.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (character.id == "fardin") "PHOTO 3D MODEL" else "UNLOCKED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (character.id == "fardin") Color(0xFFFFD700) else Color.LightGray,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.LockOpen,
                                    contentDescription = "Free",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.draw3DCharacterPreview(
    character: Fighter,
    rotationDegrees: Float
) {
    val width = size.width
    val height = size.height
    val centerX = width * 0.5f
    val pedestalY = height * 0.85f

    // Illuminated 3D Stage Pedestal
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD700).copy(alpha = 0.45f), Color.Transparent),
            center = Offset(centerX, pedestalY),
            radius = width * 0.38f
        ),
        topLeft = Offset(centerX - width * 0.38f, pedestalY - 20f),
        size = Size(width * 0.76f, 40f)
    )
    drawOval(
        color = Color(0xFF1F2840),
        topLeft = Offset(centerX - width * 0.28f, pedestalY - 14f),
        size = Size(width * 0.56f, 28f)
    )

    val s = 1.35f
    val isFardin = character.id == "fardin" || character.name.equalsIgnoreCase("Fardin")

    withTransform({
        rotate(degrees = rotationDegrees, pivot = Offset(centerX, pedestalY - 80f * s))
    }) {
        val skin = Color(0xFFE0AC69)
        val jacketBlack = Color(0xFF151515)
        val pantsBlack = Color(0xFF1C1C1C)
        val whiteStripe = Color(0xFFFFFFFF)
        val hairBlack = Color(0xFF111111)

        val drawY = pedestalY - 10f
        val hipY = drawY - 60f * s
        val shoulderY = hipY - 54f * s
        val headY = shoulderY - 22f * s

        if (isFardin) {
            // Legs
            drawLine(color = pantsBlack, start = Offset(centerX - 11f * s, hipY), end = Offset(centerX - 14f * s, drawY - 10f * s), strokeWidth = 14f * s, cap = StrokeCap.Round)
            drawLine(color = whiteStripe, start = Offset(centerX - 17f * s, hipY + 4f * s), end = Offset(centerX - 19f * s, drawY - 14f * s), strokeWidth = 2.5f * s)
            drawRoundRect(color = Color(0xFF111111), topLeft = Offset(centerX - 21f * s, drawY - 8f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

            drawLine(color = pantsBlack, start = Offset(centerX + 11f * s, hipY), end = Offset(centerX + 14f * s, drawY - 10f * s), strokeWidth = 14f * s, cap = StrokeCap.Round)
            drawLine(color = whiteStripe, start = Offset(centerX + 17f * s, hipY + 4f * s), end = Offset(centerX + 19f * s, drawY - 14f * s), strokeWidth = 2.5f * s)
            drawRoundRect(color = Color(0xFF111111), topLeft = Offset(centerX + 5f * s, drawY - 8f * s), size = Size(16f * s, 10f * s), cornerRadius = CornerRadius(4f * s, 4f * s))

            // Arms with smartwatch & white stripes
            drawLine(color = jacketBlack, start = Offset(centerX - 21f * s, shoulderY + 6f * s), end = Offset(centerX - 28f * s, shoulderY + 28f * s), strokeWidth = 11.5f * s, cap = StrokeCap.Round)
            drawLine(color = whiteStripe, start = Offset(centerX - 24f * s, shoulderY + 8f * s), end = Offset(centerX - 30f * s, shoulderY + 28f * s), strokeWidth = 2f * s)
            drawCircle(color = Color(0xFF212121), radius = 5.5f * s, center = Offset(centerX - 28f * s, shoulderY + 28f * s))
            drawCircle(color = skin, radius = 6.5f * s, center = Offset(centerX - 30f * s, shoulderY + 31f * s))

            drawLine(color = jacketBlack, start = Offset(centerX + 21f * s, shoulderY + 6f * s), end = Offset(centerX + 28f * s, shoulderY + 28f * s), strokeWidth = 11.5f * s, cap = StrokeCap.Round)
            drawLine(color = whiteStripe, start = Offset(centerX + 24f * s, shoulderY + 8f * s), end = Offset(centerX + 30f * s, shoulderY + 28f * s), strokeWidth = 2f * s)
            drawCircle(color = skin, radius = 6.5f * s, center = Offset(centerX + 30f * s, shoulderY + 31f * s))

            // Torso Jacket
            drawRoundRect(color = jacketBlack, topLeft = Offset(centerX - 22f * s, shoulderY), size = Size(44f * s, 56f * s), cornerRadius = CornerRadius(10f * s, 10f * s))
            drawLine(color = whiteStripe, start = Offset(centerX, shoulderY + 4f * s), end = Offset(centerX, shoulderY + 54f * s), strokeWidth = 2.5f * s)

            // Head, Curly Black Hair & Sunglasses (IMG_7455)
            drawCircle(color = skin, radius = 17.5f * s, center = Offset(centerX, headY))
            for (h in 0..7) {
                val ha = (h / 7f) * 3.14f
                val hx = centerX + cos(ha.toDouble()).toFloat() * 16f * s
                val hy = headY - 6f * s - sin(ha.toDouble()).toFloat() * 14f * s
                drawCircle(color = hairBlack, radius = 7.5f * s, center = Offset(hx, hy))
            }
            drawCircle(color = hairBlack, radius = 18f * s, center = Offset(centerX, headY - 4f * s))
            drawRoundRect(color = Color(0xFF111111), topLeft = Offset(centerX - 14f * s, headY - 2f * s), size = Size(28f * s, 8f * s), cornerRadius = CornerRadius(2f * s, 2f * s))
        } else {
            // General character preview
            val cSkin = character.skinTone
            val cTop = character.shirtColor
            val cPants = character.pantsColor

            drawLine(color = cPants, start = Offset(centerX - 11f * s, hipY), end = Offset(centerX - 13f * s, drawY - 10f * s), strokeWidth = 13f * s, cap = StrokeCap.Round)
            drawLine(color = cPants, start = Offset(centerX + 11f * s, hipY), end = Offset(centerX + 13f * s, drawY - 10f * s), strokeWidth = 13f * s, cap = StrokeCap.Round)

            drawLine(color = cTop, start = Offset(centerX - 20f * s, shoulderY + 6f * s), end = Offset(centerX - 26f * s, shoulderY + 28f * s), strokeWidth = 11f * s, cap = StrokeCap.Round)
            drawCircle(color = cSkin, radius = 6f * s, center = Offset(centerX - 26f * s, shoulderY + 30f * s))

            drawLine(color = cTop, start = Offset(centerX + 20f * s, shoulderY + 6f * s), end = Offset(centerX + 26f * s, shoulderY + 28f * s), strokeWidth = 11f * s, cap = StrokeCap.Round)
            drawCircle(color = cSkin, radius = 6f * s, center = Offset(centerX + 26f * s, shoulderY + 30f * s))

            drawRoundRect(color = cTop, topLeft = Offset(centerX - 21f * s, shoulderY), size = Size(42f * s, 54f * s), cornerRadius = CornerRadius(10f * s, 10f * s))
            drawCircle(color = cSkin, radius = 17f * s, center = Offset(centerX, headY))
            drawCircle(color = character.hairColor, radius = 17.5f * s, center = Offset(centerX, headY - 2f * s))
        }
    }
}

private fun String.equalsIgnoreCase(other: String): Boolean = this.equals(other, ignoreCase = true)
