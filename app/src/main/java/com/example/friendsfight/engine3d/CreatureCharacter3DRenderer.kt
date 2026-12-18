package com.example.friendsfight.engine3d

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.game.EnemyArchetype
import com.example.friendsfight.game.Fighter
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders genuine 3D fantasy creatures and monsters with creature-specific anatomy:
 * - Four-legged predator (quadruped skeleton, jaw, fangs, tail)
 * - Flying creature & Final Dragon Boss (hovering, articulated flapping wings, horns, tail)
 * - Reptilian drake (snout, teeth, dorsal scutes, tail)
 * - Armored Beast, Mutated Monster, Shadow Creature, Fire Monster, Ice Monster
 */
class CreatureCharacter3DRenderer(private val textures: TextureManager) {
    private val sphere = MeshPrimitives.createUnitSphere(12, 16)
    private val cube = MeshPrimitives.createUnitCube()
    private val cone = MeshPrimitives.createConeMesh()
    private val cylinder = MeshPrimitives.createUnitCylinder(12)
    private val torsoMesh = MeshPrimitives.createSculptedTorso(isFemale = false, height = 0.56f)
    private val limbThick = MeshPrimitives.createTaperedLimb(0.085f, 0.088f, 0.068f, 0.072f, 0.052f, 0.054f, 0.36f)

    fun drawCreature(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        fighter: Fighter,
        pose: SkeletalPose3D,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        yawDeg: Float,
        scale: Float,
        isHurtFlash: Boolean = false,
        animTime: Float = 0f
    ) {
        val hideTex = textures.getCreatureHideTexture(fighter)
        val arch = fighter.archetype
        val base = fighter.primaryColor
        val dark = fighter.secondaryColor
        val glow = fighter.glowColor

        val hoverY = when (arch) {
            EnemyArchetype.CREATURE_FLYING -> 0.32f + sin(animTime * 4.5f) * 0.12f
            EnemyArchetype.CREATURE_FINAL_BOSS -> 0.14f + sin(animTime * 3.5f) * 0.06f
            EnemyArchetype.CREATURE_SHADOW -> 0.08f + sin(animTime * 5f) * 0.05f
            else -> 0f
        }

        // Ground contact shadow
        val hFactor = (1f - ((worldY + hoverY) / 2.6f)).coerceIn(0.28f, 1f)
        stack.push()
        stack.translate(worldX, 0.008f, worldZ)
        val shadowR = 0.58f * scale * fighter.bodyBuild.widthScale * hFactor
        stack.scale(shadowR, 0.005f, shadowR * 0.85f)
        shader.setMaterial(0.02f, 0.02f, 0.03f, a = 0.52f * hFactor, roughness = 1f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        stack.push()
        stack.translate(worldX, worldY + hoverY, worldZ)
        stack.rotate(yawDeg, 0f, 1f, 0f)
        stack.scale(
            scale * fighter.bodyBuild.widthScale,
            scale * fighter.bodyBuild.heightScale,
            scale * fighter.bodyBuild.widthScale
        )

        when (arch) {
            EnemyArchetype.CREATURE_QUADRUPED -> drawQuadrupedBeast(shader, stack, vpMatrix, pose, base, dark, glow, hideTex, isHurtFlash, animTime)
            else -> drawBipedalOrWingedMonster(shader, stack, vpMatrix, fighter, pose, base, dark, glow, hideTex, isHurtFlash, animTime)
        }

        // Boss ground aura ring
        if (fighter.isBoss) {
            val pulse = 1.0f + 0.10f * sin(animTime * 5f)
            stack.push()
            stack.translate(0f, -hoverY + 0.02f, 0f)
            stack.scale(1.05f * pulse, 0.02f, 1.05f * pulse)
            shader.setMaterial(
                glow.red, glow.green, glow.blue,
                a = 0.58f, roughness = 0.15f,
                emissiveR = glow.red * 0.85f, emissiveG = glow.green * 0.85f, emissiveB = glow.blue * 0.85f
            )
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        stack.pop()
    }

    private fun drawQuadrupedBeast(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        pose: SkeletalPose3D, base: Color, dark: Color, glow: Color, hideTex: Int,
        isHurtFlash: Boolean, animTime: Float
    ) {
        val bob = sin(animTime * 8f) * 0.03f
        val lungePitch = (pose.spineRx * 0.45f) + (pose.rShoulderRx * 0.25f)
        stack.push()
        stack.translate(0f, 0.62f + pose.pelvisY * 0.5f + bob, 0f)
        stack.rotate(lungePitch, 1f, 0f, 0f)

        // Horizontal muscular predator torso
        shader.setMaterial(
            if (isHurtFlash) 1f else base.red,
            if (isHurtFlash) 0.35f else base.green,
            if (isHurtFlash) 0.35f else base.blue,
            roughness = 0.65f, textureId = hideTex
        )
        stack.push()
        stack.scale(0.26f, 0.24f, 0.56f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Dorsal spiked fur ridge
        shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.72f)
        for (i in -2..2) {
            stack.push()
            stack.translate(0f, 0.22f, i * 0.14f)
            stack.rotate(-25f, 1f, 0f, 0f)
            stack.scale(0.055f, 0.13f, 0.055f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Predator Head + Snout + Fangs + Ears
        stack.push()
        stack.translate(0f, 0.16f, 0.48f)
        stack.rotateEulerZYX(pose.headRx * 0.6f, pose.headRy * 0.5f, 0f)
        shader.setMaterial(base.red, base.green, base.blue, roughness = 0.55f, textureId = hideTex)
        stack.push()
        stack.scale(0.16f, 0.15f, 0.18f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        // Elongated wolf/panther snout
        stack.push()
        stack.translate(0f, -0.02f, 0.16f)
        stack.scale(0.10f, 0.085f, 0.16f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        // White fangs
        shader.setMaterial(0.95f, 0.95f, 0.92f, roughness = 0.2f)
        for (sx in floatArrayOf(-0.045f, 0.045f)) {
            stack.push()
            stack.translate(sx, -0.065f, 0.24f)
            stack.rotate(180f, 1f, 0f, 0f)
            stack.scale(0.018f, 0.055f, 0.018f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        // Pointed ears & glowing eyes
        shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.65f)
        for (sx in floatArrayOf(-0.09f, 0.09f)) {
            stack.push()
            stack.translate(sx, 0.14f, -0.02f)
            stack.scale(0.042f, 0.12f, 0.042f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.1f, emissiveR = glow.red, emissiveG = glow.green, emissiveB = glow.blue)
        for (sx in floatArrayOf(-0.058f, 0.058f)) {
            stack.push()
            stack.translate(sx, 0.045f, 0.135f)
            stack.scale(0.026f, 0.018f, 0.02f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.pop() // end head

        // 4 Articulated Legs
        val legAngles = arrayOf(
            floatArrayOf(-0.18f, 0.30f, pose.lShoulderRx * 0.7f),
            floatArrayOf(0.18f, 0.30f, pose.rShoulderRx * 0.7f),
            floatArrayOf(-0.18f, -0.32f, pose.lHipRx * 0.7f),
            floatArrayOf(0.18f, -0.32f, pose.rHipRx * 0.7f)
        )
        for (leg in legAngles) {
            stack.push()
            stack.translate(leg[0], -0.08f, leg[1])
            stack.rotate(leg[2], 1f, 0f, 0f)
            shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.6f)
            limbThick.draw(shader, stack, vpMatrix)
            // Paw with claws
            stack.translate(0f, -0.38f, 0.04f)
            shader.setMaterial(glow.red * 0.7f, glow.green * 0.7f, glow.blue * 0.7f, roughness = 0.3f)
            stack.scale(0.075f, 0.055f, 0.11f)
            cube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Whipping tail
        val tailWag = sin(animTime * 10f) * 28f
        stack.push()
        stack.translate(0f, 0.05f, -0.50f)
        stack.rotate(tailWag, 0f, 1f, 0f)
        stack.rotate(-42f, 1f, 0f, 0f)
        shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.65f)
        stack.scale(0.065f, 0.48f, 0.065f)
        cone.draw(shader, stack, vpMatrix)
        stack.pop()

        stack.pop()
    }

    private fun drawBipedalOrWingedMonster(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        fighter: Fighter, pose: SkeletalPose3D,
        base: Color, dark: Color, glow: Color, hideTex: Int,
        isHurtFlash: Boolean, animTime: Float
    ) {
        val arch = fighter.archetype
        val isWinged = arch == EnemyArchetype.CREATURE_FLYING || arch == EnemyArchetype.CREATURE_FINAL_BOSS
        val isReptilian = arch == EnemyArchetype.CREATURE_REPTILIAN || arch == EnemyArchetype.CREATURE_FINAL_BOSS
        val isArmored = arch == EnemyArchetype.CREATURE_ARMORED_BEAST
        val isMutant = arch == EnemyArchetype.CREATURE_MUTATED_MONSTER
        val isElemental = arch == EnemyArchetype.CREATURE_FIRE || arch == EnemyArchetype.CREATURE_ICE || arch == EnemyArchetype.CREATURE_SHADOW

        val hipBaseY = 0.82f + pose.pelvisY
        stack.translate(0f, hipBaseY, 0f)
        stack.rotateEulerZYX(pose.pelvisRx, pose.pelvisRy, pose.pelvisRz)

        // Pelvis
        shader.setMaterial(
            if (isHurtFlash) 1f else dark.red,
            if (isHurtFlash) 0.3f else dark.green,
            if (isHurtFlash) 0.3f else dark.blue,
            roughness = 0.55f, textureId = hideTex
        )
        stack.push()
        stack.scale(0.32f, 0.16f, 0.25f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Reptilian / Dragon Tail
        if (isReptilian || isWinged || isArmored) {
            val tailSwing = sin(animTime * 6f) * 18f
            stack.push()
            stack.translate(0f, -0.02f, -0.18f)
            stack.rotate(tailSwing, 0f, 1f, 0f)
            stack.rotate(-108f, 1f, 0f, 0f)
            shader.setMaterial(base.red, base.green, base.blue, roughness = 0.5f, textureId = hideTex)
            stack.scale(0.14f, 0.78f, 0.14f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Creature Legs
        drawMonsterLeg(shader, stack, vpMatrix, true, pose.lHipRx, pose.lHipRy, pose.lHipRz, pose.lKneeRx, base, dark, glow)
        drawMonsterLeg(shader, stack, vpMatrix, false, pose.rHipRx, pose.rHipRy, pose.rHipRz, pose.rKneeRx, base, dark, glow)

        // Spine & Creature Torso
        stack.push()
        stack.translate(0f, 0.04f, 0f)
        stack.rotateEulerZYX(pose.spineRx + 10f, pose.spineRy, pose.spineRz)

        shader.setMaterial(
            if (isHurtFlash) 1f else 1f,
            if (isHurtFlash) 0.4f else 1f,
            if (isHurtFlash) 0.4f else 1f,
            roughness = if (arch == EnemyArchetype.CREATURE_ICE) 0.16f else 0.55f,
            metallic = if (isArmored) 0.55f else 0.15f,
            textureId = hideTex
        )
        stack.push()
        stack.scale(1.18f, 1.05f, 1.24f)
        torsoMesh.draw(shader, stack, vpMatrix)
        stack.pop()

        // Elemental / Mutant Chest Core & Carapace Back Spikes
        val pulse = 0.85f + 0.25f * sin(animTime * 7f)
        if (isElemental || isMutant || arch == EnemyArchetype.CREATURE_FINAL_BOSS) {
            shader.setMaterial(
                glow.red, glow.green, glow.blue,
                roughness = 0.1f,
                emissiveR = glow.red * pulse, emissiveG = glow.green * pulse, emissiveB = glow.blue * pulse
            )
            stack.push()
            stack.translate(0f, 0.34f, 0.16f)
            stack.scale(0.095f, 0.095f, 0.045f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Back spikes / ice crystals / armored shell plates
        for (i in 0..2) {
            val spikeColor = if (arch == EnemyArchetype.CREATURE_ICE || arch == EnemyArchetype.CREATURE_FIRE) glow else dark
            shader.setMaterial(
                spikeColor.red, spikeColor.green, spikeColor.blue,
                roughness = if (arch == EnemyArchetype.CREATURE_ICE) 0.12f else 0.45f,
                emissiveR = if (isElemental) glow.red * 0.45f else 0f,
                emissiveG = if (isElemental) glow.green * 0.45f else 0f,
                emissiveB = if (isElemental) glow.blue * 0.45f else 0f
            )
            stack.push()
            stack.translate(0f, 0.18f + i * 0.12f, -0.18f)
            stack.rotate(-118f, 1f, 0f, 0f)
            stack.scale(0.09f, if (isArmored) 0.22f else 0.18f, 0.09f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Flapping Articulated Wings for Flying Wyvern & Level 300 Final Dragon Boss!
        if (isWinged) {
            val flap = sin(animTime * 7.5f) * 26f
            for (side in floatArrayOf(-1f, 1f)) {
                stack.push()
                stack.translate(side * 0.18f, 0.42f, -0.14f)
                stack.rotate(side * (24f + flap), 0f, 0f, 1f)
                stack.rotate(-18f, 0f, 1f, 0f)
                // Wing bone strut
                shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.5f)
                stack.push()
                stack.translate(side * 0.36f, 0.18f, -0.04f)
                stack.rotate(side * -70f, 0f, 0f, 1f)
                stack.scale(0.045f, 0.72f, 0.045f)
                cylinder.draw(shader, stack, vpMatrix)
                stack.pop()
                // Wing membrane
                shader.setMaterial(
                    glow.red * 0.72f, glow.green * 0.72f, glow.blue * 0.72f,
                    a = 0.84f, roughness = 0.35f,
                    emissiveR = glow.red * 0.22f, emissiveG = glow.green * 0.22f, emissiveB = glow.blue * 0.22f
                )
                stack.push()
                stack.translate(side * 0.44f, 0.02f, -0.06f)
                stack.scale(0.76f, 0.42f, 0.025f)
                cube.draw(shader, stack, vpMatrix)
                stack.pop()
                stack.pop()
            }
        }

        // Creature Neck & Snouted Horned Head
        stack.push()
        stack.translate(0f, 0.54f, 0.04f)
        stack.rotateEulerZYX(pose.headRx, pose.headRy, pose.headRz)

        shader.setMaterial(
            if (isHurtFlash) 1f else base.red,
            if (isHurtFlash) 0.4f else base.green,
            if (isHurtFlash) 0.4f else base.blue,
            roughness = 0.48f, textureId = hideTex
        )
        stack.push()
        stack.translate(0f, 0.09f, 0.02f)
        stack.scale(0.14f, 0.13f, 0.17f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Reptilian / Monster Jaw & Fangs
        stack.push()
        stack.translate(0f, 0.05f, 0.16f)
        stack.scale(0.095f, 0.075f, 0.15f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        shader.setMaterial(0.96f, 0.94f, 0.88f, roughness = 0.25f)
        for (sx in floatArrayOf(-0.042f, 0.042f)) {
            stack.push()
            stack.translate(sx, 0.01f, 0.24f)
            stack.rotate(180f, 1f, 0f, 0f)
            stack.scale(0.018f, 0.055f, 0.018f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Glowing Monster Eyes
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.08f, emissiveR = glow.red * 1.2f, emissiveG = glow.green * 1.2f, emissiveB = glow.blue * 1.2f)
        for (sx in floatArrayOf(-0.056f, 0.056f)) {
            stack.push()
            stack.translate(sx, 0.12f, 0.15f)
            stack.scale(0.028f, 0.020f, 0.022f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Monster Horns (massive twin horns on Final Boss & Armored Beast)
        shader.setMaterial(
            if (arch == EnemyArchetype.CREATURE_FINAL_BOSS) 0.98f else dark.red,
            if (arch == EnemyArchetype.CREATURE_FINAL_BOSS) 0.80f else dark.green,
            if (arch == EnemyArchetype.CREATURE_FINAL_BOSS) 0.16f else dark.blue,
            roughness = 0.25f, metallic = 0.55f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            stack.push()
            stack.translate(side * 0.09f, 0.20f, -0.02f)
            stack.rotate(side * -34f, 0f, 0f, 1f)
            stack.rotate(-18f, 1f, 0f, 0f)
            stack.scale(0.048f, if (arch == EnemyArchetype.CREATURE_FINAL_BOSS) 0.24f else 0.16f, 0.048f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        stack.pop() // end head

        // Creature Muscular Clawed Arms (Mutated monster gets huge asymmetric right claw!)
        val rBulk = if (isMutant) 1.38f else 1.05f
        drawMonsterArm(shader, stack, vpMatrix, true, 0.25f, 0.48f, pose.lShoulderRx, pose.lShoulderRy, pose.lShoulderRz, pose.lElbowRx, 1.0f, base, dark, glow)
        drawMonsterArm(shader, stack, vpMatrix, false, -0.25f, 0.48f, pose.rShoulderRx, pose.rShoulderRy, pose.rShoulderRz, pose.rElbowRx, rBulk, base, dark, glow)

        stack.pop() // end spine
    }

    private fun drawMonsterArm(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        isLeft: Boolean, shoulderX: Float, shoulderY: Float,
        rx: Float, ry: Float, rz: Float, elbowRx: Float, bulk: Float,
        base: Color, dark: Color, glow: Color
    ) {
        stack.push()
        stack.translate(shoulderX, shoulderY, 0f)
        stack.rotateEulerZYX(rx, ry, rz)
        stack.scale(bulk, 1f, bulk)

        shader.setMaterial(base.red, base.green, base.blue, roughness = 0.52f)
        limbThick.draw(shader, stack, vpMatrix)

        stack.translate(0f, -0.30f, 0f)
        stack.rotateEulerZYX(elbowRx, 0f, 0f)
        shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.45f)
        limbThick.draw(shader, stack, vpMatrix)

        // Sharp beast claws
        stack.translate(0f, -0.34f, 0.03f)
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.22f, emissiveR = glow.red * 0.4f, emissiveG = glow.green * 0.4f, emissiveB = glow.blue * 0.4f)
        for (c in -1..1) {
            stack.push()
            stack.translate(c * 0.025f, -0.04f, 0.03f)
            stack.rotate(165f, 1f, 0f, 0f)
            stack.scale(0.018f, 0.085f, 0.018f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.pop()
    }

    private fun drawMonsterLeg(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        isLeft: Boolean, hipRx: Float, hipRy: Float, hipRz: Float, kneeRx: Float,
        base: Color, dark: Color, glow: Color
    ) {
        val hipX = if (isLeft) 0.12f else -0.12f
        stack.push()
        stack.translate(hipX, -0.02f, 0f)
        stack.rotateEulerZYX(hipRx, hipRy, hipRz)

        shader.setMaterial(base.red, base.green, base.blue, roughness = 0.55f)
        limbThick.draw(shader, stack, vpMatrix)

        stack.translate(0f, -0.35f, 0f)
        stack.rotateEulerZYX(kneeRx, 0f, 0f)
        shader.setMaterial(dark.red, dark.green, dark.blue, roughness = 0.55f)
        limbThick.draw(shader, stack, vpMatrix)

        // Taloned foot
        stack.translate(0f, -0.38f, 0.04f)
        shader.setMaterial(glow.red * 0.5f, glow.green * 0.5f, glow.blue * 0.5f, roughness = 0.35f)
        stack.scale(0.11f, 0.07f, 0.20f)
        cube.draw(shader, stack, vpMatrix)

        stack.pop()
    }

    fun release() {
        sphere.release()
        cube.release()
        cone.release()
        cylinder.release()
        torsoMesh.release()
        limbThick.release()
    }
}
