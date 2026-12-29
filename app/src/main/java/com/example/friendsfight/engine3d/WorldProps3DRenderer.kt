package com.example.friendsfight.engine3d

import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.ObstacleType
import com.example.friendsfight.game.PowerUpType
import com.example.friendsfight.game.RunnerState
import com.example.friendsfight.game.SmashedVehicle
import com.example.friendsfight.game.TrainCarriage
import com.example.friendsfight.game.TrainCarriagePose
import com.example.friendsfight.game.TrainKind
import com.example.friendsfight.game.TrainMovement
import com.example.friendsfight.game.VehicleScaleConfig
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
    private val archedRoof = MeshPrimitives.createArchedTrainRoof(12)
    private val curvedBoatHull = MeshPrimitives.createCurvedBoatHull()
    private val roundedBusRoof = MeshPrimitives.createRoundedBusRoofMesh()
    private val slopedTrainNose = MeshPrimitives.createSlopedTrainNoseMesh()
    private val organicTreeCrown = MeshPrimitives.createOrganicTreeCrownMesh()

    // Pre-cached GPU texture IDs (zero HashMap lookups inside 60 FPS draw loops!)
    private val texConcrete = textures.getConcreteTexture()
    private val texRoof = textures.getTrainRoofTexture()
    private val texBallast = textures.getRailBallastTexture()
    private val texTinRoof = textures.getTinRoofTexture()
    private val texWater = textures.getWaterTexture()
    private val texCoin = textures.getCoinTexture()
    private val texMetroBb = textures.getMetroBillboardTexture()
    private val texDhakaSign = textures.getDhakaHighwaySignTexture()
    private val texRajbariSign = textures.getRajbariStationSignTexture()
    private val texFacades = IntArray(4) { textures.getBuildingFacadeVariantTexture(it) }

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
            ObstacleType.FLOATING_LOG -> drawFloatingLog(shader, stack, vpMatrix)
            ObstacleType.RIVER_BOAT -> drawSwimBoatHazard(shader, stack, vpMatrix)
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
                textureId = texCoin
            )
        } else {
            shader.setMaterial(
                1.0f, 0.85f, 0.18f,
                roughness = 0.18f,
                metallic = 0.88f,
                emissiveR = 0.25f,
                emissiveG = 0.18f,
                textureId = texCoin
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
     * Supports [densityScale] (0.25..1.0) for gradual overlapping environment blending
     * and skips micro-details beyond 56m (LOD culling for mid-range Android FPS).
     */
    fun drawRoadsideProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        city: CityType,
        worldX: Float,
        worldZ: Float,
        index: Int,
        animTime: Float,
        densityScale: Float = 1.0f
    ) {
        val isFarLod = worldZ < -56f
        val dScale = densityScale.coerceIn(0.25f, 1.0f)
        stack.push()
        stack.translate(worldX, 0f, worldZ)
        stack.scale(1.12f, 1.12f, 1.12f)

        when (city) {
            CityType.DHAKA -> {
                val isLeft = worldX < 0f
                val sideSign = if (isLeft) -1f else 1f
                val bOffset = sideSign * 3.1f
                val h = (5.4f + (index % 4) * 1.9f) * (0.55f + 0.45f * dScale)
                val facadeTex = texFacades[kotlin.math.abs(index) % 4]
                val buildingTint = when (index % 4) {
                    0 -> floatArrayOf(1.0f, 0.98f, 0.94f)
                    1 -> floatArrayOf(0.90f, 0.95f, 1.0f)
                    2 -> floatArrayOf(1.0f, 0.92f, 0.88f)
                    else -> floatArrayOf(0.92f, 0.98f, 0.94f)
                }

                // Multi-storey Dhaka apartment / office building with textured balconies & shops
                shader.setMaterial(buildingTint[0], buildingTint[1], buildingTint[2], roughness = 0.68f, textureId = facadeTex)
                drawBoxPart(shader, stack, vpMatrix, bOffset, h * 0.5f, 0f, 4.4f, h, 5.2f)

                // Rooftop parapet trim + concrete water tank (classic Dhaka skyline detail)
                val concreteTex = texConcrete
                shader.setMaterial(0.76f, 0.78f, 0.82f, roughness = 0.78f, textureId = concreteTex)
                drawBoxPart(shader, stack, vpMatrix, bOffset, h + 0.18f, 0f, 4.55f, 0.36f, 5.35f)
                if (!isFarLod && index % 2 == 0) {
                    shader.setMaterial(0.18f, 0.42f, 0.66f, roughness = 0.42f)
                    stack.push()
                    stack.translate(bOffset + sideSign * 0.6f, h + 0.75f, -0.6f)
                    stack.scale(0.95f, 0.95f, 0.95f)
                    cylinder.draw(shader, stack, vpMatrix)
                    stack.pop()
                }

                // Projecting 3D concrete balcony ledges (LOD skipped far away)
                if (!isFarLod && h > 4.5f) {
                    shader.setMaterial(0.84f, 0.82f, 0.78f, roughness = 0.72f)
                    val faceX = bOffset - sideSign * 2.28f
                    var fy = 2.8f
                    while (fy < h - 0.8f) {
                        drawBoxPart(shader, stack, vpMatrix, faceX, fy, 0f, 0.36f, 0.14f, 4.6f)
                        fy += 1.65f
                    }
                }

                // Ground-floor Bangladeshi shop awning
                val awningCols = arrayOf(
                    floatArrayOf(0.86f, 0.18f, 0.22f),
                    floatArrayOf(0.08f, 0.52f, 0.28f),
                    floatArrayOf(0.12f, 0.42f, 0.78f),
                    floatArrayOf(0.92f, 0.56f, 0.10f)
                )
                val ac = awningCols[index % awningCols.size]
                shader.setMaterial(ac[0], ac[1], ac[2], roughness = 0.50f)
                drawBoxPart(shader, stack, vpMatrix, bOffset - sideSign * 2.35f, 1.75f, 0f, 1.1f, 0.22f, 4.8f)

                // Ambient occlusion contact shadow strip grounding building wall to sidewalk
                shader.setMaterial(0.03f, 0.03f, 0.04f, a = 0.34f, roughness = 1f)
                drawBoxPart(shader, stack, vpMatrix, bOffset - sideSign * 2.24f, 0.14f, 0f, 0.45f, 0.02f, 5.25f)

                // Lush green Dhaka sidewalk shade tree
                if (!isFarLod || index % 2 == 0) {
                    drawUrbanShadeTree(shader, stack, vpMatrix, sideSign * 0.35f, 2.0f, sin(animTime * 1.4f + index) * 1.8f)
                }

                // Iconic "ঢাকা মেট্রো রেল" billboard (Ref Image 1) & "ঢাকা / Dhaka ↑" sign (Ref Image 2)
                if (isLeft && index % 6 == 0) {
                    drawMetroBillboard(shader, stack, vpMatrix, -0.55f, -1.6f)
                } else if (isLeft && index % 6 == 3 && !isFarLod) {
                    drawDhakaHighwaySign(shader, stack, vpMatrix, -0.25f, -1.2f)
                }

                // Galvanized streetlight near black-and-white curb
                shader.setMaterial(0.36f, 0.40f, 0.46f, roughness = 0.34f, metallic = 0.78f)
                drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.45f, 2.35f, 0f, 0.10f, 4.7f, 0.10f)
                val armDir = -sideSign * 0.52f
                drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.45f + armDir, 4.65f, 0f, 1.05f, 0.08f, 0.08f)
                shader.setMaterial(1.0f, 0.96f, 0.78f, roughness = 0.1f, emissiveR = 0.92f, emissiveG = 0.85f, emissiveB = 0.5f)
                drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.45f + armDir * 1.75f, 4.58f, 0f, 0.28f, 0.10f, 0.18f)
            }
            CityType.RAJBARI -> {
                // Lush semi-rural Rajbari road: mango/banyan trees, coconut palms & tin-roof cottages
                val isLeft = worldX < 0f
                val sideSign = if (isLeft) -1f else 1f
                val sway = sin(animTime * 1.5f + index * 0.7f) * 2.5f
                when (index % 4) {
                    0 -> {
                        drawCoconutTree(shader, stack, vpMatrix, sideSign * 0.6f, 0f, sideSign, sway)
                        if (!isFarLod) drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 0.2f, 1.6f)
                    }
                    1 -> {
                        drawTinRoofHouse(shader, stack, vpMatrix, sideSign * 2.6f, 0f, isLeft)
                        drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 0.3f, 0.9f)
                    }
                    2 -> {
                        // Large leafy mango/banyan shade tree
                        shader.setMaterial(0.38f, 0.25f, 0.15f, roughness = 0.9f)
                        stack.push(); stack.translate(sideSign * 0.4f, 1.5f, 0f); stack.scale(0.38f, 3.0f, 0.38f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
                        shader.setMaterial(0.14f, 0.52f, 0.18f, roughness = 0.80f)
                        stack.push(); stack.translate(sideSign * 0.4f, 3.4f, 0f); stack.scale(2.5f, 1.9f, 2.5f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                        shader.setMaterial(0.24f, 0.66f, 0.22f, roughness = 0.78f)
                        stack.push(); stack.translate(sideSign * 0.8f, 4.0f, 0.4f); stack.scale(1.5f, 1.35f, 1.5f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                    }
                    else -> {
                        drawBananaTree(shader, stack, vpMatrix, sideSign * 0.9f, 0f, sway)
                        if (!isFarLod) drawMarigoldFlowerBed(shader, stack, vpMatrix, sideSign * 0.15f, 1.8f)
                    }
                }
            }
            CityType.GAZIPUR -> {
                // Industrial factories, textured warehouses, brick kiln chimneys & roadside trees
                val isLeft = worldX < 0f
                val bx = if (isLeft) -2.8f else 2.8f
                if (index % 2 == 0) {
                    val cTex = texConcrete
                    shader.setMaterial(0.58f, 0.60f, 0.62f, roughness = 0.76f, textureId = cTex)
                    drawBoxPart(shader, stack, vpMatrix, bx, 2.0f, 0f, 4.2f, 4.0f, 4.8f)
                    shader.setMaterial(0.88f, 0.52f, 0.12f, roughness = 0.48f)
                    drawBoxPart(shader, stack, vpMatrix, bx, 4.05f, 0f, 4.3f, 0.28f, 4.9f)
                    shader.setMaterial(0.58f, 0.26f, 0.18f, roughness = 0.85f)
                    stack.push(); stack.translate(bx, 5.2f, -1.2f); stack.scale(0.70f, 4.8f, 0.70f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
                    if (!isFarLod) {
                        val drift = sin(animTime * 2f + index) * 0.35f
                        shader.setMaterial(0.86f, 0.88f, 0.90f, a = 0.55f, roughness = 0.95f)
                        stack.push(); stack.translate(bx + drift, 8.0f, -1.2f); stack.scale(1.2f, 0.9f, 1.2f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                    }
                } else {
                    drawUrbanShadeTree(shader, stack, vpMatrix, if (isLeft) -0.4f else 0.4f, 0f, sin(animTime * 1.5f + index) * 2f)
                }
            }
            CityType.BANGLADESHI_VILLAGE -> {
                drawVillageRoadsideProp(shader, stack, vpMatrix, worldX, index, animTime, datePalmOnly = false, paddyMode = false, isFarLod = isFarLod)
            }
            CityType.CHATTOGRAM -> {
                val isLeft = worldX < 0f
                val sideSign = if (isLeft) -1f else 1f
                if (index % 3 == 0) {
                    // Coastal harbor/sea-breeze palms & colorful umbrellas
                    drawCoconutTree(shader, stack, vpMatrix, sideSign * 1.1f, 0f, sideSign, sin(animTime * 1.9f + index) * 3.5f)
                    if (!isFarLod) {
                        shader.setMaterial(0.08f, 0.56f, 0.78f, roughness = 0.55f)
                        drawBoxPart(shader, stack, vpMatrix, sideSign * 2.4f, 1.55f, 0f, 1.8f, 0.14f, 1.8f)
                        shader.setMaterial(0.92f, 0.88f, 0.80f, roughness = 0.6f)
                        drawBoxPart(shader, stack, vpMatrix, sideSign * 2.4f, 0.78f, 0f, 0.12f, 1.55f, 0.12f)
                    }
                } else {
                    val fTex = texFacades[kotlin.math.abs(index + 1) % 4]
                    shader.setMaterial(0.88f, 0.96f, 1.0f, roughness = 0.66f, textureId = fTex)
                    val h = 4.8f + (index % 3) * 1.8f
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 3.2f, h * 0.5f, 0f, 4.2f, h, 4.8f)
                    if (!isFarLod) drawUrbanShadeTree(shader, stack, vpMatrix, sideSign * 0.4f, 1.8f, sin(animTime * 1.4f + index) * 1.8f)
                }
            }
            CityType.RANGPUR -> {
                val isLeft = worldX < 0f
                val sideSign = if (isLeft) -1f else 1f
                if (index % 2 == 0) {
                    val fTex = texFacades[kotlin.math.abs(index + 2) % 4]
                    shader.setMaterial(0.98f, 0.92f, 0.86f, roughness = 0.74f, textureId = fTex)
                    val h = 3.6f + (index % 3) * 1.4f
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 3.0f, h * 0.5f, 0f, 4.0f, h, 4.8f)
                    shader.setMaterial(0.76f, 0.24f, 0.18f, roughness = 0.62f)
                    drawBoxPart(shader, stack, vpMatrix, sideSign * 1.0f, 1.65f, 0f, 1.2f, 0.18f, 4.2f)
                } else {
                    drawUrbanShadeTree(shader, stack, vpMatrix, sideSign * 0.5f, 1.0f, sin(animTime * 1.5f + index) * 2.0f)
                    if (!isFarLod) drawVillageNpc(shader, stack, vpMatrix, sideSign * 1.4f, 0f, animTime + index, index, sitting = false)
                }
            }
            CityType.RANGAMATI -> {
                val sideSign = if (worldX < 0f) -1f else 1f
                drawHillSideProp(shader, stack, vpMatrix, sideSign * 0.8f, 0f, index, animTime)
            }
            CityType.PADMA_BRIDGE -> {
                // Iconic Padma Bridge side lamp & truss accents when on connecting spans
                val sideSign = if (worldX < 0f) -1f else 1f
                shader.setMaterial(0.76f, 0.80f, 0.84f, roughness = 0.45f, metallic = 0.6f)
                drawBoxPart(shader, stack, vpMatrix, sideSign * 0.4f, 2.2f, 0f, 0.14f, 4.4f, 0.14f)
                drawBoxPart(shader, stack, vpMatrix, sideSign * 0.1f, 4.35f, 0f, 0.8f, 0.10f, 0.10f)
                shader.setMaterial(1.0f, 0.96f, 0.80f, roughness = 0.15f, emissiveR = 0.9f, emissiveG = 0.85f, emissiveB = 0.55f)
                drawBoxPart(shader, stack, vpMatrix, -sideSign * 0.25f, 4.28f, 0f, 0.30f, 0.10f, 0.22f)
            }
        }
        stack.pop()
    }

    /**
     * Renders an iconic Padma Bridge cable-stayed steel truss segment with towering
     * concrete pylons, diagonal stay cables, double-deck trusses, highway lamps & river piers.
     */
    fun drawPadmaBridgeSegment(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        segZ: Float,
        roadWidth: Float,
        segIdx: Int,
        animTime: Float
    ) {
        val halfW = roadWidth * 0.5f
        // Continuous steel-concrete lower deck girder + piers into Padma water
        shader.setMaterial(0.68f, 0.72f, 0.76f, roughness = 0.64f, metallic = 0.45f, textureId = texConcrete)
        drawBoxPart(shader, stack, vpMatrix, 0f, -0.45f, segZ, roadWidth + 1.1f, 0.82f, 12.2f)
        // Side safety barriers + steel guard rails
        shader.setMaterial(0.84f, 0.86f, 0.90f, roughness = 0.55f, textureId = texConcrete)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.24f, 0.52f, segZ, 0.34f, 1.04f, 12.1f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.24f, 0.52f, segZ, 0.34f, 1.04f, 12.1f)

        // Signature gray-silver diagonal steel Warren trusses along both flanks
        shader.setMaterial(0.46f, 0.52f, 0.58f, roughness = 0.38f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.38f, 2.75f, segZ, 0.22f, 0.24f, 12.2f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.38f, 2.75f, segZ, 0.22f, 0.24f, 12.2f)
        for (off in floatArrayOf(-4f, 0f, 4f)) {
            for (side in floatArrayOf(-1f, 1f)) {
                val px = side * (halfW + 0.38f)
                stack.push()
                stack.translate(px, 1.72f, segZ + off)
                stack.rotate(28f, 1f, 0f, 0f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.16f, 2.35f, 0.16f)
                stack.pop()
                stack.push()
                stack.translate(px, 1.72f, segZ + off + 2f)
                stack.rotate(-28f, 1f, 0f, 0f)
                drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.16f, 2.35f, 0.16f)
                stack.pop()
            }
        }

        // Towering Padma Bridge twin pylon + overhead crossbeam + crisp white stay cables every 3rd segment!
        if (segIdx % 3 == 0) {
            shader.setMaterial(0.84f, 0.86f, 0.88f, roughness = 0.58f, textureId = texConcrete)
            for (side in floatArrayOf(-1f, 1f)) {
                val px = side * (halfW + 0.72f)
                // Tapered concrete pylon leg rising high above deck & descending into Padma river
                drawBoxPart(shader, stack, vpMatrix, px, 4.4f, segZ, 0.72f, 11.8f, 0.95f)
                drawBoxPart(shader, stack, vpMatrix, px, -1.6f, segZ, 1.05f, 2.8f, 1.45f)
            }
            // High portal cross-beam joining the twin pylons (leaves sky clear above road!)
            drawBoxPart(shader, stack, vpMatrix, 0f, 9.2f, segZ, roadWidth + 2.0f, 0.78f, 0.86f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 7.2f, segZ, roadWidth + 1.8f, 0.36f, 0.54f)
            // Subtle Bangladesh green-and-red bridge pride strip on portal crossbeam
            shader.setMaterial(0.0f, 0.42f, 0.28f, roughness = 0.4f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 9.2f, segZ + 0.46f, 2.6f, 0.44f, 0.08f)
            shader.setMaterial(0.92f, 0.16f, 0.22f, roughness = 0.4f)
            stack.push(); stack.translate(0f, 9.2f, segZ + 0.52f); stack.scale(0.32f, 0.32f, 0.08f); sphere.draw(shader, stack, vpMatrix); stack.pop()

            // Stay cables fanning diagonally forward & backward from both pylon tops
            shader.setMaterial(0.94f, 0.96f, 0.98f, roughness = 0.28f, metallic = 0.55f)
            for (side in floatArrayOf(-1f, 1f)) {
                val px = side * (halfW + 0.56f)
                for (spanDir in floatArrayOf(-1f, 1f)) {
                    for (ci in 1..3) {
                        val reach = ci * 3.4f
                        val len = kotlin.math.sqrt(reach * reach + 7.2f * 7.2f)
                        val tiltDeg = Math.toDegrees(kotlin.math.atan2(reach.toDouble(), 7.2)).toFloat() * spanDir
                        stack.push()
                        stack.translate(px, 5.4f, segZ + spanDir * reach * 0.5f)
                        stack.rotate(tiltDeg, 1f, 0f, 0f)
                        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.06f, len, 0.06f)
                        stack.pop()
                    }
                }
            }
        }

        // Highway LED lamps glowing warm along bridge edges
        if (segIdx % 2 == 0) {
            val pulse = 0.85f + 0.15f * sin(animTime * 2f + segIdx)
            for (side in floatArrayOf(-1f, 1f)) {
                val lx = side * (halfW + 0.32f)
                shader.setMaterial(0.55f, 0.60f, 0.66f, roughness = 0.35f, metallic = 0.78f)
                drawBoxPart(shader, stack, vpMatrix, lx, 3.8f, segZ, 0.10f, 2.2f, 0.10f)
                shader.setMaterial(1.0f, 0.94f, 0.76f, roughness = 0.1f, emissiveR = pulse, emissiveG = 0.86f * pulse, emissiveB = 0.45f)
                drawBoxPart(shader, stack, vpMatrix, lx - side * 0.35f, 4.82f, segZ, 0.40f, 0.10f, 0.22f)
            }
        }
    }

    /**
     * Renders a Bangladesh Police chase patrol cruiser with flashing red/blue rooftop lightbar.
     */
    fun drawPoliceChaseCar(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        animTime: Float
    ) {
        stack.push()
        stack.translate(worldX, 0f, worldZ)
        // Shadow footprint
        shader.setMaterial(0.02f, 0.02f, 0.03f, a = 0.42f, roughness = 1f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.02f, 0f, 1.85f, 0.02f, 3.8f)
        // Navy-blue lower body & white police roof/stripe
        shader.setMaterial(0.08f, 0.18f, 0.46f, roughness = 0.34f, metallic = 0.55f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.52f, 0f, 1.62f, 0.56f, 3.4f)
        shader.setMaterial(0.95f, 0.97f, 1.0f, roughness = 0.28f, metallic = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.98f, 0.15f, 1.46f, 0.48f, 1.85f)
        // Windshield
        shader.setMaterial(0.10f, 0.18f, 0.28f, roughness = 0.08f, metallic = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.98f, -0.78f, 1.36f, 0.40f, 0.08f)
        // Flashing red/blue siren beacon lightbar!
        val flash = (animTime * 8f).toInt() % 2 == 0
        shader.setMaterial(
            1.0f, 0.10f, 0.12f, roughness = 0.1f,
            emissiveR = if (flash) 1.0f else 0.2f, emissiveG = 0.05f, emissiveB = 0.05f
        )
        drawBoxPart(shader, stack, vpMatrix, -0.34f, 1.30f, 0.15f, 0.52f, 0.16f, 0.28f)
        shader.setMaterial(
            0.12f, 0.42f, 1.0f, roughness = 0.1f,
            emissiveR = 0.05f, emissiveG = 0.25f, emissiveB = if (!flash) 1.0f else 0.2f
        )
        drawBoxPart(shader, stack, vpMatrix, 0.34f, 1.30f, 0.15f, 0.52f, 0.16f, 0.28f)
        // Headlights beaming toward runner
        shader.setMaterial(1.0f, 0.98f, 0.84f, roughness = 0.1f, emissiveR = 0.95f, emissiveG = 0.9f, emissiveB = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, -0.52f, 0.54f, -1.72f, 0.32f, 0.18f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.52f, 0.54f, -1.72f, 0.32f, 0.18f, 0.06f)
        // Four spinning tyres
        shader.setMaterial(0.08f, 0.08f, 0.10f, roughness = 0.88f)
        for (wx in floatArrayOf(-0.82f, 0.82f)) {
            for (wz in floatArrayOf(-1.05f, 1.05f)) {
                stack.push(); stack.translate(wx, 0.28f, wz); stack.rotate(90f, 0f, 0f, 1f); stack.scale(0.56f, 0.22f, 0.56f)
                wheel.draw(shader, stack, vpMatrix); stack.pop()
            }
        }
        stack.pop()
    }

    private fun drawUrbanShadeTree(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, sway: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.32f, 0.21f, 0.13f, roughness = 0.94f)
        stack.push(); stack.translate(0f, 1.45f, 0f); stack.scale(0.30f, 2.9f, 0.30f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(0f, 3.0f, 0f); stack.rotate(sway, 0f, 0f, 1f)
        shader.setMaterial(0.14f, 0.48f, 0.18f, roughness = 0.84f)
        stack.scale(1.18f, 1.15f, 1.18f)
        organicTreeCrown.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.pop()
    }

    private fun drawMetroBillboard(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        val bbTex = texMetroBb
        // Steel twin mounting posts
        shader.setMaterial(0.32f, 0.36f, 0.40f, roughness = 0.4f, metallic = 0.75f)
        drawBoxPart(shader, stack, vpMatrix, x - 0.8f, 1.6f, z, 0.14f, 3.2f, 0.14f)
        drawBoxPart(shader, stack, vpMatrix, x + 0.8f, 1.6f, z, 0.14f, 3.2f, 0.14f)
        // Outer white frame backing
        shader.setMaterial(0.92f, 0.94f, 0.94f, roughness = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, x, 4.15f, z, 2.55f, 3.15f, 0.16f)
        // Crisp Bengali "ঢাকা মেট্রো রেল" textured billboard face (+Z facing runner camera)
        shader.setMaterial(1f, 1f, 1f, roughness = 0.35f, emissiveR = 0.12f, emissiveG = 0.14f, emissiveB = 0.12f, textureId = bbTex)
        drawBoxPart(shader, stack, vpMatrix, x, 4.15f, z + 0.10f, 2.42f, 3.00f, 0.04f)
    }

    private fun drawDhakaHighwaySign(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        val signTex = texDhakaSign
        shader.setMaterial(0.55f, 0.58f, 0.62f, roughness = 0.32f, metallic = 0.82f)
        drawBoxPart(shader, stack, vpMatrix, x - 0.9f, 1.6f, z, 0.12f, 3.2f, 0.12f)
        drawBoxPart(shader, stack, vpMatrix, x + 0.9f, 1.6f, z, 0.12f, 3.2f, 0.12f)
        shader.setMaterial(1f, 1f, 1f, roughness = 0.28f, emissiveR = 0.06f, emissiveG = 0.16f, emissiveB = 0.08f, textureId = signTex)
        drawBoxPart(shader, stack, vpMatrix, x, 2.85f, z + 0.08f, 2.65f, 1.32f, 0.08f)
    }

    fun drawVillageRoadsideProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        index: Int,
        animTime: Float,
        datePalmOnly: Boolean,
        paddyMode: Boolean,
        isFarLod: Boolean = false
    ) {
        val isLeft = worldX < 0f
        val sideSign = if (isLeft) -1f else 1f
        val sway = sin(animTime * 1.8f + index * 0.7f) * 3.2f

        stack.push()
        stack.translate(worldX, 0f, 0f)

        // Continuous rustic wooden/bamboo post-and-rail fence hugging BOTH sides of dirt path (Ref Image 2 bottom!)
        drawWoodenVillageFence(shader, stack, vpMatrix, -sideSign * 0.42f)
        if (!isFarLod && index % 2 == 0) {
            drawMarigoldFlowerBed(shader, stack, vpMatrix, sideSign * 0.35f, 2.2f)
        }

        if (datePalmOnly) {
            drawDatePalmTree(shader, stack, vpMatrix, sideSign * 0.85f, 0f, sideSign, sway)
            if (!isFarLod && index % 2 == 0) {
                drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 1.8f, 1.2f)
                drawBananaTree(shader, stack, vpMatrix, sideSign * 2.9f, -1.6f, sway)
            }
            stack.pop()
            return
        }

        if (paddyMode) {
            val waterTex = texWater
            shader.setMaterial(0.65f, 0.88f, 0.94f, roughness = 0.12f, metallic = 0.35f, textureId = waterTex)
            drawBoxPart(shader, stack, vpMatrix, sideSign * 1.35f, 0.02f, 0f, 1.6f, 0.04f, 11.8f)
            if (index % 3 == 0) {
                drawCoconutTree(shader, stack, vpMatrix, sideSign * 4.8f, 0f, sideSign, sway)
            } else if (index % 3 == 1) {
                drawTinRoofHouse(shader, stack, vpMatrix, sideSign * 6.8f, 0f, isLeft)
                drawHaystack(shader, stack, vpMatrix, sideSign * 5.2f, -3.2f)
            } else {
                drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 1.6f, 0f)
            }
            stack.pop()
            return
        }

        // Authentic Bangladeshi Village mix (matching Ref Image 2 bottom):
        // left: tin-roof cottage + haystack + banana trees + coconut palms
        // right: shimmering side canal/riverbank + moored Nouka boat + lush vegetation
        if (!isLeft && index % 3 == 1) {
            val waterTex = texWater
            shader.setMaterial(0.82f, 0.94f, 1.0f, roughness = 0.10f, metallic = 0.48f, textureId = waterTex)
            drawBoxPart(shader, stack, vpMatrix, 4.8f, -0.04f, 0f, 7.6f, 0.06f, 12.2f)
            if (!isFarLod) {
                drawSideCanalBoat(shader, stack, vpMatrix, 4.4f, 0.8f, animTime + index)
            }
            drawCoconutTree(shader, stack, vpMatrix, 8.8f, -2.0f, 1f, sway)
        } else {
            when (index % 6) {
                0 -> {
                    drawTinRoofHouse(shader, stack, vpMatrix, sideSign * 2.9f, 0f, isLeft)
                    drawHaystack(shader, stack, vpMatrix, sideSign * 2.3f, -3.6f)
                    drawBananaTree(shader, stack, vpMatrix, sideSign * 1.15f, 2.2f, sway)
                }
                1 -> drawCoconutTree(shader, stack, vpMatrix, sideSign * 1.2f, 0f, sideSign, sway)
                2 -> drawMudHouse(shader, stack, vpMatrix, sideSign * 3.0f, 0f, isLeft)
                3 -> drawBambooGrove(shader, stack, vpMatrix, sideSign * 1.8f, 0f, sway)
                4 -> {
                    drawDatePalmTree(shader, stack, vpMatrix, sideSign * 0.95f, 0f, sideSign, sway)
                    drawBananaTree(shader, stack, vpMatrix, sideSign * 2.4f, -2.5f, sway)
                }
                else -> drawVillageTeaShop(shader, stack, vpMatrix, sideSign * 2.6f, 0f, isLeft)
            }
        }
        drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 0.25f, 1.8f)
        stack.pop()
    }

    private fun drawWoodenVillageFence(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float) {
        shader.setMaterial(0.46f, 0.34f, 0.22f, roughness = 0.90f)
        for (pz in floatArrayOf(-4.5f, -1.5f, 1.5f, 4.5f)) {
            drawBoxPart(shader, stack, vpMatrix, x, 0.42f, pz, 0.14f, 0.84f, 0.14f)
        }
        shader.setMaterial(0.56f, 0.42f, 0.26f, roughness = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, x, 0.64f, 0f, 0.08f, 0.09f, 12.0f)
        drawBoxPart(shader, stack, vpMatrix, x, 0.36f, 0f, 0.08f, 0.09f, 12.0f)
    }

    private fun drawMarigoldFlowerBed(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        shader.setMaterial(0.18f, 0.56f, 0.16f, roughness = 0.88f)
        stack.push(); stack.translate(x, 0.18f, z); stack.scale(0.85f, 0.34f, 2.2f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        for (fz in floatArrayOf(-0.6f, 0f, 0.6f)) {
            shader.setMaterial(if (fz == 0f) 1.0f else 0.96f, if (fz == 0f) 0.46f else 0.72f, 0.06f, roughness = 0.65f)
            stack.push(); stack.translate(x + (if (fz > 0f) 0.15f else -0.10f), 0.34f, z + fz); stack.scale(0.24f, 0.20f, 0.24f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }
    }

    private fun drawHaystack(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.84f, 0.66f, 0.26f, roughness = 0.96f)
        stack.push(); stack.translate(0f, 0.65f, 0f); stack.scale(1.9f, 1.3f, 1.9f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(0f, 1.55f, 0f); stack.scale(1.75f, 1.6f, 1.75f); cone.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawSideCanalBoat(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, x: Float, z: Float, animTime: Float) {
        val bob = sin(animTime * 2.2f) * 0.04f
        stack.push()
        stack.translate(x, 0.08f + bob, z)
        stack.rotate(18f, 0f, 1f, 0f)
        shader.setMaterial(0.36f, 0.20f, 0.10f, roughness = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.12f, 0f, 0.92f, 0.28f, 3.2f)
        shader.setMaterial(0.80f, 0.64f, 0.34f, roughness = 0.82f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0f, 0.82f, 0.44f, 1.35f)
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
        // Weathered corrugated steel tin roof with realistic zinc sheen & rust patches
        shader.setMaterial(1.0f, 0.98f, 0.96f, roughness = 0.42f, metallic = 0.68f, textureId = texTinRoof)
        stack.push(); stack.translate(0f, 2.55f, 0f); stack.scale(3.55f, 0.98f, 3.95f); cone.draw(shader, stack, vpMatrix); stack.pop()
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
        val waterTex = texWater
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
        // Traditional pointed wooden Bangladeshi Nouka hull
        shader.setMaterial(0.36f, 0.20f, 0.10f, roughness = 0.76f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.15f, 0f, 3.4f, 0.36f, 0.98f)
        stack.push(); stack.translate(-1.95f, 0.30f, 0f); stack.rotate(-22f, 0f, 0f, 1f); stack.scale(1.0f, 0.22f, 0.52f); cube.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(1.95f, 0.30f, 0f); stack.rotate(22f, 0f, 0f, 1f); stack.scale(1.0f, 0.22f, 0.52f); cube.draw(shader, stack, vpMatrix); stack.pop()
        // Curved woven bamboo canopy
        shader.setMaterial(0.84f, 0.68f, 0.38f, roughness = 0.82f)
        stack.push(); stack.translate(0f, 0.48f, 0f); stack.scale(1.75f, 0.72f, 0.98f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawSpinningWheel(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        cx: Float, cy: Float, cz: Float,
        diameter: Float,
        spinDeg: Float,
        steerDeg: Float = 0f
    ) {
        stack.push()
        stack.translate(cx, cy, cz)
        if (steerDeg != 0f) stack.rotate(steerDeg, 0f, 1f, 0f)
        stack.rotate(spinDeg, 1f, 0f, 0f)
        stack.rotate(90f, 0f, 0f, 1f)
        // Outer dark rubber tire
        shader.setMaterial(0.08f, 0.09f, 0.10f, roughness = 0.88f)
        stack.push(); stack.scale(diameter, 0.28f, diameter); wheel.draw(shader, stack, vpMatrix); stack.pop()
        // Metallic hub rim + cross lug bar so rotation reads visibly at speed!
        shader.setMaterial(0.76f, 0.80f, 0.84f, roughness = 0.25f, metallic = 0.88f)
        stack.push(); stack.scale(diameter * 0.56f, 0.30f, diameter * 0.56f); wheel.draw(shader, stack, vpMatrix); stack.pop()
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, diameter * 0.52f, 0.31f, 0.06f)
        stack.pop()
    }

    /**
     * Player-controlled sculpted Rangamati Kaptai Lake wooden rescue launch floating AT the real
     * waterline (`VehicleScaleConfig.BOAT_WATERLINE_Y = -0.08f` with water surface at `+0.01f`).
     * Uniformly scaled (`BOAT_SCALE = 0.82f`) for realistic passenger & lake proportions.
     */
    fun drawMissionRiverBoat(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        laneTilt: Float,
        animTime: Float,
        speedKmh: Float,
        rescuedCount: Int
    ) {
        val s = VehicleScaleConfig.BOAT_SCALE
        val bob = sin(animTime * 3.0f) * 0.024f
        val pitch = sin(animTime * 2.5f) * 1.1f - (speedKmh / 56f) * 2.0f
        val propSpin = (animTime * (120f + speedKmh * 18f)) % 360f
        stack.push()
        stack.translate(worldX, VehicleScaleConfig.BOAT_WATERLINE_Y + bob, worldZ)
        stack.rotate(pitch, 1f, 0f, 0f)
        stack.rotate(-laneTilt * 12f, 0f, 0f, 1f)
        stack.rotate(-laneTilt * 9f, 0f, 1f, 0f)
        stack.scale(s, s, s)

        // Dynamic V-wake foam flush along the waterline (+0.11f local = +0.01f world)
        if (speedKmh > 1.5f) {
            val wakeLen = (1.6f + speedKmh * 0.06f).coerceAtMost(4.4f)
            val foamPulse = 0.86f + 0.14f * sin(animTime * 15f)
            shader.setMaterial(0.88f, 0.97f, 1.0f, a = 0.50f, roughness = 0.2f)
            stack.push(); stack.translate(-0.72f, 0.115f, 2.75f + wakeLen * 0.42f); stack.rotate(14f, 0f, 1f, 0f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.36f * foamPulse, 0.04f, wakeLen); stack.pop()
            stack.push(); stack.translate(0.72f, 0.115f, 2.75f + wakeLen * 0.42f); stack.rotate(-14f, 0f, 1f, 0f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.36f * foamPulse, 0.04f, wakeLen); stack.pop()
        }

        // Sculpted curved wooden hull (emerald rescue paint + dark waterline stripe)
        shader.setMaterial(0.08f, 0.46f, 0.36f, roughness = 0.46f, metallic = 0.12f)
        curvedBoatHull.draw(shader, stack, vpMatrix)
        // Teak wood deck floor slats & rear transom plate
        shader.setMaterial(0.46f, 0.28f, 0.14f, roughness = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.24f, 0.15f, 1.44f, 0.08f, 3.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.38f, 2.66f, 1.54f, 0.56f, 0.16f)
        // Wooden cross benches for hero & rescued passengers
        shader.setMaterial(0.56f, 0.34f, 0.18f, roughness = 0.74f)
        for (bz in floatArrayOf(-1.05f, 0.22f, 1.35f)) {
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.44f, bz, 1.62f, 0.08f, 0.42f)
        }
        // Stainless bow safety rail & rescue headlamp
        shader.setMaterial(0.80f, 0.84f, 0.88f, roughness = 0.22f, metallic = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, -0.52f, 0.74f, -1.65f, 0.06f, 0.32f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.52f, 0.74f, -1.65f, 0.06f, 0.32f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.88f, -1.65f, 1.08f, 0.05f, 0.05f)
        shader.setMaterial(1.0f, 0.96f, 0.70f, roughness = 0.08f, emissiveR = 0.95f, emissiveG = 0.88f, emissiveB = 0.45f)
        stack.push(); stack.translate(0f, 0.76f, -2.18f); stack.scale(0.18f, 0.16f, 0.12f); sphere.draw(shader, stack, vpMatrix); stack.pop()

        // Helm console & rotating boat steering wheel right ahead of hero seat
        shader.setMaterial(0.88f, 0.90f, 0.92f, roughness = 0.36f, metallic = 0.25f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.68f, -0.35f, 0.78f, 0.52f, 0.42f)
        stack.push()
        stack.translate(0f, 0.90f, -0.10f)
        stack.rotate(-42f, 1f, 0f, 0f)
        stack.rotate(-laneTilt * 52f, 0f, 0f, 1f)
        shader.setMaterial(0.14f, 0.14f, 0.16f, roughness = 0.45f, metallic = 0.5f)
        stack.push(); stack.scale(0.32f, 0.32f, 0.05f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.34f, 0.05f, 0.06f)
        stack.pop()

        // Orange life-ring buoys mounted on gunwales
        shader.setMaterial(1.0f, 0.36f, 0.08f, roughness = 0.42f)
        for (sx in floatArrayOf(-1.02f, 1.02f)) {
            stack.push(); stack.translate(sx, 0.50f, 0.65f); stack.scale(0.10f, 0.34f, 0.34f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }

        // Outboard motor at stern (+Z) + spinning propeller blades submerged right at stern
        shader.setMaterial(0.18f, 0.20f, 0.24f, roughness = 0.32f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.72f, 2.86f, 0.40f, 0.48f, 0.46f)
        shader.setMaterial(0.84f, 0.18f, 0.16f, roughness = 0.36f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.86f, 2.88f, 0.36f, 0.20f, 0.42f)
        shader.setMaterial(0.26f, 0.28f, 0.32f, roughness = 0.35f, metallic = 0.8f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.32f, 2.94f, 0.12f, 0.56f, 0.14f)
        stack.push()
        stack.translate(0f, 0.14f, 3.04f)
        stack.rotate(propSpin, 0f, 0f, 1f)
        shader.setMaterial(0.82f, 0.86f, 0.90f, roughness = 0.2f, metallic = 0.9f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.42f, 0.08f, 0.04f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.08f, 0.42f, 0.04f)
        stack.pop()

        // Visibly seated rounded rescued passengers (up to 3)
        val seatColors = arrayOf(
            floatArrayOf(0.92f, 0.28f, 0.22f),
            floatArrayOf(0.18f, 0.62f, 0.92f),
            floatArrayOf(0.96f, 0.72f, 0.14f)
        )
        val slots = arrayOf(
            floatArrayOf(-0.46f, -1.05f),
            floatArrayOf(0.46f, -1.05f),
            floatArrayOf(0.0f, 1.35f)
        )
        for (i in 0 until rescuedCount.coerceIn(0, 3)) {
            val sx = slots[i][0]; val sz = slots[i][1]; val sc = seatColors[i]
            shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.68f)
            stack.push(); stack.translate(sx, 0.72f, sz); stack.scale(0.32f, 0.46f, 0.24f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.68f, 0.50f, 0.36f, roughness = 0.62f)
            stack.push(); stack.translate(sx, 1.06f, sz); stack.scale(0.20f, 0.22f, 0.20f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.08f, 0.08f, 0.09f, roughness = 0.8f)
            stack.push(); stack.translate(sx, 1.13f, sz + 0.02f); stack.scale(0.21f, 0.14f, 0.21f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }

        // Draw tinted helm windshield LAST so depth blending never occludes seated hero/bench
        shader.setMaterial(0.18f, 0.38f, 0.54f, a = 0.42f, roughness = 0.08f, metallic = 0.7f)
        stack.push(); stack.translate(0f, 1.08f, -0.54f); stack.rotate(-28f, 1f, 0f, 0f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.86f, 0.38f, 0.04f); stack.pop()
        stack.pop()
    }

    /**
     * Smooth articulated rounded 3D stranded passenger waving for rescue (zero blocky cubes!).
     */
    fun drawStrandedPassenger(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        animTime: Float,
        variant: Int,
        onWater: Boolean = true
    ) {
        val bob = if (onWater) sin(animTime * 4.2f + variant) * 0.07f else 0f
        val wave = sin(animTime * 8.5f + variant) * 26f
        val shirts = arrayOf(
            floatArrayOf(0.92f, 0.26f, 0.22f),
            floatArrayOf(0.14f, 0.58f, 0.86f),
            floatArrayOf(0.96f, 0.74f, 0.14f)
        )
        val sc = shirts[kotlin.math.abs(variant) % shirts.size]
        stack.push()
        stack.translate(worldX, bob, worldZ)

        if (onWater) {
            shader.setMaterial(1.0f, 0.36f, 0.08f, roughness = 0.42f)
            stack.push(); stack.translate(0f, 0.12f, 0f); stack.scale(1.18f, 0.24f, 1.18f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.96f, 0.98f, 1.0f, roughness = 0.4f)
            stack.push(); stack.translate(0f, 0.15f, 0f); stack.scale(0.82f, 0.20f, 0.82f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        } else {
            val pulse = 1.0f + 0.10f * sin(animTime * 6f)
            shader.setMaterial(0.14f, 0.88f, 0.48f, a = 0.44f, roughness = 0.1f, emissiveG = 0.75f, emissiveB = 0.35f)
            stack.push(); stack.translate(0f, 0.04f, 0f); stack.scale(1.25f * pulse, 0.05f, 1.25f * pulse); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }

        // Rounded legs, torso, shoulders, neck, sculpted head & waving cylindrical arms
        shader.setMaterial(0.18f, 0.24f, 0.38f, roughness = 0.8f)
        for (lx in floatArrayOf(-0.11f, 0.11f)) {
            stack.push(); stack.translate(lx, 0.40f, 0f); stack.scale(0.14f, 0.72f, 0.14f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        }
        shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.68f)
        stack.push(); stack.translate(0f, 1.02f, 0f); stack.scale(0.42f, 0.60f, 0.28f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.68f, 0.50f, 0.36f, roughness = 0.58f)
        stack.push(); stack.translate(0f, 1.50f, 0f); stack.scale(0.26f, 0.28f, 0.26f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.08f, 0.08f, 0.09f, roughness = 0.8f)
        stack.push(); stack.translate(0f, 1.58f, -0.02f); stack.scale(0.27f, 0.16f, 0.27f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.68f)
        for (side in floatArrayOf(-1f, 1f)) {
            stack.push()
            stack.translate(side * 0.26f, 1.22f, 0f)
            stack.rotate(side * (142f + wave), 0f, 0f, 1f)
            stack.translate(0f, -0.22f, 0f)
            stack.scale(0.11f, 0.46f, 0.11f)
            cylinder.draw(shader, stack, vpMatrix)
            stack.pop()
        }
        stack.pop()
    }

    /**
     * Player-controlled Bangladesh Railway diesel locomotive + 4 coupled passenger carriages (5 units total!).
     * Wheels sit EXACTLY on top of the steel rails (`x = ±VehicleScaleConfig.RAIL_HALF_GAUGE = ±0.68m`,
     * `wheelCenterY = RAIL_TOP_Y + WHEEL_RADIUS = 0.34m`). Carriages follow the locomotive's exact curved
     * rail path via [carriagePoses] (from `TrainFollowBuffer`) with flexible vestibule couplers & bogies.
     */
    fun drawMissionTrain(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        laneTilt: Float,
        animTime: Float,
        speedKmh: Float,
        isBraking: Boolean,
        wheelSpinDeg: Float = 0f,
        carriagePoses: List<TrainCarriagePose> = emptyList()
    ) {
        val railX = VehicleScaleConfig.RAIL_HALF_GAUGE
        val wheelD = VehicleScaleConfig.TRAIN_WHEEL_RADIUS * 2f
        val wheelY = VehicleScaleConfig.TRAIN_WHEEL_CENTER_Y
        val w = VehicleScaleConfig.TRAIN_BODY_WIDTH // 1.48m proportional to 1.36m track gauge!
        val locoLen = VehicleScaleConfig.TRAIN_LOCO_LENGTH // 3.40m
        val coachLen = VehicleScaleConfig.TRAIN_COACH_LENGTH // 2.85m
        val chassisTop = wheelY + 0.16f // 0.50f
        val rumble = if (speedKmh > 1f) sin(animTime * (12f + speedKmh * 0.2f)) * 0.012f else 0f

        // === FRONT LOCOMOTIVE (HERO DRIVES INSIDE THIS CAB) ===
        stack.push()
        stack.translate(worldX, rumble, worldZ)
        stack.rotate(-laneTilt * 2.5f, 0f, 1f, 0f)
        drawGroundShadowAt(shader, stack, vpMatrix, 0f, 0f, w + 0.28f, locoLen + 0.7f)

        // Two dual-axle locomotive bogies riding directly on steel rails (±0.68m)
        shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.5f, metallic = 0.72f)
        for (bz in floatArrayOf(-1.05f, 1.05f)) {
            drawBoxPart(shader, stack, vpMatrix, 0f, wheelY + 0.07f, bz, railX * 2.18f, 0.16f, 1.24f)
        }
        for (wz in floatArrayOf(-1.42f, -0.68f, 0.68f, 1.42f)) {
            drawSpinningWheel(shader, stack, vpMatrix, -railX, wheelY, wz, wheelD, wheelSpinDeg)
            drawSpinningWheel(shader, stack, vpMatrix, railX, wheelY, wz, wheelD, wheelSpinDeg)
            shader.setMaterial(0.68f, 0.72f, 0.76f, roughness = 0.28f, metallic = 0.88f)
            for (fx in floatArrayOf(-(railX - 0.08f), railX - 0.08f)) {
                stack.push()
                stack.translate(fx, wheelY, wz)
                stack.rotate(wheelSpinDeg, 1f, 0f, 0f)
                stack.rotate(90f, 0f, 0f, 1f)
                stack.scale(wheelD * 1.08f, 0.04f, wheelD * 1.08f)
                wheel.draw(shader, stack, vpMatrix)
                stack.pop()
            }
        }

        // Green diesel locomotive body + sloped aerodynamic nose (-Z front)
        shader.setMaterial(0.08f, 0.44f, 0.24f, roughness = 0.34f, metallic = 0.34f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.68f, 0.0f, w, 1.36f, locoLen)
        stack.push(); stack.translate(0f, chassisTop + 0.02f, -locoLen * 0.5f - 0.28f); stack.scale(0.73f, 0.78f, 0.70f); slopedTrainNose.draw(shader, stack, vpMatrix); stack.pop()
        // Golden yellow Bangladesh Railway stripe & red cowcatcher apron
        shader.setMaterial(0.96f, 0.78f, 0.16f, roughness = 0.32f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.32f, -0.18f, w + 0.04f, 0.24f, locoLen + 0.76f)
        shader.setMaterial(0.84f, 0.14f, 0.16f, roughness = 0.38f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop - 0.04f, -locoLen * 0.5f - 0.96f, w - 0.02f, 0.36f, 0.24f)
        // Cab interior dashboard + red throttle lever
        shader.setMaterial(0.18f, 0.20f, 0.24f, roughness = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.70f, -0.18f, w - 0.24f, 0.34f, 0.36f)
        shader.setMaterial(0.92f, 0.22f, 0.18f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0.18f, chassisTop + 0.92f, -0.18f, 0.05f, 0.22f, 0.05f)
        // Side radiator grilles & yellow safety handrails
        shader.setMaterial(0.12f, 0.16f, 0.18f, roughness = 0.4f, metallic = 0.7f)
        drawBoxPart(shader, stack, vpMatrix, -w * 0.5f - 0.02f, chassisTop + 0.80f, -0.85f, 0.04f, 0.36f, 1.08f)
        drawBoxPart(shader, stack, vpMatrix, w * 0.5f + 0.02f, chassisTop + 0.80f, -0.85f, 0.04f, 0.36f, 1.08f)
        shader.setMaterial(0.96f, 0.80f, 0.16f, roughness = 0.3f, metallic = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -w * 0.5f - 0.04f, chassisTop + 0.48f, 0f, 0.04f, 0.05f, locoLen - 0.15f)
        drawBoxPart(shader, stack, vpMatrix, w * 0.5f + 0.04f, chassisTop + 0.48f, 0f, 0.04f, 0.05f, locoLen - 0.15f)
        // Sleek arched roof + exhaust stack + headlight
        shader.setMaterial(0.84f, 0.86f, 0.88f, roughness = 0.32f, metallic = 0.55f, textureId = texRoof)
        stack.push(); stack.translate(0f, chassisTop + 1.38f, 0f); stack.scale(w + 0.02f, 0.70f, locoLen + 0.04f); archedRoof.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.24f, 0.26f, 0.28f, roughness = 0.4f, metallic = 0.8f)
        stack.push(); stack.translate(0f, chassisTop + 1.62f, -0.85f); stack.scale(0.20f, 0.40f, 0.20f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(1.0f, 0.96f, 0.70f, roughness = 0.08f, emissiveR = 1.0f, emissiveG = 0.92f, emissiveB = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 1.24f, -locoLen * 0.5f - 0.74f, 0.30f, 0.18f, 0.08f)
        if (speedKmh > 8f) {
            for (pIdx in 0..2) {
                val ph = ((animTime * 2.2f + pIdx * 0.33f) % 1f)
                shader.setMaterial(0.76f, 0.78f, 0.82f, a = (1f - ph) * 0.28f, roughness = 0.95f)
                val ps = 0.14f + ph * 0.22f
                stack.push(); stack.translate(0f, chassisTop + 1.90f + ph * 0.60f, -0.85f + ph * 1.25f); stack.scale(ps, ps * 0.8f, ps * 1.1f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            }
        }
        // Rear steel knuckle coupler socket
        shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.75f, metallic = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, 0f, wheelY + 0.16f, locoLen * 0.5f + 0.14f, 0.32f, 0.16f, 0.28f)
        // Cab windows drawn LAST so hero remains visible inside driver's seat
        shader.setMaterial(0.18f, 0.32f, 0.46f, a = 0.34f, roughness = 0.08f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 1.00f, locoLen * 0.5f - 0.02f, w - 0.28f, 0.52f, 0.04f)
        drawBoxPart(shader, stack, vpMatrix, -w * 0.5f - 0.01f, chassisTop + 1.00f, 0.55f, 0.04f, 0.46f, 0.96f)
        drawBoxPart(shader, stack, vpMatrix, w * 0.5f + 0.01f, chassisTop + 1.00f, 0.55f, 0.04f, 0.46f, 0.96f)
        stack.pop()

        // === 4 COUPLED PASSENGER CARRIAGES FOLLOWING LOCOMOTIVE CURVE PATH ===
        val br = if (isBraking) 1.0f else 0.52f
        val be = if (isBraking) 1.0f else 0.18f
        val coachCount = VehicleScaleConfig.TRAIN_CARRIAGE_COUNT
        val fallbackFirstZ = locoLen * 0.5f + VehicleScaleConfig.TRAIN_COUPLER_GAP + coachLen * 0.5f
        for (i in 0 until coachCount) {
            val pose = carriagePoses.getOrNull(i)
            val cx = pose?.x ?: worldX
            val cz = worldZ + (pose?.zOffset ?: (fallbackFirstZ + i * VehicleScaleConfig.TRAIN_UNIT_PITCH))
            val cyaw = pose?.yawDeg ?: (-laneTilt * 2.5f)
            val cbob = pose?.bobY ?: 0f
            val isLast = i == coachCount - 1

            stack.push()
            stack.translate(cx, cbob, cz)
            stack.rotate(cyaw, 0f, 1f, 0f)
            drawGroundShadowAt(shader, stack, vpMatrix, 0f, 0f, w + 0.18f, coachLen + 0.2f)

            // Dual bogies & 4 rotating flanged wheels flush on steel rails (±0.68m)
            shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.5f, metallic = 0.72f)
            for (bz in floatArrayOf(-0.88f, 0.88f)) {
                drawBoxPart(shader, stack, vpMatrix, 0f, wheelY + 0.06f, bz, railX * 2.15f, 0.15f, 0.96f)
            }
            for (wz in floatArrayOf(-1.12f, -0.64f, 0.64f, 1.12f)) {
                drawSpinningWheel(shader, stack, vpMatrix, -railX, wheelY, wz, wheelD, wheelSpinDeg)
                drawSpinningWheel(shader, stack, vpMatrix, railX, wheelY, wz, wheelD, wheelSpinDeg)
            }

            // Vestibule flexible bellows coupling connecting to unit immediately ahead
            shader.setMaterial(0.16f, 0.18f, 0.20f, roughness = 0.88f)
            drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.62f, -coachLen * 0.5f - 0.12f, w * 0.68f, 1.18f, 0.28f)
            drawBoxPart(shader, stack, vpMatrix, 0f, wheelY + 0.14f, -coachLen * 0.5f - 0.14f, 0.28f, 0.14f, 0.28f)

            // Authentic alternating Bangladesh Railway Red/Green/Cream Intercity livery
            val isRedCoach = i % 2 == 0
            if (isRedCoach) {
                shader.setMaterial(0.82f, 0.14f, 0.16f, roughness = 0.36f, metallic = 0.28f)
            } else {
                shader.setMaterial(0.10f, 0.48f, 0.24f, roughness = 0.36f, metallic = 0.26f)
            }
            drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.66f, 0f, w - 0.04f, 1.32f, coachLen)
            if (isRedCoach) {
                shader.setMaterial(0.08f, 0.50f, 0.24f, roughness = 0.40f)
            } else {
                shader.setMaterial(0.94f, 0.78f, 0.16f, roughness = 0.36f)
            }
            drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.32f, 0f, w, 0.22f, coachLen + 0.02f)

            // Side passenger windows + cream window frame strip
            shader.setMaterial(0.94f, 0.92f, 0.86f, roughness = 0.42f)
            drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.88f, 0f, w - 0.01f, 0.50f, coachLen - 0.12f)
            shader.setMaterial(0.14f, 0.26f, 0.40f, roughness = 0.08f, metallic = 0.80f)
            for (wz in floatArrayOf(-0.88f, 0f, 0.88f)) {
                drawBoxPart(shader, stack, vpMatrix, -w * 0.5f, chassisTop + 0.88f, wz, 0.04f, 0.40f, 0.58f)
                drawBoxPart(shader, stack, vpMatrix, w * 0.5f, chassisTop + 0.88f, wz, 0.04f, 0.40f, 0.58f)
            }

            // Arched metallic roof + AC vent pods
            shader.setMaterial(0.88f, 0.90f, 0.92f, roughness = 0.34f, metallic = 0.52f, textureId = texRoof)
            stack.push(); stack.translate(0f, chassisTop + 1.34f, 0f); stack.scale(w - 0.02f, 0.66f, coachLen + 0.02f); archedRoof.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.72f, 0.76f, 0.80f, roughness = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 1.56f, 0f, 0.68f, 0.14f, 0.82f)

            // Final rear coach solid window & twin crimson brake/tail lamps
            if (isLast) {
                shader.setMaterial(0.14f, 0.24f, 0.34f, roughness = 0.14f, metallic = 0.75f)
                drawBoxPart(shader, stack, vpMatrix, 0f, chassisTop + 0.88f, coachLen * 0.5f + 0.02f, 0.78f, 0.44f, 0.05f)
                shader.setMaterial(br, 0.06f, 0.06f, roughness = 0.10f, emissiveR = be)
                drawBoxPart(shader, stack, vpMatrix, -0.50f, chassisTop + 0.40f, coachLen * 0.5f + 0.02f, 0.16f, 0.15f, 0.06f)
                drawBoxPart(shader, stack, vpMatrix, 0.50f, chassisTop + 0.40f, coachLen * 0.5f + 0.02f, 0.16f, 0.15f, 0.06f)
            }
            stack.pop()
        }
    }

    /**
     * Player-controlled Dhaka metallic-blue Sports Sedan with animated hinged driver door
     * opening/closing during cinematic boarding & exiting, spinning/steering wheels, and brake lamps.
     */
    fun drawMissionSedan(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        laneTilt: Float,
        animTime: Float,
        speedKmh: Float,
        isBraking: Boolean,
        doorOpenFrac: Float,
        wheelSpinDeg: Float = 0f
    ) {
        val bounce = if (speedKmh > 1f) sin(animTime * 15f) * 0.012f else 0f
        val steerDeg = (-laneTilt * 22f).coerceIn(-22f, 22f)
        stack.push()
        stack.translate(worldX, bounce, worldZ)
        stack.rotate(-laneTilt * 10f, 0f, 1f, 0f)
        drawGroundShadowAt(shader, stack, vpMatrix, 0f, 0f, 1.92f, 4.15f)

        // 4 spinning grounded wheels (front wheels visibly steer!)
        drawSpinningWheel(shader, stack, vpMatrix, -0.78f, 0.28f, -1.18f, 0.56f, wheelSpinDeg, steerDeg)
        drawSpinningWheel(shader, stack, vpMatrix, 0.78f, 0.28f, -1.18f, 0.56f, wheelSpinDeg, steerDeg)
        drawSpinningWheel(shader, stack, vpMatrix, -0.78f, 0.28f, 1.18f, 0.56f, wheelSpinDeg)
        drawSpinningWheel(shader, stack, vpMatrix, 0.78f, 0.28f, 1.18f, 0.56f, wheelSpinDeg)

        // Metallic Dhaka blue chassis, hood & trunk
        shader.setMaterial(0.08f, 0.34f, 0.82f, roughness = 0.16f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.56f, 0f, 1.66f, 0.46f, 3.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.74f, -1.25f, 1.56f, 0.16f, 1.25f) // front hood
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.76f, 1.38f, 1.56f, 0.20f, 0.96f)  // rear trunk
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.24f, 0.16f, 1.40f, 0.12f, 1.58f)  // cabin roof
        // Interior seats & dashboard
        shader.setMaterial(0.16f, 0.18f, 0.22f, roughness = 0.75f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.76f, 0.12f, 1.32f, 0.18f, 1.35f)
        drawBoxPart(shader, stack, vpMatrix, -0.34f, 0.94f, -0.18f, 0.42f, 0.32f, 0.24f)
        drawBoxPart(shader, stack, vpMatrix, 0.34f, 0.94f, -0.18f, 0.42f, 0.32f, 0.24f)
        // Animated hinged LEFT driver door opening outward cleanly during boarding/exit!
        stack.push()
        stack.translate(-0.84f, 0.68f, -0.45f)
        stack.rotate(-doorOpenFrac * 62f, 0f, 1f, 0f)
        shader.setMaterial(0.08f, 0.34f, 0.82f, roughness = 0.16f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0.48f, 0.08f, 0.56f, 0.96f)
        shader.setMaterial(0.14f, 0.28f, 0.42f, a = 0.48f, roughness = 0.06f, metallic = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0.48f, 0.04f, 0.34f, 0.82f)
        stack.pop()
        // Solid right door & side mirrors
        shader.setMaterial(0.08f, 0.34f, 0.82f, roughness = 0.16f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0.84f, 0.68f, 0.03f, 0.08f, 0.56f, 0.96f)
        // Glowing taillights & headlights
        val br = if (isBraking) 1.0f else 0.58f
        val be = if (isBraking) 1.0f else 0.24f
        shader.setMaterial(br, 0.06f, 0.06f, roughness = 0.08f, emissiveR = be)
        drawBoxPart(shader, stack, vpMatrix, -0.58f, 0.66f, 1.94f, 0.36f, 0.14f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.58f, 0.66f, 1.94f, 0.36f, 0.14f, 0.06f)
        shader.setMaterial(0.96f, 0.96f, 0.94f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.52f, 1.94f, 0.42f, 0.12f, 0.05f)
        shader.setMaterial(1.0f, 0.96f, 0.72f, roughness = 0.08f, emissiveR = 0.95f, emissiveG = 0.90f, emissiveB = 0.55f)
        drawBoxPart(shader, stack, vpMatrix, -0.58f, 0.58f, -1.94f, 0.32f, 0.14f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.58f, 0.58f, -1.94f, 0.32f, 0.14f, 0.06f)
        // Tinted front/rear windshields drawn LAST
        shader.setMaterial(0.10f, 0.22f, 0.36f, a = 0.50f, roughness = 0.06f, metallic = 0.88f)
        stack.push(); stack.translate(0f, 1.00f, -0.68f); stack.rotate(30f, 1f, 0f, 0f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 1.32f, 0.50f, 0.04f); stack.pop()
        stack.push(); stack.translate(0f, 1.00f, 0.98f); stack.rotate(-30f, 1f, 0f, 0f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 1.32f, 0.50f, 0.04f); stack.pop()
        stack.pop()
    }

    /**
     * Renders a small traffic vehicle launched & tumbling toward the roadside after Bus Smash impact!
     */
    fun drawSmashedVehicle(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        sv: SmashedVehicle,
        worldZ: Float
    ) {
        if (!sv.active) return
        stack.push()
        stack.translate(sv.x, sv.y, worldZ)
        stack.rotate(sv.yawDeg, 0f, 1f, 0f)
        stack.rotate(sv.rollDeg, 0f, 0f, 1f)
        stack.rotate(sv.pitchDeg, 1f, 0f, 0f)
        when (sv.type) {
            ObstacleType.CAR -> draw3DCar(shader, stack, vpMatrix, sv.variant)
            ObstacleType.CNG -> draw3DCng(shader, stack, vpMatrix)
            ObstacleType.RICKSHAW -> draw3DRickshaw(shader, stack, vpMatrix)
            ObstacleType.MOTORCYCLE -> draw3DMotorcycleObstacle(shader, stack, vpMatrix)
            ObstacleType.BICYCLE -> draw3DBicycleObstacle(shader, stack, vpMatrix)
            else -> draw3DCng(shader, stack, vpMatrix)
        }
        stack.pop()
    }

    /**
     * Player-controlled realistic BRTC-inspired Dhaka passenger rescue bus.
     * Uniformly scaled (`BUS_SCALE = 0.78f` → width `1.58m` inside `2.4m` lane, length `4.10m`).
     * Solid lower rear engine bulkhead, framed tinted rear windshield drawn LAST, brake lamps,
     * license plate, doors, side mirrors, 4 grounded rotating/steering wheels, and interior seats!
     */
    fun drawMissionBus(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        laneTilt: Float,
        animTime: Float,
        speedKmh: Float,
        isBraking: Boolean,
        boardedCount: Int,
        wheelSpinDeg: Float = 0f
    ) {
        val s = VehicleScaleConfig.BUS_SCALE
        val bounce = if (speedKmh > 1f) sin(animTime * 13f) * 0.018f else 0f
        val steerDeg = (-laneTilt * 22f).coerceIn(-20f, 20f)
        stack.push()
        stack.translate(worldX, bounce, worldZ)
        stack.rotate(-laneTilt * 8f, 0f, 1f, 0f)
        stack.rotate(-laneTilt * 4f, 0f, 0f, 1f)
        stack.scale(s, s, s)
        drawGroundShadowAt(shader, stack, vpMatrix, 0f, 0f, 2.22f, 5.5f)

        // Heavy steel chassis frame + 4 grounded spinning tires (wheel bottom touches y = 0.0f exactly!)
        shader.setMaterial(0.14f, 0.15f, 0.18f, roughness = 0.72f, metallic = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.42f, 0f, 1.88f, 0.22f, 5.05f)
        val wr = VehicleScaleConfig.BUS_WHEEL_RADIUS
        drawSpinningWheel(shader, stack, vpMatrix, -0.90f, wr, -1.62f, wr * 2f, wheelSpinDeg, steerDeg)
        drawSpinningWheel(shader, stack, vpMatrix, 0.90f, wr, -1.62f, wr * 2f, wheelSpinDeg, steerDeg)
        drawSpinningWheel(shader, stack, vpMatrix, -0.90f, wr, 1.56f, wr * 2f, wheelSpinDeg)
        drawSpinningWheel(shader, stack, vpMatrix, 0.90f, wr, 1.56f, wr * 2f, wheelSpinDeg)

        // Interior cabin floor + 3 rows of padded blue passenger seats + RHD dashboard & rotating wheel
        shader.setMaterial(0.24f, 0.26f, 0.30f, roughness = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.56f, 0f, 1.88f, 0.10f, 5.15f)
        shader.setMaterial(0.10f, 0.34f, 0.70f, roughness = 0.65f)
        for (rz in floatArrayOf(-0.45f, 0.55f, 1.55f)) {
            drawBoxPart(shader, stack, vpMatrix, -0.58f, 0.86f, rz, 0.56f, 0.24f, 0.44f)
            drawBoxPart(shader, stack, vpMatrix, -0.58f, 1.12f, rz + 0.16f, 0.56f, 0.44f, 0.12f)
            drawBoxPart(shader, stack, vpMatrix, 0.58f, 0.86f, rz, 0.56f, 0.24f, 0.44f)
            drawBoxPart(shader, stack, vpMatrix, 0.58f, 1.12f, rz + 0.16f, 0.56f, 0.44f, 0.12f)
        }
        shader.setMaterial(0.16f, 0.18f, 0.22f, roughness = 0.58f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.18f, -2.18f, 1.82f, 0.42f, 0.48f)
        stack.push()
        stack.translate(0.46f, 1.32f, -1.86f)
        stack.rotate(-52f, 1f, 0f, 0f)
        stack.rotate(-laneTilt * 68f, 0f, 0f, 1f)
        shader.setMaterial(0.10f, 0.10f, 0.12f, roughness = 0.45f, metallic = 0.4f)
        stack.push(); stack.scale(0.36f, 0.36f, 0.05f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.38f, 0.06f, 0.06f)
        stack.pop()

        // Solid outer lower body skirt + BRTC red/emerald/gold livery
        shader.setMaterial(0.84f, 0.14f, 0.16f, roughness = 0.34f, metallic = 0.22f)
        drawBoxPart(shader, stack, vpMatrix, -0.96f, 0.90f, 0f, 0.12f, 0.78f, 5.25f)
        drawBoxPart(shader, stack, vpMatrix, 0.96f, 0.90f, 0f, 0.12f, 0.78f, 5.25f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.90f, -2.56f, 2.02f, 0.78f, 0.14f)
        // SOLID rear engine bulkhead panel (y = 0.50 .. 1.34f) — eliminates hollow box look!
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.92f, 2.58f, 2.02f, 0.84f, 0.14f)
        shader.setMaterial(0.08f, 0.54f, 0.26f, roughness = 0.38f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.78f, 0f, 2.06f, 0.24f, 5.28f)
        shader.setMaterial(0.96f, 0.80f, 0.14f, roughness = 0.36f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.18f, 0f, 2.06f, 0.08f, 5.28f)
        // Rear engine vent louver grille & white license plate
        shader.setMaterial(0.14f, 0.16f, 0.18f, roughness = 0.55f, metallic = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.76f, 2.66f, 0.96f, 0.28f, 0.04f)
        shader.setMaterial(0.96f, 0.96f, 0.94f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.03f, 2.66f, 0.56f, 0.16f, 0.04f)

        // Folding passenger entry door & tubular side-view mirrors
        shader.setMaterial(0.76f, 0.78f, 0.82f, roughness = 0.35f, metallic = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, -1.03f, 1.32f, -1.45f, 0.05f, 1.48f, 0.72f)
        shader.setMaterial(0.14f, 0.16f, 0.18f, roughness = 0.45f, metallic = 0.7f)
        for (side in floatArrayOf(-1f, 1f)) {
            drawBoxPart(shader, stack, vpMatrix, side * 1.12f, 1.66f, -2.32f, 0.24f, 0.05f, 0.05f)
            drawBoxPart(shader, stack, vpMatrix, side * 1.24f, 1.60f, -2.32f, 0.08f, 0.36f, 0.18f)
        }

        // Solid upper window pillars + dark rubber gasket frame + rear mullion divider + closed brow header
        shader.setMaterial(0.84f, 0.14f, 0.16f, roughness = 0.34f)
        for (px in floatArrayOf(-0.97f, 0.97f)) {
            for (pz in floatArrayOf(-2.54f, -1.05f, 0.25f, 1.45f, 2.56f)) {
                drawBoxPart(shader, stack, vpMatrix, px, 1.74f, pz, 0.14f, 0.88f, 0.16f)
            }
        }
        // Solid upper rear brow fascia (closes gap between roof & rear windshield!)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.12f, 2.58f, 2.02f, 0.28f, 0.14f)
        shader.setMaterial(0.12f, 0.14f, 0.16f, roughness = 0.6f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.66f, 2.60f, 0.08f, 0.66f, 0.08f) // center divider mullion
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.98f, 2.60f, 1.88f, 0.07f, 0.08f) // top gasket
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.34f, 2.60f, 1.88f, 0.07f, 0.08f) // bottom gasket

        // Sculpted curved rounded-edge bus roof crown + AC pod + glowing route header bar
        shader.setMaterial(0.92f, 0.93f, 0.95f, roughness = 0.36f, metallic = 0.22f)
        stack.push(); stack.translate(0f, 2.22f, 0f); roundedBusRoof.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.76f, 0.78f, 0.82f, roughness = 0.45f, metallic = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.38f, 0.55f, 1.18f, 0.18f, 1.35f)
        shader.setMaterial(1.0f, 0.82f, 0.14f, roughness = 0.2f, emissiveR = 0.65f, emissiveG = 0.50f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.14f, 2.66f, 1.04f, 0.16f, 0.05f)

        // Heavy steel front & rear bumpers + brake lights + amber turn indicators + headlights
        shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.42f, metallic = 0.65f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.46f, -2.66f, 2.08f, 0.22f, 0.16f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.46f, 2.68f, 2.08f, 0.22f, 0.16f)
        val br = if (isBraking) 1.0f else 0.56f
        val be = if (isBraking) 1.0f else 0.22f
        shader.setMaterial(br, 0.05f, 0.05f, roughness = 0.08f, emissiveR = be)
        drawBoxPart(shader, stack, vpMatrix, -0.74f, 0.82f, 2.66f, 0.32f, 0.18f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.74f, 0.82f, 2.66f, 0.32f, 0.18f, 0.06f)
        shader.setMaterial(1.0f, 0.62f, 0.08f, roughness = 0.12f, emissiveR = 0.45f, emissiveG = 0.25f)
        drawBoxPart(shader, stack, vpMatrix, -0.74f, 1.02f, 2.66f, 0.24f, 0.10f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.74f, 1.02f, 2.66f, 0.24f, 0.10f, 0.06f)
        shader.setMaterial(1.0f, 0.96f, 0.72f, roughness = 0.08f, emissiveR = 0.95f, emissiveG = 0.88f, emissiveB = 0.5f)
        drawBoxPart(shader, stack, vpMatrix, -0.70f, 0.78f, -2.65f, 0.28f, 0.16f, 0.06f)
        drawBoxPart(shader, stack, vpMatrix, 0.70f, 0.78f, -2.65f, 0.28f, 0.16f, 0.06f)

        // Visibly seated boarded passengers inside the cabin (drawn BEFORE tinted rear glass!)
        val pColors = arrayOf(
            floatArrayOf(0.92f, 0.34f, 0.24f),
            floatArrayOf(0.24f, 0.78f, 0.46f),
            floatArrayOf(0.96f, 0.76f, 0.18f)
        )
        val pSlots = arrayOf(
            floatArrayOf(-0.56f, -0.45f),
            floatArrayOf(0.56f, 0.55f),
            floatArrayOf(-0.56f, 1.55f)
        )
        for (i in 0 until boardedCount.coerceIn(0, 3)) {
            val px = pSlots[i][0]; val pz = pSlots[i][1]; val pc = pColors[i]
            shader.setMaterial(pc[0], pc[1], pc[2], roughness = 0.7f)
            stack.push(); stack.translate(px, 1.24f, pz); stack.scale(0.32f, 0.44f, 0.24f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.68f, 0.50f, 0.36f, roughness = 0.62f)
            stack.push(); stack.translate(px, 1.58f, pz); stack.scale(0.20f, 0.22f, 0.20f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }

        // Draw dark reflective tinted glass LAST so interior depth blending reads cleanly!
        shader.setMaterial(0.10f, 0.22f, 0.34f, a = 0.56f, roughness = 0.06f, metallic = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.66f, 2.58f, 1.80f, 0.60f, 0.03f) // framed rear windshield
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.72f, -2.58f, 1.86f, 0.84f, 0.03f) // front windshield
        drawBoxPart(shader, stack, vpMatrix, -1.00f, 1.72f, 0f, 0.03f, 0.80f, 4.92f)
        drawBoxPart(shader, stack, vpMatrix, 1.00f, 1.72f, 0f, 0.03f, 0.80f, 4.92f)
        stack.pop()
    }

    /**
     * High-visibility illuminated stopping zone corridor, checkered stop bar, pulsing corner beacons
     * & overhead gantry arch so players can unmistakably see where to brake and stop!
     */
    fun drawMissionDestinationZone(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldZ: Float,
        isBoatJetty: Boolean,
        isRailway: Boolean
    ) {
        if (worldZ < -88f || worldZ > 24f) return
        val zoneHalfLen = 14.5f // unmistakable long glowing stopping pad matching trigger window!
        if (isBoatJetty) {
            // Wooden safe rescue jetty dock on Kaptai Lake with emerald beacon corridor
            shader.setMaterial(0.46f, 0.28f, 0.14f, roughness = 0.85f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.18f, worldZ, 8.8f, 0.30f, 5.2f)
            shader.setMaterial(0.08f, 0.92f, 0.56f, a = 0.36f, roughness = 0.2f, emissiveG = 0.72f, emissiveB = 0.36f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.07f, worldZ + zoneHalfLen * 0.5f, 7.6f, 0.06f, zoneHalfLen)
            for (px in floatArrayOf(-3.6f, 3.6f)) {
                shader.setMaterial(0.32f, 0.20f, 0.10f, roughness = 0.9f)
                drawBoxPart(shader, stack, vpMatrix, px, 1.35f, worldZ, 0.30f, 2.7f, 0.30f)
                shader.setMaterial(0.18f, 1.0f, 0.55f, roughness = 0.1f, emissiveG = 0.98f, emissiveB = 0.5f)
                stack.push(); stack.translate(px, 2.85f, worldZ); stack.scale(0.52f, 0.52f, 0.52f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            }
            shader.setMaterial(0.08f, 0.72f, 0.44f, roughness = 0.3f, emissiveG = 0.55f, emissiveB = 0.30f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 2.95f, worldZ, 7.8f, 0.62f, 0.26f)
        } else {
            val barR = if (isRailway) 1.0f else 0.12f
            val barG = if (isRailway) 0.80f else 0.88f
            val barB = if (isRailway) 0.08f else 0.48f
            // Illuminated green/gold stopping pad spanning the full entry zone ahead of the stop line
            shader.setMaterial(0.08f, 0.88f, 0.42f, a = 0.28f, roughness = 0.25f, emissiveG = 0.58f, emissiveB = 0.22f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.065f, worldZ + zoneHalfLen * 0.42f, 7.4f, 0.04f, zoneHalfLen * 0.95f)
            // Side glowing bumper guide rails flanking the stopping box
            for (sx in floatArrayOf(-3.8f, 3.8f)) {
                shader.setMaterial(barR, barG, barB, roughness = 0.25f, emissiveR = barR * 0.55f, emissiveG = barG * 0.55f, emissiveB = barB * 0.55f)
                drawBoxPart(shader, stack, vpMatrix, sx, 0.22f, worldZ + zoneHalfLen * 0.42f, 0.22f, 0.34f, zoneHalfLen * 0.95f)
                // Twin front & rear beacon lights
                for (bz in floatArrayOf(worldZ, worldZ + zoneHalfLen * 0.9f)) {
                    shader.setMaterial(1.0f, 0.22f, 0.16f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.22f)
                    stack.push(); stack.translate(sx, 1.35f, bz); stack.scale(0.42f, 0.42f, 0.42f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                    shader.setMaterial(0.32f, 0.36f, 0.42f, roughness = 0.4f, metallic = 0.75f)
                    drawBoxPart(shader, stack, vpMatrix, sx, 0.65f, bz, 0.18f, 1.3f, 0.18f)
                }
            }
            // Overhead high-visibility gantry arch
            shader.setMaterial(0.34f, 0.38f, 0.44f, roughness = 0.4f, metallic = 0.75f)
            drawBoxPart(shader, stack, vpMatrix, -4.1f, 2.7f, worldZ, 0.32f, 5.4f, 0.32f)
            drawBoxPart(shader, stack, vpMatrix, 4.1f, 2.7f, worldZ, 0.32f, 5.4f, 0.32f)
            shader.setMaterial(barR, barG, barB, roughness = 0.22f, emissiveR = barR * 0.60f, emissiveG = barG * 0.60f, emissiveB = barB * 0.60f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 5.05f, worldZ, 8.8f, 0.80f, 0.40f)
            // Crisp white/red checkered target STOP strip across all 3 lanes
            for (ci in 0..7) {
                val isRed = ci % 2 == 0
                if (isRed) shader.setMaterial(0.95f, 0.12f, 0.12f, roughness = 0.3f, emissiveR = 0.55f)
                else shader.setMaterial(0.98f, 0.98f, 0.96f, roughness = 0.3f, emissiveR = 0.25f, emissiveG = 0.25f, emissiveB = 0.25f)
                drawBoxPart(shader, stack, vpMatrix, -3.22f + ci * 0.92f, 0.09f, worldZ, 0.92f, 0.07f, 1.35f)
            }
        }
    }

    fun drawRailwayTracks(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray, segZ: Float, laneSpacing: Float) {
        // Authentic crushed-granite railway ballast bed underneath sleepers
        shader.setMaterial(0.95f, 0.92f, 0.88f, roughness = 0.96f, textureId = texBallast)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.005f, segZ, laneSpacing * 3.25f, 0.02f, 12.1f)
        // Dark creosote wooden sleepers
        shader.setMaterial(0.32f, 0.22f, 0.14f, roughness = 0.94f)
        for (szOff in -5..5) {
            drawBoxPart(shader, stack, vpMatrix, 0f, 0.022f, segZ + szOff * 1.08f, laneSpacing * 3.1f, 0.045f, 0.24f)
        }
        // Gleaming brushed steel rails along all 3 lanes
        shader.setMaterial(0.76f, 0.80f, 0.84f, roughness = 0.20f, metallic = 0.92f)
        for (lane in -1..1) {
            val lx = lane * laneSpacing
            drawBoxPart(shader, stack, vpMatrix, lx - 0.68f, 0.068f, segZ, 0.10f, 0.085f, 12.1f)
            drawBoxPart(shader, stack, vpMatrix, lx + 0.68f, 0.068f, segZ, 0.10f, 0.085f, 12.1f)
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

        // Main steel carriage body (authentic Bangladesh Railway livery!)
        val hullH = roofWorldY - 0.26f
        val hullCenterY = 0.26f + hullH * 0.5f
        if (carriage.isLocomotive) {
            // Classic Bangladesh Railway forest green & golden-yellow diesel locomotive (Ref Image 2 middle!)
            shader.setMaterial(0.08f, 0.42f, 0.24f, roughness = 0.36f, metallic = 0.32f)
            drawBoxPart(shader, stack, vpMatrix, worldX, hullCenterY, bodyCenterZ, 2.02f, hullH, bodyLen)
            shader.setMaterial(0.95f, 0.78f, 0.18f, roughness = 0.38f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 1.08f, bodyCenterZ, 2.06f, 0.42f, bodyLen + 0.02f)
        } else {
            shader.setMaterial(bodyR, bodyG, bodyB, roughness = 0.36f, metallic = 0.32f)
            drawBoxPart(shader, stack, vpMatrix, worldX, hullCenterY, bodyCenterZ, 1.98f, hullH, bodyLen)
            // Decorative side livery stripe
            shader.setMaterial(stripeR, stripeG, stripeB, roughness = 0.42f, metallic = 0.25f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 1.05f, bodyCenterZ, 2.02f, 0.28f, bodyLen + 0.02f)
        }

        // Completely FLAT-COLLISION, SMOOTH, SEAMLESS arched metallic roof deck (ZERO obstacles!)
        // Gently curved vault catches sunlight along center spine with red/green BR stripes (Ref Images 1 & 2)
        val roofTex = texRoof
        shader.setMaterial(1.0f, 1.0f, 1.0f, roughness = 0.34f, metallic = 0.56f, textureId = roofTex)
        stack.push()
        stack.translate(worldX, roofWorldY - 0.035f, bodyCenterZ)
        stack.scale(1.98f, 1.0f, bodyLen + 0.14f)
        archedRoof.draw(shader, stack, vpMatrix)
        stack.pop()

        // Seamless flexible dark rubber gangway / vestibule coupling bridging coaches with zero visible gap
        if (!carriage.isLocomotive) {
            shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.85f)
            drawBoxPart(shader, stack, vpMatrix, worldX, hullCenterY - 0.02f, wzBack - 0.04f, 1.48f, hullH - 0.08f, 0.30f)
        }

        // Passenger windows with dark reflective glass & vestibule end doors
        if (carriage.kind != TrainKind.FREIGHT) {
            val winCount = (bodyLen / 2.0f).toInt().coerceIn(2, 6)
            shader.setMaterial(0.14f, 0.26f, 0.40f, roughness = 0.08f, metallic = 0.82f)
            for (wi in 0 until winCount) {
                val wz = wzBack + 1.1f + wi * ((bodyLen - 2.2f) / (winCount - 1).coerceAtLeast(1))
                drawBoxPart(shader, stack, vpMatrix, worldX - 1.01f, 1.62f, wz, 0.04f, 0.54f, 0.94f)
                drawBoxPart(shader, stack, vpMatrix, worldX + 1.01f, 1.62f, wz, 0.04f, 0.54f, 0.94f)
            }
            // Doors at coach ends
            shader.setMaterial(0.24f, 0.26f, 0.28f, roughness = 0.4f, metallic = 0.5f)
            drawBoxPart(shader, stack, vpMatrix, worldX - 1.01f, 1.24f, wzBack + 0.55f, 0.05f, 1.42f, 0.56f)
            drawBoxPart(shader, stack, vpMatrix, worldX + 1.01f, 1.24f, wzBack + 0.55f, 0.05f, 1.42f, 0.56f)
        }

        // Locomotive front nose: crimson red apron, yellow cowcatcher, BR emblem, twin headlights (NEVER obstructing roof!)
        if (carriage.isLocomotive) {
            val frontFaceZ = if (carriage.movement == TrainMovement.INCOMING || carriage.movement == TrainMovement.STATION_ARRIVE) bodyFront else wzBack
            val faceDir = if (frontFaceZ == bodyFront) 1f else -1f
            // Split cab windshield
            shader.setMaterial(0.12f, 0.22f, 0.34f, roughness = 0.08f, metallic = 0.88f)
            drawBoxPart(shader, stack, vpMatrix, worldX - 0.40f, 1.78f, frontFaceZ + faceDir * 0.03f, 0.68f, 0.52f, 0.06f)
            drawBoxPart(shader, stack, vpMatrix, worldX + 0.40f, 1.78f, frontFaceZ + faceDir * 0.03f, 0.68f, 0.52f, 0.06f)
            // Classic crimson red locomotive nose lower apron + yellow V band
            shader.setMaterial(0.84f, 0.14f, 0.16f, roughness = 0.38f, metallic = 0.22f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 0.56f, frontFaceZ + faceDir * 0.10f, 1.96f, 0.62f, 0.24f)
            // Circular BR crest emblem on front nose
            shader.setMaterial(0.06f, 0.56f, 0.28f, roughness = 0.25f)
            stack.push(); stack.translate(worldX, 1.12f, frontFaceZ + faceDir * 0.08f); stack.scale(0.36f, 0.36f, 0.08f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            shader.setMaterial(0.95f, 0.16f, 0.18f, roughness = 0.25f)
            stack.push(); stack.translate(worldX, 1.12f, frontFaceZ + faceDir * 0.10f); stack.scale(0.20f, 0.20f, 0.08f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            // Twin bright headlights + brow lamp (flush on front face, NOT on top of roof)
            val blink = 0.82f + 0.18f * sin(animTime * 10f)
            shader.setMaterial(1.0f, 0.96f, 0.68f, roughness = 0.08f, emissiveR = 1.0f * blink, emissiveG = 0.90f * blink, emissiveB = 0.48f)
            drawBoxPart(shader, stack, vpMatrix, worldX - 0.58f, 0.95f, frontFaceZ + faceDir * 0.06f, 0.28f, 0.22f, 0.08f)
            drawBoxPart(shader, stack, vpMatrix, worldX + 0.58f, 0.95f, frontFaceZ + faceDir * 0.06f, 0.28f, 0.22f, 0.08f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 2.22f, frontFaceZ + faceDir * 0.05f, 0.34f, 0.16f, 0.08f)
            // Cowcatcher steel grille
            shader.setMaterial(0.24f, 0.26f, 0.28f, roughness = 0.45f, metallic = 0.75f)
            drawBoxPart(shader, stack, vpMatrix, worldX, 0.26f, frontFaceZ + faceDir * 0.24f, 1.72f, 0.22f, 0.26f)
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
            shader.setMaterial(0.96f, 0.70f, 0.10f, roughness = 0.48f, metallic = 0.35f)
            drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 1.98f, 0.18f, hyp)
            shader.setMaterial(1.0f, 0.92f, 0.32f, roughness = 0.2f, emissiveR = 0.5f, emissiveG = 0.4f)
            drawBoxPart(shader, stack, vpMatrix, -0.94f, 0.14f, 0f, 0.10f, 0.14f, hyp)
            drawBoxPart(shader, stack, vpMatrix, 0.94f, 0.14f, 0f, 0.10f, 0.14f, hyp)
            stack.pop()
            shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.72f)
            drawBoxPart(shader, stack, vpMatrix, worldX, roofWorldY * 0.26f, bodyFront + rampWorldLen * 0.24f, 1.84f, roofWorldY * 0.52f, rampWorldLen * 0.48f)
        }
        // STRICT: ZERO raised roof vents, boxes, barriers or obstacles on train roofs.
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
     * Elevated Dhaka Metro Rail concrete viaduct on massive T-shaped pillars, green MRT Line-6 edge
     * stripe, catenary lamp masts, flowering median hedge & distant parallel road lane.
     * Physically elevated ABOVE the road (y = 5.4m), NEVER ground-level.
     */
    fun drawElevatedMetroViaductSegment(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        segZ: Float,
        index: Int,
        animTime: Float
    ) {
        val vX = 6.2f
        val deckY = 5.45f
        val concreteTex = texConcrete

        // Lush flowering green median hedge under viaduct separating playable road from service lane (Ref Images 1 & 2)
        shader.setMaterial(0.14f, 0.48f, 0.16f, roughness = 0.88f)
        drawBoxPart(shader, stack, vpMatrix, 4.35f, 0.42f, segZ, 0.85f, 0.72f, 12.1f)
        shader.setMaterial(0.24f, 0.66f, 0.20f, roughness = 0.84f)
        for (hz in floatArrayOf(-4.2f, -1.4f, 1.4f, 4.2f)) {
            stack.push(); stack.translate(4.35f, 0.78f, segZ + hz); stack.scale(0.95f, 0.56f, 1.9f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        }

        // Soft ground shadow directly beneath the elevated viaduct deck (grounds it above road!)
        shader.setMaterial(0.02f, 0.02f, 0.04f, a = 0.28f, roughness = 1f)
        drawBoxPart(shader, stack, vpMatrix, vX, 0.015f, segZ, 4.5f, 0.02f, 12.2f)

        // Massive precast concrete T-shaped viaduct pier (matching Ref Images 1 & 2 top!)
        shader.setMaterial(0.96f, 0.96f, 0.96f, roughness = 0.78f, textureId = concreteTex)
        drawBoxPart(shader, stack, vpMatrix, vX, 0.28f, segZ, 2.2f, 0.56f, 2.0f)       // footing plinth
        drawBoxPart(shader, stack, vpMatrix, vX, 2.55f, segZ, 1.28f, 4.25f, 1.35f)     // column shaft
        drawBoxPart(shader, stack, vpMatrix, vX, 4.82f, segZ, 3.8f, 0.68f, 1.68f)      // T-pier cap

        // Elevated continuous concrete box/U-girder viaduct deck
        drawBoxPart(shader, stack, vpMatrix, vX, deckY, segZ, 4.2f, 0.96f, 12.2f)
        // Parapet side walls
        drawBoxPart(shader, stack, vpMatrix, vX - 1.98f, deckY + 0.64f, segZ, 0.28f, 0.72f, 12.2f)
        drawBoxPart(shader, stack, vpMatrix, vX + 1.98f, deckY + 0.64f, segZ, 0.28f, 0.72f, 12.2f)
        // Authentic Dhaka MRT Line-6 green edge accent stripe (matching Ref Image 3!)
        shader.setMaterial(0.06f, 0.56f, 0.30f, roughness = 0.42f)
        drawBoxPart(shader, stack, vpMatrix, vX - 2.13f, deckY + 0.48f, segZ, 0.05f, 0.24f, 12.2f)

        // Overhead catenary / twin lighting mast mounted atop viaduct pier
        shader.setMaterial(0.38f, 0.42f, 0.46f, roughness = 0.34f, metallic = 0.80f)
        drawBoxPart(shader, stack, vpMatrix, vX - 1.98f, deckY + 2.45f, segZ, 0.14f, 3.2f, 0.14f)
        drawBoxPart(shader, stack, vpMatrix, vX - 1.05f, deckY + 4.02f, segZ, 1.95f, 0.10f, 0.10f)
        // Twin streetlamp arm leaning over carriageway below
        drawBoxPart(shader, stack, vpMatrix, vX - 2.85f, deckY + 2.9f, segZ, 1.7f, 0.09f, 0.09f)
        shader.setMaterial(1.0f, 0.96f, 0.80f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.82f, emissiveB = 0.45f)
        drawBoxPart(shader, stack, vpMatrix, vX - 3.65f, deckY + 2.82f, segZ, 0.30f, 0.10f, 0.18f)

        // Distant ambient decorative service-lane traffic outside playable 3 lanes (bustling Dhaka avenue!)
        if (segZ > -58f && index % 2 == 0) {
            val tOffset = ((animTime * 4.5f + index * 3.1f) % 10f) - 5f
            val tx = 7.4f
            stack.push()
            stack.translate(tx, 0f, segZ + tOffset)
            stack.scale(0.86f, 0.86f, 0.86f)
            if (index % 4 == 0) draw3DBus(shader, stack, vpMatrix) else draw3DCar(shader, stack, vpMatrix, index)
            stack.pop()
        }
    }

    /**
     * Animated sleek white/green/red Dhaka MRT Line-6 metro train gliding overhead strictly
     * inside [minViaductZ..maxViaductZ] so coaches NEVER float past viaduct deck ends!
     */
    fun drawOverheadDhakaMetroTrain(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        leadWorldZ: Float,
        animTime: Float,
        minViaductZ: Float,
        maxViaductZ: Float
    ) {
        val vX = 5.95f
        val baseY = 6.08f
        val carLen = 9.4f
        val gap = 0.32f
        val numCars = 4

        for (i in 0 until numCars) {
            val cz = leadWorldZ - i * (carLen + gap)
            val cFront = cz + carLen * 0.5f
            val cBack = cz - carLen * 0.5f
            // Strictly clip coaches outside active concrete viaduct deck span (zero floating!)
            if (cz < -90f || cz > 18f || cBack < minViaductZ - 1.0f || cFront > maxViaductZ + 1.0f) continue
            val isHead = i == 0

            // Sleek stainless-white aerodynamic metro body
            shader.setMaterial(0.95f, 0.96f, 0.98f, roughness = 0.22f, metallic = 0.28f)
            drawBoxPart(shader, stack, vpMatrix, vX, baseY + 1.15f, cz, 2.38f, 2.15f, carLen)
            // Signature MRT Line-6 green upper & side stripes + crimson red door accent (Ref Images 1, 2 & 3!)
            shader.setMaterial(0.04f, 0.56f, 0.30f, roughness = 0.28f)
            drawBoxPart(shader, stack, vpMatrix, vX - 1.21f, baseY + 1.78f, cz, 0.04f, 0.24f, carLen)
            drawBoxPart(shader, stack, vpMatrix, vX - 1.21f, baseY + 0.58f, cz, 0.04f, 0.18f, carLen)
            shader.setMaterial(0.84f, 0.14f, 0.18f, roughness = 0.30f)
            drawBoxPart(shader, stack, vpMatrix, vX - 1.22f, baseY + 1.12f, cz - 2.2f, 0.04f, 1.38f, 0.16f)
            drawBoxPart(shader, stack, vpMatrix, vX - 1.22f, baseY + 1.12f, cz + 2.2f, 0.04f, 1.38f, 0.16f)

            // Large dark tinted panoramic side windows
            shader.setMaterial(0.10f, 0.18f, 0.28f, roughness = 0.08f, metallic = 0.85f)
            for (wz in floatArrayOf(-3.4f, 0f, 3.4f)) {
                drawBoxPart(shader, stack, vpMatrix, vX - 1.21f, baseY + 1.22f, cz + wz, 0.04f, 0.78f, 2.2f)
            }
            // Roof AC pods & dark flexible inter-car bellows coupling
            shader.setMaterial(0.76f, 0.78f, 0.82f, roughness = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, vX, baseY + 2.30f, cz, 1.65f, 0.20f, 4.6f)
            if (i < numCars - 1) {
                shader.setMaterial(0.20f, 0.22f, 0.24f, roughness = 0.85f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 1.12f, cz - carLen * 0.5f - gap * 0.5f, 1.95f, 1.88f, gap + 0.12f)
            }
            // Overhead diamond pantograph on coach 1 & 3 (matching Ref Image 3!)
            if (i == 1 || i == 3) {
                shader.setMaterial(0.18f, 0.20f, 0.22f, roughness = 0.35f, metallic = 0.85f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 2.75f, cz, 0.12f, 0.75f, 0.95f)
                shader.setMaterial(0.96f, 0.82f, 0.16f, roughness = 0.3f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 3.16f, cz, 1.35f, 0.08f, 0.12f)
            }

            // Iconic MRT aerodynamic front cab (+Z facing player camera!)
            if (isHead) {
                val fz = cz + carLen * 0.5f + 0.04f
                shader.setMaterial(0.06f, 0.56f, 0.30f, roughness = 0.28f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 2.04f, fz, 2.24f, 0.28f, 0.12f)
                shader.setMaterial(0.08f, 0.12f, 0.18f, roughness = 0.08f, metallic = 0.88f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 1.36f, fz + 0.02f, 2.04f, 0.92f, 0.10f)
                // Red MRT nose V-accent & twin bright headlights
                shader.setMaterial(0.86f, 0.14f, 0.18f, roughness = 0.32f)
                drawBoxPart(shader, stack, vpMatrix, vX, baseY + 0.58f, fz + 0.03f, 2.16f, 0.34f, 0.12f)
                val pulse = 0.88f + 0.12f * sin(animTime * 8f)
                shader.setMaterial(1.0f, 0.96f, 0.76f, roughness = 0.08f, emissiveR = 1.0f * pulse, emissiveG = 0.92f * pulse, emissiveB = 0.6f)
                drawBoxPart(shader, stack, vpMatrix, vX - 0.78f, baseY + 0.52f, fz + 0.06f, 0.32f, 0.18f, 0.08f)
                drawBoxPart(shader, stack, vpMatrix, vX + 0.78f, baseY + 0.52f, fz + 0.06f, 0.32f, 0.18f, 0.08f)
            }
        }
    }

    /**
     * High-clearance steel truss pedestrian / railway foot-overbridge spanning cleanly overhead.
     */
    fun drawOverheadFootbridge(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldZ: Float,
        isRailwayStyle: Boolean
    ) {
        val deckY = 6.2f
        val spanW = 14.5f
        val mainColor = if (isRailwayStyle) Triple(0.58f, 0.24f, 0.18f) else Triple(0.36f, 0.42f, 0.50f)
        shader.setMaterial(mainColor.first, mainColor.second, mainColor.third, roughness = 0.45f, metallic = 0.72f)
        // Side staircase towers outside playable road
        drawBoxPart(shader, stack, vpMatrix, -spanW * 0.5f, deckY * 0.5f, worldZ, 1.4f, deckY, 2.2f)
        drawBoxPart(shader, stack, vpMatrix, spanW * 0.5f, deckY * 0.5f, worldZ, 1.4f, deckY, 2.2f)
        // Overhead steel bridge deck & side trusses
        drawBoxPart(shader, stack, vpMatrix, 0f, deckY, worldZ, spanW, 0.42f, 2.1f)
        drawBoxPart(shader, stack, vpMatrix, 0f, deckY + 1.05f, worldZ + 0.95f, spanW, 0.16f, 0.16f)
        drawBoxPart(shader, stack, vpMatrix, 0f, deckY + 1.05f, worldZ - 0.95f, spanW, 0.16f, 0.16f)
        for (px in -5..5 step 2) {
            drawBoxPart(shader, stack, vpMatrix, px * 1.2f, deckY + 0.55f, worldZ + 0.95f, 0.14f, 1.1f, 0.14f)
            drawBoxPart(shader, stack, vpMatrix, px * 1.2f, deckY + 0.55f, worldZ - 0.95f, 0.14f, 1.1f, 0.14f)
        }
    }

    /**
     * Elevated Dhaka Flyover concrete deck barriers, street lamps & textured tall Dhaka skyline below.
     */
    fun drawFlyoverSegmentDecor(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        segZ: Float,
        roadWidth: Float,
        index: Int,
        animTime: Float = 0f
    ) {
        val halfW = roadWidth * 0.5f
        val concreteTex = texConcrete
        // Textured concrete Jersey side barriers
        shader.setMaterial(0.95f, 0.96f, 0.98f, roughness = 0.78f, textureId = concreteTex)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.22f, 0.58f, segZ, 0.36f, 1.16f, 12.1f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.22f, 0.58f, segZ, 0.36f, 1.16f, 12.1f)

        // Yellow reflective safety stripe on barrier top
        shader.setMaterial(1.0f, 0.80f, 0.10f, roughness = 0.35f, emissiveR = 0.18f, emissiveG = 0.14f)
        drawBoxPart(shader, stack, vpMatrix, -halfW - 0.22f, 1.18f, segZ, 0.38f, 0.10f, 12.1f)
        drawBoxPart(shader, stack, vpMatrix, halfW + 0.22f, 1.18f, segZ, 0.38f, 0.10f, 12.1f)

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

        // Massive concrete support piers & textured Dhaka towers visible BELOW flyover deck!
        shader.setMaterial(0.86f, 0.88f, 0.90f, roughness = 0.86f, textureId = concreteTex)
        drawBoxPart(shader, stack, vpMatrix, -2.5f, -3.5f, segZ, 0.95f, 6.8f, 1.2f)
        drawBoxPart(shader, stack, vpMatrix, 2.5f, -3.5f, segZ, 0.95f, 6.8f, 1.2f)

        // Traffic moving underneath flyover along lower Dhaka avenue (y = -5.55f)
        if (segZ > -60f && index % 2 == 0) {
            val drift = ((animTime * 5.2f + index * 3.7f) % 10f) - 5f
            stack.push()
            stack.translate(-5.4f, -5.55f, segZ + drift)
            stack.scale(0.92f, 0.92f, 0.92f)
            if (index % 4 == 0) draw3DBus(shader, stack, vpMatrix) else draw3DCar(shader, stack, vpMatrix, index)
            stack.pop()

            stack.push()
            stack.translate(5.4f, -5.55f, segZ - drift * 0.8f)
            stack.scale(0.90f, 0.90f, 0.90f)
            draw3DCar(shader, stack, vpMatrix, index + 2)
            stack.pop()
        }

        val bH = 8.2f + (index % 3) * 3.8f
        val fTexL = texFacades[kotlin.math.abs(index) % 4]
        val fTexR = texFacades[kotlin.math.abs(index + 1) % 4]
        shader.setMaterial(0.95f, 0.94f, 0.92f, roughness = 0.72f, textureId = fTexL)
        drawBoxPart(shader, stack, vpMatrix, -10.2f, bH * 0.5f - 6.0f, segZ, 5.8f, bH, 7.2f)
        shader.setMaterial(0.92f, 0.95f, 0.98f, roughness = 0.72f, textureId = fTexR)
        drawBoxPart(shader, stack, vpMatrix, 10.2f, (bH + 2.2f) * 0.5f - 6.0f, segZ, 5.8f, bH + 2.2f, 7.2f)
    }

    /**
     * Authentic Rajbari Bangladesh Railway scenery (matching Ref Image 2 middle!):
     * - Left: tiled platform, bright blue corrugated canopy, waiting passengers, "রাজবাড়ী / RAJBARI" sign & telecom tower
     * - Right: lush riverbank sloping into shimmering river water, signal poles & coconut palms
     */
    fun drawRailwaySceneryProp(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        sideX: Float,
        worldZ: Float,
        index: Int,
        isUrbanMetro: Boolean,
        customBoardTexId: Int = 0
    ) {
        val isLeft = sideX < 0f
        val sideSign = if (isLeft) -1f else 1f
        val isFarLod = worldZ < -56f
        stack.push()
        stack.translate(sideX, 0f, worldZ)

        if (isUrbanMetro) {
            shader.setMaterial(0.76f, 0.78f, 0.80f, roughness = 0.65f, textureId = textures.getConcreteTexture())
            drawBoxPart(shader, stack, vpMatrix, sideSign * 0.6f, 1.4f, 0f, 0.45f, 2.8f, 0.65f)
            shader.setMaterial(0.06f, 0.56f, 0.30f, roughness = 0.45f)
            drawBoxPart(shader, stack, vpMatrix, sideSign * 0.3f, 2.95f, 0f, 1.4f, 0.24f, 6.0f)
        } else if (isLeft) {
            // Raised tiled Rajbari station platform + bright blue corrugated canopy (Ref Image 2 middle!)
            shader.setMaterial(0.84f, 0.72f, 0.58f, roughness = 0.82f)
            drawBoxPart(shader, stack, vpMatrix, -1.8f, 0.38f, 0f, 3.8f, 0.76f, 11.9f)
            // White safety edge strip
            shader.setMaterial(0.95f, 0.95f, 0.96f, roughness = 0.6f)
            drawBoxPart(shader, stack, vpMatrix, 0.02f, 0.77f, 0f, 0.20f, 0.04f, 11.9f)

            when (index % 3) {
                0 -> {
                    // Clean Bangladesh Railway station board showing ONLY the short Bengali station name
                    // Centered on the outer platform edge (world x=-5.0, clear of trains at x=-3.45..-1.35)
                    // and seated between potted plants (<=1.37m) and adjacent canopy height (3.22m).
                    val signTex = if (customBoardTexId != 0) customBoardTexId else texRajbariSign
                    drawBengaliLocationSign(
                        shader = shader,
                        stack = stack,
                        vpMatrix = vpMatrix,
                        x = 0.0f,
                        poleHeight = 1.50f,
                        z = 2.6f,
                        boardTexId = signTex,
                        width = 2.50f,
                        height = 1.22f
                    )
                    // Terracotta potted plants cleanly along platform base below board
                    if (!isFarLod) {
                        for (px in floatArrayOf(-0.90f, 0.0f, 0.85f)) {
                            shader.setMaterial(0.72f, 0.34f, 0.20f, roughness = 0.85f)
                            stack.push(); stack.translate(px, 0.94f, 2.5f); stack.scale(0.30f, 0.32f, 0.30f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
                            shader.setMaterial(0.16f, 0.56f, 0.20f, roughness = 0.82f)
                            stack.push(); stack.translate(px, 1.20f, 2.5f); stack.scale(0.42f, 0.34f, 0.42f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                        }
                    }
                    // Keep palm well behind the platform edge so fronds never overlap the signboard
                    drawCoconutTree(shader, stack, vpMatrix, -5.2f, -3.6f, -1f, sin(worldZ * 0.15f) * 2f)
                }
                1 -> {
                    // Bright blue corrugated platform shelter + waiting passenger silhouettes
                    shader.setMaterial(0.32f, 0.34f, 0.38f, roughness = 0.45f, metallic = 0.7f)
                    drawBoxPart(shader, stack, vpMatrix, -1.2f, 1.95f, -3.2f, 0.16f, 2.4f, 0.16f)
                    drawBoxPart(shader, stack, vpMatrix, -1.2f, 1.95f, 3.2f, 0.16f, 2.4f, 0.16f)
                    shader.setMaterial(0.08f, 0.46f, 0.84f, roughness = 0.42f, metallic = 0.35f)
                    drawBoxPart(shader, stack, vpMatrix, -2.0f, 3.22f, 0f, 3.6f, 0.18f, 8.8f)
                    if (!isFarLod) {
                        // Subtle stylized waiting passengers under canopy
                        val shirtCols = arrayOf(
                            floatArrayOf(0.86f, 0.26f, 0.26f),
                            floatArrayOf(0.22f, 0.62f, 0.84f),
                            floatArrayOf(0.95f, 0.76f, 0.18f)
                        )
                        for (p in 0..2) {
                            val pz = -2.2f + p * 2.2f
                            val sc = shirtCols[p]
                            shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.7f)
                            drawBoxPart(shader, stack, vpMatrix, -1.6f, 1.48f, pz, 0.34f, 0.82f, 0.34f)
                            shader.setMaterial(0.72f, 0.54f, 0.40f, roughness = 0.7f)
                            stack.push(); stack.translate(-1.6f, 2.04f, pz); stack.scale(0.24f, 0.26f, 0.24f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                        }
                    }
                }
                else -> {
                    // Red-and-white lattice telecom tower + lush palm trees behind platform (Ref Image 2 middle!)
                    drawCoconutTree(shader, stack, vpMatrix, -3.8f, 0.8f, -1f, sin(worldZ * 0.2f) * 2f)
                    if (!isFarLod) {
                        for (sec in 0..4) {
                            shader.setMaterial(if (sec % 2 == 0) 0.90f else 0.96f, if (sec % 2 == 0) 0.16f else 0.96f, if (sec % 2 == 0) 0.18f else 0.96f, roughness = 0.45f)
                            val sW = 0.95f - sec * 0.14f
                            drawBoxPart(shader, stack, vpMatrix, -4.6f, 1.4f + sec * 1.4f, -3.2f, sW, 1.25f, sW)
                        }
                    }
                }
            }
        } else {
            // Right side of Rajbari railway: shimmering riverbank + signal pole + palms (Ref Image 2 middle!)
            val waterTex = texWater
            shader.setMaterial(0.84f, 0.95f, 1.0f, roughness = 0.10f, metallic = 0.48f, textureId = waterTex)
            drawBoxPart(shader, stack, vpMatrix, 6.2f, -0.04f, 0f, 9.8f, 0.06f, 12.2f)
            // Grassy green riverbank slope
            shader.setMaterial(0.24f, 0.56f, 0.18f, roughness = 0.9f)
            drawBoxPart(shader, stack, vpMatrix, 0.8f, 0.06f, 0f, 1.9f, 0.18f, 12.1f)
            if (index % 3 == 0) {
                shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.4f, metallic = 0.75f)
                drawBoxPart(shader, stack, vpMatrix, 0.1f, 2.1f, 0f, 0.16f, 4.2f, 0.16f)
                drawBoxPart(shader, stack, vpMatrix, 0.1f, 3.9f, 0.12f, 0.42f, 0.86f, 0.24f)
                shader.setMaterial(0.95f, 0.18f, 0.16f, roughness = 0.1f, emissiveR = 0.9f, emissiveG = 0.1f)
                stack.push(); stack.translate(0.1f, 4.10f, 0.26f); stack.scale(0.18f, 0.18f, 0.10f); sphere.draw(shader, stack, vpMatrix); stack.pop()
                shader.setMaterial(0.16f, 0.92f, 0.32f, roughness = 0.1f, emissiveR = 0.1f, emissiveG = 0.85f, emissiveB = 0.2f)
                stack.push(); stack.translate(0.1f, 3.72f, 0.26f); stack.scale(0.18f, 0.18f, 0.10f); sphere.draw(shader, stack, vpMatrix); stack.pop()
            } else {
                drawCoconutTree(shader, stack, vpMatrix, 0.9f, 0f, 1f, sin(worldZ * 0.2f) * 2f)
            }
        }
        stack.pop()
    }

    /**
     * Concrete rural village bridge spanning the right-hand side canal (matching Ref Image 2 bottom!).
     */
    fun drawVillageCanalBridge(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float
    ) {
        val cTex = texConcrete
        shader.setMaterial(0.92f, 0.90f, 0.86f, roughness = 0.80f, textureId = cTex)
        drawBoxPart(shader, stack, vpMatrix, worldX, 0.72f, worldZ, 9.2f, 0.34f, 2.8f)
        drawBoxPart(shader, stack, vpMatrix, worldX, 1.16f, worldZ + 1.25f, 9.2f, 0.56f, 0.24f)
        drawBoxPart(shader, stack, vpMatrix, worldX, 1.16f, worldZ - 1.25f, 9.2f, 0.56f, 0.24f)
        for (px in floatArrayOf(-3.2f, 0f, 3.2f)) {
            drawBoxPart(shader, stack, vpMatrix, worldX + px, 0.20f, worldZ, 0.65f, 1.1f, 2.5f)
        }
    }

    private fun drawFloatingLog(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        shader.setMaterial(0.38f, 0.22f, 0.10f, roughness = 0.90f)
        stack.push()
        stack.translate(0f, 0.16f, 0f)
        stack.rotate(90f, 0f, 0f, 1f)
        stack.scale(0.38f, 1.85f, 0.38f)
        cylinder.draw(shader, stack, vpMatrix)
        stack.pop()
        // Subtle white foam wake around floating log
        shader.setMaterial(0.88f, 0.96f, 1.0f, a = 0.65f, roughness = 0.3f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.04f, 0.24f, 1.92f, 0.05f, 0.22f)
    }

    private fun drawSwimBoatHazard(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        // Pointed wooden Bangladeshi fishing boat on water lane
        shader.setMaterial(0.34f, 0.18f, 0.08f, roughness = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.24f, 0f, 1.28f, 0.42f, 3.1f)
        shader.setMaterial(0.82f, 0.66f, 0.34f, roughness = 0.84f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.64f, -0.15f, 1.12f, 0.54f, 1.4f)
        shader.setMaterial(0.88f, 0.96f, 1.0f, a = 0.62f, roughness = 0.3f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.04f, 1.56f, 1.44f, 0.06f, 0.32f)
    }

    /**
     * Glowing rescue marker / gift box pickup for Rajbari Railway Station Rescue Missions.
     */
    fun drawRescueMarker(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        worldZ: Float,
        animTime: Float
    ) {
        val bob = sin(animTime * 4.5f) * 0.16f
        val spin = (animTime * 95f) % 360f
        drawGroundShadowAt(shader, stack, vpMatrix, worldX, worldZ, 0.85f, 0.85f)
        stack.push()
        stack.translate(worldX, 0.92f + bob, worldZ)
        stack.rotate(spin, 0f, 1f, 0f)
        // Emerald rescue beacon halo
        shader.setMaterial(0.18f, 1.0f, 0.52f, a = 0.36f, roughness = 0.1f, emissiveG = 0.9f, emissiveB = 0.4f)
        stack.push(); stack.scale(0.95f, 0.95f, 0.95f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        // Golden gift box core with red ribbon
        shader.setMaterial(1.0f, 0.82f, 0.14f, roughness = 0.25f, metallic = 0.65f, emissiveR = 0.4f, emissiveG = 0.3f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.58f, 0.52f, 0.58f)
        shader.setMaterial(0.92f, 0.16f, 0.22f, roughness = 0.35f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.62f, 0.55f, 0.12f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 0.12f, 0.55f, 0.62f)
        stack.pop()
    }

    /**
     * Unified Bangladeshi signboard renderer:
     * - Poles terminate strictly at [poleHeight] (never overlap or cut through text)
     * - Solid dark backing plate prevents depth fighting/bleed-through from behind
     * - Textured front plate offset cleanly forward (+Z) facing the gameplay camera
     * - Slight self-illumination ensures crisp high-contrast Bengali legibility in any lighting
     */
    fun drawBengaliLocationSign(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        poleHeight: Float,
        z: Float,
        boardTexId: Int,
        width: Float = 2.6f,
        height: Float = 1.28f,
        withPosts: Boolean = true
    ) {
        if (boardTexId == 0) return
        val boardCy = poleHeight + height * 0.5f
        if (withPosts) {
            shader.setMaterial(0.28f, 0.30f, 0.34f, roughness = 0.55f, metallic = 0.65f)
            drawBoxPart(shader, stack, vpMatrix, x - width * 0.36f, poleHeight * 0.5f, z - 0.04f, 0.14f, poleHeight, 0.14f)
            drawBoxPart(shader, stack, vpMatrix, x + width * 0.36f, poleHeight * 0.5f, z - 0.04f, 0.14f, poleHeight, 0.14f)
        }
        // Solid opaque frame backing (prevents rear houses/trees clipping through board)
        shader.setMaterial(0.16f, 0.18f, 0.22f, roughness = 0.65f, metallic = 0.25f)
        drawBoxPart(shader, stack, vpMatrix, x, boardCy, z - 0.02f, width + 0.12f, height + 0.12f, 0.10f)
        // Front face cleanly offset in +Z facing camera so text never z-fights or clips
        shader.setMaterial(1f, 1f, 1f, roughness = 0.32f, emissiveR = 0.14f, emissiveG = 0.14f, emissiveB = 0.14f, textureId = boardTexId)
        drawBoxPart(shader, stack, vpMatrix, x, boardCy, z + 0.06f, width, height, 0.06f)
    }

    /**
     * High-clearance overhead Bangladeshi highway/location gantry signboard centered over the road
     * (x = 0, bottom clearance = 4.25m — well above buses, trucks & train roofs, immune to edge clipping
     * and roadside building/tree occlusion on portrait screens!).
     */
    fun drawOverheadLocationGantry(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        z: Float,
        boardTexId: Int,
        width: Float = 3.25f,
        height: Float = 1.08f
    ) {
        // Cull gantry BEFORE it nears the camera lens so it NEVER fills the HUD background (Android 16 bug!)
        if (boardTexId == 0 || z > -14f || z < -62f) return
        val bottomY = 4.65f
        val topBeamY = bottomY + height * 0.5f
        val spanHalf = 3.92f
        shader.setMaterial(0.38f, 0.42f, 0.48f, roughness = 0.40f, metallic = 0.78f)
        drawBoxPart(shader, stack, vpMatrix, -spanHalf, (bottomY + height + 0.25f) * 0.5f, z - 0.06f, 0.20f, bottomY + height + 0.25f, 0.20f)
        drawBoxPart(shader, stack, vpMatrix, spanHalf, (bottomY + height + 0.25f) * 0.5f, z - 0.06f, 0.20f, bottomY + height + 0.25f, 0.20f)
        drawBoxPart(shader, stack, vpMatrix, 0f, topBeamY, z - 0.10f, spanHalf * 2f + 0.2f, 0.16f, 0.16f)
        drawBengaliLocationSign(shader, stack, vpMatrix, 0f, bottomY, z + 0.02f, boardTexId, width, height, withPosts = false)
    }

    /**
     * Lightweight articulated villager NPC (walking, waving, sitting, farmer, shopkeeper, fisherman).
     */
    fun drawVillageNpc(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        animTime: Float,
        variant: Int,
        sitting: Boolean = false
    ) {
        val shirts = arrayOf(
            floatArrayOf(0.84f, 0.22f, 0.20f),
            floatArrayOf(0.14f, 0.52f, 0.78f),
            floatArrayOf(0.92f, 0.68f, 0.14f),
            floatArrayOf(0.18f, 0.62f, 0.32f),
            floatArrayOf(0.82f, 0.34f, 0.62f)
        )
        val sc = shirts[kotlin.math.abs(variant) % shirts.size]
        val lungi = if (variant % 2 == 0) floatArrayOf(0.16f, 0.28f, 0.44f) else floatArrayOf(0.28f, 0.22f, 0.18f)
        val bob = if (sitting) 0f else kotlin.math.abs(sin(animTime * 4.5f + variant)) * 0.06f
        val armWave = sin(animTime * 6.0f + variant * 1.4f) * 24f

        stack.push()
        stack.translate(x, if (sitting) -0.22f else bob, z)
        // Lower body (lungi/trousers)
        shader.setMaterial(lungi[0], lungi[1], lungi[2], roughness = 0.85f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.44f, 0f, 0.34f, if (sitting) 0.42f else 0.74f, 0.26f)
        // Shirt/panjabi torso
        shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.75f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.06f, 0f, 0.38f, 0.62f, 0.26f)
        // Head + hair
        shader.setMaterial(0.68f, 0.50f, 0.36f, roughness = 0.68f)
        stack.push(); stack.translate(0f, 1.54f, 0f); stack.scale(0.24f, 0.26f, 0.24f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.08f, 0.07f, 0.07f, roughness = 0.8f)
        stack.push(); stack.translate(0f, 1.62f, -0.02f); stack.scale(0.25f, 0.16f, 0.25f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        // Waving arm
        shader.setMaterial(sc[0], sc[1], sc[2], roughness = 0.75f)
        stack.push()
        stack.translate(0.24f, 1.24f, 0f)
        stack.rotate(-125f + armWave, 1f, 0f, 0f)
        stack.translate(0f, -0.20f, 0f)
        stack.scale(0.11f, 0.42f, 0.11f)
        cube.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.pop()
    }

    /**
     * Renders distinct landmark architecture & signboards per Bengali location:
     * - Katakhali Bazar / Mrigi Bazar / Antormor: busy market stalls, colorful awnings, shoppers & sign!
     * - Biswas Bari / Malipara / Shantinagar: large traditional Bangladeshi villa compound & sign!
     * - Chobdar Villa & Abdul Villa: TWO large side-by-side neighboring villas with INDIVIDUAL Bengali signboards!
     */
    fun drawLocationThemedScenery(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        loc: com.example.friendsfight.game.BanglaLocationDef,
        segZ: Float,
        segIdx: Int,
        animTime: Float,
        boardTex1: Int,
        boardTex2: Int
    ) {
        when (loc.style) {
            com.example.friendsfight.game.LocationStyle.MARKET_BAZAR -> {
                val awningColors = arrayOf(
                    floatArrayOf(0.08f, 0.46f, 0.78f),
                    floatArrayOf(0.86f, 0.22f, 0.16f),
                    floatArrayOf(0.10f, 0.56f, 0.28f),
                    floatArrayOf(0.95f, 0.62f, 0.08f)
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    // Push market stalls back clear of signboard corridor so awnings never clip sign text
                    val sx = side * 7.8f
                    val ac = awningColors[kotlin.math.abs(segIdx + if (side < 0) 0 else 2) % awningColors.size]
                    shader.setMaterial(0.82f, 0.76f, 0.68f, roughness = 0.85f)
                    drawBoxPart(shader, stack, vpMatrix, sx, 1.35f, segZ, 2.8f, 2.7f, 4.4f)
                    shader.setMaterial(ac[0], ac[1], ac[2], roughness = 0.58f)
                    drawBoxPart(shader, stack, vpMatrix, sx - side * 1.15f, 2.25f, segZ, 1.8f, 0.16f, 4.6f)
                    drawVillageNpc(shader, stack, vpMatrix, side * 5.2f, segZ + 0.8f, animTime, segIdx + if (side < 0) 0 else 3)
                    drawVillageNpc(shader, stack, vpMatrix, side * 5.4f, segZ - 1.6f, animTime, segIdx + 1, sitting = segIdx % 2 == 0)
                }
                if (segIdx % 3 == 0) {
                    // Sleek overhead bazar arch — culled before reaching camera lens!
                    drawOverheadLocationGantry(shader, stack, vpMatrix, segZ + 3.2f, boardTex1, 3.25f, 1.08f)
                }
            }
            com.example.friendsfight.game.LocationStyle.DUAL_VILLA -> {
                // ছব্দার ভিলা (LEFT) & আব্দুল ভিলা (RIGHT) — pushed back clear of roadside signposts!
                // Left house: Chobdar Villa (wall spans X = [-11.3, -6.5], Z = [segZ - 3.4, segZ + 3.4])
                shader.setMaterial(0.86f, 0.94f, 0.88f, roughness = 0.72f)
                drawBoxPart(shader, stack, vpMatrix, -8.9f, 2.6f, segZ, 4.8f, 5.2f, 6.8f)
                shader.setMaterial(0.10f, 0.48f, 0.28f, roughness = 0.62f)
                drawBoxPart(shader, stack, vpMatrix, -8.9f, 5.35f, segZ, 5.1f, 0.36f, 7.1f)
                // Chobdar Villa board cleanly IN FRONT of house wall (+Z = segZ + 4.45) & elevated above NPCs!
                drawBengaliLocationSign(shader, stack, vpMatrix, -4.45f, 2.35f, segZ + 4.45f, boardTex1, 2.65f, 1.30f)
                drawVillageNpc(shader, stack, vpMatrix, -5.6f, segZ + 1.4f, animTime, 2, sitting = true)

                // Right house: Abdul Villa (wall spans X = [+6.5, +11.3], Z = [segZ - 3.4, segZ + 3.4])
                shader.setMaterial(0.96f, 0.90f, 0.80f, roughness = 0.72f)
                drawBoxPart(shader, stack, vpMatrix, 8.9f, 2.7f, segZ, 4.8f, 5.4f, 6.8f)
                shader.setMaterial(0.68f, 0.28f, 0.14f, roughness = 0.62f)
                drawBoxPart(shader, stack, vpMatrix, 8.9f, 5.55f, segZ, 5.1f, 0.36f, 7.1f)
                // Abdul Villa board cleanly IN FRONT of house wall (+Z = segZ + 4.45) & elevated above NPCs!
                drawBengaliLocationSign(shader, stack, vpMatrix, 4.45f, 2.35f, segZ + 4.45f, boardTex2, 2.65f, 1.30f)
                drawVillageNpc(shader, stack, vpMatrix, 5.6f, segZ + 1.4f, animTime, 4, sitting = true)
            }
            com.example.friendsfight.game.LocationStyle.RESIDENTIAL_BARI -> {
                // বিশ্বাস বাড়ি / মালিপাড়া / শান্তিনগর — house set back to X = [-11.2, -6.4] clear of sign!
                shader.setMaterial(0.92f, 0.88f, 0.78f, roughness = 0.78f)
                drawBoxPart(shader, stack, vpMatrix, -8.8f, 2.3f, segZ, 4.8f, 4.6f, 6.6f)
                shader.setMaterial(0.76f, 0.28f, 0.18f, roughness = 0.65f)
                drawBoxPart(shader, stack, vpMatrix, -8.8f, 4.75f, segZ, 5.1f, 0.32f, 6.9f)
                if (segIdx % 3 == 0) {
                    drawBengaliLocationSign(shader, stack, vpMatrix, -4.40f, 2.35f, segZ + 4.35f, boardTex1, 2.70f, 1.32f)
                }
                drawVillageNpc(shader, stack, vpMatrix, -5.5f, segZ + 0.8f, animTime, segIdx, sitting = true)
                drawVillageNpc(shader, stack, vpMatrix, 5.3f, segZ + 0.6f, animTime, segIdx + 2, sitting = false)
            }
            com.example.friendsfight.game.LocationStyle.RIVER_TOWN,
            com.example.friendsfight.game.LocationStyle.RIVER_SWIM_WIDE,
            com.example.friendsfight.game.LocationStyle.RIVER_SWIM_SMALL -> {
                if (segIdx % 3 == 0) {
                    drawOverheadLocationGantry(shader, stack, vpMatrix, segZ + 3.0f, boardTex1, 3.25f, 1.08f)
                }
            }
            else -> {
                if (segIdx % 4 == 0) {
                    // Overhead gantry keeps every Dhaka/Gazipur/Chattogram/Rangpur/Rural sign unoccluded & centered
                    drawOverheadLocationGantry(shader, stack, vpMatrix, segZ + 3.0f, boardTex1, 3.25f, 1.08f)
                }
                if (loc.style == com.example.friendsfight.game.LocationStyle.RURAL_VILLAGE && segIdx % 2 == 0) {
                    drawVillageNpc(shader, stack, vpMatrix, 5.4f, segZ, animTime, segIdx)
                }
            }
        }
    }

    // =========================================================================
    // SUPER GRAPHICS ONLY: Detailed Realistic Bangladeshi 3D Scenery & Landmarks
    // Keeps Existing Graphics methods untouched when GraphicsQualityMode.EXISTING.
    // =========================================================================
    fun drawSuperVillageSegment(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        worldX: Float,
        segZ: Float,
        index: Int,
        animTime: Float,
        bambooTex: Int,
        thatchTex: Int,
        waterTex: Int,
        isFarLod: Boolean
    ) {
        val isLeft = worldX < 0f
        val sideSign = if (isLeft) -1f else 1f
        val sway = sin(animTime * 1.9f + index * 0.8f) * 3.0f
        stack.push()
        stack.translate(worldX, 0f, segZ)

        // Detailed rustic split-bamboo fence hugging road shoulder
        drawWoodenVillageFence(shader, stack, vpMatrix, -sideSign * 0.36f)
        if (!isFarLod) {
            drawMarigoldFlowerBed(shader, stack, vpMatrix, sideSign * 0.25f, 2.5f)
            drawMarigoldFlowerBed(shader, stack, vpMatrix, sideSign * 0.25f, -2.5f)
        }

        // Electric concrete utility pole & sagging overhead power line every 3rd segment
        if (isLeft && index % 3 == 0) {
            drawSuperElectricPoleAndWires(shader, stack, vpMatrix, -0.15f, 0f, spanRight = true, drawWires = !isFarLod)
        }

        // Distant iconic white Bangladeshi village Mosque minaret silhouette on right side!
        if (!isLeft && index % 9 == 4) {
            drawSuperMosqueLandmark(shader, stack, vpMatrix, 9.2f, -1.5f)
        } else if (!isLeft && index % 4 == 1) {
            // Shimmering rural canal with moored Nouka boat & lush riverbank palms
            shader.setMaterial(0.84f, 0.96f, 1.0f, roughness = 0.08f, metallic = 0.56f, textureId = waterTex)
            drawBoxPart(shader, stack, vpMatrix, 5.2f, -0.02f, 0f, 8.2f, 0.06f, 12.2f)
            if (!isFarLod) drawSideCanalBoat(shader, stack, vpMatrix, 4.6f, 0.6f, animTime + index)
            drawSuperCoconutTree(shader, stack, vpMatrix, 9.2f, -2.2f, 1f, sway)
        } else {
            when (index % 5) {
                0 -> {
                    drawSuperBambooHouse(shader, stack, vpMatrix, sideSign * 3.1f, 0f, isLeft, bambooTex, thatchTex)
                    if (!isFarLod) drawVillageNpc(shader, stack, vpMatrix, sideSign * 1.1f, 1.8f, animTime, index)
                }
                1 -> {
                    drawSuperTeaStall(shader, stack, vpMatrix, sideSign * 2.8f, 0f, isLeft, bambooTex)
                    if (!isFarLod) {
                        stack.push()
                        stack.translate(sideSign * 1.15f, 0f, -2.2f)
                        stack.rotate(if (isLeft) 28f else -28f, 0f, 1f, 0f)
                        draw3DRickshaw(shader, stack, vpMatrix)
                        stack.pop()
                        drawVillageNpc(shader, stack, vpMatrix, sideSign * 1.55f, 0.6f, animTime, index + 2, sitting = true)
                    }
                }
                2 -> {
                    drawSuperMangoTree(shader, stack, vpMatrix, sideSign * 1.6f, 0.8f, sway * 0.6f)
                    drawBananaTree(shader, stack, vpMatrix, sideSign * 3.2f, -2.6f, sway)
                    drawHaystack(shader, stack, vpMatrix, sideSign * 4.4f, 2.2f)
                }
                3 -> {
                    drawTinRoofHouse(shader, stack, vpMatrix, sideSign * 3.4f, 0f, isLeft)
                    drawSuperCoconutTree(shader, stack, vpMatrix, sideSign * 1.2f, -1.6f, sideSign, sway)
                    if (!isFarLod) drawBambooGrove(shader, stack, vpMatrix, sideSign * 2.4f, 3.4f, sway)
                }
                else -> {
                    drawSuperCoconutTree(shader, stack, vpMatrix, sideSign * 1.0f, 0.4f, sideSign, sway)
                    drawDatePalmTree(shader, stack, vpMatrix, sideSign * 2.6f, -2.8f, sideSign, sway * 0.9f)
                    if (!isFarLod) drawVillageNpc(shader, stack, vpMatrix, sideSign * 0.9f, -1.0f, animTime, index + 1)
                }
            }
        }
        drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 0.45f, 1.4f)
        drawVillageGrassTuft(shader, stack, vpMatrix, sideSign * 0.52f, -2.4f)
        stack.pop()
    }

    private fun drawSuperBambooHouse(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        isLeft: Boolean,
        bambooTex: Int,
        thatchTex: Int
    ) {
        drawGroundShadowAt(shader, stack, vpMatrix, x, z, 4.2f, 5.0f)
        stack.push()
        stack.translate(x, 0f, z)
        // Raised earthen plinth
        shader.setMaterial(0.54f, 0.40f, 0.26f, roughness = 0.95f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 0.16f, 0f, 3.4f, 0.32f, 4.4f)
        // Split-bamboo woven cottage walls
        shader.setMaterial(1.0f, 0.96f, 0.90f, roughness = 0.88f, textureId = bambooTex)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.24f, 0f, 2.95f, 1.92f, 3.9f)
        // Shaded doorway & veranda posts facing road
        val face = if (isLeft) 1.5f else -1.5f
        shader.setMaterial(0.18f, 0.12f, 0.08f, roughness = 0.9f)
        drawBoxPart(shader, stack, vpMatrix, face, 0.98f, 0f, 0.06f, 1.38f, 0.82f)
        shader.setMaterial(0.40f, 0.28f, 0.16f, roughness = 0.88f)
        for (vz in floatArrayOf(-1.7f, -0.55f, 0.55f, 1.7f)) {
            drawBoxPart(shader, stack, vpMatrix, face + (if (isLeft) 0.5f else -0.5f), 1.02f, vz, 0.12f, 2.04f, 0.12f)
        }
        // Layered overhanging thatched golden-brown straw roof
        shader.setMaterial(1.0f, 0.96f, 0.90f, roughness = 0.94f, textureId = thatchTex)
        stack.push(); stack.translate(if (isLeft) 0.18f else -0.18f, 2.68f, 0f); stack.scale(4.15f, 1.28f, 4.95f); cone.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawSuperTeaStall(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        isLeft: Boolean,
        bambooTex: Int
    ) {
        drawGroundShadowAt(shader, stack, vpMatrix, x, z, 3.4f, 4.2f)
        val side = if (isLeft) 1f else -1f
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.92f, 0.88f, 0.80f, roughness = 0.86f, textureId = bambooTex)
        drawBoxPart(shader, stack, vpMatrix, 0f, 1.05f, 0f, 2.2f, 2.1f, 3.4f)
        // Weathered corrugated overhang awning + wooden counter + bench
        shader.setMaterial(0.76f, 0.78f, 0.80f, roughness = 0.45f, metallic = 0.58f, textureId = texTinRoof)
        stack.push(); stack.translate(side * 0.92f, 2.15f, 0f); stack.rotate(side * -10f, 0f, 0f, 1f); drawBoxPart(shader, stack, vpMatrix, 0f, 0f, 0f, 2.4f, 0.12f, 3.9f); stack.pop()
        shader.setMaterial(0.42f, 0.28f, 0.16f, roughness = 0.86f)
        drawBoxPart(shader, stack, vpMatrix, side * 1.15f, 0.88f, 0f, 0.55f, 0.12f, 2.6f)
        drawBoxPart(shader, stack, vpMatrix, side * 1.72f, 0.44f, 0f, 0.34f, 0.10f, 2.2f)
        drawBoxPart(shader, stack, vpMatrix, side * 1.72f, 0.22f, -0.85f, 0.10f, 0.44f, 0.10f)
        drawBoxPart(shader, stack, vpMatrix, side * 1.72f, 0.22f, 0.85f, 0.10f, 0.44f, 0.10f)
        // Warm glowing evening lantern under stall eaves
        shader.setMaterial(1.0f, 0.88f, 0.44f, roughness = 0.1f, emissiveR = 1.0f, emissiveG = 0.76f, emissiveB = 0.25f)
        stack.push(); stack.translate(side * 1.35f, 1.75f, 0f); stack.scale(0.18f, 0.22f, 0.18f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawSuperMosqueLandmark(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float
    ) {
        stack.push()
        stack.translate(x, 0f, z)
        // White & mint Bangladeshi rural mosque building + dome + tall minaret
        shader.setMaterial(0.95f, 0.96f, 0.94f, roughness = 0.74f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 2.2f, 0f, 5.2f, 4.4f, 5.8f)
        shader.setMaterial(0.12f, 0.54f, 0.34f, roughness = 0.48f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 4.5f, 0f, 5.45f, 0.35f, 6.0f)
        // Dome + finial
        shader.setMaterial(0.96f, 0.98f, 0.96f, roughness = 0.38f)
        stack.push(); stack.translate(0f, 5.3f, 0f); stack.scale(2.8f, 2.2f, 2.8f); sphere.draw(shader, stack, vpMatrix); stack.pop()
        // Tall slender minaret tower
        shader.setMaterial(0.94f, 0.95f, 0.92f, roughness = 0.65f)
        stack.push(); stack.translate(-2.1f, 5.4f, 2.4f); stack.scale(0.95f, 10.8f, 0.95f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        shader.setMaterial(0.12f, 0.54f, 0.34f, roughness = 0.42f)
        stack.push(); stack.translate(-2.1f, 11.2f, 2.4f); stack.scale(1.15f, 1.35f, 1.15f); cone.draw(shader, stack, vpMatrix); stack.pop()
        stack.pop()
    }

    private fun drawSuperMangoTree(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        sway: Float
    ) {
        drawGroundShadowAt(shader, stack, vpMatrix, x, z, 4.0f, 4.0f)
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.30f, 0.20f, 0.12f, roughness = 0.94f)
        stack.push(); stack.translate(0f, 1.85f, 0f); stack.scale(0.48f, 3.7f, 0.48f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        stack.push(); stack.translate(0f, 3.65f, 0f); stack.rotate(sway, 0f, 0f, 1f)
        shader.setMaterial(0.13f, 0.46f, 0.16f, roughness = 0.86f)
        stack.scale(1.62f, 1.48f, 1.55f)
        organicTreeCrown.draw(shader, stack, vpMatrix)
        stack.pop()
        stack.pop()
    }

    private fun drawSuperCoconutTree(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        sideSign: Float,
        sway: Float
    ) {
        drawGroundShadowAt(shader, stack, vpMatrix, x, z, 2.4f, 2.4f)
        drawCoconutTree(shader, stack, vpMatrix, x, z, sideSign, sway)
    }

    fun drawSuperElectricPoleAndWires(
        shader: LitShaderProgram,
        stack: MatrixStack,
        vpMatrix: FloatArray,
        x: Float,
        z: Float,
        spanRight: Boolean = false,
        drawWires: Boolean = true
    ) {
        stack.push()
        stack.translate(x, 0f, z)
        shader.setMaterial(0.54f, 0.56f, 0.58f, roughness = 0.84f)
        stack.push(); stack.translate(0f, 3.6f, 0f); stack.scale(0.18f, 7.2f, 0.18f); cylinder.draw(shader, stack, vpMatrix); stack.pop()
        // Steel crossarm & porcelain insulators
        shader.setMaterial(0.30f, 0.34f, 0.38f, roughness = 0.4f, metallic = 0.72f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 6.8f, 0f, 1.5f, 0.10f, 0.10f)
        drawBoxPart(shader, stack, vpMatrix, 0f, 6.3f, 0f, 1.3f, 0.08f, 0.08f)
        if (drawWires) {
            // Overhead sagging power wires reaching forward along road (-Z)
            shader.setMaterial(0.08f, 0.09f, 0.11f, roughness = 0.6f)
            for (wx in floatArrayOf(-0.58f, 0.58f)) {
                drawBoxPart(shader, stack, vpMatrix, wx, 6.55f, -6.0f, 0.03f, 0.03f, 12.2f)
            }
            if (spanRight) {
                drawBoxPart(shader, stack, vpMatrix, 4.4f, 6.6f, 0f, 8.8f, 0.025f, 0.025f)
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
        archedRoof.release()
        curvedBoatHull.release()
        roundedBusRoof.release()
        slopedTrainNose.release()
        organicTreeCrown.release()
    }
}
