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
    KICKING,
    BLOCKING,
    HURT,
    FALLING,
    VICTORY,
    DEFEAT,
    BICYCLE_RIDING,
    MOTORCYCLE_RIDING,
    FLYING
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
            CharacterAnimState.KICKING,
            CharacterAnimState.HURT -> 26f
            CharacterAnimState.JUMPING,
            CharacterAnimState.SLIDING,
            CharacterAnimState.BLOCKING -> 20f
            else -> 14f
        }
        val alpha = 1f - kotlin.math.exp(-blendSpeed * dt.coerceIn(0.001f, 0.05f))
        currentPose.lerpTo(targetPose, alpha)
        return currentPose
    }

    companion object {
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
                    // Snap jab/cross with hip & shoulder rotation
                    val snap = sin(actionProgress * PI.toFloat())
                    out.pelvisY = -0.04f
                    out.pelvisRy = -18f + snap * 32f
                    out.spineRx = 12f * snap
                    out.spineRy = 34f * snap
                    out.headRy = -22f * snap
                    // Lead right/left arm extension
                    out.rShoulderRx = -20f - snap * 76f; out.rShoulderRz = -6f; out.rElbowRx = -96f * (1f - snap) - 8f
                    out.lShoulderRx = -52f; out.lShoulderRz = 16f; out.lElbowRx = -105f
                    out.lHipRx = -24f; out.lKneeRx = 32f
                    out.rHipRx = 18f; out.rKneeRx = 22f
                }
                CharacterAnimState.STRONG_PUNCH -> {
                    // Heavy haymaker / Fardin signature power strike
                    val windup = (actionProgress * 2.2f).coerceIn(0f, 1f)
                    val strike = sin(actionProgress * PI.toFloat())
                    val fardinBoost = if (isFardin) 1.15f else 1.0f
                    out.pelvisY = -0.08f * strike
                    out.pelvisRy = -35f + strike * 68f
                    out.spineRx = 20f * strike * fardinBoost
                    out.spineRy = 48f * strike
                    out.headRy = -32f * strike
                    out.rShoulderRx = -96f * strike - 12f * (1f - windup)
                    out.rShoulderRy = -14f * strike
                    out.rShoulderRz = -22f * (1f - strike)
                    out.rElbowRx = -18f - 70f * (1f - strike)
                    out.lShoulderRx = -48f; out.lShoulderRz = 22f; out.lElbowRx = -110f
                    out.lHipRx = -32f; out.lKneeRx = 44f
                    out.rHipRx = 24f; out.rKneeRx = 26f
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
            }
        }
    }
}
