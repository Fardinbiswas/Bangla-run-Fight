package com.example.friendsfight.extra.chess

import kotlin.math.abs

enum class ChessColor {
    WHITE, BLACK;
    val opposite: ChessColor get() = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val fenChar: Char, val value: Int) {
    PAWN('p', 100),
    KNIGHT('n', 320),
    BISHOP('b', 330),
    ROOK('r', 500),
    QUEEN('q', 900),
    KING('k', 20000)
}

data class ChessPiece(val type: PieceType, val color: ChessColor) {
    val fenChar: Char get() = if (color == ChessColor.WHITE) type.fenChar.uppercaseChar() else type.fenChar
    val glyph: String
        get() = when (color) {
            ChessColor.WHITE -> when (type) {
                PieceType.KING -> "♔"; PieceType.QUEEN -> "♕"; PieceType.ROOK -> "♖"
                PieceType.BISHOP -> "♗"; PieceType.KNIGHT -> "♘"; PieceType.PAWN -> "♙"
            }
            ChessColor.BLACK -> when (type) {
                PieceType.KING -> "♚"; PieceType.QUEEN -> "♛"; PieceType.ROOK -> "♜"
                PieceType.BISHOP -> "♝"; PieceType.KNIGHT -> "♞"; PieceType.PAWN -> "♟"
            }
        }

    companion object {
        fun fromFen(c: Char): ChessPiece? {
            val color = if (c.isUpperCase()) ChessColor.WHITE else ChessColor.BLACK
            val type = when (c.lowercaseChar()) {
                'p' -> PieceType.PAWN; 'n' -> PieceType.KNIGHT; 'b' -> PieceType.BISHOP
                'r' -> PieceType.ROOK; 'q' -> PieceType.QUEEN; 'k' -> PieceType.KING
                else -> return null
            }
            return ChessPiece(type, color)
        }
    }
}

data class ChessMove(
    val from: Int, // 0..63 (row*8 + col; row 0 = rank 8 top, row 7 = rank 1 bottom)
    val to: Int,
    val promotion: PieceType? = null,
    val isCastleKingSide: Boolean = false,
    val isCastleQueenSide: Boolean = false,
    val isEnPassant: Boolean = false
) {
    fun toUci(): String {
        val f = "${('a' + (from % 8))}${8 - (from / 8)}"
        val t = "${('a' + (to % 8))}${8 - (to / 8)}"
        val p = promotion?.fenChar?.toString() ?: ""
        return "$f$t$p"
    }

    companion object {
        fun fromUci(s: String): ChessMove? {
            val clean = s.trim().lowercase()
            if (clean.length < 4) return null
            val fc = clean[0] - 'a'; val fr = 8 - (clean[1] - '0')
            val tc = clean[2] - 'a'; val tr = 8 - (clean[3] - '0')
            if (fc !in 0..7 || fr !in 0..7 || tc !in 0..7 || tr !in 0..7) return null
            val promo = if (clean.length >= 5) when (clean[4]) {
                'q' -> PieceType.QUEEN; 'r' -> PieceType.ROOK; 'b' -> PieceType.BISHOP; 'n' -> PieceType.KNIGHT
                else -> null
            } else null
            return ChessMove(fr * 8 + fc, tr * 8 + tc, promo)
        }
    }
}

enum class ChessGameStatus {
    PLAYING,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW_FIFTY_MOVE,
    DRAW_INSUFFICIENT
}

/**
 * Complete pure-Kotlin standard Chess engine (immutable state snapshots for clean UI, AI & LAN sync).
 * Square index = row * 8 + col, where row 0 = rank 8 (Black back rank) and row 7 = rank 1 (White back rank).
 */
data class ChessPosition(
    val board: List<ChessPiece?>,
    val sideToMove: ChessColor,
    val castleWhiteKing: Boolean = true,
    val castleWhiteQueen: Boolean = true,
    val castleBlackKing: Boolean = true,
    val castleBlackQueen: Boolean = true,
    val enPassantSq: Int = -1,
    val halfMoveClock: Int = 0,
    val fullMoveNumber: Int = 1,
    val lastMove: ChessMove? = null
) {
    fun at(row: Int, col: Int): ChessPiece? = if (row in 0..7 && col in 0..7) board[row * 8 + col] else null

    fun findKing(color: ChessColor): Int = board.indexOfFirst { it?.type == PieceType.KING && it.color == color }

    fun isSquareAttackedBy(sq: Int, attacker: ChessColor): Boolean {
        val r = sq / 8; val c = sq % 8
        // Pawns
        val pawnRow = if (attacker == ChessColor.WHITE) r + 1 else r - 1
        if (pawnRow in 0..7) {
            if (c - 1 >= 0 && board[pawnRow * 8 + c - 1] == ChessPiece(PieceType.PAWN, attacker)) return true
            if (c + 1 <= 7 && board[pawnRow * 8 + c + 1] == ChessPiece(PieceType.PAWN, attacker)) return true
        }
        // Knights
        for ((dr, dc) in KNIGHT_OFFSETS) {
            val nr = r + dr; val nc = c + dc
            if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == ChessPiece(PieceType.KNIGHT, attacker)) return true
        }
        // King
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val nr = r + dr; val nc = c + dc
            if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == ChessPiece(PieceType.KING, attacker)) return true
        }
        // Orthogonals (Rook / Queen)
        for ((dr, dc) in ROOK_DIRS) {
            var nr = r + dr; var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) return true
                    break
                }
                nr += dr; nc += dc
            }
        }
        // Diagonals (Bishop / Queen)
        for ((dr, dc) in BISHOP_DIRS) {
            var nr = r + dr; var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) return true
                    break
                }
                nr += dr; nc += dc
            }
        }
        return false
    }

    fun isInCheck(color: ChessColor = sideToMove): Boolean {
        val k = findKing(color)
        return k >= 0 && isSquareAttackedBy(k, color.opposite)
    }

    fun generateLegalMoves(): List<ChessMove> {
        val pseudo = generatePseudoLegalMoves(sideToMove)
        return pseudo.filter { m ->
            val next = applyMoveUnchecked(m)
            !next.isInCheck(sideToMove)
        }
    }

    fun legalMovesFrom(fromSq: Int): List<ChessMove> = generateLegalMoves().filter { it.from == fromSq }

    private fun generatePseudoLegalMoves(color: ChessColor): List<ChessMove> {
        val moves = ArrayList<ChessMove>(40)
        for (sq in 0 until 64) {
            val piece = board[sq] ?: continue
            if (piece.color != color) continue
            val r = sq / 8; val c = sq % 8
            when (piece.type) {
                PieceType.PAWN -> addPawnMoves(moves, sq, r, c, color)
                PieceType.KNIGHT -> for ((dr, dc) in KNIGHT_OFFSETS) {
                    val nr = r + dr; val nc = c + dc
                    if (nr in 0..7 && nc in 0..7) {
                        val dst = board[nr * 8 + nc]
                        if (dst == null || dst.color != color) moves.add(ChessMove(sq, nr * 8 + nc))
                    }
                }
                PieceType.BISHOP -> addSlidingMoves(moves, sq, r, c, color, BISHOP_DIRS)
                PieceType.ROOK -> addSlidingMoves(moves, sq, r, c, color, ROOK_DIRS)
                PieceType.QUEEN -> {
                    addSlidingMoves(moves, sq, r, c, color, BISHOP_DIRS)
                    addSlidingMoves(moves, sq, r, c, color, ROOK_DIRS)
                }
                PieceType.KING -> {
                    for (dr in -1..1) for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr; val nc = c + dc
                        if (nr in 0..7 && nc in 0..7) {
                            val dst = board[nr * 8 + nc]
                            if (dst == null || dst.color != color) moves.add(ChessMove(sq, nr * 8 + nc))
                        }
                    }
                    addCastlingMoves(moves, sq, color)
                }
            }
        }
        return moves
    }

    private fun addPawnMoves(out: MutableList<ChessMove>, sq: Int, r: Int, c: Int, color: ChessColor) {
        val dir = if (color == ChessColor.WHITE) -1 else 1
        val startRow = if (color == ChessColor.WHITE) 6 else 1
        val promoRow = if (color == ChessColor.WHITE) 0 else 7
        val oneR = r + dir
        if (oneR in 0..7 && board[oneR * 8 + c] == null) {
            if (oneR == promoRow) {
                for (pt in PROMOTION_TYPES) out.add(ChessMove(sq, oneR * 8 + c, pt))
            } else {
                out.add(ChessMove(sq, oneR * 8 + c))
                val twoR = r + dir * 2
                if (r == startRow && board[twoR * 8 + c] == null) {
                    out.add(ChessMove(sq, twoR * 8 + c))
                }
            }
        }
        for (dc in intArrayOf(-1, 1)) {
            val nc = c + dc
            if (oneR !in 0..7 || nc !in 0..7) continue
            val targetSq = oneR * 8 + nc
            val dst = board[targetSq]
            if (dst != null && dst.color != color) {
                if (oneR == promoRow) {
                    for (pt in PROMOTION_TYPES) out.add(ChessMove(sq, targetSq, pt))
                } else {
                    out.add(ChessMove(sq, targetSq))
                }
            } else if (targetSq == enPassantSq) {
                out.add(ChessMove(sq, targetSq, isEnPassant = true))
            }
        }
    }

    private fun addSlidingMoves(
        out: MutableList<ChessMove>,
        sq: Int, r: Int, c: Int,
        color: ChessColor,
        dirs: Array<IntArray>
    ) {
        for ((dr, dc) in dirs) {
            var nr = r + dr; var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val dstSq = nr * 8 + nc
                val dst = board[dstSq]
                if (dst == null) {
                    out.add(ChessMove(sq, dstSq))
                } else {
                    if (dst.color != color) out.add(ChessMove(sq, dstSq))
                    break
                }
                nr += dr; nc += dc
            }
        }
    }

    private fun addCastlingMoves(out: MutableList<ChessMove>, sq: Int, color: ChessColor) {
        val opp = color.opposite
        if (color == ChessColor.WHITE && sq == 60) {
            if (castleWhiteKing && board[61] == null && board[62] == null &&
                board[63] == ChessPiece(PieceType.ROOK, ChessColor.WHITE) &&
                !isSquareAttackedBy(60, opp) && !isSquareAttackedBy(61, opp) && !isSquareAttackedBy(62, opp)
            ) out.add(ChessMove(60, 62, isCastleKingSide = true))
            if (castleWhiteQueen && board[59] == null && board[58] == null && board[57] == null &&
                board[56] == ChessPiece(PieceType.ROOK, ChessColor.WHITE) &&
                !isSquareAttackedBy(60, opp) && !isSquareAttackedBy(59, opp) && !isSquareAttackedBy(58, opp)
            ) out.add(ChessMove(60, 58, isCastleQueenSide = true))
        } else if (color == ChessColor.BLACK && sq == 4) {
            if (castleBlackKing && board[5] == null && board[6] == null &&
                board[7] == ChessPiece(PieceType.ROOK, ChessColor.BLACK) &&
                !isSquareAttackedBy(4, opp) && !isSquareAttackedBy(5, opp) && !isSquareAttackedBy(6, opp)
            ) out.add(ChessMove(4, 6, isCastleKingSide = true))
            if (castleBlackQueen && board[3] == null && board[2] == null && board[1] == null &&
                board[0] == ChessPiece(PieceType.ROOK, ChessColor.BLACK) &&
                !isSquareAttackedBy(4, opp) && !isSquareAttackedBy(3, opp) && !isSquareAttackedBy(2, opp)
            ) out.add(ChessMove(4, 2, isCastleQueenSide = true))
        }
    }

    fun applyMoveUnchecked(move: ChessMove): ChessPosition {
        val next = board.toMutableList()
        val moving = next[move.from] ?: return this
        val captured = next[move.to]
        next[move.from] = null

        var nextEp = -1
        if (move.isEnPassant) {
            val capRow = if (moving.color == ChessColor.WHITE) (move.to / 8) + 1 else (move.to / 8) - 1
            next[capRow * 8 + (move.to % 8)] = null
        } else if (moving.type == PieceType.PAWN && abs(move.to - move.from) == 16) {
            nextEp = (move.from + move.to) / 2
        }

        if (move.isCastleKingSide) {
            val r = move.from / 8
            next[r * 8 + 5] = next[r * 8 + 7]
            next[r * 8 + 7] = null
        } else if (move.isCastleQueenSide) {
            val r = move.from / 8
            next[r * 8 + 3] = next[r * 8 + 0]
            next[r * 8 + 0] = null
        }

        next[move.to] = if (move.promotion != null) ChessPiece(move.promotion, moving.color) else moving

        var cwk = castleWhiteKing; var cwq = castleWhiteQueen
        var cbk = castleBlackKing; var cbq = castleBlackQueen
        if (moving.type == PieceType.KING) {
            if (moving.color == ChessColor.WHITE) { cwk = false; cwq = false } else { cbk = false; cbq = false }
        }
        if (move.from == 63 || move.to == 63) cwk = false
        if (move.from == 56 || move.to == 56) cwq = false
        if (move.from == 7 || move.to == 7) cbk = false
        if (move.from == 0 || move.to == 0) cbq = false

        val resetClock = moving.type == PieceType.PAWN || captured != null || move.isEnPassant
        return ChessPosition(
            board = next,
            sideToMove = sideToMove.opposite,
            castleWhiteKing = cwk,
            castleWhiteQueen = cwq,
            castleBlackKing = cbk,
            castleBlackQueen = cbq,
            enPassantSq = nextEp,
            halfMoveClock = if (resetClock) 0 else halfMoveClock + 1,
            fullMoveNumber = if (sideToMove == ChessColor.BLACK) fullMoveNumber + 1 else fullMoveNumber,
            lastMove = move
        )
    }

    fun tryMakeMove(from: Int, to: Int, promotion: PieceType? = null): Pair<ChessPosition, String>? {
        val legal = generateLegalMoves()
        val chosen = legal.firstOrNull {
            it.from == from && it.to == to && (it.promotion == null || it.promotion == (promotion ?: PieceType.QUEEN))
        } ?: return null
        val next = applyMoveUnchecked(chosen)
        val san = formatSan(chosen, next)
        return next to san
    }

    fun formatSan(move: ChessMove, after: ChessPosition): String {
        val suffix = when (after.status()) {
            ChessGameStatus.CHECKMATE -> "#"
            ChessGameStatus.CHECK -> "+"
            else -> ""
        }
        if (move.isCastleKingSide) return "O-O$suffix"
        if (move.isCastleQueenSide) return "O-O-O$suffix"
        val moving = board[move.from] ?: return move.toUci()
        val isCap = board[move.to] != null || move.isEnPassant
        val destFile = ('a' + (move.to % 8))
        val destRank = 8 - (move.to / 8)
        val srcFile = ('a' + (move.from % 8))
        val prefix = if (moving.type == PieceType.PAWN) {
            if (isCap) "${srcFile}x" else ""
        } else {
            moving.type.fenChar.uppercaseChar().toString() + (if (isCap) "x" else "")
        }
        val promo = move.promotion?.let { "=${it.fenChar.uppercaseChar()}" } ?: ""
        return "$prefix$destFile$destRank$promo$suffix"
    }

    fun isInsufficientMaterial(): Boolean {
        val nonKings = board.filterNotNull().filter { it.type != PieceType.KING }
        if (nonKings.isEmpty()) return true
        if (nonKings.size == 1 && (nonKings[0].type == PieceType.KNIGHT || nonKings[0].type == PieceType.BISHOP)) return true
        if (nonKings.size == 2 && nonKings.all { it.type == PieceType.BISHOP }) {
            val bIndices = board.indices.filter { board[it]?.type == PieceType.BISHOP }
            if (bIndices.size == 2) {
                val c0 = ((bIndices[0] / 8) + (bIndices[0] % 8)) % 2
                val c1 = ((bIndices[1] / 8) + (bIndices[1] % 8)) % 2
                return c0 == c1
            }
        }
        return false
    }

    fun status(): ChessGameStatus {
        val legal = generateLegalMoves()
        val inCheck = isInCheck(sideToMove)
        if (legal.isEmpty()) return if (inCheck) ChessGameStatus.CHECKMATE else ChessGameStatus.STALEMATE
        if (halfMoveClock >= 100) return ChessGameStatus.DRAW_FIFTY_MOVE
        if (isInsufficientMaterial()) return ChessGameStatus.DRAW_INSUFFICIENT
        return if (inCheck) ChessGameStatus.CHECK else ChessGameStatus.PLAYING
    }

    fun materialAdvantageWhite(): Int {
        var score = 0
        for (p in board) {
            if (p == null || p.type == PieceType.KING) continue
            score += if (p.color == ChessColor.WHITE) p.type.value / 100 else -(p.type.value / 100)
        }
        return score
    }

    fun toFen(): String {
        val ranks = (0..7).joinToString("/") { r ->
            var empty = 0
            val sb = StringBuilder()
            for (c in 0..7) {
                val p = board[r * 8 + c]
                if (p == null) empty++ else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(p.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            sb.toString()
        }
        val stm = if (sideToMove == ChessColor.WHITE) "w" else "b"
        val castle = buildString {
            if (castleWhiteKing) append('K')
            if (castleWhiteQueen) append('Q')
            if (castleBlackKing) append('k')
            if (castleBlackQueen) append('q')
        }.ifEmpty { "-" }
        val ep = if (enPassantSq in 0..63) "${('a' + (enPassantSq % 8))}${8 - (enPassantSq / 8)}" else "-"
        return "$ranks $stm $castle $ep $halfMoveClock $fullMoveNumber"
    }

    companion object {
        val PROMOTION_TYPES = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
        private val KNIGHT_OFFSETS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1)
        )
        private val ROOK_DIRS = arrayOf(intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1))
        private val BISHOP_DIRS = arrayOf(intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1))

        const val STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun standardStart(): ChessPosition = fromFen(STARTING_FEN)!!

        fun fromFen(fen: String): ChessPosition? {
            return try {
                val parts = fen.trim().split(Regex("\\s+"))
                if (parts.size < 4) return null
                val rows = parts[0].split('/')
                if (rows.size != 8) return null
                val board = MutableList<ChessPiece?>(64) { null }
                for (r in 0..7) {
                    var c = 0
                    for (ch in rows[r]) {
                        if (ch.isDigit()) {
                            c += ch - '0'
                        } else {
                            if (c !in 0..7) return null
                            board[r * 8 + c] = ChessPiece.fromFen(ch) ?: return null
                            c++
                        }
                    }
                    if (c != 8) return null
                }
                val stm = if (parts[1] == "b") ChessColor.BLACK else ChessColor.WHITE
                val cStr = parts[2]
                val epSq = if (parts[3] != "-" && parts[3].length == 2) {
                    val fc = parts[3][0] - 'a'; val fr = 8 - (parts[3][1] - '0')
                    if (fc in 0..7 && fr in 0..7) fr * 8 + fc else -1
                } else -1
                val hmc = parts.getOrNull(4)?.toIntOrNull() ?: 0
                val fmn = parts.getOrNull(5)?.toIntOrNull() ?: 1
                ChessPosition(
                    board = board,
                    sideToMove = stm,
                    castleWhiteKing = 'K' in cStr,
                    castleWhiteQueen = 'Q' in cStr,
                    castleBlackKing = 'k' in cStr,
                    castleBlackQueen = 'q' in cStr,
                    enPassantSq = epSq,
                    halfMoveClock = hmc,
                    fullMoveNumber = fmn
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
