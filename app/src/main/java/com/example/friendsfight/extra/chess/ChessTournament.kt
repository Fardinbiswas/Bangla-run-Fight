package com.example.friendsfight.extra.chess

data class TournamentPlayer(
    val id: Int,
    val name: String,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0
) {
    val points: Double get() = wins + draws * 0.5
    val played: Int get() = wins + draws + losses
}

data class TournamentMatch(
    val index: Int,
    val whiteId: Int,
    val blackId: Int,
    val result: String = "" // "", "WHITE", "BLACK", "DRAW"
)

/**
 * 4-Player Round-Robin Chess Tournament Manager (6 standard 2-player matches).
 * Keeps standard 2-player chess rules intact instead of forcing 4 players on 1 board.
 */
class ChessTournamentState(
    val players: List<TournamentPlayer>,
    val matches: List<TournamentMatch>,
    val currentMatchIndex: Int
) {
    val isComplete: Boolean get() = currentMatchIndex >= matches.size
    val currentMatch: TournamentMatch? get() = matches.getOrNull(currentMatchIndex)

    fun standings(): List<TournamentPlayer> =
        players.sortedWith(compareByDescending<TournamentPlayer> { it.points }.thenByDescending { it.wins }.thenBy { it.name })

    fun playerName(id: Int): String = players.firstOrNull { it.id == id }?.name ?: "P${id + 1}"

    fun recordResult(result: String): ChessTournamentState {
        val m = currentMatch ?: return this
        val nextMatches = matches.toMutableList()
        nextMatches[currentMatchIndex] = m.copy(result = result)
        val nextPlayers = players.map { p ->
            when {
                result == "WHITE" && p.id == m.whiteId -> p.copy(wins = p.wins + 1)
                result == "BLACK" && p.id == m.whiteId -> p.copy(losses = p.losses + 1)
                result == "BLACK" && p.id == m.blackId -> p.copy(wins = p.wins + 1)
                result == "WHITE" && p.id == m.blackId -> p.copy(losses = p.losses + 1)
                result == "DRAW" && (p.id == m.whiteId || p.id == m.blackId) -> p.copy(draws = p.draws + 1)
                else -> p
            }
        }
        return ChessTournamentState(nextPlayers, nextMatches, currentMatchIndex + 1)
    }

    companion object {
        fun createFourPlayer(names: List<String>): ChessTournamentState {
            val clean = List(4) { i -> names.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Player ${i + 1}" }
            val ps = clean.mapIndexed { i, n -> TournamentPlayer(i, n) }
            // Balanced 6-game round robin: each player plays White/Black fairly across all opponents
            val pairings = listOf(0 to 1, 2 to 3, 0 to 2, 3 to 1, 3 to 0, 1 to 2)
            val ms = pairings.mapIndexed { idx, (w, b) -> TournamentMatch(idx, w, b) }
            return ChessTournamentState(ps, ms, 0)
        }
    }
}
