package com.example.friendsfight.engine3d

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun FightingArenaGLView(
    engine: GameEngine,
    arenaTheme: ArenaTheme = ArenaTheme.CITY_ARENA,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(engine) { FightingArenaRenderer(engine, arenaTheme) }
    LaunchedEffect(arenaTheme) {
        renderer.targetTheme = arenaTheme
    }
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

private class FightingArenaRenderer(
    private val engine: GameEngine,
    @Volatile var targetTheme: ArenaTheme
) : GLSurfaceView.Renderer {
    private var arenaTheme: ArenaTheme = targetTheme
    private var arenaTransitionFade = 0f
    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var textures: TextureManager? = null
    private var humanRenderer: HumanCharacter3DRenderer? = null
    private var alienRenderer: AlienCharacter3DRenderer? = null
    private var creatureRenderer: CreatureCharacter3DRenderer? = null
    private var arenaRenderer: ArenaEnvironment3DRenderer? = null

    private var sphere: Mesh3D? = null

    private val stack = MatrixStack()
    private val playerAnimator = SkeletalAnimator3D()
    private val opponentAnimator = SkeletalAnimator3D()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var lastFrameNs = 0L
    private var elapsedTime = 0f
    private var smoothCamX = 0f
    private var smoothCamZ = 6.3f
    private var aspectRatio = 1.77f

    fun initContext(ctx: Context) {
        appContext = ctx
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader = LitShaderProgram()
        val tex = TextureManager(appContext)
        textures = tex
        humanRenderer = HumanCharacter3DRenderer(tex)
        alienRenderer = AlienCharacter3DRenderer(tex)
        creatureRenderer = CreatureCharacter3DRenderer(tex)
        arenaRenderer = ArenaEnvironment3DRenderer(tex)

        sphere = MeshPrimitives.createUnitSphere(12, 16)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 38f, aspectRatio, 0.25f, 85f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        val ar = arenaRenderer ?: return
        if (targetTheme != arenaTheme) {
            arenaTheme = targetTheme
            arenaTransitionFade = 1.0f
        }
        if (arenaTransitionFade > 0f) {
            arenaTransitionFade = (arenaTransitionFade - dt * 1.8f).coerceAtLeast(0f)
        }
        val clear = ar.getClearColor(arenaTheme)
        GLES30.glClearColor(clear[0], clear[1], clear[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val sh = shader ?: return

        val p = engine.player
        val o = engine.opponent

        val pWorldX = (p.x - 500f) / 105f
        val pWorldY = p.y / 115f
        val oWorldX = (o.x - 500f) / 105f
        val oWorldY = o.y / 115f

        val midX = (pWorldX + oWorldX) * 0.5f
        val sep = abs(pWorldX - oWorldX)
        val bossDistBonus = if (o.isBoss && o.species == EnemySpecies.CREATURE) 0.45f else 0f
        val targetCamZ = (5.4f + sep * 0.42f + bossDistBonus).coerceIn(5.4f, 8.8f)
        val camLerp = 1f - kotlin.math.exp(-8f * dt)
        smoothCamX += (midX - smoothCamX) * camLerp
        smoothCamZ += (targetCamZ - smoothCamZ) * camLerp

        val shake = engine.screenShakeAmount
        val sx = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.025f else 0f
        val sy = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.025f else 0f

        val camX = smoothCamX + sx
        val camY = 1.90f + sy
        val camZ = smoothCamZ
        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            smoothCamX, 1.10f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        sh.use()
        ar.applyLighting(sh, arenaTheme, camX, camY, camZ)

        stack.reset()
        ar.drawArena(sh, stack, vpMatrix, arenaTheme, elapsedTime)

        // Draw Player Fighter
        val pState = mapFighterState(p)
        val pProgress = computeActionProgress(p)
        val pPose = playerAnimator.updateAndEvaluate(
            state = pState,
            dt = dt,
            animTime = elapsedTime,
            actionProgress = pProgress,
            isCombatStance = true,
            isFardin = p.id == "fardin"
        )
        val pScale = (p.scaleFactor / 2.8f) * 1.16f
        drawSpeciesCharacter(sh, p, pPose, pWorldX, pWorldY, if (p.facingRight) 74f else -74f, pScale)
        drawCombatVfx(sh, p, pWorldX, pWorldY, pScale)

        // Draw Opponent Fighter
        val oState = mapFighterState(o)
        val oProgress = computeActionProgress(o)
        val oPose = opponentAnimator.updateAndEvaluate(
            state = oState,
            dt = dt,
            animTime = elapsedTime + 0.5f,
            actionProgress = oProgress,
            isCombatStance = true,
            isFardin = o.id == "fardin"
        )
        val oScale = (o.scaleFactor / 2.8f) * 1.16f
        drawSpeciesCharacter(sh, o, oPose, oWorldX, oWorldY, if (o.facingRight) 74f else -74f, oScale)
        drawCombatVfx(sh, o, oWorldX, oWorldY, oScale)
    }

    private fun drawSpeciesCharacter(
        sh: LitShaderProgram,
        f: Fighter,
        pose: SkeletalPose3D,
        worldX: Float,
        worldY: Float,
        yawDeg: Float,
        scale: Float
    ) {
        val hurt = f.state == FighterState.HURT || f.state == FighterState.STAGGERED
        when (f.species) {
            EnemySpecies.HUMAN -> humanRenderer?.drawCharacter(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = f, pose = pose,
                worldX = worldX, worldY = worldY, worldZ = 0f,
                yawDeg = yawDeg, scale = scale,
                isHurtFlash = hurt,
                showFardinAura = f.id == "fardin" && f.state != FighterState.KO,
                animTime = elapsedTime
            )
            EnemySpecies.ALIEN -> alienRenderer?.drawAlien(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = f, pose = pose,
                worldX = worldX, worldY = worldY, worldZ = 0f,
                yawDeg = yawDeg, scale = scale,
                isHurtFlash = hurt,
                animTime = elapsedTime
            )
            EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = f, pose = pose,
                worldX = worldX, worldY = worldY, worldZ = 0f,
                yawDeg = yawDeg, scale = scale,
                isHurtFlash = hurt,
                animTime = elapsedTime
            )
        }
    }

    private fun drawCombatVfx(sh: LitShaderProgram, f: Fighter, wx: Float, wy: Float, scale: Float) {
        val dir = if (f.facingRight) 1f else -1f
        val isFardin = f.id == "fardin"
        val glow = f.glowColor

        when (f.state) {
            FighterState.BLOCKING -> {
                sh.setMaterial(0.0f, 0.82f, 1.0f, a = 0.34f, roughness = 0.1f, emissiveG = 0.6f, emissiveB = 0.9f)
                stack.push()
                stack.translate(wx + dir * 0.48f * scale, wy + 1.05f * scale, 0f)
                stack.scale(0.16f, 1.30f * scale, 0.82f * scale)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            FighterState.DODGING -> {
                // Ground dust puff at feet without obscuring character
                sh.setMaterial(0.75f, 0.72f, 0.68f, a = 0.42f, roughness = 0.95f)
                stack.push()
                stack.translate(wx - dir * 0.30f, 0.08f, 0f)
                stack.scale(0.45f, 0.14f, 0.35f)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            FighterState.SPECIAL -> {
                val pulse = 1.0f + 0.18f * sin(elapsedTime * 22f)
                val r = if (isFardin) 1.0f else if (f.species != EnemySpecies.HUMAN) glow.red else 0.0f
                val g = if (isFardin) 0.55f else if (f.species != EnemySpecies.HUMAN) glow.green else 0.86f
                val b = if (isFardin) 0.12f else if (f.species != EnemySpecies.HUMAN) glow.blue else 1.0f
                sh.setMaterial(r, g, b, a = 0.78f, roughness = 0.1f, emissiveR = r, emissiveG = g, emissiveB = b)
                stack.push()
                stack.translate(wx + dir * 1.05f * scale, wy + 1.25f * scale, 0f)
                stack.scale(0.54f * pulse, 0.54f * pulse, 0.54f * pulse)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.HOOK_LEFT,
            FighterState.HOOK_RIGHT, FighterState.COUNTERING, FighterState.ROUNDHOUSE_KICK,
            FighterState.HEAVY_KICK -> {
                if (f.actionTimer in 4..16) {
                    val isKick = f.state == FighterState.HEAVY_KICK || f.state == FighterState.ROUNDHOUSE_KICK
                    val tr = if (f.state == FighterState.COUNTERING) 0.2f else 1.0f
                    val tg = if (f.state == FighterState.COUNTERING) 1.0f else if (isKick) 0.55f else 0.75f
                    val tb = if (f.state == FighterState.COUNTERING) 0.95f else 0.12f
                    sh.setMaterial(tr, tg, tb, a = 0.52f, roughness = 0.1f, emissiveR = tr, emissiveG = tg, emissiveB = tb)
                    // 3 trailing motion spheres
                    for (tIdx in 0..2) {
                        val trailOffset = (tIdx - 1) * 0.16f
                        val ts = 0.28f - tIdx * 0.06f
                        stack.push()
                        stack.translate(
                            wx + dir * ((if (isKick) 0.96f else 0.82f) - tIdx * 0.14f) * scale,
                            wy + (if (isKick) 1.15f else 1.30f + trailOffset) * scale,
                            0f
                        )
                        stack.scale(ts, ts, ts)
                        sphere?.draw(sh, stack, vpMatrix)
                        stack.pop()
                    }
                }
            }
            FighterState.KO -> {
                // Ground impact dust ring when KO'd
                sh.setMaterial(0.72f, 0.68f, 0.62f, a = 0.28f, roughness = 0.95f)
                stack.push()
                stack.translate(wx, 0.04f, 0f)
                stack.scale(0.95f, 0.06f, 0.85f)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            else -> {}
        }
    }

    private fun mapFighterState(f: Fighter): CharacterAnimState {
        // Airborne attacks become dynamic flying side kick (Image 2!)
        if (f.y > 14f && (f.state == FighterState.KICKING || f.state == FighterState.HEAVY_KICK ||
                f.state == FighterState.FRONT_KICK || f.state == FighterState.ROUNDHOUSE_KICK ||
                f.state == FighterState.STRONG_PUNCH || f.state == FighterState.PUNCHING)
        ) {
            return CharacterAnimState.JUMP_ATTACK
        }
        return when (f.state) {
            FighterState.IDLE -> CharacterAnimState.IDLE
            FighterState.WALKING -> CharacterAnimState.WALKING
            FighterState.JUMPING -> CharacterAnimState.JUMPING
            FighterState.DUCKING -> CharacterAnimState.SLIDING
            FighterState.PUNCHING -> CharacterAnimState.PUNCHING
            FighterState.STRONG_PUNCH -> CharacterAnimState.STRONG_PUNCH
            FighterState.UPPERCUT -> CharacterAnimState.UPPERCUT
            FighterState.HOOK_LEFT -> CharacterAnimState.HOOK_LEFT
            FighterState.HOOK_RIGHT -> CharacterAnimState.HOOK_RIGHT
            FighterState.KICKING -> CharacterAnimState.KICKING
            FighterState.FRONT_KICK -> CharacterAnimState.FRONT_KICK
            FighterState.ROUNDHOUSE_KICK -> if (f.id == "riya" || f.id == "fardin" || f.id == "afifa") CharacterAnimState.SPINNING_KICK else CharacterAnimState.ROUNDHOUSE_KICK
            FighterState.HEAVY_KICK -> CharacterAnimState.HEAVY_KICK
            FighterState.BLOCKING -> CharacterAnimState.BLOCKING
            FighterState.DODGING -> CharacterAnimState.DODGING
            FighterState.COUNTERING -> CharacterAnimState.COUNTERING
            FighterState.SPECIAL -> CharacterAnimState.SPECIAL_BEAM
            FighterState.HURT -> CharacterAnimState.HURT
            FighterState.STAGGERED -> CharacterAnimState.STAGGERING
            FighterState.RECOVERING -> CharacterAnimState.RECOVERING
            FighterState.KO -> CharacterAnimState.FALLING
            FighterState.VICTORY -> CharacterAnimState.VICTORY
        }
    }

    private fun computeActionProgress(f: Fighter): Float {
        val total = when (f.state) {
            FighterState.PUNCHING -> 14f
            FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 15f
            FighterState.STRONG_PUNCH, FighterState.UPPERCUT -> 18f
            FighterState.KICKING, FighterState.FRONT_KICK -> 18f
            FighterState.ROUNDHOUSE_KICK -> 20f
            FighterState.HEAVY_KICK -> 21f
            FighterState.DODGING -> 14f
            FighterState.COUNTERING -> 16f
            FighterState.SPECIAL -> 30f
            FighterState.HURT -> 13f
            FighterState.STAGGERED -> 22f
            FighterState.RECOVERING -> 16f
            else -> return 0.5f
        }
        return (1f - (f.actionTimer / total)).coerceIn(0f, 1f)
    }

    fun release() {
        shader?.release()
        humanRenderer?.release()
        alienRenderer?.release()
        creatureRenderer?.release()
        arenaRenderer?.release()
        sphere?.release()
        textures?.releaseAll()
    }
}
