package com.example.friendsfight.engine3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class CharacterAnimState {
    IDLE,
    WALKING,
    RUNNING,
    SPRINTING,
    JUMPING,
    LANDING,
    SLIDING,
    PUNCHING,
    STRONG_PUNCH,
    UPPERCUT,
    HOOK_LEFT,
    HOOK_RIGHT,
    KNIFE_SLASH,
    STICK_SWING,
    SWORD_SLASH,
    HEAVY_WEAPON_SWING,
    KICKING,
    FRONT_KICK,
    ROUNDHOUSE_KICK,
    SPINNING_KICK,
    HEAVY_KICK,
    JUMP_ATTACK,
    BLOCKING,
    DODGING,
    COUNTERING,
    SPECIAL_BEAM,
    HURT,
    STAGGERING,
    RECOVERING,
    FALLING,
    VICTORY,
    DEFEAT,
    BICYCLE_RIDING,
    MOTORCYCLE_RIDING,
    FLYING,
    SWIMMING,
    DRIVING
}

/**
 * Mutable zero-GC 17-joint 3D skeletal pose.
 */
class SkeletalPose3D {
    var pelvisY = 0f
    var pelvisRx = 0f; var pelvisRy = 0f; var pelvisRz = 0f
    var spineRx = 0f; var spineRy = 0f; var spineRz = 0f
    var headRx = 0f; var headRy = 0f; var headRz = 0f

    var lShoulderRx = 0f; var lShoulderRy = 0f; var lShoulderRz = 0f
    var lElbowRx = 0f

    var rShoulderRx = 0f; var rShoulderRy = 0f; var rShoulderRz = 0f
    var rElbowRx = 0f

    var lHipRx = 0f; var lHipRy = 0f; var lHipRz = 0f
    var lKneeRx = 0f; var lAnkleRx = 0f

    var rHipRx = 0f; var rHipRy = 0f; var rHipRz = 0f
    var rKneeRx = 0f; var rAnkleRx = 0f

    fun reset() {
        pelvisY = 0f; pelvisRx = 0f; pelvisRy = 0f; pelvisRz = 0f
        spineRx = 0f; spineRy = 0f; spineRz = 0f
        headRx = 0f; headRy = 0f; headRz = 0f
        lShoulderRx = 0f; lShoulderRy = 0f; lShoulderRz = 0f; lElbowRx = 0f
        rShoulderRx = 0f; rShoulderRy = 0f; rShoulderRz = 0f; rElbowRx = 0f
        lHipRx = 0f; lHipRy = 0f; lHipRz = 0f; lKneeRx = 0f; lAnkleRx = 0f
        rHipRx = 0f; rHipRy = 0f; rHipRz = 0f; rKneeRx = 0f; rAnkleRx = 0f
    }

    fun copyFrom(o: SkeletalPose3D) {
        pelvisY = o.pelvisY; pelvisRx = o.pelvisRx; pelvisRy = o.pelvisRy; pelvisRz = o.pelvisRz
        spineRx = o.spineRx; spineRy = o.spineRy; spineRz = o.spineRz
        headRx = o.headRx; headRy = o.headRy; headRz = o.headRz
        lShoulderRx = o.lShoulderRx; lShoulderRy = o.lShoulderRy; lShoulderRz = o.lShoulderRz; lElbowRx = o.lElbowRx
        rShoulderRx = o.rShoulderRx; rShoulderRy = o.rShoulderRy; rShoulderRz = o.rShoulderRz; rElbowRx = o.rElbowRx
        lHipRx = o.lHipRx; lHipRy = o.lHipRy; lHipRz = o.lHipRz; lKneeRx = o.lKneeRx; lAnkleRx = o.lAnkleRx
        rHipRx = o.rHipRx; rHipRy = o.rHipRy; rHipRz = o.rHipRz; rKneeRx = o.rKneeRx; rAnkleRx = o.rAnkleRx
    }

    fun lerpTo(target: SkeletalPose3D, alpha: Float) {
        val t = alpha.coerceIn(0f, 1f)
        pelvisY += (target.pelvisY - pelvisY) * t
        pelvisRx += (target.pelvisRx - pelvisRx) * t
        pelvisRy += (target.pelvisRy - pelvisRy) * t
        pelvisRz += (target.pelvisRz - pelvisRz) * t
        spineRx += (target.spineRx - spineRx) * t
        spineRy += (target.spineRy - spineRy) * t
        spineRz += (target.spineRz - spineRz) * t
        headRx += (target.headRx - headRx) * t
        headRy += (target.headRy - headRy) * t
        headRz += (target.headRz - headRz) * t
        lShoulderRx += (target.lShoulderRx - lShoulderRx) * t
        lShoulderRy += (target.lShoulderRy - lShoulderRy) * t
        lShoulderRz += (target.lShoulderRz - lShoulderRz) * t
        lElbowRx += (target.lElbowRx - lElbowRx) * t
        rShoulderRx += (target.rShoulderRx - rShoulderRx) * t
        rShoulderRy += (target.rShoulderRy - rShoulderRy) * t
        rShoulderRz += (target.rShoulderRz - rShoulderRz) * t
        rElbowRx += (target.rElbowRx - rElbowRx) * t
        lHipRx += (target.lHipRx - lHipRx) * t
        lHipRy += (target.lHipRy - lHipRy) * t
        lHipRz += (target.lHipRz - lHipRz) * t
        lKneeRx += (target.lKneeRx - lKneeRx) * t
        lAnkleRx += (target.lAnkleRx - lAnkleRx) * t
        rHipRx += (target.rHipRx - rHipRx) * t
        rHipRy += (target.rHipRy - rHipRy) * t
        rHipRz += (target.rHipRz - rHipRz) * t
        rKneeRx += (target.rKneeRx - rKneeRx) * t
        rAnkleRx += (target.rAnkleRx - rAnkleRx) * t
    }
}

/**
 * Evaluates natural procedural 3D human skeletal poses for all 18 animation states
 * with smooth per-character pose blending.
 */
class SkeletalAnimator3D {
    val currentPose = SkeletalPose3D()
    private val targetPose = SkeletalPose3D()
    private var lastState: CharacterAnimState? = null
    private var stateElapsed = 0f

    fun updateAndEvaluate(
        state: CharacterAnimState,
        dt: Float,
        animTime: Float,
        actionProgress: Float = 0.5f,
        isCombatStance: Boolean = false,
        isFardin: Boolean = false,
        laneTilt: Float = 0f
    ): SkeletalPose3D {
        if (lastState != state) {
            lastState = state
            stateElapsed = 0f
        } else {
            stateElapsed += dt
        }

        evaluateTargetPose(
            out = targetPose,
            state = state,
            animTime = animTime,
            stateTime = stateElapsed,
            actionProgress = actionProgress.coerceIn(0f, 1f),
            isCombatStance = isCombatStance,
            isFardin = isFardin,
            laneTilt = laneTilt
        )

        val blendSpeed = when (state) {
            CharacterAnimState.PUNCHING,
            CharacterAnimState.STRONG_PUNCH,
            CharacterAnimState.UPPERCUT,
            CharacterAnimState.HOOK_LEFT,
            CharacterAnimState.HOOK_RIGHT,
            CharacterAnimState.KNIFE_SLASH,
            CharacterAnimState.STICK_SWING,
            CharacterAnimState.SWORD_SLASH,
            CharacterAnimState.HEAVY_WEAPON_SWING,
            CharacterAnimState.KICKING,
            CharacterAnimState.FRONT_KICK,
            CharacterAnimState.ROUNDHOUSE_KICK,
            CharacterAnimState.SPINNING_KICK,
            CharacterAnimState.HEAVY_KICK,
            CharacterAnimState.JUMP_ATTACK,
            CharacterAnimState.COUNTERING,
            CharacterAnimState.SPECIAL_BEAM,
            CharacterAnimState.HURT,
            CharacterAnimState.STAGGERING -> 28f
            CharacterAnimState.JUMPING,
            CharacterAnimState.LANDING,
            CharacterAnimState.RUNNING,
            CharacterAnimState.SPRINTING,
            CharacterAnimState.SLIDING,
            CharacterAnimState.DODGING,
            CharacterAnimState.RECOVERING,
            CharacterAnimState.BLOCKING,
            CharacterAnimState.DRIVING -> 22f
            else -> 14f
        }
        val alpha = 1f - kotlin.math.exp(-blendSpeed * dt.coerceIn(0.001f, 0.05f))
        currentPose.lerpTo(targetPose, alpha)
        return currentPose
    }

    companion object {
        /**
         * Natural combat animation envelope:
         *  0.00..0.22 = anticipation coil (negative dip)
         *  0.22..0.52 = explosive strike extension (0 -> 1)
         *  0.52..0.72 = crisp impact hold (1.0)
         *  0.72..1.00 = balanced recovery back to guard (1 -> 0)
         */
        private fun strikeEnvelope(p: Float): Float {
            val t = p.coerceIn(0f, 1f)
            return when {
                t < 0.22f -> -0.22f * (t / 0.22f)
                t < 0.50f -> {
                    val u = (t - 0.22f) / 0.28f
                    -0.22f + 1.22f * (u * u * (3f - 2f * u))
                }
                t < 0.72f -> 1.0f
                else -> 1.0f - ((t - 0.72f) / 0.28f)
            }
        }

        fun evaluateTargetPose(
            out: SkeletalPose3D,
            state: CharacterAnimState,
            animTime: Float,
            stateTime: Float,
            actionProgress: Float,
            isCombatStance: Boolean,
            isFardin: Boolean,
            laneTilt: Float
        ) {
            out.reset()
            when (state) {
                CharacterAnimState.IDLE -> {
                    val breathe = sin(animTime * 3.1f)
                    if (isCombatStance) {
                        out.pelvisY = -0.02f + breathe * 0.012f
                        out.pelvisRy = -24f
                        out.spineRx = 8f + breathe * 2f
                        out.spineRy = 10f
                        out.headRy = 14f
                        // Raised boxing/martial arts guard
                        out.lShoulderRx = -52f + breathe * 3f; out.lShoulderRz = 14f; out.lElbowRx = -98f
                        out.rShoulderRx = -42f - breathe * 3f; out.rShoulderRz = -12f; out.rElbowRx = -108f
                        // Split martial arts stance
                        out.lHipRx = -16f; out.lHipRz = 8f; out.lKneeRx = 26f; out.lAnkleRx = -10f
                        out.rHipRx = 14f; out.rHipRz = -8f; out.rKneeRx = 22f; out.rAnkleRx = -12f
                    } else {
                        out.pelvisY = breathe * 0.008f
                        out.spineRx = 2f + breathe * 1.5f
                        out.lShoulderRx = -6f + breathe * 2f; out.lShoulderRz = 10f; out.lElbowRx = -14f
                        out.rShoulderRx = -6f - breathe * 2f; out.rShoulderRz = -10f; out.rElbowRx = -14f
                        out.lHipRz = 3f; out.lKneeRx = 4f
                        out.rHipRz = -3f; out.rKneeRx = 4f
                    }
                }
                CharacterAnimState.WALKING -> {
                    val p = animTime * 7.5f
                    val s = sin(p)
                    val c = cos(p)
                    out.pelvisY = abs(c) * 0.022f - 0.015f
                    out.pelvisRy = if (isCombatStance) -18f + s * 6f else s * 6f
                    out.spineRx = 6f
                    out.spineRy = -s * 8f
                    out.lHipRx = -s * 28f - 4f
                    out.lKneeRx = maxOf(6f, c * 34f + 18f)
                    out.rHipRx = s * 28f - 4f
                    out.rKneeRx = maxOf(6f, -c * 34f + 18f)
                    if (isCombatStance) {
                        out.lShoulderRx = -46f + s * 10f; out.lShoulderRz = 12f; out.lElbowRx = -92f
                        out.rShoulderRx = -38f - s * 10f; out.rShoulderRz = -12f; out.rElbowRx = -98f
                    } else {
                        out.lShoulderRx = s * 22f; out.lShoulderRz = 8f; out.lElbowRx = -24f
                        out.rShoulderRx = -s * 22f; out.rShoulderRz = -8f; out.rElbowRx = -24f
                    }
                }
                CharacterAnimState.RUNNING, CharacterAnimState.SPRINTING -> {
                    val isSprint = state == CharacterAnimState.SPRINTING
                    val freq = if (isSprint) 16.5f else 12.8f
                    val stride = if (isSprint) 54f else 44f
                    val p = animTime * freq
                    val s = sin(p)
                    val c = cos(p)
                    out.pelvisY = -0.045f + abs(c) * 0.045f
                    out.pelvisRz = -laneTilt * 14f
                    out.spineRx = if (isSprint) 24f else 16f
                    out.spineRy = -s * 12f
                    out.headRx = if (isSprint) -18f else -12f
                    out.headRz = laneTilt * 8f

                    out.lHipRx = -s * stride - 8f
                    out.lKneeRx = (if (c > 0) c * 78f else 18f) + 12f
                    out.lAnkleRx = -15f

                    out.rHipRx = s * stride - 8f
                    out.rKneeRx = (if (-c > 0) -c * 78f else 18f) + 12f
                    out.rAnkleRx = -15f

                    out.lShoulderRx = s * (stride * 0.95f) - 10f; out.lShoulderRz = 10f; out.lElbowRx = -86f
                    out.rShoulderRx = -s * (stride * 0.95f) - 10f; out.rShoulderRz = -10f; out.rElbowRx = -86f
                }
                CharacterAnimState.JUMPING -> {
                    out.pelvisY = 0.02f
                    out.pelvisRz = -laneTilt * 10f
                    out.spineRx = 10f
                    out.lHipRx = -52f; out.lKneeRx = 72f; out.lAnkleRx = 20f
                    out.rHipRx = -28f; out.rKneeRx = 42f; out.rAnkleRx = 18f
                    out.lShoulderRx = -115f; out.lShoulderRz = 24f; out.lElbowRx = -35f
                    out.rShoulderRx = -95f; out.rShoulderRz = -24f; out.rElbowRx = -45f
                }
                CharacterAnimState.LANDING -> {
                    val compress = sin((stateTime * 14f).coerceAtMost(PI.toFloat()))
                    out.pelvisY = -0.14f * compress
                    out.spineRx = 22f * compress
                    out.lHipRx = -42f * compress; out.lKneeRx = 74f * compress; out.lAnkleRx = -24f * compress
                    out.rHipRx = -42f * compress; out.rKneeRx = 74f * compress; out.rAnkleRx = -24f * compress
                    out.lShoulderRx = -25f; out.lShoulderRz = 26f; out.lElbowRx = -45f
                    out.rShoulderRx = -25f; out.rShoulderRz = -26f; out.rElbowRx = -45f
                }
                CharacterAnimState.SLIDING -> {
                    // Low athletic parkour / ducking slide
                    out.pelvisY = -0.44f
                    out.pelvisRx = -48f
                    out.pelvisRz = -laneTilt * 8f
                    out.spineRx = 28f
                    out.headRx = 22f
                    out.lHipRx = -46f; out.lKneeRx = 12f
                    out.rHipRx = -18f; out.rKneeRx = 92f
                    out.lShoulderRx = 18f; out.lShoulderRz = 24f; out.lElbowRx = -45f
                    out.rShoulderRx = -42f; out.rShoulderRz = -18f; out.rElbowRx = -70f
                }
                CharacterAnimState.PUNCHING -> {
                    // Anticipation -> explosive snap jab/cross -> impact hold -> recovery
                    val snap = strikeEnvelope(actionProgress)
                    out.pelvisY = -0.04f - 0.02f * snap
                    out.pelvisRy = -18f + snap * 36f
                    out.spineRx = 14f * snap
                    out.spineRy = 38f * snap
                    out.headRy = -24f * snap
                    out.rShoulderRx = -24f - snap * 74f; out.rShoulderRz = -6f; out.rElbowRx = -94f * (1f - snap.coerceAtLeast(0f)) - 8f
                    out.lShoulderRx = -52f; out.lShoulderRz = 16f; out.lElbowRx = -105f
                    out.lHipRx = -24f; out.lKneeRx = 32f
                    out.rHipRx = 18f; out.rKneeRx = 22f
                }
                CharacterAnimState.STRONG_PUNCH -> {
                    // Deep anticipation coil -> haymaker impact -> follow-through
                    val strike = strikeEnvelope(actionProgress)
                    val ext = strike.coerceAtLeast(0f)
                    val fardinBoost = if (isFardin) 1.15f else 1.0f
                    out.pelvisY = -0.09f * ext - 0.04f
                    out.pelvisRy = -38f + strike * 78f
                    out.spineRx = 22f * strike * fardinBoost
                    out.spineRy = 52f * strike
                    out.headRy = -32f * ext
                    out.rShoulderRx = -100f * ext + 16f * (-strike).coerceAtLeast(0f)
                    out.rShoulderRy = -16f * ext
                    out.rShoulderRz = -22f * (1f - ext)
                    out.rElbowRx = -14f - 78f * (1f - ext)
                    out.lShoulderRx = -48f; out.lShoulderRz = 22f; out.lElbowRx = -110f
                    out.lHipRx = -34f; out.lKneeRx = 46f
                    out.rHipRx = 26f; out.rKneeRx = 28f
                }
                CharacterAnimState.KICKING -> {
                    // High chambered roundhouse / front kick
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.03f
                    out.pelvisRy = -38f * snap
                    out.pelvisRz = 14f * snap
                    out.spineRx = -14f * snap
                    out.spineRy = 20f * snap
                    out.headRy = 18f * snap
                    // Planted support leg
                    out.lHipRx = 6f; out.lKneeRx = 16f
                    // High kicking leg
                    out.rHipRx = -104f * snap - 18f
                    out.rHipRz = -14f * snap
                    out.rKneeRx = 92f * (1f - snap) + 6f
                    out.rAnkleRx = 24f * snap
                    out.lShoulderRx = -45f; out.lShoulderRz = 24f; out.lElbowRx = -92f
                    out.rShoulderRx = 18f; out.rShoulderRz = -28f; out.rElbowRx = -64f
                }
                CharacterAnimState.UPPERCUT -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.10f * (1f - snap) + 0.06f * snap
                    out.pelvisRy = -22f + snap * 44f
                    out.spineRx = -16f * snap
                    out.spineRy = 38f * snap
                    out.headRx = -12f * snap
                    out.rShoulderRx = -132f * snap - 10f
                    out.rShoulderRz = -8f
                    out.rElbowRx = -78f * snap - 25f
                    out.lShoulderRx = -58f; out.lShoulderRz = 18f; out.lElbowRx = -108f
                    out.lHipRx = -24f; out.lKneeRx = 34f
                    out.rHipRx = 18f; out.rKneeRx = 22f
                }
                CharacterAnimState.HOOK_LEFT -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.05f
                    out.pelvisRy = 24f - snap * 56f
                    out.spineRx = 14f * snap
                    out.spineRy = -48f * snap
                    out.headRy = 26f * snap
                    out.lShoulderRx = -72f * snap - 16f
                    out.lShoulderRy = 52f * snap
                    out.lShoulderRz = 28f * snap
                    out.lElbowRx = -88f
                    out.rShoulderRx = -52f; out.rShoulderRz = -16f; out.rElbowRx = -104f
                    out.lHipRx = -20f; out.lKneeRx = 28f
                    out.rHipRx = 16f; out.rKneeRx = 24f
                }
                CharacterAnimState.HOOK_RIGHT -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.05f
                    out.pelvisRy = -24f + snap * 56f
                    out.spineRx = 14f * snap
                    out.spineRy = 48f * snap
                    out.headRy = -26f * snap
                    out.rShoulderRx = -72f * snap - 16f
                    out.rShoulderRy = -52f * snap
                    out.rShoulderRz = -28f * snap
                    out.rElbowRx = -88f
                    out.lShoulderRx = -52f; out.lShoulderRz = 16f; out.lElbowRx = -104f
                    out.lHipRx = -22f; out.lKneeRx = 30f
                    out.rHipRx = 16f; out.rKneeRx = 24f
                }
                CharacterAnimState.KNIFE_SLASH -> {
                    // Tight fast controlled dagger slash: coil right -> whip across chest -> snap recovery
                    val p = actionProgress.coerceIn(0f, 1f)
                    val s = when {
                        p < 0.24f -> -(p / 0.24f)
                        p < 0.62f -> -1f + 2f * ((p - 0.24f) / 0.38f)
                        else -> 1f - ((p - 0.62f) / 0.38f)
                    }
                    out.pelvisY = -0.06f
                    out.pelvisRy = -26f + s * 44f
                    out.spineRx = 16f * (1f - abs(s) * 0.3f)
                    out.spineRy = -32f + s * 68f
                    out.headRy = 18f - s * 36f
                    out.rShoulderRx = -78f - s * 18f
                    out.rShoulderRy = -56f + s * 86f // wide controlled horizontal arc!
                    out.rShoulderRz = -34f + s * 22f
                    out.rElbowRx = -52f + s * 28f
                    out.lShoulderRx = -58f; out.lShoulderRz = 24f; out.lElbowRx = -112f
                    out.lHipRx = -28f; out.lKneeRx = 40f
                    out.rHipRx = 18f; out.rKneeRx = 26f
                }
                CharacterAnimState.STICK_SWING -> {
                    // Classic sweeping lathi/baton side-to-front swing with deep shoulder & torso whip
                    val p = actionProgress.coerceIn(0f, 1f)
                    val whip = when {
                        p < 0.28f -> -(p / 0.28f)
                        p < 0.68f -> -1f + 2.1f * ((p - 0.28f) / 0.40f)
                        else -> 1.1f * (1f - (p - 0.68f) / 0.32f)
                    }
                    out.pelvisY = -0.05f
                    out.pelvisRy = -42f + whip * 54f
                    out.spineRx = 14f * whip.coerceAtLeast(0f) - 8f * (-whip).coerceAtLeast(0f)
                    out.spineRy = -46f + whip * 88f
                    out.headRy = 22f - whip * 40f
                    out.rShoulderRx = -118f + whip * 54f
                    out.rShoulderRy = -42f + whip * 78f
                    out.rShoulderRz = -46f + whip * 32f
                    out.rElbowRx = -44f + whip.coerceAtLeast(0f) * 32f
                    out.lShoulderRx = -38f; out.lShoulderRz = 28f; out.lElbowRx = -90f
                    out.lHipRx = -30f; out.lKneeRx = 38f
                    out.rHipRx = 20f; out.rKneeRx = 24f
                }
                CharacterAnimState.SWORD_SLASH -> {
                    // High diagonal sword cleave from raised right shoulder across opponent
                    val p = actionProgress.coerceIn(0f, 1f)
                    val slash = when {
                        p < 0.26f -> -(p / 0.26f)
                        p < 0.66f -> -1f + 2f * ((p - 0.26f) / 0.40f)
                        else -> 1f - ((p - 0.66f) / 0.34f)
                    }
                    out.pelvisY = -0.07f * slash.coerceAtLeast(0f)
                    out.pelvisRy = -44f + slash * 68f
                    out.spineRx = 18f * slash.coerceAtLeast(0f) - 10f * (-slash).coerceAtLeast(0f)
                    out.spineRy = -52f + slash * 98f
                    out.headRy = 26f - slash * 44f
                    out.rShoulderRx = -142f + slash * 82f
                    out.rShoulderRy = -32f + slash * 74f
                    out.rShoulderRz = -48f + slash * 42f
                    out.rElbowRx = -24f - 28f * (1f - abs(slash))
                    out.lShoulderRx = -64f; out.lShoulderRz = 18f; out.lElbowRx = -86f
                    out.lHipRx = -34f; out.lKneeRx = 46f
                    out.rHipRx = 24f; out.rKneeRx = 28f
                }
                CharacterAnimState.HEAVY_WEAPON_SWING -> {
                    // Powerful overhead staff/halberd/heavy weapon slam: slow dramatic windup -> crushing cleave -> hold
                    val p = actionProgress.coerceIn(0f, 1f)
                    val slam = when {
                        p < 0.36f -> -(p / 0.36f)           // raise weapon high behind head
                        p < 0.64f -> -1f + 2f * ((p - 0.36f) / 0.28f) // explosive downward slam
                        p < 0.80f -> 1.0f                   // heavy impact follow-through hold
                        else -> 1f - ((p - 0.80f) / 0.20f)  // weighted recovery
                    }
                    out.pelvisY = -0.10f * slam.coerceAtLeast(0f)
                    out.pelvisRy = -22f + slam * 34f
                    out.spineRx = -24f * (-slam).coerceAtLeast(0f) + 32f * slam.coerceAtLeast(0f)
                    out.spineRy = -26f + slam * 44f
                    out.headRx = 14f * (-slam).coerceAtLeast(0f) - 18f * slam.coerceAtLeast(0f)
                    out.rShoulderRx = -162f + slam.coerceAtLeast(0f) * 112f
                    out.rShoulderRz = -22f
                    out.rElbowRx = -36f + slam.coerceAtLeast(0f) * 26f
                    // Off-hand tracks forward bracing heavy weapon grip
                    out.lShoulderRx = -148f + slam.coerceAtLeast(0f) * 102f
                    out.lShoulderRz = 18f
                    out.lElbowRx = -42f + slam.coerceAtLeast(0f) * 28f
                    out.lHipRx = -38f * slam.coerceAtLeast(0f) - 16f; out.lKneeRx = 48f
                    out.rHipRx = 26f; out.rKneeRx = 28f
                }
                CharacterAnimState.FRONT_KICK -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.02f
                    out.spineRx = -18f * snap
                    out.lHipRx = 8f; out.lKneeRx = 14f
                    out.rHipRx = -98f * snap - 12f
                    out.rKneeRx = 88f * (1f - snap) + 4f
                    out.rAnkleRx = -18f * snap
                    out.lShoulderRx = -46f; out.lShoulderRz = 18f; out.lElbowRx = -96f
                    out.rShoulderRx = -20f; out.rShoulderRz = -18f; out.rElbowRx = -82f
                }
                CharacterAnimState.ROUNDHOUSE_KICK -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = 0.01f
                    out.pelvisRy = -56f * snap
                    out.pelvisRz = 24f * snap
                    out.spineRx = -18f * snap
                    out.spineRy = 28f * snap
                    out.lHipRx = 4f; out.lKneeRx = 12f
                    out.rHipRx = -112f * snap - 16f
                    out.rHipRz = -28f * snap
                    out.rKneeRx = 64f * (1f - snap) + 4f
                    out.rAnkleRx = 28f * snap
                    out.lShoulderRx = -42f; out.lShoulderRz = 28f; out.lElbowRx = -86f
                    out.rShoulderRx = 24f; out.rShoulderRz = -32f; out.rElbowRx = -58f
                }
                CharacterAnimState.SPINNING_KICK -> {
                    // 360-degree tornado spinning hook/roundhouse kick
                    val spinDeg = actionProgress * 360f
                    val snap = strikeEnvelope(actionProgress).coerceAtLeast(0f)
                    out.pelvisY = 0.14f * snap
                    out.pelvisRy = spinDeg
                    out.pelvisRz = 22f * snap
                    out.spineRx = -16f * snap
                    out.headRy = -24f * snap
                    out.lHipRx = 12f; out.lKneeRx = 20f
                    out.rHipRx = -112f * snap - 16f
                    out.rHipRz = -28f * snap
                    out.rKneeRx = 52f * (1f - snap) + 6f
                    out.rAnkleRx = 28f * snap
                    out.lShoulderRx = -32f; out.lShoulderRz = 32f; out.lElbowRx = -70f
                    out.rShoulderRx = 24f; out.rShoulderRz = -36f; out.rElbowRx = -54f
                }
                CharacterAnimState.JUMP_ATTACK -> {
                    // Dynamic airborne flying side kick (inspired by Fardin in Image 2!)
                    val ext = strikeEnvelope(actionProgress).coerceAtLeast(0f)
                    out.pelvisY = 0.28f * ext + 0.08f
                    out.pelvisRx = -12f * ext
                    out.pelvisRy = -46f * ext
                    out.pelvisRz = 44f * ext
                    out.spineRx = -18f * ext
                    out.spineRy = 38f * ext
                    out.headRy = 22f * ext
                    // Tucked rear knee
                    out.lHipRx = -54f * ext; out.lKneeRx = 112f * ext; out.lAnkleRx = 22f
                    // Fully extended flying side-kick leg!
                    out.rHipRx = -104f * ext - 12f; out.rHipRz = -24f * ext; out.rKneeRx = 8f; out.rAnkleRx = 32f * ext
                    // Counter-balanced fists
                    out.lShoulderRx = -52f; out.lShoulderRz = 38f; out.lElbowRx = -96f
                    out.rShoulderRx = 22f; out.rShoulderRz = -42f; out.rElbowRx = -72f
                }
                CharacterAnimState.HEAVY_KICK -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = 0.03f * snap
                    out.pelvisRy = -62f * snap
                    out.pelvisRz = 28f * snap
                    out.spineRx = -22f * snap
                    out.spineRy = 34f * snap
                    out.lHipRx = 10f; out.lKneeRx = 18f
                    out.rHipRx = -118f * snap - 14f
                    out.rHipRz = -26f * snap
                    out.rKneeRx = 48f * (1f - snap) + 2f
                    out.rAnkleRx = 32f * snap
                    out.lShoulderRx = -38f; out.lShoulderRz = 32f; out.lElbowRx = -78f
                    out.rShoulderRx = 28f; out.rShoulderRz = -36f; out.rElbowRx = -52f
                }
                CharacterAnimState.DODGING -> {
                    val ev = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.18f * ev
                    out.pelvisRz = 18f * ev
                    out.spineRx = 26f * ev
                    out.spineRy = -28f * ev
                    out.headRx = -16f * ev
                    out.lShoulderRx = -58f; out.lShoulderRz = 16f; out.lElbowRx = -104f
                    out.rShoulderRx = -52f; out.rShoulderRz = -16f; out.rElbowRx = -104f
                    out.lHipRx = -38f * ev; out.lKneeRx = 58f * ev
                    out.rHipRx = -16f * ev; out.rKneeRx = 42f * ev
                }
                CharacterAnimState.COUNTERING -> {
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.06f
                    out.pelvisRy = -28f + snap * 66f
                    out.spineRx = 16f * snap
                    out.spineRy = 52f * snap
                    out.rShoulderRx = -104f * snap - 12f
                    out.rElbowRx = -14f
                    out.lShoulderRx = -78f; out.lShoulderRz = 14f; out.lElbowRx = -112f
                    out.lHipRx = -28f; out.lKneeRx = 38f
                    out.rHipRx = 22f; out.rKneeRx = 26f
                }
                CharacterAnimState.SPECIAL_BEAM -> {
                    val surge = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.08f
                    out.pelvisRy = -18f + surge * 26f
                    out.spineRx = 18f * surge
                    out.lShoulderRx = -86f * surge - 24f; out.lShoulderRz = 10f; out.lElbowRx = -22f
                    out.rShoulderRx = -86f * surge - 24f; out.rShoulderRz = -10f; out.rElbowRx = -22f
                    out.lHipRx = -28f; out.lKneeRx = 42f
                    out.rHipRx = 22f; out.rKneeRx = 30f
                }
                CharacterAnimState.STAGGERING -> {
                    val wob = sin(animTime * 22f)
                    out.pelvisY = -0.10f
                    out.spineRx = -18f + wob * 8f
                    out.spineRz = wob * 12f
                    out.headRx = -24f
                    out.headRy = wob * 18f
                    out.lShoulderRx = 18f; out.lShoulderRz = 34f; out.lElbowRx = -42f
                    out.rShoulderRx = 18f; out.rShoulderRz = -34f; out.rElbowRx = -42f
                    out.lHipRx = -14f; out.lKneeRx = 30f
                    out.rHipRx = 16f; out.rKneeRx = 28f
                }
                CharacterAnimState.RECOVERING -> {
                    val rise = (1f - actionProgress).coerceIn(0f, 1f)
                    out.pelvisY = -0.35f * rise
                    out.spineRx = 22f * rise
                    out.lShoulderRx = -52f; out.lShoulderRz = 16f; out.lElbowRx = -98f
                    out.rShoulderRx = -46f; out.rShoulderRz = -16f; out.rElbowRx = -98f
                    out.lHipRx = -42f * rise; out.lKneeRx = 64f * rise
                    out.rHipRx = -28f * rise; out.rKneeRx = 48f * rise
                }
                CharacterAnimState.BLOCKING -> {
                    out.pelvisY = -0.09f
                    out.pelvisRy = -16f
                    out.spineRx = 14f
                    out.headRx = 12f
                    out.lShoulderRx = -76f; out.lShoulderRz = -10f; out.lElbowRx = -118f
                    out.rShoulderRx = -82f; out.rShoulderRz = 10f; out.rElbowRx = -118f
                    out.lHipRx = -26f; out.lKneeRx = 42f
                    out.rHipRx = 14f; out.rKneeRx = 34f
                }
                CharacterAnimState.HURT -> {
                    val recoil = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.04f * recoil
                    out.spineRx = -24f * recoil
                    out.headRx = -28f * recoil
                    out.lShoulderRx = 15f; out.lShoulderRz = 32f * recoil; out.lElbowRx = -36f
                    out.rShoulderRx = 15f; out.rShoulderRz = -32f * recoil; out.rElbowRx = -36f
                    out.lHipRx = -12f; out.lKneeRx = 24f
                    out.rHipRx = 14f; out.rKneeRx = 18f
                }
                CharacterAnimState.FALLING -> {
                    val fall = (stateTime * 2.8f).coerceIn(0f, 1f)
                    out.pelvisY = -0.78f * fall
                    out.pelvisRx = -86f * fall
                    out.spineRx = -12f * fall
                    out.headRx = 18f * fall
                    out.lShoulderRx = -35f * fall; out.lShoulderRz = 44f * fall; out.lElbowRx = -28f
                    out.rShoulderRx = -25f * fall; out.rShoulderRz = -48f * fall; out.rElbowRx = -32f
                    out.lHipRx = 10f; out.lKneeRx = 22f * fall
                    out.rHipRx = -8f; out.rKneeRx = 14f * fall
                }
                CharacterAnimState.VICTORY -> {
                    val pulse = sin(animTime * 4.5f)
                    if (isFardin) {
                        // Fardin unique champion pose: raised right fist + confident wide stance
                        out.pelvisY = 0.01f
                        out.spineRx = -6f
                        out.spineRy = -14f
                        out.headRx = -8f; out.headRy = 10f
                        out.rShoulderRx = -152f + pulse * 6f; out.rShoulderRz = -18f; out.rElbowRx = -16f
                        out.lShoulderRx = -24f; out.lShoulderRz = 26f; out.lElbowRx = -52f
                        out.lHipRz = 10f; out.lKneeRx = 6f
                        out.rHipRz = -10f; out.rKneeRx = 6f
                    } else {
                        out.pelvisY = abs(pulse) * 0.03f
                        out.spineRx = -4f
                        out.lShoulderRx = -146f + pulse * 8f; out.lShoulderRz = 24f; out.lElbowRx = -22f
                        out.rShoulderRx = -146f - pulse * 8f; out.rShoulderRz = -24f; out.rElbowRx = -22f
                        out.lHipRz = 8f; out.rHipRz = -8f
                    }
                }
                CharacterAnimState.DEFEAT -> {
                    // Kneeling / slumped defeat posture
                    out.pelvisY = -0.36f
                    out.spineRx = 34f
                    out.headRx = 28f
                    out.lHipRx = -58f; out.lKneeRx = 108f
                    out.rHipRx = -48f; out.rKneeRx = 102f
                    out.lShoulderRx = 12f; out.lShoulderRz = 12f; out.lElbowRx = -25f
                    out.rShoulderRx = 12f; out.rShoulderRz = -12f; out.rElbowRx = -25f
                }
                CharacterAnimState.BICYCLE_RIDING -> {
                    val pedal = animTime * 11f
                    val s = sin(pedal)
                    val c = cos(pedal)
                    out.pelvisY = 0.08f
                    out.pelvisRz = -laneTilt * 16f
                    out.spineRx = 26f
                    out.headRx = -20f
                    // Hands gripping handlebars
                    out.lShoulderRx = -68f; out.lShoulderRz = 14f; out.lElbowRx = -32f
                    out.rShoulderRx = -68f; out.rShoulderRz = -14f; out.rElbowRx = -32f
                    // Alternating circular pedaling motion
                    out.lHipRx = -56f - s * 28f; out.lKneeRx = 72f + c * 28f
                    out.rHipRx = -56f + s * 28f; out.rKneeRx = 72f - c * 28f
                }
                CharacterAnimState.MOTORCYCLE_RIDING -> {
                    // Sport-bike rider tuck leaning into turns
                    out.pelvisY = 0.04f
                    out.pelvisRz = -laneTilt * 22f
                    out.spineRx = 32f
                    out.headRx = -26f
                    out.lShoulderRx = -74f; out.lShoulderRz = 18f; out.lElbowRx = -38f
                    out.rShoulderRx = -74f; out.rShoulderRz = -18f; out.rElbowRx = -38f
                    out.lHipRx = -62f; out.lHipRz = 16f; out.lKneeRx = 86f
                    out.rHipRx = -62f; out.rHipRz = -16f; out.rKneeRx = 86f
                }
                CharacterAnimState.FLYING -> {
                    // Jetpack aerial posture with slight hover sway
                    val sway = sin(animTime * 4f)
                    out.pelvisY = sway * 0.03f
                    out.pelvisRx = 18f
                    out.pelvisRz = -laneTilt * 22f
                    out.spineRx = 14f
                    out.headRx = -22f
                    out.lShoulderRx = -18f; out.lShoulderRz = 28f; out.lElbowRx = -24f
                    out.rShoulderRx = -18f; out.rShoulderRz = -28f; out.rElbowRx = -24f
                    out.lHipRx = 14f + sway * 5f; out.lKneeRx = 22f
                    out.rHipRx = 8f - sway * 5f; out.rKneeRx = 16f
                }
                CharacterAnimState.SWIMMING -> {
                    // Temple Run-style freestyle river crawl: alternating overhead strokes + flutter kick!
                    val stroke = animTime * 8.2f
                    val kick = sin(animTime * 19.0f)
                    val lArm = sin(stroke)
                    val rArm = sin(stroke + PI.toFloat())
                    out.pelvisY = -0.34f + sin(animTime * 4.5f) * 0.035f
                    out.pelvisRx = 62f // buoyant horizontal swimming lean forward
                    out.pelvisRz = -laneTilt * 24f + cos(stroke) * 8f
                    out.spineRx = 8f
                    out.spineRy = cos(stroke) * 18f
                    out.headRx = -52f // keep face above Padma/Jula water line
                    out.headRy = -cos(stroke) * 10f
                    // Alternating freestyle arm reach & pull
                    out.lShoulderRx = -120f + lArm * 75f; out.lShoulderRz = 22f + maxOf(0f, lArm) * 18f; out.lElbowRx = -28f - maxOf(0f, -lArm) * 44f
                    out.rShoulderRx = -120f + rArm * 75f; out.rShoulderRz = -22f - maxOf(0f, rArm) * 18f; out.rElbowRx = -28f - maxOf(0f, -rArm) * 44f
                    // Rapid flutter kick
                    out.lHipRx = 12f + kick * 24f; out.lKneeRx = 16f + maxOf(0f, -kick) * 20f
                    out.rHipRx = 12f - kick * 24f; out.rKneeRx = 16f + maxOf(0f, kick) * 20f
                }
                CharacterAnimState.DRIVING -> {
                    // Seated driver posture gripping wheel/throttle/helm with natural steering lean
                    val sway = sin(animTime * 4.2f) * 2.0f
                    out.pelvisY = -0.22f
                    out.pelvisRz = -laneTilt * 10f
                    out.spineRx = 8f + sway * 0.4f
                    out.spineRy = -laneTilt * 16f
                    out.headRx = -6f
                    out.headRy = -laneTilt * 10f
                    // Hands gripping forward steering wheel / control lever
                    out.lShoulderRx = -70f + laneTilt * 14f; out.lShoulderRz = 16f; out.lElbowRx = -46f
                    out.rShoulderRx = -70f - laneTilt * 14f; out.rShoulderRz = -16f; out.rElbowRx = -46f
                    // Seated bent legs inside cab/boat cockpit
                    out.lHipRx = -80f; out.lHipRz = 8f; out.lKneeRx = 86f; out.lAnkleRx = -6f
                    out.rHipRx = -80f; out.rHipRz = -8f; out.rKneeRx = 86f; out.rAnkleRx = -6f
                }
            }
        }
    }
}
