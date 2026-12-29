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
import com.example.friendsfight.game.CharacterOutfit
import com.example.friendsfight.game.EnemySpecies
import com.example.friendsfight.game.Fighter
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@Composable
fun CharacterPreviewGLView(
    character: Fighter,
    rotationDegrees: Float,
    animState: CharacterAnimState = CharacterAnimState.IDLE,
    isCombatStance: Boolean = false,
    outfit: CharacterOutfit? = null,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { CharacterPreviewRenderer() }

    renderer.fighter = character
    renderer.rotationDeg = rotationDegrees
    renderer.animState = animState
    renderer.isCombatStance = isCombatStance
    renderer.outfit = outfit

    var glViewRef: GLSurfaceView? = null

    DisposableEffect(lifecycleOwner) {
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

private class CharacterPreviewRenderer : GLSurfaceView.Renderer {
    @Volatile var fighter: Fighter? = null
    @Volatile var rotationDeg: Float = 0f
    @Volatile var animState: CharacterAnimState = CharacterAnimState.IDLE
    @Volatile var isCombatStance: Boolean = false
    @Volatile var outfit: CharacterOutfit? = null

    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var textures: TextureManager? = null
    private var humanRenderer: HumanCharacter3DRenderer? = null
    private var alienRenderer: AlienCharacter3DRenderer? = null
    private var creatureRenderer: CreatureCharacter3DRenderer? = null
    private var pedestalMesh: Mesh3D? = null
    private var floorRingMesh: Mesh3D? = null

    private val stack = MatrixStack()
    private val animator = SkeletalAnimator3D()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private var lastFrameNs = 0L
    private var elapsedTime = 0f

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
        pedestalMesh = MeshPrimitives.createUnitCylinder(28)
        floorRingMesh = MeshPrimitives.createGroundPlane(10f, 10f)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.2f, 40f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 1.32f, 3.05f,
            0f, 0.96f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        GLES30.glClearColor(0.06f, 0.08f, 0.16f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val sh = shader ?: return
        val hr = humanRenderer ?: return
        val currentFighter = fighter ?: return

        sh.use()
        sh.setLighting(
            lightDirX = 2.2f, lightDirY = 4.0f, lightDirZ = 3.2f,
            lightR = 1.05f, lightG = 0.98f, lightB = 0.90f,
            skyR = 0.38f, skyG = 0.44f, skyB = 0.62f,
            groundR = 0.14f, groundG = 0.14f, groundB = 0.20f,
            rimR = 0.42f, rimG = 0.68f, rimB = 1.0f,
            camX = 0f, camY = 1.32f, camZ = 3.05f,
            fogR = 0.06f, fogG = 0.08f, fogB = 0.16f,
            fogDensity = 0.04f
        )

        stack.reset()
        // Illuminated dark studio floor
        sh.setMaterial(0.08f, 0.10f, 0.19f, roughness = 0.35f, metallic = 0.2f)
        stack.push()
        stack.translate(0f, -0.02f, 0f)
        floorRingMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        // 3D Stage Pedestal
        stack.push()
        stack.translate(0f, -0.05f, 0f)
        stack.scale(1.35f, 0.10f, 1.35f)
        sh.setMaterial(0.14f, 0.18f, 0.32f, roughness = 0.22f, metallic = 0.65f)
        pedestalMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        // Glowing gold pedestal trim ring
        stack.push()
        stack.translate(0f, -0.01f, 0f)
        stack.scale(1.40f, 0.025f, 1.40f)
        sh.setMaterial(1.0f, 0.82f, 0.15f, roughness = 0.20f, metallic = 0.85f, emissiveR = 0.35f, emissiveG = 0.25f)
        pedestalMesh?.draw(sh, stack, vpMatrix)
        stack.pop()

        val pose = animator.updateAndEvaluate(
            state = animState,
            dt = dt,
            animTime = elapsedTime,
            actionProgress = (elapsedTime % 0.8f) / 0.8f,
            isCombatStance = isCombatStance,
            isFardin = currentFighter.id == "fardin"
        )

        when (currentFighter.species) {
            EnemySpecies.HUMAN -> hr.drawCharacter(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = currentFighter, pose = pose,
                worldX = 0f, worldY = 0f, worldZ = 0f,
                yawDeg = rotationDeg, scale = 1.0f,
                showFardinAura = currentFighter.id == "fardin",
                animTime = elapsedTime,
                outfit = outfit
            )
            EnemySpecies.ALIEN -> alienRenderer?.drawAlien(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = currentFighter, pose = pose,
                worldX = 0f, worldY = 0f, worldZ = 0f,
                yawDeg = rotationDeg, scale = 1.0f,
                animTime = elapsedTime
            )
            EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(
                shader = sh, stack = stack, vpMatrix = vpMatrix,
                fighter = currentFighter, pose = pose,
                worldX = 0f, worldY = 0f, worldZ = 0f,
                yawDeg = rotationDeg, scale = 0.92f,
                animTime = elapsedTime
            )
        }
    }

    fun release() {
        shader?.release()
        humanRenderer?.release()
        alienRenderer?.release()
        creatureRenderer?.release()
        pedestalMesh?.release()
        floorRingMesh?.release()
        textures?.releaseAll()
    }
}
