package com.example.friendsfight.extra.bounce

/**
 * 36 extended, distinct classic Nokia Bounce-style levels across 7 themed worlds:
 *  - World 1 (1–5):   Green Hills (long rolling meadows, spring towers, elevated bonus ridges)
 *  - World 2 (6–10):  Underground Caves (multi-tunnel vaults, keys, switches, locked chambers)
 *  - World 3 (11–15): Desert Adventure (crumbling canyons, rotating saws, sandstone ruins)
 *  - World 4 (16–20): Ice World (slippery ice momentum courses, vertical lifts, glacier arches)
 *  - World 5 (21–25): Industrial World (switches, gates, anti-gravity shafts, twin gear gantries)
 *  - World 6 (26–30): Water World (deep lagoons, underwater ring dives, erupting tide springs)
 *  - World 7 (31–36): Grand Marathon (extra-long multi-biome endurance epics with 3 checkpoints!)
 */
object BounceLevels {
    val ALL_LEVELS: List<BounceLevelDef> by lazy { buildAll36() }

    fun getLevel(number: Int): BounceLevelDef = ALL_LEVELS[(number - 1).coerceIn(0, ALL_LEVELS.lastIndex)]

    fun levelsInWorld(world: BounceWorld): List<BounceLevelDef> = ALL_LEVELS.filter { it.world == world }

    private fun buildAll36(): List<BounceLevelDef> = listOf(
        // === WORLD 1: GREEN HILLS (1–5) ===
        buildWorldLevel(1, BounceWorld.GREEN_HILLS, "Meadow Roll", 0),
        buildWorldLevel(2, BounceWorld.GREEN_HILLS, "Sunny Spring", 1),
        buildWorldLevel(3, BounceWorld.GREEN_HILLS, "Hoop Valley", 2),
        buildWorldLevel(4, BounceWorld.GREEN_HILLS, "Rolling Ridge", 3),
        buildWorldLevel(5, BounceWorld.GREEN_HILLS, "Emerald Gate", 4),

        // === WORLD 2: UNDERGROUND CAVES (6–10) ===
        buildWorldLevel(6, BounceWorld.UNDERGROUND_CAVES, "Key Keeper", 0),
        buildWorldLevel(7, BounceWorld.UNDERGROUND_CAVES, "Switch Vault", 1),
        buildWorldLevel(8, BounceWorld.UNDERGROUND_CAVES, "Echo Tunnel", 2),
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
        buildWorldLevel(30, BounceWorld.WATER_WORLD, "Crown Finale", 4),

        // === WORLD 7: GRAND MARATHON (31–36) — Extra-Long Multi-Biome Adventures! ===
        buildMarathonLevel(31, "Endless Horizon", 0),
        buildMarathonLevel(32, "Sky & Lagoon", 1),
        buildMarathonLevel(33, "Canyon Foundry", 2),
        buildMarathonLevel(34, "Frozen Labyrinth", 3),
        buildMarathonLevel(35, "Iron Gauntlet", 4),
        buildMarathonLevel(36, "Royal Odyssey", 5)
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
        var keyId = 1
        var switchId = 1
        var gateId = 1
        val baseKind = if (world == BounceWorld.ICE_WORLD) PlatformKind.ICE else PlatformKind.SOLID
        val gapW = 2.1f + variant * 0.20f

        // Left wall & generous starting landing pad (guaranteed spawn safety!)
        plat.add(BouncePlatform(pid++, 0f, -1.5f, 9.0f, 2.0f, baseKind))
        plat.add(BouncePlatform(pid++, -1.2f, -1.5f, 1.2f, 16f, PlatformKind.SOLID))

        // === SEGMENT 1: World signature intro + rings ===
        var curX = 9.0f
        when (world) {
            BounceWorld.GREEN_HILLS -> {
                rings.add(BounceRing(rid++, 5.5f, 1.4f))
                plat.add(BouncePlatform(pid++, curX + 1.5f, 0.2f + variant * 0.16f, 6.2f, 1.2f, baseKind))
                rings.add(BounceRing(rid++, curX + 4.4f, 2.4f + variant * 0.16f))
                if (variant >= 1) spikes.add(BounceSpike(curX + 3.2f, 1.4f + variant * 0.16f, 1.1f))
                springs.add(BounceSpring(curX + 6.9f, 1.4f + variant * 0.16f, 16.5f))
                plat.add(BouncePlatform(pid++, curX + 8.8f, 1.6f, 5.8f, 1.1f, baseKind))
                rings.add(BounceRing(rid++, curX + 11.6f, 3.6f))
                curX += 15.0f
            }
            BounceWorld.UNDERGROUND_CAVES -> {
                val g1 = gateId++
                plat.add(BouncePlatform(pid++, curX, -1.5f, 10.5f, 2.0f, PlatformKind.SOLID))
                plat.add(BouncePlatform(pid++, curX + 1.0f, 2.3f, 8.2f, 3.2f, PlatformKind.SOLID))
                rings.add(BounceRing(rid++, curX + 5.0f, 1.25f))
                if (variant % 2 == 0) {
                    keys.add(BounceKey(keyId++, curX + 2.6f, 1.25f, gateId = g1))
                } else {
                    switches.add(BounceSwitch(switchId++, curX + 2.8f, 0.5f, gateId = g1))
                }
                plat.add(BouncePlatform(pid++, curX + 9.0f, 0.5f, 0.9f, 4.8f, PlatformKind.GATE, gateId = g1))
                if (variant >= 2) spikes.add(BounceSpike(curX + 6.2f, 0.5f, 1.0f))
                plat.add(BouncePlatform(pid++, curX + 11.2f, 0.0f, 5.5f, 1.2f, PlatformKind.SOLID))
                rings.add(BounceRing(rid++, curX + 14.0f, 2.1f))
                curX += 16.8f
            }
            BounceWorld.DESERT_ADVENTURE -> {
                springs.add(BounceSpring(7.6f, 0.5f, 16.2f))
                plat.add(BouncePlatform(pid++, curX + 1.5f, 0.0f, 3.8f, 0.9f, PlatformKind.FALLING))
                rings.add(BounceRing(rid++, curX + 3.4f, 2.0f))
                plat.add(BouncePlatform(pid++, curX + 6.6f, 0.6f, 3.8f, 0.9f, PlatformKind.FALLING))
                if (variant >= 1) rotHaz.add(BounceRotatingHazard(curX + 5.3f, 2.3f, 1.2f, 1.65f + variant * 0.2f))
                plat.add(BouncePlatform(pid++, curX + 11.8f, 0.1f, 4.6f, 1.1f, PlatformKind.SOLID))
                rings.add(BounceRing(rid++, curX + 14.1f, 2.3f))
                curX += 16.5f
            }
            BounceWorld.ICE_WORLD -> {
                plat.add(BouncePlatform(pid++, curX + 1.0f, -0.4f, 9.2f, 1.1f, PlatformKind.ICE))
                rings.add(BounceRing(rid++, curX + 4.8f, 1.8f))
                if (variant >= 1) spikes.add(BounceSpike(curX + 7.2f, 0.7f, 1.2f))
                plat.add(BouncePlatform(pid++, curX + 11.2f, 0.8f, 3.4f, 0.8f, PlatformKind.MOVING, moveDy = 1.9f, moveSpeed = 1.55f + variant * 0.18f))
                rings.add(BounceRing(rid++, curX + 12.9f, 3.8f))
                curX += 15.0f
            }
            BounceWorld.INDUSTRIAL_WORLD -> {
                val g1 = gateId++
                plat.add(BouncePlatform(pid++, curX + 0.6f, -1.5f, 11.5f, 2.0f, PlatformKind.SOLID))
                switches.add(BounceSwitch(switchId++, curX + 2.6f, 0.5f, gateId = g1))
                plat.add(BouncePlatform(pid++, curX + 10.6f, 0.5f, 0.9f, 5.2f, PlatformKind.GATE, gateId = g1))
                gravs.add(BounceGravityZone(curX + 4.0f, 0.5f, 4.4f, 6.2f, gravityScale = 0.42f))
                rings.add(BounceRing(rid++, curX + 6.2f, 4.2f))
                if (variant >= 1) rotHaz.add(BounceRotatingHazard(curX + 7.0f, 2.1f, 1.25f, 2.0f + variant * 0.2f))
                curX += 12.8f
            }
            BounceWorld.WATER_WORLD, BounceWorld.GRAND_MARATHON -> {
                plat.add(BouncePlatform(pid++, curX, -4.0f, 12.8f, 1.2f, PlatformKind.SOLID))
                waters.add(BounceWaterZone(curX, -2.8f, 12.8f, 4.4f))
                rings.add(BounceRing(rid++, curX + 3.8f, -1.1f))
                rings.add(BounceRing(rid++, curX + 8.6f, -0.3f))
                if (variant >= 2) spikes.add(BounceSpike(curX + 6.0f, -2.8f, 1.2f))
                springs.add(BounceSpring(curX + 11.4f, -2.8f, 19.0f))
                curX += 13.0f
            }
        }

        // === CHECKPOINT 1 ===
        curX += gapW * 0.7f
        plat.add(BouncePlatform(pid++, curX, -0.5f, 6.4f, 1.6f, baseKind))
        checkpoints.add(BounceCheckpoint(curX + 3.2f, 1.1f))
        if (variant >= 1) {
            springs.add(BounceSpring(curX + 1.2f, 1.1f, 17.8f))
            rings.add(BounceRing(rid++, curX + 3.2f, 5.2f, isSecret = true))
        }
        curX += 6.4f

        // === SEGMENT 2: Ascending / Descending Multi-Platform Run ===
        val seg2Count = 4 + (variant / 2)
        for (s in 0 until seg2Count) {
            val stepY = when (s % 3) {
                0 -> 0.8f + variant * 0.14f
                1 -> 1.8f + variant * 0.12f
                else -> -0.1f
            }
            curX += gapW
            val segW = (5.0f - variant * 0.18f).coerceAtLeast(3.5f)
            val segKind = when {
                s % 2 == 1 && world == BounceWorld.DESERT_ADVENTURE -> PlatformKind.FALLING
                s == 2 -> PlatformKind.MOVING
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
                    moveDx = if (segKind == PlatformKind.MOVING) 1.6f else 0f,
                    moveDy = if (segKind == PlatformKind.MOVING && s % 2 == 0) 1.3f else 0f,
                    moveSpeed = if (segKind == PlatformKind.MOVING) 1.5f + variant * 0.16f else 0f
                )
            )
            rings.add(BounceRing(rid++, curX + segW * 0.5f, stepY + 2.3f))
            if ((s + variant) % 2 == 1) {
                spikes.add(BounceSpike(curX + segW * 0.5f - 0.55f, stepY + 1.1f, 1.1f))
            }
            if (world == BounceWorld.INDUSTRIAL_WORLD || (world == BounceWorld.DESERT_ADVENTURE && s == 2)) {
                rotHaz.add(BounceRotatingHazard(curX + segW * 0.5f, stepY + 3.5f, 1.25f, 1.85f + s * 0.2f))
            }
            curX += segW
        }

        // === SEGMENT 3: Mid-Adventure Biome Feature (Water Lagoon / Low-Grav Vault / Twin Cave!) ===
        curX += 1.9f
        when (num % 3) {
            0 -> {
                // Water plunge basin + double rings
                plat.add(BouncePlatform(pid++, curX, -4.1f, 14.0f, 1.2f, PlatformKind.SOLID))
                waters.add(BounceWaterZone(curX, -2.9f, 14.0f, 4.3f))
                rings.add(BounceRing(rid++, curX + 4.0f, -1.2f))
                rings.add(BounceRing(rid++, curX + 9.2f, -0.5f))
                spikes.add(BounceSpike(curX + 6.4f, -2.9f, 1.2f))
                springs.add(BounceSpring(curX + 12.6f, -2.9f, 19.2f))
                curX += 14.2f
            }
            1 -> {
                // Low-gravity sky vault with upper secret ring!
                plat.add(BouncePlatform(pid++, curX, -1.0f, 13.5f, 1.5f, baseKind))
                gravs.add(BounceGravityZone(curX + 1.0f, 0.5f, 11.2f, 6.8f, gravityScale = 0.44f))
                rings.add(BounceRing(rid++, curX + 4.5f, 3.8f))
                rings.add(BounceRing(rid++, curX + 8.8f, 5.1f, isSecret = true))
                spikes.add(BounceSpike(curX + 6.6f, 0.5f, 1.5f))
                curX += 13.6f
            }
            else -> {
                // Locked cave vault with key + elevated bypass ledge
                val gMid = gateId++
                plat.add(BouncePlatform(pid++, curX, -0.8f, 13.0f, 1.5f, PlatformKind.SOLID))
                plat.add(BouncePlatform(pid++, curX + 1.2f, 2.7f, 8.8f, 1.4f, PlatformKind.SOLID))
                keys.add(BounceKey(keyId++, curX + 3.4f, 1.4f, gateId = gMid))
                rings.add(BounceRing(rid++, curX + 5.6f, 5.1f, isSecret = true))
                plat.add(BouncePlatform(pid++, curX + 10.8f, 0.7f, 0.9f, 4.6f, PlatformKind.GATE, gateId = gMid))
                rings.add(BounceRing(rid++, curX + 8.2f, 1.5f))
                curX += 13.2f
            }
        }

        // === CHECKPOINT 2 (Long-level respite!) ===
        curX += 1.8f
        plat.add(BouncePlatform(pid++, curX, -0.4f, 6.0f, 1.5f, baseKind))
        checkpoints.add(BounceCheckpoint(curX + 3.0f, 1.1f))
        curX += 6.2f

        // === SEGMENT 4: Final Spring Tower & Switch/Saw Finale ===
        val gEnd = gateId++
        plat.add(BouncePlatform(pid++, curX + 1.5f, 0.0f, 5.0f, 1.2f, baseKind))
        springs.add(BounceSpring(curX + 5.4f, 1.2f, 18.0f))
        plat.add(BouncePlatform(pid++, curX + 7.6f, 2.4f, 4.8f, 1.0f, if (world == BounceWorld.DESERT_ADVENTURE) PlatformKind.FALLING else baseKind))
        rings.add(BounceRing(rid++, curX + 10.0f, 4.5f))
        plat.add(BouncePlatform(pid++, curX + 13.8f, 1.2f, 5.2f, 1.1f, PlatformKind.MOVING, moveDx = 1.6f, moveSpeed = 1.6f + variant * 0.15f))
        rings.add(BounceRing(rid++, curX + 16.4f, 3.4f))
        if (variant >= 2 || num >= 20) {
            rotHaz.add(BounceRotatingHazard(curX + 16.4f, 4.8f, 1.25f, 1.95f))
        }
        curX += 20.6f

        plat.add(BouncePlatform(pid++, curX, 0.2f, 9.2f, 1.4f, PlatformKind.SOLID))
        switches.add(BounceSwitch(switchId++, curX + 2.4f, 1.6f, gateId = gEnd))
        rings.add(BounceRing(rid++, curX + 5.2f, 2.9f))
        plat.add(BouncePlatform(pid++, curX + 7.8f, 1.6f, 0.9f, 4.6f, PlatformKind.GATE, gateId = gEnd))
        curX += 9.4f

        // Final Exit Platform & Gate
        curX += 1.9f
        val exitPlatY = 0.0f
        plat.add(BouncePlatform(pid++, curX, exitPlatY - 1.4f, 8.2f, 2.2f, baseKind))
        plat.add(BouncePlatform(pid++, curX + 8.2f, -1.5f, 1.2f, 16f, PlatformKind.SOLID))
        val exitX = curX + 4.4f
        val exitY = exitPlatY + 1.7f
        val worldW = curX + 8.2f

        return BounceLevelDef(
            number = num,
            world = world,
            name = title,
            worldWidth = worldW,
            worldHeight = 14f,
            spawnX = 2.6f,
            spawnY = 1.6f,
            exitX = exitX,
            exitY = exitY,
            parTimeSec = 78f + variant * 10f + world.index * 5f,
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

    /**
     * Extra-long multi-biome Grand Marathon levels (Levels 31–36, ~160–205 world units wide, 3 checkpoints,
     * 14–18 collectible rings, mixed Ice + Water + Desert + Cave + Industrial gauntlets!).
     */
    private fun buildMarathonLevel(num: Int, title: String, variant: Int): BounceLevelDef {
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
        var kid = 1
        var sid = 1
        var gid = 1

        // Safe start pad
        plat.add(BouncePlatform(pid++, 0f, -1.5f, 9.5f, 2.0f, PlatformKind.SOLID))
        plat.add(BouncePlatform(pid++, -1.2f, -1.5f, 1.2f, 18f, PlatformKind.SOLID))
        rings.add(BounceRing(rid++, 6.0f, 1.5f))
        var curX = 9.5f

        // ACT 1: Ice sprint + moving bridges + canyon crumbs
        plat.add(BouncePlatform(pid++, curX + 1.5f, -0.3f, 10.5f, 1.1f, PlatformKind.ICE))
        rings.add(BounceRing(rid++, curX + 5.2f, 1.9f))
        spikes.add(BounceSpike(curX + 7.8f, 0.8f, 1.2f))
        curX += 13.6f

        for (i in 0 until 4) {
            val py = if (i % 2 == 0) 0.5f else 1.5f
            val kind = if (i % 2 == 0) PlatformKind.FALLING else PlatformKind.MOVING
            plat.add(
                BouncePlatform(
                    pid++, curX, py, 4.2f, 0.95f, kind,
                    moveDx = if (kind == PlatformKind.MOVING) 1.7f else 0f,
                    moveDy = if (kind == PlatformKind.MOVING) 1.1f else 0f,
                    moveSpeed = if (kind == PlatformKind.MOVING) 1.65f + variant * 0.1f else 0f
                )
            )
            rings.add(BounceRing(rid++, curX + 2.1f, py + 2.2f))
            if (i == 2) rotHaz.add(BounceRotatingHazard(curX + 2.1f, py + 3.6f, 1.25f, 2.0f))
            curX += 6.2f
        }

        // CHECKPOINT 1
        plat.add(BouncePlatform(pid++, curX, -0.4f, 6.8f, 1.6f, PlatformKind.SOLID))
        checkpoints.add(BounceCheckpoint(curX + 3.4f, 1.2f))
        springs.add(BounceSpring(curX + 1.5f, 1.2f, 18.2f))
        rings.add(BounceRing(rid++, curX + 3.4f, 5.4f, isSecret = true))
        curX += 8.6f

        // ACT 2: Deep Water Lagoon + Rising Anti-Grav Chamber
        plat.add(BouncePlatform(pid++, curX, -4.2f, 16.5f, 1.2f, PlatformKind.SOLID))
        waters.add(BounceWaterZone(curX, -3.0f, 16.5f, 4.5f))
        rings.add(BounceRing(rid++, curX + 4.2f, -1.3f))
        rings.add(BounceRing(rid++, curX + 9.0f, -0.6f))
        rings.add(BounceRing(rid++, curX + 13.0f, -1.0f))
        spikes.add(BounceSpike(curX + 6.8f, -3.0f, 1.2f))
        spikes.add(BounceSpike(curX + 11.2f, -3.0f, 1.2f))
        springs.add(BounceSpring(curX + 15.2f, -3.0f, 19.6f))
        curX += 18.2f

        plat.add(BouncePlatform(pid++, curX, -1.0f, 15.5f, 1.6f, PlatformKind.SOLID))
        gravs.add(BounceGravityZone(curX + 1.2f, 0.6f, 13.0f, 7.6f, gravityScale = 0.40f))
        rings.add(BounceRing(rid++, curX + 4.8f, 4.4f))
        rings.add(BounceRing(rid++, curX + 9.8f, 5.8f, isSecret = true))
        rotHaz.add(BounceRotatingHazard(curX + 7.4f, 2.8f, 1.3f, 2.0f + variant * 0.14f))
        curX += 17.2f

        // CHECKPOINT 2
        plat.add(BouncePlatform(pid++, curX, -0.4f, 6.8f, 1.6f, PlatformKind.SOLID))
        checkpoints.add(BounceCheckpoint(curX + 3.4f, 1.2f))
        curX += 8.6f

        // ACT 3: Twin Key + Switch Cave Fortress
        val g1 = gid++
        val g2 = gid++
        plat.add(BouncePlatform(pid++, curX, -1.5f, 14.0f, 2.0f, PlatformKind.SOLID))
        plat.add(BouncePlatform(pid++, curX + 1.4f, 2.6f, 10.6f, 1.8f, PlatformKind.SOLID))
        keys.add(BounceKey(kid++, curX + 3.5f, 1.3f, gateId = g1))
        rings.add(BounceRing(rid++, curX + 6.8f, 1.3f))
        plat.add(BouncePlatform(pid++, curX + 12.2f, 0.5f, 0.9f, 5.0f, PlatformKind.GATE, gateId = g1))
        curX += 15.8f

        plat.add(BouncePlatform(pid++, curX, -0.8f, 14.0f, 1.6f, PlatformKind.ICE))
        switches.add(BounceSwitch(sid++, curX + 3.2f, 0.8f, gateId = g2))
        rings.add(BounceRing(rid++, curX + 7.0f, 2.3f))
        spikes.add(BounceSpike(curX + 9.2f, 0.8f, 1.3f))
        plat.add(BouncePlatform(pid++, curX + 12.4f, 0.8f, 0.9f, 4.8f, PlatformKind.GATE, gateId = g2))
        curX += 16.0f

        // CHECKPOINT 3
        plat.add(BouncePlatform(pid++, curX, -0.3f, 6.6f, 1.5f, PlatformKind.SOLID))
        checkpoints.add(BounceCheckpoint(curX + 3.3f, 1.2f))
        curX += 8.4f

        // ACT 4: High-Altitude Marathon Sprint Finale
        val finalSteps = 4 + (variant / 2)
        for (s in 0 until finalSteps) {
            val stepY = if (s % 2 == 0) 0.4f else 1.7f
            val sw = 4.6f
            plat.add(
                BouncePlatform(
                    pid++, curX, stepY, sw, 1.0f,
                    if (s % 2 == 1) PlatformKind.MOVING else PlatformKind.SOLID,
                    moveDx = if (s % 2 == 1) 1.5f else 0f,
                    moveSpeed = if (s % 2 == 1) 1.7f + variant * 0.12f else 0f
                )
            )
            rings.add(BounceRing(rid++, curX + sw * 0.5f, stepY + 2.3f))
            if (s == 1 || s == 3) {
                springs.add(BounceSpring(curX + sw - 0.9f, stepY + 1.0f, 18.2f))
            }
            if (s >= 2) {
                rotHaz.add(BounceRotatingHazard(curX + sw * 0.5f, stepY + 3.7f, 1.25f, 2.0f + s * 0.15f))
            }
            curX += sw + 2.1f
        }

        // Extra-long Victory Bridge + Exit Gate
        plat.add(BouncePlatform(pid++, curX, -1.4f, 9.5f, 2.2f, PlatformKind.SOLID))
        plat.add(BouncePlatform(pid++, curX + 9.5f, -1.5f, 1.2f, 18f, PlatformKind.SOLID))
        val exitX = curX + 5.2f
        val exitY = 1.7f
        val worldW = curX + 9.5f

        return BounceLevelDef(
            number = num,
            world = BounceWorld.GRAND_MARATHON,
            name = title,
            worldWidth = worldW,
            worldHeight = 16f,
            spawnX = 2.6f,
            spawnY = 1.6f,
            exitX = exitX,
            exitY = exitY,
            parTimeSec = 140f + variant * 12f,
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
