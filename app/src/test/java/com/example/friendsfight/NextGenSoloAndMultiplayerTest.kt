package com.example.friendsfight

import com.example.friendsfight.game.*
import com.example.friendsfight.multiplayer.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NextGenSoloAndMultiplayerTest {

    @Test
    fun testPadmaBridgeMapAndLocations() {
        assertTrue(CityType.entries.contains(CityType.PADMA_BRIDGE))
        val seq = RunEnvironmentManager.sequenceFor(CityType.PADMA_BRIDGE)
        assertTrue("Padma Bridge must include PADMA_DECK", seq.contains(RunEnvironmentKind.PADMA_DECK))
        assertTrue(RunEnvironmentKind.PADMA_DECK.isRiverZone)
        assertTrue(RunEnvironmentKind.PADMA_DECK.isElevated)

        val locs = BanglaLocationCatalog.locationsFor(CityType.PADMA_BRIDGE)
        assertEquals(4, locs.size)
        assertEquals("মাওয়া প্রান্ত", locs[0].banglaName)
        assertEquals("পদ্মা সেতু", locs[1].banglaName)
        assertEquals("মাঝনদী পাইলন", locs[2].banglaName)
        assertEquals("জাজিরা প্রান্ত", locs[3].banglaName)
    }

    @Test
    fun testWeatherAndTimeOfDayCycle() {
        val wx = WeatherCycleController(phaseSeconds = 10f, seed = 42L)
        assertEquals(TimeOfDay.DAY, wx.timeOfDay)
        assertEquals(WeatherKind.CLEAR, wx.weatherKind)

        // Advance through full Day -> Sunset -> Night -> Day cycle
        repeat(60) { wx.update(0.2f) } // 12s
        assertEquals(TimeOfDay.SUNSET, wx.timeOfDay)
        repeat(60) { wx.update(0.2f) } // 24s
        assertEquals(TimeOfDay.NIGHT, wx.timeOfDay)
        repeat(60) { wx.update(0.2f) } // 36s
        assertEquals(TimeOfDay.DAY, wx.timeOfDay)

        // Remote multiplayer weather override locks cycle
        wx.applyRemoteOverride("NIGHT", "RAIN")
        assertEquals(TimeOfDay.NIGHT, wx.timeOfDay)
        assertEquals(WeatherKind.RAIN, wx.weatherKind)
        repeat(80) { wx.update(0.2f) }
        assertEquals(TimeOfDay.NIGHT, wx.timeOfDay)
        assertEquals(WeatherKind.RAIN, wx.weatherKind)
    }

    @Test
    fun testSoloAiRunnersAvoidObstaclesAndRank() {
        val mgr = SoloAiRunnerManager()
        mgr.reset(playerCharacterId = "fardin", startDistance = 0f)
        assertEquals(3, mgr.runners.size)
        assertTrue(mgr.runners.none { it.characterId == "fardin" })

        val r0Before = mgr.runners[0]
        // Place blocking bus straight ahead of runner 0 in its lane
        val bus = RunObstacle(
            id = 1L,
            laneIndex = r0Before.lane,
            z = CityRunEngine.PLAYER_Z - (r0Before.distanceMeters * 0.015f) - 0.10f,
            type = ObstacleType.BUS
        )
        mgr.update(dt = 0.05f, playerDist = 0f, playerSpeedMps = 11.5f, obstacles = listOf(bus), playerLane = 1)
        val r0After = mgr.runners[0]
        assertTrue("AI runner must dodge into a clear lane when facing a bus", r0After.lane != r0Before.lane)
        assertTrue("AI dodge count should increment", r0After.dodgeCount >= 1)

        // Place jumpable barrier directly ahead of runner 1
        val r1Before = mgr.runners[1]
        val barrier = RunObstacle(
            id = 2L,
            laneIndex = r1Before.lane,
            z = CityRunEngine.PLAYER_Z - (r1Before.distanceMeters * 0.015f) - 0.08f,
            type = ObstacleType.BARRIER
        )
        mgr.update(dt = 0.05f, playerDist = 0f, playerSpeedMps = 11.5f, obstacles = listOf(barrier), playerLane = 1)
        assertTrue("AI runner must jump over barrier", mgr.runners[1].jumpCount >= 1 || mgr.runners[1].playerY > 0f)

        val rank = mgr.computePlayerRank(playerDist = 5000f)
        assertEquals("Player far ahead should be Rank #1", 1, rank)
    }

    @Test
    fun testPoliceChaseTriggersAndEscapes() {
        val pc = PoliceChaseController()
        assertFalse(pc.active)
        val (started, escaped) = pc.update(dt = 0.05f, distanceMeters = 260f, nearMissCount = 0, speedRatio = 0.5f, hadCollisionRecently = false)
        assertTrue("Police chase should trigger past milestone distance", started)
        assertFalse(escaped)
        assertTrue(pc.active)

        var sawEscape = false
        repeat(120) {
            val (_, esc) = pc.update(dt = 0.15f, distanceMeters = 400f, nearMissCount = 0, speedRatio = 0.8f, hadCollisionRecently = false)
            if (esc) sawEscape = true
        }
        assertTrue("Player should eventually escape police chase", sawEscape)
        assertFalse(pc.active)
        assertEquals(1, pc.escapesCompleted)
    }

    @Test
    fun testWireCodecRoundTripWithNewMultiplayerFields() {
        val players = listOf(
            LobbyPlayer("p1", "Fardin", "fardin", "plasma_saber", 5, isHost = true, isReady = true, teamId = 0),
            LobbyPlayer("p2", "Riya", "riya", "dual_swords", 4, isHost = false, isReady = true, teamId = 1)
        )
        val combats = listOf(
            CombatFighterNetState(
                id = "p1", name = "Fardin", characterId = "fardin",
                weaponId = "plasma_saber", weaponLevel = 5,
                x = 260f, hp = 290f, maxHp = 300f, teamId = 0
            ),
            CombatFighterNetState(
                id = "p2", name = "Riya", characterId = "riya",
                weaponId = "dual_swords", weaponLevel = 4,
                x = 640f, hp = 285f, maxHp = 300f, teamId = 1
            )
        )
        val snap = RoomSnapshot(
            sessionId = "s99",
            roomCode = "BR-2B01",
            hostName = "Fardin",
            mode = MultiplayerMode.FRIENDS_FIGHT,
            city = CityType.PADMA_BRIDGE,
            arena = ArenaTheme.CITY_ARENA,
            matchStarted = false,
            players = players,
            combatStates = combats,
            runMatchType = RunMatchType.TEAM_RUN,
            fightMatchType = FightMatchType.TWO_V_TWO,
            worldSeed = 987654321L,
            countdownSec = 3,
            weatherName = "RAIN",
            timeOfDayName = "SUNSET",
            rematchCount = 2
        )
        val encoded = WireCodec.encodeSnapshot(snap)
        val decoded = WireCodec.decodeSnapshot(encoded)
        assertNotNull(decoded)
        assertEquals(CityType.PADMA_BRIDGE, decoded!!.city)
        assertEquals(RunMatchType.TEAM_RUN, decoded.runMatchType)
        assertEquals(FightMatchType.TWO_V_TWO, decoded.fightMatchType)
        assertEquals(987654321L, decoded.worldSeed)
        assertEquals(3, decoded.countdownSec)
        assertEquals("RAIN", decoded.weatherName)
        assertEquals("SUNSET", decoded.timeOfDayName)
        assertEquals(2, decoded.rematchCount)
        assertEquals(0, decoded.players[0].teamId)
        assertEquals(1, decoded.players[1].teamId)
        assertEquals(0, decoded.combatStates[0].teamId)
        assertEquals(1, decoded.combatStates[1].teamId)
    }

    @Test
    fun testMultiplayerCombat2v2FriendlyFireOffAndWeaponStates() {
        val players = listOf(
            LobbyPlayer("a1", "Fardin", "fardin", "spiked_chain_whip", 3, isHost = true, teamId = 0),
            LobbyPlayer("a2", "Nakib", "nakib", "heavy_war_hammer", 2, isHost = false, teamId = 0),
            LobbyPlayer("b1", "Riya", "riya", "dual_swords", 3, isHost = false, teamId = 1),
            LobbyPlayer("b2", "Afifa", "afifa", "storm_spear", 2, isHost = false, teamId = 1)
        )
        val engine = MultiplayerCombatEngine(
            mode = MultiplayerMode.FRIENDS_FIGHT,
            arenaTheme = ArenaTheme.CITY_ARENA,
            lobbyPlayers = players,
            fightMatchType = FightMatchType.TWO_V_TWO
        )
        // Put teammates adjacent and swing -> ally HP must stay untouched!
        val a1Idx = engine.fighters.indexOfFirst { it.id == "a1" }
        val a2Idx = engine.fighters.indexOfFirst { it.id == "a2" }
        val b1Idx = engine.fighters.indexOfFirst { it.id == "b1" }
        val b2Idx = engine.fighters.indexOfFirst { it.id == "b2" }
        engine.fighters[a1Idx] = engine.fighters[a1Idx].copy(x = 300f, facingRight = true)
        engine.fighters[a2Idx] = engine.fighters[a2Idx].copy(x = 350f, facingRight = true)
        engine.fighters[b1Idx] = engine.fighters[b1Idx].copy(x = 820f, facingRight = false)
        engine.fighters[b2Idx] = engine.fighters[b2Idx].copy(x = 880f, facingRight = false)

        val a2StartHp = engine.fighters[a2Idx].health
        engine.applyInput("a1", "PUNCH", false, false, false)
        assertEquals(FighterState.CHAIN_SPIN, engine.fighters[a1Idx].state)
        repeat(25) { engine.updatePhysics(1f / 60f) }
        assertEquals("Friendly fire must be OFF in 2v2", a2StartHp, engine.fighters[a2Idx].health, 0.001f)

        // Ensure new weapon attack states trigger cleanly
        engine.applyInput("b1", "PUNCH", false, false, false)
        assertEquals(FighterState.DUAL_SLASH, engine.fighters[b1Idx].state)
        engine.applyInput("b2", "PUNCH", false, false, false)
        assertEquals(FighterState.SPEAR_THRUST, engine.fighters[b2Idx].state)

        // Verify Team A victory when Team B is KO'd
        engine.fighters[b1Idx] = engine.fighters[b1Idx].copy(health = 0f, state = FighterState.KO)
        engine.fighters[b2Idx] = engine.fighters[b2Idx].copy(health = 0f, state = FighterState.KO)
        engine.updatePhysics(1f / 60f)
        assertTrue(engine.matchOver)
        assertEquals("TEAM A WINS!", engine.winnerLabel)
    }

    @Test
    fun testLanLoopbackSurvivalWeatherAndRematch() = runBlocking {
        val port = 47291
        val host = LanMultiplayerManager(tcpPort = port, discoveryPort = 47292)
        val client = LanMultiplayerManager(tcpPort = port, discoveryPort = 47292)
        try {
            val hostP = LobbyPlayer("h1", "Fardin", "fardin", isHost = true, isReady = true)
            assertTrue(
                host.hostRoom(
                    hostP,
                    mode = MultiplayerMode.RUN_RACE,
                    city = CityType.PADMA_BRIDGE,
                    runMatchType = RunMatchType.SURVIVAL
                )
            )
            val clientP = LobbyPlayer("c1", "Riya", "riya")
            client.connectToHost("127.0.0.1", clientP, port)
            var waited = 0
            while (waited < 40 && (client.currentSnapshot?.players?.size ?: 0) < 2) {
                kotlinx.coroutines.delay(50)
                waited++
            }
            assertEquals(2, client.currentSnapshot?.players?.size)
            assertEquals(CityType.PADMA_BRIDGE, client.currentSnapshot?.city)
            assertEquals(RunMatchType.SURVIVAL, client.currentSnapshot?.runMatchType)
            assertTrue((client.currentSnapshot?.worldSeed ?: 0L) != 0L)

            host.hostPublishWeather("NIGHT", "RAIN")
            host.startHostMatch()
            kotlinx.coroutines.delay(150)
            assertTrue(client.currentSnapshot?.matchStarted == true)
            assertEquals("NIGHT", client.currentSnapshot?.timeOfDayName)
            assertEquals("RAIN", client.currentSnapshot?.weatherName)

            // Client crashes -> Survival immediately declares Host winner!
            host.publishLocalRaceState(1f, 0f, 340f, 700, 20, eliminated = false)
            client.publishLocalRaceState(1f, 0f, 220f, 450, 12, eliminated = true)
            waited = 0
            while (waited < 30 && client.currentSnapshot?.matchOver != true) {
                kotlinx.coroutines.delay(50)
                waited++
            }
            assertTrue("Survival should end when 1 runner remains", client.currentSnapshot?.matchOver == true)
            assertTrue(client.currentSnapshot?.winnerLabel?.contains("FARDIN") == true)

            val oldSession = client.currentSnapshot?.sessionId
            host.rematchMatch()
            waited = 0
            while (waited < 30 && client.currentSnapshot?.sessionId == oldSession) {
                kotlinx.coroutines.delay(50)
                waited++
            }
            assertNotEquals("Rematch must assign a fresh sessionId", oldSession, client.currentSnapshot?.sessionId)
            assertEquals(1, client.currentSnapshot?.rematchCount)
            assertFalse(client.currentSnapshot?.matchOver == true)
        } finally {
            client.release()
            host.release()
        }
    }
}
