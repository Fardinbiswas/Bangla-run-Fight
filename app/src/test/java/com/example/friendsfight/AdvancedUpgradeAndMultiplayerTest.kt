package com.example.friendsfight

import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.*
import org.junit.Assert.*
import org.junit.Test

class AdvancedUpgradeAndMultiplayerTest {

    @Test
    fun testUniqueCharacterSkillsAndNonHumanAbilities() {
        val fardin = CharacterSkillRegistry.forFighter(createFardin(0f))
        val riya = CharacterSkillRegistry.forFighter(createRiya(0f))
        val joy = CharacterSkillRegistry.forFighter(defaultVillains.first { it.id == "joy" })
        val nakib = CharacterSkillRegistry.forFighter(createNakib(0f))
        val afifa = CharacterSkillRegistry.forFighter(createAfifa(0f))
        val apurba = CharacterSkillRegistry.forFighter(createApurba(0f))

        // Distinct special attacks and styles
        val specialIds = setOf(
            fardin.specialSkill.id, riya.specialSkill.id, joy.specialSkill.id,
            nakib.specialSkill.id, afifa.specialSkill.id, apurba.specialSkill.id
        )
        assertEquals(6, specialIds.size)
        assertNotEquals(fardin.ultimateSkill.id, riya.ultimateSkill.id)
        assertEquals(DefenseStyle.IRON_WALL, nakib.defenseStyle)
        assertEquals(DefenseStyle.AGILE_DODGE, riya.defenseStyle)
        assertEquals(MovementStyle.AERIAL_LEAP, joy.movementStyle)

        // Alien and Creature enemies have species-specific skills
        val alienSkills = CharacterSkillRegistry.forFighter(EnemyRoster300.alienEnemies.first())
        val creatureSkills = CharacterSkillRegistry.forFighter(EnemyRoster300.creatureEnemies.first())
        assertEquals(DefenseStyle.PHASE_SHIELD, alienSkills.defenseStyle)
        assertEquals(MovementStyle.ALIEN_BLINK, alienSkills.movementStyle)
        assertEquals(DefenseStyle.HIDE_ARMOR, creatureSkills.defenseStyle)
        assertEquals(MovementStyle.BEAST_POUNCE, creatureSkills.movementStyle)
    }

    @Test
    fun testWeaponCatalogAndFiveLevelProgression() {
        assertTrue(WeaponCatalog.allWeapons.size >= 9)
        assertNotNull(WeaponCatalog.findById("wooden_stick"))
        assertNotNull(WeaponCatalog.findById("metal_stick"))
        assertNotNull(WeaponCatalog.findById("training_sword"))
        assertNotNull(WeaponCatalog.findById("combat_knife"))
        assertNotNull(WeaponCatalog.findById("tactical_baton"))
        assertNotNull(WeaponCatalog.findById("plasma_saber"))

        for (w in WeaponCatalog.allWeapons) {
            val l1 = w.getStatsForLevel(1)
            val l2 = w.getStatsForLevel(2)
            val l3 = w.getStatsForLevel(3)
            val l4 = w.getStatsForLevel(4)
            val l5 = w.getStatsForLevel(5)
            assertTrue("Lv2 dmg > Lv1 dmg for ${w.id}", l2.damageBonus > l1.damageBonus)
            assertTrue("Lv3 dmg > Lv2 dmg for ${w.id}", l3.damageBonus > l2.damageBonus)
            assertTrue("Lv4 spd > Lv1 spd for ${w.id}", l4.attackSpeedMult > l1.attackSpeedMult)
            assertTrue("Lv5 dmg > Lv4 dmg for ${w.id}", l5.damageBonus > l4.damageBonus)
            assertTrue("Upgrade cost positive for ${w.id}", w.getUpgradeCost(1) > 0)
            assertEquals("No upgrade cost at max for ${w.id}", 0, w.getUpgradeCost(5))
        }
    }

    @Test
    fun testBangladeshiVillageAndObstacles() {
        assertTrue(CityType.entries.contains(CityType.BANGLADESHI_VILLAGE))
        assertTrue(CityType.entries.contains(CityType.CHATTOGRAM))
        assertTrue(CityType.entries.contains(CityType.RANGPUR))
        assertTrue(CityType.entries.contains(CityType.RANGAMATI))
        assertTrue(CityType.entries.contains(CityType.PADMA_BRIDGE))
        assertEquals(8, CityType.entries.size)
        assertTrue(ObstacleType.BICYCLE.requiresJump)
        assertTrue(ObstacleType.MOTORCYCLE.requiresJump)
        assertFalse(ObstacleType.TRACTOR.requiresJump)
        assertTrue(ObstacleType.FLOATING_LOG.requiresJump)
        assertFalse(ObstacleType.RIVER_BOAT.requiresJump)
    }

    @Test
    fun testSmoothLongDistanceSpeedCurve500To10000m() {
        val s0 = CityRunEngine.computeSpeedForDistance(0f)
        val s500 = CityRunEngine.computeSpeedForDistance(500f)
        val s1000 = CityRunEngine.computeSpeedForDistance(1000f)
        val s2000 = CityRunEngine.computeSpeedForDistance(2000f)
        val s3000 = CityRunEngine.computeSpeedForDistance(3000f)
        val s5000 = CityRunEngine.computeSpeedForDistance(5000f)
        val s10000 = CityRunEngine.computeSpeedForDistance(10000f)

        assertTrue(s0 < s500 && s500 < s1000 && s1000 < s2000 && s2000 < s3000 && s3000 < s5000 && s5000 < s10000)
        // Verify smooth fair difficulty at 2000m & 3000m (previously hit hard max 0.82 at just 400m!)
        assertTrue("2000m speed should be gentle ($s2000)", s2000 < 0.60f)
        assertTrue("3000m speed should remain fair ($s3000)", s3000 < 0.65f)
        assertTrue("10000m speed capped ($s10000)", s10000 <= 0.74f)
    }

    @Test
    fun testWireCodecRoundTripAndRoomCodes() {
        val code = MultiplayerConstants.makeRoomCode("192.168.43.1")
        assertEquals("BR-2B01", code)
        assertEquals("192.168.43.1", MultiplayerConstants.resolveHostAddress(code, "192.168.43.9"))
        assertEquals("10.0.0.5", MultiplayerConstants.resolveHostAddress("10.0.0.5", "192.168.1.2"))

        val snap = RoomSnapshot(
            sessionId = "sess1",
            roomCode = code,
            hostName = "Fardin|Pro",
            mode = MultiplayerMode.COOP_BATTLE,
            city = CityType.BANGLADESHI_VILLAGE,
            arena = ArenaTheme.DARK_MONSTER_ARENA,
            matchStarted = true,
            players = listOf(LobbyPlayer("p1", "Fardin,1", "fardin", "plasma_saber", 5, isHost = true, isReady = true)),
            raceStates = listOf(RacePlayerNetState("p1", "Fardin,1", "fardin", 1.2f, 0.3f, 842.5f, 1900, 42)),
            combatStates = listOf(CombatFighterNetState("p1", "Fardin,1", "fardin", "plasma_saber", 5, hp = 280f, maxHp = 320f))
        )
        val encoded = WireCodec.encodeSnapshot(snap)
        val decoded = WireCodec.decodeSnapshot(encoded)
        assertNotNull(decoded)
        assertEquals(snap.sessionId, decoded!!.sessionId)
        assertEquals("Fardin|Pro", decoded.hostName)
        assertEquals("Fardin,1", decoded.players.first().name)
        assertEquals(ArenaTheme.DARK_MONSTER_ARENA, decoded.arena)
        assertEquals(CityType.BANGLADESHI_VILLAGE, decoded.city)
        assertEquals("plasma_saber", decoded.combatStates.first().weaponId)
        assertEquals(5, decoded.combatStates.first().weaponLevel)
    }

    @Test
    fun testMultiplayerCombatEnginesPvpAndCoop() {
        val p4 = listOf(
            LobbyPlayer("p1", "Fardin", "fardin", "training_sword", 2, isHost = true, isReady = true),
            LobbyPlayer("p2", "Riya", "riya", "combat_knife", 3, isReady = true),
            LobbyPlayer("p3", "Joy", "joy", isReady = true),
            LobbyPlayer("p4", "Nakib", "nakib", isReady = true)
        )
        val ffa = MultiplayerCombatEngine(MultiplayerMode.FRIENDS_FIGHT, ArenaTheme.CITY_ARENA, p4)
        assertEquals(4, ffa.fighters.size)
        ffa.applyInput("p1", "PUNCH", false, true, false)
        repeat(15) { ffa.updatePhysics(1f / 60f) }
        assertTrue(ffa.exportNetStates().size == 4)

        val coop = MultiplayerCombatEngine(MultiplayerMode.COOP_BATTLE, ArenaTheme.DARK_MONSTER_ARENA, p4.take(3))
        assertEquals(3, coop.fighters.count { it.isPlayer })
        assertTrue(coop.fighters.count { !it.isPlayer } >= 2)
        coop.applyInput("p1", "SPECIAL", false, true, false)
        repeat(20) { coop.updatePhysics(1f / 60f) }
        assertFalse(coop.matchOver)
    }

    @Test
    fun testRealLoopbackLanHostAndClientHandshakeAndSync() {
        val testTcpPort = 46556
        val testUdpPort = 46555
        val host = LanMultiplayerManager(tcpPort = testTcpPort, discoveryPort = testUdpPort)
        val client = LanMultiplayerManager(tcpPort = testTcpPort, discoveryPort = testUdpPort)
        try {
            val hostP = LobbyPlayer("h1", "Fardin", "fardin", "wooden_stick", 1, isHost = true, isReady = true)
            assertTrue(host.hostRoom(hostP, MultiplayerMode.RUN_RACE, CityType.BANGLADESHI_VILLAGE, ArenaTheme.ROOFTOP))

            val clientP = LobbyPlayer("c1", "Riya", "riya", "combat_knife", 2)
            client.connectToHost("127.0.0.1", clientP, portOverride = testTcpPort)

            // Wait up to 4 seconds for real TCP loopback handshake & snapshot sync
            var synced = false
            repeat(40) {
                if ((host.currentSnapshot?.players?.size ?: 0) == 2 &&
                    (client.currentSnapshot?.players?.size ?: 0) == 2
                ) {
                    synced = true
                    return@repeat
                }
                Thread.sleep(100)
            }
            assertTrue("Expected 2 players synced over loopback TCP", synced)

            host.startHostMatch()
            client.publishLocalRaceState(2.0f, 0f, 250.5f, 600, 12, false)
            var raceSynced = false
            repeat(30) {
                val rDist = host.currentSnapshot?.raceStates?.firstOrNull { it.id == "c1" }?.distanceMeters ?: 0f
                if (rDist > 200f) {
                    raceSynced = true
                    return@repeat
                }
                Thread.sleep(100)
            }
            assertTrue("Expected client race telemetry synced to host", raceSynced)
        } finally {
            client.release()
            host.release()
        }
    }

    @Test
    fun testFardinRedesignAttributesAndConsistency() {
        val heroFardin = createFardin(0f)
        val bossFardin = defaultVillains.first { it.id == "fardin" }
        assertEquals("fardin_polo_pullover", heroFardin.clothingStyle)
        assertEquals("fardin_polo_pullover", bossFardin.clothingStyle)
        assertEquals("curly_textured", heroFardin.hairStyle)
        assertEquals(heroFardin.shirtColor, bossFardin.shirtColor)
        assertEquals(heroFardin.pantsColor, bossFardin.pantsColor)
        assertEquals(heroFardin.accentColor, bossFardin.accentColor)
        // White trousers check
        assertTrue(heroFardin.pantsColor.red > 0.90f && heroFardin.pantsColor.green > 0.90f && heroFardin.pantsColor.blue > 0.88f)
        // Dark brown polo collar accent check (R > G > B, non-white, non-black)
        assertTrue(heroFardin.accentColor.red > heroFardin.accentColor.green && heroFardin.accentColor.green > heroFardin.accentColor.blue)
    }

    @Test
    fun testSwipeGestureClassifierStrictAxisDominance() {
        val t = 40f
        assertEquals(SwipeDirection.LEFT, SwipeGestureClassifier.classify(-85f, 10f, t))
        assertEquals(SwipeDirection.RIGHT, SwipeGestureClassifier.classify(85f, -12f, t))
        assertEquals(SwipeDirection.UP, SwipeGestureClassifier.classify(8f, -90f, t))
        assertEquals(SwipeDirection.DOWN, SwipeGestureClassifier.classify(-10f, 90f, t))
        assertEquals(SwipeDirection.NONE, SwipeGestureClassifier.classify(20f, 15f, t))
        // Ambiguous 45-degree diagonal rejected so vertical jump won't accidentally switch lanes
        assertEquals(SwipeDirection.NONE, SwipeGestureClassifier.classify(70f, -70f, t))
    }

    @Test
    fun testNewSpinningKickAndJumpAttackAnimations() {
        val animator = com.example.friendsfight.engine3d.SkeletalAnimator3D()
        for (state in listOf(
            com.example.friendsfight.engine3d.CharacterAnimState.SPINNING_KICK,
            com.example.friendsfight.engine3d.CharacterAnimState.JUMP_ATTACK
        )) {
            for (p in floatArrayOf(0.05f, 0.25f, 0.55f, 0.75f, 0.95f)) {
                val pose = animator.updateAndEvaluate(state, 1f / 60f, 1.0f, p, isCombatStance = true, isFardin = true)
                assertFalse("NaN pelvisY for $state@$p", pose.pelvisY.isNaN())
                assertFalse("NaN rHipRx for $state@$p", pose.rHipRx.isNaN())
                assertFalse("NaN pelvisRy for $state@$p", pose.pelvisRy.isNaN())
            }
        }
    }

    @Test
    fun testWeaponAttackStatesAndActiveBladeSpan() {
        assertEquals(FighterState.KNIFE_SLASH, WeaponCatalog.attackStateFor("combat_knife", isHeavy = false))
        assertEquals(FighterState.KNIFE_SLASH, WeaponCatalog.attackStateFor("combat_knife", isHeavy = true))
        assertEquals(FighterState.STICK_SWING, WeaponCatalog.attackStateFor("wooden_stick", isHeavy = false))
        assertEquals(FighterState.HEAVY_WEAPON_SWING, WeaponCatalog.attackStateFor("wooden_stick", isHeavy = true))
        assertEquals(FighterState.SWORD_SLASH, WeaponCatalog.attackStateFor("training_sword", isHeavy = false))
        assertEquals(FighterState.HEAVY_WEAPON_SWING, WeaponCatalog.attackStateFor("royal_bengal_halberd", isHeavy = false))
        assertEquals(FighterState.PUNCHING, WeaponCatalog.attackStateFor(null, isHeavy = false))

        // Windup (0.05) and recovery (0.95) must NOT register active blade hits
        assertNull(WeaponCatalog.computeActiveBladeSpan("training_sword", 1, 0.05f, FighterState.SWORD_SLASH))
        assertNull(WeaponCatalog.computeActiveBladeSpan("training_sword", 1, 0.95f, FighterState.SWORD_SLASH))

        // Mid-swing active frames return valid forward blade span growing with weapon level
        val lv1 = WeaponCatalog.computeActiveBladeSpan("training_sword", 1, 0.50f, FighterState.SWORD_SLASH)
        val lv5 = WeaponCatalog.computeActiveBladeSpan("training_sword", 5, 0.50f, FighterState.SWORD_SLASH)
        assertNotNull(lv1)
        assertNotNull(lv5)
        assertTrue("Blade reach should increase with upgrade level", lv5!!.second > lv1!!.second)

        // All 4 new weapon skeletal states evaluate cleanly without NaN
        val animator = com.example.friendsfight.engine3d.SkeletalAnimator3D()
        for (ws in listOf(
            com.example.friendsfight.engine3d.CharacterAnimState.KNIFE_SLASH,
            com.example.friendsfight.engine3d.CharacterAnimState.STICK_SWING,
            com.example.friendsfight.engine3d.CharacterAnimState.SWORD_SLASH,
            com.example.friendsfight.engine3d.CharacterAnimState.HEAVY_WEAPON_SWING
        )) {
            val pose = animator.updateAndEvaluate(ws, 1f / 60f, 0.5f, 0.5f, isCombatStance = true, isFardin = true)
            assertFalse("NaN rShoulderRx for $ws", pose.rShoulderRx.isNaN())
            assertFalse("NaN rElbowRx for $ws", pose.rElbowRx.isNaN())
        }
    }

    @Test
    fun testSingleSwipeTrackerPreventsDoubleLaneSkips() {
        val tracker = SingleSwipeTracker(thresholdPx = 40f)
        tracker.onDown(200f, 500f)
        // Fast continuous drag across 400px in one gesture must trigger LEFT ONLY ONCE
        assertEquals(SwipeDirection.LEFT, tracker.onMove(120f, 502f))
        assertEquals(SwipeDirection.NONE, tracker.onMove(20f, 505f))
        assertEquals(SwipeDirection.NONE, tracker.onMove(-120f, 500f))
        // Lifting finger resets for a fresh separate gesture
        tracker.onUp()
        tracker.onDown(200f, 500f)
        assertEquals(SwipeDirection.RIGHT, tracker.onMove(320f, 495f))
        assertEquals(SwipeDirection.NONE, tracker.onMove(460f, 498f))
    }

    @Test
    fun testSixWorldsHaveFiveDistinctSubEnvironmentsEach() {
        assertEquals(30, ArenaTheme.entries.size)
        for (world in 1..6) {
            val themes = ArenaTheme.entries.filter { it.worldNumber == world }
            assertEquals("World $world must have 5 distinct sub-environments", 5, themes.size)
        }
        assertTrue(AudioManager.AudioMode.entries.contains(AudioManager.AudioMode.BOSS_FIGHT))
        assertTrue(AudioManager.AudioMode.entries.contains(AudioManager.AudioMode.FIGHTING))
        assertTrue(AudioManager.AudioMode.entries.contains(AudioManager.AudioMode.CITY_RUN))
    }

    @Test
    fun testTrainRoofSupportAndSideWallBlocking() {
        val rampCar = TrainCarriage(
            id = 1L, trainGroupId = 10L, laneIndex = 1,
            kind = TrainKind.EXPRESS, movement = TrainMovement.STATIONARY,
            zFront = 0.90f, zBack = 0.65f, hasRamp = true
        )
        // Mid-ramp climbs linearly between 0 and TRAIN_ROOF_Y
        val midRampZ = rampCar.zFront - CityRunEngine.TRAIN_RAMP_LENGTH * 0.5f
        val (midY, midCar) = CityRunEngine.computeTrainSupport(listOf(rampCar), 1, midRampZ)
        assertNotNull(midCar)
        assertEquals(CityRunEngine.TRAIN_ROOF_Y * 0.5f, midY, 0.02f)

        // Flat roof past ramp supports full TRAIN_ROOF_Y
        val (roofY, roofCar) = CityRunEngine.computeTrainSupport(listOf(rampCar), 1, 0.72f)
        assertEquals(rampCar.id, roofCar?.id)
        assertEquals(CityRunEngine.TRAIN_ROOF_Y, roofY, 0.001f)

        // Side-wall collision blocks switching into train flank at ground level, allows above roof!
        assertTrue(CityRunEngine.isBlockedByTrainSideWall(listOf(rampCar), 1, 0.72f, 0.0f))
        assertFalse(CityRunEngine.isBlockedByTrainSideWall(listOf(rampCar), 1, 0.72f, CityRunEngine.TRAIN_ROOF_Y))
        // Empty gap returns 0f support
        val (gapY, gapCar) = CityRunEngine.computeTrainSupport(listOf(rampCar), 1, 0.60f)
        assertNull(gapCar)
        assertEquals(0f, gapY, 0.001f)
    }

    @Test
    fun testRunMissionLogicDailySelectionAndSpecialChallenges() {
        val d1 = RunMissionLogic.selectDailyKindsForDate("2026-12-19")
        val d2 = RunMissionLogic.selectDailyKindsForDate("2026-12-20")
        assertEquals(3, d1.size)
        assertEquals(3, d1.toSet().size)
        assertEquals(3, d2.size)
        val railMissions = RunMissionLogic.buildActiveMissionsForRun(42, SpecialChallengeType.ROOF_RUNNER)
        assertEquals(3, railMissions.size)
        assertTrue(railMissions.any { it.type == RunMissionType.ROOF_RUN_METERS })
        assertTrue(RunMissionLogic.rankForXp(600) >= 3)
    }

    @Test
    fun testEnemyWeaponsAcrossSixWorldsAndJumpOverProb() {
        // Early World 1 onboarding unarmed
        assertNull(EnemyCombatProfile.resolveWeaponForLevel(2, ChapterInfo.CHAPTER_1, EnemySpecies.HUMAN, false, false).first)
        // World 1 mid/boss armed
        assertNotNull(EnemyCombatProfile.resolveWeaponForLevel(12, ChapterInfo.CHAPTER_1, EnemySpecies.HUMAN, false, false).first)
        assertEquals("tactical_baton", EnemyCombatProfile.resolveWeaponForLevel(50, ChapterInfo.CHAPTER_1, EnemySpecies.HUMAN, true, true).first)
        // World 2 sword/baton
        assertEquals("padma_steel_blade", EnemyCombatProfile.resolveWeaponForLevel(100, ChapterInfo.CHAPTER_2, EnemySpecies.HUMAN, true, true).first)
        // World 3 alien plasma weapon
        assertEquals("plasma_saber", EnemyCombatProfile.resolveWeaponForLevel(150, ChapterInfo.CHAPTER_3, EnemySpecies.ALIEN, true, true).first)
        // World 4 creatures stay natural claws
        assertNull(EnemyCombatProfile.resolveWeaponForLevel(175, ChapterInfo.CHAPTER_4, EnemySpecies.CREATURE, false, false).first)
        // World 6 bosses get legendary halberd
        assertEquals("royal_bengal_halberd", EnemyCombatProfile.resolveWeaponForLevel(260, ChapterInfo.CHAPTER_6, EnemySpecies.HUMAN, true, false).first)

        val lowProb = EnemyCombatProfile.jumpOverProbability(5, EnemyCombatStyle.AGGRESSIVE, false)
        val highProb = EnemyCombatProfile.jumpOverProbability(250, EnemyCombatStyle.TACTICAL, true)
        assertTrue("Jump-over prob should scale progressively ($lowProb vs $highProb)", highProb > lowProb)
    }

    @Test
    fun testJumpLandingStateMachineAnd150CycleRecovery() {
        // Explicit state lifecycle constants & grounded recovery guard
        assertTrue(CityRunEngine.isAirborneState(RunnerState.JUMPING))
        assertTrue(CityRunEngine.isAirborneState(RunnerState.FALLING))
        assertFalse(CityRunEngine.isAirborneState(RunnerState.RUNNING))
        assertFalse(CityRunEngine.isAirborneState(RunnerState.LANDING))
        assertFalse(CityRunEngine.isAirborneState(RunnerState.DUCKING))

        // Dead-zone recovery: stuck JUMPING/FALLING on ground MUST recover immediately
        assertEquals(RunnerState.RUNNING, CityRunEngine.resolveGroundedRecoveryState(RunnerState.JUMPING, 0f, 0f))
        assertEquals(RunnerState.RUNNING, CityRunEngine.resolveGroundedRecoveryState(RunnerState.FALLING, 0f, 0f))
        assertEquals(RunnerState.LANDING, CityRunEngine.resolveGroundedRecoveryState(RunnerState.FALLING, 0f, 0.12f))
        assertEquals(RunnerState.DUCKING, CityRunEngine.resolveGroundedRecoveryState(RunnerState.FALLING, 0.45f, 0.12f))
        assertEquals(RunnerState.TRIPPED, CityRunEngine.resolveGroundedRecoveryState(RunnerState.TRIPPED, 0f, 0f))

        // Simulate 150 consecutive jump -> fall -> land -> run cycles on both road (y=0) and train roof (y=1.08)
        val dt = 1f / 60f
        val animator = com.example.friendsfight.engine3d.SkeletalAnimator3D()
        for (cycle in 0 until 150) {
            val supportY = if (cycle % 2 == 0) 0f else CityRunEngine.TRAIN_ROOF_Y
            var y = supportY + 0.015f
            var vy = 3.92f
            var state = RunnerState.JUMPING
            var sawFalling = false
            var landed = false
            var landTimer = 0f

            for (frame in 0 until 120) {
                if (y > supportY + CityRunEngine.GROUND_EPSILON || vy > 0f) {
                    vy -= 8.2f * dt
                    y += vy * dt
                    if (y <= supportY + CityRunEngine.GROUND_EPSILON && vy <= 0f) {
                        y = supportY
                        vy = 0f
                        landed = true
                        landTimer = CityRunEngine.LANDING_DURATION
                        state = RunnerState.LANDING
                    } else {
                        state = if (vy > 0f) RunnerState.JUMPING else RunnerState.FALLING
                        if (state == RunnerState.FALLING) sawFalling = true
                    }
                } else {
                    y = supportY; vy = 0f
                    if (landTimer > 0f) {
                        landTimer = (landTimer - dt).coerceAtLeast(0f)
                        if (landTimer <= 0f) state = RunnerState.RUNNING
                    }
                }
                val animState = when (state) {
                    RunnerState.JUMPING, RunnerState.FALLING -> com.example.friendsfight.engine3d.CharacterAnimState.JUMPING
                    RunnerState.LANDING -> com.example.friendsfight.engine3d.CharacterAnimState.LANDING
                    else -> com.example.friendsfight.engine3d.CharacterAnimState.RUNNING
                }
                val pose = animator.updateAndEvaluate(animState, dt, cycle * 1.1f + frame * dt, isCombatStance = false, isFardin = true)
                assertFalse("NaN lHipRx in cycle $cycle frame $frame", pose.lHipRx.isNaN())
                assertFalse("NaN rHipRx in cycle $cycle frame $frame", pose.rHipRx.isNaN())
            }
            assertTrue("Cycle $cycle must pass through FALLING", sawFalling)
            assertTrue("Cycle $cycle must detect landing", landed)
            assertEquals("Cycle $cycle must end cleanly in RUNNING", RunnerState.RUNNING, state)
            assertEquals("Cycle $cycle must rest on supportY", supportY, y, 0.001f)
            assertEquals("Cycle $cycle must reset vy", 0f, vy, 0.001f)
        }
    }

    @Test
    fun testMapSpecificEnvironmentRotationAndFiniteTrainExit() {
        // 1. Rajbari alternates Normal Road -> Passenger Train -> Normal Road -> River -> Passenger Train -> Normal Road
        val rajbari = RunEnvironmentManager(CityType.RAJBARI)
        val expectedRajbari = listOf(
            RunEnvironmentKind.RAJBARI_ROAD,
            RunEnvironmentKind.RAJBARI_TRAIN,
            RunEnvironmentKind.RAJBARI_ROAD,
            RunEnvironmentKind.RIVER,
            RunEnvironmentKind.RAJBARI_TRAIN,
            RunEnvironmentKind.RAJBARI_ROAD
        )
        for ((i, kind) in expectedRajbari.withIndex()) {
            assertEquals("Rajbari step $i", kind, rajbari.currentKind)
            if (kind.isTrainZone) {
                assertTrue(rajbari.canSpawnTrains(rajbari.sectionStartDist + 10f))
                assertFalse("Rajbari train must stop spawning before exit buffer", rajbari.canSpawnTrains(rajbari.sectionEndDist - 5f))
                // Wait cleanly while active coaches are still visible
                assertFalse(rajbari.update(rajbari.sectionEndDist + 2f, trainsEmpty = false))
                assertTrue(rajbari.currentKind.isTrainZone)
                // Exit cleanly once coaches clear
                assertTrue(rajbari.update(rajbari.sectionEndDist + 12f, trainsEmpty = true))
            } else {
                assertFalse(rajbari.canSpawnTrains(rajbari.sectionStartDist + 10f))
                assertTrue(rajbari.update(rajbari.sectionEndDist + 1f, trainsEmpty = true))
            }
        }
        assertEquals("Rajbari loops seamlessly back to RAJBARI_ROAD", RunEnvironmentKind.RAJBARI_ROAD, rajbari.currentKind)

        // 2. Village rotates VILLAGE_ROAD -> RIVER -> HILLS -> VILLAGE_ROAD -> RIVER -> VILLAGE_ROAD
        val village = RunEnvironmentManager(CityType.BANGLADESHI_VILLAGE)
        val expectedVillage = listOf(
            RunEnvironmentKind.VILLAGE_ROAD,
            RunEnvironmentKind.RIVER,
            RunEnvironmentKind.HILLS,
            RunEnvironmentKind.VILLAGE_ROAD,
            RunEnvironmentKind.RIVER,
            RunEnvironmentKind.VILLAGE_ROAD
        )
        for (i in expectedVillage.indices) {
            assertEquals("Village sequence step $i", expectedVillage[i], village.currentKind)
            assertTrue(village.update(village.sectionEndDist + 1f, trainsEmpty = true))
        }

        // 3. Dhaka rotates CITY_ROAD -> CITY_METRO_TRAIN (elevated viaduct!) -> FLYOVER -> CITY_ROAD
        val dhaka = RunEnvironmentManager(CityType.DHAKA)
        val expectedDhaka = listOf(
            RunEnvironmentKind.CITY_ROAD,
            RunEnvironmentKind.CITY_METRO_TRAIN,
            RunEnvironmentKind.FLYOVER,
            RunEnvironmentKind.CITY_ROAD
        )
        for (kind in expectedDhaka) {
            assertEquals(kind, dhaka.currentKind)
            // Elevated Dhaka Metro is NOT a ground-level train track!
            if (kind == RunEnvironmentKind.CITY_METRO_TRAIN) {
                assertTrue(kind.isElevatedMetro)
                assertFalse(kind.isTrainZone)
                assertFalse(dhaka.canSpawnTrains(dhaka.sectionStartDist + 20f))
            }
            // Verify overlapping horizon lookup keeps upcoming segment ahead and current intact
            assertEquals(dhaka.nextKind, dhaka.kindAtDistance(dhaka.sectionEndDist + 25f))
            assertEquals(kind, dhaka.kindAtDistance(dhaka.sectionStartDist + 5f))
            assertTrue(dhaka.shouldPreloadNextSegment(dhaka.sectionEndDist - 40f))
            assertTrue(dhaka.update(dhaka.sectionEndDist + 1f, trainsEmpty = true))
        }
        assertEquals("Dhaka loops seamlessly back to CITY_ROAD", RunEnvironmentKind.CITY_ROAD, dhaka.currentKind)
        // Previous segment history preserves outgoing scenery behind the player!
        assertTrue(dhaka.getHistoryCount() >= 2)
        assertEquals(RunEnvironmentKind.CITY_ROAD, dhaka.kindAtDistance(dhaka.sectionStartDist - 5f))

        // 4. Smooth blend curve stays in [0, 1]
        val blendMid = dhaka.computeUpcomingBlend(dhaka.sectionEndDist - RunEnvironmentManager.TRANSITION_ZONE_METERS * 0.5f)
        assertTrue("Expected smooth mid transition blend, got $blendMid", blendMid in 0.4f..0.6f)
        assertEquals(0f, dhaka.computeUpcomingBlend(dhaka.sectionStartDist), 0.001f)

        // 5. Safety force-exit if a stray carriage lingers past TRAIN_FORCE_EXIT_EXTRA_METERS
        val stuck = RunEnvironmentManager(CityType.RAJBARI)
        while (!stuck.currentKind.isTrainZone) {
            stuck.update(stuck.sectionEndDist + 1f, trainsEmpty = true)
        }
        assertTrue(stuck.update(stuck.sectionEndDist + RunEnvironmentManager.TRAIN_FORCE_EXIT_EXTRA_METERS + 5f, trainsEmpty = false))
        assertFalse("Safety force-exit must leave train mode", stuck.currentKind.isTrainZone)
    }

    @Test
    fun testSeamlessGaplessObstacleFreeTrainRoofs() {
        assertEquals("Connected coaches must have ZERO gap", 0f, CityRunEngine.TRAIN_CARRIAGE_GAP, 0.0001f)
        val coaches = (0 until 5).map { i ->
            val zFront = 1.0f - i * CityRunEngine.TRAIN_CARRIAGE_LEN
            TrainCarriage(
                id = (i + 1).toLong(),
                trainGroupId = 100L,
                laneIndex = CityRunEngine.LANE_CENTER,
                kind = TrainKind.PASSENGER,
                movement = TrainMovement.STATIONARY,
                zFront = zFront,
                zBack = zFront - CityRunEngine.TRAIN_CARRIAGE_LEN,
                hasRamp = (i == 0),
                isLocomotive = (i == 4),
                hasRoofVent = false
            )
        }
        assertTrue("Every coach roof must be completely obstacle-free", coaches.none { it.hasRoofVent })
        // Walk every millimeter from top of ramp across ALL 5 connected coaches & joints — ZERO drop!
        val roofStartZ = 1.0f - CityRunEngine.TRAIN_RAMP_LENGTH - 0.005f
        val roofEndZ = 1.0f - 5 * CityRunEngine.TRAIN_CARRIAGE_LEN + 0.005f
        var z = roofStartZ
        while (z >= roofEndZ) {
            val (supY, car) = CityRunEngine.computeTrainSupport(coaches, CityRunEngine.LANE_CENTER, z)
            assertNotNull("No gap allowed on connected train roof at z=$z", car)
            assertEquals("Flat continuous roof height at z=$z", CityRunEngine.TRAIN_ROOF_Y, supY, 0.001f)
            z -= 0.005f
        }
    }

    @Test
    fun testMultiCycleSeamlessTransitionsAcrossAllMaps() {
        // Test 18 consecutive transitions per city (3+ full loops each) ensuring
        // zero stuck segments, valid history bounds, and finite exit for train sections.
        for (city in listOf(
            CityType.DHAKA,
            CityType.RAJBARI,
            CityType.BANGLADESHI_VILLAGE,
            CityType.GAZIPUR,
            CityType.CHATTOGRAM,
            CityType.RANGPUR,
            CityType.RANGAMATI,
            CityType.PADMA_BRIDGE
        )) {
            val mgr = RunEnvironmentManager(city)
            val seen = mutableSetOf<RunEnvironmentKind>()
            var dist = 0f
            var transitions = 0
            while (transitions < 18 && dist < 10_000f) {
                seen.add(mgr.currentKind)
                // Query overlapping horizon & trailing positions safely (no exceptions, non-null)
                assertNotNull(mgr.kindAtDistance(dist - 15f))
                assertNotNull(mgr.kindAtDistance(dist + 60f))
                assertTrue(mgr.computeUpcomingBlend(dist) in 0f..1f)
                assertTrue(mgr.computeEntrySettleBlend(dist) in 0f..1f)
                assertTrue(mgr.getHistoryCount() in 1..5)
                if (mgr.update(dist, trainsEmpty = true)) {
                    transitions++
                }
                dist += 4.0f
            }
            assertEquals("Expected 18 transitions for $city", 18, transitions)
            assertTrue("Expected multiple distinct environments in $city, saw $seen", seen.size >= 3)
        }
    }

    @Test
    fun testMultiplayerSfxWireCodecAndCombatSoundEvents() {
        val encoded = WireCodec.encodeSfx("p1", "knife_hit")
        val decoded = WireCodec.decodeSfx(encoded)
        assertNotNull(decoded)
        assertEquals("p1", decoded!!.first)
        assertEquals("knife_hit", decoded.second)
        assertNull(WireCodec.decodeSfx("INVALID|x"))

        val players = listOf(
            LobbyPlayer("p1", "Fardin", "fardin", weaponId = "street_knife", weaponLevel = 2, isHost = true, isReady = true),
            LobbyPlayer("p2", "Riya", "riya", isHost = false, isReady = true)
        )
        val engine = MultiplayerCombatEngine(MultiplayerMode.FRIENDS_FIGHT, ArenaTheme.CITY_ARENA, players)
        val emitted = mutableListOf<String>()
        engine.onSoundEvent = { emitted.add(it) }
        engine.applyInput("p1", "JUMP", left = false, right = false, block = false)
        engine.updatePhysics(1f / 60f)
        engine.applyInput("p2", "PUNCH", left = false, right = false, block = false)
        assertTrue("Jump must emit jump SFX", emitted.contains("jump"))
        assertTrue("Punch must emit punch SFX", emitted.contains("punch"))
    }

    @Test
    fun testBanglaLocationCatalogAndProgressionAllMaps() {
        // Rajbari railway 10 stations with rescue missions
        val rb = BanglaLocationCatalog.locationsFor(CityType.RAJBARI)
        assertEquals(10, rb.size)
        assertTrue(rb.any { it.banglaName.contains("খানখানাপুর") && it.hasStationMission })
        assertTrue(rb.any { it.banglaName.contains("পাংশা") && it.hasStationMission })

        // Village MUST start with কাটাখালি বাজার -> বিশ্বাস বাড়ি -> ছব্দার ভিলা + আব্দুল ভিলা
        val vg = BanglaLocationCatalog.locationsFor(CityType.BANGLADESHI_VILLAGE)
        assertEquals("কাটাখালি বাজার", vg[0].banglaName)
        assertEquals("বিশ্বাস বাড়ি", vg[1].banglaName)
        assertEquals("ছব্দার ভিলা", vg[2].banglaName)
        assertEquals("আব্দুল ভিলা", vg[2].isTwinHouseSecondBoard)
        assertEquals(LocationStyle.DUAL_VILLA, vg[2].style)

        // Padma & Jula swimming crossings must NOT appear immediately at run start
        val padma = vg.first { it.banglaName.contains("পদ্মা নদী") }
        val jula = vg.first { it.banglaName.contains("জুলা নদী") }
        assertTrue("Padma must be well past start", padma.startDistMeters >= 1000f)
        assertTrue("Jula must be well past Padma", jula.startDistMeters > padma.endDistMeters + 400f)
        assertTrue(padma.isSwimmingZone && jula.isSwimmingZone)

        // Dhaka, Gazipur, Chattogram, Rangpur counts
        assertEquals(12, BanglaLocationCatalog.locationsFor(CityType.DHAKA).size)
        assertEquals(5, BanglaLocationCatalog.locationsFor(CityType.GAZIPUR).size)
        assertEquals(5, BanglaLocationCatalog.locationsFor(CityType.CHATTOGRAM).size)
        assertEquals(4, BanglaLocationCatalog.locationsFor(CityType.RANGPUR).size)

        // Fight Mode early level Bengali locations
        assertEquals("কাটাখালি বাজার", BanglaLocationCatalog.fightLocationForLevel(1))
        assertEquals("বিশ্বাস বাড়ি", BanglaLocationCatalog.fightLocationForLevel(2))
        assertEquals("গোয়ালন্দ", BanglaLocationCatalog.fightLocationForLevel(3))
        assertEquals("রাজবাড়ী স্টেশন", BanglaLocationCatalog.fightLocationForLevel(4))
        assertEquals("খানখানাপুর", BanglaLocationCatalog.fightLocationForLevel(5))

        // Tracker emits entered events once per zone and loops cleanly
        val tracker = LocationProgressionTracker(CityType.BANGLADESHI_VILLAGE)
        assertNull(tracker.update(20f))
        assertEquals("কাটাখালি বাজার", tracker.update(90f)?.banglaName)
        assertNull("Repeated tick inside same zone must not re-fire banner", tracker.update(120f))
        assertEquals("বিশ্বাস বাড়ি", tracker.update(380f)?.banglaName)
    }

    @Test
    fun testCustomizationCatalogAndIdentityPreservation() {
        val labels = CustomCategory.entries.map { it.labelBn }.toSet()
        assertTrue(labels.contains("পোশাক"))
        assertTrue(labels.contains("প্যান্ট"))
        assertTrue(labels.contains("জুতা"))
        assertTrue(labels.contains("টুপি"))
        assertTrue(labels.contains("ঘড়ি"))
        assertTrue(labels.contains("অন্যান্য Accessories"))

        val fardin = createFardin(0f)
        val outfit = CharacterOutfit(
            shirtId = "shirt_tiger_jersey",
            pantsId = "pants_navy_jeans",
            shoesId = "shoe_gold_boots",
            capId = "cap_bd_green",
            watchId = "watch_gold_chrono",
            accessoryId = "acc_red_bandana"
        )
        val dressed = CustomizationRepository.applyOutfitToFighter(fardin, outfit)
        assertEquals(fardin.id, dressed.id)
        assertEquals(fardin.name, dressed.name)
        assertEquals(fardin.skinTone, dressed.skinTone)
        assertEquals(fardin.hairColor, dressed.hairColor)
        assertEquals(fardin.hairStyle, dressed.hairStyle)
        assertNotEquals(fardin.shirtColor, dressed.shirtColor)
        assertNotEquals(fardin.pantsColor, dressed.pantsColor)
    }

    @Test
    fun testSwimmingSkeletalPoseFiniteValues() {
        val pose = com.example.friendsfight.engine3d.SkeletalPose3D()
        com.example.friendsfight.engine3d.SkeletalAnimator3D.evaluateTargetPose(
            out = pose,
            state = com.example.friendsfight.engine3d.CharacterAnimState.SWIMMING,
            animTime = 1.25f,
            stateTime = 0.5f,
            actionProgress = 0.5f,
            isCombatStance = false,
            isFardin = true,
            laneTilt = 0.3f
        )
        assertFalse(pose.pelvisY.isNaN())
        assertFalse(pose.lShoulderRx.isNaN())
        assertFalse(pose.rShoulderRx.isNaN())
        assertFalse(pose.lHipRx.isNaN())
        assertFalse(pose.rHipRx.isNaN())
        assertTrue("Swimming pose should lean horizontally", pose.pelvisRx > 40f)
    }

    @Test
    fun testProhibitedVoiceLinesFilteredAndInteractiveMissionsDefined() {
        assertFalse(AudioManager.isAllowedVoiceDialogue("কয়েন ধর!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("সাইকেল চালা!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("বাইক নিয়ে দে!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("উড়ে যা!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("স্পেশাল অ্যাটাক!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("Special Attack"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("Ultimate Attack"))
        assertTrue(AudioManager.isAllowedVoiceDialogue("দৌড়া পাগলা, দৌড়া!"))
        assertTrue(AudioManager.isAllowedVoiceDialogue("সাবধানে!"))
        assertTrue(AudioManager.isAllowedVoiceDialogue("কিরে, কই যাস?"))
        assertTrue(AudioManager.isAllowedVoiceDialogue("দাঁড়া, আমিও আসতেছি!"))

        assertEquals(4, BanglaLocationCatalog.locationsFor(CityType.RANGAMATI).size)
        assertTrue(InteractiveMissionMode.RAJBARI_TRAIN_RESCUE.goalMeters > 300f)
        assertTrue(InteractiveMissionMode.DHAKA_BUS_RESCUE.goalMeters > 300f)
        assertTrue(InteractiveMissionMode.RANGAMATI_BOAT_RESCUE.goalMeters > 300f)
    }

    @Test
    fun testDrivingPoseAndAiCombatStates() {
        val anim = com.example.friendsfight.engine3d.SkeletalAnimator3D()
        val drivingPose = anim.updateAndEvaluate(
            state = com.example.friendsfight.engine3d.CharacterAnimState.DRIVING,
            dt = 0.05f,
            animTime = 1.0f,
            isCombatStance = false,
            isFardin = true,
            laneTilt = 0.4f
        )
        // Driving pose must have seated bent knees & forward steering arms (NOT arms straight overhead like JUMPING!)
        assertTrue("Seated knees should be bent", drivingPose.lKneeRx > 40f && drivingPose.rKneeRx > 40f)
        assertTrue("Seated hips should be flexed forward", drivingPose.lHipRx < -30f && drivingPose.rHipRx < -30f)
        assertTrue("Arms should grip wheel forward, not overhead", drivingPose.lShoulderRx > -100f && drivingPose.rShoulderRx > -100f)

        val states = AiCombatState.entries.toSet()
        for (req in listOf(
            AiCombatState.IDLE,
            AiCombatState.APPROACH,
            AiCombatState.ATTACK,
            AiCombatState.BLOCK,
            AiCombatState.DODGE,
            AiCombatState.JUMP_ESCAPE,
            AiCombatState.COUNTERATTACK,
            AiCombatState.STAGGER,
            AiCombatState.KNOCKDOWN,
            AiCombatState.RECOVERY,
            AiCombatState.REPOSITION
        )) {
            assertTrue("Missing AiCombatState.$req", req in states)
        }
    }

    @Test
    fun testGraphicsQualityModesAndStorageKeys() {
        assertEquals(GraphicsQualityMode.EXISTING, GraphicsQualityMode.fromStorageKey(null))
        assertEquals(GraphicsQualityMode.EXISTING, GraphicsQualityMode.fromStorageKey("unknown"))
        assertEquals(GraphicsQualityMode.EXISTING, GraphicsQualityMode.fromStorageKey("existing"))
        assertEquals(GraphicsQualityMode.SUPER, GraphicsQualityMode.fromStorageKey("super"))
        assertEquals(GraphicsQualityMode.SUPER, GraphicsQualityMode.fromStorageKey("SUPER"))
        assertEquals(2, GraphicsQualityMode.entries.size)
        // Super Quality Tiers & safe automatic step-down (never drops to Existing!)
        assertEquals(SuperQualityTier.AUTO, SuperQualityTier.fromStorageKey(null))
        assertEquals(SuperQualityTier.SUPER_LOW, SuperQualityTier.fromStorageKey("low"))
        assertEquals(SuperQualityTier.SUPER_MEDIUM, SuperQualityTier.fromStorageKey("medium"))
        assertEquals(SuperQualityTier.SUPER_HIGH, SuperQualityTier.fromStorageKey("high"))
        assertEquals(SuperQualityTier.SUPER_MEDIUM, SuperQualityTier.SUPER_HIGH.stepDown())
        assertEquals(SuperQualityTier.SUPER_LOW, SuperQualityTier.SUPER_MEDIUM.stepDown())
        assertEquals(SuperQualityTier.SUPER_LOW, SuperQualityTier.SUPER_LOW.stepDown())
    }

    @Test
    fun testGlobalVehicleScaleAndRailWaterAlignment() {
        // Bus fits cleanly inside a single 2.4m road lane with margin on both sides
        assertTrue("Bus width must fit inside lane", VehicleScaleConfig.BUS_WIDTH < VehicleScaleConfig.LANE_SPACING * 0.75f)
        // Train wheels rest exactly on top of steel rails (no floating / sinking)
        assertEquals(VehicleScaleConfig.RAIL_TOP_Y + VehicleScaleConfig.TRAIN_WHEEL_RADIUS, VehicleScaleConfig.TRAIN_WHEEL_CENTER_Y, 0.001f)
        assertEquals(0.68f, VehicleScaleConfig.RAIL_HALF_GAUGE, 0.001f)
        // Boat hull keel sits cleanly below water surface while deck stays dry above water
        assertTrue("Boat keel should sit submerged below water surface", VehicleScaleConfig.BOAT_WATERLINE_Y < VehicleScaleConfig.WATER_SURFACE_Y)
        assertTrue("Boat deck should stay dry above water surface", VehicleScaleConfig.BOAT_WATERLINE_Y + 0.24f * VehicleScaleConfig.BOAT_SCALE > VehicleScaleConfig.WATER_SURFACE_Y)
        // Distinct scales per vehicle (never identical blind scale)
        assertTrue(VehicleScaleConfig.BUS_WIDTH < VehicleScaleConfig.BOAT_WIDTH)
    }
}
