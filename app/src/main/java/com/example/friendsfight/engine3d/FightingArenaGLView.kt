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
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.FighterState
import com.example.friendsfight.game.GameEngine
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun FightingArenaGLView(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(engine) { FightingArenaRenderer(engine) }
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
    private val engine: GameEngine
) : GLSurfaceView.Renderer {
    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var textures: TextureManager? = null
    private var humanRenderer: HumanCharacter3DRenderer? = null

    private var ringMatMesh: Mesh3D? = null
    private var outerFloorMesh: Mesh3D? = null
    private var cube: Mesh3D? = null
    private var sphere: Mesh3D? = null
    private var cylinder: Mesh3D? = null

    private val stack = MatrixStack()
    private val playerAnimator = SkeletalAnimator3D()
    private val opponentAnimator = SkeletalAnimator3D()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var lastFrameNs = 0L
    private var elapsedTime = 0f
    private var smoothCamX = 0f
    private var smoothCamZ = 6.2f
    private var aspectRatio = 1.77f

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

        ringMatMesh = MeshPrimitives.createGroundPlane(11.6f, 6.8f)
        outerFloorMesh = MeshPrimitives.createGroundPlane(36f, 24f)
        cube = MeshPrimitives.createUnitCube()
        sphere = MeshPrimitives.createUnitSphere(12, 16)
        cylinder = MeshPrimitives.createUnitCylinder(14)

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 38f, aspectRatio, 0.25f, 80f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        GLES30.glClearColor(0.04f, 0.04f, 0.11f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val sh = shader ?: return
        val hr = humanRenderer ?: return

        // Snapshot current fighters
        val p = engine.player
        val o = engine.opponent

        val pWorldX = (p.x - 500f) / 105f
        val pWorldY = p.y / 115f
        val oWorldX = (o.x - 500f) / 105f
        val oWorldY = o.y / 115f

        val midX = (pWorldX + oWorldX) * 0.5f
        val sep = abs(pWorldX - oWorldX)
        val targetCamZ = (5.4f + sep * 0.42f).coerceIn(5.4f, 8.2f)
        val camLerp = 1f - kotlin.math.exp(-8f * dt)
        smoothCamX += (midX - smoothCamX) * camLerp
        smoothCamZ += (targetCamZ - smoothCamZ) * camLerp

        val shake = engine.screenShakeAmount
        val sx = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.025f else 0f
        val sy = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.025f else 0f

        val camX = smoothCamX + sx
        val camY = 1.85f + sy
        val camZ = smoothCamZ
        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            smoothCamX, 1.08f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        sh.use()
        sh.setLighting(
            lightDirX = 1.5f, lightDirY = 5.5f, lightDirZ = 3.5f,
            lightR = 1.15f, lightG = 1.06f, lightB = 0.96f,
            skyR = 0.34f, skyG = 0.38f, skyB = 0.62f,
            groundR = 0.14f, groundG = 0.12f, groundB = 0.22f,
            rimR = 0.25f, rimG = 0.72f, rimB = 1.0f,
            camX = camX, camY = camY, camZ = camZ,
            fogR = 0.05f, fogG = 0.05f, fogB = 0.14f,
            fogDensity = 0.028f
        )

        stack.reset()
        drawArenaEnvironment(sh)

        // Draw Player Fighter (scaled large & imposing ~1.18x)
        val pState = mapFighterState(p.state)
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
        hr.drawCharacter(
            shader = sh,
            stack = stack,
            vpMatrix = vpMatrix,
            fighter = p,
            pose = pPose,
            worldX = pWorldX,
            worldY = pWorldY,
            worldZ = 0f,
            yawDeg = if (p.facingRight) 74f else -74f,
            scale = pScale,
            isHurtFlash = p.state == FighterState.HURT,
            showFardinAura = p.id == "fardin" && p.state != FighterState.KO,
            animTime = elapsedTime
        )
        drawCombatVfx(sh, p, pWorldX, pWorldY, pScale)

        // Draw Opponent Fighter
        val oState = mapFighterState(o.state)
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
        hr.drawCharacter(
            shader = sh,
            stack = stack,
            vpMatrix = vpMatrix,
            fighter = o,
            pose = oPose,
            worldX = oWorldX,
            worldY = oWorldY,
            worldZ = 0f,
            yawDeg = if (o.facingRight) 74f else -74f,
            scale = oScale,
            isHurtFlash = o.state == FighterState.HURT,
            showFardinAura = o.id == "fardin" && o.state != FighterState.KO,
            animTime = elapsedTime
        )
        drawCombatVfx(sh, o, oWorldX, oWorldY, oScale)
    }

    private fun drawArenaEnvironment(sh: LitShaderProgram) {
        val matTex = textures?.getArenaMatTexture() ?: 0

        // Outer stadium floor
        sh.setMaterial(0.06f, 0.07f, 0.14f, roughness = 0.45f, metallic = 0.25f)
        stack.push()
        stack.translate(0f, -0.45f, -2f)
        outerFloorMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        // Elevated championship ring platform
        sh.setMaterial(0.14f, 0.16f, 0.24f, roughness = 0.45f, metallic = 0.35f)
        drawBox(sh, 0f, -0.24f, 0f, 12.0f, 0.44f, 7.2f)

        // Textured championship ring canvas mat
        sh.setMaterial(1f, 1f, 1f, roughness = 0.38f, metallic = 0.12f, textureId = matTex)
        stack.push()
        stack.translate(0f, 0.002f, 0f)
        ringMatMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        // Four corner ring posts with gold caps & glowing arena floodlights
        val postXs = floatArrayOf(-5.6f, 5.6f)
        val postZs = floatArrayOf(-3.2f, 3.2f)
        for (px in postXs) {
            for (pz in postZs) {
                sh.setMaterial(0.18f, 0.22f, 0.34f, roughness = 0.28f, metallic = 0.78f)
                stack.push()
                stack.translate(px, 1.1f, pz)
                stack.scale(0.18f, 2.2f, 0.18f)
                cylinder?.draw(sh, stack, vpMatrix)
                stack.pop()

                sh.setMaterial(1.0f, 0.84f, 0.12f, roughness = 0.2f, metallic = 0.85f, emissiveR = 0.5f, emissiveG = 0.38f)
                stack.push()
                stack.translate(px, 2.24f, pz)
                stack.scale(0.26f, 0.26f, 0.26f)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
        }

        // Back ring ropes (red, gold, cyan)
        sh.setMaterial(0.92f, 0.20f, 0.32f, roughness = 0.35f, emissiveR = 0.18f)
        drawBox(sh, 0f, 1.68f, -3.2f, 11.2f, 0.05f, 0.05f)
        sh.setMaterial(0.95f, 0.82f, 0.25f, roughness = 0.35f, emissiveR = 0.16f, emissiveG = 0.12f)
        drawBox(sh, 0f, 1.18f, -3.2f, 11.2f, 0.05f, 0.05f)
        sh.setMaterial(0.0f, 0.82f, 0.96f, roughness = 0.35f, emissiveB = 0.22f)
        drawBox(sh, 0f, 0.68f, -3.2f, 11.2f, 0.05f, 0.05f)

        // Side ropes
        for (sx in floatArrayOf(-5.6f, 5.6f)) {
            sh.setMaterial(0.92f, 0.20f, 0.32f, roughness = 0.35f)
            drawBox(sh, sx, 1.68f, 0f, 0.05f, 0.05f, 6.4f)
            sh.setMaterial(0.0f, 0.82f, 0.96f, roughness = 0.35f)
            drawBox(sh, sx, 0.68f, 0f, 0.05f, 0.05f, 6.4f)
        }

        // Stadium crowd bleacher tiers & distant Dhaka skyline backdrop
        sh.setMaterial(0.09f, 0.09f, 0.17f, roughness = 0.85f)
        drawBox(sh, 0f, 0.4f, -6.5f, 24f, 1.2f, 2.5f)
        drawBox(sh, 0f, 1.2f, -8.5f, 26f, 1.6f, 2.5f)

        // Stadium floodlight towers & Dhaka city skyscrapers behind arena
        for (i in -6..6) {
            val bx = i * 2.4f
            val bh = 4.2f + ((abs(i) * 3 + 2) % 5) * 1.4f
            sh.setMaterial(0.07f, 0.08f, 0.18f, roughness = 0.78f)
            drawBox(sh, bx, bh * 0.5f - 0.5f, -13.5f, 1.9f, bh, 1.9f)
            // Lit skyline windows
            if (i % 2 == 0) {
                sh.setMaterial(1.0f, 0.85f, 0.38f, roughness = 0.2f, emissiveR = 0.6f, emissiveG = 0.48f)
                drawBox(sh, bx, bh * 0.65f, -12.52f, 0.65f, 0.35f, 0.05f)
                drawBox(sh, bx, bh * 0.42f, -12.52f, 0.65f, 0.35f, 0.05f)
            }
        }

        // Overhead floodlight trusses
        for (lx in floatArrayOf(-4.5f, 4.5f)) {
            sh.setMaterial(1.0f, 0.95f, 0.80f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.92f, emissiveB = 0.7f)
            drawBox(sh, lx, 5.2f, -2.5f, 1.6f, 0.25f, 0.35f)
        }
    }

    private fun drawCombatVfx(sh: LitShaderProgram, f: Fighter, wx: Float, wy: Float, scale: Float) {
        val dir = if (f.facingRight) 1f else -1f
        val isFardin = f.id == "fardin"
        when (f.state) {
            FighterState.BLOCKING -> {
                sh.setMaterial(0.0f, 0.82f, 1.0f, a = 0.38f, roughness = 0.1f, emissiveG = 0.6f, emissiveB = 0.9f)
                stack.push()
                stack.translate(wx + dir * 0.48f * scale, wy + 1.05f * scale, 0f)
                stack.scale(0.18f, 1.35f * scale, 0.85f * scale)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            FighterState.SPECIAL -> {
                val pulse = 1.0f + 0.18f * sin(elapsedTime * 22f)
                val r = if (isFardin) 1.0f else 0.0f
                val g = if (isFardin) 0.55f else 0.86f
                val b = if (isFardin) 0.12f else 1.0f
                sh.setMaterial(r, g, b, a = 0.82f, roughness = 0.1f, emissiveR = r, emissiveG = g, emissiveB = b)
                stack.push()
                stack.translate(wx + dir * 0.95f * scale, wy + 1.25f * scale, 0f)
                stack.scale(0.62f * pulse, 0.62f * pulse, 0.62f * pulse)
                sphere?.draw(sh, stack, vpMatrix)
                stack.pop()
            }
            FighterState.STRONG_PUNCH, FighterState.HEAVY_KICK -> {
                if (f.actionTimer in 4..15) {
                    val isKick = f.state == FighterState.HEAVY_KICK
                    val g = if (isFardin) 0.78f else if (isKick) 0.55f else 0.40f
                    sh.setMaterial(1.0f, g, 0.1f, a = 0.65f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = g)
                    stack.push()
                    stack.translate(wx + dir * (if (isKick) 1.02f else 0.86f) * scale, wy + (if (isKick) 1.15f else 1.32f) * scale, 0f)
                    stack.scale(0.38f, 0.38f, 0.38f)
                    sphere?.draw(sh, stack, vpMatrix)
                    stack.pop()
                }
            }
            else -> {}
        }
    }

    private fun drawBox(sh: LitShaderProgram, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push()
        stack.translate(cx, cy, cz)
        stack.scale(sx, sy, sz)
        cube?.draw(sh, stack, vpMatrix)
        stack.pop()
    }

    private fun mapFighterState(state: FighterState): CharacterAnimState = when (state) {
        FighterState.IDLE -> CharacterAnimState.IDLE
        FighterState.WALKING -> CharacterAnimState.WALKING
        FighterState.JUMPING -> CharacterAnimState.JUMPING
        FighterState.DUCKING -> CharacterAnimState.SLIDING
        FighterState.PUNCHING -> CharacterAnimState.PUNCHING
        FighterState.STRONG_PUNCH -> CharacterAnimState.STRONG_PUNCH
        FighterState.KICKING, FighterState.HEAVY_KICK -> CharacterAnimState.KICKING
        FighterState.BLOCKING -> CharacterAnimState.BLOCKING
        FighterState.SPECIAL -> CharacterAnimState.STRONG_PUNCH
        FighterState.HURT -> CharacterAnimState.HURT
        FighterState.KO -> CharacterAnimState.FALLING
        FighterState.VICTORY -> CharacterAnimState.VICTORY
    }

    private fun computeActionProgress(f: Fighter): Float {
        val total = when (f.state) {
            FighterState.PUNCHING -> 14f
            FighterState.STRONG_PUNCH -> 18f
            FighterState.KICKING -> 18f
            FighterState.HEAVY_KICK -> 21f
            FighterState.SPECIAL -> 30f
            FighterState.HURT -> 13f
            else -> return 0.5f
        }
        return (1f - (f.actionTimer / total)).coerceIn(0f, 1f)
    }

    fun release() {
        shader?.release()
        humanRenderer?.release()
        ringMatMesh?.release()
        outerFloorMesh?.release()
        cube?.release()
        sphere?.release()
        cylinder?.release()
        textures?.releaseAll()
    }
}
