package com.example.friendsfight

import com.example.friendsfight.extra.ExtraGameKind
import com.example.friendsfight.extra.ExtraGameLanManager
import com.example.friendsfight.extra.bounce.*
import com.example.friendsfight.extra.chess.*
import com.example.friendsfight.extra.ludo.*
import com.example.friendsfight.game.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random

class ExtraGamesAndVehicleUpgradeTest {

    // === PART 1: TRAIN 4 CARRIAGES & PATH FOLLOWER ===
    @Test
    fun testTrainHasFourCoupledCarriagesFollowingCurvedPath() {
        assertEquals(4, VehicleScaleConfig.TRAIN_CARRIAGE_COUNT)
        assertEquals(
            VehicleScaleConfig.RAIL_TOP_Y + VehicleScaleConfig.TRAIN_WHEEL_RADIUS,
            VehicleScaleConfig.TRAIN_WHEEL_CENTER_Y,
            0.001f
        )
        assertEquals(0.68f, VehicleScaleConfig.RAIL_HALF_GAUGE, 0.001f)

        val buf = TrainFollowBuffer()
        buf.reset(0f, 0f)
        // Locomotive travels forward 30m while smoothly curving from lane x=0 to x=2.4m
        for (i in 1..60) {
            val d = i * 0.5f
            val x = if (d < 10f) 0f else if (d < 20f) ((d - 10f) / 10f) * 2.4f else 2.4f
            buf.record(d, x)
        }
        val (frontCoachX, _) = buf.sample(30f, 2.0f, 2.4f)   // 2m behind loco -> already at right lane
        val (midCoachX, midYaw) = buf.sample(30f, 15.0f, 2.4f) // 15m behind -> mid curve!
        val (tailCoachX, _) = buf.sample(30f, 24.0f, 2.4f)   // 24m behind -> still on left lane!
        assertEquals(2.4f, frontCoachX, 0.05f)
        assertTrue("Mid coach should be halfway across curve: $midCoachX", midCoachX in 0.8f..1.6f)
        assertTrue("Mid coach yaw should tilt along curve: $midYaw", midYaw > 1f)
        assertEquals(0f, tailCoachX, 0.05f)
    }

    // === PART 2: BUS SMASH PHYSICS ===
    @Test
    fun testBusSmashMassBasedImpulseAndRoadsideContainment() {
        assertTrue(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.CNG))
        assertTrue(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.RICKSHAW))
        assertTrue(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.CAR))
        assertTrue(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.MOTORCYCLE))
        assertTrue(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.BICYCLE))
        assertFalse(BusSmashPhysics.isSmashableSmallVehicle(ObstacleType.TRUCK))

        val motoHit = BusSmashPhysics.launchFromBus(ObstacleType.MOTORCYCLE, 0f, 0.3f, 0.86f, 60f, 0)
        val carHit = BusSmashPhysics.launchFromBus(ObstacleType.CAR, 0f, 0.3f, 0.86f, 60f, 0)
        assertTrue("Lighter motorcycle must launch faster than car", abs(motoHit.vx) > abs(carHit.vx))
        assertTrue("Hit vehicle must pop upward", motoHit.vy > 3f)
        assertTrue("Vehicle pushed right of bus center", motoHit.vx > 0f)

        var sv = motoHit
        repeat(120) { sv = BusSmashPhysics.step(sv, 0.016f, 0.005f) }
        assertTrue("Smashed vehicle must stay contained within roadside wall", abs(sv.x) <= BusSmashPhysics.ROADSIDE_WALL_X + 0.01f)
        assertTrue("Smashed vehicle must settle on or above ground", sv.y >= 0f)
    }

    // === PART 3: SMART BRAKE WARNING THRESHOLDS ===
    @Test
    fun testSmartBrakeThresholdsSanity() {
        assertTrue(VehicleScaleConfig.STOP_WARNING_LEAD_METERS > VehicleScaleConfig.STOP_ZONE_BEFORE_METERS)
        assertTrue(VehicleScaleConfig.STOP_ZONE_BEFORE_METERS > 0f)
        assertTrue(VehicleScaleConfig.STOP_OVERSHOOT_METERS > 0f)
        assertTrue(VehicleScaleConfig.STOP_MAX_SPEED_KMH in 5f..20f)
    }

    // === PART 5: CHESS RULES, AI & 4-PLAYER TOURNAMENT ===
    @Test
    fun testChessRulesOpeningCastlingEnPassantPromotionMateAndStalemate() {
        val start = ChessPosition.standardStart()
        assertEquals(20, start.generateLegalMoves().size)
        assertEquals(ChessPosition.STARTING_FEN, start.toFen())

        // Scholar's Mate
        var p = start
        p = p.tryMakeMove(52, 36)!!.first // e2-e4
        p = p.tryMakeMove(12, 28)!!.first // e7-e5
        p = p.tryMakeMove(59, 31)!!.first // Qd1-h5
        p = p.tryMakeMove(1, 18)!!.first  // Nb8-c6
        p = p.tryMakeMove(61, 34)!!.first // Bf1-c4
        p = p.tryMakeMove(6, 21)!!.first  // Ng8-f6
        val (matePos, san) = p.tryMakeMove(31, 13)!! // Qxf7#
        assertEquals(ChessGameStatus.CHECKMATE, matePos.status())
        assertTrue("SAN should end with #", san.endsWith("#"))

        // Illegal move leaving king in check rejected
        assertNull(matePos.tryMakeMove(12, 20))

        // Castling kingside + queenside available when unblocked & unattacked
        val castlePos = ChessPosition.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")!!
        val castleMoves = castlePos.legalMovesFrom(60)
        assertTrue(castleMoves.any { it.isCastleKingSide && it.to == 62 })
        assertTrue(castleMoves.any { it.isCastleQueenSide && it.to == 58 })
        val afterCastle = castlePos.tryMakeMove(60, 62)!!.first
        assertEquals(PieceType.KING, afterCastle.board[62]?.type)
        assertEquals(PieceType.ROOK, afterCastle.board[61]?.type)

        // En passant
        val epPos = ChessPosition.fromFen("rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2")!!
        val epMove = epPos.tryMakeMove(28, 19) // e5xd6 e.p.
        assertNotNull(epMove)
        assertNull("Captured pawn must be removed in en passant", epMove!!.first.board[27])

        // Pawn promotion
        val promoPos = ChessPosition.fromFen("7k/4P3/8/8/8/8/8/4K3 w - - 0 1")!!
        val (promoted, pSan) = promoPos.tryMakeMove(12, 4, PieceType.QUEEN)!!
        assertEquals(PieceType.QUEEN, promoted.board[4]?.type)
        assertTrue(pSan.contains("=Q"))

        // Stalemate
        val stale = ChessPosition.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")!!
        assertEquals(ChessGameStatus.STALEMATE, stale.status())

        // AI finds mate-in-1!
        val aiBest = ChessAi.chooseMove(p, ChessAiDifficulty.MEDIUM, Random(42))
        assertNotNull(aiBest)
        assertEquals(31, aiBest!!.from)
        assertEquals(13, aiBest.to)

        // 4-Player Round-Robin Tournament
        var tourney = ChessTournamentState.createFourPlayer(listOf("Fardin", "Riya", "Joy", "Nakib"))
        assertEquals(6, tourney.matches.size)
        tourney = tourney.recordResult("WHITE")
        tourney = tourney.recordResult("DRAW")
        assertEquals("Fardin", tourney.standings().first().name)
        assertEquals(1.0, tourney.standings().first().points, 0.001)
    }

    // === PART 6: LUDO RULES, CAPTURES, SAFE SQUARES, WIN & SERIALIZATION ===
    @Test
    fun testLudoRulesCaptureSafeSquaresExactFinishAndCodec() {
        assertEquals(52, LudoBoardGeometry.OUTER_RING.size)
        assertEquals(52, LudoBoardGeometry.OUTER_RING.toSet().size) // all unique!

        var game = LudoState.createGame(2, fillWithAi = false, listOf("Fardin", "Riya"))
        // Cannot exit yard on 3
        game = game.rollDice(forcedRoll = 3)
        assertFalse(game.awaitingMove)
        assertEquals(2, game.currentTurnSeat) // switched to Yellow opposite seat

        // Roll 6 exits yard & grants bonus roll
        game = game.rollDice(forcedRoll = 6)
        assertTrue(game.awaitingMove)
        game = game.moveToken(0)
        assertEquals(0, game.seats[2].tokens[0])
        assertEquals(2, game.currentTurnSeat) // bonus turn on 6!

        // Three consecutive 6s forfeit turn
        game = game.rollDice(forcedRoll = 6)
        game = game.moveToken(1)
        game = game.rollDice(forcedRoll = 6)
        assertEquals(0, game.currentTurnSeat) // forfeited to Red after 3rd six!

        // Capture opponent on non-safe ring square (Red at step 2 = ring 2, Yellow at step 28 = ring 2)
        val capSetup = LudoState(
            seats = listOf(
                LudoPlayerSeat(LudoColor.RED, "Fardin", true, false, listOf(1, -1, -1, -1)),
                LudoPlayerSeat(LudoColor.GREEN, "G", false, false),
                LudoPlayerSeat(LudoColor.YELLOW, "Riya", true, false, listOf(28, -1, -1, -1)), // ring 2 (unsafe!)
                LudoPlayerSeat(LudoColor.BLUE, "B", false, false)
            ),
            currentTurnSeat = 0
        )
        val afterCap = capSetup.rollDice(forcedRoll = 1).moveToken(0)
        assertEquals(-1, afterCap.seats[2].tokens[0]) // captured & sent home!
        assertEquals(1, afterCap.seats[0].captures)
        assertEquals(0, afterCap.currentTurnSeat) // bonus turn on capture!

        // Exact roll win
        val winSetup = capSetup.copy(
            seats = listOf(
                LudoPlayerSeat(LudoColor.RED, "Fardin", true, false, listOf(56, 56, 56, 54)),
                LudoPlayerSeat(LudoColor.GREEN, "G", false, false),
                LudoPlayerSeat(LudoColor.YELLOW, "Riya", true, false, listOf(10, -1, -1, -1)),
                LudoPlayerSeat(LudoColor.BLUE, "B", false, false)
            ),
            currentTurnSeat = 0
        )
        val overshoot = winSetup.rollDice(forcedRoll = 5)
        assertFalse(overshoot.awaitingMove) // cannot overshoot 56!
        val won = winSetup.rollDice(forcedRoll = 2).moveToken(3)
        assertTrue(won.matchOver)
        assertEquals(LudoColor.RED, won.finishers.first())

        // Encode/decode roundtrip
        val decoded = LudoState.decode(won.encode())
        assertNotNull(decoded)
        assertTrue(decoded!!.matchOver)
        assertEquals(LudoColor.RED, decoded.finishers.first())
    }

    // === PART 7: REAL HOST-AUTHORITATIVE TCP LOOPBACK SYNC, DEDUP & RECONNECT ===
    @Test
    fun testExtraGameLanChessSyncDuplicateRejectAndReconnect() {
        val port = 45491
        val host = ExtraGameLanManager(tcpPort = port, discoveryPort = 45492)
        val client = ExtraGameLanManager(tcpPort = port, discoveryPort = 45492)
        try {
            val initPayload = ChessPosition.STARTING_FEN + "~"
            host.hostActionValidator = validator@{ _, seat, action ->
                val raw = host.roomState?.gamePayload ?: return@validator null
                val fen = raw.substringBefore('~')
                val pos = ChessPosition.fromFen(fen) ?: return@validator null
                val expected = if (seat == 0) ChessColor.WHITE else if (seat == 1) ChessColor.BLACK else return@validator null
                if (pos.sideToMove != expected) return@validator null
                val m = ChessMove.fromUci(action) ?: return@validator null
                val (next, san) = pos.tryMakeMove(m.from, m.to, m.promotion) ?: return@validator null
                (next.toFen() + "~" + san) to ""
            }
            assertTrue(host.hostRoom("Fardin", ExtraGameKind.CHESS, initPayload, bindHost = "127.0.0.1"))

            val joinedLatch = CountDownLatch(1)
            val moveSyncLatch = CountDownLatch(1)
            val blackSyncLatch = CountDownLatch(1)
            client.onStateUpdated = { st ->
                if (!st.matchStarted && st.players.size >= 2) joinedLatch.countDown()
                if (st.matchStarted && st.gamePayload.contains("e4")) moveSyncLatch.countDown()
                if (st.matchStarted && st.gamePayload.contains("e5")) blackSyncLatch.countDown()
            }

            val savedToken = "tok-riya-test"
            client.connectToHost("127.0.0.1", "Riya", portOverride = port, reconnectTokenOverride = savedToken)
            assertTrue("Client should join host", joinedLatch.await(5, TimeUnit.SECONDS))
            assertEquals(1, client.localSeat)

            host.startHostMatch(initPayload)
            // Valid White move e2e4 with explicit actionId
            assertTrue(host.submitLocalAction("e2e4", explicitActionId = "act-1"))
            assertTrue("Client should receive synchronized e4 move", moveSyncLatch.await(5, TimeUnit.SECONDS))

            // Duplicate actionId must be rejected!
            assertFalse(host.submitLocalAction("e7e5", explicitActionId = "act-1"))
            assertEquals(1, host.rejectedDuplicateCount)

            // Valid Black reply e7e5 from client
            client.submitLocalAction("e7e5", explicitActionId = "act-2")
            assertTrue("Black reply e5 should sync back", blackSyncLatch.await(5, TimeUnit.SECONDS))

            // Simulate disconnect & reconnect reclaiming exact seat 1!
            client.stopAll()
            val reclaimLatch = CountDownLatch(1)
            val client2 = ExtraGameLanManager(tcpPort = port, discoveryPort = 45492)
            client2.onStateUpdated = { st ->
                if (st.matchStarted && st.gamePayload.contains("e5")) reclaimLatch.countDown()
            }
            client2.connectToHost("127.0.0.1", "Riya", portOverride = port, reconnectTokenOverride = savedToken)
            assertTrue("Reconnected client must reclaim state", reclaimLatch.await(5, TimeUnit.SECONDS))
            assertEquals("Reconnected token must keep exact seat 1", 1, client2.localSeat)
            client2.release()
        } finally {
            client.release()
            host.release()
        }
    }

    // === PART 8: CLASSIC NOKIA BOUNCE PHYSICS & ALL 36 EXTENDED LEVELS ===
    @Test
    fun testBounceAll36LevelsAndCorePlatformerMechanics() {
        assertEquals(36, BounceLevels.ALL_LEVELS.size)
        assertEquals(36, BounceLevels.ALL_LEVELS.map { it.number }.toSet().size)
        assertEquals(7, BounceWorld.entries.size)
        for (w in BounceWorld.entries) {
            val expectedCount = if (w == BounceWorld.GRAND_MARATHON) 6 else 5
            assertEquals("Expected $expectedCount levels in ${w.title}", expectedCount, BounceLevels.levelsInWorld(w).size)
        }

        // Verify every single one of the 36 levels has a safe spawn (no instant death!), valid exit & longer play distance!
        for (lvl in BounceLevels.ALL_LEVELS) {
            val eng = BounceGameEngine(lvl)
            repeat(60) { eng.step(1f / 60f) } // 1 second idle
            assertFalse("Level ${lvl.number} must not kill idle player on spawn!", eng.gameOver)
            assertEquals("Level ${lvl.number} spawn deaths", 0, eng.deaths)
            assertTrue("Level ${lvl.number} must have rings", lvl.rings.isNotEmpty())
            assertTrue("Level ${lvl.number} exit inside world", lvl.exitX in 0f..lvl.worldWidth)
            val minWidth = if (lvl.world == BounceWorld.GRAND_MARATHON) 140f else 75f
            assertTrue("Level ${lvl.number} width (${lvl.worldWidth}) must exceed $minWidth", lvl.worldWidth >= minWidth)
        }

        // Test key->gate unlock (Level 6 has key 1 -> gate 1) and switch->gate unlock (Level 7 has switch 1 -> gate 1)
        val lvlKey = BounceLevels.getLevel(6)
        val caveKey = BounceGameEngine(lvlKey)
        val k = lvlKey.keys.first()
        caveKey.ballX = k.x; caveKey.ballY = k.y
        caveKey.step(1f / 60f)
        assertTrue("Key should unlock matching gate", k.gateId in caveKey.openGateIds)

        val lvlSwitch = BounceLevels.getLevel(7)
        val caveSwitch = BounceGameEngine(lvlSwitch)
        val sw = lvlSwitch.switches.first()
        caveSwitch.ballX = sw.x; caveSwitch.ballY = sw.y + BounceGameEngine.BALL_RADIUS
        caveSwitch.step(1f / 60f)
        assertTrue("Switch should unlock matching gate", sw.gateId in caveSwitch.openGateIds)

        // Shield protects from spike, brief grace window prevents instant double-hit,
        // and invulnerability window prevents multi-life loss from one hit!
        val g1 = BounceGameEngine(BounceLevels.getLevel(1))
        g1.activateAbility(BounceAbility.SHIELD)
        g1.damageBall()
        assertEquals("Shield must absorb hit without death", 0, g1.deaths)
        assertFalse(g1.shieldActive)
        // Advance past the 0.85s shield-break invulnerability window
        repeat(60) { g1.step(1f / 60f) }
        g1.damageBall()
        assertEquals(1, g1.deaths)
        g1.damageBall() // ignored during 1.45s respawn invulnTimer!
        assertEquals("Second hit during invulnTimer must NOT deduct an extra life!", 1, g1.deaths)

        // Jump + double-jump + exit unlock
        g1.resetFullLevel()
        repeat(35) { g1.step(1f / 60f) } // settle grounded at 60 FPS (step clamps dt to 0.035s max)
        assertTrue("Ball must settle grounded", g1.grounded)
        g1.activateAbility(BounceAbility.DOUBLE_JUMP)
        g1.triggerJumpPressed()
        val yAfterJump = g1.ballY
        repeat(5) { g1.step(1f / 60f) }
        assertTrue("Ball must jump upward", g1.ballY > yAfterJump)
        g1.releaseJump()
        g1.triggerJumpPressed() // mid-air double jump!
        assertFalse(g1.doubleJumpReady)

        // Complete level only when all required rings are collected
        g1.level.rings.filter { !it.isSecret }.forEach { r -> g1.collectedRingIds.add(r.id) }
        assertTrue(g1.exitUnlocked)
        g1.ballX = g1.level.exitX; g1.ballY = g1.level.exitY
        g1.step(1f / 60f)
        assertNotNull("Level must complete at unlocked exit", g1.levelComplete)
        assertTrue(g1.levelComplete!!.stars in 1..3)

        // Ice world lower friction glides further than Green Hills
        val ice = BounceGameEngine(BounceLevels.getLevel(16))
        val hill = BounceGameEngine(BounceLevels.getLevel(1))
        ice.grounded = true; ice.vx = 6f; hill.grounded = true; hill.vx = 6f
        repeat(30) { ice.step(1f / 60f); hill.step(1f / 60f) }
        assertTrue("Ice world must keep more momentum than grass", ice.vx > hill.vx)
    }
}
