package com.example.friendsfight.extra.bounce

/**
 * 30 completely distinct, original classic Nokia Bounce-style levels across 6 themed worlds:
 *  - World 1 (1–5):   Green Hills
 *  - World 2 (6–10):  Underground Caves (narrow tunnels, keys, switches, gates)
 *  - World 3 (11–15): Desert Adventure (crumbling platforms, springs, rotating saws)
 *  - World 4 (16–20): Ice World (slippery ice momentum, moving lifts)
 *  - World 5 (21–25): Industrial World (switches, gates, rotating hazards, low-gravity lifts)
 *  - World 6 (26–30): Water World (buoyant water basins, springs, underwater rings, grand finale)
 */
object BounceLevels {
    val ALL_LEVELS: List<BounceLevelDef> by lazy { buildAll30() }

    fun getLevel(number: Int): BounceLevelDef = ALL_LEVELS[(number - 1).coerceIn(0, ALL_LEVELS.lastIndex)]

    fun levelsInWorld(world: BounceWorld): List<BounceLevelDef> = ALL_LEVELS.filter { it.world == world }

    private fun buildAll30(): List<BounceLevelDef> = listOf(
        // === WORLD 1: GREEN HILLS (1–5) ===
        buildWorldLevel(1, BounceWorld.GREEN_HILLS, "Meadow Roll", 0),
        buildWorldLevel(2, BounceWorld.GREEN_HILLS, "Sunny Spring", 1),
        buildWorldLevel(3, BounceWorld.GREEN_HILLS, "Hoop Valley", 2),
        buildWorldLevel(4, BounceWorld.GREEN_HILLS, "Rolling Ridge", 3),
        buildWorldLevel(5, BounceWorld.GREEN_HILLS, "Emerald Gate", 4),

        // === WORLD 2: UNDERGROUND CAVES (6–10) ===
        buildWorldLevel(6, BounceWorld.UNDERGROUND_CAVES, "Echo Tunnel", 0),
        buildWorldLevel(7, BounceWorld.UNDERGROUND_CAVES, "Key Keeper", 1),
        buildWorldLevel(8, BounceWorld.UNDERGROUND_CAVES, "Switch Vault", 2),
        buildWorldLevel(9, BounceWorld.UNDERGROUND_CAVES, "Crystal Drop", 3),
        buildWorldLevel(10, BounceWorld.UNDERGROUND_CAVES, "Deep Passage", 4),

        // === WORLD 3: DESERT ADVENTURE (11–15) ===
        buildWorldLevel(11, BounceWorld.DESERT_ADVENTURE, "Dune Bounce", 0),
        buildWorldLevel(12, BounceWorld.DESERT_ADVENTURE, "Crumble Canyon", 1),
        buildWorldLevel(13, BounceWorld.DESERT_ADVENTURE, "Sun Dial Saw", 2),
        buildWorldLevel(14, BounceWorld.DESERT_ADVENTURE, "Mirage Leap", 3),
        buildWorldLevel(15, BounceWorld.DESERT_ADVENTURE, "Pharaoh Lock", 4),

        // === WORLD 4: ICE WORLD (16–20) ===
        buildWorldLevel(16, BounceWorld.ICE_WORLD, "Frost Slide", 0),
        buildWorldLevel(17, BounceWorld.ICE_WORLD, "Glacier Lift", 1),
        buildWorldLevel(18, BounceWorld.ICE_WORLD, "Icicle Dash", 2),
        buildWorldLevel(19, BounceWorld.ICE_WORLD, "Slippery Arch", 3),
        buildWorldLevel(20, BounceWorld.ICE_WORLD, "Aurora Summit", 4),

        // === WORLD 5: INDUSTRIAL WORLD (21–25) ===
        buildWorldLevel(21, BounceWorld.INDUSTRIAL_WORLD, "Steel Yard", 0),
        buildWorldLevel(22, BounceWorld.INDUSTRIAL_WORLD, "Conveyor Lock", 1),
        buildWorldLevel(23, BounceWorld.INDUSTRIAL_WORLD, "Gear Works", 2),
        buildWorldLevel(24, BounceWorld.INDUSTRIAL_WORLD, "Anti-Grav Shaft", 3),
        buildWorldLevel(25, BounceWorld.INDUSTRIAL_WORLD, "Foundry Run", 4),

        // === WORLD 6: WATER WORLD (26–30) ===
        buildWorldLevel(26, BounceWorld.WATER_WORLD, "Lagoon Splash", 0),
        buildWorldLevel(27, BounceWorld.WATER_WORLD, "Coral Dive", 1),
        buildWorldLevel(28, BounceWorld.WATER_WORLD, "Tide Springs", 2),
        buildWorldLevel(29, BounceWorld.WATER_WORLD, "Sunken Gate", 3),
        buildWorldLevel(30, BounceWorld.WATER_WORLD, "Crown Finale", 4)
    )

    private fun buildWorldLevel(num: Int, world: BounceWorld, title: String, variant: Int): BounceLevelDef {
        val plat = mutableListOf<BouncePlatform>()
        val springs = mutableListOf<BounceSpring>()
        val spikes = mutableListOf<BounceSpike>()
        val rotHaz = mutableListOf<BounceRotatingHazard>()
        val rings = mutableListOf<BounceRing>()
        val keys = mutableListOf<BounceKey>()
        val switches = mutableListOf<BounceSwitch>()
        val checkpoints = mutableListOf<BounceCheckpoint>()
        val waters = mutableListOf<BounceWaterZone>()
        val gravs = mutableListOf<BounceGravityZone>()

        var pid = 1
        var rid = 1
        val baseKind = if (world == BounceWorld.ICE_WORLD) PlatformKind.ICE else PlatformKind.SOLID
        val gapW = 2.1f + variant * 0.25f

        // Left & start safe landing zone
        plat.add(BouncePlatform(pid++, 0f, -1.5f, 8.5f, 2.0f, baseKind))
        plat.add(BouncePlatform(pid++, -1.2f, -1.5f, 1.2f, 14f, PlatformKind.SOLID)) // left boundary wall

        // Segment 1: World signature intro + rings
        var curX = 8.5f
        when (world) {
            BounceWorld.GREEN_HILLS -> {
                rings.add(BounceRing(rid++, 5.5f, 1.4f))
                plat.add(BouncePlatform(pid++, curX + 1.6f, 0.2f + variant * 0.2f, 5.2f, 1.2f, baseKind))
                rings.add(BounceRing(rid++, curX + 4.2f, 2.4f + variant * 0.2f))
                if (variant >= 1) spikes.add(BounceSpike(curX + 3.2f, 1.4f + variant * 0.2f, 1.1f))
                if (variant >= 2) springs.add(BounceSpring(7.4f, 0.5f, 16.5f))
                curX += 7.0f
            }
            BounceWorld.UNDERGROUND_CAVES -> {
                // Classic low narrow tunnel with overhead rock ceiling!
                plat.add(BouncePlatform(pid++, curX, -1.5f, 9.0f, 2.0f, PlatformKind.SOLID))
                plat.add(BouncePlatform(pid++, curX + 1.0f, 2.1f, 6.8f, 3.2f, PlatformKind.SOLID))
                rings.add(BounceRing(rid++, curX + 4.2f, 1.2f))
                if (variant % 2 == 0) {
                    keys.add(BounceKey(1, curX + 2.5f, 1.25f, gateId = 1))
                } else {
                    switches.add(BounceSwitch(1, curX + 2.8f, 0.5f, gateId = 1))
                }
                plat.add(BouncePlatform(pid++, curX + 7.6f, 0.5f, 0.9f, 4.6f, PlatformKind.GATE, gateId = 1))
                if (variant >= 2) spikes.add(BounceSpike(curX + 5.2f, 0.5f, 1.0f))
                curX += 9.0f
            }
            BounceWorld.DESERT_ADVENTURE -> {
                // Sandstone crumbling platforms over canyon
                plat.add(BouncePlatform(pid++, curX + 1.5f, 0.0f, 3.4f, 0.9f, PlatformKind.FALLING))
                rings.add(BounceRing(rid++, curX + 3.2f, 2.0f))
                plat.add(BouncePlatform(pid++, curX + 6.4f, 0.6f, 3.4f, 0.9f, PlatformKind.FALLING))
                springs.add(BounceSpring(7.2f, 0.5f, 16.2f))
                if (variant >= 1) rotHaz.add(BounceRotatingHazard(curX + 5.2f, 2.2f, 1.25f, 1.7f + variant * 0.2f))
                curX += 10.0f
            }
            BounceWorld.ICE_WORLD -> {
                // Long low-friction ice slide + moving lift
                plat.add(BouncePlatform(pid++, curX + 1.0f, -0.4f, 7.6f, 1.1f, PlatformKind.ICE))
                rings.add(BounceRing(rid++, curX + 4.5f, 1.8f))
                if (variant >= 1) spikes.add(BounceSpike(curX + 6.0f, 0.7f, 1.2f))
                plat.add(BouncePlatform(pid++, curX + 9.4f, 0.8f, 3.2f, 0.8f, PlatformKind.MOVING, moveDy = 1.8f, moveSpeed = 1.6f + variant * 0.2f))
                curX += 12.8f
            }
            BounceWorld.INDUSTRIAL_WORLD -> {
                // Factory switch + gate + spinning gear + anti-gravity lift shaft
                plat.add(BouncePlatform(pid++, curX + 0.6f, -1.5f, 9.5f, 2.0f, PlatformKind.SOLID))
                switches.add(BounceSwitch(1, curX + 2.6f, 0.5f, gateId = 1))
                plat.add(BouncePlatform(pid++, curX + 8.6f, 0.5f, 0.9f, 5.2f, PlatformKind.GATE, gateId = 1))
                gravs.add(BounceGravityZone(curX + 3.8f, 0.5f, 3.8f, 6.0f, gravityScale = 0.42f))
                rings.add(BounceRing(rid++, curX + 5.6f, 4.1f))
                if (variant >= 1) rotHaz.add(BounceRotatingHazard(curX + 6.0f, 2.1f, 1.3f, 2.1f + variant * 0.22f))
                curX += 10.2f
            }
            BounceWorld.WATER_WORLD -> {
                // Buoyant water lagoon with underwater ring & erupting spring exit!
                plat.add(BouncePlatform(pid++, curX, -4.0f, 10.5f, 1.2f, PlatformKind.SOLID))
                waters.add(BounceWaterZone(curX, -2.8f, 10.5f, 4.4f))
                rings.add(BounceRing(rid++, curX + 3.5f, -1.2f))
                rings.add(BounceRing(rid++, curX + 7.2f, -0.4f))
                if (variant >= 2) spikes.add(BounceSpike(curX + 5.1f, -2.8f, 1.2f))
                springs.add(BounceSpring(curX + 9.4f, -2.8f, 18.8f))
                curX += 10.5f
            }
        }

        // Mid-level Checkpoint island (safe respite!)
        curX += gapW * 0.7f
        val cpX = curX + 3.0f
        plat.add(BouncePlatform(pid++, curX, -0.5f, 6.2f, 1.6f, baseKind))
        checkpoints.add(BounceCheckpoint(cpX, 1.1f))
        // High optional secret ring above checkpoint via bounce/spring
        if (variant >= 1) {
            springs.add(BounceSpring(curX + 1.2f, 1.1f, 17.8f))
            rings.add(BounceRing(rid++, curX + 3.0f, 5.2f, isSecret = true))
        }
        curX += 6.2f

        // Segment 2: Escalating multi-obstacle platforming section (varies per variant 0..4!)
        val segCount = 2 + (variant / 2)
        for (s in 0 until segCount) {
            val stepY = if (s % 2 == 0) 0.8f + (variant * 0.18f) else -0.2f + (variant * 0.12f)
            curX += gapW
            val segW = (5.0f - variant * 0.25f).coerceAtLeast(3.4f)
            val segKind = when {
                s == 1 && world == BounceWorld.DESERT_ADVENTURE -> PlatformKind.FALLING
                s == 0 && variant >= 2 -> PlatformKind.MOVING
                else -> baseKind
            }
            plat.add(
                BouncePlatform(
                    id = pid++,
                    x = curX,
                    y = stepY,
                    w = segW,
                    h = 1.1f,
                    kind = segKind,
                    moveDx = if (segKind == PlatformKind.MOVING) 1.5f else 0f,
                    moveDy = if (segKind == PlatformKind.MOVING && s == 1) 1.2f else 0f,
                    moveSpeed = if (segKind == PlatformKind.MOVING) 1.5f + variant * 0.2f else 0f
                )
            )
            rings.add(BounceRing(rid++, curX + segW * 0.5f, stepY + 2.3f))
            if ((s + variant) % 2 == 1) {
                spikes.add(BounceSpike(curX + segW * 0.5f - 0.55f, stepY + 1.1f, 1.1f))
            }
            if (world == BounceWorld.INDUSTRIAL_WORLD || (world == BounceWorld.DESERT_ADVENTURE && variant >= 3) || (num == 30 && s == segCount - 1)) {
                rotHaz.add(BounceRotatingHazard(curX + segW * 0.5f, stepY + 3.4f, 1.25f, 1.9f + s * 0.3f))
            }
            if (s == segCount - 1 && (world == BounceWorld.GREEN_HILLS || world == BounceWorld.WATER_WORLD)) {
                springs.add(BounceSpring(curX + segW - 0.9f, stepY + 1.1f, 17.5f))
            }
            curX += segW
        }

        // Segment 3: Locked bonus gate on harder variants (variant >= 3)
        if (variant >= 3) {
            curX += 1.6f
            plat.add(BouncePlatform(pid++, curX, 0.2f, 7.2f, 1.4f, PlatformKind.SOLID))
            keys.add(BounceKey(2, curX + 2.2f, 2.5f, gateId = 2))
            rings.add(BounceRing(rid++, curX + 4.4f, 2.6f, isSecret = true))
            plat.add(BouncePlatform(pid++, curX + 6.0f, 1.6f, 0.8f, 4.4f, PlatformKind.GATE, gateId = 2))
            curX += 7.2f
        }

        // Final Exit Platform & Gate
        curX += 1.8f
        val exitPlatY = 0.0f
        plat.add(BouncePlatform(pid++, curX, exitPlatY - 1.4f, 7.5f, 2.2f, baseKind))
        plat.add(BouncePlatform(pid++, curX + 7.5f, -1.5f, 1.2f, 14f, PlatformKind.SOLID)) // right wall
        val exitX = curX + 4.2f
        val exitY = exitPlatY + 1.7f
        val worldW = curX + 7.5f

        return BounceLevelDef(
            number = num,
            world = world,
            name = title,
            worldWidth = worldW,
            worldHeight = 12f,
            spawnX = 2.6f,
            spawnY = 1.6f,
            exitX = exitX,
            exitY = exitY,
            parTimeSec = 28f + variant * 6f + world.index * 3f,
            platforms = plat,
            springs = springs,
            spikes = spikes,
            rotatingHazards = rotHaz,
            rings = rings,
            keys = keys,
            switches = switches,
            checkpoints = checkpoints,
            waterZones = waters,
            gravityZones = gravs
        )
    }
}
