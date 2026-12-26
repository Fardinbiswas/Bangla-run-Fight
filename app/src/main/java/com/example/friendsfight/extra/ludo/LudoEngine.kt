package com.example.friendsfight.extra.ludo

import kotlin.random.Random

enum class LudoColor(val label: String, val startRingIndex: Int, val colorHex: Long) {
    RED("RED", 0, 0xFFE53935),
    GREEN("GREEN", 13, 0xFF43A047),
    YELLOW("YELLOW", 26, 0xFFFDD835),
    BLUE("BLUE", 39, 0xFF1E88E5)
}

/**
 * Exact 15x15 classic Ludo grid coordinates for all 52 outer-ring cells,
 * 4 colored home columns, 4 yards, and 8 star/start safe squares.
 */
object LudoBoardGeometry {
    val OUTER_RING: List<Pair<Int, Int>> = listOf(
        // 0..4 (Red arm right)
        6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5,
        // 5..10 (Top arm up left)
        5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
        // 11 (Top center)
        0 to 7,
        // 12..17 (Top arm down right; Green start = 13)
        0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8,
        // 18..23 (Right arm right top)
        6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
        // 24 (Right center)
        7 to 14,
        // 25..30 (Right arm left bottom; Yellow start = 26)
        8 to 14, 8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9,
        // 31..36 (Bottom arm down right)
        9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
        // 37 (Bottom center)
        14 to 7,
        // 38..43 (Bottom arm up left; Blue start = 39)
        14 to 6, 13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6,
        // 44..49 (Left arm left bottom)
        8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
        // 50 (Left center) & 51 (corner into Red start)
        7 to 0, 6 to 0
    )

    val SAFE_RING_INDICES: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    fun homeColumnCoord(color: LudoColor, homeOffset: Int): Pair<Float, Float> {
        // homeOffset 0..4 = 5 colored stretch tiles, 5 = finished center triangle
        return when (color) {
            LudoColor.RED -> if (homeOffset >= 5) 7.0f to 6.2f else 7.0f to (1f + homeOffset)
            LudoColor.GREEN -> if (homeOffset >= 5) 6.2f to 7.0f else (1f + homeOffset) to 7.0f
            LudoColor.YELLOW -> if (homeOffset >= 5) 7.0f to 7.8f else 7.0f to (13f - homeOffset)
            LudoColor.BLUE -> if (homeOffset >= 5) 7.8f to 7.0f else (13f - homeOffset) to 7.0f
        }
    }

    fun yardTokenCoord(color: LudoColor, tokenIndex: Int): Pair<Float, Float> {
        val (baseR, baseC) = when (color) {
            LudoColor.RED -> 1.5f to 1.5f
            LudoColor.GREEN -> 1.5f to 10.5f
            LudoColor.YELLOW -> 10.5f to 10.5f
            LudoColor.BLUE -> 10.5f to 1.5f
        }
        val dr = if (tokenIndex < 2) 0f else 2f
        val dc = if (tokenIndex % 2 == 0) 0f else 2f
        return (baseR + dr) to (baseC + dc)
    }

    /**
     * Converts token progress (-1 = yard, 0..50 = outer ring, 51..55 = home stretch, 56 = finished)
     * to (row, col) center coordinate on the 15x15 grid.
     */
    fun tokenGridCoord(color: LudoColor, tokenIndex: Int, step: Int): Pair<Float, Float> {
        return when {
            step < 0 -> yardTokenCoord(color, tokenIndex)
            step in 0..50 -> {
                val ringIdx = (color.startRingIndex + step) % 52
                val (r, c) = OUTER_RING[ringIdx]
                r.toFloat() to c.toFloat()
            }
            else -> homeColumnCoord(color, (step - 51).coerceIn(0, 5))
        }
    }
}

data class LudoPlayerSeat(
    val color: LudoColor,
    val name: String,
    val isActive: Boolean = true,
    val isAi: Boolean = false,
    val tokens: List<Int> = listOf(-1, -1, -1, -1), // -1 yard, 0..50 ring, 51..55 home lane, 56 finished
    val captures: Int = 0
) {
    val finishedCount: Int get() = tokens.count { it == 56 }
    val hasWon: Boolean get() = finishedCount == 4
}

/**
 * Pure Kotlin complete Ludo rules engine (immutable state for clean Compose UI, AI & LAN sync).
 * Rules:
 * - Roll 6 to bring a token out of yard onto its colored start square
 * - Safe squares (4 starts + 4 stars) protect tokens from capture
 * - Landing on an opponent on a non-safe ring square captures it (sends to -1) and grants extra turn
 * - Exact roll required to finish a token at step 56; reaching home grants extra turn
 * - Rolling three 6s in a row forfeits the turn
 */
data class LudoState(
    val seats: List<LudoPlayerSeat>,
    val currentTurnSeat: Int = 0,
    val diceValue: Int = 0,
    val awaitingMove: Boolean = false,
    val consecutiveSixes: Int = 0,
    val finishers: List<LudoColor> = emptyList(),
    val lastEventText: String = "Roll the dice to begin!",
    val matchOver: Boolean = false
) {
    val currentSeat: LudoPlayerSeat get() = seats[currentTurnSeat]

    fun legalTokensForCurrentDice(): List<Int> {
        if (!awaitingMove || diceValue !in 1..6) return emptyList()
        val seat = currentSeat
        return seat.tokens.indices.filter { idx ->
            val st = seat.tokens[idx]
            when {
                st == 56 -> false
                st == -1 -> diceValue == 6
                else -> st + diceValue <= 56
            }
        }
    }

    fun rollDice(forcedRoll: Int? = null, rng: Random = Random.Default): LudoState {
        if (matchOver || awaitingMove) return this
        val roll = (forcedRoll ?: rng.nextInt(1, 7)).coerceIn(1, 6)
        val newSixes = if (roll == 6) consecutiveSixes + 1 else 0
        if (newSixes >= 3) {
            return advanceToNextSeat(
                base = copy(diceValue = roll, awaitingMove = false, consecutiveSixes = 0),
                event = "${currentSeat.name} rolled three 6s — turn forfeited!"
            )
        }
        val withRoll = copy(diceValue = roll, awaitingMove = true, consecutiveSixes = newSixes)
        val legal = withRoll.legalTokensForCurrentDice()
        if (legal.isEmpty()) {
            return if (roll == 6) {
                copy(diceValue = roll, awaitingMove = false, consecutiveSixes = newSixes, lastEventText = "${currentSeat.name} rolled 6 but has no move — roll again!")
            } else {
                advanceToNextSeat(
                    base = copy(diceValue = roll, awaitingMove = false, consecutiveSixes = 0),
                    event = "${currentSeat.name} rolled $roll — no legal move."
                )
            }
        }
        return withRoll.copy(lastEventText = "${currentSeat.name} rolled $roll! Select a highlighted token.")
    }

    fun moveToken(tokenIndex: Int): LudoState {
        if (matchOver || !awaitingMove || tokenIndex !in 0..3) return this
        val legal = legalTokensForCurrentDice()
        if (tokenIndex !in legal) return this

        val seat = currentSeat
        val curStep = seat.tokens[tokenIndex]
        val nextStep = if (curStep == -1) 0 else curStep + diceValue
        val updatedSeats = seats.toMutableList()
        val updatedTokens = seat.tokens.toMutableList()
        updatedTokens[tokenIndex] = nextStep

        var captured = false
        var event = "${seat.name} moved token ${tokenIndex + 1}"
        var capturesAdded = 0

        if (nextStep in 0..50) {
            val targetRing = (seat.color.startRingIndex + nextStep) % 52
            if (targetRing !in LudoBoardGeometry.SAFE_RING_INDICES) {
                for (i in updatedSeats.indices) {
                    if (i == currentTurnSeat || !updatedSeats[i].isActive) continue
                    val opp = updatedSeats[i]
                    val oppTokens = opp.tokens.toMutableList()
                    var oppHit = false
                    for (t in oppTokens.indices) {
                        val ost = oppTokens[t]
                        if (ost in 0..50 && (opp.color.startRingIndex + ost) % 52 == targetRing) {
                            oppTokens[t] = -1
                            oppHit = true
                            captured = true
                            capturesAdded++
                            event = "${seat.name} captured ${opp.name}!"
                        }
                    }
                    if (oppHit) updatedSeats[i] = opp.copy(tokens = oppTokens)
                }
            }
        }

        val reachedHome = nextStep == 56
        if (reachedHome) event = "${seat.name} got a token HOME!"
        if (curStep == -1) event = "${seat.name} brought a token out!"

        val newSeat = seat.copy(tokens = updatedTokens, captures = seat.captures + capturesAdded)
        updatedSeats[currentTurnSeat] = newSeat

        val nextFinishers = if (newSeat.hasWon && newSeat.color !in finishers) finishers + newSeat.color else finishers
        val activeNotWon = updatedSeats.count { it.isActive && !it.hasWon }
        val activeTotal = updatedSeats.count { it.isActive }
        val isOver = (activeTotal <= 1 && activeNotWon == 0) || (activeTotal >= 2 && activeNotWon <= 1)
        val finalFinishers = if (isOver) {
            val remaining = updatedSeats.filter { it.isActive && it.color !in nextFinishers }.map { it.color }
            nextFinishers + remaining
        } else nextFinishers

        if (isOver) {
            val champ = updatedSeats.firstOrNull { it.color == finalFinishers.firstOrNull() }?.name ?: seat.name
            return copy(
                seats = updatedSeats,
                awaitingMove = false,
                consecutiveSixes = 0,
                finishers = finalFinishers,
                matchOver = true,
                lastEventText = "$champ wins Ludo!"
            )
        }

        val grantsBonusTurn = !newSeat.hasWon && (diceValue == 6 || captured || reachedHome)
        val nextState = copy(
            seats = updatedSeats,
            awaitingMove = false,
            finishers = nextFinishers,
            lastEventText = if (grantsBonusTurn) "$event Bonus turn!" else event
        )
        return if (grantsBonusTurn) {
            nextState
        } else {
            advanceToNextSeat(nextState.copy(consecutiveSixes = 0), event)
        }
    }

    private fun advanceToNextSeat(base: LudoState, event: String): LudoState {
        var idx = base.currentTurnSeat
        repeat(base.seats.size) {
            idx = (idx + 1) % base.seats.size
            val candidate = base.seats[idx]
            if (candidate.isActive && !candidate.hasWon) {
                return base.copy(currentTurnSeat = idx, consecutiveSixes = 0, lastEventText = event)
            }
        }
        return base.copy(matchOver = true, lastEventText = event)
    }

    fun chooseAiMove(): Int? {
        val legal = legalTokensForCurrentDice()
        if (legal.isEmpty()) return null
        val seat = currentSeat
        return legal.maxByOrNull { idx ->
            val st = seat.tokens[idx]
            val target = if (st == -1) 0 else st + diceValue
            var score = target
            if (st == -1) score += 60
            if (target == 56) score += 200
            if (target in 0..50) {
                val ring = (seat.color.startRingIndex + target) % 52
                if (ring in LudoBoardGeometry.SAFE_RING_INDICES) score += 35
                else {
                    val canCapture = seats.any { opp ->
                        opp.color != seat.color && opp.isActive && opp.tokens.any { ost ->
                            ost in 0..50 && (opp.color.startRingIndex + ost) % 52 == ring
                        }
                    }
                    if (canCapture) score += 160
                }
            }
            score
        }
    }

    /** Compact deterministic serialization for Hotspot LAN sync. */
    fun encode(): String {
        val seatsStr = seats.joinToString(";") { s ->
            listOf(
                s.color.name,
                s.name.replace(",", " ").replace(";", " ").replace("~", " "),
                if (s.isActive) "1" else "0",
                if (s.isAi) "1" else "0",
                s.tokens.joinToString("."),
                s.captures.toString()
            ).joinToString(",")
        }
        val finStr = finishers.joinToString(".") { it.name }
        val cleanEvt = lastEventText.replace("~", " ")
        return listOf(
            seatsStr,
            currentTurnSeat.toString(),
            diceValue.toString(),
            if (awaitingMove) "1" else "0",
            consecutiveSixes.toString(),
            finStr,
            if (matchOver) "1" else "0",
            cleanEvt
        ).joinToString("~")
    }

    companion object {
        fun createGame(humanCount: Int, fillWithAi: Boolean, names: List<String> = emptyList()): LudoState {
            val activeCount = if (fillWithAi) 4 else humanCount.coerceIn(2, 4)
            val defaults = listOf("Player 1", "Player 2", "Player 3", "Player 4")
            val seats = LudoColor.entries.mapIndexed { idx, color ->
                val active = when {
                    fillWithAi -> true
                    activeCount == 2 -> idx == 0 || idx == 2 // opposite corners for balanced 2P
                    else -> idx < activeCount
                }
                val isAi = fillWithAi && idx >= humanCount
                val nm = if (isAi) "AI ${color.label}" else (names.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: defaults[idx])
                LudoPlayerSeat(color = color, name = nm, isActive = active, isAi = isAi)
            }
            val firstActive = seats.indexOfFirst { it.isActive }.coerceAtLeast(0)
            return LudoState(seats = seats, currentTurnSeat = firstActive)
        }

        fun decode(raw: String): LudoState? {
            return try {
                val p = raw.split('~')
                if (p.size < 8) return null
                val seats = p[0].split(';').map { entry ->
                    val f = entry.split(',')
                    LudoPlayerSeat(
                        color = LudoColor.valueOf(f[0]),
                        name = f[1],
                        isActive = f[2] == "1",
                        isAi = f[3] == "1",
                        tokens = f[4].split('.').map { it.toInt() },
                        captures = f[5].toInt()
                    )
                }
                if (seats.size != 4) return null
                val fins = if (p[5].isEmpty()) emptyList() else p[5].split('.').map { LudoColor.valueOf(it) }
                LudoState(
                    seats = seats,
                    currentTurnSeat = p[1].toInt(),
                    diceValue = p[2].toInt(),
                    awaitingMove = p[3] == "1",
                    consecutiveSixes = p[4].toInt(),
                    finishers = fins,
                    matchOver = p[6] == "1",
                    lastEventText = p[7]
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
