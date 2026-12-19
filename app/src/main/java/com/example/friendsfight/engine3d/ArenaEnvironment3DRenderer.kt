package com.example.friendsfight.engine3d

import com.example.friendsfight.game.ArenaTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders 12 distinct 3D fighting environments with custom lighting, sky/fog,
 * floor textures, and animated 3D architectural/atmospheric props.
 */
class ArenaEnvironment3DRenderer(private val textures: TextureManager) {
    private val ringMatMesh = MeshPrimitives.createGroundPlane(11.6f, 6.8f)
    private val outerFloorMesh = MeshPrimitives.createGroundPlane(44f, 28f)
    private val cube = MeshPrimitives.createUnitCube()
    private val sphere = MeshPrimitives.createUnitSphere(10, 14)
    private val cylinder = MeshPrimitives.createUnitCylinder(14)
    private val cone = MeshPrimitives.createConeMesh()

    fun getClearColor(theme: ArenaTheme): FloatArray = when (theme) {
        ArenaTheme.CITY_ARENA -> floatArrayOf(0.46f, 0.72f, 0.95f) // Bright sunlit Dhaka sky (Image 2)
        ArenaTheme.ROOFTOP -> floatArrayOf(0.05f, 0.07f, 0.16f)
        ArenaTheme.FACTORY -> floatArrayOf(0.11f, 0.09f, 0.08f)
        ArenaTheme.UNDERGROUND -> floatArrayOf(0.05f, 0.03f, 0.07f)
        ArenaTheme.DESERT -> floatArrayOf(0.74f, 0.50f, 0.28f)
        ArenaTheme.ALIEN_SPACESHIP -> floatArrayOf(0.02f, 0.06f, 0.14f)
        ArenaTheme.ALIEN_PLANET -> floatArrayOf(0.12f, 0.04f, 0.22f)
        ArenaTheme.DARK_FOREST -> floatArrayOf(0.03f, 0.08f, 0.06f)
        ArenaTheme.ANCIENT_TEMPLE -> floatArrayOf(0.10f, 0.08f, 0.06f)
        ArenaTheme.DARK_MONSTER_ARENA -> floatArrayOf(0.06f, 0.02f, 0.09f)
        ArenaTheme.LAVA_BATTLEFIELD -> floatArrayOf(0.14f, 0.03f, 0.02f)
        ArenaTheme.FROZEN_BATTLEFIELD -> floatArrayOf(0.38f, 0.62f, 0.84f)
        ArenaTheme.FINAL_BOSS_ARENA -> floatArrayOf(0.08f, 0.01f, 0.12f)
    }

    fun applyLighting(sh: LitShaderProgram, theme: ArenaTheme, camX: Float, camY: Float, camZ: Float) {
        when (theme) {
            ArenaTheme.DESERT -> sh.setLighting(2.2f, 6.5f, 3.0f, 1.30f, 1.16f, 0.88f, 0.65f, 0.52f, 0.34f, 0.30f, 0.22f, 0.12f, 1.0f, 0.84f, 0.45f, camX, camY, camZ, 0.72f, 0.48f, 0.26f, 0.020f)
            ArenaTheme.ALIEN_SPACESHIP -> sh.setLighting(0f, 5.5f, 3.5f, 0.92f, 1.12f, 1.32f, 0.22f, 0.42f, 0.72f, 0.08f, 0.16f, 0.28f, 0.0f, 0.90f, 1.0f, camX, camY, camZ, 0.02f, 0.08f, 0.18f, 0.026f)
            ArenaTheme.ALIEN_PLANET -> sh.setLighting(-2.0f, 5.8f, 3.2f, 1.15f, 0.86f, 1.30f, 0.38f, 0.18f, 0.58f, 0.16f, 0.08f, 0.26f, 0.90f, 0.32f, 1.0f, camX, camY, camZ, 0.14f, 0.05f, 0.24f, 0.024f)
            ArenaTheme.DARK_FOREST -> sh.setLighting(-1.5f, 5.2f, 3.8f, 0.86f, 1.08f, 0.92f, 0.16f, 0.32f, 0.22f, 0.08f, 0.14f, 0.09f, 0.45f, 1.0f, 0.42f, camX, camY, camZ, 0.03f, 0.09f, 0.06f, 0.034f)
            ArenaTheme.DARK_MONSTER_ARENA -> sh.setLighting(0.5f, 4.8f, 3.2f, 1.05f, 0.72f, 1.18f, 0.24f, 0.10f, 0.36f, 0.12f, 0.04f, 0.16f, 0.75f, 0.22f, 1.0f, camX, camY, camZ, 0.07f, 0.02f, 0.10f, 0.032f)
            ArenaTheme.LAVA_BATTLEFIELD -> sh.setLighting(1.5f, 4.2f, 3.0f, 1.32f, 0.82f, 0.56f, 0.38f, 0.14f, 0.08f, 0.48f, 0.14f, 0.04f, 1.0f, 0.42f, 0.12f, camX, camY, camZ, 0.16f, 0.04f, 0.02f, 0.026f)
            ArenaTheme.FROZEN_BATTLEFIELD -> sh.setLighting(2.5f, 6.2f, 3.2f, 1.18f, 1.24f, 1.32f, 0.52f, 0.72f, 0.94f, 0.28f, 0.46f, 0.66f, 0.72f, 0.94f, 1.0f, camX, camY, camZ, 0.42f, 0.66f, 0.88f, 0.018f)
            ArenaTheme.FINAL_BOSS_ARENA -> sh.setLighting(0f, 6.0f, 3.0f, 1.28f, 0.96f, 1.15f, 0.36f, 0.12f, 0.48f, 0.22f, 0.06f, 0.18f, 1.0f, 0.78f, 0.18f, camX, camY, camZ, 0.09f, 0.02f, 0.14f, 0.024f)
            ArenaTheme.CITY_ARENA -> sh.setLighting(2.8f, 6.4f, 3.6f, 1.28f, 1.20f, 1.04f, 0.52f, 0.78f, 0.98f, 0.34f, 0.30f, 0.24f, 1.0f, 0.92f, 0.74f, camX, camY, camZ, 0.56f, 0.78f, 0.94f, 0.014f)
            else -> sh.setLighting(1.5f, 5.5f, 3.5f, 1.15f, 1.06f, 0.96f, 0.34f, 0.38f, 0.62f, 0.14f, 0.12f, 0.22f, 0.25f, 0.72f, 1.0f, camX, camY, camZ, 0.05f, 0.05f, 0.14f, 0.026f)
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

        // Outer ambient ground / ocean / lava / void floor
        when (theme) {
            ArenaTheme.LAVA_BATTLEFIELD -> {
                val glow = 0.7f + 0.25f * sin(elapsedTime * 3.5f)
                sh.setMaterial(0.95f, 0.32f, 0.06f, roughness = 0.25f, emissiveR = 0.85f * glow, emissiveG = 0.22f * glow)
            }
            ArenaTheme.FROZEN_BATTLEFIELD -> sh.setMaterial(0.45f, 0.72f, 0.92f, roughness = 0.12f, metallic = 0.45f)
            ArenaTheme.DESERT -> sh.setMaterial(0.68f, 0.48f, 0.26f, roughness = 0.92f)
            ArenaTheme.DARK_FOREST -> sh.setMaterial(0.05f, 0.12f, 0.07f, roughness = 0.90f)
            else -> sh.setMaterial(0.06f, 0.07f, 0.14f, roughness = 0.45f, metallic = 0.25f)
        }
        stack.push()
        stack.translate(0f, -0.45f, -2f)
        outerFloorMesh.draw(sh, stack, vpMatrix)
        stack.pop()

        // Elevated combat platform
        sh.setMaterial(0.14f, 0.16f, 0.24f, roughness = 0.45f, metallic = 0.35f)
        drawBox(sh, stack, vpMatrix, 0f, -0.24f, 0f, 12.0f, 0.44f, 7.2f)

        // Textured combat mat
        sh.setMaterial(
            1f, 1f, 1f,
            roughness = if (theme == ArenaTheme.FROZEN_BATTLEFIELD) 0.14f else 0.42f,
            metallic = if (theme == ArenaTheme.ALIEN_SPACESHIP) 0.42f else 0.12f,
            textureId = matTex
        )
        stack.push()
        stack.translate(0f, 0.002f, 0f)
        ringMatMesh.draw(sh, stack, vpMatrix)
        stack.pop()

        when (theme) {
            ArenaTheme.CITY_ARENA -> drawCityArenaProps(sh, stack, vpMatrix)
            ArenaTheme.ROOFTOP -> drawRooftopProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FACTORY -> drawFactoryProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.UNDERGROUND -> drawUndergroundProps(sh, stack, vpMatrix)
            ArenaTheme.DESERT -> drawDesertProps(sh, stack, vpMatrix)
            ArenaTheme.ALIEN_SPACESHIP -> drawSpaceshipProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ALIEN_PLANET -> drawAlienPlanetProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.DARK_FOREST -> drawDarkForestProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.ANCIENT_TEMPLE -> drawTempleProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.DARK_MONSTER_ARENA -> drawDarkMonsterProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.LAVA_BATTLEFIELD -> drawLavaProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FROZEN_BATTLEFIELD -> drawFrozenProps(sh, stack, vpMatrix, elapsedTime)
            ArenaTheme.FINAL_BOSS_ARENA -> drawFinalBossProps(sh, stack, vpMatrix, elapsedTime)
        }
    }

    private fun drawCityArenaProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Sunlit Dhaka concrete courtyard (Image 2): Bangla Run mural wall, barrels, wooden crates & skyline
        val wallTex = textures.getBanglaRunWallTexture()
        sh.setMaterial(0.98f, 0.96f, 0.92f, roughness = 0.88f, textureId = wallTex)
        drawBox(sh, stack, vpMatrix, -3.1f, 1.85f, -4.6f, 4.6f, 3.7f, 0.36f)
        // Weathered industrial perimeter wall extending right
        sh.setMaterial(0.64f, 0.62f, 0.56f, roughness = 0.90f)
        drawBox(sh, stack, vpMatrix, 2.8f, 1.65f, -4.6f, 7.6f, 3.3f, 0.34f)
        // Rust wire fence / steel posts on top of wall
        sh.setMaterial(0.32f, 0.34f, 0.38f, roughness = 0.45f, metallic = 0.72f)
        for (px in floatArrayOf(-5.2f, -1.0f, 1.8f, 4.6f, 6.4f)) {
            drawBox(sh, stack, vpMatrix, px, 2.2f, -4.45f, 0.16f, 4.4f, 0.16f)
        }
        // Blue steel oil drums (left & center-right, matching Image 2)
        sh.setMaterial(0.14f, 0.38f, 0.68f, roughness = 0.38f, metallic = 0.65f)
        for (bx in floatArrayOf(-4.2f, -3.45f, 2.4f)) {
            drawCylinder(sh, stack, vpMatrix, bx, 0.54f, -3.8f, 0.62f, 1.08f, 0.62f)
        }
        // Wooden shipping crates
        sh.setMaterial(0.62f, 0.42f, 0.24f, roughness = 0.86f)
        drawBox(sh, stack, vpMatrix, 4.2f, 0.52f, -3.65f, 1.1f, 1.04f, 1.0f)
        drawBox(sh, stack, vpMatrix, 5.25f, 0.40f, -3.55f, 0.85f, 0.80f, 0.85f)
        drawBox(sh, stack, vpMatrix, 4.4f, 1.38f, -3.70f, 0.76f, 0.68f, 0.76f)
        // Roadside lush green trees peeking over the courtyard wall
        sh.setMaterial(0.18f, 0.52f, 0.18f, roughness = 0.85f)
        for (tx in floatArrayOf(-6.2f, -1.8f, 3.6f, 6.8f)) {
            drawSphere(sh, stack, vpMatrix, tx, 4.2f, -5.8f, 2.8f, 2.2f, 2.0f)
        }
        // Warm sunlit Dhaka apartment buildings in background
        drawSkyline(sh, stack, vpMatrix, 0.70f, 0.66f, 0.58f)
    }

    private fun drawRooftopProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Safety railing posts & neon rooftop billboard
        sh.setMaterial(0.28f, 0.32f, 0.38f, roughness = 0.35f, metallic = 0.75f)
        for (i in -5..5) {
            drawBox(sh, stack, vpMatrix, i * 1.1f, 0.55f, -3.4f, 0.08f, 1.1f, 0.08f)
        }
        drawBox(sh, stack, vpMatrix, 0f, 1.05f, -3.4f, 11.4f, 0.07f, 0.07f)
        // Glowing neon Dhaka sign frame
        val pulse = 0.7f + 0.3f * sin(t * 3.5f)
        sh.setMaterial(0.0f, 0.85f, 1.0f, roughness = 0.1f, emissiveG = 0.7f * pulse, emissiveB = 1.0f * pulse)
        drawBox(sh, stack, vpMatrix, 0f, 2.75f, -5.8f, 5.2f, 0.9f, 0.18f)
        drawSkyline(sh, stack, vpMatrix, 0.06f, 0.09f, 0.20f)
    }

    private fun drawFactoryProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        sh.setMaterial(0.32f, 0.24f, 0.18f, roughness = 0.45f, metallic = 0.7f)
        for (px in floatArrayOf(-5.6f, -2.8f, 2.8f, 5.6f)) {
            drawBox(sh, stack, vpMatrix, px, 2.4f, -4.4f, 0.42f, 4.8f, 0.42f)
        }
        // Overhead industrial crane beam & orange warning beacons
        drawBox(sh, stack, vpMatrix, 0f, 4.6f, -4.4f, 12.8f, 0.45f, 0.5f)
        val blink = 0.5f + 0.5f * sin(t * 6f)
        sh.setMaterial(1.0f, 0.48f, 0.0f, roughness = 0.1f, emissiveR = 1.0f * blink, emissiveG = 0.45f * blink)
        drawSphere(sh, stack, vpMatrix, -4.8f, 4.95f, -4.4f, 0.32f, 0.32f, 0.32f)
        drawSphere(sh, stack, vpMatrix, 4.8f, 4.95f, -4.4f, 0.32f, 0.32f, 0.32f)
        // Smokestacks
        sh.setMaterial(0.45f, 0.22f, 0.16f, roughness = 0.8f)
        drawCylinder(sh, stack, vpMatrix, -4.5f, 2.5f, -9.5f, 0.7f, 6.0f, 0.7f)
        drawCylinder(sh, stack, vpMatrix, 4.5f, 2.5f, -9.5f, 0.7f, 6.0f, 0.7f)
    }

    private fun drawUndergroundProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        sh.setMaterial(0.22f, 0.22f, 0.26f, roughness = 0.4f, metallic = 0.8f)
        for (px in floatArrayOf(-5.6f, 0f, 5.6f)) {
            drawCylinder(sh, stack, vpMatrix, px, 1.8f, -3.5f, 0.20f, 3.6f, 0.20f)
        }
        for (y in floatArrayOf(0.8f, 1.5f, 2.2f, 2.9f)) {
            drawBox(sh, stack, vpMatrix, 0f, y, -3.5f, 11.4f, 0.04f, 0.04f)
        }
        // Hanging spotlight
        sh.setMaterial(1.0f, 0.92f, 0.70f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.85f, emissiveB = 0.45f)
        drawSphere(sh, stack, vpMatrix, 0f, 4.4f, 0f, 0.55f, 0.22f, 0.55f)
    }

    private fun drawDesertProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Blazing sun
        sh.setMaterial(1.0f, 0.88f, 0.36f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.82f, emissiveB = 0.3f)
        drawSphere(sh, stack, vpMatrix, 5.5f, 6.5f, -18f, 2.8f, 2.8f, 1.0f)
        // Sandstone pillars & desert dunes
        sh.setMaterial(0.68f, 0.48f, 0.28f, roughness = 0.88f)
        for (i in -3..3) {
            if (i == 0) continue
            val px = i * 2.6f
            val h = 2.4f + (abs(i) % 3) * 1.1f
            drawBox(sh, stack, vpMatrix, px, h * 0.5f, -6.5f, 0.78f, h, 0.78f)
        }
        drawSphere(sh, stack, vpMatrix, -8f, 0.8f, -13f, 9f, 3.2f, 5f)
        drawSphere(sh, stack, vpMatrix, 8f, 1.1f, -15f, 10f, 3.8f, 5f)
    }

    private fun drawSpaceshipProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Metallic sci-fi ribs & glowing cyan plasma conduits
        sh.setMaterial(0.16f, 0.24f, 0.36f, roughness = 0.25f, metallic = 0.85f)
        for (px in floatArrayOf(-5.6f, -2.8f, 2.8f, 5.6f)) {
            drawBox(sh, stack, vpMatrix, px, 2.2f, -4.2f, 0.45f, 4.4f, 0.45f)
        }
        val pulse = 0.75f + 0.25f * sin(t * 5f)
        sh.setMaterial(0.0f, 0.90f, 1.0f, roughness = 0.1f, emissiveG = 0.85f * pulse, emissiveB = 1.0f * pulse)
        drawBox(sh, stack, vpMatrix, 0f, 3.9f, -4.2f, 11.8f, 0.22f, 0.22f)
        drawBox(sh, stack, vpMatrix, 0f, 0.45f, -3.5f, 11.4f, 0.10f, 0.10f)
        // Stars outside viewport
        sh.setMaterial(1f, 1f, 1f, roughness = 0.1f, emissiveR = 1f, emissiveG = 1f, emissiveB = 1f)
        for (i in -6..6) {
            drawSphere(sh, stack, vpMatrix, i * 2.1f, 2.2f + (abs(i * 7) % 4) * 0.7f, -16f, 0.14f, 0.14f, 0.14f)
        }
    }

    private fun drawAlienPlanetProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Twin moons
        sh.setMaterial(0.85f, 0.45f, 1.0f, roughness = 0.2f, emissiveR = 0.65f, emissiveG = 0.25f, emissiveB = 0.85f)
        drawSphere(sh, stack, vpMatrix, -6.5f, 6.2f, -18f, 2.4f, 2.4f, 1f)
        sh.setMaterial(0.35f, 0.95f, 1.0f, roughness = 0.2f, emissiveG = 0.65f, emissiveB = 0.85f)
        drawSphere(sh, stack, vpMatrix, 5.2f, 5.0f, -19f, 1.4f, 1.4f, 1f)
        // Glowing purple/cyan crystal spires
        val pulse = 0.75f + 0.25f * sin(t * 4f)
        for (i in -4..4) {
            if (i == 0) continue
            val px = i * 2.2f
            val h = 1.8f + (abs(i) % 3) * 0.9f
            sh.setMaterial(0.75f, 0.20f, 0.95f, roughness = 0.14f, emissiveR = 0.55f * pulse, emissiveB = 0.85f * pulse)
            drawCone(sh, stack, vpMatrix, px, h * 0.5f, -5.8f, 0.65f, h, 0.65f)
        }
    }

    private fun drawDarkForestProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Moon + twisted dark trees + glowing fireflies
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
            // Flickering brazier fire on front pedestals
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

    private fun drawLavaProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Obsidian volcanic spikes & rising glowing magma embers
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

    private fun drawFrozenProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Translucent glacier ice crystal spires + falling snowflakes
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
        // Central Omega Ring behind boss
        sh.setMaterial(1.0f, 0.18f, 0.36f, roughness = 0.1f, emissiveR = 1.0f * pulse, emissiveB = 0.32f * pulse)
        drawSphere(sh, stack, vpMatrix, 0f, 3.4f, -9.5f, 2.2f, 2.2f, 0.4f)
    }

    private fun drawDarkMonsterProps(sh: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, t: Float) {
        // Obsidian monster pit monoliths, jagged bone spikes & pulsing toxic crystals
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
        sh.setMaterial(0.20f, 0.04f, 0.24f, a = 0.38f, roughness = 0.9f, emissiveR = 0.15f, emissiveB = 0.28f)
        drawSphere(sh, stack, vpMatrix, sin(t * 0.8f) * 2.5f, 0.3f, -4.2f, 4.2f, 0.6f, 2.2f)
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
