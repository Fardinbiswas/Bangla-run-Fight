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
        const val WORLD_UNITS_PER_METER = 0.85f
    }

    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var skyShader: SkyDomeShader? = null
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
        skyShader = SkyDomeShader()
        textures = TextureManager(appContext)
        humanRenderer = HumanCharacter3DRenderer(textures!!)
        alienRenderer = AlienCharacter3DRenderer(textures!!)
        creatureRenderer = CreatureCharacter3DRenderer(textures!!)
        propsRenderer = WorldProps3DRenderer(textures!!)

        roadSegmentMesh = MeshPrimitives.createGroundPlane(ROAD_WIDTH, 12.1f, repeatU = 1f, repeatV = 2f)
        groundMesh = MeshPrimitives.createGroundPlane(150f, 150f, repeatU = 14f, repeatV = 14f)
        cube = MeshPrimitives.createUnitCube()
        sphere = MeshPrimitives.createUnitSphere(10, 14)

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, if (aspectRatio < 0.75f) 56f else 50f, aspectRatio, 0.25f, 148f)
    }

    private data class EnvMood(
        val zenithR: Float, val zenithG: Float, val zenithB: Float,
        val horizonR: Float, val horizonG: Float, val horizonB: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val lightR: Float, val lightG: Float, val lightB: Float,
        val skyAmbR: Float, val skyAmbG: Float, val skyAmbB: Float,
        val gndAmbR: Float, val gndAmbG: Float, val gndAmbB: Float,
        val fogR: Float, val fogG: Float, val fogB: Float,
        val fogDensity: Float,
        val cloudAmount: Float
    )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun lerpMood(a: EnvMood, b: EnvMood, t: Float): EnvMood = EnvMood(
        lerp(a.zenithR, b.zenithR, t), lerp(a.zenithG, b.zenithG, t), lerp(a.zenithB, b.zenithB, t),
        lerp(a.horizonR, b.horizonR, t), lerp(a.horizonG, b.horizonG, t), lerp(a.horizonB, b.horizonB, t),
        lerp(a.sunR, b.sunR, t), lerp(a.sunG, b.sunG, t), lerp(a.sunB, b.sunB, t),
        lerp(a.lightR, b.lightR, t), lerp(a.lightG, b.lightG, t), lerp(a.lightB, b.lightB, t),
        lerp(a.skyAmbR, b.skyAmbR, t), lerp(a.skyAmbG, b.skyAmbG, t), lerp(a.skyAmbB, b.skyAmbB, t),
        lerp(a.gndAmbR, b.gndAmbR, t), lerp(a.gndAmbG, b.gndAmbG, t), lerp(a.gndAmbB, b.gndAmbB, t),
        lerp(a.fogR, b.fogR, t), lerp(a.fogG, b.fogG, t), lerp(a.fogB, b.fogB, t),
        lerp(a.fogDensity, b.fogDensity, t),
        lerp(a.cloudAmount, b.cloudAmount, t)
    )

    private fun moodForKind(kind: RunEnvironmentKind, city: CityType): EnvMood = when {
        // Bright sunny Dhaka daylight (matching Ref Images 1 & 2 top!)
        kind == RunEnvironmentKind.CITY_ROAD || kind == RunEnvironmentKind.CITY_METRO_TRAIN || kind == RunEnvironmentKind.FLYOVER -> EnvMood(
            zenithR = 0.14f, zenithG = 0.50f, zenithB = 0.90f,
            horizonR = 0.62f, horizonG = 0.82f, horizonB = 0.98f,
            sunR = 1.0f, sunG = 0.95f, sunB = 0.80f,
            lightR = 1.28f, lightG = 1.22f, lightB = 1.12f,
            skyAmbR = 0.50f, skyAmbG = 0.72f, skyAmbB = 0.96f,
            gndAmbR = 0.24f, gndAmbG = 0.24f, gndAmbB = 0.26f,
            fogR = 0.60f, fogG = 0.78f, fogB = 0.95f,
            fogDensity = 0.0046f,
            cloudAmount = 0.68f
        )
        // Bright sunny Rajbari railway & countryside
        kind == RunEnvironmentKind.RAJBARI_TRAIN || kind == RunEnvironmentKind.RAJBARI_ROAD -> EnvMood(
            zenithR = 0.12f, zenithG = 0.52f, zenithB = 0.92f,
            horizonR = 0.64f, horizonG = 0.86f, horizonB = 0.98f,
            sunR = 1.0f, sunG = 0.96f, sunB = 0.82f,
            lightR = 1.30f, lightG = 1.26f, lightB = 1.12f,
            skyAmbR = 0.52f, skyAmbG = 0.78f, skyAmbB = 0.98f,
            gndAmbR = 0.24f, gndAmbG = 0.36f, gndAmbB = 0.20f,
            fogR = 0.62f, fogG = 0.84f, fogB = 0.96f,
            fogDensity = 0.0044f,
            cloudAmount = 0.74f
        )
        // Lush sunlit River & Mountain hills
        kind.isRiverZone -> EnvMood(
            zenithR = 0.10f, zenithG = 0.50f, zenithB = 0.90f,
            horizonR = 0.62f, horizonG = 0.88f, horizonB = 0.98f,
            sunR = 1.0f, sunG = 0.96f, sunB = 0.84f,
            lightR = 1.28f, lightG = 1.25f, lightB = 1.15f,
            skyAmbR = 0.52f, skyAmbG = 0.82f, skyAmbB = 0.98f,
            gndAmbR = 0.18f, gndAmbG = 0.38f, gndAmbB = 0.44f,
            fogR = 0.60f, fogG = 0.86f, fogB = 0.96f,
            fogDensity = 0.0042f,
            cloudAmount = 0.70f
        )
        kind == RunEnvironmentKind.HILLS -> EnvMood(
            zenithR = 0.14f, zenithG = 0.50f, zenithB = 0.86f,
            horizonR = 0.58f, horizonG = 0.84f, horizonB = 0.88f,
            sunR = 1.0f, sunG = 0.94f, sunB = 0.74f,
            lightR = 1.28f, lightG = 1.24f, lightB = 1.04f,
            skyAmbR = 0.48f, skyAmbG = 0.78f, skyAmbB = 0.88f,
            gndAmbR = 0.18f, gndAmbG = 0.42f, gndAmbB = 0.18f,
            fogR = 0.56f, fogG = 0.82f, fogB = 0.86f,
            fogDensity = 0.0048f,
            cloudAmount = 0.78f
        )
        city == CityType.GAZIPUR -> EnvMood(
            zenithR = 0.24f, zenithG = 0.52f, zenithB = 0.82f,
            horizonR = 0.76f, horizonG = 0.80f, horizonB = 0.86f,
            sunR = 1.0f, sunG = 0.88f, sunB = 0.64f,
            lightR = 1.24f, lightG = 1.14f, lightB = 0.98f,
            skyAmbR = 0.54f, skyAmbG = 0.66f, skyAmbB = 0.80f,
            gndAmbR = 0.26f, gndAmbG = 0.24f, gndAmbB = 0.20f,
            fogR = 0.72f, fogG = 0.78f, fogB = 0.84f,
            fogDensity = 0.0052f,
            cloudAmount = 0.56f
        )
        else -> EnvMood(
            // Lush sunny Bangladeshi Village (matching Ref Image 2 bottom!)
            zenithR = 0.14f, zenithG = 0.54f, zenithB = 0.94f,
            horizonR = 0.66f, horizonG = 0.88f, horizonB = 0.98f,
            sunR = 1.0f, sunG = 0.95f, sunB = 0.76f,
            lightR = 1.32f, lightG = 1.26f, lightB = 1.06f,
            skyAmbR = 0.52f, skyAmbG = 0.82f, skyAmbB = 0.96f,
            gndAmbR = 0.26f, gndAmbG = 0.44f, gndAmbB = 0.18f,
            fogR = 0.64f, fogG = 0.86f, fogB = 0.94f,
            fogDensity = 0.0040f,
            cloudAmount = 0.72f
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        val city = engine.city
        val em = engine.envManager
        // Smooth seamless crossfade between previous -> current -> next environment moods!
        val currMood = moodForKind(em.currentKind, city)
        val entryT = em.computeEntrySettleBlend(engine.distanceMeters)
        val exitT = em.computeUpcomingBlend(engine.distanceMeters)
        val moodAfterEntry = lerpMood(moodForKind(em.previousKind, city), currMood, entryT)
        val mood = lerpMood(moodAfterEntry, moodForKind(em.nextKind, city), exitT * 0.65f)

        GLES30.glClearColor(mood.horizonR, mood.horizonG, mood.horizonB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Procedural atmospheric sky dome with gradient, glowing sun halo & drifting cumulus clouds
        skyShader?.draw(
            zenithR = mood.zenithR, zenithG = mood.zenithG, zenithB = mood.zenithB,
            horizonR = mood.horizonR, horizonG = mood.horizonG, horizonB = mood.horizonB,
            sunR = mood.sunR, sunG = mood.sunG, sunB = mood.sunB,
            sunScreenX = if (city == CityType.DHAKA) 0.74f else 0.68f,
            sunScreenY = 0.80f,
            cloudR = 0.98f, cloudG = 0.99f, cloudB = 1.0f,
            cloudAmount = mood.cloudAmount,
            time = elapsedTime,
            aspect = aspectRatio
        )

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
        sh.setLighting(
            lightDirX = if (city == CityType.DHAKA) -2.4f else 2.8f,
            lightDirY = 6.6f,
            lightDirZ = 3.2f,
            lightR = mood.lightR, lightG = mood.lightG, lightB = mood.lightB,
            skyR = mood.skyAmbR, skyG = mood.skyAmbG, skyB = mood.skyAmbB,
            groundR = mood.gndAmbR, groundG = mood.gndAmbG, groundB = mood.gndAmbB,
            rimR = mood.sunR, rimG = mood.sunG, rimB = mood.sunB,
            camX = smoothCamX, camY = smoothCamY, camZ = camZ,
            fogR = mood.fogR, fogG = mood.fogG, fogB = mood.fogB,
            fogDensity = mood.fogDensity
        )

        stack.reset()
        drawEnvironmentAndRoad(sh, pr, city, exitT)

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

    private fun drawEnvironmentAndRoad(sh: LitShaderProgram, pr: WorldProps3DRenderer, city: CityType, exitBlend: Float) {
        val em = engine.envManager
        val currKind = em.currentKind
        val asphaltTex = textures?.getRoadTexture() ?: 0
        val dirtTex = textures?.getVillageDirtRoadTexture() ?: 0
        val curbTex = textures?.getCurbStripeTexture() ?: 0
        val concreteTex = textures?.getConcreteTexture() ?: 0
        val paddyTex = textures?.getPaddyFieldTexture() ?: 0
        val waterTex = textures?.getWaterTexture() ?: 0
        val scrollOffset = (engine.distanceMeters * WORLD_UNITS_PER_METER) % 12f
        val baseSegIdx = (engine.distanceMeters * WORLD_UNITS_PER_METER / 12f).toInt()

        // Distant horizon ground backdrop (never shows empty void or black drop!)
        val showRiverUnderCurrent = currKind.isRiverZone
        when {
            showRiverUnderCurrent -> {
                val waterScroll = (engine.distanceMeters * 0.45f) % 12f
                sh.setMaterial(0.86f, 0.96f, 1.0f, roughness = 0.10f, metallic = 0.48f, textureId = waterTex)
                stack.push()
                stack.translate(0f, -1.6f, -45f + waterScroll)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
                val boatSlide = ((elapsedTime * 1.4f) % 24f) - 12f
                pr.drawRiverBoat(sh, stack, vpMatrix, -9.2f + boatSlide * 0.4f, -24f, elapsedTime)
                pr.drawRiverBoat(sh, stack, vpMatrix, 9.5f - boatSlide * 0.35f, -38f, elapsedTime + 1.5f)
            }
            currKind == RunEnvironmentKind.FLYOVER -> {
                sh.setMaterial(0.22f, 0.24f, 0.28f, roughness = 0.92f)
                stack.push()
                stack.translate(0f, -6.0f, -45f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            city == CityType.BANGLADESHI_VILLAGE || city == CityType.RAJBARI -> {
                sh.setMaterial(0.95f, 1.0f, 0.92f, roughness = 0.90f, textureId = paddyTex)
                stack.push()
                stack.translate(0f, -0.06f, -45f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            city == CityType.DHAKA -> {
                // Continuous concrete sidewalk apron & urban ground
                sh.setMaterial(0.76f, 0.74f, 0.70f, roughness = 0.88f, textureId = concreteTex)
                stack.push()
                stack.translate(0f, -0.06f, -45f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            else -> {
                sh.setMaterial(0.36f, 0.32f, 0.26f, roughness = 0.92f)
                stack.push()
                stack.translate(0f, -0.06f, -45f + scrollOffset)
                groundMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }

        // Track whether ANY visible segment hosts the elevated Dhaka Metro viaduct for overhead MRT train
        var sawMetroViaduct = false
        var firstMetroLeadZ = -26f

        // Overlapping segment-based road & scenery generation:
        // Each segment resolves its own true kind at dAtSeg so upcoming environments appear
        // on the horizon while previous environments remain intact behind the player!
        for (seg in -7..1) {
            val segZ = seg * 12f + scrollOffset
            val segIdx = abs(baseSegIdx - seg + 100)
            val dAtSeg = engine.distanceMeters - (segZ / WORLD_UNITS_PER_METER)
            val segKind = em.kindAtDistance(dAtSeg)
            val isDhakaUrban = city == CityType.DHAKA && !segKind.isRiverZone

            val segRoadTex = when {
                segKind == RunEnvironmentKind.VILLAGE_ROAD -> dirtTex
                else -> asphaltTex
            }
            sh.setMaterial(1f, 1f, 1f, roughness = 0.70f, metallic = 0.06f, textureId = segRoadTex)
            stack.push()
            stack.translate(0f, 0f, segZ)
            roadSegmentMesh?.draw(sh, stack, vpMatrix)
            stack.pop()

            // Curbs: iconic black-and-white striped Dhaka curbs on urban avenues!
            if (isDhakaUrban && segKind != RunEnvironmentKind.FLYOVER) {
                sh.setMaterial(1f, 1f, 1f, roughness = 0.74f, textureId = curbTex)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.32f, 0.12f, segZ, 0.64f, 0.26f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.32f, 0.12f, segZ, 0.64f, 0.26f, 12.1f)
                // Raised concrete pedestrian sidewalk apron
                sh.setMaterial(0.84f, 0.82f, 0.78f, roughness = 0.84f, textureId = concreteTex)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 1.55f, 0.08f, segZ, 1.85f, 0.18f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 1.55f, 0.08f, segZ, 1.85f, 0.18f, 12.1f)
            } else if (!segKind.isRiverZone && segKind != RunEnvironmentKind.FLYOVER) {
                val (cr, cg, cb) = when {
                    segKind == RunEnvironmentKind.HILLS -> Triple(0.46f, 0.40f, 0.30f)
                    segKind == RunEnvironmentKind.RAJBARI_TRAIN -> Triple(0.54f, 0.48f, 0.40f)
                    city == CityType.RAJBARI -> Triple(0.32f, 0.60f, 0.22f)
                    city == CityType.GAZIPUR -> Triple(0.46f, 0.48f, 0.52f)
                    else -> Triple(0.28f, 0.62f, 0.20f)
                }
                sh.setMaterial(cr, cg, cb, roughness = 0.86f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.55f, 0.08f, segZ, 1.1f, 0.22f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.55f, 0.08f, segZ, 1.1f, 0.22f, 12.1f)
            }

            // Ground-level ballast + rails ONLY on true ground train zones (or under a trailing coach exiting) — NEVER on Dhaka Metro!
            val hasTrainOnSeg = segKind != RunEnvironmentKind.CITY_METRO_TRAIN && engine.trains.any { car ->
                val wf = (car.zFront - CityRunEngine.PLAYER_Z) * Z_SCALE
                val wb = (car.zBack - CityRunEngine.PLAYER_Z) * Z_SCALE
                wb <= segZ + 6.5f && wf >= segZ - 6.5f
            }
            if (segKind.isTrainZone || hasTrainOnSeg) {
                pr.drawRailwayTracks(sh, stack, vpMatrix, segZ, LANE_SPACING)
            }

            // Per-segment architecture / elevated structures / river bridges / village scenery!
            when {
                segKind == RunEnvironmentKind.FLYOVER -> {
                    pr.drawFlyoverSegmentDecor(sh, stack, vpMatrix, segZ, ROAD_WIDTH, segIdx)
                }
                segKind.isRiverZone -> {
                    // Continuous bridge parapet railings & stone piers over shimmering water
                    sh.setMaterial(0.86f, 0.88f, 0.90f, roughness = 0.72f, textureId = concreteTex)
                    drawBox(sh, -ROAD_WIDTH * 0.5f - 0.20f, 0.58f, segZ, 0.30f, 1.16f, 12.1f)
                    drawBox(sh, ROAD_WIDTH * 0.5f + 0.20f, 0.58f, segZ, 0.30f, 1.16f, 12.1f)
                    drawBox(sh, -ROAD_WIDTH * 0.5f - 0.20f, 1.24f, segZ - 3.5f, 0.36f, 0.28f, 0.52f)
                    drawBox(sh, ROAD_WIDTH * 0.5f + 0.20f, 1.24f, segZ - 3.5f, 0.36f, 0.28f, 0.52f)
                    drawBox(sh, -ROAD_WIDTH * 0.5f - 0.20f, 1.24f, segZ + 3.5f, 0.36f, 0.28f, 0.52f)
                    drawBox(sh, ROAD_WIDTH * 0.5f + 0.20f, 1.24f, segZ + 3.5f, 0.36f, 0.28f, 0.52f)
                    // Bridge underside piers into water
                    drawBox(sh, -3.2f, -1.0f, segZ, 0.9f, 2.0f, 1.1f)
                    drawBox(sh, 3.2f, -1.0f, segZ, 0.9f, 2.0f, 1.1f)
                    if (!showRiverUnderCurrent) {
                        // Draw local river water strip directly underneath upcoming river bridge segment!
                        sh.setMaterial(0.84f, 0.95f, 1.0f, roughness = 0.10f, metallic = 0.48f, textureId = waterTex)
                        drawBox(sh, 0f, -0.02f, segZ, 52f, 0.04f, 12.2f)
                    }
                }
                segKind == RunEnvironmentKind.CITY_METRO_TRAIN -> {
                    sawMetroViaduct = true
                    firstMetroLeadZ = segZ
                    // Left side: full Dhaka buildings, balconies, shops, trees & "ঢাকা মেট্রো রেল" billboard
                    val density = if (em.nextKind == RunEnvironmentKind.FLYOVER) 1.0f - exitBlend * 0.25f else 1.0f
                    pr.drawRoadsideProp(sh, stack, vpMatrix, CityType.DHAKA, -5.2f, segZ, segIdx, elapsedTime, density)
                    // Right side: physically ELEVATED concrete Dhaka Metro Rail viaduct on massive T-pillars!
                    pr.drawElevatedMetroViaductSegment(sh, stack, vpMatrix, segZ, segIdx, elapsedTime)
                    if (segIdx % 5 == 0 && segZ < -18f) {
                        pr.drawOverheadFootbridge(sh, stack, vpMatrix, segZ, isRailwayStyle = false)
                    }
                }
                segKind == RunEnvironmentKind.HILLS -> {
                    pr.drawHillSideProp(sh, stack, vpMatrix, -5.0f, segZ, segIdx, elapsedTime)
                    pr.drawHillSideProp(sh, stack, vpMatrix, 5.0f, segZ, segIdx + 1, elapsedTime)
                }
                segKind.isTrainZone -> {
                    pr.drawRailwaySceneryProp(sh, stack, vpMatrix, -5.0f, segZ, segIdx, isUrbanMetro = false)
                    pr.drawRailwaySceneryProp(sh, stack, vpMatrix, 5.2f, segZ, segIdx + 1, isUrbanMetro = false)
                    if (segIdx % 4 == 0 && segZ < -20f) {
                        pr.drawOverheadFootbridge(sh, stack, vpMatrix, segZ, isRailwayStyle = true)
                    }
                }
                segKind == RunEnvironmentKind.VILLAGE_ROAD -> {
                    val isFar = segZ < -56f
                    stack.push(); stack.translate(0f, 0f, segZ)
                    pr.drawVillageRoadsideProp(sh, stack, vpMatrix, -4.6f, segIdx, elapsedTime, engine.datePalmRoadActive, engine.paddyFieldSectionActive, isFar)
                    pr.drawVillageRoadsideProp(sh, stack, vpMatrix, 4.6f, segIdx + 1, elapsedTime, engine.datePalmRoadActive, engine.paddyFieldSectionActive, isFar)
                    stack.pop()
                }
                else -> {
                    val density = if (city == CityType.DHAKA && em.nextKind == RunEnvironmentKind.FLYOVER) {
                        1.0f - exitBlend * 0.28f
                    } else 1.0f
                    pr.drawRoadsideProp(sh, stack, vpMatrix, city, -5.2f, segZ, segIdx, elapsedTime, density)
                    pr.drawRoadsideProp(sh, stack, vpMatrix, city, 5.2f, segZ, segIdx + 1, elapsedTime, density)
                    if (city == CityType.DHAKA && segIdx % 6 == 0 && segZ < -24f) {
                        pr.drawOverheadFootbridge(sh, stack, vpMatrix, segZ, isRailwayStyle = false)
                    }
                }
            }
        }

        // Animated sleek white/green/red Dhaka MRT Line-6 metro train gliding overhead on viaduct!
        if (sawMetroViaduct) {
            val glideOffset = ((elapsedTime * 15f) % 92f) - 18f
            val trainLeadZ = (-64f + glideOffset).coerceAtMost(firstMetroLeadZ + 44f)
            pr.drawOverheadDhakaMetroTrain(sh, stack, vpMatrix, trainLeadZ, elapsedTime)
        }

        // Distant horizon landmarks (Dhaka skyline OR lush Bandarban hills for Village/Rajbari!)
        when (city) {
            CityType.DHAKA -> {
                val fTex = textures?.getBuildingFacadeVariantTexture(1) ?: 0
                sh.setMaterial(0.62f, 0.72f, 0.84f, roughness = 0.68f, textureId = fTex)
                for (i in -4..4) {
                    val h = 11f + (abs(i * 3) % 4) * 4.5f
                    drawBox(sh, i * 7.2f, h * 0.5f, -76f, 5.2f, h, 4.2f)
                }
            }
            CityType.BANGLADESHI_VILLAGE -> {
                // Soft distant Bandarban green mountain silhouettes framing the horizon (Ref Image 2 bottom!)
                sh.setMaterial(0.16f, 0.48f, 0.34f, roughness = 0.94f)
                for (i in -3..3) {
                    val mh = 11f + (abs(i * 5) % 3) * 5.2f
                    stack.push()
                    stack.translate(i * 15f, mh * 0.32f, -88f)
                    stack.scale(24f, mh, 14f)
                    sphere?.draw(sh, stack, vpMatrix)
                    stack.pop()
                }
            }
            CityType.RAJBARI -> {
                sh.setMaterial(0.16f, 0.46f, 0.24f, roughness = 0.94f)
                for (i in -3..3) {
                    val mh = 5.5f + (abs(i) % 2) * 3.0f
                    stack.push()
                    stack.translate(i * 14f, mh * 0.28f, -86f)
                    stack.scale(19f, mh, 10f)
                    sphere?.draw(sh, stack, vpMatrix)
                    stack.pop()
                }
            }
            CityType.GAZIPUR -> {}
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
        skyShader?.release()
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
