package com.example.friendsfight.extra.chess

import kotlin.random.Random

enum class ChessAiDifficulty(val label: String, val depth: Int) {
    EASY("Easy", 1),
    MEDIUM("Medium", 2),
    HARD("Hard", 3)
}

/**
 * Pure Kotlin alpha-beta chess AI with piece-square positional tables.
 * Fast enough to respond crisply on mobile background coroutines without blocking UI.
 */
object ChessAi {
    private val PAWN_PST = intArrayOf(
         0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
         5,  5, 10, 25, 25, 10,  5,  5,
         0,  0,  0, 20, 20,  0,  0,  0,
         5, -5,-10,  0,  0,-10, -5,  5,
         5, 10, 10,-20,-20, 10, 10,  5,
         0,  0,  0,  0,  0,  0,  0,  0
    )
    private val KNIGHT_PST = intArrayOf(
       -50,-40,-30,-30,-30,-30,-40,-50,
       -40,-20,  0,  0,  0,  0,-20,-40,
       -30,  0, 10, 15, 15, 10,  0,-30,
       -30,  5, 15, 20, 20, 15,  5,-30,
       -30,  0, 15, 20, 20, 15,  0,-30,
       -30,  5, 10, 15, 15, 10,  5,-30,
       -40,-20,  0,  5,  5,  0,-20,-40,
       -50,-40,-30,-30,-30,-30,-40,-50
    )
    private val BISHOP_PST = intArrayOf(
       -20,-10,-10,-10,-10,-10,-10,-20,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -10,  0,  5, 10, 10,  5,  0,-10,
       -10,  5,  5, 10, 10,  5,  5,-10,
       -10,  0, 10, 10, 10, 10,  0,-10,
       -10, 10, 10, 10, 10, 10, 10,-10,
       -10,  5,  0,  0,  0,  0,  5,-10,
       -20,-10,-10,-10,-10,-10,-10,-20
    )
    private val CENTER_KING_END = intArrayOf(
       -20,-10,-10,-10,-10,-10,-10,-20,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -10,  0, 10, 15, 15, 10,  0,-10,
       -10,  0, 15, 20, 20, 15,  0,-10,
       -10,  0, 15, 20, 20, 15,  0,-10,
       -10,  0, 10, 15, 15, 10,  0,-10,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -20,-10,-10,-10,-10,-10,-10,-20
    )

    fun chooseMove(pos: ChessPosition, difficulty: ChessAiDifficulty, rng: Random = Random.Default): ChessMove? {
        val legal = pos.generateLegalMoves()
        if (legal.isEmpty()) return null
        if (difficulty == ChessAiDifficulty.EASY) {
            val captures = legal.filter { pos.board[it.to] != null || it.isEnPassant }
            return if (captures.isNotEmpty() && rng.nextFloat() < 0.6f) {
                captures.random(rng)
            } else {
                legal.random(rng)
            }
        }

        val maximizing = pos.sideToMove == ChessColor.WHITE
        val ordered = legal.sortedByDescending { moveScoreHint(pos, it) }
        var bestMove = ordered.first()
        var bestScore = if (maximizing) Int.MIN_VALUE / 2 else Int.MAX_VALUE / 2
        val noise = if (difficulty == ChessAiDifficulty.MEDIUM) 16 else 4

        for (m in ordered) {
            val next = pos.applyMoveUnchecked(m)
            val s = minimax(next, difficulty.depth - 1, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2, !maximizing) +
                rng.nextInt(-noise, noise + 1)
            if (maximizing && s > bestScore) {
                bestScore = s
                bestMove = m
            } else if (!maximizing && s < bestScore) {
                bestScore = s
                bestMove = m
            }
        }
        return bestMove
    }

    private fun moveScoreHint(pos: ChessPosition, m: ChessMove): Int {
        val cap = pos.board[m.to]?.type?.value ?: 0
        val promo = m.promotion?.value ?: 0
        return cap * 2 + promo
    }

    private fun minimax(pos: ChessPosition, depth: Int, alphaInit: Int, betaInit: Int, maximizing: Boolean): Int {
        val legal = pos.generateLegalMoves()
        if (legal.isEmpty()) {
            return if (pos.isInCheck(pos.sideToMove)) {
                if (maximizing) -100_000 - depth else 100_000 + depth
            } else 0
        }
        if (depth <= 0 || pos.halfMoveClock >= 100 || pos.isInsufficientMaterial()) {
            return evaluate(pos)
        }
        var alpha = alphaInit
        var beta = betaInit
        val ordered = if (depth >= 2) legal.sortedByDescending { moveScoreHint(pos, it) } else legal
        if (maximizing) {
            var best = Int.MIN_VALUE / 2
            for (m in ordered) {
                val valS = minimax(pos.applyMoveUnchecked(m), depth - 1, alpha, beta, false)
                if (valS > best) best = valS
                if (best > alpha) alpha = best
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (m in ordered) {
                val valS = minimax(pos.applyMoveUnchecked(m), depth - 1, alpha, beta, true)
                if (valS < best) best = valS
                if (best < beta) beta = best
                if (beta <= alpha) break
            }
            return best
        }
    }

    fun evaluate(pos: ChessPosition): Int {
        var score = 0
        for (sq in 0 until 64) {
            val p = pos.board[sq] ?: continue
            val pstSq = if (p.color == ChessColor.WHITE) sq else (7 - sq / 8) * 8 + (sq % 8)
            val pst = when (p.type) {
                PieceType.PAWN -> PAWN_PST[pstSq]
                PieceType.KNIGHT -> KNIGHT_PST[pstSq]
                PieceType.BISHOP -> BISHOP_PST[pstSq]
                PieceType.KING -> CENTER_KING_END[pstSq] / 2
                else -> 0
            }
            val v = p.type.value + pst
            score += if (p.color == ChessColor.WHITE) v else -v
        }
        return score
    }
}
