package com.example.friendsfight.engine3d

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.friendsfight.game.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

data class RemoteRunnerAvatar(
    val id: String,
    val character: Fighter,
    val lanePos: Float,
    val distanceDeltaMeters: Float, // positive = ahead of local player
    val playerY: Float = 0f,
    val isEliminated: Boolean = false
)

@Composable
fun CityRunGLView(
    engine: CityRunEngine,
    modifier: Modifier = Modifier,
    remoteRunners: List<RemoteRunnerAvatar> = emptyList()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(engine) { CityRunRenderer(engine) }
    renderer.remoteRunners = remoteRunners
    var glViewRef: GLSurfaceView? = null

    DisposableEffect(lifecycleOwner, engine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef?.queueEvent { renderer.release() }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(3)
                GlSurfaceConfig.configureMsaa(this)
                preserveEGLContextOnPause = true
                renderer.initContext(ctx.applicationContext)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                glViewRef = this
            }
        },
        update = { view ->
            glViewRef = view
        }
    )
}

private class CityRunRenderer(
    private val engine: CityRunEngine
) : GLSurfaceView.Renderer {
    @Volatile var remoteRunners: List<RemoteRunnerAvatar> = emptyList()
    companion object {
        const val LANE_SPACING = 2.4f
        const val ROAD_WIDTH = 7.4f
        const val Z_SCALE = 58f
    }

    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var textures: TextureManager? = null
    private var humanRenderer: HumanCharacter3DRenderer? = null
    private var alienRenderer: AlienCharacter3DRenderer? = null
    private var creatureRenderer: CreatureCharacter3DRenderer? = null
    private var propsRenderer: WorldProps3DRenderer? = null

    private var roadSegmentMesh: Mesh3D? = null
    private var groundMesh: Mesh3D? = null
    private var cube: Mesh3D? = null
    private var sphere: Mesh3D? = null

    private val stack = MatrixStack()
    private val runnerAnimator = SkeletalAnimator3D()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var lastFrameNs = 0L
    private var elapsedTime = 0f
    private var smoothCamX = 0f
    private var smoothCamY = 3.25f
    private var prevPlayerY = 0f
    private var landingTimer = 0f
    private var aspectRatio = 0.56f

    fun initContext(ctx: Context) {
        appContext = ctx
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader = LitShaderProgram()
        textures = TextureManager(appContext)
        humanRenderer = HumanCharacter3DRenderer(textures!!)
        alienRenderer = AlienCharacter3DRenderer(textures!!)
        creatureRenderer = CreatureCharacter3DRenderer(textures!!)
        propsRenderer = WorldProps3DRenderer(textures!!)

        roadSegmentMesh = MeshPrimitives.createGroundPlane(ROAD_WIDTH, 12f, repeatU = 1f, repeatV = 2f)
        groundMesh = MeshPrimitives.createGroundPlane(120f, 120f, repeatU = 12f, repeatV = 12f)
        cube = MeshPrimitives.createUnitCube()
        sphere = MeshPrimitives.createUnitSphere(10, 14)

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, if (aspectRatio < 0.75f) 56f else 50f, aspectRatio, 0.25f, 125f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        val city = engine.city
        val (skyR, skyG, skyB) = when (city) {
            CityType.DHAKA -> Triple(0.28f, 0.24f, 0.48f)
            CityType.RAJBARI -> Triple(0.26f, 0.68f, 0.96f)
            CityType.GAZIPUR -> Triple(0.52f, 0.50f, 0.56f)
            CityType.BANGLADESHI_VILLAGE -> Triple(0.32f, 0.72f, 0.94f)
        }
        GLES30.glClearColor(skyR, skyG, skyB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val sh = shader ?: return
        val hr = humanRenderer ?: return
        val pr = propsRenderer ?: return

        val playerWorldX = (engine.visualLanePos - 1f) * LANE_SPACING
        val playerWorldY = engine.playerY * 2.2f

        // Landing compression detector
        if (prevPlayerY > 0.05f && engine.playerY <= 0.01f && engine.activePowerUp == null) {
            landingTimer = 0.22f
        }
        prevPlayerY = engine.playerY
        if (landingTimer > 0f) landingTimer = (landingTimer - dt).coerceAtLeast(0f)

        val camLerp = 1f - kotlin.math.exp(-9f * dt)
        smoothCamX += (playerWorldX * 0.52f - smoothCamX) * camLerp
        val targetCamY = 3.25f + playerWorldY * 0.72f
        smoothCamY += (targetCamY - smoothCamY) * camLerp

        val camZ = if (engine.activePowerUp == PowerUpType.MOTORBIKE || engine.activePowerUp == PowerUpType.JETPACK) {
            if (aspectRatio < 0.75f) 6.35f else 5.85f
        } else {
            if (aspectRatio < 0.75f) 5.85f else 5.35f
        }
        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamX, smoothCamY, camZ,
            playerWorldX * 0.65f, 1.35f + playerWorldY * 0.65f, -12f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        sh.use()
        when (city) {
            CityType.DHAKA -> sh.setLighting(
                -2.5f, 5.8f, 3.0f,
                1.24f, 1.04f, 0.90f,
                0.44f, 0.40f, 0.66f,
                0.18f, 0.16f, 0.24f,
                1.0f, 0.72f, 0.46f,
                smoothCamX, smoothCamY, camZ,
                0.42f, 0.32f, 0.52f, 0.0055f
            )
            CityType.RAJBARI -> sh.setLighting(
                3.0f, 7.0f, 2.5f,
                1.26f, 1.22f, 1.08f,
                0.50f, 0.78f, 0.98f,
                0.20f, 0.38f, 0.18f,
                0.90f, 0.98f, 1.0f,
                smoothCamX, smoothCamY, camZ,
                0.48f, 0.80f, 0.96f, 0.0050f
            )
            CityType.GAZIPUR -> sh.setLighting(
                -3.0f, 5.4f, 2.8f,
                1.24f, 1.08f, 0.86f,
                0.48f, 0.46f, 0.54f,
                0.24f, 0.20f, 0.16f,
                1.0f, 0.78f, 0.42f,
                smoothCamX, smoothCamY, camZ,
                0.56f, 0.52f, 0.50f, 0.0060f
            )
            CityType.BANGLADESHI_VILLAGE -> sh.setLighting(
                2.8f, 6.2f, 3.0f,
                1.30f, 1.24f, 0.98f,
                0.52f, 0.82f, 0.96f,
                0.24f, 0.44f, 0.16f,
                1.0f, 0.92f, 0.62f,
                smoothCamX, smoothCamY, camZ,
                0.56f, 0.82f, 0.92f, 0.0046f
            )
        }

        stack.reset()
        drawSkyBackdrop(sh, city)
        drawEnvironmentAndRoad(sh, pr, city)

        // Draw Obstacles (snapshot list safely)
        val obsList = engine.obstacles
        for (i in obsList.indices) {
            val obs = obsList[i]
            if (obs.z in -0.15f..1.14f) {
                val wx = (obs.laneIndex - 1f) * LANE_SPACING
                val wz = (obs.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawObstacle(sh, stack, vpMatrix, obs.type, wx, wz, variant = (obs.id % 4L).toInt())
            }
        }

        // Draw 3D Bangladeshi Trains, Access Ramps & Roof Obstacles
        val trainList = engine.trains
        val roofWorldY = CityRunEngine.TRAIN_ROOF_Y * 2.2f
        val rampWorldLen = CityRunEngine.TRAIN_RAMP_LENGTH * Z_SCALE
        for (i in trainList.indices) {
            val car = trainList[i]
            if (car.zBack <= 1.25f && car.zFront >= -0.20f) {
                val wx = (car.laneIndex - 1f) * LANE_SPACING
                val wzFront = (car.zFront - CityRunEngine.PLAYER_Z) * Z_SCALE
                val wzBack = (car.zBack - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.draw3DTrainCarriage(sh, stack, vpMatrix, car, wx, wzFront, wzBack, roofWorldY, rampWorldLen, elapsedTime)
            }
        }

        // Draw Coins (including Golden Star Coins & Elevated Train-Roof Coins)
        val coinList = engine.coins
        for (i in coinList.indices) {
            val coin = coinList[i]
            if (!coin.collected && coin.z in -0.15f..1.12f) {
                val wx = (coin.laneIndex - 1f) * LANE_SPACING
                val wz = (coin.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawCoin(sh, stack, vpMatrix, wx, coin.heightOffset * 2.2f, wz, elapsedTime, coin.id, coin.isGolden)
            }
        }

        // Draw Power-Up Orbs (Ground or Train-Roof!)
        val pupList = engine.powerUps
        for (i in pupList.indices) {
            val pup = pupList[i]
            if (!pup.collected && pup.z in -0.15f..1.12f) {
                val wx = (pup.laneIndex - 1f) * LANE_SPACING
                val wz = (pup.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawPowerUpOrb(sh, stack, vpMatrix, pup.type, wx, wz, elapsedTime, worldY = pup.heightOffset * 2.2f)
            }
        }

        // Draw Runner Character (+ Motorcycle / Bicycle / Jetpack)
        val animState = resolveRunnerAnimState()
        val pose = runnerAnimator.updateAndEvaluate(
            state = animState,
            dt = dt,
            animTime = elapsedTime,
            isCombatStance = false,
            isFardin = engine.character.id == "fardin",
            laneTilt = engine.laneTilt
        )

        val rideHeightOffset = when (engine.activePowerUp) {
            PowerUpType.MOTORBIKE -> 0.24f
            PowerUpType.BICYCLE -> 0.30f
            else -> 0f
        }
        engine.activePowerUp?.let { pType ->
            pr.drawActiveVehicleOrGear(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                powerUp = pType,
                worldX = playerWorldX,
                worldY = playerWorldY,
                worldZ = 0f,
                laneTilt = engine.laneTilt,
                animTime = elapsedTime
            )
        }

        // Facing away from camera (-Z) -> yaw = 180°
        val runnerYaw = 180f - engine.laneTilt * 18f
        when (engine.character.species) {
            EnemySpecies.ALIEN -> alienRenderer?.drawAlien(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = engine.character,
                pose = pose,
                worldX = playerWorldX,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = 0f,
                yawDeg = runnerYaw,
                scale = 1.0f,
                animTime = elapsedTime
            )
            EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = engine.character,
                pose = pose,
                worldX = playerWorldX,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = 0f,
                yawDeg = runnerYaw,
                scale = 1.0f,
                animTime = elapsedTime
            )
            EnemySpecies.HUMAN -> hr.drawCharacter(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = engine.character,
                pose = pose,
                worldX = playerWorldX,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = 0f,
                yawDeg = runnerYaw,
                scale = 1.0f,
                animTime = elapsedTime
            )
        }

        // Draw Translucent Protective Shield Bubble around player when Shield or Landing Shield active
        if (engine.activeBonusPowerUp == PowerUpType.SHIELD || engine.landingProtectionActive) {
            val pulse = 1.0f + 0.06f * kotlin.math.sin(elapsedTime * 8f)
            sh.setMaterial(0.0f, 0.85f, 1.0f, a = 0.24f, roughness = 0.08f, emissiveG = 0.72f, emissiveB = 0.95f)
            stack.push()
            stack.translate(playerWorldX, playerWorldY + rideHeightOffset + 0.95f, 0f)
            stack.scale(1.15f * pulse, 1.45f * pulse, 1.15f * pulse)
            sphere?.draw(sh, stack, vpMatrix)
            stack.pop()
        }

        // Draw AVI Dog Chase Sequence
        if (engine.dogZ < 1.24f) {
            val dogWorldZ = (engine.dogZ - CityRunEngine.PLAYER_Z) * 24f
            pr.drawAviDog(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                worldX = playerWorldX,
                worldZ = dogWorldZ,
                runnerState = engine.runnerState,
                animTime = elapsedTime
            )
        }

        // Draw Friends Play Remote Rival Runners on the exact same road
        val rivals = remoteRunners
        for (i in rivals.indices) {
            val rv = rivals[i]
            val dzWorld = -rv.distanceDeltaMeters * 0.82f
            if (dzWorld in -48f..8f) {
                val rwx = (rv.lanePos - 1f) * LANE_SPACING
                val rwy = rv.playerY * 2.2f
                val rPose = runnerAnimator.updateAndEvaluate(
                    state = if (rv.isEliminated) CharacterAnimState.FALLING else CharacterAnimState.RUNNING,
                    dt = 0f,
                    animTime = elapsedTime + i * 0.6f,
                    isCombatStance = false,
                    isFardin = rv.character.id == "fardin"
                )
                when (rv.character.species) {
                    EnemySpecies.ALIEN -> alienRenderer?.drawAlien(sh, stack, vpMatrix, rv.character, rPose, rwx, rwy, dzWorld, 180f, 0.96f, animTime = elapsedTime)
                    EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(sh, stack, vpMatrix, rv.character, rPose, rwx, rwy, dzWorld, 180f, 0.96f, animTime = elapsedTime)
                    EnemySpecies.HUMAN -> hr.drawCharacter(sh, stack, vpMatrix, rv.character, rPose, rwx, rwy, dzWorld, 180f, 0.96f, animTime = elapsedTime)
                }
            }
        }

        // Draw Dust / Coin Sparkle 3D Particles
        val parts = engine.particles
        for (i in parts.indices) {
            val pt = parts[i]
            if (pt.life > 0f && pt.z in 0f..1.1f) {
                val px = (pt.lanePos - 1f) * LANE_SPACING
                val pz = (pt.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                val py = 0.25f + pt.yOffset * 1.8f
                sh.setMaterial(
                    pt.color.red, pt.color.green, pt.color.blue,
                    a = pt.life.coerceIn(0f, 1f),
                    roughness = 0.2f,
                    emissiveR = pt.color.red * 0.5f,
                    emissiveG = pt.color.green * 0.5f,
                    emissiveB = pt.color.blue * 0.5f
                )
                stack.push()
                stack.translate(px, py, pz)
                val ps = 0.14f * pt.life
                stack.scale(ps, ps, ps)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }
    }

    private fun drawSkyBackdrop(sh: LitShaderProgram, city: CityType) {
        // Distant glowing sun/golden-hour horizon disc + drifting clouds
        val (sunR, sunG, sunB) = when (city) {
            CityType.DHAKA -> Triple(1.0f, 0.72f, 0.32f)
            CityType.RAJBARI -> Triple(1.0f, 0.96f, 0.76f)
            CityType.GAZIPUR -> Triple(1.0f, 0.80f, 0.45f)
            CityType.BANGLADESHI_VILLAGE -> Triple(1.0f, 0.92f, 0.58f)
        }
        val sunY = if (city == CityType.RAJBARI || city == CityType.BANGLADESHI_VILLAGE) 22f else 13f
        sh.setMaterial(sunR, sunG, sunB, roughness = 0.1f, emissiveR = sunR, emissiveG = sunG, emissiveB = sunB)
        stack.push()
        stack.translate(if (city == CityType.RAJBARI) 12f else 0f, sunY, -82f)
        stack.scale(8.5f, 8.5f, 1f)
        sphere?.draw(sh, stack, vpMatrix)
        stack.pop()

        if (city == CityType.RAJBARI || city == CityType.GAZIPUR || city == CityType.BANGLADESHI_VILLAGE) {
            sh.setMaterial(0.98f, 0.98f, 1.0f, a = 0.88f, roughness = 0.9f, emissiveR = 0.35f, emissiveG = 0.35f, emissiveB = 0.38f)
            val drift = (elapsedTime * 0.6f) % 40f
            for (cx in floatArrayOf(-28f + drift, 8f + drift * 0.5f)) {
                stack.push()
                stack.translate(cx, 22f, -72f)
                stack.scale(9f, 2.8f, 2.5f)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }
    }

    private fun drawEnvironmentAndRoad(sh: LitShaderProgram, pr: WorldProps3DRenderer, city: CityType) {
        val kind = engine.currentEnvironmentKind
        val roadTex = if (city == CityType.BANGLADESHI_VILLAGE && kind == RunEnvironmentKind.VILLAGE_ROAD) {
            textures?.getVillageDirtRoadTexture() ?: 0
        } else {
            textures?.getRoadTexture() ?: 0
        }
        val paddyTex = textures?.getPaddyFieldTexture() ?: 0
        val waterTex = textures?.getWaterTexture() ?: 0
        val scrollOffset = (engine.distanceMeters * 0.85f) % 12f

        // Terrain / Flowing River / Elevated Flyover City Below
        when {
            kind.isRiverZone -> {
                val waterScroll = (engine.distanceMeters * 0.45f) % 12f
                sh.setMaterial(0.85f, 0.95f, 1.0f, roughness = 0.12f, metallic = 0.45f, textureId = waterTex)
                stack.push()
                stack.translate(0f, -1.6f, -35f + waterScroll)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
                val boatSlide = ((elapsedTime * 1.4f) % 24f) - 12f
                pr.drawRiverBoat(sh, stack, vpMatrix, -8.5f + boatSlide * 0.4f, -24f, elapsedTime)
                pr.drawRiverBoat(sh, stack, vpMatrix, 9.0f - boatSlide * 0.35f, -34f, elapsedTime + 1.5f)
            }
            kind == RunEnvironmentKind.FLYOVER -> {
                // Dark asphalt ground far BELOW the elevated Dhaka flyover
                sh.setMaterial(0.14f, 0.15f, 0.19f, roughness = 0.94f)
                stack.push()
                stack.translate(0f, -6.0f, -35f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            kind == RunEnvironmentKind.HILLS -> {
                // Lush Bandarban hillside ground
                sh.setMaterial(0.16f, 0.42f, 0.18f, roughness = 0.94f, textureId = paddyTex)
                stack.push()
                stack.translate(0f, -0.06f, -35f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            city == CityType.BANGLADESHI_VILLAGE -> {
                // Wide lush Bangladeshi green paddy fields & open agricultural horizon
                sh.setMaterial(0.95f, 1.0f, 0.92f, roughness = 0.90f, textureId = paddyTex)
                stack.push()
                stack.translate(0f, -0.06f, -35f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            else -> {
                val (gr, gg, gb) = when (city) {
                    CityType.DHAKA -> Triple(0.18f, 0.19f, 0.23f)
                    CityType.RAJBARI -> Triple(0.18f, 0.46f, 0.18f)
                    CityType.GAZIPUR -> Triple(0.32f, 0.26f, 0.20f)
                    CityType.BANGLADESHI_VILLAGE -> Triple(0.24f, 0.56f, 0.18f)
                }
                sh.setMaterial(gr, gg, gb, roughness = 0.92f)
                stack.push()
                stack.translate(0f, -0.06f, -35f)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }

        // Textured 3-lane road / trackbed segments
        for (seg in -5..1) {
            val segZ = seg * 12f + scrollOffset
            sh.setMaterial(1f, 1f, 1f, roughness = 0.72f, metallic = 0.05f, textureId = roadTex)
            stack.push()
            stack.translate(0f, 0f, segZ)
            roadSegmentMesh?.draw(sh, stack, vpMatrix)
            stack.pop()

            // Side curbs / sidewalks tailored to environment kind
            val (cr, cg, cb) = when {
                kind == RunEnvironmentKind.FLYOVER -> Triple(0.68f, 0.70f, 0.74f)
                kind == RunEnvironmentKind.HILLS -> Triple(0.42f, 0.36f, 0.26f)
                kind == RunEnvironmentKind.RAJBARI_TRAIN -> Triple(0.46f, 0.42f, 0.36f)
                city == CityType.DHAKA -> Triple(0.56f, 0.56f, 0.60f)
                city == CityType.RAJBARI -> Triple(0.52f, 0.44f, 0.36f)
                city == CityType.GAZIPUR -> Triple(0.45f, 0.48f, 0.52f)
                else -> Triple(0.28f, 0.56f, 0.20f)
            }
            sh.setMaterial(cr, cg, cb, roughness = 0.85f)
            drawBox(sh, -ROAD_WIDTH * 0.5f - 0.55f, 0.08f, segZ, 1.1f, 0.22f, 12f)
            drawBox(sh, ROAD_WIDTH * 0.5f + 0.55f, 0.08f, segZ, 1.1f, 0.22f, 12f)

            if (engine.railwaySectionActive || engine.trains.isNotEmpty() || kind.isTrainZone) {
                pr.drawRailwayTracks(sh, stack, vpMatrix, segZ, LANE_SPACING)
            }

            if (kind == RunEnvironmentKind.FLYOVER) {
                val segIdx = abs((engine.distanceMeters * 0.85f / 12f).toInt() - seg + 100)
                pr.drawFlyoverSegmentDecor(sh, stack, vpMatrix, segZ, ROAD_WIDTH, segIdx)
            } else if (kind.isRiverZone) {
                // Steel bridge side railings & truss uprights
                sh.setMaterial(0.42f, 0.50f, 0.58f, roughness = 0.35f, metallic = 0.78f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.15f, 1.05f, segZ, 0.16f, 0.16f, 12f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.15f, 1.05f, segZ, 0.16f, 0.16f, 12f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.15f, 0.55f, segZ - 3f, 0.16f, 1.1f, 0.18f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.15f, 0.55f, segZ - 3f, 0.16f, 1.1f, 0.18f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.15f, 0.55f, segZ + 3f, 0.16f, 1.1f, 0.18f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.15f, 0.55f, segZ + 3f, 0.16f, 1.1f, 0.18f)
            }
        }

        // Scrolling 3D roadside props matched strictly to the active environment kind
        if (!kind.isRiverZone && kind != RunEnvironmentKind.FLYOVER) {
            val propSpacing = if (city == CityType.BANGLADESHI_VILLAGE && engine.datePalmRoadActive) 8.5f else 12f
            val baseIndex = (engine.distanceMeters * 0.85f / propSpacing).toInt()
            val propOffset = (engine.distanceMeters * 0.85f) % propSpacing
            val count = if (city == CityType.BANGLADESHI_VILLAGE && engine.datePalmRoadActive) 7 else 5
            for (i in 0..count) {
                val pz = -54f + i * propSpacing + propOffset
                val idx = abs(baseIndex - i + 100)
                when {
                    kind == RunEnvironmentKind.HILLS -> {
                        pr.drawHillSideProp(sh, stack, vpMatrix, -5.0f, pz, idx, elapsedTime)
                        pr.drawHillSideProp(sh, stack, vpMatrix, 5.0f, pz, idx + 1, elapsedTime)
                    }
                    kind.isTrainZone -> {
                        val isUrban = kind == RunEnvironmentKind.CITY_METRO_TRAIN
                        pr.drawRailwaySceneryProp(sh, stack, vpMatrix, -5.1f, pz, idx, isUrban)
                        pr.drawRailwaySceneryProp(sh, stack, vpMatrix, 5.1f, pz, idx + 1, isUrban)
                    }
                    city == CityType.BANGLADESHI_VILLAGE -> {
                        stack.push(); stack.translate(0f, 0f, pz)
                        pr.drawVillageRoadsideProp(sh, stack, vpMatrix, -4.9f, idx, elapsedTime, engine.datePalmRoadActive, engine.paddyFieldSectionActive)
                        pr.drawVillageRoadsideProp(sh, stack, vpMatrix, 4.9f, idx + 1, elapsedTime, engine.datePalmRoadActive, engine.paddyFieldSectionActive)
                        stack.pop()
                    }
                    else -> {
                        pr.drawRoadsideProp(sh, stack, vpMatrix, city, -5.2f, pz, idx, elapsedTime)
                        pr.drawRoadsideProp(sh, stack, vpMatrix, city, 5.2f, pz, idx + 1, elapsedTime)
                    }
                }
            }
        }

        // Distant Dhaka skyline landmarks
        if (city == CityType.DHAKA) {
            sh.setMaterial(0.16f, 0.18f, 0.28f, roughness = 0.65f)
            for (i in -3..3) {
                val h = 7f + (abs(i) % 3) * 3.5f
                drawBox(sh, i * 6.5f, h * 0.5f, -58f, 4.5f, h, 3.5f)
            }
        }
    }

    private fun drawBox(sh: LitShaderProgram, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push()
        stack.translate(cx, cy, cz)
        stack.scale(sx, sy, sz)
        cube?.draw(sh, stack, vpMatrix)
        stack.pop()
    }

    private fun resolveRunnerAnimState(): CharacterAnimState {
        return when (engine.runnerState) {
            RunnerState.TRIPPED -> CharacterAnimState.HURT
            RunnerState.CAUGHT_BY_DOG, RunnerState.GAME_OVER -> CharacterAnimState.FALLING
            else -> when (engine.activePowerUp) {
                PowerUpType.MOTORBIKE -> CharacterAnimState.MOTORCYCLE_RIDING
                PowerUpType.BICYCLE -> CharacterAnimState.BICYCLE_RIDING
                PowerUpType.JETPACK -> CharacterAnimState.FLYING
                else -> when (engine.runnerState) {
                    RunnerState.JUMPING, RunnerState.FALLING -> CharacterAnimState.JUMPING
                    RunnerState.DUCKING -> CharacterAnimState.SLIDING
                    RunnerState.LANDING -> CharacterAnimState.LANDING
                    else -> if (engine.runSpeedZ > 0.58f) CharacterAnimState.SPRINTING else CharacterAnimState.RUNNING
                }
            }
        }
    }

    fun release() {
        shader?.release()
        humanRenderer?.release()
        alienRenderer?.release()
        creatureRenderer?.release()
        propsRenderer?.release()
        roadSegmentMesh?.release()
        groundMesh?.release()
        cube?.release()
        sphere?.release()
        textures?.releaseAll()
    }
}
