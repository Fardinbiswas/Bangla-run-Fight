package com.example.friendsfight.extra.bounce

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.friendsfight.extra.ExtraGameStore
import com.example.friendsfight.game.AudioManager
import com.example.friendsfight.game.GraphicsQualityMode
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BounceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ExtraGameStore(context) }
    val audio = remember { AudioManager(context) }

    var graphicsMode by remember { mutableStateOf(store.getBounceGraphicsMode()) }
    var selectedWorld by remember { mutableStateOf(BounceWorld.GREEN_HILLS) }
    var activeLevelNumber by remember { mutableStateOf<Int?>(null) }
    var levelInstanceSeed by remember { mutableIntStateOf(0) }
    var unlockedLevel by remember { mutableIntStateOf(store.getBounceUnlockedLevel()) }
    var totalStars by remember { mutableIntStateOf(store.getTotalBounceStars()) }
    var totalRings by remember { mutableIntStateOf(store.getBounceTotalRings()) }

    val engine = remember(activeLevelNumber, levelInstanceSeed) {
        activeLevelNumber?.let { lvlNum ->
            BounceGameEngine(BounceLevels.getLevel(lvlNum)).apply {
                onSoundEvent = { evt ->
                    val sfx = when (evt) {
                        BounceSoundEvent.JUMP -> "bounce_jump"
                        BounceSoundEvent.FALL -> "bounce_fall"
                        BounceSoundEvent.LAND -> "bounce_land"
                        BounceSoundEvent.BOUNCE -> "bounce_boing"
                        BounceSoundEvent.HIT_OBSTACLE -> "bounce_hit"
                        BounceSoundEvent.COLLECT_RING -> "bounce_collect"
                        BounceSoundEvent.KEY_UNLOCK, BounceSoundEvent.SWITCH_UNLOCK -> "powerup_pickup"
                        BounceSoundEvent.CHECKPOINT -> "gap_bonus"
                        BounceSoundEvent.DEATH -> "bounce_death"
                        BounceSoundEvent.LEVEL_COMPLETE -> "bounce_win"
                    }
                    audio.playSoundEffect(sfx)
                }
            }
        }
    }

    // Discrete observable UI snapshots (updated ONLY when values actually change — ZERO 60Hz overlay recomposition!)
    var uiState by remember(engine) { mutableStateOf(BounceState.PLAYING) }
    var uiLives by remember(engine) { mutableIntStateOf(3) }
    var uiRings by remember(engine) { mutableIntStateOf(0) }
    var uiExitUnlocked by remember(engine) { mutableStateOf(false) }
    var uiCheckpointActive by remember(engine) { mutableStateOf(false) }
    var uiAbilityLabel by remember(engine) { mutableStateOf<String?>(null) }
    var uiSummary by remember(engine) { mutableStateOf<BounceCompletionSummary?>(null) }
    var completionSavedForKey by remember { mutableStateOf("") }
    var frameTick by remember(engine) { mutableIntStateOf(0) }

    fun openLevel(num: Int) {
        val clamped = num.coerceIn(1, ExtraGameStore.TOTAL_BOUNCE_LEVELS)
        selectedWorld = BounceLevels.getLevel(clamped).world
        activeLevelNumber = clamped
        levelInstanceSeed++
    }

    fun restartCurrentLevel() {
        val eng = engine ?: return
        completionSavedForKey = ""
        eng.resetFullLevel()
        uiState = BounceState.PLAYING
        uiLives = eng.lives
        uiRings = 0
        uiExitUnlocked = false
        uiCheckpointActive = false
        uiAbilityLabel = null
        uiSummary = null
    }

    // 60 FPS fixed-timestep physics loop — stops cleanly on pause, game over, or completion!
    LaunchedEffect(engine, uiState) {
        if (engine == null || uiState != BounceState.PLAYING) return@LaunchedEffect
        var lastNs = 0L
        while (uiState == BounceState.PLAYING) {
            withFrameNanos { ns ->
                if (lastNs == 0L) lastNs = ns
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.035f)
                lastNs = ns
                engine.step(dt)
                frameTick++

                // Mirror ONLY discrete state changes to Compose UI
                if (engine.lives != uiLives) uiLives = engine.lives
                val reqNow = engine.requiredRingsCollected
                if (reqNow != uiRings) uiRings = reqNow
                val exNow = engine.exitUnlocked
                if (exNow != uiExitUnlocked) uiExitUnlocked = exNow
                val cpNow = engine.activatedCheckpointIdx >= 0
                if (cpNow != uiCheckpointActive) uiCheckpointActive = cpNow
                val abLbl = engine.activeAbility?.let { "${it.label} ${engine.abilityTimer.toInt()}s" }
                if (abLbl != uiAbilityLabel) uiAbilityLabel = abLbl

                val doneSum = engine.levelComplete
                if (doneSum != null && uiSummary == null) {
                    uiSummary = doneSum
                    uiState = BounceState.LEVEL_COMPLETED
                    val saveKey = "${doneSum.levelNumber}_${levelInstanceSeed}"
                    if (completionSavedForKey != saveKey) {
                        completionSavedForKey = saveKey
                        store.recordBounceCompletion(doneSum.levelNumber, doneSum.stars, doneSum.ringsCollected, doneSum.timeMs)
                        unlockedLevel = store.getBounceUnlockedLevel()
                        totalStars = store.getTotalBounceStars()
                        totalRings = store.getBounceTotalRings()
                    }
                } else if (engine.gameOver && uiState != BounceState.GAME_OVER) {
                    uiState = BounceState.GAME_OVER
                }
            }
        }
    }

    if (engine == null) {
        // === WORLD & 30-LEVEL SELECTOR ===
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0B2545), Color(0xFF134074), Color(0xFF0B132B))))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(38.dp).background(Color(0xFF1F4068), CircleShape)
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White) }
                        Column {
                            Text("BOUNCE ADVENTURE", fontSize = 18.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                            Text("Classic Red-Ball Side-View • 7 Worlds • ${ExtraGameStore.TOTAL_BOUNCE_LEVELS} Levels", fontSize = 10.5.sp, color = Color(0xFF80D8FF))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⭐ $totalStars/${ExtraGameStore.TOTAL_BOUNCE_LEVELS * 3}  ⭕ $totalRings", color = Color(0xFFFFE082), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (graphicsMode == GraphicsQualityMode.SUPER) Color(0xFF2E7D32) else Color(0xFF37474F),
                            modifier = Modifier.clickable {
                                val next = if (graphicsMode == GraphicsQualityMode.SUPER) GraphicsQualityMode.EXISTING else GraphicsQualityMode.SUPER
                                graphicsMode = next
                                store.setBounceGraphicsMode(next)
                            }
                        ) {
                            Text(
                                text = if (graphicsMode == GraphicsQualityMode.SUPER) "SUPER GFX" else "EXISTING GFX",
                                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 6 World Tabs
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BounceWorld.entries) { w ->
                        val active = selectedWorld == w
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) Color(w.platformTopHex) else Color(0xFF1A2A42),
                            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Color(0xFFFFD700) else Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.clickable { selectedWorld = w }
                        ) {
                            Text(
                                text = "W${w.index + 1}: ${w.title}",
                                color = if (active && w != BounceWorld.UNDERGROUND_CAVES) Color(0xFF111111) else Color.White,
                                fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // 5 Levels inside Selected World
                val worldLevels = remember(selectedWorld) { BounceLevels.levelsInWorld(selectedWorld) }
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    worldLevels.forEach { lvl ->
                        val prog = store.getBounceLevelProgress(lvl.number)
                        val isUnlocked = lvl.number <= unlockedLevel
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUnlocked) Color(selectedWorld.hillColorHex).copy(alpha = 0.85f) else Color(0xAA1F2937),
                            border = BorderStroke(2.dp, if (isUnlocked) Color(0xFFFFD700) else Color.Gray),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(0.82f)
                                .clickable(enabled = isUnlocked) { openLevel(lvl.number) }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isUnlocked) "LV ${lvl.number}" else "LOCKED",
                                    color = if (isUnlocked) Color(0xFFFFD700) else Color.LightGray,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = lvl.name,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "⭕ ${lvl.requiredRings} rings • ${lvl.worldWidth.toInt()}m",
                                    color = Color(0xFFFFE082),
                                    fontSize = 9.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "★".repeat(prog.stars) + "☆".repeat(3 - prog.stars),
                                    color = Color(0xFFFFD700),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // === ACTIVE SIDE-VIEW 2.5D CLASSIC BOUNCE GAMEPLAY ===
    val isSuper = graphicsMode == GraphicsQualityMode.SUPER
    val lvl = engine.level
    val world = lvl.world

    Box(modifier = Modifier.fillMaxSize()) {
        // Side-view Platform World Canvas (ISOLATED 60 FPS invalidation!)
        BounceWorldCanvas(engine = engine, frameTick = frameTick, isSuper = isSuper)

        // Top HUD Strip (stable — never recomposes 60x/sec!)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .zIndex(10f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xCC0D1B2A), border = BorderStroke(1.2.dp, Color(0xFFFFD700))) {
                Text(
                    "LV ${lvl.number} • ${lvl.name}",
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xCC0D1B2A)) {
                    Text(
                        "⭕ $uiRings/${lvl.requiredRings}   ♥ $uiLives   ${if (uiCheckpointActive) "🚩" else ""}",
                        color = if (uiExitUnlocked) Color(0xFF69F0AE) else Color(0xFFFFE082),
                        fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = { restartCurrentLevel() },
                    modifier = Modifier.size(34.dp).background(Color(0xCC1F4068), CircleShape)
                ) { Icon(Icons.Rounded.Refresh, contentDescription = "Restart", tint = Color.White, modifier = Modifier.size(18.dp)) }
                IconButton(
                    onClick = {
                        engine.holdLeft = false
                        engine.holdRight = false
                        engine.state = BounceState.PAUSED
                        uiState = BounceState.PAUSED
                    },
                    modifier = Modifier.size(34.dp).background(Color(0xCC0D1B2A), CircleShape)
                ) { Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }

        // Special Abilities Quick Strip
        LazyRow(
            modifier = Modifier
                .align(Alignment.TopStart)
                .systemBarsPadding()
                .padding(top = 50.dp, start = 14.dp)
                .zIndex(10f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(BounceAbility.entries.filter { it.unlockWorldIndex <= world.index }) { ab ->
                val active = engine.activeAbility == ab
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) Color(0xFFFFB300) else Color(0xAA0D1B2A),
                    border = BorderStroke(1.dp, if (active) Color.White else Color(0xFF80D8FF).copy(alpha = 0.6f)),
                    modifier = Modifier.clickable(enabled = uiState == BounceState.PLAYING) {
                        engine.activateAbility(ab)
                        uiAbilityLabel = "${ab.label} ${ab.durationSec.toInt()}s"
                    }
                ) {
                    val shownLabel = if (active) (uiAbilityLabel ?: ab.label) else ab.label
                    Text(
                        text = shownLabel,
                        color = if (active) Color.Black else Color.White,
                        fontSize = 9.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Multi-touch LEFT / RIGHT / JUMP Controls (keyed per level instance so no pointer ever sticks!)
        if (uiState == BounceState.PLAYING) {
            key(engine) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 14.dp)
                        .zIndex(12f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        BounceTouchPad("◀", Color(0xBB1F4068)) { held -> engine.holdLeft = held }
                        BounceTouchPad("▶", Color(0xBB1F4068)) { held -> engine.holdRight = held }
                    }
                    BounceTouchPad("JUMP ▲", Color(0xCCE53935), wide = true) { held ->
                        if (held) engine.triggerJumpPressed() else engine.releaseJump()
                    }
                }
            }
        }

        // Pause Modal
        if (uiState == BounceState.PAUSED) {
            Box(Modifier.fillMaxSize().zIndex(30f).background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF132238), border = BorderStroke(2.dp, Color(0xFFFFD700))) {
                    Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PAUSED", color = Color(0xFFFFD700), fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQualityMode.entries.forEach { gm ->
                                Button(
                                    onClick = { graphicsMode = gm; store.setBounceGraphicsMode(gm) },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (graphicsMode == gm) Color(0xFFFFB300) else Color(0xFF263238))
                                ) { Text(gm.name, color = if (graphicsMode == gm) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                        Button(
                            onClick = {
                                engine.state = BounceState.PLAYING
                                uiState = BounceState.PLAYING
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            modifier = Modifier.fillMaxWidth(0.7f)
                        ) { Text("RESUME") }
                        Button(
                            onClick = { restartCurrentLevel() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                            modifier = Modifier.fillMaxWidth(0.7f)
                        ) { Text("RESTART") }
                        Button(
                            onClick = { activeLevelNumber = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD84315)),
                            modifier = Modifier.fillMaxWidth(0.7f)
                        ) { Text("WORLDS") }
                    }
                }
            }
        }

        // Game Over Overlay
        if (uiState == BounceState.GAME_OVER) {
            Box(Modifier.fillMaxSize().zIndex(30f).background(Color.Black.copy(alpha = 0.78f)), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF2C1014), border = BorderStroke(2.dp, Color(0xFFFF5252))) {
                    Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("OUT OF LIVES!", color = Color(0xFFFF5252), fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text("Lives remaining: 0 • Level ${lvl.number}", color = Color.LightGray, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { restartCurrentLevel() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                            ) { Text("RETRY") }
                            Button(
                                onClick = { activeLevelNumber = null },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F))
                            ) { Text("WORLDS") }
                        }
                    }
                }
            }
        }

        // Level Complete Overlay (ALWAYS clickable — zero stuck state!)
        val sum = uiSummary
        if (uiState == BounceState.LEVEL_COMPLETED && sum != null) {
            Box(Modifier.fillMaxSize().zIndex(30f).background(Color.Black.copy(alpha = 0.78f)), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF112A22), border = BorderStroke(2.5.dp, Color(0xFFFFD700))) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LEVEL ${sum.levelNumber} COMPLETE!", color = Color(0xFFFFD700), fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text("★".repeat(sum.stars) + "☆".repeat(3 - sum.stars), color = Color(0xFFFFD700), fontSize = 28.sp)
                        Text("Rings: ${sum.ringsCollected}/${sum.totalRings}  •  Time: ${"%.1f".format(sum.timeMs / 1000f)}s", color = Color.White, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { restartCurrentLevel() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                            ) { Text("REPLAY") }
                            if (sum.levelNumber < ExtraGameStore.TOTAL_BOUNCE_LEVELS) {
                                Button(
                                    onClick = { openLevel(sum.levelNumber + 1) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                                ) { Text("NEXT LEVEL ▶") }
                            } else {
                                Button(
                                    onClick = { activeLevelNumber = null },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300))
                                ) { Text("WORLDS", color = Color.Black) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BounceWorldCanvas(engine: BounceGameEngine, frameTick: Int, isSuper: Boolean) {
    val lvl = engine.level
    val world = lvl.world
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (frameTick < 0) return@Canvas
        val w = size.width
        val h = size.height
        val pxPerUnit = (h / 10.2f).coerceIn(48f, 120f)
        val camLeft = engine.camX - (w * 0.5f) / pxPerUnit
        val camTop = engine.camY + (h * 0.50f) / pxPerUnit

        fun toScreenX(wx: Float): Float = (wx - camLeft) * pxPerUnit
        fun toScreenY(wy: Float): Float = (camTop - wy) * pxPerUnit

        drawRect(Brush.verticalGradient(listOf(Color(world.skyTopHex), Color(world.skyBottomHex))))

        if (isSuper) {
            val sunX = w * 0.78f - (engine.camX * 2f) % 80f
            val sunY = h * 0.18f
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFFDE7), Color(0x00FFFDE7)), Offset(sunX, sunY), h * 0.34f), h * 0.34f, Offset(sunX, sunY))
            drawCircle(Color(0xFFFFF59D), radius = 34f, center = Offset(sunX, sunY))
            for (ci in 0..4) {
                val cx = ((ci * w * 0.32f - engine.camX * 14f) % (w + 260f) + (w + 260f)) % (w + 260f) - 130f
                val cy = h * (0.14f + (ci % 2) * 0.08f)
                drawOval(Color.White.copy(alpha = 0.55f), Offset(cx, cy), Size(140f, 38f))
                drawOval(Color.White.copy(alpha = 0.65f), Offset(cx + 22f, cy - 16f), Size(86f, 34f))
            }
        }

        val hillColor = Color(world.hillColorHex).copy(alpha = if (isSuper) 0.55f else 0.72f)
        val parallaxShift = (engine.camX * 26f) % 360f
        val hillPath = Path().apply {
            moveTo(0f, h)
            var hx = -parallaxShift - 180f
            while (hx < w + 360f) {
                cubicTo(hx + 90f, h * 0.48f, hx + 190f, h * 0.46f, hx + 360f, h * 0.78f)
                hx += 360f
            }
            lineTo(w, h); close()
        }
        drawPath(hillPath, hillColor)

        lvl.gravityZones.forEach { gz ->
            val gx = toScreenX(gz.x); val gy = toScreenY(gz.y + gz.h)
            drawRect(Color(0x3340C4FF), Offset(gx, gy), Size(gz.w * pxPerUnit, gz.h * pxPerUnit))
            drawRect(Color(0x8840C4FF), Offset(gx, gy), Size(gz.w * pxPerUnit, gz.h * pxPerUnit), style = Stroke(3f))
        }

        lvl.waterZones.forEach { wz ->
            val wx = toScreenX(wz.x); val wy = toScreenY(wz.y + wz.h)
            val ww = wz.w * pxPerUnit; val wh = wz.h * pxPerUnit
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xAA29B6F6), Color(0xDD01579B)), startY = wy, endY = wy + wh),
                topLeft = Offset(wx, wy), size = Size(ww, wh)
            )
            val wavePath = Path().apply {
                moveTo(wx, wy)
                var xOff = 0f
                while (xOff <= ww) {
                    val crest = sin(engine.simTime * 4.5f + xOff * 0.04f) * 6f
                    lineTo(wx + xOff, wy + crest)
                    xOff += 18f
                }
            }
            drawPath(wavePath, Color.White.copy(alpha = if (isSuper) 0.75f else 0.45f), style = Stroke(4f))
        }

        lvl.platforms.forEach { p ->
            if (!engine.isPlatformSolidNow(p)) return@forEach
            val r = engine.platformCurrentRect(p)
            val px = toScreenX(r[0]); val py = toScreenY(r[1] + r[3])
            val pw = r[2] * pxPerUnit; val ph = r[3] * pxPerUnit
            if (px + pw < -40f || px > w + 40f) return@forEach
            if (isSuper) {
                drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(px + 5f, py + 7f), Size(pw, ph), CornerRadius(10f))
            }
            val bodyColor = when (p.kind) {
                PlatformKind.ICE -> Color(0xFF4FC3F7)
                PlatformKind.FALLING -> Color(0xFFA1887F)
                PlatformKind.GATE -> Color(0xFFD84315)
                PlatformKind.MOVING -> Color(0xFFFF8F00)
                else -> Color(world.platformBodyHex)
            }
            val topColor = when (p.kind) {
                PlatformKind.ICE -> Color(0xFFE1F5FE)
                PlatformKind.FALLING -> Color(0xFFD7CCC8)
                PlatformKind.GATE -> Color(0xFFFFAB91)
                PlatformKind.MOVING -> Color(0xFFFFE082)
                else -> Color(world.platformTopHex)
            }
            drawRoundRect(bodyColor, Offset(px, py), Size(pw, ph), CornerRadius(8f))
            drawRoundRect(topColor, Offset(px, py), Size(pw, (ph * 0.26f).coerceAtMost(22f)), CornerRadius(8f))
            if (isSuper) {
                drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(px + 2f, py + 2f), Size(pw - 4f, 6f), CornerRadius(4f))
            }
            drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(px, py), Size(pw, ph), CornerRadius(8f), style = Stroke(2f))
        }

        lvl.springs.forEach { sp ->
            val sx = toScreenX(sp.x); val sy = toScreenY(sp.y)
            val coilH = if (engine.springAnimTimer > 0f) 0.56f * pxPerUnit else 0.34f * pxPerUnit
            drawRect(Color(0xFFB0BEC5), Offset(sx - 0.32f * pxPerUnit, sy - coilH), Size(0.64f * pxPerUnit, coilH))
            drawRoundRect(Color(0xFFFFD54F), Offset(sx - 0.44f * pxPerUnit, sy - coilH - 12f), Size(0.88f * pxPerUnit, 14f), CornerRadius(5f))
        }

        lvl.spikes.forEach { spk ->
            val count = (spk.w / 0.38f).toInt().coerceAtLeast(2)
            val stepW = (spk.w * pxPerUnit) / count
            val baseX = toScreenX(spk.x)
            val baseY = toScreenY(spk.y)
            val tipY = toScreenY(spk.y + spk.h)
            for (i in 0 until count) {
                val path = Path().apply {
                    moveTo(baseX + i * stepW, baseY)
                    lineTo(baseX + (i + 0.5f) * stepW, tipY)
                    lineTo(baseX + (i + 1) * stepW, baseY)
                    close()
                }
                drawPath(path, Color(0xFFCFD8DC))
                drawPath(path, Color(0xFF455A64), style = Stroke(1.8f))
            }
        }

        lvl.rotatingHazards.forEach { rh ->
            val cx = toScreenX(rh.cx); val cy = toScreenY(rh.cy)
            val a = engine.simTime * rh.speedRad
            val ex = toScreenX(rh.cx + cos(a) * rh.armLength)
            val ey = toScreenY(rh.cy + sin(a) * rh.armLength)
            val sx = toScreenX(rh.cx - cos(a) * rh.armLength)
            val sy = toScreenY(rh.cy - sin(a) * rh.armLength)
            drawLine(Color(0xFFFF5252), Offset(sx, sy), Offset(ex, ey), strokeWidth = 10f)
            drawCircle(Color(0xFFB0BEC5), radius = 14f, center = Offset(cx, cy))
            drawCircle(Color(0xFFFFD54F), radius = 12f, center = Offset(ex, ey))
            drawCircle(Color(0xFFFFD54F), radius = 12f, center = Offset(sx, sy))
        }

        lvl.checkpoints.forEachIndexed { idx, cp ->
            val active = idx <= engine.activatedCheckpointIdx
            val cx = toScreenX(cp.x); val cy = toScreenY(cp.y)
            drawLine(Color.White, Offset(cx, cy), Offset(cx, cy - 1.45f * pxPerUnit), strokeWidth = 5f)
            val flag = Path().apply {
                moveTo(cx, cy - 1.45f * pxPerUnit)
                lineTo(cx + 0.72f * pxPerUnit, cy - 1.15f * pxPerUnit)
                lineTo(cx, cy - 0.85f * pxPerUnit)
                close()
            }
            drawPath(flag, if (active) Color(0xFF00E676) else Color(0xFF90A4AE))
        }

        lvl.keys.forEach { k ->
            if (k.id in engine.collectedKeyIds) return@forEach
            val kx = toScreenX(k.x); val ky = toScreenY(k.y + sin(engine.simTime * 4f) * 0.1f)
            drawCircle(Color(0xFFFFD700), radius = 0.28f * pxPerUnit, center = Offset(kx, ky), style = Stroke(6f))
            drawLine(Color(0xFFFFD700), Offset(kx + 0.24f * pxPerUnit, ky), Offset(kx + 0.62f * pxPerUnit, ky), strokeWidth = 6f)
        }
        lvl.switches.forEach { sw ->
            val pressed = sw.id in engine.pressedSwitchIds
            val sx = toScreenX(sw.x); val sy = toScreenY(sw.y)
            drawRoundRect(
                if (pressed) Color(0xFF00E676) else Color(0xFF40C4FF),
                Offset(sx - 0.45f * pxPerUnit, sy - (if (pressed) 6f else 14f)),
                Size(0.90f * pxPerUnit, if (pressed) 6f else 14f),
                CornerRadius(4f)
            )
        }

        lvl.rings.forEach { ring ->
            if (ring.id in engine.collectedRingIds) return@forEach
            val rx = toScreenX(ring.x)
            val ry = toScreenY(ring.y + sin(engine.simTime * 3.5f + ring.id) * 0.08f)
            val ringCol = if (ring.isSecret) Color(0xFFEA80FC) else Color(0xFFFFD700)
            if (isSuper) {
                drawCircle(ringCol.copy(alpha = 0.28f), radius = 0.56f * pxPerUnit, center = Offset(rx, ry))
            }
            drawOval(
                color = ringCol,
                topLeft = Offset(rx - 0.22f * pxPerUnit, ry - 0.48f * pxPerUnit),
                size = Size(0.44f * pxPerUnit, 0.96f * pxPerUnit),
                style = Stroke(width = 0.12f * pxPerUnit)
            )
        }

        val ex = toScreenX(lvl.exitX); val ey = toScreenY(lvl.exitY)
        val gateCol = if (engine.exitUnlocked) Color(0xFF00E676) else Color(0xFFB71C1C)
        drawRoundRect(gateCol, Offset(ex - 0.85f * pxPerUnit, ey - 1.25f * pxPerUnit), Size(1.70f * pxPerUnit, 2.5f * pxPerUnit), CornerRadius(14f))
        drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(ex - 0.65f * pxPerUnit, ey - 1.05f * pxPerUnit), Size(1.30f * pxPerUnit, 2.1f * pxPerUnit), CornerRadius(10f), style = Stroke(3f))

        // Blink gently during post-respawn invulnerability frames
        val blinkSkip = engine.invulnTimer > 0f && ((engine.invulnTimer * 14f).toInt() % 2 == 0)
        if (!blinkSkip) {
            val bx = toScreenX(engine.ballX); val by = toScreenY(engine.ballY)
            val brX = BounceGameEngine.BALL_RADIUS * pxPerUnit * engine.squashX
            val brY = BounceGameEngine.BALL_RADIUS * pxPerUnit * engine.squashY
            if (engine.shieldActive) {
                drawCircle(Color(0x5540C4FF), radius = maxOf(brX, brY) * 1.38f, center = Offset(bx, by))
                drawCircle(Color(0xFF80D8FF), radius = maxOf(brX, brY) * 1.38f, center = Offset(bx, by), style = Stroke(4f))
            }
            drawOval(Color.Black.copy(alpha = 0.25f), Offset(bx - brX * 0.85f, by + brY * 0.76f), Size(brX * 1.7f, brY * 0.35f))
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF6E6E), Color(0xFFE53935), Color(0xFF8E0000)),
                    center = Offset(bx - brX * 0.3f, by - brY * 0.3f),
                    radius = maxOf(brX, brY) * 1.35f
                ),
                topLeft = Offset(bx - brX, by - brY),
                size = Size(brX * 2f, brY * 2f)
            )
            rotate(degrees = (engine.rollAngle * 180f / Math.PI.toFloat()), pivot = Offset(bx, by)) {
                drawLine(Color(0x55FFFFFF), Offset(bx - brX * 0.72f, by), Offset(bx + brX * 0.72f, by), strokeWidth = 5f)
            }
            drawOval(Color.White.copy(alpha = if (isSuper) 0.72f else 0.5f), Offset(bx - brX * 0.52f, by - brY * 0.62f), Size(brX * 0.50f, brY * 0.32f))
        }

        engine.particlePool.forEach { pt ->
            if (!pt.active) return@forEach
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            drawCircle(Color(pt.colorHex).copy(alpha = alpha), pt.radius * pxPerUnit, Offset(toScreenX(pt.x), toScreenY(pt.y)))
        }
    }
}

@Composable
private fun BounceTouchPad(label: String, bg: Color, wide: Boolean = false, onHeld: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.72f)),
        modifier = Modifier
            .width(if (wide) 118.dp else 72.dp)
            .height(60.dp)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onHeld(true)
                    waitForUpOrCancellation()
                    onHeld(false)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = Color.White, fontSize = if (wide) 14.sp else 20.sp, fontWeight = FontWeight.Black)
        }
    }
}
