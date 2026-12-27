package com.example.friendsfight.engine3d

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.CombatFighterNetState
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Shared 3D OpenGL ES 3.0 arena view rendering 2–4 simultaneous players + AI enemies/bosses.
 * Reuses the EXACT existing ArenaEnvironment3DRenderer, Human/Alien/Creature 3D renderers,
 * Weapon3DRenderer, and TextureManager — zero duplicated maps or assets!
 */
@Composable
fun MultiFighterArenaGLView(
    arenaTheme: ArenaTheme,
    fighters: List<CombatFighterNetState>,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(arenaTheme) { MultiFighterRenderer(arenaTheme) }
    renderer.netStates = fighters

    var glViewRef: GLSurfaceView? = null
    DisposableEffect(lifecycleOwner, renderer) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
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
        update = { view -> glViewRef = view }
    )
}

private class MultiFighterRenderer(
    private val arenaTheme: ArenaTheme
) : GLSurfaceView.Renderer {
    @Volatile var netStates: List<CombatFighterNetState> = emptyList()

    private lateinit var appContext: Context
    private var shader: LitShaderProgram? = null
    private var textures: TextureManager? = null
    private var humanRenderer: HumanCharacter3DRenderer? = null
    private var alienRenderer: AlienCharacter3DRenderer? = null
    private var creatureRenderer: CreatureCharacter3DRenderer? = null
    private var arenaRenderer: ArenaEnvironment3DRenderer? = null

    private val stack = MatrixStack()
    private val animators = HashMap<String, SkeletalAnimator3D>()
    private val roster = getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes +
        EnemyRoster300.alienEnemies + EnemyRoster300.creatureEnemies

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private var lastFrameNs = 0L
    private var elapsedTime = 0f
    private var smoothCamX = 0f
    private var smoothCamZ = 7.4f

    fun initContext(ctx: Context) { appContext = ctx }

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
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 40f, aspect, 0.25f, 88f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        val ar = arenaRenderer ?: return
        val clear = ar.getClearColor(arenaTheme)
        GLES30.glClearColor(clear[0], clear[1], clear[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val sh = shader ?: return

        val snap = netStates
        var minX = 0f
        var maxX = 0f
        if (snap.isNotEmpty()) {
            minX = snap.minOf { (it.x - 500f) / 105f }
            maxX = snap.maxOf { (it.x - 500f) / 105f }
        }
        val midX = (minX + maxX) * 0.5f
        val span = abs(maxX - minX)
        val targetZ = (6.0f + span * 0.58f).coerceIn(6.0f, 10.6f)
        val lerp = 1f - kotlin.math.exp(-7f * dt)
        smoothCamX += (midX - smoothCamX) * lerp
        smoothCamZ += (targetZ - smoothCamZ) * lerp

        Matrix.setLookAtM(viewMatrix, 0, smoothCamX, 2.05f, smoothCamZ, smoothCamX, 1.05f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        sh.use()
        ar.applyLighting(sh, arenaTheme, smoothCamX, 2.05f, smoothCamZ)
        stack.reset()
        ar.drawArena(sh, stack, vpMatrix, arenaTheme, elapsedTime)

        for (i in snap.indices) {
            val ns = snap[i]
            val template = roster.firstOrNull { it.id == ns.characterId } ?: createRiya(0f)
            val fState = runCatching { FighterState.valueOf(ns.stateName) }.getOrDefault(FighterState.IDLE)
            val species = runCatching { EnemySpecies.valueOf(ns.speciesName) }.getOrDefault(template.species)
            val arch = runCatching { EnemyArchetype.valueOf(ns.archetypeName) }.getOrDefault(template.archetype)
            val fighter = template.copy(
                id = if (ns.isAi) ns.characterId else template.id,
                name = ns.name,
                state = fState,
                facingRight = ns.facingRight,
                isBoss = ns.isBoss,
                species = species,
                archetype = arch,
                equippedWeaponId = ns.weaponId,
                equippedWeaponLevel = ns.weaponLevel,
                primaryColor = Color(ns.primaryColorArgb),
                secondaryColor = Color(ns.secondaryColorArgb),
                accentColor = Color(ns.accentColorArgb)
            )
            val anim = animators.getOrPut(ns.id) { SkeletalAnimator3D() }
            val actionTotal = when (fState) {
                FighterState.PUNCHING -> 14f
                FighterState.KNIFE_SLASH -> 15f
                FighterState.HOOK_LEFT, FighterState.HOOK_RIGHT -> 15f
                FighterState.STICK_SWING -> 19f
                FighterState.SWORD_SLASH -> 20f
                FighterState.HEAVY_WEAPON_SWING -> 26f
                FighterState.STRONG_PUNCH, FighterState.UPPERCUT, FighterState.COUNTERING -> 18f
                FighterState.KICKING, FighterState.FRONT_KICK -> 18f
                FighterState.ROUNDHOUSE_KICK -> 20f
                FighterState.HEAVY_KICK -> 21f
                FighterState.SPECIAL -> 28f
                else -> 0f
            }
            val actionProg = if (actionTotal > 0f) (1f - (ns.actionTimer / actionTotal)).coerceIn(0f, 1f) else 0.5f
            val pose = anim.updateAndEvaluate(
                state = mapState(fState),
                dt = dt,
                animTime = elapsedTime + i * 0.35f,
                actionProgress = actionProg,
                isCombatStance = true,
                isFardin = fighter.id == "fardin"
            )
            val wx = (ns.x - 500f) / 105f
            val wy = ns.y / 115f
            // Subtle Z depth staggering for 3-4 fighters so bodies never visually clip
            val wz = (i % 3 - 1) * 0.45f
            val yaw = if (ns.facingRight) 74f else -74f
            val hurt = fState == FighterState.HURT || fState == FighterState.STAGGERED
            val scale = (fighter.scaleFactor / 2.8f) * 1.10f

            when (species) {
                EnemySpecies.HUMAN -> humanRenderer?.drawCharacter(sh, stack, vpMatrix, fighter, pose, wx, wy, wz, yaw, scale, hurt, fighter.id == "fardin", elapsedTime, fState.name, actionProg)
                EnemySpecies.ALIEN -> alienRenderer?.drawAlien(sh, stack, vpMatrix, fighter, pose, wx, wy, wz, yaw, scale, hurt, elapsedTime, fState.name, actionProg)
                EnemySpecies.CREATURE -> creatureRenderer?.drawCreature(sh, stack, vpMatrix, fighter, pose, wx, wy, wz, yaw, scale, hurt, elapsedTime)
            }
        }
    }

    private fun mapState(s: FighterState): CharacterAnimState = when (s) {
        FighterState.IDLE -> CharacterAnimState.IDLE
        FighterState.WALKING -> CharacterAnimState.WALKING
        FighterState.JUMPING -> CharacterAnimState.JUMPING
        FighterState.DUCKING -> CharacterAnimState.SLIDING
        FighterState.PUNCHING -> CharacterAnimState.PUNCHING
        FighterState.STRONG_PUNCH -> CharacterAnimState.STRONG_PUNCH
        FighterState.UPPERCUT -> CharacterAnimState.UPPERCUT
        FighterState.HOOK_LEFT -> CharacterAnimState.HOOK_LEFT
        FighterState.HOOK_RIGHT -> CharacterAnimState.HOOK_RIGHT
        FighterState.KNIFE_SLASH -> CharacterAnimState.KNIFE_SLASH
        FighterState.STICK_SWING -> CharacterAnimState.STICK_SWING
        FighterState.SWORD_SLASH -> CharacterAnimState.SWORD_SLASH
        FighterState.DUAL_SLASH -> CharacterAnimState.SWORD_SLASH
        FighterState.SPEAR_THRUST -> CharacterAnimState.KNIFE_SLASH
        FighterState.STAFF_SPIN -> CharacterAnimState.STICK_SWING
        FighterState.HAMMER_SLAM -> CharacterAnimState.HEAVY_WEAPON_SWING
        FighterState.CHAIN_SPIN -> CharacterAnimState.SPINNING_KICK
        FighterState.HEAVY_WEAPON_SWING -> CharacterAnimState.HEAVY_WEAPON_SWING
        FighterState.KICKING -> CharacterAnimState.KICKING
        FighterState.FRONT_KICK -> CharacterAnimState.FRONT_KICK
        FighterState.ROUNDHOUSE_KICK -> CharacterAnimState.ROUNDHOUSE_KICK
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

    fun release() {
        shader?.release()
        humanRenderer?.release()
        alienRenderer?.release()
        creatureRenderer?.release()
        arenaRenderer?.release()
        textures?.releaseAll()
    }
}
