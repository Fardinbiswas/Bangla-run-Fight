package com.example.friendsfight.engine3d

import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.ObstacleType
import com.example.friendsfight.game.PowerUpType
import com.example.friendsfight.game.RunnerState
import com.example.friendsfight.game.TrainCarriage
import com.example.friendsfight.game.TrainKind
import com.example.friendsfight.game.TrainMovement
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders genuine multi-part 3D vehicles, obstacles, coins, power-ups, AVI dog,
 * and city architecture/props with realistic proportions, wheels, windows, and lighting.
 */
class WorldProps3DRenderer(private val textures: TextureManager) {
    private val cube = MeshPrimitives.createUnitCube()
    private val sphere = MeshPrimitives.createUnitSphere(10, 14)
    private val cylinder = MeshPrimitives.createUnitCylinder(14)
    private val wheel = MeshPrimitives.createWheelMesh()
    private val coinMesh = MeshPrimitives.createCoinMesh()
    private val cone = MeshPrimitives.createConeMesh()

    fun drawObstacle(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        type: ObstacleType,
        worldX: Float,
        worldZ: Float,
        variant: Int = 0
    ) {
        stack.push()
        stack.translate(worldX, 0f, worldZ)
        stack.scale(1.12f, 1.12f, 1.12f)

        // Contact ground shadow
        drawGroundShadow(shader, stack, vpMatrix,
            sx = when (type) {
                ObstacleType.BUS -> 1.85f
                ObstacleType.CAR -> 1.65f
                ObstacleType.TRUCK -> 1.95f
                ObstacleType.OVERHEAD_SIGN -> 2.15f
                else -> 1.35f
            },
            sz = when (type) {
                ObstacleType.BUS, ObstacleType.TRUCK -> 4.2f
                ObstacleType.CAR -> 3.0f
                else -> 1.4f
            }
        )

        when (type) {
            ObstacleType.BUS -> draw3DBus(shader, stack, vpMatrix)
            ObstacleType.CAR -> draw3DCar(shader, stack, vpMatrix, variant)
            ObstacleType.TRUCK -> draw3DTruck(shader, stack, vpMatrix)
            ObstacleType.CNG -> draw3DCng(shader, stack, vpMatrix)
            ObstacleType.RICKSHAW -> draw3DRickshaw(shader, stack, vpMatrix)
            ObstacleType.BICYCLE -> draw3DBicycleObstacle(shader, stack, vpMatrix)
            ObstacleType.MOTORCYCLE -> draw3DMotorcycleObstacle(shader, stack, vpMatrix)
            ObstacleType.TRACTOR -> draw3DTractorObstacle(shader, stack, vpMatrix)
            ObstacleType.BARRIER -> draw3DBarrier(shader, stack, vpMatrix)
            ObstacleType.OVERHEAD_SIGN -> draw3DOverheadSign(shader, stack, vpMatrix)
            ObstacleType.RAILWAY_BARRIER -> draw3DRailwayBarrier(shader, stack, vpMatrix)
            ObstacleType.TRACK_CRATE -> draw3DTrackCrate(shader, stack, vpMatrix)
            ObstacleType.STATION_OVERHEAD -> draw3DStationOverhead(shader, stack, vpMatrix)
        }

        stack.pop()
    }

    private fun draw3DBus(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Wheels (4 wheels)
        for (wx in floatArrayOf(-0.82f, 0.82f)) {
            for (wz in floatArrayOf(-1.15f, 1.15f)) {
                drawWheelWithRim(shader, stack, vpMatrix, wx, 0.34f, wz, 0.68f)
            }
        }
        // Main BRTC-inspired red & green lower/upper bus hull
        shader.setMaterial(0.80f, 0.14f, 0.16f, roughness = 0.36f, metallic = 0.15f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.35f, 0f, 1.72f, 1.85f, 3.85f)
        // Green center stripe band
        shader.setMaterial(0.10f, 0.52f, 0.24f, roughness = 0.42f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.92f, 0f, 1.75f, 0.36f, 3.88f)
        // Roof & AC pods
        shader.setMaterial(0.88f, 0.88f, 0.92f, roughness = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.31f, 0f, 1.62f, 0.12f, 3.65f)
        shader.setMaterial(0.72f, 0.74f, 0.78f, roughness = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.42f, -0.4f, 0.95f, 0.16f, 1.35f)
        // Panoramic front windshield (facing +Z toward camera/player)
        shader.setMaterial(0.14f, 0.28f, 0.38f, roughness = 0.12f, metallic = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.72f, 1.93f, 1.50f, 0.68f, 0.04f)
        // Side passenger windows
        for (wz in floatArrayOf(-1.2f, -0.4f, 0.4f, 1.2f)) {
            drawBoxPart(shader, stack, vpMatrix, -0.87f, 1.72f, wz, 0.03f, 0.52f, 0.62f)
            drawBoxPart(shader, stack, vpMatrix, 0.87f, 1.72f, wz, 0.03f, 0.52f, 0.62f)
        }
        // Destination LED board
        shader.setMaterial(1.0f, 0.82f, 0.15f, roughness = 0.2f, emissiveR = 0.65f, emissiveG = 0.50f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.16f, 1.94f, 0.95f, 0.16f, 0.04f)
        // Glowing headlights & bumper
        shader.setMaterial(1.0f, 0.96f, 0.72f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.85f, emissiveB = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -0.58f, 0.62f, 1.94f, 0.24f, 0.15f, 0.05f)
        drawBoxPart(shader, stack, vpMatrix, 0.58f, 0.62f, 1.94f, 0.24f, 0.15f, 0.05f)
        shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.4f, metallic = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.44f, 1.95f, 1.74f, 0.16f, 0.10f)
    }

    private fun draw3DCar(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, variant: Int) {
        val bodyColors = arrayOf(
            floatArrayOf(0.12f, 0.36f, 0.76f), // Metallic Blue
            floatArrayOf(0.84f, 0.86f, 0.90f), // Pearl Silver
            floatArrayOf(0.72f, 0.12f, 0.18f), // Crimson Sedan
            floatArrayOf(0.14f, 0.48f, 0.42f)  // Deep Teal
        )
        val col = bodyColors[variant % bodyColors.size]
        for (wx in floatArrayOf(-0.68f, 0.68f)) {
            for (wz in floatArrayOf(-0.88f, 0.88f)) {
                drawWheelWithRim(shader, stack, vpMatrix, wx, 0.26f, wz, 0.52f)
            }
        }
        // Lower chassis + sculpted hood + trunk
        shader.setMaterial(col[0], col[1], col[2], roughness = 0.16f, metallic = 0.62f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.54f, 0f, 1.48f, 0.46f, 2.86f)
        // Sloped front hood & upper cabin
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.72f, 0.92f, 1.38f, 0.16f, 0.92f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.00f, -0.10f, 1.24f, 0.48f, 1.46f)
        // Crisp dark window frame trim & tinted glass
        shader.setMaterial(0.06f, 0.08f, 0.10f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.00f, -0.10f, 1.26f, 0.42f, 1.38f)
        shader.setMaterial(0.14f, 0.26f, 0.38f, roughness = 0.06f, metallic = 0.85f)
        stack.push()
        stack.translate(0f, 0.98f, 0.68f)
        stack.rotate(-30f, 1f, 0f, 0f)
        stack.scale(1.16f, 0.44f, 0.05f)
        cube.draw(shader, stack, vpMatrix)
        stack.pop()
        drawBoxPart(shader, stack, vpMatrix, -0.64f, 0.99f, -0.10f, 0.04f, 0.34f, 1.18f)
        drawBoxPart(shader, stack, vpMatrix, 0.64f, 0.99f, -0.10f, 0.04f, 0.34f, 1.18f)
        // Side-view mirrors
        shader.setMaterial(col[0] * 0.9f, col[1] * 0.9f, col[2] * 0.9f, roughness = 0.22f, metallic = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -0.78f, 0.82f, 0.46f, 0.14f, 0.10f, 0.10f)
        drawBoxPart(shader, stack, vpMatrix, 0.78f, 0.82f, 0.46f, 0.14f, 0.10f, 0.10f)
        // Chrome grille, bumper & bright headlights + license plate
        shader.setMaterial(0.12f, 0.12f, 0.14f, roughness = 0.35f, metallic = 0.7f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.48f, 1.44f, 0.66f, 0.22f, 0.06f)
        shader.setMaterial(0.82f, 0.84f, 0.88f, roughness = 0.18f, metallic = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.34f, 1.45f, 1.46f, 0.10f, 0.08f)
        shader.setMaterial(1.0f, 0.96f, 0.78f, roughness = 0.08f, emissiveR = 0.95f, emissiveG = 0.90f, emissiveB = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, -0.54f, 0.56f, 1.44f, 0.26f, 0.14f, 0.05f)
        drawBoxPart(shader, stack, vpMatrix, 0.54f, 0.56f, 1.44f, 0.26f, 0.14f, 0.05f)
    }

    private fun draw3DTruck(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        for (wx in floatArrayOf(-0.84f, 0.84f)) {
            for (wz in floatArrayOf(-1.25f, 1.15f)) {
                drawWheelWithRim(shader, stack, vpMatrix, wx, 0.36f, wz, 0.72f)
            }
        }
        // Colorful Bangladeshi truck cab (front +Z)
        shader.setMaterial(0.12f, 0.42f, 0.72f, roughness = 0.35f, metallic = 0.3f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.10f, 1.15f, 1.68f, 1.38f, 1.18f)
        // Iconic decorative Bangladeshi truck crown arch above cab
        shader.setMaterial(0.92f, 0.16f, 0.24f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.92f, 1.25f, 1.62f, 0.28f, 0.24f)
        shader.setMaterial(0.0f, 0.76f, 0.45f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.92f, 1.38f, 1.24f, 0.14f, 0.05f)
        // Cab windshield
        shader.setMaterial(0.14f, 0.25f, 0.34f, roughness = 0.12f, metallic = 0.7f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.42f, 1.75f, 1.44f, 0.48f, 0.04f)
        // Decorative yellow/orange bumper & ribbed cargo container
        shader.setMaterial(0.86f, 0.52f, 0.12f, roughness = 0.58f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.38f, -0.72f, 1.78f, 1.78f, 2.55f)
        shader.setMaterial(0.08f, 0.56f, 0.28f, roughness = 0.50f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.40f, -0.72f, 1.81f, 0.26f, 2.48f)
        shader.setMaterial(0.95f, 0.78f, 0.12f, roughness = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.48f, 1.76f, 1.72f, 0.20f, 0.08f)
        // Headlights
        shader.setMaterial(1.0f, 0.94f, 0.70f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.85f, emissiveB = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -0.58f, 0.72f, 1.75f, 0.24f, 0.16f, 0.05f)
        drawBoxPart(shader, stack, vpMatrix, 0.58f, 0.72f, 1.75f, 0.24f, 0.16f, 0.05f)
    }

    private fun draw3DCng(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // 3 wheels (2 rear + 1 front)
        drawWheelWithRim(shader, stack, vpMatrix, -0.58f, 0.22f, -0.55f, 0.44f)
        drawWheelWithRim(shader, stack, vpMatrix, 0.58f, 0.22f, -0.55f, 0.44f)
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.22f, 0.68f, 0.44f)
        // Dhaka green lower body
        shader.setMaterial(0.08f, 0.50f, 0.22f, roughness = 0.35f, metallic = 0.2f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.64f, -0.08f, 1.20f, 0.62f, 1.48f)
        // Tapered front cowling
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.62f, 0.66f, 0.76f, 0.56f, 0.45f)
        // Bright yellow/gold canopy roof
        shader.setMaterial(0.95f, 0.78f, 0.10f, roughness = 0.52f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.24f, -0.05f, 1.18f, 0.58f, 1.45f)
        // Windshield + center headlight
        shader.setMaterial(0.65f, 0.88f, 0.95f, a = 0.75f, roughness = 0.10f, metallic = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.15f, 0.68f, 0.82f, 0.42f, 0.04f)
        shader.setMaterial(1.0f, 0.96f, 0.65f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.88f)
        stack.push()
        stack.translate(0f, 0.64f, 0.90f)
        stack.scale(0.18f, 0.18f, 0.10f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun draw3DRickshaw(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Large rear spoked wheels + front wheel
        drawWheelWithRim(shader, stack, vpMatrix, -0.58f, 0.34f, -0.45f, 0.68f)
        drawWheelWithRim(shader, stack, vpMatrix, 0.58f, 0.34f, -0.45f, 0.68f)
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.28f, 0.65f, 0.56f)
        // Vibrant Bangladeshi rickshaw seat & frame
        shader.setMaterial(0.86f, 0.22f, 0.14f, roughness = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.62f, -0.35f, 1.02f, 0.42f, 0.78f)
        // Folding colorful hood
        shader.setMaterial(0.96f, 0.74f, 0.08f, roughness = 0.55f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.12f, -0.45f, 1.04f, 0.62f, 0.72f)
        // Cyan/gold traditional trim stripe
        shader.setMaterial(0.0f, 0.74f, 0.83f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.18f, -0.08f, 1.06f, 0.14f, 0.06f)
        // Frame & handlebars forward
        shader.setMaterial(0.15f, 0.16f, 0.18f, roughness = 0.35f, metallic = 0.7f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0.15f, 0.14f, 0.12f, 1.05f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.78f, 0.58f, 0.54f, 0.06f, 0.06f)
    }

    private fun draw3DBarrier(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Steel A-frame legs
        shader.setMaterial(0.24f, 0.26f, 0.30f, roughness = 0.45f, metallic = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, -0.68f, 0.42f, 0f, 0.12f, 0.84f, 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0.68f, 0.42f, 0f, 0.12f, 0.84f, 0.45f)
        // Red & white high-visibility striped beam
        shader.setMaterial(0.88f, 0.14f, 0.16f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.66f, 0f, 1.72f, 0.34f, 0.14f)
        shader.setMaterial(0.96f, 0.96f, 0.98f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, -0.42f, 0.66f, 0f, 0.28f, 0.35f, 0.15f)
        drawBoxPart(shader, stack, vpMatrix, 0.42f, 0.66f, 0f, 0.28f, 0.35f, 0.15f)
        // Glowing amber hazard beacons
        shader.setMaterial(1.0f, 0.68f, 0.0f, roughness = 0.15f, emissiveR = 0.95f, emissiveG = 0.58f)
        stack.push()
        stack.translate(-0.68f, 0.90f, 0f)
        stack.scale(0.14f, 0.14f, 0.14f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.push()
        stack.translate(0.68f, 0.90f, 0f)
        stack.scale(0.14f, 0.14f, 0.14f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun draw3DOverheadSign(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Steel support pillars (left & right of lane)
        shader.setMaterial(0.54f, 0.60f, 0.66f, roughness = 0.35f, metallic = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, -0.96f, 1.25f, 0f, 0.14f, 2.50f, 0.14f)
        drawBoxPart(shader, stack, vpMatrix, 0.96f, 1.25f, 0f, 0.14f, 2.50f, 0.14f)
        // High signboard (clearance below y=1.35m for sliding!)
        shader.setMaterial(0.06f, 0.30f, 0.68f, roughness = 0.30f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.98f, 0f, 1.92f, 0.88f, 0.12f)
        // Yellow warning bottom strip + white border frame
        shader.setMaterial(1.0f, 0.82f, 0.08f, roughness = 0.35f, emissiveR = 0.25f, emissiveG = 0.20f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.56f, 0.02f, 1.94f, 0.10f, 0.13f)
        shader.setMaterial(0.95f, 0.95f, 0.98f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.40f, 0.02f, 1.94f, 0.07f, 0.13f)
    }

    /**
     * Renders rideable 3D Motorcycle, Bicycle, or Jetpack attached to the runner.
     */
    fun drawActiveVehicleOrGear(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        powerUp: PowerUpType,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        laneTilt: Float,
        animTime: Float
    ) {
        stack.push()
        stack.translate(worldX, worldY, worldZ)
        stack.rotate(-laneTilt * 20f, 0f, 0f, 1f)

        when (powerUp) {
            PowerUpType.MOTORBIKE -> {
                // Sport motorcycle
                drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.28f, -0.62f, 0.56f)
                drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.28f, 0.65f, 0.56f)
                // Engine & chassis
                shader.setMaterial(0.14f, 0.15f, 0.18f, roughness = 0.35f, metallic = 0.75f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.46f, 0f, 0.32f, 0.34f, 0.88f)
                // Glossy red sports tank & cowling
                shader.setMaterial(0.86f, 0.12f, 0.16f, roughness = 0.18f, metallic = 0.45f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.72f, 0.18f, 0.36f, 0.28f, 0.76f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.62f, -0.36f, 0.28f, 0.16f, 0.55f)
                // Handlebars & headlight
                shader.setMaterial(0.75f, 0.78f, 0.82f, roughness = 0.25f, metallic = 0.85f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.88f, 0.42f, 0.68f, 0.05f, 0.06f)
                // Exhaust pipes
                drawBoxPart(shader, stack, vpMatrix, -0.22f, 0.32f, -0.35f, 0.08f, 0.08f, 0.65f)
                drawBoxPart(shader, stack, vpMatrix, 0.22f, 0.32f, -0.35f, 0.08f, 0.08f, 0.65f)
                // Bright headlight
                shader.setMaterial(1.0f, 0.96f, 0.72f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.88f)
                stack.push()
                stack.translate(0f, 0.74f, 0.62f)
                stack.scale(0.18f, 0.14f, 0.10f)
                sphere.draw(shader, stack, vpMatrix)
                stack.pop()
            }
            PowerUpType.BICYCLE -> {
                drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.30f, -0.58f, 0.60f)
                drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.30f, 0.58f, 0.60f)
                // Metallic blue diamond frame
                shader.setMaterial(0.10f, 0.48f, 0.84f, roughness = 0.28f, metallic = 0.65f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.56f, 0f, 0.08f, 0.07f, 1.05f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.64f, -0.18f, 0.07f, 0.46f, 0.07f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.66f, 0.42f, 0.07f, 0.52f, 0.07f)
                // Saddle & handlebars
                shader.setMaterial(0.12f, 0.12f, 0.14f, roughness = 0.65f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.90f, -0.20f, 0.18f, 0.06f, 0.26f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0.92f, 0.40f, 0.58f, 0.04f, 0.05f)
            }
            PowerUpType.JETPACK -> {
                // Twin brushed-metal booster tanks + animated plasma thruster cones
                shader.setMaterial(0.32f, 0.40f, 0.48f, roughness = 0.25f, metallic = 0.85f)
                drawBoxPart(shader, stack, vpMatrix, -0.14f, 1.12f, -0.22f, 0.16f, 0.46f, 0.16f)
                drawBoxPart(shader, stack, vpMatrix, 0.14f, 1.12f, -0.22f, 0.16f, 0.46f, 0.16f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 1.18f, -0.18f, 0.38f, 0.24f, 0.12f)
                val flicker = 0.35f + 0.15f * sin(animTime * 28f)
                shader.setMaterial(1.0f, 0.42f, 0.08f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.55f, emissiveB = 0.1f)
                for (fx in floatArrayOf(-0.14f, 0.14f)) {
                    stack.push()
                    stack.translate(fx, 0.86f - flicker * 0.5f, -0.22f)
                    stack.rotate(180f, 1f, 0f, 0f)
                    stack.scale(0.12f, flicker, 0.12f)
                    cone.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
            }
            else -> {}
        }
        stack.pop()
    }

    fun drawCoin(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        animTime: Float,
        id: Long,
        isGolden: Boolean = false
    ) {
        val bob = sin(animTime * 5f + id * 0.7f) * 0.08f
        val spin = (animTime * 190f + id * 35f) % 360f
        if (worldY < 0.2f) {
            drawGroundShadowAt(shader, stack, vpMatrix, worldX, worldZ, if (isGolden) 0.50f else 0.36f, if (isGolden) 0.50f else 0.36f)
        }

        stack.push()
        stack.translate(worldX, 0.54f + worldY + bob, worldZ)
        stack.rotate(spin, 0f, 1f, 0f)
        val sc = if (isGolden) 1.02f else 0.68f
        stack.scale(sc, sc, sc)
        if (isGolden) {
            shader.setMaterial(
                1.0f, 0.94f, 0.28f,
                roughness = 0.10f,
                metallic = 0.95f,
                emissiveR = 0.72f,
                emissiveG = 0.58f,
                emissiveB = 0.08f,
                textureId = textures.getCoinTexture()
            )
        } else {
            shader.setMaterial(
                1.0f, 0.85f, 0.18f,
                roughness = 0.18f,
                metallic = 0.88f,
                emissiveR = 0.25f,
                emissiveG = 0.18f,
                textureId = textures.getCoinTexture()
            )
        }
        coinMesh.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    fun drawPowerUpOrb(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        type: PowerUpType,
        worldX: Float,
        worldZ: Float,
        animTime: Float,
        worldY: Float = 0f
    ) {
        val bob = sin(animTime * 4f) * 0.12f
        val spin = (animTime * 110f) % 360f
        if (worldY < 0.2f) {
            drawGroundShadowAt(shader, stack, vpMatrix, worldX, worldZ, 0.65f, 0.65f)
        }

        stack.push()
        stack.translate(worldX, 0.76f + worldY + bob, worldZ)
        stack.rotate(spin, 0f, 1f, 0f)

        val (r, g, b) = when (type) {
            PowerUpType.MOTORBIKE -> Triple(0.94f, 0.22f, 0.32f)
            PowerUpType.BICYCLE -> Triple(0.18f, 0.76f, 0.32f)
            PowerUpType.JETPACK -> Triple(0.0f, 0.85f, 1.0f)
            PowerUpType.COIN_MAGNET -> Triple(1.0f, 0.18f, 0.36f)
            PowerUpType.SCORE_MULTIPLIER -> Triple(1.0f, 0.78f, 0.0f)
            PowerUpType.SHIELD -> Triple(0.18f, 0.74f, 1.0f)
            PowerUpType.SUPER_JUMP -> Triple(0.42f, 1.0f, 0.28f)
            PowerUpType.SPEED_BOOST -> Triple(1.0f, 0.45f, 0.08f)
            PowerUpType.RAILWAY_BONUS -> Triple(0.84f, 0.26f, 1.0f)
        }
        // Glowing outer energy ring
        shader.setMaterial(1.0f, 0.84f, 0.12f, roughness = 0.2f, metallic = 0.85f, emissiveR = 0.45f, emissiveG = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0f, 0.78f, 0.09f, 0.09f)
        drawBoxPart(shader, stack, vpMatrix, 0f, -0.42f, 0f, 0.78f, 0.09f, 0.09f)
        drawBoxPart(shader, stack, vpMatrix, -0.39f, 0f, 0f, 0.09f, 0.78f, 0.09f)
        drawBoxPart(shader, stack, vpMatrix, 0.39f, 0f, 0f, 0.09f, 0.78f, 0.09f)
        // Core emblem orb
        shader.setMaterial(r, g, b, roughness = 0.16f, metallic = 0.45f, emissiveR = r * 0.65f, emissiveG = g * 0.65f, emissiveB = b * 0.65f)
        stack.scale(0.58f, 0.58f, 0.58f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    fun drawAviDog(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        runnerState: RunnerState,
        animTime: Float
    ) {
        val runCycle = sin(animTime * 18f)
        val tailWag = sin(animTime * 14f) * 28f
        val bodyBounce = kotlin.math.abs(cos(animTime * 18f)) * 0.05f
        val yaw = if (runnerState == RunnerState.CAUGHT_BY_DOG) 180f else 180f

        drawGroundShadowAt(shader, stack, vpMatrix, worldX, worldZ, 0.65f, 1.05f)

        stack.push()
        stack.translate(worldX, bodyBounce, worldZ)
        stack.rotate(yaw, 0f, 1f, 0f)

        // Torso (warm brown dog fur)
        shader.setMaterial(0.56f, 0.36f, 0.22f, roughness = 0.85f)
        stack.push()
        stack.translate(0f, 0.40f, 0f)
        stack.scale(0.32f, 0.28f, 0.66f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Red collar
        shader.setMaterial(0.88f, 0.14f, 0.14f, roughness = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.48f, 0.26f, 0.26f, 0.10f, 0.10f)

        // Head + snout + nose + floppy dark ears
        shader.setMaterial(0.56f, 0.36f, 0.22f, roughness = 0.82f)
        stack.push()
        stack.translate(0f, 0.56f, 0.36f)
        stack.scale(0.26f, 0.24f, 0.28f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
        // Muzzle
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.52f, 0.50f, 0.14f, 0.11f, 0.16f)
        // Nose & eyes
        shader.setMaterial(0.08f, 0.08f, 0.08f, roughness = 0.2f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.55f, 0.58f, 0.06f, 0.05f, 0.04f)
        // Floppy ears
        shader.setMaterial(0.32f, 0.20f, 0.12f, roughness = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, -0.14f, 0.54f, 0.34f, 0.06f, 0.18f, 0.10f)
        drawBoxPart(shader, stack, vpMatrix, 0.14f, 0.54f, 0.34f, 0.06f, 0.18f, 0.10f)

        // 4 animated legs
        shader.setMaterial(0.42f, 0.26f, 0.16f, roughness = 0.85f)
        val legs = arrayOf(
            floatArrayOf(-0.11f, 0.22f, 0.22f, runCycle * 32f),
            floatArrayOf(0.11f, 0.22f, 0.22f, -runCycle * 32f),
            floatArrayOf(-0.11f, 0.22f, -0.22f, -runCycle * 32f),
            floatArrayOf(0.11f, 0.22f, -0.22f, runCycle * 32f)
        )
        for (l in legs) {
            stack.push()
            stack.translate(l[0], 0.30f, l[2])
            stack.rotate(l[3], 1f, 0f, 0f)
            stack.translate(0f, -0.14f, 0f)
            stack.scale(0.08f, 0.28f, 0.08f)
            cube.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Wagging tail
        stack.push()
        stack.translate(0f, 0.46f, -0.32f)
        stack.rotate(tailWag, 0f, 1f, 0f)
        stack.rotate(-38f, 1f, 0f, 0f)
        stack.translate(0f, 0.14f, 0f)
        stack.scale(0.06f, 0.28f, 0.06f)
        cube.draw(shader, stack, vpMatrix)
        stack.pop()

        stack.pop()
    }

    /**
     * Renders distinct 3D roadside architecture and natural details per city.
     */
    fun drawRoadsideProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        city: CityType,
        worldX: Float,
        worldZ: Float,
        index: Int,
        animTime: Float
    ) {
        stack.push()
        stack.translate(worldX, 0f, worldZ)
        stack.scale(1.12f, 1.12f, 1.12f)

        when (city) {
            CityType.DHAKA -> {
                // Urban textured towers & shops + streetlights
                val h = 4.6f + (index % 4) * 1.5f
                val isLeft = worldX < 0f
                val bOffset = if (isLeft) -2.4f else 2.4f
                val colors = arrayOf(
                    floatArrayOf(0.92f, 0.80f, 0.72f),
                    floatArrayOf(0.76f, 0.82f, 0.92f),
                    floatArrayOf(0.94f, 0.72f, 0.64f),
                    floatArrayOf(0.80f, 0.84f, 0.78f)
                )
                val c = colors[index % colors.size]
                val facadeTex = textures.getBuildingFacadeTexture()
                shader.setMaterial(c[0], c[1], c[2], roughness = 0.62f, textureId = facadeTex)
                drawBoxPart(shader, stack, vpMatrix, bOffset, h * 0.5f, 0f, 3.6f, h, 4.2f)
                // Ground-floor shop awning + neon Dhaka signboard
                shader.setMaterial(0.88f, 0.20f, 0.24f, roughness = 0.48f)
                drawBoxPart(shader, stack, vpMatrix, bOffset + (if (isLeft) 1.5f else -1.5f), 1.65f, 0f, 0.90f, 0.24f, 3.9f)
                val signX = bOffset + (if (isLeft) 1.85f else -1.85f)
                shader.setMaterial(0.0f, 0.88f, 1.0f, roughness = 0.1f, emissiveG = 0.65f, emissiveB = 0.90f)
                drawBoxPart(shader, stack, vpMatrix, signX, 2.35f, 0f, 0.12f, 0.46f, 2.2f)
                // Rooftop parapet trim
                shader.setMaterial(0.28f, 0.30f, 0.36f, roughness = 0.65f)
                drawBoxPart(shader, stack, vpMatrix, bOffset, h + 0.14f, 0f, 3.72f, 0.28f, 4.32f)
                // Tall streetlamp near curb
                shader.setMaterial(0.32f, 0.36f, 0.42f, roughness = 0.35f, metallic = 0.78f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 2.2f, 0f, 0.11f, 4.4f, 0.11f)
                val armDir = if (isLeft) 0.55f else -0.55f
                drawBoxPart(shader, stack, vpMatrix, armDir, 4.35f, 0f, 1.1f, 0.08f, 0.08f)
                shader.setMaterial(1.0f, 0.92f, 0.62f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.85f, emissiveB = 0.4f)
                drawBoxPart(shader, stack, vpMatrix, armDir * 1.8f, 4.28f, 0f, 0.30f, 0.12f, 0.20f)
            }
            CityType.RAJBARI -> {
                // Lush rural Bangladeshi greenery, big mango/banyan trees & village houses
                val isTree = index % 3 != 0
                if (isTree) {
                    shader.setMaterial(0.38f, 0.25f, 0.15f, roughness = 0.9f)
                    stack.push()
                    stack.translate(0f, 1.4f, 0f)
                    stack.scale(0.36f, 2.8f, 0.36f)
                    cylinder.draw(shader, stack, vpMatrix)
                    stack.pop()
                    shader.setMaterial(0.14f, 0.50f, 0.18f, roughness = 0.82f)
                    stack.push()
                    stack.translate(0f, 3.1f, 0f)
                    stack.scale(2.1f, 1.75f, 2.1f)
                    sphere.draw(shader, stack, vpMatrix)
                    stack.pop()
                    shader.setMaterial(0.22f, 0.62f, 0.22f, roughness = 0.80f)
                    stack.push()
                    stack.translate(0.4f, 3.6f, 0.3f)
                    stack.scale(1.35f, 1.25f, 1.35f)
                    sphere.draw(shader, stack, vpMatrix)
                    stack.pop()
                } else {
                    // Bangladeshi village tin-roof cottage with warm lit window
                    val isLeft = worldX < 0f
                    val bx = if (isLeft) -1.8f else 1.8f
                    shader.setMaterial(0.84f, 0.78f, 0.66f, roughness = 0.85f)
                    drawBoxPart(shader, stack, vpMatrix, bx, 1.0f, 0f, 2.6f, 2.0f, 3.0f)
                    shader.setMaterial(1.0f, 0.86f, 0.42f, roughness = 0.2f, emissiveR = 0.55f, emissiveG = 0.42f)
                    drawBoxPart(shader, stack, vpMatrix, bx + (if (isLeft) 1.32f else -1.32f), 1.1f, 0f, 0.05f, 0.55f, 0.65f)
                    shader.setMaterial(0.68f, 0.24f, 0.18f, roughness = 0.55f, metallic = 0.35f)
                    stack.push()
                    stack.translate(bx, 2.45f, 0f)
                    stack.scale(3.1f, 1.0f, 3.3f)
                    cone.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
            }
            CityType.GAZIPUR -> {
                // Industrial factories, brick kiln chimneys & roadside trees
                val isLeft = worldX < 0f
                val bx = if (isLeft) -2.4f else 2.4f
                if (index % 2 == 0) {
                    shader.setMaterial(0.46f, 0.50f, 0.54f, roughness = 0.72f)
                    drawBoxPart(shader, stack, vpMatrix, bx, 1.8f, 0f, 3.8f, 3.6f, 4.4f)
                    shader.setMaterial(0.88f, 0.52f, 0.12f, roughness = 0.5f)
                    drawBoxPart(shader, stack, vpMatrix, bx, 3.65f, 0f, 3.9f, 0.25f, 4.5f)
                    // Tall brick chimney
                    shader.setMaterial(0.58f, 0.26f, 0.18f, roughness = 0.85f)
                    stack.push()
                    stack.translate(bx, 4.6f, -1.2f)
                    stack.scale(0.65f, 4.2f, 0.65f)
                    cylinder.draw(shader, stack, vpMatrix)
                    stack.pop()
                    // Rising smoke puff
                    val drift = sin(animTime * 2f + index) * 0.35f
                    shader.setMaterial(0.82f, 0.84f, 0.86f, a = 0.55f, roughness = 0.95f)
                    stack.push()
                    stack.translate(bx + drift, 7.1f, -1.2f)
                    stack.scale(1.1f, 0.85f, 1.1f)
                    sphere.draw(shader, stack, vpMatrix)
                    stack.pop()
                } else {
                    // Roadside tree + orange industrial safety bollard
                    shader.setMaterial(0.36f, 0.24f, 0.16f, roughness = 0.9f)
                    drawBoxPart(shader, stack, vpMatrix, 0f, 1.1f, 0f, 0.28f, 2.2f, 0.28f)
                    shader.setMaterial(0.18f, 0.46f, 0.20f, roughness = 0.82f)
                    stack.push()
                    stack.translate(0f, 2.4f, 0f)
                    stack.scale(1.6f, 1.5f, 1.6f)
                    sphere.draw(shader, stack, vpMatrix)
                    stack.pop()
                }
            }
            CityType.BANGLADESHI_VILLAGE -> {
                drawVillageRoadsideProp(shader, stack, vpMatrix, worldX, index, animTime, datePalmOnly = false, paddyMode = false)
            }
        }
        stack.pop()
    }

    fun drawVillageRoadsideProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        index: Int,
        animTime: Float,
        datePalmOnly: Boolean,
        paddyMode: Boolean
    ) {
        val isLeft = worldX < 0f
        val sideSign = if (isLeft) -1f else 1f
        val sway = sin(animTime * 1.8f + index * 0.7f) * 3.5f

        stack.push()
        stack.translate(worldX, 0f, 0f)

        if (datePalmOnly) {
            // Iconic Bangladeshi Date Palm Road: graceful ringed date palms lining BOTH sides
            drawDatePalmTree(shader, stack, vpMatrix, sideSign * 0.25f, 0f, sideSign, sway)
            if (index % 2 == 0) {
                drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 1.6f, 1.2f)
                drawBananaTree(shader, stack, vpMatrix, sideSign * 2.8f, -1.6f, sway)
            }
            stack.pop()
            return
        }

        if (paddyMode) {
            // Open green paddy fields, narrow irrigation canals & scattered distant rural huts/palms
            val waterTex = textures.getWaterTexture()
            shader.setMaterial(0.65f, 0.86f, 0.92f, roughness = 0.14f, metallic = 0.3f, textureId = waterTex)
            drawBoxPart(shader, stack, vpMatrix, sideSign * 0.55f, 0.02f, 0f, 1.1f, 0.04f, 11.8f) // irrigation canal
            if (index % 3 == 0) {
                drawTallPalmTree(shader, stack, vpMatrix, sideSign * 5.2f, 0f, sway)
            } else if (index % 3 == 1) {
                drawMudHouse(shader, stack, vpMatrix, sideSign * 7.8f, 0f, isLeft)
            } else {
                drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 1.4f, 0f)
            }
            stack.pop()
            return
        }

        // Classic Bangladeshi Village mix: coconut trees, banana trees, bamboo groves, mud houses, tin-roof houses, tea shop & pond
        when (index % 8) {
            0 -> drawCoconutTree(shader, stack, vpMatrix, sideSign * 0.6f, 0f, sideSign, sway)
            1 -> drawMudHouse(shader, stack, vpMatrix, sideSign * 2.6f, 0f, isLeft)
            2 -> drawBambooGrove(shader, stack, vpMatrix, sideSign * 1.2f, 0f, sway)
            3 -> drawTinRoofHouse(shader, stack, vpMatrix, sideSign * 2.8f, 0f, isLeft)
            4 -> drawDatePalmTree(shader, stack, vpMatrix, sideSign * 0.45f, 0f, sideSign, sway)
            5 -> drawBananaTree(shader, stack, vpMatrix, sideSign * 0.9f, 0f, sway)
            6 -> drawVillageTeaShop(shader, stack, vpMatrix, sideSign * 2.2f, 0f, isLeft)
            else -> drawVillagePond(shader, stack, vpMatrix, sideSign * 3.8f, 0f)
        }
        drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * -0.1f, 2.2f)
        stack.pop()
    }

    private fun drawDatePalmTree(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sideSign: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        // Curved notched date-palm trunk (5 stacked segments)
        var cx = 0f
        var cy = 0f
        for (s in 0..4) {
            val tilt = -sideSign * (s * 0.08f)
            shader.setMaterial(if (s % 2 == 0) 0.36f else 0.28f, if (s % 2 == 0) 0.24f else 0.18f, 0.14f, roughness = 0.92f)
            stack.push()
            stack.translate(cx, cy + 0.48f, 0f)
            stack.rotate(-sideSign * (6f + s * 3f), 0f, 0f, 1f)
            stack.scale(0.32f - s * 0.025f, 1.02f, 0.32f - s * 0.025f)
            cylinder.draw(shader, stack, vpMatrix)
            stack.pop()
            cx += tilt * 1.4f
            cy += 0.92f
        }
        // Arched crown of 8 feather fronds
        stack.push()
        stack.translate(cx, cy + 0.1f, 0f)
        stack.rotate(sway, 0f, 0f, 1f)
        for (f in 0..7) {
            val yaw = f * 45f
            shader.setMaterial(0.16f + (f % 2) * 0.05f, 0.50f + (f % 2) * 0.08f, 0.16f, roughness = 0.78f)
            stack.push()
            stack.rotate(yaw, 0f, 1f, 0f)
            stack.rotate(36f, 1f, 0f, 0f)
            stack.translate(0f, 0.05f, 1.05f)
            stack.scale(0.34f, 0.08f, 2.2f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        // Hanging amber dates cluster under crown
        shader.setMaterial(0.76f, 0.38f, 0.10f, roughness = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, -0.22f, 0.2f, 0.26f, 0.32f, 0.26f)
        stack.pop()
        stack.pop()
    }

    private fun drawCoconutTree(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sideSign: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.42f, 0.30f, 0.20f, roughness = 0.9f)
        stack.push()
        stack.translate(-sideSign * 0.4f, 2.6f, 0f)
        stack.rotate(sideSign * 10f, 0f, 0f, 1f)
        stack.scale(0.26f, 5.4f, 0.26f)
        cylinder.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.push()
        stack.translate(-sideSign * 0.85f, 5.1f, 0f)
        stack.rotate(sway * 1.1f, 0f, 0f, 1f)
        for (f in 0..6) {
            shader.setMaterial(0.14f, 0.56f, 0.18f, roughness = 0.78f)
            stack.push()
            stack.rotate(f * 51.4f, 0f, 1f, 0f)
            stack.rotate(28f, 1f, 0f, 0f)
            stack.translate(0f, 0f, 1.25f)
            stack.scale(0.36f, 0.08f, 2.5f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        // Green coconuts
        shader.setMaterial(0.28f, 0.54f, 0.14f, roughness = 0.55f)
        for (cx in floatArrayOf(-0.18f, 0.18f, 0f)) {
            stack.push(); stack.translate(cx, -0.22f, 0.16f); stack.scale(0.18f, 0.20f, 0.18f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }
        stack.pop()
        stack.pop()
    }

    private fun drawTallPalmTree(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.30f, 0.22f, 0.16f, roughness = 0.92f)
        stack.push(); stack.translate(0f, 3.0f, 0f); stack.scale(0.30f, 6.0f, 0.30f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.12f, 0.44f, 0.16f, roughness = 0.8f)
        stack.push(); stack.translate(0f, 6.0f, 0f); stack.rotate(sway, 0f, 0f, 1f); stack.scale(2.1f, 1.25f, 2.1f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawBananaTree(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.38f, 0.58f, 0.22f, roughness = 0.72f)
        stack.push(); stack.translate(0f, 1.05f, 0f); stack.scale(0.20f, 2.1f, 0.20f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(0f, 2.0f, 0f); stack.rotate(sway * 0.7f, 0f, 0f, 1f)
        for (i in 0..4) {
            shader.setMaterial(0.22f, 0.68f, 0.20f, roughness = 0.68f)
            stack.push()
            stack.rotate(i * 72f, 0f, 1f, 0f)
            stack.rotate(24f, 1f, 0f, 0f)
            stack.translate(0f, 0.1f, 0.85f)
            stack.scale(0.46f, 0.05f, 1.65f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.pop()
        stack.pop()
    }

    private fun drawBambooGrove(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        for (b in 0..4) {
            val ox = (b - 2) * 0.32f
            val oz = ((b % 2) - 0.5f) * 0.45f
            shader.setMaterial(0.34f, 0.56f, 0.18f, roughness = 0.6f)
            stack.push(); stack.translate(ox, 2.2f, oz); stack.rotate(sway * 0.5f + (b - 2) * 2.5f, 0f, 0f, 1f); stack.scale(0.11f, 4.4f, 0.11f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        }
        shader.setMaterial(0.18f, 0.52f, 0.16f, roughness = 0.82f)
        stack.push(); stack.translate(0f, 4.0f, 0f); stack.scale(1.8f, 1.15f, 1.6f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawMudHouse(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, isLeft: Boolean) {
        stack.push()
        stack.translate(x, 0f, z)
        // Earthy mud walls
        shader.setMaterial(0.68f, 0.50f, 0.34f, roughness = 0.94f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.95f, 0f, 2.8f, 1.9f, 3.2f)
        // Bamboo-framed doorway facing road
        shader.setMaterial(0.24f, 0.14f, 0.08f, roughness = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, if (isLeft) 1.41f else -1.41f, 0.65f, 0f, 0.06f, 1.25f, 0.72f)
        // Thatched golden straw roof
        shader.setMaterial(0.76f, 0.60f, 0.28f, roughness = 0.92f)
        stack.push(); stack.translate(0f, 2.4f, 0f); stack.scale(3.4f, 1.15f, 3.7f); cone.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawTinRoofHouse(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, isLeft: Boolean) {
        stack.push()
        stack.translate(x, 0f, z)
        // Painted plaster walls (soft pastel rural Bangladesh home)
        shader.setMaterial(0.86f, 0.84f, 0.76f, roughness = 0.82f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.05f, 0f, 3.0f, 2.1f, 3.4f)
        // Blue/teal wooden shutters
        shader.setMaterial(0.14f, 0.44f, 0.58f, roughness = 0.7f)
        drawBoxPart(shader, stack, vpMatrix, if (isLeft) 1.52f else -1.52f, 1.1f, -0.7f, 0.06f, 0.62f, 0.58f)
        drawBoxPart(shader, stack, vpMatrix, if (isLeft) 1.52f else -1.52f, 1.1f, 0.7f, 0.06f, 0.62f, 0.58f)
        // Corrugated steel tin roof (shiny metallic sheen!)
        shader.setMaterial(0.68f, 0.72f, 0.78f, roughness = 0.34f, metallic = 0.78f)
        stack.push(); stack.translate(0f, 2.55f, 0f); stack.scale(3.5f, 0.95f, 3.9f); cone.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawVillageTeaShop(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, isLeft: Boolean) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.46f, 0.30f, 0.18f, roughness = 0.86f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.9f, 0f, 2.2f, 1.8f, 2.6f)
        // Bright blue/green tarp awning
        shader.setMaterial(0.08f, 0.52f, 0.68f, roughness = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, if (isLeft) 0.9f else -0.9f, 1.65f, 0f, 1.4f, 0.12f, 2.9f)
        // Warm glowing evening bulb inside stall
        shader.setMaterial(1.0f, 0.88f, 0.42f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.78f, emissiveB = 0.25f)
        stack.push(); stack.translate(if (isLeft) 1.05f else -1.05f, 1.38f, 0f); stack.scale(0.16f, 0.16f, 0.16f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawVillagePond(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        val waterTex = textures.getWaterTexture()
        shader.setMaterial(0.60f, 0.86f, 0.90f, roughness = 0.12f, metallic = 0.35f, textureId = waterTex)
        stack.push(); stack.translate(x, 0.02f, z); stack.scale(4.6f, 0.05f, 5.8f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        // Green lily pads
        shader.setMaterial(0.18f, 0.58f, 0.22f, roughness = 0.75f)
        for (ox in floatArrayOf(-0.8f, 0.6f, -0.2f)) {
            stack.push(); stack.translate(x + ox, 0.06f, z + ox * 1.1f); stack.scale(0.45f, 0.03f, 0.45f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }
    }

    private fun drawVillageGrassTuft(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        shader.setMaterial(0.20f, 0.58f, 0.18f, roughness = 0.88f)
        stack.push(); stack.translate(x, 0.18f, z); stack.scale(0.75f, 0.38f, 0.85f); sphere.draw(shader, stack, vpMatrix); stack.pop()
    }

    private fun draw3DBicycleObstacle(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.38f, -0.68f, 0.72f)
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.38f, 0.68f, 0.72f)
        shader.setMaterial(0.12f, 0.48f, 0.86f, roughness = 0.30f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.72f, 0f, 0.08f, 0.09f, 1.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.86f, -0.52f, 0.08f, 0.72f, 0.08f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.05f, 0.52f, 0.68f, 0.07f, 0.07f) // handlebar
        shader.setMaterial(0.10f, 0.10f, 0.12f, roughness = 0.8f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.96f, -0.22f, 0.24f, 0.10f, 0.30f) // seat
        // Small bamboo basket on front
        shader.setMaterial(0.72f, 0.54f, 0.26f, roughness = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.92f, 0.78f, 0.36f, 0.24f, 0.28f)
    }

    private fun draw3DMotorcycleObstacle(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.38f, -0.78f, 0.76f)
        drawWheelWithRim(shader, stack, vpMatrix, 0f, 0.38f, 0.78f, 0.76f)
        shader.setMaterial(0.84f, 0.16f, 0.18f, roughness = 0.28f, metallic = 0.55f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.78f, 0f, 0.38f, 0.44f, 1.48f)
        shader.setMaterial(0.14f, 0.14f, 0.16f, roughness = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.96f, -0.35f, 0.34f, 0.16f, 0.68f) // seat
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.12f, 0.62f, 0.82f, 0.08f, 0.08f) // handlebar
        shader.setMaterial(1.0f, 0.95f, 0.72f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.88f, emissiveB = 0.5f)
        stack.push(); stack.translate(0f, 0.94f, 0.86f); stack.scale(0.18f, 0.18f, 0.10f); sphere.draw(shader, stack, vpMatrix); stack.pop()
    }

    private fun draw3DTractorObstacle(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Agricultural tractor: huge rear tires + smaller front tires + emerald hood + canopy
        for (wx in floatArrayOf(-0.88f, 0.88f)) {
            drawWheelWithRim(shader, stack, vpMatrix, wx, 0.58f, -0.82f, 1.16f)
            drawWheelWithRim(shader, stack, vpMatrix, wx * 0.88f, 0.34f, 1.05f, 0.68f)
        }
        shader.setMaterial(0.14f, 0.56f, 0.22f, roughness = 0.42f, metallic = 0.32f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.05f, 0.45f, 1.08f, 0.78f, 1.95f) // engine hood
        shader.setMaterial(0.16f, 0.16f, 0.18f, roughness = 0.65f, metallic = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.15f, -0.78f, 1.38f, 0.96f, 0.92f) // driver seat deck
        // Sun roof canopy & supports
        drawBoxPart(shader, stack, vpMatrix, -0.62f, 1.85f, -0.78f, 0.08f, 1.2f, 0.08f)
        drawBoxPart(shader, stack, vpMatrix, 0.62f, 1.85f, -0.78f, 0.08f, 1.2f, 0.08f)
        shader.setMaterial(0.92f, 0.76f, 0.12f, roughness = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.48f, -0.78f, 1.52f, 0.10f, 1.35f)
        // Exhaust stack
        shader.setMaterial(0.28f, 0.28f, 0.30f, roughness = 0.3f, metallic = 0.8f)
        drawBoxPart(shader, stack, vpMatrix, 0.42f, 1.72f, 0.95f, 0.10f, 0.85f, 0.10f)
        // Headlights
        shader.setMaterial(1.0f, 0.96f, 0.68f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.85f, emissiveB = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, -0.34f, 1.05f, 1.44f, 0.18f, 0.16f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.34f, 1.05f, 1.44f, 0.18f, 0.16f, 0.06f)
    }

    fun drawRiverBoat(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, worldX: Float, worldZ: Float, animTime: Float) {
        val bob = sin(animTime * 2.5f + worldX) * 0.08f
        stack.push()
        stack.translate(worldX, -1.42f + bob, worldZ)
        shader.setMaterial(0.36f, 0.20f, 0.10f, roughness = 0.75f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.15f, 0f, 3.2f, 0.35f, 0.95f)
        // Curved Bangladeshi Nouka bamboo canopy
        shader.setMaterial(0.82f, 0.66f, 0.36f, roughness = 0.8f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.55f, 0f, 1.5f, 0.55f, 0.85f)
        stack.pop()
    }

    fun drawRailwayTracks(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, segZ: Float, laneSpacing: Float) {
        // Wooden sleepers & dual steel rails along all 3 lanes
        shader.setMaterial(0.32f, 0.22f, 0.14f, roughness = 0.94f)
        for (szOff in -5..5) {
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.02f, segZ + szOff * 1.08f, laneSpacing * 3.1f, 0.04f, 0.22f)
        }
        shader.setMaterial(0.68f, 0.72f, 0.76f, roughness = 0.25f, metallic = 0.88f)
        for (lane in -1..1) {
            val lx = lane * laneSpacing
            drawBoxPart(shader, stack, vpMatrix, lx - 0.68f, 0.06f, segZ, 0.10f, 0.08f, 12.1f)
            drawBoxPart(shader, stack, vpMatrix, lx + 0.68f, 0.06f, segZ, 0.10f, 0.08f, 12.1f)
        }
    }

    fun draw3DTrainCarriage(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        carriage: TrainCarriage,
        worldX: Float,
        wzFront: Float,
        wzBack: Float,
        roofWorldY: Float,
        rampWorldLen: Float,
        animTime: Float
    ) {
        val totalLen = (wzFront - wzBack).coerceAtLeast(2.0f)
        val bodyFront = if (carriage.hasRamp) wzFront - rampWorldLen else wzFront
        val bodyLen = (bodyFront - wzBack).coerceAtLeast(1.2f)
        val bodyCenterZ = (bodyFront + wzBack) * 0.5f

        val pal = when (carriage.kind) {
            TrainKind.EXPRESS -> floatArrayOf(0.82f, 0.12f, 0.14f, 0.06f, 0.52f, 0.24f)     // Red & Green Sonar Bangla Express
            TrainKind.PASSENGER -> floatArrayOf(0.10f, 0.44f, 0.26f, 0.94f, 0.78f, 0.14f)   // Classic BD Railway Green & Gold
            TrainKind.COMMUTER -> floatArrayOf(0.16f, 0.36f, 0.68f, 0.92f, 0.94f, 0.96f)    // Blue & White Commuter
            TrainKind.FREIGHT -> floatArrayOf(0.46f, 0.26f, 0.16f, 0.78f, 0.52f, 0.18f)     // Rust Freight Boxcar
            TrainKind.SPECIAL_EVENT -> floatArrayOf(0.95f, 0.72f, 0.10f, 0.78f, 0.10f, 0.22f) // Golden Victory Express
        }
        val bodyR = pal[0]; val bodyG = pal[1]; val bodyB = pal[2]
        val stripeR = pal[3]; val stripeG = pal[4]; val stripeB = pal[5]

        // Ground shadow under entire carriage footprint
        drawGroundShadowAt(shader, stack, vpMatrix, worldX, (wzFront + wzBack) * 0.5f, 2.15f, totalLen)

        // Bogie wheels along steel rails
        val wheelCount = (bodyLen / 4.2f).toInt().coerceIn(2, 4)
        for (wi in 0 until wheelCount) {
            val wz = wzBack + 1.4f + wi * ((bodyLen - 2.8f) / (wheelCount - 1).coerceAtLeast(1))
            drawWheelWithRim(shader, stack, vpMatrix, worldX - 0.78f, 0.24f, wz, 0.48f)
            drawWheelWithRim(shader, stack, vpMatrix, worldX + 0.78f, 0.24f, wz, 0.48f)
        }

        // Main steel carriage body
        val hullH = roofWorldY - 0.26f
        val hullCenterY = 0.26f + hullH * 0.5f
        shader.setMaterial(bodyR, bodyG, bodyB, roughness = 0.36f, metallic = 0.32f)
        drawBoxPart(shader, stack, vpMatrix, worldX, hullCenterY, bodyCenterZ, 1.98f, hullH, bodyLen)

        // Decorative side livery stripe
        shader.setMaterial(stripeR, stripeG, stripeB, roughness = 0.42f, metallic = 0.25f)
        drawBoxPart(shader, stack, vpMatrix, worldX, 1.05f, bodyCenterZ, 2.02f, 0.26f, bodyLen + 0.02f)

        // Flat runnable corrugated roof deck
        shader.setMaterial(0.68f, 0.70f, 0.74f, roughness = 0.52f, metallic = 0.42f)
        drawBoxPart(shader, stack, vpMatrix, worldX, roofWorldY - 0.06f, bodyCenterZ, 1.92f, 0.14f, bodyLen + 0.04f)
        // Subtle safety rail strips along roof edges for crisp portrait visibility
        shader.setMaterial(1.0f, 0.80f, 0.14f, roughness = 0.42f)
        drawBoxPart(shader, stack, vpMatrix, worldX - 0.90f, roofWorldY + 0.02f, bodyCenterZ, 0.08f, 0.05f, bodyLen)
        drawBoxPart(shader, stack, vpMatrix, worldX + 0.90f, roofWorldY + 0.02f, bodyCenterZ, 0.08f, 0.05f, bodyLen)

        // Passenger windows (skipped for solid freight boxcars)
        if (carriage.kind != TrainKind.FREIGHT) {
            val winCount = (bodyLen / 2.0f).toInt().coerceIn(2, 6)
            shader.setMaterial(0.16f, 0.28f, 0.42f, roughness = 0.12f, metallic = 0.72f)
            for (wi in 0 until winCount) {
                val wz = wzBack + 1.1f + wi * ((bodyLen - 2.2f) / (winCount - 1).coerceAtLeast(1))
                drawBoxPart(shader, stack, vpMatrix, worldX - 1.00f, 1.62f, wz, 0.04f, 0.52f, 0.92f)
                drawBoxPart(shader, stack, vpMatrix, worldX + 1.00f, 1.62f, wz, 0.04f, 0.52f, 0.92f)
            }
        }

        // Locomotive cab windshield & blazing dual headlights (+ warning beacon on incoming trains!)
        if (carriage.isLocomotive) {
            val frontFaceZ = if (carriage.movement == TrainMovement.INCOMING || carriage.movement == TrainMovement.STATION_ARRIVE) bodyFront else wzBack
            val faceDir = if (frontFaceZ == bodyFront) 1f else -1f
            shader.setMaterial(0.14f, 0.24f, 0.34f, roughness = 0.10f, metallic = 0.85f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 1.72f, frontFaceZ + faceDir * 0.03f, 1.54f, 0.58f, 0.06f)
            val blink = 0.75f + 0.25f * sin(animTime * 14f)
            shader.setMaterial(1.0f, 0.94f, 0.62f, roughness = 0.08f, emissiveR = 1.0f * blink, emissiveG = 0.88f * blink, emissiveB = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, worldX - 0.58f, 0.95f, frontFaceZ + faceDir * 0.05f, 0.28f, 0.22f, 0.08f)
            drawBoxPart(shader, stack, vpMatrix, worldX + 0.58f, 0.95f, frontFaceZ + faceDir * 0.05f, 0.28f, 0.22f, 0.08f)
            // Rooftop warning beacon
            shader.setMaterial(1.0f, 0.38f, 0.06f, roughness = 0.1f, emissiveR = 1.0f * blink, emissiveG = 0.32f * blink)
            stack.push(); stack.translate(worldX, roofWorldY + 0.16f, frontFaceZ - faceDir * 0.75f); stack.scale(0.28f, 0.22f, 0.28f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            // Cowcatcher steel nose
            shader.setMaterial(0.95f, 0.72f, 0.10f, roughness = 0.42f, metallic = 0.55f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 0.42f, frontFaceZ + faceDir * 0.18f, 1.88f, 0.36f, 0.36f)
        }

        // Sloped Train-Access Ramp (smooth ground -> roof climb transition!)
        if (carriage.hasRamp) {
            val slopeDeg = (atan2(roofWorldY, rampWorldLen) * 180.0 / Math.PI).toFloat()
            val hyp = kotlin.math.sqrt(roofWorldY * roofWorldY + rampWorldLen * rampWorldLen)
            val rampMidZ = (wzFront + bodyFront) * 0.5f
            val rampMidY = roofWorldY * 0.5f
            stack.push()
            stack.translate(worldX, rampMidY, rampMidZ)
            stack.rotate(slopeDeg, 1f, 0f, 0f)
            shader.setMaterial(0.96f, 0.68f, 0.08f, roughness = 0.52f, metallic = 0.35f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 1.94f, 0.18f, hyp)
            // Glowing chevron side rails guiding player onto ramp
            shader.setMaterial(1.0f, 0.92f, 0.32f, roughness = 0.2f, emissiveR = 0.5f, emissiveG = 0.4f)
            drawBoxPart(shader, stack, vpMatrix, -0.92f, 0.14f, 0f, 0.10f, 0.14f, hyp)
            drawBoxPart(shader, stack, vpMatrix, 0.92f, 0.14f, 0f, 0.10f, 0.14f, hyp)
            stack.pop()
            // Solid triangular support wedge filler under ramp
            shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.72f)
            drawBoxPart(shader, stack, vpMatrix, worldX, roofWorldY * 0.26f, bodyFront + rampWorldLen * 0.24f, 1.80f, roofWorldY * 0.52f, rampWorldLen * 0.48f)
        }

        // Raised Train Roof Ventilation Unit obstacle (jump over!)
        if (carriage.hasRoofVent) {
            val ventZ = wzFront - totalLen * carriage.roofVentFrac
            shader.setMaterial(0.88f, 0.24f, 0.18f, roughness = 0.42f, metallic = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, worldX, roofWorldY + 0.18f, ventZ, 1.38f, 0.36f, 0.85f)
            shader.setMaterial(1.0f, 0.88f, 0.16f, roughness = 0.35f, emissiveR = 0.4f, emissiveG = 0.3f)
            drawBoxPart(shader, stack, vpMatrix, worldX, roofWorldY + 0.38f, ventZ, 1.42f, 0.06f, 0.88f)
        }
    }

    private fun draw3DRailwayBarrier(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.4f, metallic = 0.75f)
        drawBoxPart(shader, stack, vpMatrix, -0.78f, 0.46f, 0f, 0.16f, 0.92f, 0.16f)
        drawBoxPart(shader, stack, vpMatrix, 0.78f, 0.46f, 0f, 0.16f, 0.92f, 0.16f)
        shader.setMaterial(0.95f, 0.76f, 0.08f, roughness = 0.38f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.68f, 0f, 1.76f, 0.24f, 0.14f)
        shader.setMaterial(0.14f, 0.14f, 0.16f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, -0.45f, 0.68f, 0f, 0.24f, 0.25f, 0.15f)
        drawBoxPart(shader, stack, vpMatrix, 0.45f, 0.68f, 0f, 0.24f, 0.25f, 0.15f)
        shader.setMaterial(1.0f, 0.14f, 0.14f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.08f)
        stack.push(); stack.translate(-0.78f, 0.98f, 0f); stack.scale(0.18f, 0.18f, 0.18f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(0.78f, 0.98f, 0f); stack.scale(0.18f, 0.18f, 0.18f); sphere.draw(shader, stack, vpMatrix); stack.pop()
    }

    private fun draw3DTrackCrate(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        shader.setMaterial(0.62f, 0.42f, 0.22f, roughness = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0f, 1.24f, 0.84f, 0.96f)
        shader.setMaterial(0.42f, 0.26f, 0.14f, roughness = 0.90f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0.49f, 1.26f, 0.14f, 0.04f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.78f, 0f, 1.26f, 0.10f, 0.98f)
    }

    private fun draw3DStationOverhead(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        shader.setMaterial(0.36f, 0.40f, 0.44f, roughness = 0.35f, metallic = 0.80f)
        drawBoxPart(shader, stack, vpMatrix, -1.0f, 1.35f, 0f, 0.16f, 2.70f, 0.16f)
        drawBoxPart(shader, stack, vpMatrix, 1.0f, 1.35f, 0f, 0.16f, 2.70f, 0.16f)
        shader.setMaterial(0.10f, 0.46f, 0.26f, roughness = 0.40f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.08f, 0f, 2.04f, 0.82f, 0.18f)
        shader.setMaterial(1.0f, 0.82f, 0.10f, roughness = 0.3f, emissiveR = 0.4f, emissiveG = 0.3f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.64f, 0.02f, 2.08f, 0.10f, 0.20f)
    }

    private fun drawWheelWithRim(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        diameter: Float
    ) {
        stack.push()
        stack.translate(x, y, z)
        stack.scale(diameter, diameter, diameter)
        shader.setMaterial(0.08f, 0.08f, 0.09f, roughness = 0.82f)
        wheel.draw(shader, stack, vpMatrix)
        // Alloy wheel hubcap
        shader.setMaterial(0.76f, 0.78f, 0.82f, roughness = 0.22f, metallic = 0.88f)
        stack.scale(1.04f, 0.52f, 0.52f)
        wheel.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun drawBoxPart(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        stack.push()
        stack.translate(cx, cy, cz)
        stack.scale(sx, sy, sz)
        cube.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun drawGroundShadow(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, sx: Float, sz: Float) {
        stack.push()
        stack.translate(0f, 0.01f, 0f)
        stack.scale(sx, 0.01f, sz)
        shader.setMaterial(0.02f, 0.02f, 0.03f, a = 0.46f, roughness = 1f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    private fun drawGroundShadowAt(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sx: Float, sz: Float) {
        stack.push()
        stack.translate(x, 0.01f, z)
        stack.scale(sx, 0.01f, sz)
        shader.setMaterial(0.02f, 0.02f, 0.03f, a = 0.42f, roughness = 1f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()
    }

    /**
     * Bandarban-style green hills, rocky outcrops, tropical trees & mountain guardrails.
     */
    fun drawHillSideProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        sideX: Float,
        worldZ: Float,
        index: Int,
        animTime: Float
    ) {
        val sideSign = if (sideX < 0f) -1f else 1f
        val sway = sin(animTime * 1.4f + index * 0.9f) * 2.5f
        stack.push()
        stack.translate(sideX, 0f, worldZ)

        // Tiered lush green hillside slope rising beside the winding mountain road
        shader.setMaterial(0.14f, 0.44f, 0.18f, roughness = 0.92f)
        stack.push()
        stack.translate(sideSign * 5.6f, 2.2f + (index % 3) * 0.8f, 0f)
        stack.scale(8.5f, 5.2f + (index % 2) * 1.8f, 13.5f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Deeper mountain ridge behind
        shader.setMaterial(0.10f, 0.34f, 0.16f, roughness = 0.95f)
        stack.push()
        stack.translate(sideSign * 11.5f, 5.0f + (index % 2) * 2.2f, -3.5f)
        stack.scale(10.5f, 9.2f, 15.0f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // Rocky grey boulder near road shoulder
        if (index % 2 == 0) {
            shader.setMaterial(0.46f, 0.45f, 0.43f, roughness = 0.94f)
            stack.push()
            stack.translate(sideSign * 0.9f, 0.55f, 1.4f)
            stack.scale(1.6f, 1.1f, 1.8f)
            sphere.draw(shader, stack, vpMatrix)
            stack.pop()
        }

        // Tall tropical hillside tree
        shader.setMaterial(0.32f, 0.22f, 0.14f, roughness = 0.9f)
        drawBoxPart(shader, stack, vpMatrix, sideSign * 1.8f, 1.6f, -1.2f, 0.32f, 3.2f, 0.32f)
        shader.setMaterial(0.12f, 0.52f, 0.20f, roughness = 0.8f)
        stack.push()
        stack.translate(sideSign * 1.8f, 3.6f, -1.2f)
        stack.rotate(sway, 0f, 0f, 1f)
        stack.scale(2.4f, 1.6f, 2.4f)
        sphere.draw(shader, stack, vpMatrix)
        stack.pop()

        // White & orange mountain road safety guardrail posts
        shader.setMaterial(0.92f, 0.92f, 0.94f, roughness = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.55f, 0.45f, 0f, 0.14f, 0.9f, 0.14f)
        shader.setMaterial(0.95f, 0.52f, 0.10f, roughness = 0.4f)
        drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.55f, 0.72f, 0f, 0.12f, 0.16f, 11.8f)

        stack.pop()
    }

    /**
     * Elevated Dhaka Flyover concrete deck barriers, street lamps & tall urban skyline below.
     */
    fun drawFlyoverSegmentDecor(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        segZ: Float,
        roadWidth: Float,
        index: Int
    ) {
        val halfW = roadWidth * 0.5f
        // Concrete Jersey side barriers
        shader.setMaterial(0.68f, 0.70f, 0.74f, roughness = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.22f, 0.58f, segZ, 0.34f, 1.15f, 12.0f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.22f, 0.58f, segZ, 0.34f, 1.15f, 12.0f)

        // Yellow reflective safety stripe on barrier top
        shader.setMaterial(1.0f, 0.80f, 0.10f, roughness = 0.35f, emissiveR = 0.18f, emissiveG = 0.14f)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.22f, 1.18f, segZ, 0.36f, 0.10f, 12.0f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.22f, 1.18f, segZ, 0.36f, 0.10f, 12.0f)

        // Flyover LED street lamp posts
        shader.setMaterial(0.32f, 0.36f, 0.42f, roughness = 0.35f, metallic = 0.8f)
        for (sx in floatArrayOf(-halfW - 0.32f, halfW + 0.32f)) {
            drawBoxPart(shader, stack, vpMatrix, sx, 2.8f, segZ, 0.12f, 3.8f, 0.12f)
            val armIn = if (sx < 0f) 0.55f else -0.55f
            drawBoxPart(shader, stack, vpMatrix, sx + armIn, 4.65f, segZ, 1.1f, 0.10f, 0.12f)
            shader.setMaterial(1.0f, 0.96f, 0.82f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.82f, emissiveB = 0.5f)
            drawBoxPart(shader, stack, vpMatrix, sx + armIn * 1.45f, 4.56f, segZ, 0.34f, 0.10f, 0.22f)
            shader.setMaterial(0.32f, 0.36f, 0.42f, roughness = 0.35f, metallic = 0.8f)
        }

        // Massive concrete support piers & surrounding Dhaka towers visible BELOW deck level
        shader.setMaterial(0.56f, 0.58f, 0.62f, roughness = 0.86f)
        drawBoxPart(shader, stack, vpMatrix, -2.4f, -3.5f, segZ, 0.9f, 6.8f, 1.1f)
        drawBoxPart(shader, stack, vpMatrix, 2.4f, -3.5f, segZ, 0.9f, 6.8f, 1.1f)
        val bH = 6.5f + (index % 3) * 3.2f
        shader.setMaterial(0.24f + (index % 2) * 0.08f, 0.28f, 0.36f, roughness = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, -10.5f, bH * 0.5f - 6.0f, segZ, 5.2f, bH, 6.0f)
        drawBoxPart(shader, stack, vpMatrix, 10.5f, (bH + 2f) * 0.5f - 6.0f, segZ, 5.2f, bH + 2f, 6.0f)
    }

    /**
     * Bangladesh Railway trackside scenery (signal masts, green/white mileposts, platform canopy).
     */
    fun drawRailwaySceneryProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        sideX: Float,
        worldZ: Float,
        index: Int,
        isUrbanMetro: Boolean
    ) {
        val sideSign = if (sideX < 0f) -1f else 1f
        stack.push()
        stack.translate(sideX, 0f, worldZ)

        if (isUrbanMetro) {
            // Modern Dhaka Metro/Urban rail concrete viaduct pillar & glass railing
            shader.setMaterial(0.72f, 0.74f, 0.78f, roughness = 0.65f)
            drawBoxPart(shader, stack, vpMatrix, sideSign * 0.6f, 1.4f, 0f, 0.45f, 2.8f, 0.65f)
            shader.setMaterial(0.18f, 0.56f, 0.48f, roughness = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, sideSign * 0.3f, 2.95f, 0f, 1.4f, 0.24f, 6.0f)
        } else {
            // Classic Rajbari / rural Bangladesh Railway scenery
            when (index % 3) {
                0 -> {
                    // Red/Green Railway Signal Pole
                    shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.4f, metallic = 0.75f)
                    drawBoxPart(shader, stack, vpMatrix, 0f, 2.1f, 0f, 0.16f, 4.2f, 0.16f)
                    drawBoxPart(shader, stack, vpMatrix, 0f, 3.9f, 0.12f, 0.42f, 0.86f, 0.24f)
                    shader.setMaterial(0.95f, 0.18f, 0.16f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.1f)
                    stack.push(); stack.translate(0f, 4.10f, 0.26f); stack.scale(0.18f, 0.18f, 0.10f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                    shader.setMaterial(0.16f, 0.92f, 0.32f, roughness = 0.1f, emissiveR = 0.1f, emissiveG = 0.85f, emissiveB = 0.2f)
                    stack.push(); stack.translate(0f, 3.72f, 0.26f); stack.scale(0.18f, 0.18f, 0.10f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                }
                1 -> {
                    // Yellow & Black Railway Platform Shelter
                    shader.setMaterial(0.92f, 0.86f, 0.68f, roughness = 0.75f)
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 1.4f, 0.32f, 0f, 2.8f, 0.64f, 6.2f)
                    shader.setMaterial(0.10f, 0.46f, 0.24f, roughness = 0.45f, metallic = 0.5f)
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 1.4f, 2.65f, 0f, 3.1f, 0.18f, 6.4f)
                    shader.setMaterial(0.32f, 0.34f, 0.38f, roughness = 0.45f, metallic = 0.7f)
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 1.4f, 1.5f, -2.4f, 0.18f, 2.2f, 0.18f)
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 1.4f, 1.5f, 2.4f, 0.18f, 2.2f, 0.18f)
                }
                else -> {
                    // Lush roadside trees along Rajbari tracks
                    drawCoconutTree(shader, stack, vpMatrix, sideSign * 1.1f, 0f, sideSign, sin(worldZ * 0.2f) * 2f)
                }
            }
        }
        stack.pop()
    }

    fun release() {
        cube.release()
        sphere.release()
        cylinder.release()
        wheel.release()
        coinMesh.release()
        cone.release()
    }
}
