package com.example.friendsfight.engine3d

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.game.BodyBuild
import com.example.friendsfight.game.CharacterOutfit
import com.example.friendsfight.game.CustomizationCatalog
import com.example.friendsfight.game.EnemyArchetype
import com.example.friendsfight.game.Fighter

/**
 * Renders an articulated, photo-textured 3D human character using the 17-joint skeletal hierarchy.
 * All GPU meshes are constructed once per GL context and reused across frames with zero allocations.
 */
class HumanCharacter3DRenderer(private val textures: TextureManager) {
    private val headMale = MeshPrimitives.createSculptedHead(isFemale = false)
    private val headFemale = MeshPrimitives.createSculptedHead(isFemale = true)
    private val torsoMale = MeshPrimitives.createSculptedTorso(isFemale = false, height = 0.52f)
    private val torsoFemale = MeshPrimitives.createSculptedTorso(isFemale = true, height = 0.49f)
    private val collarMesh = MeshPrimitives.createJacketCollar()

    private val neckMesh = MeshPrimitives.createTaperedLimb(0.044f, 0.044f, 0.042f, 0.042f, 0.050f, 0.048f, 0.10f, upward = true)
    private val upperArmMesh = MeshPrimitives.createTaperedLimb(0.054f, 0.054f, 0.048f, 0.048f, 0.040f, 0.040f, 0.27f)
    private val forearmMesh = MeshPrimitives.createTaperedLimb(0.039f, 0.039f, 0.035f, 0.035f, 0.027f, 0.027f, 0.25f)
    private val handMesh = MeshPrimitives.createHand()

    private val thighFittedMesh = MeshPrimitives.createTaperedLimb(0.080f, 0.082f, 0.072f, 0.074f, 0.056f, 0.058f, 0.41f)
    private val shinFittedMesh = MeshPrimitives.createTaperedLimb(0.054f, 0.056f, 0.052f, 0.056f, 0.038f, 0.040f, 0.40f)

    // Wide-leg pleated trouser silhouette for Riya (Image 2)
    private val thighWideMesh = MeshPrimitives.createTaperedLimb(0.094f, 0.096f, 0.092f, 0.094f, 0.088f, 0.090f, 0.41f)
    private val shinWideMesh = MeshPrimitives.createTaperedLimb(0.088f, 0.090f, 0.090f, 0.092f, 0.088f, 0.090f, 0.40f)

    private val sneakerMesh = MeshPrimitives.createFootwear(isSandal = false)
    private val sandalMesh = MeshPrimitives.createFootwear(isSandal = true)

    private val sunglassesMesh = MeshPrimitives.createSunglasses()
    private val watchMesh = MeshPrimitives.createWatch()
    private val unitCube = MeshPrimitives.createUnitCube()
    private val unitSphere = MeshPrimitives.createUnitSphere(10, 14)
    private val weaponRenderer = Weapon3DRenderer()

    private val hairCache = HashMap<String, Mesh3D>()

    private fun getHairMesh(style: String): Mesh3D {
        return hairCache.getOrPut(style) { MeshPrimitives.createHairMesh(style) }
    }

    fun drawCharacter(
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
        showFardinAura: Boolean = false,
        animTime: Float = 0f,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f,
        outfit: CharacterOutfit? = null
    ) {
        val isFardin = fighter.id == "fardin"
        val isRiya = fighter.id == "riya"
        val isFemale = isRiya || fighter.id in FEMALE_IDS

        val skin = fighter.skinTone
        val top = fighter.shirtColor
        val pants = fighter.pantsColor
        val accent = fighter.accentColor
        val hair = fighter.hairColor
        val capItem = CustomizationCatalog.findById(outfit?.capId)
        val shoeItem = CustomizationCatalog.findById(outfit?.shoesId)
        val watchItem = CustomizationCatalog.findById(outfit?.watchId)
        val accItem = CustomizationCatalog.findById(outfit?.accessoryId)
        val suitItem = CustomizationCatalog.findById(outfit?.suitId)
        val suitStyle = suitItem?.suitStyle
        val hasCape = suitStyle?.hasCape == true
        val hasTechReactor = suitStyle?.hasChestReactor == true

        val faceTex = textures.getFaceTexture(fighter)
        val torsoTex = textures.getTorsoTexture(fighter)

        // Draw grounded soft contact shadow at worldY = 0
        drawContactShadow(shader, stack, vpMatrix, worldX, worldZ, worldY, scale)

        stack.push()
        stack.translate(worldX, worldY, worldZ)
        stack.rotate(yawDeg, 0f, 1f, 0f)
        val buildW = if (isFardin || isRiya) 1f else fighter.bodyBuild.widthScale
        val buildH = if (isFardin || isRiya) 1f else fighter.bodyBuild.heightScale
        stack.scale(scale * buildW, scale * buildH, scale * buildW)

        // Hip root height above feet (~0.85m anatomical leg length)
        val hipBaseY = 0.85f + pose.pelvisY
        stack.translate(0f, hipBaseY, 0f)
        stack.rotateEulerZYX(pose.pelvisRx, pose.pelvisRy, pose.pelvisRz)

        // --- PELVIS & BELT ---
        val pelvisR = if (isHurtFlash) 0.9f else pants.red
        val pelvisG = if (isHurtFlash) 0.2f else pants.green
        val pelvisB = if (isHurtFlash) 0.2f else pants.blue
        shader.setMaterial(pelvisR, pelvisG, pelvisB, roughness = 0.72f)
        stack.push()
        stack.scale(0.28f, 0.14f, 0.20f)
        unitSphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Belt / waistband (gold buckle for Riya, clean athletic band for others)
        stack.push()
        stack.translate(0f, 0.055f, 0f)
        shader.setMaterial(
            if (isRiya) 0.22f else accent.red * 0.8f,
            if (isRiya) 0.13f else accent.green * 0.8f,
            if (isRiya) 0.10f else accent.blue * 0.8f,
            roughness = 0.45f
        )
        stack.push()
        stack.scale(0.285f, 0.042f, 0.215f)
        unitCube.draw(shader, stack, vpMatrix)
        stack.pop()
        if (isRiya || isFardin) {
            shader.setMaterial(0.95f, 0.78f, 0.22f, roughness = 0.22f, metallic = 0.85f)
            stack.translate(0f, 0f, 0.112f)
            stack.scale(0.052f, 0.040f, 0.015f)
            unitCube.draw(shader, stack, vpMatrix)
        }
        stack.pop()

        // --- LEGS ---
        val thighMesh = if (isRiya) thighWideMesh else thighFittedMesh
        val shinMesh = if (isRiya) shinWideMesh else shinFittedMesh
        val footMesh = if (isRiya) sandalMesh else sneakerMesh

        drawLeg(
            shader, stack, vpMatrix,
            isLeft = true,
            hipRx = pose.lHipRx, hipRy = pose.lHipRy, hipRz = pose.lHipRz,
            kneeRx = pose.lKneeRx, ankleRx = pose.lAnkleRx,
            thighMesh = thighMesh, shinMesh = shinMesh, footMesh = footMesh,
            pantsColor = pants, isFardin = isFardin, isRiya = isRiya,
            customShoeColor = shoeItem?.let { Color(it.colorArgb) }
        )
        drawLeg(
            shader, stack, vpMatrix,
            isLeft = false,
            hipRx = pose.rHipRx, hipRy = pose.rHipRy, hipRz = pose.rHipRz,
            kneeRx = pose.rKneeRx, ankleRx = pose.rAnkleRx,
            thighMesh = thighMesh, shinMesh = shinMesh, footMesh = footMesh,
            pantsColor = pants, isFardin = isFardin, isRiya = isRiya,
            customShoeColor = shoeItem?.let { Color(it.colorArgb) }
        )

        // --- SPINE / TORSO / HEAD / ARMS ---
        stack.push()
        stack.translate(0f, 0.04f, 0f)
        stack.rotateEulerZYX(pose.spineRx, pose.spineRy, pose.spineRz)

        // Torso with photo/custom clothing texture OR sleek Superhero-Inspired Suit armor tint!
        val emissiveGlow = if (showFardinAura && isFardin) 0.10f else 0f
        if (suitItem != null) {
            shader.setMaterial(
                r = if (isHurtFlash) 1.0f else top.red,
                g = if (isHurtFlash) 0.45f else top.green,
                b = if (isHurtFlash) 0.45f else top.blue,
                roughness = if (hasTechReactor) 0.22f else 0.42f,
                metallic = if (hasTechReactor) 0.85f else 0.20f,
                emissiveR = if (hasTechReactor) 0.12f else emissiveGlow
            )
        } else {
            shader.setMaterial(
                r = if (isHurtFlash) 1.0f else 1.0f,
                g = if (isHurtFlash) 0.45f else 1.0f,
                b = if (isHurtFlash) 0.45f else 1.0f,
                roughness = 0.68f,
                emissiveR = emissiveGlow,
                emissiveG = emissiveGlow * 0.75f,
                textureId = torsoTex
            )
        }
        val torsoMesh = if (isFemale) torsoFemale else torsoMale
        torsoMesh.draw(shader, stack, vpMatrix)

        // Original 3D suit accessories driven by SuitStyle3D (cape, reactor, shield, pauldrons, ring aura!)
        if (suitItem != null && suitStyle != null) {
            if (hasCape) {
                val capeCol = Color(suitStyle.capeHex)
                val flap = kotlin.math.sin(animTime * 6.5f) * 8f
                stack.push()
                stack.translate(0f, 0.44f, -0.14f)
                stack.rotate(14f + flap, 1f, 0f, 0f)
                shader.setMaterial(capeCol.red, capeCol.green, capeCol.blue, roughness = 0.68f)
                stack.scale(0.38f, 0.76f, 0.032f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            if (suitStyle.hasBackShield) {
                // Round sculpted tactical shield strapped cleanly across upper back
                stack.push()
                stack.translate(0f, 0.30f, -0.17f)
                shader.setMaterial(accent.red, accent.green, accent.blue, roughness = 0.22f, metallic = 0.85f)
                stack.push(); stack.scale(0.28f, 0.28f, 0.045f); unitSphere.draw(shader, stack, vpMatrix); stack.pop()
                shader.setMaterial(0.95f, 0.95f, 0.98f, roughness = 0.2f, metallic = 0.85f)
                stack.push(); stack.translate(0f, 0f, -0.015f); stack.scale(0.18f, 0.18f, 0.04f); unitSphere.draw(shader, stack, vpMatrix); stack.pop()
                stack.pop()
            }
            if (suitStyle.hasPauldrons) {
                shader.setMaterial(accent.red, accent.green, accent.blue, roughness = if (suitStyle.isMetallicArmor) 0.22f else 0.42f, metallic = if (suitStyle.isMetallicArmor) 0.88f else 0.35f)
                for (sx in floatArrayOf(-0.21f, 0.21f)) {
                    stack.push(); stack.translate(sx, 0.45f, 0f); stack.scale(0.125f, 0.088f, 0.145f); unitSphere.draw(shader, stack, vpMatrix); stack.pop()
                }
            }
            if (hasTechReactor) {
                shader.setMaterial(0.45f, 0.96f, 1.0f, roughness = 0.06f, emissiveR = accent.red * 0.65f, emissiveG = accent.green * 0.95f, emissiveB = accent.blue * 1.0f)
                stack.push()
                stack.translate(0f, 0.34f, 0.135f)
                stack.scale(0.068f, 0.068f, 0.025f)
                unitSphere.draw(shader, stack, vpMatrix)
                stack.pop()
            } else {
                // Original geometric diamond chest emblem
                shader.setMaterial(accent.red, accent.green, accent.blue, roughness = 0.28f, metallic = 0.45f)
                stack.push()
                stack.translate(0f, 0.34f, 0.132f)
                stack.rotate(45f, 0f, 0f, 1f)
                stack.scale(0.085f, 0.085f, 0.020f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            if (suitStyle.hasEnergyRingAura) {
                val pulse = 1.0f + 0.08f * kotlin.math.sin(animTime * 6f)
                val ringCol = Color(suitStyle.eyeGlowHex)
                shader.setMaterial(ringCol.red, ringCol.green, ringCol.blue, a = 0.42f, roughness = 0.1f, emissiveR = ringCol.red * 0.8f, emissiveG = ringCol.green * 0.8f, emissiveB = ringCol.blue * 0.8f)
                stack.push()
                stack.translate(0f, -0.78f, 0f)
                stack.scale(0.68f * pulse, 0.03f, 0.68f * pulse)
                unitSphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // Fardin dark brown folded polo collar (Image 1) or Elite/Boss armored pauldrons
        if (isFardin) {
            stack.push()
            stack.translate(0f, 0.482f, 0f)
            // Rich dark brown knit polo collar (#5C3B2E)
            shader.setMaterial(0.36f, 0.23f, 0.18f, roughness = 0.72f)
            collarMesh.draw(shader, stack, vpMatrix)
            // Subtle folded left & right polo collar wing tips
            for (side in floatArrayOf(-1f, 1f)) {
                stack.push()
                stack.translate(side * 0.056f, 0.018f, 0.072f)
                stack.rotate(side * -22f, 0f, 0f, 1f)
                stack.rotate(18f, 1f, 0f, 0f)
                stack.scale(0.056f, 0.036f, 0.022f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            stack.pop()
        } else if (fighter.archetype == EnemyArchetype.ELITE_GUARD ||
            fighter.archetype == EnemyArchetype.BOSS_FIGHTER ||
            fighter.archetype == EnemyArchetype.HEAVY_FIGHTER ||
            fighter.isBoss
        ) {
            // Layered armored shoulder pauldrons & chest guard trim
            shader.setMaterial(
                accent.red * 0.85f, accent.green * 0.85f, accent.blue * 0.85f,
                roughness = 0.28f, metallic = 0.72f
            )
            for (sx in floatArrayOf(-0.22f, 0.22f)) {
                stack.push()
                stack.translate(sx, 0.45f, 0f)
                stack.scale(0.14f, 0.085f, 0.16f)
                unitSphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            if (fighter.isBoss) {
                // Chest emblem core
                shader.setMaterial(1f, 0.82f, 0.18f, roughness = 0.2f, metallic = 0.8f, emissiveR = 0.45f, emissiveG = 0.30f)
                stack.push()
                stack.translate(0f, 0.34f, 0.135f)
                stack.scale(0.08f, 0.08f, 0.03f)
                unitSphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // --- NECK & SCULPTED HEAD ---
        val shoulderHeight = if (isFemale) 0.47f else 0.50f
        stack.push()
        stack.translate(0f, shoulderHeight, 0f)
        // Neck uses pure skin tone
        shader.setMaterial(skin.red, skin.green, skin.blue, roughness = 0.58f)
        neckMesh.draw(shader, stack, vpMatrix)

        stack.translate(0f, 0.075f, 0f)
        stack.rotateEulerZYX(pose.headRx, pose.headRy, pose.headRz)

        // Sculpted 3D Head with procedural skin shading
        shader.setMaterial(
            r = if (isHurtFlash) 1.0f else 1.0f,
            g = if (isHurtFlash) 0.55f else 1.0f,
            b = if (isHurtFlash) 0.55f else 1.0f,
            roughness = 0.50f,
            metallic = 0.02f,
            textureId = faceTex
        )
        val headMesh = if (isFemale) headFemale else headMale
        headMesh.draw(shader, stack, vpMatrix)

        // Genuine 3D Sculpted Facial Features (3D eyeballs, irises, pupils, eyebrows, lips)
        draw3DFacialGeometry(shader, stack, vpMatrix, fighter, isFemale)

        // 3D Sculpted Hair (hidden when full combat helmet/mask is worn!)
        if (suitStyle?.hasFullMask != true) {
            shader.setMaterial(hair.red, hair.green, hair.blue, roughness = 0.65f, metallic = 0.05f)
            getHairMesh(fighter.hairStyle).draw(shader, stack, vpMatrix)
        } else {
            // Sculpted 3D combat mask / helmet shell + glowing visor lenses
            shader.setMaterial(top.red, top.green, top.blue, roughness = if (suitStyle.isMetallicArmor) 0.18f else 0.40f, metallic = if (suitStyle.isMetallicArmor) 0.88f else 0.25f)
            stack.push()
            stack.translate(0f, 0.115f, 0.01f)
            stack.scale(0.128f, 0.146f, 0.132f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
            if (suitStyle.hasGlowingEyes) {
                val eg = Color(suitStyle.eyeGlowHex)
                shader.setMaterial(eg.red, eg.green, eg.blue, roughness = 0.08f, emissiveR = eg.red * 0.9f, emissiveG = eg.green * 0.9f, emissiveB = eg.blue * 0.9f)
                for (side in floatArrayOf(-1f, 1f)) {
                    stack.push()
                    stack.translate(side * 0.044f, 0.132f, 0.126f)
                    stack.rotate(side * -14f, 0f, 0f, 1f)
                    stack.scale(0.036f, 0.015f, 0.018f)
                    unitSphere.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
            }
        }
        // Sculpted 3D Cowl Ears / Trickster Horns / Warrior Tiara
        if (suitStyle?.hasCowlEars == true) {
            shader.setMaterial(top.red, top.green, top.blue, roughness = 0.25f, metallic = 0.55f)
            for (side in floatArrayOf(-1f, 1f)) {
                stack.push()
                stack.translate(side * 0.082f, 0.245f, -0.01f)
                stack.rotate(side * -12f, 0f, 0f, 1f)
                stack.scale(0.032f, 0.115f, 0.042f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }
        if (suitStyle?.hasHorns == true) {
            shader.setMaterial(accent.red, accent.green, accent.blue, roughness = 0.20f, metallic = 0.92f)
            for (side in floatArrayOf(-1f, 1f)) {
                stack.push()
                stack.translate(side * 0.090f, 0.255f, 0.035f)
                stack.rotate(side * -28f, 0f, 0f, 1f)
                stack.rotate(20f, 1f, 0f, 0f)
                stack.scale(0.026f, 0.155f, 0.026f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }
        if (suitStyle?.hasTiara == true) {
            shader.setMaterial(1.0f, 0.84f, 0.18f, roughness = 0.18f, metallic = 0.92f)
            stack.push()
            stack.translate(0f, 0.195f, 0.095f)
            stack.scale(0.16f, 0.026f, 0.05f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Optional equipped 3D Cap / Beanie / Tupi / Crown (never alters face/identity!)
        if (capItem != null) {
            val cc = Color(capItem.colorArgb)
            val ca = Color(capItem.accentArgb)
            shader.setMaterial(cc.red, cc.green, cc.blue, roughness = if (capItem.isRare) 0.25f else 0.62f, metallic = if (capItem.isRare) 0.72f else 0.05f)
            stack.push()
            stack.translate(0f, 0.215f, -0.005f)
            stack.scale(0.118f, 0.072f, 0.124f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
            if (capItem.id != "cap_black_beanie" && capItem.id != "cap_white_tupi") {
                stack.push()
                stack.translate(0f, 0.188f, 0.095f)
                stack.rotate(10f, 1f, 0f, 0f)
                stack.scale(0.155f, 0.016f, 0.105f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            shader.setMaterial(ca.red, ca.green, ca.blue, roughness = 0.35f, metallic = 0.5f)
            stack.push()
            stack.translate(0f, 0.194f, 0f)
            stack.scale(0.120f, 0.014f, 0.126f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Fardin's black rectangular sunglasses OR equipped sport sunglasses
        if (isFardin || accItem?.id == "acc_sport_shades") {
            shader.setMaterial(0.04f, 0.05f, 0.07f, a = 0.94f, roughness = 0.10f, metallic = 0.48f)
            sunglassesMesh.draw(shader, stack, vpMatrix)
            shader.setMaterial(0.84f, 0.86f, 0.90f, roughness = 0.20f, metallic = 0.92f)
            for (sx in floatArrayOf(-0.076f, 0.076f)) {
                stack.push()
                stack.translate(sx, 0.138f, 0.114f)
                stack.scale(0.010f, 0.006f, 0.006f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }
        stack.pop() // end head

        // Optional neck bandana scarf or golden shoulder badge accessory
        if (accItem?.id == "acc_red_bandana") {
            val ac = Color(accItem.colorArgb)
            shader.setMaterial(ac.red, ac.green, ac.blue, roughness = 0.7f)
            stack.push()
            stack.translate(0f, shoulderHeight - 0.02f, 0.04f)
            stack.scale(0.175f, 0.055f, 0.145f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (accItem?.id == "acc_gold_chain") {
            shader.setMaterial(1.0f, 0.82f, 0.18f, roughness = 0.22f, metallic = 0.88f, emissiveR = 0.25f, emissiveG = 0.20f)
            stack.push()
            stack.translate(0.12f, shoulderHeight - 0.05f, 0.11f)
            stack.scale(0.055f, 0.055f, 0.025f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // --- ARMS (dual-wield automatically attaches off-hand sword/gauntlet to left hand!) ---
        val offHandWeaponId = if (fighter.equippedWeaponId == "dual_swords" || fighter.equippedWeaponId == "electric_gauntlets") {
            fighter.equippedWeaponId
        } else null
        val shoulderX = if (isFemale) 0.185f else 0.215f
        val armY = shoulderHeight - 0.04f
        drawArm(
            shader, stack, vpMatrix,
            isLeft = true, shoulderX = shoulderX, shoulderY = armY,
            rx = pose.lShoulderRx, ry = pose.lShoulderRy, rz = pose.lShoulderRz,
            elbowRx = pose.lElbowRx,
            topColor = top, skinColor = skin, accentColor = accent,
            isFardin = isFardin && suitItem == null, isRiya = isRiya && suitItem == null,
            weaponId = offHandWeaponId, weaponLevel = fighter.equippedWeaponLevel,
            animTime = animTime,
            isSwinging = offHandWeaponId != null && fighter.state != com.example.friendsfight.game.FighterState.IDLE,
            attackStateName = attackStateName, actionProgress = actionProgress,
            customWatchColor = watchItem?.let { Color(it.colorArgb) },
            hasNeonBand = accItem?.id == "acc_neon_band"
        )
        drawArm(
            shader, stack, vpMatrix,
            isLeft = false, shoulderX = -shoulderX, shoulderY = armY,
            rx = pose.rShoulderRx, ry = pose.rShoulderRy, rz = pose.rShoulderRz,
            elbowRx = pose.rElbowRx,
            topColor = top, skinColor = skin, accentColor = accent,
            isFardin = isFardin, isRiya = isRiya,
            weaponId = fighter.equippedWeaponId,
            weaponLevel = fighter.equippedWeaponLevel,
            animTime = animTime,
            isSwinging = fighter.state != com.example.friendsfight.game.FighterState.IDLE &&
                fighter.state != com.example.friendsfight.game.FighterState.WALKING &&
                fighter.state != com.example.friendsfight.game.FighterState.BLOCKING &&
                fighter.state != com.example.friendsfight.game.FighterState.KO &&
                fighter.state != com.example.friendsfight.game.FighterState.VICTORY,
            attackStateName = attackStateName,
            actionProgress = actionProgress,
            hasNeonBand = accItem?.id == "acc_neon_band"
        )

        stack.pop() // end spine

        // Optional boss aura ring around Fardin or any Human Boss in fighting mode
        if ((showFardinAura && isFardin) || (fighter.isBoss && !isRiya)) {
            val pulse = 1.0f + 0.08f * kotlin.math.sin(animTime * 5f)
            val auraCol = if (isFardin) Color(0xFFFFD700) else fighter.glowColor
            stack.push()
            stack.translate(0f, -hipBaseY + 0.02f, 0f)
            stack.scale(0.85f * pulse, 0.02f, 0.85f * pulse)
            shader.setMaterial(
                auraCol.red, auraCol.green, auraCol.blue,
                a = 0.55f, roughness = 0.2f,
                emissiveR = auraCol.red * 0.7f, emissiveG = auraCol.green * 0.7f, emissiveB = auraCol.blue * 0.7f
            )
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        stack.pop() // end character root
    }

    private fun draw3DFacialGeometry(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        fighter: Fighter,
        isFemale: Boolean
    ) {
        val eyeZ = if (isFemale) 0.092f else 0.098f
        val eyeY = if (isFemale) 0.122f else 0.128f
        val eyeX = if (isFemale) 0.034f else 0.036f

        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * eyeX
            // Sclera
            shader.setMaterial(0.95f, 0.95f, 0.97f, roughness = 0.18f)
            stack.push()
            stack.translate(ex, eyeY, eyeZ)
            stack.scale(0.024f, 0.017f, 0.014f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()

            // Dark brown iris
            shader.setMaterial(0.18f, 0.11f, 0.07f, roughness = 0.12f)
            stack.push()
            stack.translate(ex, eyeY, eyeZ + 0.006f)
            stack.scale(0.013f, 0.013f, 0.008f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()

            // Black pupil
            shader.setMaterial(0.02f, 0.02f, 0.02f, roughness = 0.06f)
            stack.push()
            stack.translate(ex, eyeY, eyeZ + 0.009f)
            stack.scale(0.007f, 0.007f, 0.005f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()

            // Specular catchlight glint inside iris for lifelike eyes
            shader.setMaterial(1f, 1f, 1f, roughness = 0.05f, emissiveR = 0.72f, emissiveG = 0.72f, emissiveB = 0.72f)
            stack.push()
            stack.translate(ex + side * 0.003f, eyeY + 0.003f, eyeZ + 0.0115f)
            stack.scale(0.0032f, 0.0032f, 0.0022f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()

            // Upper & lower 3D eyelids framing each eyeball
            shader.setMaterial(
                fighter.skinTone.red * 0.88f, fighter.skinTone.green * 0.84f, fighter.skinTone.blue * 0.82f,
                roughness = 0.56f
            )
            stack.push()
            stack.translate(ex, eyeY + 0.0072f, eyeZ + 0.0042f)
            stack.rotate(side * -5f, 0f, 0f, 1f)
            stack.scale(0.025f, 0.0042f, 0.011f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
            stack.push()
            stack.translate(ex, eyeY - 0.0070f, eyeZ + 0.0038f)
            stack.scale(0.022f, 0.0030f, 0.010f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()

            // Curved 2-segment sculpted 3D eyebrow (inner arch + outer tail)
            shader.setMaterial(fighter.hairColor.red, fighter.hairColor.green, fighter.hairColor.blue, roughness = 0.68f)
            stack.push()
            stack.translate(ex - side * 0.007f, eyeY + 0.0195f, eyeZ + 0.0068f)
            stack.rotate(side * 6f, 0f, 0f, 1f)
            stack.scale(0.019f, if (isFemale) 0.0055f else 0.0082f, 0.009f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
            stack.push()
            stack.translate(ex + side * 0.010f, eyeY + 0.0175f, eyeZ + 0.0052f)
            stack.rotate(side * -14f, 0f, 0f, 1f)
            stack.scale(0.017f, if (isFemale) 0.0042f else 0.0065f, 0.008f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()

            // Upper eyelid crease / eyeliner for Riya & female fighters
            if (isFemale) {
                shader.setMaterial(0.05f, 0.04f, 0.05f, roughness = 0.36f)
                stack.push()
                stack.translate(ex, eyeY + 0.0085f, eyeZ + 0.0055f)
                stack.scale(0.026f, 0.0034f, 0.010f)
                unitCube.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // Subtle sculpted nose tip shading & cupid's-bow lips
        val noseY = if (isFemale) 0.088f else 0.092f
        val noseZ = if (isFemale) 0.112f else 0.118f
        shader.setMaterial(fighter.skinTone.red * 0.94f, fighter.skinTone.green * 0.88f, fighter.skinTone.blue * 0.86f, roughness = 0.44f)
        stack.push()
        stack.translate(0f, noseY, noseZ)
        stack.scale(if (isFemale) 0.020f else 0.024f, 0.016f, 0.018f)
        unitSphere.draw(shader, stack, vpMatrix)
        stack.pop()

        val lipY = if (isFemale) 0.056f else 0.058f
        val lipZ = if (isFemale) 0.095f else 0.100f
        if (isFemale) {
            shader.setMaterial(0.74f, 0.28f, 0.32f, roughness = 0.32f)
        } else {
            shader.setMaterial(0.60f, 0.34f, 0.32f, roughness = 0.46f)
        }
        // Cupid's-bow twin upper lip lobes
        for (ls in floatArrayOf(-1f, 1f)) {
            stack.push()
            stack.translate(ls * 0.008f, lipY + 0.004f, lipZ + 0.001f)
            stack.rotate(ls * -10f, 0f, 0f, 1f)
            stack.scale(if (isFemale) 0.024f else 0.026f, 0.0085f, 0.014f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.push()
        stack.translate(0f, lipY - 0.004f, lipZ - 0.001f)
        stack.scale(if (isFemale) 0.034f else 0.038f, 0.0095f, 0.013f)
        unitSphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun drawLeg(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        isLeft: Boolean,
        hipRx: Float, hipRy: Float, hipRz: Float,
        kneeRx: Float, ankleRx: Float,
        thighMesh: Mesh3D, shinMesh: Mesh3D, footMesh: Mesh3D,
        pantsColor: Color,
        isFardin: Boolean,
        isRiya: Boolean,
        weaponId: String? = null,
        weaponLevel: Int = 0,
        animTime: Float = 0f,
        isSwinging: Boolean = false,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f,
        customShoeColor: Color? = null
    ) {
        val hipX = if (isLeft) 0.095f else -0.095f
        val sideSign = if (isLeft) 1f else -1f
        stack.push()
        stack.translate(hipX, -0.02f, 0f)
        stack.rotateEulerZYX(hipRx, hipRy, hipRz)

        // Thigh
        shader.setMaterial(pantsColor.red, pantsColor.green, pantsColor.blue, roughness = 0.72f)
        thighMesh.draw(shader, stack, vpMatrix)

        // Fardin white trousers subtle front seam crease & side pockets (Image 1)
        if (isFardin) {
            shader.setMaterial(0.82f, 0.82f, 0.79f, roughness = 0.78f)
            stack.push()
            stack.translate(0f, -0.20f, 0.076f)
            stack.scale(0.008f, 0.34f, 0.010f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
            // Subtle side seam line
            stack.push()
            stack.translate(sideSign * 0.075f, -0.20f, 0.004f)
            stack.scale(0.008f, 0.34f, 0.012f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (isRiya) {
            // Riya's wide-leg trouser vertical front pleat fold
            shader.setMaterial(pantsColor.red * 0.78f, pantsColor.green * 0.78f, pantsColor.blue * 0.78f, roughness = 0.78f)
            stack.push()
            stack.translate(0f, -0.18f, 0.088f)
            stack.scale(0.014f, 0.34f, 0.018f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Shin
        stack.translate(0f, -0.41f, 0f)
        stack.rotateEulerZYX(kneeRx, 0f, 0f)
        shader.setMaterial(pantsColor.red, pantsColor.green, pantsColor.blue, roughness = 0.72f)
        shinMesh.draw(shader, stack, vpMatrix)

        if (isFardin) {
            shader.setMaterial(0.84f, 0.84f, 0.81f, roughness = 0.78f)
            stack.push()
            stack.translate(0f, -0.18f, 0.056f)
            stack.scale(0.007f, 0.32f, 0.009f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Foot / Shoe
        stack.translate(0f, -0.39f, 0f)
        stack.rotateEulerZYX(ankleRx, 0f, 0f)
        if (customShoeColor != null) {
            shader.setMaterial(customShoeColor.red, customShoeColor.green, customShoeColor.blue, roughness = 0.36f, metallic = 0.18f)
            footMesh.draw(shader, stack, vpMatrix)
            shader.setMaterial(0.92f, 0.92f, 0.94f, roughness = 0.55f)
            stack.push()
            stack.translate(0f, -0.052f, 0.045f)
            stack.scale(0.090f, 0.014f, 0.224f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (isRiya) {
            // Riya's feet skin + white sandals
            shader.setMaterial(0.92f, 0.92f, 0.94f, roughness = 0.38f)
            footMesh.draw(shader, stack, vpMatrix)
        } else if (isFardin) {
            // Fardin crisp white sneakers (matching Image 2 action shots)
            shader.setMaterial(0.95f, 0.95f, 0.94f, roughness = 0.42f)
            footMesh.draw(shader, stack, vpMatrix)
            shader.setMaterial(0.80f, 0.80f, 0.82f, roughness = 0.60f)
            stack.push()
            stack.translate(0f, -0.052f, 0.045f)
            stack.scale(0.090f, 0.014f, 0.224f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        } else {
            shader.setMaterial(0.10f, 0.10f, 0.12f, roughness = 0.45f)
            footMesh.draw(shader, stack, vpMatrix)
            // Sneaker white sole accent
            shader.setMaterial(0.92f, 0.92f, 0.94f, roughness = 0.55f)
            stack.push()
            stack.translate(0f, -0.052f, 0.045f)
            stack.scale(0.090f, 0.014f, 0.224f)
            unitCube.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.pop()
    }

    private fun drawArm(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        isLeft: Boolean,
        shoulderX: Float,
        shoulderY: Float,
        rx: Float, ry: Float, rz: Float,
        elbowRx: Float,
        topColor: Color,
        skinColor: Color,
        accentColor: Color,
        isFardin: Boolean,
        isRiya: Boolean,
        weaponId: String? = null,
        weaponLevel: Int = 0,
        animTime: Float = 0f,
        isSwinging: Boolean = false,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f,
        customWatchColor: Color? = null,
        hasNeonBand: Boolean = false
    ) {
        val sideSign = if (isLeft) 1f else -1f
        val isShortSleeve = isRiya || !isFardin // Riya wears short-sleeve jersey; Fardin wears long track jacket
        stack.push()
        stack.translate(shoulderX, shoulderY, 0f)
        stack.rotateEulerZYX(rx, ry, rz)

        // Upper arm
        shader.setMaterial(topColor.red, topColor.green, topColor.blue, roughness = 0.65f)
        upperArmMesh.draw(shader, stack, vpMatrix)

        if (isFardin) {
            // Subtle ribbed cuff line on black pullover sleeve (no track stripes — Image 1)
            shader.setMaterial(0.10f, 0.10f, 0.12f, roughness = 0.72f)
            stack.push()
            stack.translate(0f, -0.24f, 0f)
            stack.scale(0.094f, 0.022f, 0.094f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (isRiya) {
            // Green Brazil sleeve cuff band
            shader.setMaterial(accentColor.red, accentColor.green, accentColor.blue, roughness = 0.6f)
            stack.push()
            stack.translate(0f, -0.22f, 0f)
            stack.scale(0.095f, 0.025f, 0.095f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Forearm
        stack.translate(0f, -0.26f, 0f)
        stack.rotateEulerZYX(elbowRx, 0f, 0f)
        if (isFardin) {
            // Black ribbed knit pullover forearm with pushed-up knit cuff showing wrist & black watch (Image 1)
            shader.setMaterial(topColor.red, topColor.green, topColor.blue, roughness = 0.74f)
            forearmMesh.draw(shader, stack, vpMatrix)
            shader.setMaterial(0.08f, 0.08f, 0.10f, roughness = 0.78f)
            stack.push()
            stack.translate(0f, -0.19f, 0f)
            stack.scale(0.068f, 0.028f, 0.068f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
            // Bare wrist skin right under the black wristwatch
            shader.setMaterial(skinColor.red, skinColor.green, skinColor.blue, roughness = 0.54f)
            stack.push()
            stack.translate(0f, -0.225f, 0f)
            stack.scale(0.058f, 0.045f, 0.058f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (isShortSleeve) {
            shader.setMaterial(skinColor.red, skinColor.green, skinColor.blue, roughness = 0.56f)
            forearmMesh.draw(shader, stack, vpMatrix)
        } else {
            shader.setMaterial(topColor.red, topColor.green, topColor.blue, roughness = 0.65f)
            forearmMesh.draw(shader, stack, vpMatrix)
        }

        // Wrist accessories: Smartwatch (default or custom color) & optional neon wristband
        if (isLeft && (isFardin || isRiya || customWatchColor != null)) {
            val wc = customWatchColor ?: Color(0xFF1A1A20)
            stack.push()
            stack.translate(0f, -0.21f, 0f)
            shader.setMaterial(wc.red, wc.green, wc.blue, roughness = 0.22f, metallic = 0.72f)
            watchMesh.draw(shader, stack, vpMatrix)
            stack.pop()
        } else if (!isLeft && (isRiya || hasNeonBand)) {
            val bc = if (hasNeonBand) Color(0xFF00E5FF) else Color(0xFFFAD114)
            stack.push()
            stack.translate(0f, -0.21f, 0f)
            shader.setMaterial(bc.red, bc.green, bc.blue, roughness = 0.35f, emissiveG = if (hasNeonBand) 0.55f else 0f, emissiveB = if (hasNeonBand) 0.65f else 0f)
            stack.scale(0.072f, 0.022f, 0.072f)
            unitSphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Hand
        stack.translate(0f, -0.245f, 0f)
        shader.setMaterial(skinColor.red, skinColor.green, skinColor.blue, roughness = 0.56f)
        handMesh.draw(shader, stack, vpMatrix)

        // Genuine 3D Equipped Weapon attached to right hand (or left off-hand for dual weapons!)
        if (!weaponId.isNullOrBlank()) {
            weaponRenderer.drawEquippedWeapon(
                shader, stack, vpMatrix, weaponId, weaponLevel,
                animTime, isSwinging, attackStateName, actionProgress
            )
        }

        stack.pop()
    }

    private fun drawContactShadow(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        heightAboveGround: Float,
        scale: Float
    ) {
        val hFactor = (1f - (heightAboveGround / 2.2f)).coerceIn(0.32f, 1f)
        val r = 0.44f * scale * hFactor
        // Soft wide outer penumbra ring
        stack.push()
        stack.translate(x, 0.006f, z)
        stack.scale(r * 1.42f, 0.004f, r * 1.05f)
        shader.setMaterial(0.02f, 0.02f, 0.04f, a = 0.24f * hFactor, roughness = 1f)
        unitSphere.draw(shader, stack, vpMatrix)
        stack.pop()
        // Crisp darker ground contact core directly under shoes
        stack.push()
        stack.translate(x, 0.009f, z)
        stack.scale(r * 0.92f, 0.004f, r * 0.72f)
        shader.setMaterial(0.01f, 0.01f, 0.03f, a = 0.54f * hFactor, roughness = 1f)
        unitSphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    fun release() {
        headMale.release()
        headFemale.release()
        torsoMale.release()
        torsoFemale.release()
        collarMesh.release()
        neckMesh.release()
        upperArmMesh.release()
        forearmMesh.release()
        handMesh.release()
        thighFittedMesh.release()
        shinFittedMesh.release()
        thighWideMesh.release()
        shinWideMesh.release()
        sneakerMesh.release()
        sandalMesh.release()
        sunglassesMesh.release()
        watchMesh.release()
        unitCube.release()
        unitSphere.release()
        weaponRenderer.release()
        hairCache.values.forEach { it.release() }
        hairCache.clear()
    }

    companion object {
        private val FEMALE_IDS = setOf("riya", "afifa", "fatema", "muniya", "mitu", "edhita")
    }
}
