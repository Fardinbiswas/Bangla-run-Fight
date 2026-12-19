package com.example.friendsfight.engine3d

import com.example.friendsfight.game.WeaponCatalog
import kotlin.math.sin

/**
 * Renders genuine multi-part 3D weapons attached directly to a fighter's right hand joint,
 * with progressive visual effects across upgrade levels 1..5:
 * - Level 1-2: crisp metallic/wood/polymer geometry
 * - Level 3: emissive weapon edge glow
 * - Level 4: pulsing energy halo near strike edge
 * - Level 5: orbiting sparks & golden/plasma legendary aura
 */
class Weapon3DRenderer {
    private val cube = MeshPrimitives.createUnitCube()
    private val cylinder = MeshPrimitives.createUnitCylinder(12)
    private val cone = MeshPrimitives.createConeMesh()
    private val sphere = MeshPrimitives.createUnitSphere(8, 10)

    fun drawEquippedWeapon(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        weaponId: String?,
        weaponLevel: Int,
        animTime: Float = 0f,
        isSwinging: Boolean = false,
        attackStateName: String = "IDLE",
        actionProgress: Float = 0.5f
    ) {
        val def = WeaponCatalog.findById(weaponId) ?: return
        val lv = weaponLevel.coerceIn(1, 5)
        val p = def.primaryColor
        val a = def.accentColor
        val glowBoost = when {
            lv >= 5 -> 0.90f
            lv == 4 -> 0.60f
            lv == 3 -> 0.38f
            else -> 0f
        }
        val swingBoost = if (isSwinging) 0.45f else 0f

        stack.push()
        // Dynamic wrist grip & weapon orientation matched to each attack trajectory
        stack.translate(0f, -0.02f, 0.035f)
        when (attackStateName) {
            "KNIFE_SLASH" -> {
                val pSwing = actionProgress.coerceIn(0f, 1f)
                stack.rotate(102f - pSwing * 38f, 1f, 0f, 0f)
                stack.rotate(-28f + pSwing * 68f, 0f, 0f, 1f)
            }
            "STICK_SWING" -> {
                val pSwing = actionProgress.coerceIn(0f, 1f)
                stack.rotate(42f + pSwing * 88f, 1f, 0f, 0f)
                stack.rotate(-18f + pSwing * 36f, 0f, 1f, 0f)
            }
            "SWORD_SLASH" -> {
                val pSwing = actionProgress.coerceIn(0f, 1f)
                stack.rotate(34f + pSwing * 96f, 1f, 0f, 0f)
                stack.rotate(-24f + pSwing * 52f, 0f, 0f, 1f)
            }
            "HEAVY_WEAPON_SWING" -> {
                val pSwing = actionProgress.coerceIn(0f, 1f)
                // Big overhead windup -> crushing forward slam
                val pitch = if (pSwing < 0.35f) -24f else -24f + ((pSwing - 0.35f) / 0.65f) * 144f
                stack.rotate(pitch, 1f, 0f, 0f)
            }
            else -> {
                // Natural ready combat grip tilted upward & forward so weapon silhouette is unmistakably clear
                stack.rotate(54f, 1f, 0f, 0f)
                stack.rotate(-8f, 0f, 0f, 1f)
            }
        }

        when (def.id) {
            "wooden_stick" -> {
                // Carved wooden lathi with grip wraps
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.82f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.38f, 0f, 0.032f, 0.96f, 0.032f)
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.72f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.02f, 0f, 0.038f, 0.16f, 0.038f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.72f, 0f, 0.038f, 0.06f, 0.038f)
            }
            "metal_stick" -> {
                // Tactical steel rod with knurled rubber handle & end cap
                shader.setMaterial(0.14f, 0.15f, 0.17f, roughness = 0.65f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.02f, 0f, 0.040f, 0.20f, 0.040f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.24f, metallic = 0.90f,
                    emissiveR = a.red * glowBoost * 0.4f, emissiveG = a.green * glowBoost * 0.4f, emissiveB = a.blue * glowBoost * 0.4f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.46f, 0f, 0.034f, 0.88f, 0.034f)
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.20f, metallic = 0.92f)
                drawSphere(shader, stack, vpMatrix, 0f, 0.91f, 0f, 0.042f, 0.042f, 0.042f)
            }
            "training_sword" -> {
                // Pommel, wrapped hilt, crossguard, tapered blade
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.30f, metallic = 0.85f)
                drawSphere(shader, stack, vpMatrix, 0f, -0.10f, 0f, 0.042f, 0.036f, 0.042f)
                drawBox(shader, stack, vpMatrix, 0f, 0.10f, 0f, 0.20f, 0.032f, 0.050f)
                shader.setMaterial(0.18f, 0.16f, 0.14f, roughness = 0.72f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.0f, 0f, 0.030f, 0.18f, 0.030f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.18f, metallic = 0.90f,
                    emissiveR = a.red * glowBoost * 0.4f, emissiveG = a.green * glowBoost * 0.4f, emissiveB = a.blue * glowBoost * 0.4f)
                drawBox(shader, stack, vpMatrix, 0f, 0.48f, 0f, 0.056f, 0.74f, 0.016f)
                drawCone(shader, stack, vpMatrix, 0f, 0.92f, 0f, 0.056f, 0.16f, 0.016f)
            }
            "combat_knife" -> {
                // Compact tactical grip, guard & serrated-look blade
                shader.setMaterial(0.14f, 0.14f, 0.16f, roughness = 0.7f)
                drawCyl(shader, stack, vpMatrix, 0f, -0.02f, 0f, 0.030f, 0.15f, 0.030f)
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.3f, metallic = 0.8f)
                drawBox(shader, stack, vpMatrix, 0f, 0.06f, 0f, 0.11f, 0.024f, 0.038f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.16f, metallic = 0.92f,
                    emissiveR = a.red * glowBoost * 0.55f, emissiveG = a.green * glowBoost * 0.2f, emissiveB = a.blue * glowBoost * 0.2f)
                drawBox(shader, stack, vpMatrix, 0f, 0.24f, 0f, 0.048f, 0.34f, 0.012f)
                drawCone(shader, stack, vpMatrix, 0f, 0.48f, 0f, 0.048f, 0.15f, 0.012f)
            }
            "tactical_baton" -> {
                // Telescopic stun baton with cyan plasma prongs
                shader.setMaterial(0.12f, 0.12f, 0.14f, roughness = 0.55f, metallic = 0.4f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.0f, 0f, 0.042f, 0.22f, 0.042f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.25f, metallic = 0.85f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.34f, 0f, 0.034f, 0.52f, 0.034f)
                drawBox(shader, stack, vpMatrix, 0.08f, 0.08f, 0f, 0.14f, 0.032f, 0.032f) // side tonfa handle
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.12f,
                    emissiveR = a.red * (0.45f + glowBoost * 0.5f), emissiveG = a.green * (0.75f + glowBoost * 0.3f), emissiveB = a.blue * 0.95f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.62f, 0f, 0.040f, 0.12f, 0.040f)
                drawSphere(shader, stack, vpMatrix, 0f, 0.69f, 0f, 0.046f, 0.046f, 0.046f)
            }
            "padma_steel_blade" -> {
                // Ornate curved blue-steel blade with fuller
                shader.setMaterial(0.95f, 0.80f, 0.22f, roughness = 0.22f, metallic = 0.9f)
                drawBox(shader, stack, vpMatrix, 0f, 0.09f, 0f, 0.22f, 0.038f, 0.056f)
                drawSphere(shader, stack, vpMatrix, 0f, -0.10f, 0f, 0.048f, 0.042f, 0.048f)
                shader.setMaterial(0.08f, 0.22f, 0.38f, roughness = 0.65f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.0f, 0f, 0.032f, 0.18f, 0.032f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.12f, metallic = 0.94f,
                    emissiveR = a.red * (0.20f + glowBoost * 0.55f), emissiveG = a.green * (0.35f + glowBoost * 0.55f), emissiveB = a.blue * (0.45f + glowBoost * 0.55f))
                drawBox(shader, stack, vpMatrix, 0f, 0.50f, 0f, 0.068f, 0.82f, 0.018f)
                stack.push()
                stack.translate(0.02f, 0.96f, 0f)
                stack.rotate(-10f, 0f, 0f, 1f)
                drawCone(shader, stack, vpMatrix, 0f, 0f, 0f, 0.066f, 0.22f, 0.018f)
                stack.pop()
            }
            "thunderbolt_staff" -> {
                // Long metallic staff with glowing dual-coil storm head
                shader.setMaterial(0.28f, 0.22f, 0.18f, roughness = 0.45f, metallic = 0.5f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.32f, 0f, 0.032f, 1.38f, 0.032f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.20f, metallic = 0.88f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.95f, 0f, 0.060f, 0.12f, 0.060f)
                drawCyl(shader, stack, vpMatrix, 0f, -0.35f, 0f, 0.048f, 0.08f, 0.048f)
                val pulse = 1.0f + 0.16f * sin(animTime * 10f)
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.08f,
                    emissiveR = a.red * (0.65f + glowBoost * 0.4f), emissiveG = a.green * 0.95f, emissiveB = a.blue * 1.0f)
                drawSphere(shader, stack, vpMatrix, 0f, 1.08f, 0f, 0.095f * pulse, 0.095f * pulse, 0.095f * pulse)
                drawBox(shader, stack, vpMatrix, -0.10f, 1.06f, 0f, 0.024f, 0.22f, 0.024f)
                drawBox(shader, stack, vpMatrix, 0.10f, 1.06f, 0f, 0.024f, 0.22f, 0.024f)
            }
            "royal_bengal_halberd" -> {
                // Ceremonial crimson-gold polearm with crescent axe blade & spear tip
                shader.setMaterial(0.24f, 0.14f, 0.10f, roughness = 0.55f, metallic = 0.4f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.34f, 0f, 0.036f, 1.48f, 0.036f)
                shader.setMaterial(a.red, a.green, a.blue, roughness = 0.20f, metallic = 0.92f)
                drawCone(shader, stack, vpMatrix, 0f, 1.18f, 0f, 0.068f, 0.28f, 0.024f)
                shader.setMaterial(p.red, p.green, p.blue, roughness = 0.22f, metallic = 0.85f,
                    emissiveR = a.red * (0.25f + glowBoost * 0.5f), emissiveG = a.green * (0.20f + glowBoost * 0.4f))
                drawBox(shader, stack, vpMatrix, 0.14f, 0.98f, 0f, 0.26f, 0.28f, 0.022f)
                drawBox(shader, stack, vpMatrix, -0.10f, 0.98f, 0f, 0.14f, 0.10f, 0.022f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.98f, 0f, 0.056f, 0.20f, 0.056f)
            }
            "plasma_saber" -> {
                // Sleek alien hilt + glowing dual-layer cyan/violet plasma beam
                shader.setMaterial(0.14f, 0.18f, 0.26f, roughness = 0.22f, metallic = 0.92f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.0f, 0f, 0.038f, 0.22f, 0.038f)
                drawBox(shader, stack, vpMatrix, 0f, 0.12f, 0f, 0.16f, 0.038f, 0.052f)
                val pulse = 1.0f + 0.08f * sin(animTime * 18f)
                // Bright inner white core
                shader.setMaterial(0.95f, 1.0f, 1.0f, roughness = 0.05f, emissiveR = 0.95f, emissiveG = 1.0f, emissiveB = 1.0f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.60f, 0f, 0.022f, 0.92f, 0.022f)
                // Translucent outer plasma sheath
                shader.setMaterial(p.red, p.green, p.blue, a = 0.62f, roughness = 0.08f,
                    emissiveR = p.red * (0.95f + swingBoost), emissiveG = p.green * (0.95f + swingBoost), emissiveB = p.blue * 1.0f)
                drawCyl(shader, stack, vpMatrix, 0f, 0.60f, 0f, 0.048f * pulse, 0.96f, 0.048f * pulse)
            }
        }

        // Active Weapon Slash Trail Ribbon (visibly highlights weapon arc during swings!)
        if (isSwinging && actionProgress in 0.22f..0.80f) {
            val trailLen = when (def.id) {
                "combat_knife" -> 0.42f
                "wooden_stick", "metal_stick", "tactical_baton" -> 0.85f
                "training_sword", "padma_steel_blade", "plasma_saber" -> 0.96f
                else -> 1.15f
            }
            val trailAlpha = (0.58f * sin(((actionProgress - 0.22f) / 0.58f) * 3.14159f)).coerceIn(0f, 0.65f)
            shader.setMaterial(
                a.red, a.green, a.blue, a = trailAlpha, roughness = 0.08f,
                emissiveR = a.red * 0.95f, emissiveG = a.green * 0.95f, emissiveB = a.blue * 0.95f
            )
            stack.push()
            stack.translate(0f, trailLen * 0.55f, -0.10f)
            stack.rotate(-12f, 1f, 0f, 0f)
            stack.scale(0.028f, trailLen * 0.72f, 0.24f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Upgrade Level 3+ Emissive Trail / Aura & Level 5 Orbiting Energy Sparks
        if (lv >= 3 || isSwinging) {
            val auraAlpha = if (lv >= 5) 0.42f else if (lv == 4) 0.30f else 0.20f
            val auraScale = if (lv >= 5) 1.32f else 1.12f
            shader.setMaterial(
                a.red, a.green, a.blue, a = auraAlpha + if (isSwinging) 0.15f else 0f,
                roughness = 0.10f,
                emissiveR = a.red * 0.9f, emissiveG = a.green * 0.9f, emissiveB = a.blue * 0.9f
            )
            drawSphere(shader, stack, vpMatrix, 0f, 0.64f, 0f, 0.09f * auraScale, 0.34f * auraScale, 0.09f * auraScale)
        }
        if (lv >= 5) {
            val ang = animTime * 6.5f
            val sr = 0.11f
            shader.setMaterial(1.0f, 0.92f, 0.28f, roughness = 0.05f, emissiveR = 1.0f, emissiveG = 0.85f, emissiveB = 0.2f)
            for (k in 0..1) {
                val theta = ang + k * 3.14159f
                val sx = kotlin.math.cos(theta) * sr
                val sz = kotlin.math.sin(theta) * sr
                val sy = 0.56f + kotlin.math.sin(animTime * 9f + k) * 0.18f
                drawSphere(shader, stack, vpMatrix, sx, sy, sz, 0.032f, 0.032f, 0.032f)
            }
        }

        stack.pop()
    }

    private fun drawBox(sh: LitShaderProgram, stack: MatrixStack, vp: FloatArray, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(x, y, z); stack.scale(sx, sy, sz); cube.draw(sh, stack, vp); stack.pop()
    }

    private fun drawCyl(sh: LitShaderProgram, stack: MatrixStack, vp: FloatArray, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(x, y, z); stack.scale(sx, sy, sz); cylinder.draw(sh, stack, vp); stack.pop()
    }

    private fun drawCone(sh: LitShaderProgram, stack: MatrixStack, vp: FloatArray, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(x, y, z); stack.scale(sx, sy, sz); cone.draw(sh, stack, vp); stack.pop()
    }

    private fun drawSphere(sh: LitShaderProgram, stack: MatrixStack, vp: FloatArray, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(x, y, z); stack.scale(sx, sy, sz); sphere.draw(sh, stack, vp); stack.pop()
    }

    fun release() {
        cube.release()
        cylinder.release()
        cone.release()
        sphere.release()
    }
}
