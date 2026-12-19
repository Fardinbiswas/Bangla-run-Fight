package com.example.friendsfight.engine3d

import com.example.friendsfight.game.ArenaTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders all 30 distinct 3D fighting sub-environments spanning 6 visually unique campaign worlds
 * (5 sub-environments per 50-level chapter), including the Sunset Industrial Harbor arena inspired
 * by the uploaded Fight Mode reference (`DHAKA_STREET`: golden-purple sunset sky, tall red/orange
 * gantry cranes, cruising helicopter, stacked shipping containers, blue/rust oil drums & wooden crates).
 */
class ArenaEnvironment3DRenderer(private val textures: TextureManager) {
    private val ringMatMesh = MeshPrimitives.createGroundPlane(11.6f, 6.8f)
    private val outerFloorMesh = MeshPrimitives.createGroundPlane(48f, 30f)
    private val cube = MeshPrimitives.createUnitCube()
    private val sphere = MeshPrimitives.createUnitSphere(10, 14)
    private val cylinder = MeshPrimitives.createUnitCylinder(14)
    private val cone = MeshPrimitives.createConeMesh()

    fun getClearColor(theme: ArenaTheme): FloatArray = when (theme) {
        // World 1 — Bangladeshi Urban Street Fighting
        ArenaTheme.CITY_ARENA -> floatArrayOf(0.46f, 0.72f, 0.95f)
        ArenaTheme.DHAKA_STREET -> floatArrayOf(0.76f, 0.42f, 0.34f) // Warm golden-purple sunset harbor sky
        ArenaTheme.ROOFTOP -> floatArrayOf(0.05f, 0.08f, 0.19f)
        ArenaTheme.WAREHOUSE -> floatArrayOf(0.16f, 0.13f, 0.12f)
        ArenaTheme.UNDERGROUND -> floatArrayOf(0.05f, 0.03f, 0.07f)

        // World 2 — Elite Warriors
        ArenaTheme.DOJO_FACILITY -> floatArrayOf(0.32f, 0.22f, 0.15f)
        ArenaTheme.WARRIOR_HQ -> floatArrayOf(0.09f, 0.14f, 0.22f)
        ArenaTheme.MODERN_STADIUM -> floatArrayOf(0.14f, 0.26f, 0.44f)
        ArenaTheme.MILITARY_COMPOUND -> floatArrayOf(0.34f, 0.38f, 0.34f)
        ArenaTheme.FACTORY -> floatArrayOf(0.11f, 0.09f, 0.08f)

        // World 3 — Alien Invaders
        ArenaTheme.INVADED_CITY -> floatArrayOf(0.18f, 0.09f, 0.22f)
        ArenaTheme.DESERT -> floatArrayOf(0.74f, 0.50f, 0.28f)
        ArenaTheme.ALIEN_BASE -> floatArrayOf(0.04f, 0.10f, 0.20f)
        ArenaTheme.ALIEN_LAB -> floatArrayOf(0.03f, 0.14f, 0.16f)
        ArenaTheme.ALIEN_SPACESHIP -> floatArrayOf(0.02f, 0.06f, 0.14f)

        // World 4 — Dangerous Creatures
        ArenaTheme.DARK_FOREST -> floatArrayOf(0.03f, 0.08f, 0.06f)
        ArenaTheme.ANCIENT_TEMPLE -> floatArrayOf(0.10f, 0.08f, 0.06f)
        ArenaTheme.UNDERGROUND_CAVE -> floatArrayOf(0.04f, 0.05f, 0.13f)
        ArenaTheme.TOXIC_SWAMP -> floatArrayOf(0.07f, 0.13f, 0.06f)
        ArenaTheme.DARK_MONSTER_ARENA -> floatArrayOf(0.06f, 0.02f, 0.09f)

        // World 5 — Alien & Monster Legion
        ArenaTheme.ALIEN_FORTRESS -> floatArrayOf(0.10f, 0.03f, 0.16f)
        ArenaTheme.LAVA_BATTLEFIELD -> floatArrayOf(0.14f, 0.03f, 0.02f)
        ArenaTheme.BIOMECH_CITY -> floatArrayOf(0.08f, 0.05f, 0.12f)
        ArenaTheme.CORRUPTED_ZONE -> floatArrayOf(0.15f, 0.03f, 0.09f)
        ArenaTheme.ALIEN_PLANET -> floatArrayOf(0.12f, 0.04f, 0.22f)

        // World 6 — Ultimate Bosses
        ArenaTheme.COSMIC_ARENA -> floatArrayOf(0.03f, 0.02f, 0.11f)
        ArenaTheme.FLOATING_FORTRESS -> floatArrayOf(0.24f, 0.28f, 0.46f)
        ArenaTheme.DIMENSIONAL_RIFT -> floatArrayOf(0.10f, 0.02f, 0.19f)
        ArenaTheme.FROZEN_BATTLEFIELD -> floatArrayOf(0.38f, 0.62f, 0.84f)
        ArenaTheme.FINAL_BOSS_ARENA -> floatArrayOf(0.08f, 0.01f, 0.12f)
    }

    fun applyLighting(sh: LitShaderProgram, theme: ArenaTheme, camX: Float, camY: Float, camZ: Float) {
        when (theme) {
            ArenaTheme.DHAKA_STREET -> sh.setLighting(
                -2.4f, 3.6f, 3.4f,
                1.42f, 0.96f, 0.64f, // Warm golden sunset key light
                0.56f, 0.44f, 0.58f, // Violet-rose sunset sky fill
                0.38f, 0.26f, 0.18f, // Warm concrete bounce
                1.0f, 0.72f, 0.30f,  // Crisp golden sunset rim highlight on fighters!
                camX, camY, camZ,
                0.78f, 0.44f, 0.36f, 0.014f
            )
            ArenaTheme.CITY_ARENA -> sh.setLighting(2.8f, 6.4f, 3.6f, 1.28f, 1.20f, 1.04f, 0.52f, 0.78f, 0.98f, 0.34f, 0.30f, 0.24f, 1.0f, 0.92f, 0.74f, camX, camY, camZ, 0.56f, 0.78f, 0.94f, 0.014f)
            ArenaTheme.DOJO_FACILITY -> sh.setLighting(1.8f, 5.2f, 3.6f, 1.22f, 1.04f, 0.82f, 0.46f, 0.34f, 0.24f, 0.24f, 0.16f, 0.10f, 1.0f, 0.72f, 0.38f, camX, camY, camZ, 0.28f, 0.20f, 0.14f, 0.018f)
            ArenaTheme.WARRIOR_HQ -> sh.setLighting(0.8f, 5.8f, 3.8f, 1.06f, 1.16f, 1.28f, 0.28f, 0.42f, 0.62f, 0.12f, 0.18f, 0.26f, 0.15f, 0.82f, 1.0f, camX, camY, camZ, 0.09f, 0.14f, 0.22f, 0.020f)
            ArenaTheme.MODERN_STADIUM -> sh.setLighting(0f, 7.0f, 4.0f, 1.32f, 1.30f, 1.24f, 0.38f, 0.52f, 0.78f, 0.14f, 0.26f, 0.16f, 0.90f, 0.96f, 1.0f, camX, camY, camZ, 0.16f, 0.28f, 0.46f, 0.015f)
            ArenaTheme.MILITARY_COMPOUND -> sh.setLighting(2.2f, 6.0f, 3.5f, 1.18f, 1.16f, 1.02f, 0.46f, 0.50f, 0.44f, 0.20f, 0.22f, 0.16f, 0.92f, 0.88f, 0.58f, camX, camY, camZ, 0.34f, 0.38f, 0.34f, 0.018f)
            ArenaTheme.WAREHOUSE -> sh.setLighting(-1.6f, 5.0f, 3.2f, 1.18f, 0.98f, 0.76f, 0.30f, 0.26f, 0.24f, 0.16f, 0.12f, 0.10f, 1.0f, 0.68f, 0.25f, camX, camY, camZ, 0.18f, 0.14f, 0.12f, 0.022f)
            ArenaTheme.DESERT -> sh.setLighting(2.2f, 6.5f, 3.0f, 1.30f, 1.16f, 0.88f, 0.65f, 0.52f, 0.34f, 0.30f, 0.22f, 0.12f, 1.0f, 0.84f, 0.45f, camX, camY, camZ, 0.72f, 0.48f, 0.26f, 0.020f)
            ArenaTheme.INVADED_CITY -> sh.setLighting(-1.8f, 5.2f, 3.5f, 1.16f, 0.88f, 1.18f, 0.32f, 0.20f, 0.42f, 0.14f, 0.08f, 0.18f, 0.0f, 0.88f, 1.0f, camX, camY, camZ, 0.18f, 0.09f, 0.22f, 0.022f)
            ArenaTheme.ALIEN_BASE, ArenaTheme.ALIEN_SPACESHIP -> sh.setLighting(0f, 5.5f, 3.5f, 0.92f, 1.12f, 1.32f, 0.22f, 0.42f, 0.72f, 0.08f, 0.16f, 0.28f, 0.0f, 0.90f, 1.0f, camX, camY, camZ, 0.02f, 0.08f, 0.18f, 0.024f)
            ArenaTheme.ALIEN_LAB -> sh.setLighting(0.5f, 5.8f, 3.4f, 0.90f, 1.24f, 1.18f, 0.18f, 0.46f, 0.48f, 0.08f, 0.20f, 0.22f, 0.35f, 1.0f, 0.82f, camX, camY, camZ, 0.04f, 0.14f, 0.16f, 0.024f)
            ArenaTheme.ALIEN_PLANET, ArenaTheme.ALIEN_FORTRESS -> sh.setLighting(-2.0f, 5.8f, 3.2f, 1.15f, 0.86f, 1.30f, 0.38f, 0.18f, 0.58f, 0.16f, 0.08f, 0.26f, 0.90f, 0.32f, 1.0f, camX, camY, camZ, 0.14f, 0.05f, 0.24f, 0.024f)
            ArenaTheme.DARK_FOREST -> sh.setLighting(-1.5f, 5.2f, 3.8f, 0.86f, 1.08f, 0.92f, 0.16f, 0.32f, 0.22f, 0.08f, 0.14f, 0.09f, 0.45f, 1.0f, 0.42f, camX, camY, camZ, 0.03f, 0.09f, 0.06f, 0.030f)
            ArenaTheme.UNDERGROUND_CAVE -> sh.setLighting(1.2f, 4.8f, 3.5f, 0.88f, 1.04f, 1.34f, 0.18f, 0.24f, 0.52f, 0.08f, 0.10f, 0.22f, 0.48f, 0.72f, 1.0f, camX, camY, camZ, 0.04f, 0.05f, 0.13f, 0.028f)
            ArenaTheme.TOXIC_SWAMP -> sh.setLighting(-1.0f, 4.6f, 3.6f, 0.98f, 1.18f, 0.76f, 0.24f, 0.38f, 0.18f, 0.12f, 0.20f, 0.08f, 0.65f, 1.0f, 0.22f, camX, camY, camZ, 0.08f, 0.14f, 0.07f, 0.032f)
            ArenaTheme.DARK_MONSTER_ARENA -> sh.setLighting(0.5f, 4.8f, 3.2f, 1.05f, 0.72f, 1.18f, 0.24f, 0.10f, 0.36f, 0.12f, 0.04f, 0.16f, 0.75f, 0.22f, 1.0f, camX, camY, camZ, 0.07f, 0.02f, 0.10f, 0.030f)
            ArenaTheme.LAVA_BATTLEFIELD -> sh.setLighting(1.5f, 4.2f, 3.0f, 1.32f, 0.82f, 0.56f, 0.38f, 0.14f, 0.08f, 0.48f, 0.14f, 0.04f, 1.0f, 0.42f, 0.12f, camX, camY, camZ, 0.16f, 0.04f, 0.02f, 0.024f)
            ArenaTheme.BIOMECH_CITY -> sh.setLighting(-1.4f, 5.2f, 3.2f, 1.08f, 0.96f, 1.18f, 0.26f, 0.18f, 0.34f, 0.10f, 0.14f, 0.12f, 0.35f, 1.0f, 0.65f, camX, camY, camZ, 0.08f, 0.05f, 0.12f, 0.026f)
            ArenaTheme.CORRUPTED_ZONE -> sh.setLighting(1.2f, 4.8f, 3.0f, 1.24f, 0.70f, 0.92f, 0.34f, 0.10f, 0.26f, 0.22f, 0.04f, 0.10f, 1.0f, 0.18f, 0.42f, camX, camY, camZ, 0.15f, 0.03f, 0.09f, 0.028f)
            ArenaTheme.COSMIC_ARENA -> sh.setLighting(0f, 6.2f, 3.4f, 1.18f, 1.12f, 1.36f, 0.24f, 0.22f, 0.58f, 0.10f, 0.08f, 0.26f, 1.0f, 0.85f, 0.35f, camX, camY, camZ, 0.03f, 0.02f, 0.11f, 0.018f)
            ArenaTheme.FLOATING_FORTRESS -> sh.setLighting(2.4f, 6.4f, 3.6f, 1.28f, 1.18f, 1.12f, 0.48f, 0.54f, 0.82f, 0.18f, 0.22f, 0.34f, 1.0f, 0.82f, 0.32f, camX, camY, camZ, 0.24f, 0.28f, 0.46f, 0.016f)
            ArenaTheme.DIMENSIONAL_RIFT -> sh.setLighting(-1.6f, 5.4f, 3.2f, 1.22f, 0.82f, 1.34f, 0.36f, 0.14f, 0.58f, 0.16f, 0.06f, 0.28f, 0.18f, 0.95f, 1.0f, camX, camY, camZ, 0.10f, 0.02f, 0.19f, 0.024f)
            ArenaTheme.FROZEN_BATTLEFIELD -> sh.setLighting(2.5f, 6.2f, 3.2f, 1.18f, 1.24f, 1.32f, 0.52f, 0.72f, 0.94f, 0.28f, 0.46f, 0.66f, 0.72f, 0.94f, 1.0f, camX, camY, camZ, 0.42f, 0.66f, 0.88f, 0.018f)
            ArenaTheme.FINAL_BOSS_ARENA -> sh.setLighting(0f, 6.0f, 3.0f, 1.28f, 0.96f, 1.15f, 0.36f, 0.12f, 0.48f, 0.22f, 0.06f, 0.18f, 1.0f, 0.78f, 0.18f, camX, camY, camZ, 0.09f, 0.02f, 0.14f, 0.022f)
            else -> sh.setLighting(1.5f, 5.5f, 3.5f, 1.15f, 1.06f, 0.96f, 0.34f, 0.38f, 0.62f, 0.14f, 0.12f, 0.22f, 0.25f, 0.72f, 1.0f, camX, camY, camZ, 0.05f, 0.05f, 0.14f, 0.024f)
        }
    }

    fun drawArena(
        sh: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        theme: ArenaTheme,
        elapsedTime: Float
    ) {
        val matTex = textures.getArenaFloorTexture(theme)

        // Outer ambient ground / ocean / lava / swamp / void floor
        when (theme) {
            ArenaTheme.LAVA_BATTLEFIELD, ArenaTheme.CORRUPTED_ZONE -> {
                val glow = 0.7f + 0.25f * sin(elapsedTime * 3.5f)
                sh.setMaterial(0.95f, 0.28f, 0.08f, roughness = 0.25f, emissiveR = 0.85f * glow, emissiveG = 0.20f * glow)
            }
            ArenaTheme.FROZEN_BATTLEFIELD -> sh.setMaterial(0.45f, 0.72f, 0.92f, roughness = 0.12f, metallic = 0.45f)
            ArenaTheme.TOXIC_SWAMP -> sh.setMaterial(0.16f, 0.36f, 0.12f, roughness = 0.22f, emissiveG = 0.22f)
            ArenaTheme.DESERT -> sh.setMaterial(0.68f, 0.48f, 0.26f, roughness = 0.92f)
            ArenaTheme.DARK_FOREST -> sh.setMaterial(0.05f, 0.12f, 0.07f, roughness = 0.90f)
            ArenaTheme.DHAKA_STREET -> sh.setMaterial(0.36f, 0.30f, 0.28f, roughness = 0.85f)
            else -> sh.setMaterial(0.06f, 0.07f, 0.14f, roughness = 0.45f, metallic = 0.25f)
        }
        stack.push()
        stack.translate(0f, -0.45f, -2f)
        outerFloorMesh.draw(sh, stack, vpMatrix)
        stack.pop()

        // Elevated combat platform
        sh.setMaterial(
            if (theme == ArenaTheme.DHAKA_STREET) 0.44f else 0.14f,
            if (theme == ArenaTheme.DHAKA_STREET) 0.38f else 0.16f,
            if (theme == ArenaTheme.DHAKA_STREET) 0.34f else 0.24f,
            roughness = 0.45f, metallic = if (theme == ArenaTheme.DHAKA_STREET) 0.10f else 0.35f
        )
        drawBox(sh, stack, vpMatrix, 0f, -0.24f, 0f, 12.0f, 0.44f, 7.2f)

        // Textured combat mat
        sh.setMaterial(
            1f, 1f, 1f,
            roughness = when (theme) {
                ArenaTheme.FROZEN_BATTLEFIELD -> 0.12f
                ArenaTheme.DHAKA_STREET -> 0.62f
                ArenaTheme.DOJO_FACILITY -> 0.32f
                else -> 0.42f
            },
            metallic = if (theme == ArenaTheme.ALIEN_SPACESHIP || theme == ArenaTheme.ALIEN_BASE) 0.42f else 0.12f,
            textureId = matTex
        )
        stack.push()
        stack.translate(0f, 0.002f, 0f)
        ringMatMesh.draw(sh, stack, vpMatrix)
        stack.pop()

        when (theme) {
            // World 1
            ArenaTheme.CITY_ARENA -> drawCityArenaProps(sh, stack, vpMatrix)
            ArenaTheme.DHAKA_STREET -> drawSunsetHarborProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ROOFTOP -> drawRooftopProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.WAREHOUSE -> drawWarehouseProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.UNDERGROUND -> drawUndergroundProps(sh, stack, vpMatrix)
            // World 2
            ArenaTheme.DOJO_FACILITY -> drawDojoProps(sh, stack, vpMatrix)
            ArenaTheme.WARRIOR_HQ -> drawWarriorHqProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.MODERN_STADIUM -> drawStadiumProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.MILITARY_COMPOUND -> drawMilitaryProps(sh, stack, vpMatrix)
            ArenaTheme.FACTORY -> drawFactoryProps(sh, stack, vpMatrix, elapsedTime)
            // World 3
            ArenaTheme.INVADED_CITY -> drawInvadedCityProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.DESERT -> drawDesertProps(sh, stack, vpMatrix)
            ArenaTheme.ALIEN_BASE -> drawAlienBaseProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ALIEN_LAB -> drawAlienLabProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ALIEN_SPACESHIP -> drawSpaceshipProps(sh, stack, vpMatrix, elapsedTime)
            // World 4
            ArenaTheme.DARK_FOREST -> drawDarkForestProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ANCIENT_TEMPLE -> drawTempleProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.UNDERGROUND_CAVE -> drawCrystalCaveProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.TOXIC_SWAMP -> drawToxicSwampProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.DARK_MONSTER_ARENA -> drawDarkMonsterProps(sh, stack, vpMatrix, elapsedTime)
            // World 5
            ArenaTheme.ALIEN_FORTRESS -> drawAlienFortressProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.LAVA_BATTLEFIELD -> drawLavaProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.BIOMECH_CITY -> drawBiomechCityProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.CORRUPTED_ZONE -> drawCorruptedZoneProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ALIEN_PLANET -> drawAlienPlanetProps(sh, stack, vpMatrix, elapsedTime)
            // World 6
            ArenaTheme.COSMIC_ARENA -> drawCosmicProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FLOATING_FORTRESS -> drawFloatingFortressProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.DIMENSIONAL_RIFT -> drawDimensionalRiftProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FROZEN_BATTLEFIELD -> drawFrozenProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FINAL_BOSS_ARENA -> drawFinalBossProps(sh, stack, vpMatrix, elapsedTime)
        }
    }

    /**
     * Sunset Industrial Harbor Arena inspired by the latest Fight Mode reference image:
     * golden-violet sunset horizon bands, glowing low sun, tall red/orange steel cranes,
     * animated patrolling helicopter, stacked cargo shipping containers, blue/rust oil drums & wooden crates.
     */
    private fun drawSunsetHarborProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Sunset gradient sky bands behind the harbor skyline
        sh.setMaterial(0.98f, 0.56f, 0.24f, roughness = 1f, emissiveR = 0.72f, emissiveG = 0.34f, emissiveB = 0.14f)
        drawBox(sh, stack, vpMatrix, 0f, 3.6f, -19.5f, 44f, 4.6f, 0.2f)
        sh.setMaterial(0.72f, 0.36f, 0.52f, roughness = 1f, emissiveR = 0.45f, emissiveG = 0.18f, emissiveB = 0.30f)
        drawBox(sh, stack, vpMatrix, 0f, 7.2f, -19.8f, 44f, 3.8f, 0.2f)
        // Glowing golden sun disk
        sh.setMaterial(1.0f, 0.88f, 0.52f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.78f, emissiveB = 0.35f)
        drawSphere(sh, stack, vpMatrix, -1.8f, 5.2f, -18.5f, 3.4f, 3.4f, 0.6f)

        // Stacked industrial shipping containers (blue, rust-red, ochre-orange)
        val containers = arrayOf(
            floatArrayOf(-4.8f, 0.90f, -4.6f, 2.8f, 1.8f, 1.3f, 0.16f, 0.34f, 0.54f),
            floatArrayOf(-4.8f, 2.70f, -4.6f, 2.6f, 1.8f, 1.3f, 0.64f, 0.24f, 0.18f),
            floatArrayOf(-1.7f, 0.85f, -5.2f, 2.6f, 1.7f, 1.3f, 0.74f, 0.42f, 0.16f),
            floatArrayOf(2.4f, 0.85f, -5.1f, 2.9f, 1.7f, 1.3f, 0.20f, 0.38f, 0.56f),
            floatArrayOf(4.9f, 0.90f, -4.5f, 2.6f, 1.8f, 1.3f, 0.58f, 0.22f, 0.16f),
            floatArrayOf(4.9f, 2.65f, -4.5f, 2.4f, 1.7f, 1.3f, 0.34f, 0.42f, 0.48f)
        )
        for (c in containers) {
            sh.setMaterial(c[6], c[7], c[8], roughness = 0.52f, metallic = 0.48f)
            drawBox(sh, stack, vpMatrix, c[0], c[1], c[2], c[3], c[4], c[5])
        }

        // Oil drums (blue & rust-red foreground-edge props)
        sh.setMaterial(0.12f, 0.36f, 0.68f, roughness = 0.36f, metallic = 0.68f)
        for (bx in floatArrayOf(-3.9f, -3.25f, 3.2f)) {
            drawCylinder(sh, stack, vpMatrix, bx, 0.54f, -3.4f, 0.56f, 1.08f, 0.56f)
        }
        sh.setMaterial(0.62f, 0.18f, 0.14f, roughness = 0.48f, metallic = 0.58f)
        drawCylinder(sh, stack, vpMatrix, -5.8f, 0.54f, -3.3f, 0.56f, 1.08f, 0.56f)
        // Wooden crates near harbor dockside
        sh.setMaterial(0.58f, 0.38f, 0.22f, roughness = 0.88f)
        drawBox(sh, stack, vpMatrix, 4.1f, 0.46f, -3.35f, 0.92f, 0.92f, 0.92f)
        drawBox(sh, stack, vpMatrix, 5.0f, 0.36f, -3.25f, 0.72f, 0.72f, 0.72f)
        drawBox(sh, stack, vpMatrix, -5.1f, 0.42f, -3.25f, 0.84f, 0.84f, 0.84f)

        // Tall red/orange industrial gantry cranes on harbor skyline
        for (craneX in floatArrayOf(-3.8f, 3.2f)) {
            sh.setMaterial(0.76f, 0.26f, 0.14f, roughness = 0.45f, metallic = 0.72f)
            // Twin tower legs
            drawBox(sh, stack, vpMatrix, craneX - 0.35f, 3.8f, -10.5f, 0.26f, 7.6f, 0.26f)
            drawBox(sh, stack, vpMatrix, craneX + 0.35f, 3.8f, -10.5f, 0.26f, 7.6f, 0.26f)
            // Angled crane boom arm
            stack.push()
            stack.translate(craneX + if (craneX < 0) 2.2f else -2.0f, 7.6f, -10.5f)
            stack.rotate(if (craneX < 0) -18f else 22f, 0f, 0f, 1f)
            drawBox(sh, stack, vpMatrix, 0f, 0f, 0f, 5.8f, 0.32f, 0.28f)
            stack.pop()
            // Hanging cable
            sh.setMaterial(0.22f, 0.22f, 0.24f, roughness = 0.5f, metallic = 0.8f)
            drawBox(sh, stack, vpMatrix, craneX + if (craneX < 0) 4.4f else -4.1f, 5.8f, -10.5f, 0.05f, 3.6f, 0.05f)
        }

        // Animated patrolling harbor helicopter with spinning main rotor
        val heliX = 2.8f + sin(t * 0.45f) * 2.2f
        val heliY = 5.6f + cos(t * 1.1f) * 0.18f
        val heliZ = -11.8f
        stack.push()
        stack.translate(heliX, heliY, heliZ)
        stack.rotate(if (cos(t * 0.45f) >= 0) 12f else -12f, 0f, 1f, 0f)
        sh.setMaterial(0.24f, 0.26f, 0.30f, roughness = 0.32f, metallic = 0.72f)
        drawSphere(sh, stack, vpMatrix, 0f, 0f, 0f, 1.35f, 0.58f, 0.62f) // fuselage
        drawBox(sh, stack, vpMatrix, -1.25f, 0.12f, 0f, 1.65f, 0.18f, 0.16f) // tail boom
        drawBox(sh, stack, vpMatrix, -1.98f, 0.32f, 0f, 0.22f, 0.48f, 0.08f) // tail fin
        // Spinning main rotor disc
        stack.push()
        stack.translate(0f, 0.42f, 0f)
        stack.rotate(t * 720f, 0f, 1f, 0f)
        sh.setMaterial(0.14f, 0.14f, 0.16f, a = 0.85f, roughness = 0.25f, metallic = 0.8f)
        drawBox(sh, stack, vpMatrix, 0f, 0f, 0f, 2.8f, 0.04f, 0.14f)
        drawBox(sh, stack, vpMatrix, 0f, 0f, 0f, 0.14f, 0.04f, 2.8f)
        stack.pop()
        stack.pop()

        drawSkyline(sh, stack, vpMatrix, 0.42f, 0.34f, 0.40f)
    }

    private fun drawCityArenaProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        val wallTex = textures.getBanglaRunWallTexture()
        sh.setMaterial(0.98f, 0.96f, 0.92f, roughness = 0.88f, textureId = wallTex)
        drawBox(sh, stack, vpMatrix, -3.1f, 1.85f, -4.6f, 4.6f, 3.7f, 0.36f)
        sh.setMaterial(0.64f, 0.62f, 0.56f, roughness = 0.90f)
        drawBox(sh, stack, vpMatrix, 2.8f, 1.65f, -4.6f, 7.6f, 3.3f, 0.34f)
        sh.setMaterial(0.32f, 0.34f, 0.38f, roughness = 0.45f, metallic = 0.72f)
        for (px in floatArrayOf(-5.2f, -1.0f, 1.8f, 4.6f, 6.4f)) {
            drawBox(sh, stack, vpMatrix, px, 2.2f, -4.45f, 0.16f, 4.4f, 0.16f)
        }
        sh.setMaterial(0.14f, 0.38f, 0.68f, roughness = 0.38f, metallic = 0.65f)
        for (bx in floatArrayOf(-4.2f, -3.45f, 2.4f)) {
            drawCylinder(sh, stack, vpMatrix, bx, 0.54f, -3.8f, 0.62f, 1.08f, 0.62f)
        }
        sh.setMaterial(0.62f, 0.42f, 0.24f, roughness = 0.86f)
        drawBox(sh, stack, vpMatrix, 4.2f, 0.52f, -3.65f, 1.1f, 1.04f, 1.0f)
        drawBox(sh, stack, vpMatrix, 5.25f, 0.40f, -3.55f, 0.85f, 0.80f, 0.85f)
        sh.setMaterial(0.18f, 0.52f, 0.18f, roughness = 0.85f)
        for (tx in floatArrayOf(-6.2f, -1.8f, 3.6f, 6.8f)) {
            drawSphere(sh, stack, vpMatrix, tx, 4.2f, -5.8f, 2.8f, 2.2f, 2.0f)
        }
        drawSkyline(sh, stack, vpMatrix, 0.70f, 0.66f, 0.58f)
    }

    private fun drawWarehouseProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.32f, 0.28f, 0.24f, roughness = 0.65f, metallic = 0.45f)
        for (px in floatArrayOf(-5.8f, -2.9f, 2.9f, 5.8f)) {
            drawBox(sh, stack, vpMatrix, px, 2.6f, -4.6f, 0.36f, 5.2f, 0.36f)
        }
        sh.setMaterial(0.56f, 0.38f, 0.20f, roughness = 0.85f)
        drawBox(sh, stack, vpMatrix, -4.4f, 0.7f, -3.9f, 1.6f, 1.4f, 1.2f)
        drawBox(sh, stack, vpMatrix, -4.4f, 1.9f, -3.9f, 1.3f, 1.0f, 1.1f)
        drawBox(sh, stack, vpMatrix, 4.2f, 0.7f, -3.9f, 1.7f, 1.4f, 1.2f)
        // Warm overhead warehouse lamps
        val fl = 0.88f + 0.12f * sin(t * 9f)
        sh.setMaterial(1f, 0.84f, 0.48f, roughness = 0.1f, emissiveR = 1f * fl, emissiveG = 0.78f * fl, emissiveB = 0.35f * fl)
        drawBox(sh, stack, vpMatrix, -2.8f, 4.3f, -2.2f, 1.4f, 0.14f, 0.28f)
        drawBox(sh, stack, vpMatrix, 2.8f, 4.3f, -2.2f, 1.4f, 0.14f, 0.28f)
    }

    private fun drawRooftopProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.28f, 0.32f, 0.38f, roughness = 0.35f, metallic = 0.75f)
        for (i in -5..5) {
            drawBox(sh, stack, vpMatrix, i * 1.1f, 0.55f, -3.4f, 0.08f, 1.1f, 0.08f)
        }
        drawBox(sh, stack, vpMatrix, 0f, 1.05f, -3.4f, 11.4f, 0.07f, 0.07f)
        val pulse = 0.7f + 0.3f * sin(t * 3.5f)
        sh.setMaterial(0.0f, 0.85f, 1.0f, roughness = 0.1f, emissiveG = 0.7f * pulse, emissiveB = 1.0f * pulse)
        drawBox(sh, stack, vpMatrix, 0f, 2.75f, -5.8f, 5.2f, 0.9f, 0.18f)
        drawSkyline(sh, stack, vpMatrix, 0.06f, 0.09f, 0.20f)
    }

    private fun drawUndergroundProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        sh.setMaterial(0.22f, 0.22f, 0.26f, roughness = 0.4f, metallic = 0.8f)
        for (px in floatArrayOf(-5.6f, 0f, 5.6f)) {
            drawCylinder(sh, stack, vpMatrix, px, 1.8f, -3.5f, 0.20f, 3.6f, 0.20f)
        }
        for (y in floatArrayOf(0.8f, 1.5f, 2.2f, 2.9f)) {
            drawBox(sh, stack, vpMatrix, 0f, y, -3.5f, 11.4f, 0.04f, 0.04f)
        }
        sh.setMaterial(1.0f, 0.92f, 0.70f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.85f, emissiveB = 0.45f)
        drawSphere(sh, stack, vpMatrix, 0f, 4.4f, 0f, 0.55f, 0.22f, 0.55f)
    }

    private fun drawDojoProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Warm timber pillars, shoji wall panels & crimson banners
        sh.setMaterial(0.94f, 0.90f, 0.80f, roughness = 0.88f, emissiveR = 0.22f, emissiveG = 0.18f, emissiveB = 0.12f)
        drawBox(sh, stack, vpMatrix, 0f, 2.2f, -4.8f, 11.6f, 4.2f, 0.22f)
        sh.setMaterial(0.32f, 0.18f, 0.10f, roughness = 0.65f)
        for (px in floatArrayOf(-5.2f, -2.6f, 0f, 2.6f, 5.2f)) {
            drawBox(sh, stack, vpMatrix, px, 2.2f, -4.65f, 0.26f, 4.4f, 0.26f)
        }
        sh.setMaterial(0.78f, 0.12f, 0.14f, roughness = 0.7f)
        drawBox(sh, stack, vpMatrix, -3.9f, 2.6f, -4.6f, 1.0f, 2.2f, 0.08f)
        drawBox(sh, stack, vpMatrix, 3.9f, 2.6f, -4.6f, 1.0f, 2.2f, 0.08f)
        // Training wooden dummies
        sh.setMaterial(0.56f, 0.38f, 0.20f, roughness = 0.72f)
        drawCylinder(sh, stack, vpMatrix, -4.9f, 0.9f, -3.6f, 0.30f, 1.8f, 0.30f)
        drawCylinder(sh, stack, vpMatrix, 4.9f, 0.9f, -3.6f, 0.30f, 1.8f, 0.30f)
    }

    private fun drawWarriorHqProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.18f, 0.24f, 0.34f, roughness = 0.30f, metallic = 0.80f)
        for (px in floatArrayOf(-5.2f, 5.2f)) {
            drawBox(sh, stack, vpMatrix, px, 2.4f, -4.4f, 1.2f, 4.8f, 0.8f)
        }
        // Tactical glowing holographic wall screens
        val p = 0.78f + 0.22f * sin(t * 4f)
        sh.setMaterial(0.0f, 0.78f, 1.0f, roughness = 0.1f, emissiveG = 0.65f * p, emissiveB = 0.95f * p)
        drawBox(sh, stack, vpMatrix, -1.9f, 2.3f, -5.0f, 2.8f, 1.5f, 0.12f)
        drawBox(sh, stack, vpMatrix, 1.9f, 2.3f, -5.0f, 2.8f, 1.5f, 0.12f)
        drawSkyline(sh, stack, vpMatrix, 0.14f, 0.20f, 0.32f)
    }

    private fun drawStadiumProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Tiered grandstands + blazing stadium floodlight towers
        sh.setMaterial(0.24f, 0.28f, 0.36f, roughness = 0.65f)
        for (tier in 0..2) {
            drawBox(sh, stack, vpMatrix, 0f, 0.9f + tier * 0.9f, -5.8f - tier * 1.4f, 18f, 0.85f, 1.2f)
        }
        for (lx in floatArrayOf(-6.8f, 6.8f)) {
            sh.setMaterial(0.38f, 0.42f, 0.48f, roughness = 0.35f, metallic = 0.8f)
            drawCylinder(sh, stack, vpMatrix, lx, 3.2f, -6.2f, 0.24f, 6.4f, 0.24f)
            val gl = 0.9f + 0.1f * sin(t * 6f)
            sh.setMaterial(1f, 0.98f, 0.88f, roughness = 0.08f, emissiveR = 1f * gl, emissiveG = 0.96f * gl, emissiveB = 0.84f * gl)
            drawBox(sh, stack, vpMatrix, lx, 6.4f, -6.0f, 1.4f, 0.8f, 0.25f)
        }
    }

    private fun drawMilitaryProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Olive sandbag walls, radar dish & armored supply crates
        sh.setMaterial(0.46f, 0.44f, 0.32f, roughness = 0.92f)
        for (sx in floatArrayOf(-4.4f, -3.5f, 3.5f, 4.4f)) {
            drawBox(sh, stack, vpMatrix, sx, 0.45f, -3.6f, 0.95f, 0.9f, 0.65f)
        }
        sh.setMaterial(0.28f, 0.34f, 0.24f, roughness = 0.55f, metallic = 0.45f)
        drawBox(sh, stack, vpMatrix, -4.8f, 1.8f, -6.4f, 3.2f, 3.4f, 2.2f)
        drawBox(sh, stack, vpMatrix, 4.8f, 1.5f, -6.4f, 2.8f, 2.8f, 2.0f)
        // Radar dish mast
        drawCylinder(sh, stack, vpMatrix, 0f, 2.8f, -7.8f, 0.22f, 5.6f, 0.22f)
        drawSphere(sh, stack, vpMatrix, 0f, 5.6f, -7.6f, 1.8f, 1.1f, 0.45f)
    }

    private fun drawFactoryProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.32f, 0.24f, 0.18f, roughness = 0.45f, metallic = 0.7f)
        for (px in floatArrayOf(-5.6f, -2.8f, 2.8f, 5.6f)) {
            drawBox(sh, stack, vpMatrix, px, 2.4f, -4.4f, 0.42f, 4.8f, 0.42f)
        }
        drawBox(sh, stack, vpMatrix, 0f, 4.6f, -4.4f, 12.8f, 0.45f, 0.5f)
        val blink = 0.5f + 0.5f * sin(t * 6f)
        sh.setMaterial(1.0f, 0.48f, 0.0f, roughness = 0.1f, emissiveR = 1.0f * blink, emissiveG = 0.45f * blink)
        drawSphere(sh, stack, vpMatrix, -4.8f, 4.95f, -4.4f, 0.32f, 0.32f, 0.32f)
        drawSphere(sh, stack, vpMatrix, 4.8f, 4.95f, -4.4f, 0.32f, 0.32f, 0.32f)
        sh.setMaterial(0.45f, 0.22f, 0.16f, roughness = 0.8f)
        drawCylinder(sh, stack, vpMatrix, -4.5f, 2.5f, -9.5f, 0.7f, 6.0f, 0.7f)
        drawCylinder(sh, stack, vpMatrix, 4.5f, 2.5f, -9.5f, 0.7f, 6.0f, 0.7f)
    }

    private fun drawInvadedCityProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        drawSkyline(sh, stack, vpMatrix, 0.18f, 0.14f, 0.26f)
        // Hovering alien saucer mothership casting cyan tractor beam
        val pulse = 0.8f + 0.2f * sin(t * 4f)
        sh.setMaterial(0.22f, 0.28f, 0.42f, roughness = 0.22f, metallic = 0.88f)
        drawSphere(sh, stack, vpMatrix, 0f, 6.2f, -12.5f, 5.4f, 1.1f, 3.6f)
        sh.setMaterial(0.0f, 0.90f, 1.0f, a = 0.42f * pulse, roughness = 0.1f, emissiveG = 0.85f * pulse, emissiveB = 1.0f * pulse)
        drawCylinder(sh, stack, vpMatrix, 0f, 3.0f, -12.5f, 1.8f, 6.2f, 1.8f)
        // Damaged concrete street barriers
        sh.setMaterial(0.42f, 0.38f, 0.44f, roughness = 0.88f)
        drawBox(sh, stack, vpMatrix, -4.5f, 0.6f, -3.9f, 1.8f, 1.2f, 0.55f)
        drawBox(sh, stack, vpMatrix, 4.5f, 0.5f, -3.9f, 1.6f, 1.0f, 0.55f)
    }

    private fun drawDesertProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        sh.setMaterial(1.0f, 0.88f, 0.36f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.82f, emissiveB = 0.3f)
        drawSphere(sh, stack, vpMatrix, 5.5f, 6.5f, -18f, 2.8f, 2.8f, 1.0f)
        sh.setMaterial(0.68f, 0.48f, 0.28f, roughness = 0.88f)
        for (i in -3..3) {
            if (i == 0) continue
            val px = i * 2.6f
            val h = 2.4f + (abs(i) % 3) * 1.1f
            drawBox(sh, stack, vpMatrix, px, h * 0.5f, -6.5f, 0.78f, h, 0.78f)
        }
        // Crashed alien hull buried in sand dune
        sh.setMaterial(0.28f, 0.36f, 0.46f, roughness = 0.26f, metallic = 0.84f)
        stack.push(); stack.translate(0f, 0.8f, -10.2f); stack.rotate(-22f, 0f, 0f, 1f); drawSphere(sh, stack, vpMatrix, 0f, 0f, 0f, 4.4f, 1.3f, 2.6f); stack.pop()
        drawSphere(sh, stack, vpMatrix, -8f, 0.8f, -13f, 9f, 3.2f, 5f)
    }

    private fun drawAlienBaseProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.14f, 0.22f, 0.38f, roughness = 0.24f, metallic = 0.86f)
        for (px in floatArrayOf(-5.6f, -2.8f, 2.8f, 5.6f)) {
            drawCone(sh, stack, vpMatrix, px, 2.4f, -5.2f, 0.9f, 4.8f, 0.9f)
        }
        val p = 0.72f + 0.28f * sin(t * 5f)
        sh.setMaterial(0.0f, 0.92f, 1.0f, roughness = 0.08f, emissiveG = 0.85f * p, emissiveB = 1.0f * p)
        drawSphere(sh, stack, vpMatrix, 0f, 2.8f, -6.8f, 1.8f, 1.8f, 0.8f)
    }

    private fun drawAlienLabProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Glowing stasis containment tanks with floating alien orbs
        for (tx in floatArrayOf(-4.4f, -1.6f, 1.6f, 4.4f)) {
            sh.setMaterial(0.14f, 0.24f, 0.28f, roughness = 0.22f, metallic = 0.88f)
            drawCylinder(sh, stack, vpMatrix, tx, 0.25f, -4.6f, 0.9f, 0.5f, 0.9f)
            drawCylinder(sh, stack, vpMatrix, tx, 3.65f, -4.6f, 0.9f, 0.5f, 0.9f)
            sh.setMaterial(0.18f, 0.98f, 0.78f, a = 0.48f, roughness = 0.08f, emissiveG = 0.72f, emissiveB = 0.56f)
            drawCylinder(sh, stack, vpMatrix, tx, 1.95f, -4.6f, 0.72f, 2.9f, 0.72f)
            val bob = sin(t * 2.5f + tx) * 0.22f
            sh.setMaterial(0.55f, 1.0f, 0.82f, roughness = 0.1f, emissiveR = 0.3f, emissiveG = 0.95f, emissiveB = 0.65f)
            drawSphere(sh, stack, vpMatrix, tx, 1.95f + bob, -4.6f, 0.38f, 0.48f, 0.38f)
        }
    }

    private fun drawSpaceshipProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.16f, 0.24f, 0.36f, roughness = 0.25f, metallic = 0.85f)
        for (px in floatArrayOf(-5.6f, -2.8f, 2.8f, 5.6f)) {
            drawBox(sh, stack, vpMatrix, px, 2.2f, -4.2f, 0.45f, 4.4f, 0.45f)
        }
        val pulse = 0.75f + 0.25f * sin(t * 5f)
        sh.setMaterial(0.0f, 0.90f, 1.0f, roughness = 0.1f, emissiveG = 0.85f * pulse, emissiveB = 1.0f * pulse)
        drawBox(sh, stack, vpMatrix, 0f, 3.9f, -4.2f, 11.8f, 0.22f, 0.22f)
        drawBox(sh, stack, vpMatrix, 0f, 0.45f, -3.5f, 11.4f, 0.10f, 0.10f)
        sh.setMaterial(1f, 1f, 1f, roughness = 0.1f, emissiveR = 1f, emissiveG = 1f, emissiveB = 1f)
        for (i in -6..6) {
            drawSphere(sh, stack, vpMatrix, i * 2.1f, 2.2f + (abs(i * 7) % 4) * 0.7f, -16f, 0.14f, 0.14f, 0.14f)
        }
    }

    private fun drawDarkForestProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.82f, 0.95f, 0.85f, roughness = 0.2f, emissiveR = 0.5f, emissiveG = 0.65f, emissiveB = 0.55f)
        drawSphere(sh, stack, vpMatrix, 0f, 6.5f, -18f, 2.2f, 2.2f, 1f)
        for (i in -4..4) {
            val px = i * 2.4f
            sh.setMaterial(0.16f, 0.11f, 0.08f, roughness = 0.9f)
            drawCylinder(sh, stack, vpMatrix, px, 2.1f, -6.2f - (abs(i) % 2) * 1.8f, 0.42f, 4.2f, 0.42f)
            sh.setMaterial(0.06f, 0.24f, 0.10f, roughness = 0.85f)
            drawSphere(sh, stack, vpMatrix, px, 4.4f, -6.2f - (abs(i) % 2) * 1.8f, 1.8f, 1.4f, 1.8f)
        }
        val glow = 0.65f + 0.35f * sin(t * 5f)
        sh.setMaterial(0.55f, 1.0f, 0.15f, roughness = 0.1f, emissiveR = 0.5f * glow, emissiveG = 1.0f * glow)
        for (i in -3..3) {
            drawSphere(sh, stack, vpMatrix, i * 2.0f + sin(t + i) * 0.4f, 1.6f + cos(t * 1.5f + i) * 0.5f, -4.0f, 0.12f, 0.12f, 0.12f)
        }
    }

    private fun drawTempleProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.42f, 0.36f, 0.30f, roughness = 0.82f)
        for (px in floatArrayOf(-5.2f, -2.6f, 2.6f, 5.2f)) {
            drawCylinder(sh, stack, vpMatrix, px, 2.1f, -5.0f, 0.45f, 4.2f, 0.45f)
            if (abs(px) > 4f) {
                val fl = 0.8f + 0.25f * sin(t * 11f + px)
                sh.setMaterial(1.0f, 0.55f, 0.08f, roughness = 0.1f, emissiveR = 1.0f * fl, emissiveG = 0.48f * fl)
                drawSphere(sh, stack, vpMatrix, px, 2.4f, -3.4f, 0.35f * fl, 0.45f * fl, 0.35f * fl)
                sh.setMaterial(0.42f, 0.36f, 0.30f, roughness = 0.82f)
                drawBox(sh, stack, vpMatrix, px, 1.0f, -3.4f, 0.65f, 2.0f, 0.65f)
            }
        }
        drawBox(sh, stack, vpMatrix, 0f, 4.35f, -5.0f, 11.6f, 0.55f, 0.9f)
    }

    private fun drawCrystalCaveProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Dark cave stalagmites + glowing blue/violet crystal clusters
        val p = 0.72f + 0.28f * sin(t * 3.8f)
        for (i in -4..4) {
            val px = i * 2.1f
            sh.setMaterial(0.16f, 0.18f, 0.28f, roughness = 0.82f)
            drawCone(sh, stack, vpMatrix, px, 2.2f, -6.2f, 1.0f, 4.4f, 1.0f)
            if (i % 2 == 0) {
                sh.setMaterial(0.36f, 0.68f, 1.0f, roughness = 0.12f, emissiveR = 0.22f * p, emissiveG = 0.52f * p, emissiveB = 0.95f * p)
                drawCone(sh, stack, vpMatrix, px * 0.8f, 1.1f, -4.4f, 0.48f, 2.2f, 0.48f)
            }
        }
    }

    private fun drawToxicSwampProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        for (i in -3..3) {
            val px = i * 2.8f
            sh.setMaterial(0.20f, 0.16f, 0.11f, roughness = 0.90f)
            drawCylinder(sh, stack, vpMatrix, px, 1.6f, -5.8f, 0.42f, 3.2f, 0.42f)
            sh.setMaterial(0.38f, 0.78f, 0.16f, a = 0.58f, roughness = 0.15f, emissiveG = 0.45f)
            drawSphere(sh, stack, vpMatrix, px + sin(t + i) * 0.3f, 0.18f, -4.2f, 1.4f, 0.32f, 1.2f)
        }
    }

    private fun drawDarkMonsterProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        for (px in floatArrayOf(-5.6f, -3.2f, 3.2f, 5.6f)) {
            sh.setMaterial(0.14f, 0.08f, 0.18f, roughness = 0.72f)
            drawBox(sh, stack, vpMatrix, px, 1.8f, -4.6f, 0.85f, 4.4f, 0.85f)
            sh.setMaterial(0.84f, 0.78f, 0.66f, roughness = 0.65f)
            stack.push(); stack.translate(px * 0.92f, 0.95f, -3.9f); stack.rotate(if (px < 0) -24f else 24f, 0f, 0f, 1f); stack.scale(0.26f, 1.9f, 0.26f); cone.draw(sh, stack, vpMatrix); stack.pop()
        }
        val pulse = 0.7f + 0.3f * sin(t * 3.8f)
        for (cx in floatArrayOf(-4.5f, 0f, 4.5f)) {
            sh.setMaterial(0.75f, 0.12f, 1.0f, roughness = 0.15f, emissiveR = 0.65f * pulse, emissiveG = 0.1f, emissiveB = 0.95f * pulse)
            drawCone(sh, stack, vpMatrix, cx, 0.9f, -5.8f, 0.55f, 1.9f, 0.55f)
        }
    }

    private fun drawAlienFortressProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.18f, 0.09f, 0.26f, roughness = 0.32f, metallic = 0.84f)
        for (px in floatArrayOf(-6.2f, -3.0f, 3.0f, 6.2f)) {
            drawBox(sh, stack, vpMatrix, px, 3.0f, -5.4f, 1.1f, 6.0f, 1.1f)
        }
        val p = 0.7f + 0.3f * sin(t * 6f)
        sh.setMaterial(1.0f, 0.16f, 0.48f, roughness = 0.1f, emissiveR = 1.0f * p, emissiveB = 0.45f * p)
        drawBox(sh, stack, vpMatrix, 0f, 4.6f, -5.4f, 12.6f, 0.26f, 0.26f)
    }

    private fun drawBiomechCityProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.22f, 0.16f, 0.28f, roughness = 0.38f, metallic = 0.72f)
        for (i in -4..4) {
            val px = i * 2.3f
            drawCylinder(sh, stack, vpMatrix, px, 2.6f, -6.2f, 0.56f, 5.2f, 0.56f)
            if (i % 2 == 0) {
                val g = 0.65f + 0.35f * sin(t * 4.5f + i)
                sh.setMaterial(0.32f, 1.0f, 0.62f, roughness = 0.12f, emissiveG = 0.85f * g, emissiveB = 0.45f * g)
                drawSphere(sh, stack, vpMatrix, px, 2.4f, -5.6f, 0.38f, 0.9f, 0.38f)
            }
        }
    }

    private fun drawCorruptedZoneProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        val p = 0.72f + 0.28f * sin(t * 5.2f)
        for (i in -3..3) {
            val px = i * 2.6f
            sh.setMaterial(0.16f, 0.04f, 0.12f, roughness = 0.72f)
            drawCone(sh, stack, vpMatrix, px, 2.0f, -5.6f, 0.92f, 4.2f, 0.92f)
            sh.setMaterial(1.0f, 0.08f, 0.32f, roughness = 0.1f, emissiveR = 0.95f * p, emissiveB = 0.28f * p)
            drawSphere(sh, stack, vpMatrix, px, 0.55f, -4.1f, 0.52f, 0.52f, 0.52f)
        }
    }

    private fun drawAlienPlanetProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.85f, 0.45f, 1.0f, roughness = 0.2f, emissiveR = 0.65f, emissiveG = 0.25f, emissiveB = 0.85f)
        drawSphere(sh, stack, vpMatrix, -6.5f, 6.2f, -18f, 2.4f, 2.4f, 1f)
        sh.setMaterial(0.35f, 0.95f, 1.0f, roughness = 0.2f, emissiveG = 0.65f, emissiveB = 0.85f)
        drawSphere(sh, stack, vpMatrix, 5.2f, 5.0f, -19f, 1.4f, 1.4f, 1f)
        val pulse = 0.75f + 0.25f * sin(t * 4f)
        for (i in -4..4) {
            if (i == 0) continue
            val px = i * 2.2f
            val h = 1.8f + (abs(i) % 3) * 0.9f
            sh.setMaterial(0.75f, 0.20f, 0.95f, roughness = 0.14f, emissiveR = 0.55f * pulse, emissiveB = 0.85f * pulse)
            drawCone(sh, stack, vpMatrix, px, h * 0.5f, -5.8f, 0.65f, h, 0.65f)
        }
    }

    private fun drawLavaProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        for (i in -4..4) {
            val px = i * 2.4f
            sh.setMaterial(0.14f, 0.08f, 0.08f, roughness = 0.72f)
            drawCone(sh, stack, vpMatrix, px, 1.9f, -6.5f, 1.1f, 3.8f, 1.1f)
        }
        sh.setMaterial(1.0f, 0.42f, 0.05f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.35f)
        for (i in 0..7) {
            val ey = ((t * 1.4f + i * 0.7f) % 4.5f)
            val ex = -5.5f + i * 1.6f + sin(t * 2f + i) * 0.3f
            drawSphere(sh, stack, vpMatrix, ex, ey, -3.8f, 0.12f, 0.12f, 0.12f)
        }
    }

    private fun drawCosmicProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Giant ringed planet + glowing golden constellations
        sh.setMaterial(0.42f, 0.32f, 0.88f, roughness = 0.2f, emissiveR = 0.25f, emissiveG = 0.18f, emissiveB = 0.65f)
        drawSphere(sh, stack, vpMatrix, 0f, 5.2f, -18f, 4.8f, 4.8f, 1.5f)
        sh.setMaterial(1.0f, 0.84f, 0.28f, a = 0.72f, roughness = 0.1f, emissiveR = 0.8f, emissiveG = 0.65f)
        drawBox(sh, stack, vpMatrix, 0f, 5.2f, -17.5f, 11.2f, 0.22f, 1.0f)
        sh.setMaterial(1f, 1f, 1f, roughness = 0.08f, emissiveR = 1f, emissiveG = 0.96f, emissiveB = 0.85f)
        for (i in -6..6) {
            drawSphere(sh, stack, vpMatrix, i * 2.2f, 2.0f + (abs(i * 5) % 5) * 0.9f, -15f, 0.18f, 0.18f, 0.18f)
        }
    }

    private fun drawFloatingFortressProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        val bob = sin(t * 1.4f) * 0.3f
        sh.setMaterial(0.32f, 0.36f, 0.50f, roughness = 0.38f, metallic = 0.72f)
        drawBox(sh, stack, vpMatrix, -6.2f, 2.6f + bob, -8.5f, 2.8f, 1.8f, 2.0f)
        drawBox(sh, stack, vpMatrix, 6.2f, 3.0f - bob, -8.5f, 2.8f, 1.8f, 2.0f)
        sh.setMaterial(1.0f, 0.80f, 0.20f, roughness = 0.15f, emissiveR = 0.9f, emissiveG = 0.68f)
        drawSphere(sh, stack, vpMatrix, -6.2f, 1.5f + bob, -8.5f, 0.9f, 0.4f, 0.9f)
        drawSphere(sh, stack, vpMatrix, 6.2f, 1.9f - bob, -8.5f, 0.9f, 0.4f, 0.9f)
    }

    private fun drawDimensionalRiftProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        val pulse = 0.75f + 0.25f * sin(t * 5.5f)
        sh.setMaterial(0.75f, 0.18f, 1.0f, a = 0.75f, roughness = 0.1f, emissiveR = 0.65f * pulse, emissiveB = 1.0f * pulse)
        drawSphere(sh, stack, vpMatrix, 0f, 3.6f, -10.5f, 4.2f, 4.8f, 0.5f)
        sh.setMaterial(0.0f, 0.92f, 1.0f, roughness = 0.08f, emissiveG = 0.9f * pulse, emissiveB = 1.0f * pulse)
        drawSphere(sh, stack, vpMatrix, 0f, 3.6f, -10.0f, 2.1f, 3.0f, 0.4f)
    }

    private fun drawFrozenProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.64f, 0.90f, 1.0f, a = 0.88f, roughness = 0.10f, metallic = 0.35f, emissiveB = 0.25f)
        for (i in -4..4) {
            if (i == 0) continue
            val h = 2.2f + (abs(i) % 3) * 1.2f
            drawCone(sh, stack, vpMatrix, i * 2.3f, h * 0.5f, -6.2f, 0.85f, h, 0.85f)
        }
        sh.setMaterial(0.95f, 0.98f, 1.0f, roughness = 0.2f, emissiveR = 0.5f, emissiveG = 0.5f, emissiveB = 0.6f)
        for (i in 0..9) {
            val sy = 4.8f - ((t * 1.2f + i * 0.5f) % 4.8f)
            val sx = -5.5f + i * 1.25f + sin(t + i) * 0.35f
            drawSphere(sh, stack, vpMatrix, sx, sy, -3.2f, 0.09f, 0.09f, 0.09f)
        }
    }

    private fun drawFinalBossProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        val pulse = 0.75f + 0.25f * sin(t * 4.5f)
        for (i in -3..3) {
            if (i == 0) continue
            val px = i * 2.5f
            sh.setMaterial(0.16f, 0.06f, 0.24f, roughness = 0.35f, metallic = 0.7f)
            drawBox(sh, stack, vpMatrix, px, 2.2f, -5.8f, 0.65f, 4.4f, 0.65f)
            sh.setMaterial(1.0f, 0.78f, 0.12f, roughness = 0.1f, emissiveR = 1.0f * pulse, emissiveG = 0.65f * pulse)
            drawSphere(sh, stack, vpMatrix, px, 4.6f, -5.8f, 0.36f, 0.36f, 0.36f)
        }
        sh.setMaterial(1.0f, 0.18f, 0.36f, roughness = 0.1f, emissiveR = 1.0f * pulse, emissiveB = 0.32f * pulse)
        drawSphere(sh, stack, vpMatrix, 0f, 3.4f, -9.5f, 2.2f, 2.2f, 0.4f)
    }

    private fun drawSkyline(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, r: Float, g: Float, b: Float) {
        for (i in -6..6) {
            val bx = i * 2.4f
            val bh = 4.2f + ((abs(i) * 3 + 2) % 5) * 1.4f
            sh.setMaterial(r, g, b, roughness = 0.78f)
            drawBox(sh, stack, vpMatrix, bx, bh * 0.5f - 0.5f, -13.5f, 1.9f, bh, 1.9f)
            if (i % 2 == 0) {
                sh.setMaterial(1.0f, 0.85f, 0.38f, roughness = 0.2f, emissiveR = 0.6f, emissiveG = 0.48f)
                drawBox(sh, stack, vpMatrix, bx, bh * 0.65f, -12.52f, 0.65f, 0.35f, 0.05f)
                drawBox(sh, stack, vpMatrix, bx, bh * 0.42f, -12.52f, 0.65f, 0.35f, 0.05f)
            }
        }
    }

    private fun drawBox(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(cx, cy, cz); stack.scale(sx, sy, sz); cube.draw(sh, stack, vpMatrix); stack.pop()
    }

    private fun drawSphere(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(cx, cy, cz); stack.scale(sx, sy, sz); sphere.draw(sh, stack, vpMatrix); stack.pop()
    }

    private fun drawCylinder(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(cx, cy, cz); stack.scale(sx, sy, sz); cylinder.draw(sh, stack, vpMatrix); stack.pop()
    }

    private fun drawCone(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        stack.push(); stack.translate(cx, cy, cz); stack.scale(sx, sy, sz); cone.draw(sh, stack, vpMatrix); stack.pop()
    }

    fun release() {
        ringMatMesh.release()
        outerFloorMesh.release()
        cube.release()
        sphere.release()
        cylinder.release()
        cone.release()
    }
}
