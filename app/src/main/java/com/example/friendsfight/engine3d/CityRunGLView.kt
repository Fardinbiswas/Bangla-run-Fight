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
    private var smoothCamZ = 5.85f
    private var smoothLookY = 1.35f
    private var smoothLookZ = -12f
    private var prevPlayerY = 0f
    private var landingTimer = 0f
    private var aspectRatio = 0.56f
    private var cachedAsphaltTex = 0
    private var cachedDirtTex = 0
    private var cachedCurbTex = 0
    private var cachedConcreteTex = 0
    private var cachedPaddyTex = 0
    private var cachedWaterTex = 0
    private var cachedFacadeTex1 = 0
    private var superTexturesReady = false
    private var cachedSuperDirtTex = 0
    private var cachedSuperAsphaltTex = 0
    private var cachedSuperBambooTex = 0
    private var cachedSuperThatchTex = 0
    private var cachedSuperPaddyTex = 0
    private var cachedSuperWaterTex = 0
    private var fpsAccumTime = 0f
    private var fpsAccumFrames = 0
    private var activeFarClip = 148f
    private var smoothFov = 56f
    private var viewportW = 1080
    private var viewportH = 1920
    private val blendedMood = EnvMood(0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0.004f, 0.7f)
    private val tempObsSnap = ArrayList<RunObstacle>(24)
    private val tempTrainSnap = ArrayList<TrainCarriage>(16)
    private val tempCoinSnap = ArrayList<RunCoin>(64)
    private val tempPupSnap = ArrayList<RunPowerUp>(8)
    private val tempPartSnap = ArrayList<RunnerParticle>(40)
    private val tempRescueSnap = ArrayList<RescueMarker>(8)
    private val tempSmashedSnap = ArrayList<SmashedVehicle>(BusSmashPhysics.POOL_SIZE)
    private val tempTrainPoseSnap = ArrayList<TrainCarriagePose>(VehicleScaleConfig.TRAIN_CARRIAGE_COUNT)
    private val locationBoardTexMap = HashMap<String, Int>()
    private val locationRoute = BanglaLocationCatalog.locationsFor(engine.city)
    private val companionNpcFighter = createNakib(0f)
    private val aiRunnerTemplateMap: Map<String, Fighter> = getAllPlayableCharacters().associateBy { it.id }
    // Fixed pooled rain streak offsets (zero GC allocation during RAIN weather!)
    private val rainOffsetX = FloatArray(56) { ((it * 17) % 100) / 100f * 14f - 7f }
    private val rainOffsetY = FloatArray(56) { ((it * 31) % 100) / 100f * 9f + 0.5f }
    private val rainOffsetZ = FloatArray(56) { -((it * 23) % 100) / 100f * 26f + 4f }
    // Fixed pooled wind/speed streaks for Flow 3x+, Speed Boost, Motorbike & Jetpack!
    private val windOffsetX = FloatArray(20) { (if (it % 2 == 0) -1f else 1f) * (2.6f + (it % 5) * 0.72f) }
    private val windOffsetY = FloatArray(20) { 0.8f + (it % 7) * 0.58f }
    private val windPhaseZ = FloatArray(20) { (it * 0.13f) % 1f }

    fun initContext(ctx: Context) {
        appContext = ctx
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader = LitShaderProgram()
        skyShader = SkyDomeShader()
        val texMgr = TextureManager(appContext)
        // Prewarm ALL Run Mode GPU textures & Bengali location signboards upfront — ZERO mid-run stalls!
        texMgr.prewarmRunTextures(engine.city)
        locationBoardTexMap.clear()
        for (loc in locationRoute) {
            locationBoardTexMap["loc_${loc.id}"] = texMgr.getLocationBoardTexture(loc)
            if (loc.isTwinHouseSecondBoard != null) {
                locationBoardTexMap["loc_${loc.id}_b2"] = texMgr.getLocationSecondBoardTexture(loc)
            }
        }
        textures = texMgr
        cachedAsphaltTex = texMgr.getRoadTexture()
        cachedDirtTex = texMgr.getVillageDirtRoadTexture()
        cachedCurbTex = texMgr.getCurbStripeTexture()
        cachedConcreteTex = texMgr.getConcreteTexture()
        cachedPaddyTex = texMgr.getPaddyFieldTexture()
        cachedWaterTex = texMgr.getWaterTexture()
        cachedFacadeTex1 = texMgr.getBuildingFacadeVariantTexture(1)
        superTexturesReady = false
        if (engine.graphicsMode == GraphicsQualityMode.SUPER) {
            ensureSuperTextures(texMgr)
        }
        humanRenderer = HumanCharacter3DRenderer(texMgr)
        alienRenderer = AlienCharacter3DRenderer(texMgr)
        creatureRenderer = CreatureCharacter3DRenderer(texMgr)
        propsRenderer = WorldProps3DRenderer(texMgr)

        roadSegmentMesh = MeshPrimitives.createGroundPlane(ROAD_WIDTH, 12.1f, repeatU = 1f, repeatV = 2f)
        groundMesh = MeshPrimitives.createGroundPlane(150f, 150f, repeatU = 14f, repeatV = 14f)
        cube = MeshPrimitives.createUnitCube()
        sphere = MeshPrimitives.createUnitSphere(10, 14)

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        viewportW = width
        viewportH = height.coerceAtLeast(1)
        aspectRatio = width.toFloat() / viewportH
        Matrix.perspectiveM(projMatrix, 0, if (aspectRatio < 0.75f) 56f else 50f, aspectRatio, 0.25f, activeFarClip)
    }

    private data class EnvMood(
        var zenithR: Float, var zenithG: Float, var zenithB: Float,
        var horizonR: Float, var horizonG: Float, var horizonB: Float,
        var sunR: Float, var sunG: Float, var sunB: Float,
        var lightR: Float, var lightG: Float, var lightB: Float,
        var skyAmbR: Float, var skyAmbG: Float, var skyAmbB: Float,
        var gndAmbR: Float, var gndAmbG: Float, var gndAmbB: Float,
        var fogR: Float, var fogG: Float, var fogB: Float,
        var fogDensity: Float,
        var cloudAmount: Float
    )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun blendMoodInto(out: EnvMood, a: EnvMood, b: EnvMood, t: Float) {
        out.zenithR = lerp(a.zenithR, b.zenithR, t); out.zenithG = lerp(a.zenithG, b.zenithG, t); out.zenithB = lerp(a.zenithB, b.zenithB, t)
        out.horizonR = lerp(a.horizonR, b.horizonR, t); out.horizonG = lerp(a.horizonG, b.horizonG, t); out.horizonB = lerp(a.horizonB, b.horizonB, t)
        out.sunR = lerp(a.sunR, b.sunR, t); out.sunG = lerp(a.sunG, b.sunG, t); out.sunB = lerp(a.sunB, b.sunB, t)
        out.lightR = lerp(a.lightR, b.lightR, t); out.lightG = lerp(a.lightG, b.lightG, t); out.lightB = lerp(a.lightB, b.lightB, t)
        out.skyAmbR = lerp(a.skyAmbR, b.skyAmbR, t); out.skyAmbG = lerp(a.skyAmbG, b.skyAmbG, t); out.skyAmbB = lerp(a.skyAmbB, b.skyAmbB, t)
        out.gndAmbR = lerp(a.gndAmbR, b.gndAmbR, t); out.gndAmbG = lerp(a.gndAmbG, b.gndAmbG, t); out.gndAmbB = lerp(a.gndAmbB, b.gndAmbB, t)
        out.fogR = lerp(a.fogR, b.fogR, t); out.fogG = lerp(a.fogG, b.fogG, t); out.fogB = lerp(a.fogB, b.fogB, t)
        out.fogDensity = lerp(a.fogDensity, b.fogDensity, t)
        out.cloudAmount = lerp(a.cloudAmount, b.cloudAmount, t)
    }

    private val moodDhaka = EnvMood(0.14f, 0.50f, 0.90f, 0.62f, 0.82f, 0.98f, 1.0f, 0.95f, 0.80f, 1.28f, 1.22f, 1.12f, 0.50f, 0.72f, 0.96f, 0.24f, 0.24f, 0.26f, 0.60f, 0.78f, 0.95f, 0.0046f, 0.68f)
    private val moodRajbari = EnvMood(0.12f, 0.52f, 0.92f, 0.64f, 0.86f, 0.98f, 1.0f, 0.96f, 0.82f, 1.30f, 1.26f, 1.12f, 0.52f, 0.78f, 0.98f, 0.24f, 0.36f, 0.20f, 0.62f, 0.84f, 0.96f, 0.0044f, 0.74f)
    private val moodRiver = EnvMood(0.10f, 0.50f, 0.90f, 0.62f, 0.88f, 0.98f, 1.0f, 0.96f, 0.84f, 1.28f, 1.25f, 1.15f, 0.52f, 0.82f, 0.98f, 0.18f, 0.38f, 0.44f, 0.60f, 0.86f, 0.96f, 0.0042f, 0.70f)
    private val moodHills = EnvMood(0.14f, 0.50f, 0.86f, 0.58f, 0.84f, 0.88f, 1.0f, 0.94f, 0.74f, 1.28f, 1.24f, 1.04f, 0.48f, 0.78f, 0.88f, 0.18f, 0.42f, 0.18f, 0.56f, 0.82f, 0.86f, 0.0048f, 0.78f)
    private val moodGazipur = EnvMood(0.24f, 0.52f, 0.82f, 0.76f, 0.80f, 0.86f, 1.0f, 0.88f, 0.64f, 1.24f, 1.14f, 0.98f, 0.54f, 0.66f, 0.80f, 0.26f, 0.24f, 0.20f, 0.72f, 0.78f, 0.84f, 0.0052f, 0.56f)
    private val moodVillage = EnvMood(0.14f, 0.54f, 0.94f, 0.66f, 0.88f, 0.98f, 1.0f, 0.95f, 0.76f, 1.32f, 1.26f, 1.06f, 0.52f, 0.82f, 0.96f, 0.26f, 0.44f, 0.18f, 0.64f, 0.86f, 0.94f, 0.0040f, 0.72f)
    private val moodPadma = EnvMood(0.10f, 0.46f, 0.88f, 0.56f, 0.82f, 0.96f, 1.0f, 0.96f, 0.86f, 1.30f, 1.26f, 1.18f, 0.52f, 0.80f, 0.98f, 0.18f, 0.36f, 0.44f, 0.56f, 0.80f, 0.94f, 0.0038f, 0.68f)
    private val tempEntryMood = EnvMood(0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0f,0f,0f, 0.004f, 0.7f)

    private fun moodForKind(kind: RunEnvironmentKind, city: CityType): EnvMood = when {
        kind == RunEnvironmentKind.PADMA_DECK || city == CityType.PADMA_BRIDGE -> moodPadma
        kind == RunEnvironmentKind.CITY_ROAD || kind == RunEnvironmentKind.CITY_METRO_TRAIN || kind == RunEnvironmentKind.FLYOVER -> moodDhaka
        kind == RunEnvironmentKind.RAJBARI_TRAIN || kind == RunEnvironmentKind.RAJBARI_ROAD -> moodRajbari
        kind.isRiverZone -> moodRiver
        kind == RunEnvironmentKind.HILLS -> moodHills
        city == CityType.GAZIPUR -> moodGazipur
        else -> moodVillage
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        val city = engine.city
        val em = engine.envManager
        val isSuper = engine.graphicsMode == GraphicsQualityMode.SUPER
        val effTier = engine.effectiveSuperTier
        val targetFar = if (isSuper) effTier.farClipZ else 148f
        val baseFov = if (aspectRatio < 0.75f) 56f else 50f
        val targetFov = baseFov + engine.flowController.computeCameraFovBoost(
            runSpeedZ = engine.runSpeedZ,
            activePowerUp = engine.activePowerUp,
            speedBoostActive = engine.activeBonusPowerUp == PowerUpType.SPEED_BOOST
        )
        val fovLerp = 1f - kotlin.math.exp(-5.0f * dt)
        smoothFov += (targetFov - smoothFov) * fovLerp
        if (kotlin.math.abs(targetFar - activeFarClip) > 1f || kotlin.math.abs(targetFov - smoothFov) > 0.12f) {
            activeFarClip = targetFar
            Matrix.perspectiveM(projMatrix, 0, smoothFov, aspectRatio, 0.25f, activeFarClip)
        }
        if (isSuper && !superTexturesReady) {
            textures?.let { ensureSuperTextures(it) }
        }
        // Smart silent FPS management: updates optional FPS indicator and steps down Super tier
        // automatically on sustained lag — NEVER spams warnings or forces Existing Graphics!
        if (!engine.isPaused) {
            fpsAccumTime += dt
            fpsAccumFrames++
            if (fpsAccumTime >= 2.2f) {
                val avgFps = fpsAccumFrames / fpsAccumTime
                engine.currentFps = avgFps.toInt()
                if (isSuper && avgFps < 26f) {
                    engine.stepDownEffectiveSuperTier()
                }
                fpsAccumTime = 0f
                fpsAccumFrames = 0
            }
        } else {
            fpsAccumTime = 0f
            fpsAccumFrames = 0
        }
        // Smooth seamless crossfade between previous -> current -> next environment moods (ZERO GC!)
        val currMood = moodForKind(em.currentKind, city)
        val entryT = em.computeEntrySettleBlend(engine.distanceMeters)
        val exitT = em.computeUpcomingBlend(engine.distanceMeters)
        blendMoodInto(tempEntryMood, moodForKind(em.previousKind, city), currMood, entryT)
        blendMoodInto(blendedMood, tempEntryMood, moodForKind(em.nextKind, city), exitT * 0.65f)
        val mood = blendedMood
        val tod = engine.timeOfDay
        val wx = engine.weatherKind
        val lightning = engine.thunderFlashAmount * 0.55f
        val zenR = (mood.zenithR * tod.skyMultR * wx.ambientDim + lightning).coerceIn(0f, 1f)
        val zenG = (mood.zenithG * tod.skyMultG * wx.ambientDim + lightning).coerceIn(0f, 1f)
        val zenB = (mood.zenithB * tod.skyMultB * wx.ambientDim + lightning * 1.15f).coerceIn(0f, 1f)
        val horR = (mood.horizonR * tod.skyMultR * wx.ambientDim + lightning * 0.85f).coerceIn(0f, 1f)
        val horG = (mood.horizonG * tod.skyMultG * wx.ambientDim + lightning * 0.85f).coerceIn(0f, 1f)
        val horB = (mood.horizonB * tod.skyMultB * wx.ambientDim + lightning).coerceIn(0f, 1f)
        val sunWarmR = ((if (isSuper) (mood.sunR * 1.06f).coerceAtMost(1f) else mood.sunR) * tod.lightMultR).coerceIn(0f, 1f)
        val sunWarmG = ((if (isSuper) mood.sunG * 0.96f else mood.sunG) * tod.lightMultG).coerceIn(0f, 1f)
        val sunWarmB = ((if (isSuper) mood.sunB * 0.84f else mood.sunB) * tod.lightMultB).coerceIn(0f, 1f)
        val fogDens = ((if (isSuper) (mood.fogDensity * 1.28f).coerceAtMost(0.011f) else mood.fogDensity) * wx.fogMult).coerceAtMost(0.018f)
        val scrollOffset = (engine.distanceMeters * WORLD_UNITS_PER_METER) % 12f

        GLES30.glClearColor(horR, horG, horB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Procedural atmospheric sky dome with gradient, glowing sun/moon halo & drifting clouds
        skyShader?.draw(
            zenithR = zenR, zenithG = zenG, zenithB = zenB,
            horizonR = horR, horizonG = horG, horizonB = horB,
            sunR = sunWarmR, sunG = sunWarmG, sunB = sunWarmB,
            sunScreenX = if (city == CityType.DHAKA) 0.74f else 0.68f,
            sunScreenY = if (isSuper) (tod.sunY - 0.04f) else tod.sunY,
            cloudR = if (tod.isDark) 0.34f else if (isSuper) 1.0f else 0.98f,
            cloudG = if (tod.isDark) 0.38f else if (isSuper) 0.98f else 0.99f,
            cloudB = if (tod.isDark) 0.50f else if (isSuper) 0.94f else 1.0f,
            cloudAmount = (if (wx != WeatherKind.CLEAR) mood.cloudAmount + 0.22f else mood.cloudAmount).coerceAtMost(0.96f),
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

        val missionMode = engine.interactiveMission
        val camLerp = 1f - kotlin.math.exp(-7.5f * dt)
        val isPortrait = aspectRatio < 0.75f
        val portraitBoost = (0.52f / aspectRatio.coerceIn(0.42f, 0.75f)).coerceIn(0.92f, 1.24f)
        // Responsive third-person vehicle cameras keeping ENTIRE vehicle, rails/lane/water & road ahead framed cleanly above HUD!
        val targetCamX = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> playerWorldX + (if (isPortrait) 5.2f else 6.8f)
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> playerWorldX * 0.88f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> playerWorldX + (if (isPortrait) 0.55f else 0.95f)
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> playerWorldX + (if (isPortrait) 0.70f else 1.35f)
            InteractiveMissionMode.NONE -> playerWorldX * 0.52f
        }
        smoothCamX += (targetCamX - smoothCamX) * camLerp
        val targetCamY = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> if (isPortrait) 6.6f else 5.8f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> if (isPortrait) 3.35f else 3.05f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> if (isPortrait) 2.95f else 2.55f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> if (isPortrait) 3.15f else 2.85f
            InteractiveMissionMode.NONE -> 3.25f + playerWorldY * 0.72f
        }
        val targetCamZ = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> if (isPortrait) 21.5f * portraitBoost else 18.8f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> if (isPortrait) 8.4f * portraitBoost else 6.8f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> if (isPortrait) 7.2f * portraitBoost else 5.8f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> if (isPortrait) 8.0f * portraitBoost else 6.6f
            InteractiveMissionMode.NONE -> if (engine.activePowerUp == PowerUpType.MOTORBIKE || engine.activePowerUp == PowerUpType.JETPACK) {
                if (isPortrait) 6.35f else 5.85f
            } else {
                if (isPortrait) 5.85f else 5.35f
            }
        }
        val targetLookX = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> playerWorldX
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> playerWorldX * 0.88f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> playerWorldX
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> playerWorldX
            InteractiveMissionMode.NONE -> playerWorldX * 0.65f
        }
        val targetLookY = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 0.85f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 0.72f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 0.72f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> 0.58f
            InteractiveMissionMode.NONE -> 1.35f + playerWorldY * 0.65f
        }
        val targetLookZ = when (missionMode) {
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 2.8f
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> -10.5f
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> -10.5f
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> -10.0f
            InteractiveMissionMode.NONE -> -12f
        }
        smoothCamY += (targetCamY - smoothCamY) * camLerp
        smoothCamZ += (targetCamZ - smoothCamZ) * camLerp
        smoothLookY += (targetLookY - smoothLookY) * camLerp
        smoothLookZ += (targetLookZ - smoothLookZ) * camLerp

        val camZ = smoothCamZ
        val runShake = engine.cameraShakeAmount
        val shX = if (runShake > 0.01f) kotlin.math.sin(elapsedTime * 58f) * runShake * 0.16f else 0f
        val shY = if (runShake > 0.01f) kotlin.math.cos(elapsedTime * 67f) * runShake * 0.12f else 0f
        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamX + shX, smoothCamY + shY, camZ,
            targetLookX, smoothLookY, smoothLookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        sh.use()
        val dimAmb = tod.ambientMult * wx.ambientDim
        sh.setLighting(
            lightDirX = if (city == CityType.DHAKA) -2.4f else 2.8f,
            lightDirY = 6.6f,
            lightDirZ = 3.2f,
            lightR = (if (isSuper) mood.lightR * 1.12f else mood.lightR) * tod.lightMultR * wx.ambientDim,
            lightG = (if (isSuper) mood.lightG * 1.06f else mood.lightG) * tod.lightMultG * wx.ambientDim,
            lightB = (if (isSuper) mood.lightB * 0.95f else mood.lightB) * tod.lightMultB * wx.ambientDim,
            skyR = mood.skyAmbR * dimAmb, skyG = mood.skyAmbG * dimAmb, skyB = mood.skyAmbB * dimAmb,
            groundR = mood.gndAmbR * dimAmb, groundG = mood.gndAmbG * dimAmb, groundB = mood.gndAmbB * dimAmb,
            rimR = sunWarmR, rimG = sunWarmG, rimB = sunWarmB,
            camX = smoothCamX, camY = smoothCamY, camZ = camZ,
            fogR = horR, fogG = horG, fogB = horB,
            fogDensity = fogDens,
            superMode = if (isSuper) 1f else 0f,
            worldScrollZ = scrollOffset
        )

        stack.reset()
        drawEnvironmentAndRoad(sh, pr, city, exitT, isSuper)

        // Draw Obstacles, Trains, Coins, Power-Ups & Particles from zero-GC thread-safe snapshots
        synchronized(engine.entityLock) {
            tempObsSnap.clear(); tempObsSnap.addAll(engine.obstacleList)
            tempTrainSnap.clear(); tempTrainSnap.addAll(engine.trainList)
            tempCoinSnap.clear(); tempCoinSnap.addAll(engine.coinList)
            tempPupSnap.clear(); tempPupSnap.addAll(engine.powerUpList)
            tempPartSnap.clear(); tempPartSnap.addAll(engine.particleList)
            tempRescueSnap.clear(); tempRescueSnap.addAll(engine.rescueMarkerList)
            tempSmashedSnap.clear(); tempSmashedSnap.addAll(engine.smashedVehiclePool)
            tempTrainPoseSnap.clear(); tempTrainPoseSnap.addAll(engine.trainCarriagePoses)
        }

        // Draw Bus-Smash tumbling vehicles flying toward the roadside!
        for (i in 0 until tempSmashedSnap.size) {
            val sv = tempSmashedSnap[i]
            if (sv.active) {
                val wz = (sv.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawSmashedVehicle(sh, stack, vpMatrix, sv, wz)
            }
        }

        for (i in 0 until tempObsSnap.size) {
            val obs = tempObsSnap[i]
            if (obs.z in -0.15f..1.14f) {
                val wx = (obs.laneIndex - 1f) * LANE_SPACING
                val wz = (obs.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawObstacle(sh, stack, vpMatrix, obs.type, wx, wz, variant = (obs.id % 4L).toInt())
            }
        }

        val roofWorldY = CityRunEngine.TRAIN_ROOF_Y * 2.2f
        val rampWorldLen = CityRunEngine.TRAIN_RAMP_LENGTH * Z_SCALE
        for (i in 0 until tempTrainSnap.size) {
            val car = tempTrainSnap[i]
            if (car.zBack <= 1.25f && car.zFront >= -0.20f) {
                val wx = (car.laneIndex - 1f) * LANE_SPACING
                val wzFront = (car.zFront - CityRunEngine.PLAYER_Z) * Z_SCALE
                val wzBack = (car.zBack - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.draw3DTrainCarriage(sh, stack, vpMatrix, car, wx, wzFront, wzBack, roofWorldY, rampWorldLen, elapsedTime)
            }
        }

        for (i in 0 until tempCoinSnap.size) {
            val coin = tempCoinSnap[i]
            if (!coin.collected && coin.z in -0.15f..1.12f) {
                val wx = (coin.laneIndex - 1f) * LANE_SPACING
                val wz = (coin.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawCoin(sh, stack, vpMatrix, wx, coin.heightOffset * 2.2f, wz, elapsedTime, coin.id, coin.isGolden)
            }
        }

        for (i in 0 until tempPupSnap.size) {
            val pup = tempPupSnap[i]
            if (!pup.collected && pup.z in -0.15f..1.12f) {
                val wx = (pup.laneIndex - 1f) * LANE_SPACING
                val wz = (pup.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                pr.drawPowerUpOrb(sh, stack, vpMatrix, pup.type, wx, wz, elapsedTime, worldY = pup.heightOffset * 2.2f)
            }
        }

        // Draw Rescue Markers / Stranded Passengers (drawn ONCE, tailored to active mission!)
        for (i in 0 until tempRescueSnap.size) {
            val rm = tempRescueSnap[i]
            if (!rm.collected && rm.z in -0.22f..1.14f) {
                val wx = (rm.laneIndex - 1f) * LANE_SPACING
                val wz = (rm.z - CityRunEngine.PLAYER_Z) * Z_SCALE
                when (missionMode) {
                    InteractiveMissionMode.RANGAMATI_BOAT_RESCUE ->
                        pr.drawStrandedPassenger(sh, stack, vpMatrix, wx, wz, elapsedTime, i, onWater = true)
                    InteractiveMissionMode.DHAKA_BUS_RESCUE ->
                        pr.drawStrandedPassenger(sh, stack, vpMatrix, wx, wz, elapsedTime, i, onWater = false)
                    else ->
                        pr.drawRescueMarker(sh, stack, vpMatrix, wx, wz, elapsedTime)
                }
            }
        }

        // Draw Approaching Destination Station / Bus Stop / Safe Jetty Dock during Interactive Missions
        if (missionMode != InteractiveMissionMode.NONE &&
            (missionMode != InteractiveMissionMode.RANGAMATI_BOAT_RESCUE || engine.missionSafeDockActive)
        ) {
            val destWz = (engine.missionDestinationZ - CityRunEngine.PLAYER_Z) * Z_SCALE
            pr.drawMissionDestinationZone(
                sh, stack, vpMatrix, destWz,
                isBoatJetty = missionMode == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE,
                isRailway = missionMode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE
            )
        }

        // Draw Player-Controlled 3D Train / Bus / Boat (ALWAYS visible & physically anchored!)
        when (missionMode) {
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> {
                pr.drawMissionRiverBoat(
                    sh, stack, vpMatrix, playerWorldX, 0f,
                    engine.laneTilt, elapsedTime, engine.missionSpeedKmh, engine.missionRescuedCount
                )
            }
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> {
                pr.drawMissionBus(
                    sh, stack, vpMatrix, playerWorldX, 0f,
                    engine.laneTilt, elapsedTime, engine.missionSpeedKmh, engine.missionBrakeHeld,
                    engine.missionRescuedCount, engine.missionWheelSpinDeg
                )
            }
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> {
                pr.drawMissionSedan(
                    sh, stack, vpMatrix, playerWorldX, 0f,
                    engine.laneTilt, elapsedTime, engine.missionSpeedKmh, engine.missionBrakeHeld,
                    engine.carDoorOpenFraction, engine.missionWheelSpinDeg
                )
            }
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> {
                pr.drawMissionTrain(
                    sh, stack, vpMatrix, playerWorldX, 0f,
                    engine.laneTilt, elapsedTime, engine.missionSpeedKmh, engine.missionBrakeHeld,
                    engine.missionWheelSpinDeg, tempTrainPoseSnap
                )
            }
            InteractiveMissionMode.NONE -> {}
        }

        // Draw Runner Character (+ Motorcycle / Bicycle / Jetpack, OR seated inside Train / Bus / Boat!)
        val animState = resolveRunnerAnimState()
        val pose = runnerAnimator.updateAndEvaluate(
            state = animState,
            dt = dt,
            animTime = elapsedTime,
            actionProgress = 0.5f,
            isCombatStance = false,
            isFardin = engine.character.id == "fardin",
            laneTilt = engine.laneTilt
        )

        // Smooth cinematic hero boarding/exit interpolation (never stuck outside the train!)
        val boardFrac = when (engine.vehicleTransitionPhase) {
            VehicleTransitionPhase.BOARDING -> engine.vehicleTransitionProgress.coerceIn(0f, 1f)
            VehicleTransitionPhase.EXITING -> (1f - engine.vehicleTransitionProgress).coerceIn(0f, 1f)
            VehicleTransitionPhase.DRIVING -> 1f
            VehicleTransitionPhase.NONE -> 0f
        }
        val outsideOffsetX = when {
            missionMode == InteractiveMissionMode.NONE -> 0f
            missionMode == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE && boardFrac >= 0.35f -> 0f
            else -> -1.05f * (1f - boardFrac)
        }
        val rideXOffset = when (missionMode) {
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 0.46f * VehicleScaleConfig.BUS_SCALE * boardFrac + outsideOffsetX
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 0.36f * boardFrac + outsideOffsetX
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 0.16f * boardFrac + outsideOffsetX
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> outsideOffsetX
            else -> 0f
        }
        val rideHeightOffset = when (missionMode) {
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> (-0.14f + kotlin.math.sin(elapsedTime * 3.0f) * 0.024f) * boardFrac
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 0.34f * VehicleScaleConfig.BUS_SCALE * boardFrac
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 0.12f * boardFrac
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 0.50f * boardFrac
            InteractiveMissionMode.NONE -> when (engine.activePowerUp) {
                PowerUpType.MOTORBIKE -> 0.24f
                PowerUpType.BICYCLE -> 0.30f
                else -> 0f
            }
        }
        val rideZOffset = when (missionMode) {
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> 0.18f * VehicleScaleConfig.BOAT_SCALE * boardFrac
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> -1.42f * VehicleScaleConfig.BUS_SCALE * boardFrac
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> -0.18f * boardFrac
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 0.22f * boardFrac
            InteractiveMissionMode.NONE -> 0f
        }
        val heroDrawScale = when (missionMode) {
            InteractiveMissionMode.DHAKA_BUS_RESCUE -> 1f + (VehicleScaleConfig.HERO_BUS_SCALE - 1f) * boardFrac
            InteractiveMissionMode.DHAKA_CAR_ESCAPE -> 1f + (0.76f - 1f) * boardFrac
            InteractiveMissionMode.RAJBARI_TRAIN_RESCUE -> 1f + (VehicleScaleConfig.HERO_TRAIN_SCALE - 1f) * boardFrac
            InteractiveMissionMode.RANGAMATI_BOAT_RESCUE -> 1f + (VehicleScaleConfig.HERO_BOAT_SCALE - 1f) * boardFrac
            InteractiveMissionMode.NONE -> 1.0f
        }
        engine.activePowerUp?.let { pType ->
            if (missionMode == InteractiveMissionMode.NONE) {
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
        }

        // Dynamic grounded contact drop shadow directly beneath hero (shrinks smoothly as player jumps!)
        if (missionMode == InteractiveMissionMode.NONE && !engine.isSwimming) {
            val groundY = engine.currentSupportY * 2.2f + 0.02f
            val hAbove = (playerWorldY - engine.currentSupportY * 2.2f).coerceAtLeast(0f)
            val sScale = (1.0f - hAbove * 0.14f).coerceIn(0.42f, 1.0f)
            val sAlpha = (0.44f - hAbove * 0.08f).coerceIn(0.14f, 0.44f)
            sh.setMaterial(0.01f, 0.01f, 0.02f, a = sAlpha, roughness = 1f)
            stack.push()
            stack.translate(playerWorldX, groundY, 0f)
            stack.scale(0.95f * sScale, 0.02f, 0.95f * sScale)
            sphere?.draw(sh, stack, vpMatrix)
            stack.pop()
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
                worldX = playerWorldX + rideXOffset,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = rideZOffset,
                yawDeg = runnerYaw,
                scale = heroDrawScale,
                animTime = elapsedTime
            )
            EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = engine.character,
                pose = pose,
                worldX = playerWorldX + rideXOffset,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = rideZOffset,
                yawDeg = runnerYaw,
                scale = heroDrawScale,
                animTime = elapsedTime
            )
            EnemySpecies.HUMAN -> hr.drawCharacter(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = CustomizationRepository.applyOutfitToFighter(engine.character, engine.playerOutfit),
                pose = pose,
                worldX = playerWorldX + rideXOffset,
                worldY = playerWorldY + rideHeightOffset,
                worldZ = rideZOffset,
                yawDeg = runnerYaw,
                scale = heroDrawScale,
                animTime = elapsedTime,
                outfit = engine.playerOutfit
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

        // Draw Running Companion NPC synchronized with Bengali NPC dialogue ("কিরে, কই যাস?" / "দাঁড়া, আমিও আসতেছি!")
        if (engine.companionNpcActive && engine.companionNpcZ < 1.24f) {
            val npcWx = (engine.companionNpcLanePos - 1f) * LANE_SPACING
            val npcWz = (engine.companionNpcZ - CityRunEngine.PLAYER_Z) * Z_SCALE
            val npcPose = runnerAnimator.updateAndEvaluate(
                state = CharacterAnimState.RUNNING,
                dt = 0f,
                animTime = elapsedTime + 0.35f,
                isCombatStance = false,
                isFardin = false
            )
            hr.drawCharacter(
                shader = sh,
                stack = stack,
                vpMatrix = vpMatrix,
                fighter = companionNpcFighter,
                pose = npcPose,
                worldX = npcWx,
                worldY = 0f,
                worldZ = npcWz,
                yawDeg = 180f,
                scale = 0.96f,
                animTime = elapsedTime
            )
        }

        // Draw AVI Dog Chase Sequence
        if (engine.dogZ < 1.24f && missionMode == InteractiveMissionMode.NONE) {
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

        // Draw Solo AI Competing Runners on the exact same road (when playing Solo Run!)
        if (engine.enableSoloAiRivals && missionMode == InteractiveMissionMode.NONE) {
            val aiRunners = engine.soloAiManager.runners
            for (i in aiRunners.indices) {
                val ai = aiRunners[i]
                val dzWorld = -(ai.distanceMeters - engine.distanceMeters) * 0.82f
                if (dzWorld in -44f..7f) {
                    val awx = (ai.lanePos - 1f) * LANE_SPACING
                    val awy = ai.playerY * 2.2f
                    val aState = when {
                        ai.isDucking -> CharacterAnimState.SLIDING
                        ai.isJumping -> CharacterAnimState.JUMPING
                        else -> CharacterAnimState.RUNNING
                    }
                    val aPose = runnerAnimator.updateAndEvaluate(
                        state = aState,
                        dt = 0f,
                        animTime = elapsedTime + i * 0.45f,
                        isCombatStance = false,
                        isFardin = ai.characterId == "fardin"
                    )
                    val tmpl = aiRunnerTemplateMap[ai.characterId] ?: companionNpcFighter
                    hr.drawCharacter(sh, stack, vpMatrix, tmpl, aPose, awx, awy, dzWorld, 180f, 0.95f, animTime = elapsedTime)
                }
            }
        }

        // Draw Bangladesh Police Patrol Cruiser during active Police Chase events!
        if (engine.policeChase.active && missionMode == InteractiveMissionMode.NONE) {
            pr.drawPoliceChaseCar(sh, stack, vpMatrix, playerWorldX * 0.72f, engine.policeChase.policeWorldZ.coerceAtLeast(3.1f), elapsedTime)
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

        // Draw Dust / Coin Sparkle 3D Particles (zero-GC snapshot!)
        for (i in 0 until tempPartSnap.size) {
            val pt = tempPartSnap[i]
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

        // Lightweight pooled 3D Rain Streaks (zero GC!) when WeatherKind.RAIN is active
        if (wx == WeatherKind.RAIN) {
            sh.setMaterial(0.80f, 0.90f, 1.0f, a = 0.46f, roughness = 0.1f, emissiveR = 0.2f, emissiveG = 0.26f, emissiveB = 0.35f)
            for (ri in rainOffsetX.indices) {
                val ry = ((rainOffsetY[ri] - elapsedTime * 16.5f) % 9.5f + 9.5f) % 9.5f
                val rx = playerWorldX * 0.4f + rainOffsetX[ri]
                val rz = rainOffsetZ[ri]
                stack.push()
                stack.translate(rx, ry, rz)
                stack.scale(0.025f, 0.75f, 0.025f)
                cube?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }

        // Dynamic zero-GC 3D Wind / Speed Lines when Flow 3x+, Speed Boost, Motorbike or Jetpack surges!
        val windInt = engine.flowController.computeSpeedLineIntensity(
            runSpeedZ = engine.runSpeedZ,
            activePowerUp = engine.activePowerUp,
            speedBoostActive = engine.activeBonusPowerUp == PowerUpType.SPEED_BOOST
        )
        if (windInt > 0.08f && missionMode == InteractiveMissionMode.NONE) {
            val isGold = engine.flowController.multiplier >= 5
            sh.setMaterial(
                if (isGold) 1.0f else 0.78f,
                if (isGold) 0.88f else 0.95f,
                if (isGold) 0.32f else 1.0f,
                a = (windInt * 0.45f).coerceIn(0.05f, 0.48f),
                roughness = 0.1f,
                emissiveR = if (isGold) 0.75f else 0.30f,
                emissiveG = if (isGold) 0.60f else 0.48f,
                emissiveB = if (isGold) 0.12f else 0.68f
            )
            for (wi in windOffsetX.indices) {
                val wz = -22f + (((windPhaseZ[wi] + elapsedTime * (2.6f + windInt * 2.2f)) % 1f) * 28f)
                stack.push()
                stack.translate(playerWorldX * 0.55f + windOffsetX[wi], windOffsetY[wi], wz)
                stack.scale(0.032f, 0.032f, 2.2f + windInt * 2.4f)
                cube?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }
    }

    private fun ensureSuperTextures(texMgr: TextureManager) {
        texMgr.prewarmSuperTextures()
        cachedSuperDirtTex = texMgr.getSuperDirtRoadTexture()
        cachedSuperAsphaltTex = texMgr.getSuperAsphaltRoadTexture()
        cachedSuperBambooTex = texMgr.getSuperBambooWallTexture()
        cachedSuperThatchTex = texMgr.getSuperThatchRoofTexture()
        cachedSuperPaddyTex = texMgr.getSuperPaddyFieldTexture()
        cachedSuperWaterTex = texMgr.getSuperWaterTexture()
        superTexturesReady = true
    }

    private fun drawEnvironmentAndRoad(sh: LitShaderProgram, pr: WorldProps3DRenderer, city: CityType, exitBlend: Float, isSuper: Boolean) {
        val em = engine.envManager
        val asphaltTex = if (isSuper && superTexturesReady) cachedSuperAsphaltTex else cachedAsphaltTex
        val dirtTex = if (isSuper && superTexturesReady) cachedSuperDirtTex else cachedDirtTex
        val curbTex = cachedCurbTex
        val concreteTex = cachedConcreteTex
        val paddyTex = if (isSuper && superTexturesReady) cachedSuperPaddyTex else cachedPaddyTex
        val waterTex = if (isSuper && superTexturesReady) cachedSuperWaterTex else cachedWaterTex
        val scrollOffset = (engine.distanceMeters * WORLD_UNITS_PER_METER) % 12f
        val baseSegIdx = (engine.distanceMeters * WORLD_UNITS_PER_METER / 12f).toInt()

        // Track exact continuous Z-span of visible elevated Dhaka Metro viaduct (zero floating train!)
        var sawMetroViaduct = false
        var viaductMinZ = 999f
        var viaductMaxZ = -999f

        // Distant horizon skirt far below camera line so zero empty blue/black void ever shows
        sh.setMaterial(
            when (city) {
                CityType.DHAKA -> 0.24f
                CityType.GAZIPUR -> 0.34f
                else -> 0.20f
            },
            when (city) {
                CityType.DHAKA -> 0.26f
                CityType.GAZIPUR -> 0.32f
                else -> 0.48f
            },
            when (city) {
                CityType.DHAKA -> 0.32f
                CityType.GAZIPUR -> 0.28f
                else -> 0.22f
            },
            roughness = 0.96f
        )
        stack.push()
        stack.translate(0f, -6.2f, -48f)
        groundMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        // Overlapping per-segment road, flanking ground wings & scenery generation with adaptive LOD!
        val minSeg = if (isSuper) engine.effectiveSuperTier.minSegment else -7
        val allowWires = !isSuper || engine.effectiveSuperTier.drawOverheadWires
        val allowFineClutter = !isSuper || engine.effectiveSuperTier.drawFineClutter
        for (seg in minSeg..1) {
            val segZ = seg * 12f + scrollOffset
            val segIdx = abs(baseSegIdx - seg + 100)
            val dAtSeg = engine.distanceMeters - (segZ / WORLD_UNITS_PER_METER)
            val segKind = em.kindAtDistance(dAtSeg)
            val nextSegKind = em.kindAtDistance(dAtSeg + (12f / WORLD_UNITS_PER_METER))
            val isDhakaUrban = city == CityType.DHAKA && !segKind.isRiverZone
            // Match active Bengali location definition for this segment's true track distance
            var locAtSeg: BanglaLocationDef? = null
            if (locationRoute.isNotEmpty()) {
                val cycleLen = (locationRoute.last().endDistMeters + 160f).coerceAtLeast(600f)
                val localDist = ((dAtSeg % cycleLen) + cycleLen) % cycleLen
                for (li in locationRoute.indices) {
                    val l = locationRoute[li]
                    if (localDist in l.startDistMeters..l.endDistMeters) {
                        locAtSeg = l
                        break
                    }
                }
            }
            val isSwimSeg = (locAtSeg?.isSwimmingZone == true && engine.interactiveMission == InteractiveMissionMode.NONE) ||
                engine.interactiveMission == InteractiveMissionMode.RANGAMATI_BOAT_RESCUE
            val isMissionTrainSeg = engine.interactiveMission == InteractiveMissionMode.RAJBARI_TRAIN_RESCUE
            val isMissionBusSeg = engine.interactiveMission == InteractiveMissionMode.DHAKA_BUS_RESCUE

            // Per-segment ground wings (left & right of road deck) at each segment's true height!
            when {
                isSwimSeg -> {
                    // Wide Padma / Jula River crossing: sandy outer riverbanks + shimmering deep water across ALL 3 lanes!
                    sh.setMaterial(0.84f, 0.72f, 0.50f, roughness = 0.90f)
                    drawBox(sh, -18.5f, -0.10f, segZ, 26f, 0.16f, 12.25f)
                    drawBox(sh, 18.5f, -0.10f, segZ, 26f, 0.16f, 12.25f)
                    sh.setMaterial(0.82f, 0.96f, 1.0f, roughness = 0.08f, metallic = 0.52f, textureId = waterTex)
                    drawBox(sh, 0f, -0.02f, segZ, 12.8f, 0.06f, 12.25f)
                }
                segKind.isRiverZone -> {
                    sh.setMaterial(0.86f, 0.96f, 1.0f, roughness = 0.10f, metallic = 0.48f, textureId = waterTex)
                    drawBox(sh, 0f, -1.35f, segZ, 110f, 0.08f, 12.25f)
                    if (segIdx % 2 == 0 && segZ > -62f) {
                        val bDrift = ((elapsedTime * 1.3f + segIdx * 2f) % 10f) - 5f
                        pr.drawRiverBoat(sh, stack, vpMatrix, if (segIdx % 4 == 0) -9.4f + bDrift * 0.3f else 9.6f - bDrift * 0.3f, segZ, elapsedTime + segIdx)
                    }
                }
                segKind == RunEnvironmentKind.FLYOVER -> {
                    // Sunken Dhaka avenue far underneath the flyover piers
                    sh.setMaterial(0.20f, 0.22f, 0.26f, roughness = 0.94f)
                    drawBox(sh, 0f, -5.85f, segZ, 84f, 0.20f, 12.25f)
                }
                city == CityType.BANGLADESHI_VILLAGE || city == CityType.RAJBARI -> {
                    sh.setMaterial(0.95f, 1.0f, 0.92f, roughness = 0.90f, textureId = paddyTex)
                    drawBox(sh, -29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                    drawBox(sh, 29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                }
                city == CityType.DHAKA -> {
                    sh.setMaterial(0.76f, 0.74f, 0.70f, roughness = 0.88f, textureId = concreteTex)
                    drawBox(sh, -29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                    drawBox(sh, 29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                }
                else -> {
                    sh.setMaterial(0.36f, 0.32f, 0.26f, roughness = 0.92f)
                    drawBox(sh, -29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                    drawBox(sh, 29.5f, -0.06f, segZ, 52f, 0.10f, 12.25f)
                }
            }

            if (!isSwimSeg) {
                val segRoadTex = when {
                    segKind == RunEnvironmentKind.VILLAGE_ROAD -> dirtTex
                    else -> asphaltTex
                }
                val isWetRain = engine.weatherKind == WeatherKind.RAIN && segKind != RunEnvironmentKind.VILLAGE_ROAD
                sh.setMaterial(
                    if (isWetRain) 0.86f else 1f,
                    if (isWetRain) 0.90f else 1f,
                    if (isWetRain) 0.96f else 1f,
                    roughness = if (isWetRain) 0.22f else 0.70f,
                    metallic = if (isWetRain) 0.32f else 0.06f,
                    textureId = segRoadTex
                )
                stack.push()
                stack.translate(0f, 0f, segZ)
                roadSegmentMesh?.draw(sh, stack, vpMatrix)
                stack.pop()
            }

            // Curbs: iconic black-and-white striped Dhaka curbs + tactile paving strip (Ref Images 1, 2 & 3!)
            if (isDhakaUrban && segKind != RunEnvironmentKind.FLYOVER) {
                sh.setMaterial(1f, 1f, 1f, roughness = 0.74f, textureId = curbTex)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 0.32f, 0.12f, segZ, 0.64f, 0.26f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 0.32f, 0.12f, segZ, 0.64f, 0.26f, 12.1f)
                // Raised concrete pedestrian sidewalk apron + subtle red/yellow tactile paving strips
                sh.setMaterial(0.84f, 0.82f, 0.78f, roughness = 0.84f, textureId = concreteTex)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 1.55f, 0.08f, segZ, 1.85f, 0.18f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f + 1.55f, 0.08f, segZ, 1.85f, 0.18f, 12.1f)
                sh.setMaterial(0.86f, 0.30f, 0.24f, roughness = 0.78f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 1.05f, 0.18f, segZ, 0.42f, 0.02f, 12.1f)
                sh.setMaterial(0.96f, 0.80f, 0.18f, roughness = 0.72f)
                drawBox(sh, -ROAD_WIDTH * 0.5f - 1.38f, 0.18f, segZ, 0.24f, 0.02f, 12.1f)
                // Subtle AO shadow strip along curb gutter
                sh.setMaterial(0.02f, 0.02f, 0.03f, a = 0.32f, roughness = 1f)
                drawBox(sh, -ROAD_WIDTH * 0.5f + 0.18f, 0.01f, segZ, 0.42f, 0.01f, 12.1f)
                drawBox(sh, ROAD_WIDTH * 0.5f - 0.18f, 0.01f, segZ, 0.42f, 0.01f, 12.1f)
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

            // Ground-level ballast + rails ONLY on true ground train zones (plain zero-GC loop!)
            var hasTrainOnSeg = false
            if (segKind != RunEnvironmentKind.CITY_METRO_TRAIN) {
                for (ti in 0 until tempTrainSnap.size) {
                    val car = tempTrainSnap[ti]
                    val wf = (car.zFront - CityRunEngine.PLAYER_Z) * Z_SCALE
                    val wb = (car.zBack - CityRunEngine.PLAYER_Z) * Z_SCALE
                    if (wb <= segZ + 6.5f && wf >= segZ - 6.5f) {
                        hasTrainOnSeg = true
                        break
                    }
                }
            }
            if (segKind.isTrainZone || hasTrainOnSeg || isMissionTrainSeg) {
                pr.drawRailwayTracks(sh, stack, vpMatrix, segZ, LANE_SPACING)
            }
            // Keep bus mission strictly on Dhaka asphalt road (no surprise viaducts blocking hero)
            if (isMissionBusSeg && segKind.isRiverZone) {
                sh.setMaterial(1f, 1f, 1f, roughness = 0.70f, metallic = 0.06f, textureId = asphaltTex)
                stack.push(); stack.translate(0f, 0.02f, segZ); roadSegmentMesh?.draw(sh, stack, vpMatrix); stack.pop()
            }

            // Per-segment architecture / elevated structures / river bridges / village scenery!
            when {
                segKind == RunEnvironmentKind.FLYOVER -> {
                    pr.drawFlyoverSegmentDecor(sh, stack, vpMatrix, segZ, ROAD_WIDTH, segIdx, elapsedTime)
                }
                segKind == RunEnvironmentKind.PADMA_DECK -> {
                    pr.drawPadmaBridgeSegment(sh, stack, vpMatrix, segZ, ROAD_WIDTH, segIdx, elapsedTime)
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
                    drawBox(sh, -3.2f, -0.78f, segZ, 0.9f, 1.56f, 1.1f)
                    drawBox(sh, 3.2f, -0.78f, segZ, 0.9f, 1.56f, 1.1f)
                }
                segKind == RunEnvironmentKind.CITY_METRO_TRAIN -> {
                    sawMetroViaduct = true
                    if (segZ - 6.1f < viaductMinZ) viaductMinZ = segZ - 6.1f
                    if (segZ + 6.1f > viaductMaxZ) viaductMaxZ = segZ + 6.1f
                    val density = if (em.nextKind == RunEnvironmentKind.FLYOVER) 1.0f - exitBlend * 0.25f else 1.0f
                    pr.drawRoadsideProp(sh, stack, vpMatrix, CityType.DHAKA, -5.2f, segZ, segIdx, elapsedTime, density)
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
                    val boardTex = if (locAtSeg != null) locationBoardTexMap["loc_${locAtSeg.id}"] ?: 0 else 0
                    pr.drawRailwaySceneryProp(sh, stack, vpMatrix, -5.0f, segZ, segIdx, isUrbanMetro = false, customBoardTexId = boardTex)
                    pr.drawRailwaySceneryProp(sh, stack, vpMatrix, 5.2f, segZ, segIdx + 1, isUrbanMetro = false, customBoardTexId = boardTex)
                    if (segIdx % 4 == 0 && segZ < -20f) {
                        pr.drawOverheadFootbridge(sh, stack, vpMatrix, segZ, isRailwayStyle = true)
                    }
                }
                segKind == RunEnvironmentKind.VILLAGE_ROAD -> {
                    val isFar = !allowFineClutter || segZ < -46f
                    val hasDedicatedLandmark = locAtSeg != null && (
                        locAtSeg.style == LocationStyle.MARKET_BAZAR ||
                            locAtSeg.style == LocationStyle.DUAL_VILLA ||
                            locAtSeg.style == LocationStyle.RESIDENTIAL_BARI
                        )
                    if (!hasDedicatedLandmark) {
                        if (isSuper && superTexturesReady) {
                            pr.drawSuperVillageSegment(sh, stack, vpMatrix, -4.6f, segZ, segIdx, elapsedTime, cachedSuperBambooTex, cachedSuperThatchTex, waterTex, isFar)
                            pr.drawSuperVillageSegment(sh, stack, vpMatrix, 4.6f, segZ, segIdx + 1, elapsedTime, cachedSuperBambooTex, cachedSuperThatchTex, waterTex, isFar)
                        } else {
                            val isDatePalmSeg = (segIdx % 8) in 0..2
                            val isPaddySeg = (segIdx % 8) in 3..4
                            stack.push(); stack.translate(0f, 0f, segZ)
                            pr.drawVillageRoadsideProp(sh, stack, vpMatrix, -4.6f, segIdx, elapsedTime, isDatePalmSeg, isPaddySeg, isFar)
                            pr.drawVillageRoadsideProp(sh, stack, vpMatrix, 4.6f, segIdx + 1, elapsedTime, isDatePalmSeg, isPaddySeg, isFar)
                            stack.pop()
                        }
                    }
                    // Draw a concrete rural mini-bridge across the right canal right ahead of river transitions!
                    if (nextSegKind.isRiverZone && !isFar) {
                        pr.drawVillageCanalBridge(sh, stack, vpMatrix, 9.4f, segZ - 4.2f)
                    }
                }
                else -> {
                    val density = if (city == CityType.DHAKA && em.nextKind == RunEnvironmentKind.FLYOVER) {
                        1.0f - exitBlend * 0.28f
                    } else 1.0f
                    pr.drawRoadsideProp(sh, stack, vpMatrix, city, -5.2f, segZ, segIdx, elapsedTime, density)
                    pr.drawRoadsideProp(sh, stack, vpMatrix, city, 5.2f, segZ, segIdx + 1, elapsedTime, density)
                    if (isSuper && allowWires && segIdx % 3 == 0 && segZ > -48f) {
                        pr.drawSuperElectricPoleAndWires(sh, stack, vpMatrix, -4.55f, segZ, spanRight = (city == CityType.DHAKA || city == CityType.GAZIPUR), drawWires = segZ > -38f)
                    }
                    if (city == CityType.DHAKA && segIdx % 6 == 0 && segZ < -24f) {
                        pr.drawOverheadFootbridge(sh, stack, vpMatrix, segZ, isRailwayStyle = false)
                    }
                }
            }

            // Render Bengali Location-Specific Landmarks & Dual-Villa / Bazar / Bari Signboards
            if (locAtSeg != null && segZ > -62f && !segKind.isTrainZone) {
                val b1 = locationBoardTexMap["loc_${locAtSeg.id}"] ?: 0
                val b2 = locationBoardTexMap["loc_${locAtSeg.id}_b2"] ?: 0
                pr.drawLocationThemedScenery(sh, stack, vpMatrix, locAtSeg, segZ, segIdx, elapsedTime, b1, b2)
            }
        }

        // Animated sleek white/green/red Dhaka MRT Line-6 metro train clipped cleanly to viaduct concrete span!
        if (sawMetroViaduct && viaductMaxZ > viaductMinZ) {
            val glideSpan = (viaductMaxZ - viaductMinZ + 44f).coerceAtLeast(36f)
            val trainLeadZ = viaductMinZ + 8f + ((elapsedTime * 14f) % glideSpan)
            pr.drawOverheadDhakaMetroTrain(sh, stack, vpMatrix, trainLeadZ, elapsedTime, viaductMinZ, viaductMaxZ)
        }

        // Distant horizon landmarks (Dhaka skyline OR lush Bandarban hills for Village/Rajbari!)
        when (city) {
            CityType.DHAKA -> {
                sh.setMaterial(0.62f, 0.72f, 0.84f, roughness = 0.68f, textureId = cachedFacadeTex1)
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
            CityType.CHATTOGRAM -> {
                sh.setMaterial(0.18f, 0.50f, 0.44f, roughness = 0.90f)
                for (i in -3..3) {
                    val mh = 9f + (abs(i * 3) % 3) * 4.5f
                    stack.push(); stack.translate(i * 14f, mh * 0.34f, -86f); stack.scale(22f, mh, 14f); sphere?.draw(sh, stack, vpMatrix); stack.pop()
                }
            }
            CityType.RANGPUR -> {
                sh.setMaterial(0.22f, 0.48f, 0.24f, roughness = 0.92f)
                for (i in -3..3) {
                    val mh = 6f + (abs(i) % 2) * 3.0f
                    stack.push(); stack.translate(i * 14f, mh * 0.30f, -86f); stack.scale(18f, mh, 10f); sphere?.draw(sh, stack, vpMatrix); stack.pop()
                }
            }
            CityType.RANGAMATI -> {
                sh.setMaterial(0.10f, 0.46f, 0.38f, roughness = 0.90f)
                for (i in -3..3) {
                    val mh = 12f + (abs(i * 3) % 3) * 5.0f
                    stack.push(); stack.translate(i * 14f, mh * 0.36f, -86f); stack.scale(24f, mh, 14f); sphere?.draw(sh, stack, vpMatrix); stack.pop()
                }
            }
            CityType.PADMA_BRIDGE -> {
                // Distant Padma horizon embankment & grand silhouette pylons
                sh.setMaterial(0.14f, 0.40f, 0.32f, roughness = 0.92f)
                drawBox(sh, -38f, 1.4f, -92f, 44f, 3.2f, 12f)
                drawBox(sh, 38f, 1.4f, -92f, 44f, 3.2f, 12f)
                sh.setMaterial(0.84f, 0.88f, 0.92f, roughness = 0.55f)
                drawBox(sh, -4.4f, 10f, -88f, 1.2f, 20f, 1.4f)
                drawBox(sh, 4.4f, 10f, -88f, 1.2f, 20f, 1.4f)
                drawBox(sh, 0f, 17f, -88f, 10.5f, 1.1f, 1.2f)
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
        if (engine.interactiveMission != InteractiveMissionMode.NONE) {
            return CharacterAnimState.DRIVING
        }
        return when (engine.runnerState) {
            RunnerState.TRIPPED -> CharacterAnimState.HURT
            RunnerState.CAUGHT_BY_DOG, RunnerState.GAME_OVER -> CharacterAnimState.FALLING
            else -> when (engine.activePowerUp) {
                PowerUpType.MOTORBIKE -> CharacterAnimState.MOTORCYCLE_RIDING
                PowerUpType.BICYCLE -> CharacterAnimState.BICYCLE_RIDING
                PowerUpType.JETPACK -> CharacterAnimState.FLYING
                else -> when (engine.runnerState) {
                    RunnerState.SWIMMING -> CharacterAnimState.SWIMMING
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
