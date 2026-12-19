package com.example.friendsfight.engine3d

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.game.EnemyArchetype
import com.example.friendsfight.game.Fighter
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders genuine 3D Extraterrestrial Alien fighters (Scout, Warrior, Brute, Assassin,
 * Commander, Overlord) with elongated crested craniums, glowing slanted eyes, segmented
 * exo-armor, plasma sternum cores, and energy forearm blades.
 */
class AlienCharacter3DRenderer(private val textures: TextureManager) {
    private val torsoMesh = MeshPrimitives.createSculptedTorso(isFemale = false, height = 0.54f)
    private val neckMesh = MeshPrimitives.createTaperedLimb(0.048f, 0.048f, 0.042f, 0.042f, 0.056f, 0.052f, 0.12f, upward = true)
    private val upperArmMesh = MeshPrimitives.createTaperedLimb(0.058f, 0.058f, 0.048f, 0.048f, 0.040f, 0.040f, 0.28f)
    private val forearmMesh = MeshPrimitives.createTaperedLimb(0.044f, 0.044f, 0.036f, 0.036f, 0.026f, 0.026f, 0.27f)
    private val thighMesh = MeshPrimitives.createTaperedLimb(0.086f, 0.090f, 0.072f, 0.076f, 0.054f, 0.058f, 0.42f)
    private val shinMesh = MeshPrimitives.createTaperedLimb(0.056f, 0.060f, 0.048f, 0.052f, 0.034f, 0.038f, 0.42f)
    private val sphere = MeshPrimitives.createUnitSphere(12, 16)
    private val cube = MeshPrimitives.createUnitCube()
    private val cone = MeshPrimitives.createConeMesh()
    private val cylinder = MeshPrimitives.createUnitCylinder(12)
    private val weaponRenderer = Weapon3DRenderer()

    fun drawAlien(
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
        animTime: Float = 0f,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f
    ) {
        val glow = fighter.glowColor
        val skin = fighter.skinTone
        val armor = fighter.primaryColor
        val darkArmor = fighter.secondaryColor
        val exoTex = textures.getAlienExoTexture(fighter)

        val isBrute = fighter.archetype == EnemyArchetype.ALIEN_BRUTE
        val isOverlord = fighter.archetype == EnemyArchetype.ALIEN_OVERLORD
        val isCommander = fighter.archetype == EnemyArchetype.ALIEN_COMMANDER
        val isAssassin = fighter.archetype == EnemyArchetype.ALIEN_ASSASSIN

        val buildW = fighter.bodyBuild.widthScale * if (isBrute) 1.15f else 1.0f
        val buildH = fighter.bodyBuild.heightScale

        // Contact shadow
        val hFactor = (1f - (worldY / 2.2f)).coerceIn(0.32f, 1f)
        stack.push()
        stack.translate(worldX, 0.008f, worldZ)
        stack.scale(0.46f * scale * buildW * hFactor, 0.005f, 0.36f * scale * buildW * hFactor)
        shader.setMaterial(0.02f, 0.02f, 0.05f, a = 0.50f * hFactor, roughness = 1f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        stack.push()
        stack.translate(worldX, worldY, worldZ)
        stack.rotate(yawDeg, 0f, 1f, 0f)
        stack.scale(scale * buildW, scale * buildH, scale * buildW)

        val hipBaseY = 0.88f + pose.pelvisY
        stack.translate(0f, hipBaseY, 0f)
        stack.rotateEulerZYX(pose.pelvisRx, pose.pelvisRy, pose.pelvisRz)

        // Exo-Pelvis & Armored Waist Belt
        shader.setMaterial(
            if (isHurtFlash) 1f else darkArmor.red,
            if (isHurtFlash) 0.3f else darkArmor.green,
            if (isHurtFlash) 0.3f else darkArmor.blue,
            roughness = 0.32f, metallic = 0.65f
        )
        stack.push()
        stack.scale(0.30f, 0.14f, 0.22f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Glowing waist belt core
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.15f, emissiveR = glow.red * 0.7f, emissiveG = glow.green * 0.7f, emissiveB = glow.blue * 0.7f)
        stack.push()
        stack.translate(0f, 0.05f, 0.105f)
        stack.scale(0.09f, 0.045f, 0.03f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Alien Legs (left & right)
        drawAlienLeg(shader, stack, vpMatrix, true, pose.lHipRx, pose.lHipRy, pose.lHipRz, pose.lKneeRx, pose.lAnkleRx, darkArmor, armor, glow)
        drawAlienLeg(shader, stack, vpMatrix, false, pose.rHipRx, pose.rHipRy, pose.rHipRz, pose.rKneeRx, pose.rAnkleRx, darkArmor, armor, glow)

        // Spine & Chitin Exo-Torso
        stack.push()
        stack.translate(0f, 0.04f, 0f)
        stack.rotateEulerZYX(pose.spineRx, pose.spineRy, pose.spineRz)

        shader.setMaterial(
            if (isHurtFlash) 1f else 1f,
            if (isHurtFlash) 0.4f else 1f,
            if (isHurtFlash) 0.4f else 1f,
            roughness = 0.28f, metallic = 0.58f,
            textureId = exoTex
        )
        torsoMesh.draw(shader, stack, vpMatrix)

        // Glowing Plasma Sternum Core
        val pulse = 0.85f + 0.25f * sin(animTime * 6f)
        shader.setMaterial(
            glow.red, glow.green, glow.blue,
            roughness = 0.1f,
            emissiveR = glow.red * pulse, emissiveG = glow.green * pulse, emissiveB = glow.blue * pulse
        )
        stack.push()
        stack.translate(0f, 0.34f, 0.132f)
        stack.scale(0.068f, 0.068f, 0.034f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Dorsal spinal energy nodes on back
        for (i in 0..2) {
            stack.push()
            stack.translate(0f, 0.18f + i * 0.11f, -0.125f)
            stack.rotate(-120f, 1f, 0f, 0f)
            stack.scale(0.055f, 0.10f, 0.055f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Elongated Alien Neck & Head
        stack.push()
        stack.translate(0f, 0.51f, 0f)
        shader.setMaterial(skin.red, skin.green, skin.blue, roughness = 0.38f, metallic = 0.25f)
        neckMesh.draw(shader, stack, vpMatrix)

        stack.translate(0f, 0.085f, 0f)
        stack.rotateEulerZYX(pose.headRx, pose.headRy, pose.headRz)

        // Sculpted Alien Cranium (swept back occipital dome + narrower jaw)
        shader.setMaterial(
            if (isHurtFlash) 1f else skin.red,
            if (isHurtFlash) 0.4f else skin.green,
            if (isHurtFlash) 0.4f else skin.blue,
            roughness = 0.34f, metallic = 0.32f
        )
        stack.push()
        stack.translate(0f, 0.12f, -0.02f)
        stack.rotate(-18f, 1f, 0f, 0f)
        stack.scale(0.105f, 0.145f, 0.155f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Lower alien jaw / mandible plate
        shader.setMaterial(darkArmor.red, darkArmor.green, darkArmor.blue, roughness = 0.30f, metallic = 0.65f)
        stack.push()
        stack.translate(0f, 0.045f, 0.038f)
        stack.scale(0.072f, 0.055f, 0.095f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Glowing slanted Alien Eyes (quad eyes for Overlord/Brute!)
        shader.setMaterial(
            glow.red, glow.green, glow.blue,
            roughness = 0.08f,
            emissiveR = glow.red * 1.2f, emissiveG = glow.green * 1.2f, emissiveB = glow.blue * 1.2f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            stack.push()
            stack.translate(side * 0.042f, 0.125f, 0.108f)
            stack.rotate(side * -24f, 0f, 0f, 1f)
            stack.scale(0.032f, 0.015f, 0.018f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()

            if (isOverlord || isBrute) {
                stack.push()
                stack.translate(side * 0.052f, 0.155f, 0.098f)
                stack.rotate(side * -18f, 0f, 0f, 1f)
                stack.scale(0.020f, 0.010f, 0.014f)
                sphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // Cranial Crest / Horns / Overlord Crown
        shader.setMaterial(armor.red, armor.green, armor.blue, roughness = 0.24f, metallic = 0.78f)
        when {
            isOverlord || isCommander -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    stack.push()
                    stack.translate(side * 0.068f, 0.22f, -0.02f)
                    stack.rotate(side * -28f, 0f, 0f, 1f)
                    stack.rotate(-22f, 1f, 0f, 0f)
                    stack.scale(0.045f, 0.18f, 0.045f)
                    cone.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
                // Central crown spike
                stack.push()
                stack.translate(0f, 0.25f, 0.02f)
                stack.scale(0.05f, 0.15f, 0.05f)
                cone.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            isAssassin -> {
                stack.push()
                stack.translate(0f, 0.21f, -0.06f)
                stack.rotate(-38f, 1f, 0f, 0f)
                stack.scale(0.045f, 0.22f, 0.09f)
                cone.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            else -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    stack.push()
                    stack.translate(side * 0.055f, 0.20f, -0.04f)
                    stack.rotate(side * -18f, 0f, 0f, 1f)
                    stack.rotate(-30f, 1f, 0f, 0f)
                    stack.scale(0.035f, 0.11f, 0.035f)
                    cone.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
            }
        }

        stack.pop() // end head

        // Alien Arms with Spiked Shoulder Pauldrons & Energy Blades
        val shoulderX = if (isBrute) 0.26f else 0.22f
        drawAlienArm(shader, stack, vpMatrix, true, shoulderX, 0.47f, pose.lShoulderRx, pose.lShoulderRy, pose.lShoulderRz, pose.lElbowRx, armor, darkArmor, skin, glow, isAssassin || isOverlord)
        drawAlienArm(
            shader, stack, vpMatrix, false, -shoulderX, 0.47f, pose.rShoulderRx, pose.rShoulderRy, pose.rShoulderRz, pose.rElbowRx,
            armor, darkArmor, skin, glow, isAssassin || isOverlord,
            weaponId = fighter.equippedWeaponId, weaponLevel = fighter.equippedWeaponLevel, animTime = animTime,
            isSwinging = fighter.state != com.example.friendsfight.game.FighterState.IDLE &&
                fighter.state != com.example.friendsfight.game.FighterState.WALKING &&
                fighter.state != com.example.friendsfight.game.FighterState.BLOCKING &&
                fighter.state != com.example.friendsfight.game.FighterState.KO &&
                fighter.state != com.example.friendsfight.game.FighterState.VICTORY,
            attackStateName = attackStateName,
            actionProgress = actionProgress
        )

        stack.pop() // end spine

        // Orbiting plasma drones for Commander / Overlord bosses
        if (isCommander || isOverlord) {
            for (d in 0..1) {
                val ang = animTime * 3.2f + d * Math.PI.toFloat()
                val dx = cos(ang) * 0.65f
                val dz = sin(ang) * 0.55f
                val dy = 0.55f + sin(animTime * 5f + d) * 0.08f
                shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.1f, emissiveR = glow.red, emissiveG = glow.green, emissiveB = glow.blue)
                stack.push()
                stack.translate(dx, dy, dz)
                stack.scale(0.09f, 0.09f, 0.09f)
                sphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // Boss ground energy ring
        if (fighter.isBoss) {
            val ringPulse = 1.0f + 0.10f * sin(animTime * 5.5f)
            stack.push()
            stack.translate(0f, -hipBaseY + 0.02f, 0f)
            stack.scale(0.92f * ringPulse, 0.02f, 0.92f * ringPulse)
            shader.setMaterial(glow.red, glow.green, glow.blue, a = 0.58f, roughness = 0.1f, emissiveR = glow.red * 0.8f, emissiveG = glow.green * 0.8f, emissiveB = glow.blue * 0.8f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        stack.pop() // end root
    }

    private fun drawAlienArm(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        isLeft: Boolean, shoulderX: Float, shoulderY: Float,
        rx: Float, ry: Float, rz: Float, elbowRx: Float,
        armor: Color, darkArmor: Color, skin: Color, glow: Color,
        hasEnergyBlade: Boolean,
        weaponId: String? = null,
        weaponLevel: Int = 0,
        animTime: Float = 0f,
        isSwinging: Boolean = false,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f
    ) {
        val sideSign = if (isLeft) 1f else -1f
        stack.push()
        stack.translate(shoulderX, shoulderY, 0f)
        stack.rotateEulerZYX(rx, ry, rz)

        // Spiked shoulder pauldron
        shader.setMaterial(armor.red, armor.green, armor.blue, roughness = 0.25f, metallic = 0.78f)
        stack.push()
        stack.translate(sideSign * 0.04f, 0.02f, 0f)
        stack.scale(0.15f, 0.09f, 0.16f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.push()
        stack.translate(sideSign * 0.08f, 0.08f, 0f)
        stack.rotate(sideSign * -32f, 0f, 0f, 1f)
        stack.scale(0.055f, 0.12f, 0.055f)
        cone.draw(shader, stack, vpMatrix)
        stack.pop()

        shader.setMaterial(skin.red, skin.green, skin.blue, roughness = 0.36f)
        upperArmMesh.draw(shader, stack, vpMatrix)

        // Forearm gauntlet + glowing energy blade
        stack.translate(0f, -0.27f, 0f)
        stack.rotateEulerZYX(elbowRx, 0f, 0f)
        shader.setMaterial(darkArmor.red, darkArmor.green, darkArmor.blue, roughness = 0.26f, metallic = 0.72f)
        forearmMesh.draw(shader, stack, vpMatrix)

        if (hasEnergyBlade) {
            shader.setMaterial(glow.red, glow.green, glow.blue, a = 0.88f, roughness = 0.1f, emissiveR = glow.red, emissiveG = glow.green, emissiveB = glow.blue)
            stack.push()
            stack.translate(sideSign * 0.042f, -0.18f, 0.05f)
            stack.rotate(-14f, 1f, 0f, 0f)
            stack.scale(0.016f, 0.26f, 0.055f)
            cube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Clawed alien hand
        stack.translate(0f, -0.26f, 0f)
        shader.setMaterial(skin.red, skin.green, skin.blue, roughness = 0.36f)
        stack.push()
        stack.scale(0.055f, 0.07f, 0.048f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.2f, emissiveR = glow.red * 0.5f, emissiveG = glow.green * 0.5f, emissiveB = glow.blue * 0.5f)
        for (c in -1..1) {
            stack.push()
            stack.translate(c * 0.018f, -0.06f, 0.02f)
            stack.rotate(180f, 1f, 0f, 0f)
            stack.scale(0.014f, 0.055f, 0.014f)
            cone.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        if (!isLeft && !weaponId.isNullOrBlank()) {
            weaponRenderer.drawEquippedWeapon(
                shader, stack, vpMatrix, weaponId, weaponLevel,
                animTime, isSwinging, attackStateName, actionProgress
            )
        }

        stack.pop()
    }

    private fun drawAlienLeg(
        shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray,
        isLeft: Boolean, hipRx: Float, hipRy: Float, hipRz: Float, kneeRx: Float, ankleRx: Float,
        darkArmor: Color, armor: Color, glow: Color
    ) {
        val hipX = if (isLeft) 0.105f else -0.105f
        stack.push()
        stack.translate(hipX, -0.02f, 0f)
        stack.rotateEulerZYX(hipRx, hipRy, hipRz)

        shader.setMaterial(darkArmor.red, darkArmor.green, darkArmor.blue, roughness = 0.30f, metallic = 0.68f)
        thighMesh.draw(shader, stack, vpMatrix)

        // Glowing knee guard
        stack.translate(0f, -0.41f, 0f)
        stack.rotateEulerZYX(kneeRx, 0f, 0f)
        shader.setMaterial(glow.red, glow.green, glow.blue, roughness = 0.18f, emissiveR = glow.red * 0.5f, emissiveG = glow.green * 0.5f, emissiveB = glow.blue * 0.5f)
        stack.push()
        stack.translate(0f, 0f, 0.052f)
        stack.scale(0.055f, 0.055f, 0.03f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        shader.setMaterial(armor.red, armor.green, armor.blue, roughness = 0.28f, metallic = 0.72f)
        shinMesh.draw(shader, stack, vpMatrix)

        // Armored Alien Boot with front talon spur
        stack.translate(0f, -0.41f, 0f)
        stack.rotateEulerZYX(ankleRx, 0f, 0f)
        shader.setMaterial(darkArmor.red, darkArmor.green, darkArmor.blue, roughness = 0.28f, metallic = 0.75f)
        stack.push()
        stack.translate(0f, -0.025f, 0.045f)
        stack.scale(0.095f, 0.07f, 0.22f)
        cube.draw(shader, stack, vpMatrix)
        stack.pop()

        stack.pop()
    }

    fun release() {
        torsoMesh.release()
        neckMesh.release()
        upperArmMesh.release()
        forearmMesh.release()
        thighMesh.release()
        shinMesh.release()
        sphere.release()
        cube.release()
        cone.release()
        cylinder.release()
        weaponRenderer.release()
    }
}
