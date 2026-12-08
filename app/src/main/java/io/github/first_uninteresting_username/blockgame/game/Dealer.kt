package io.github.first_uninteresting_username.blockgame.game

import kotlin.random.Random

/**
 * Deals sets of three pieces. The game must never be lost to bad luck: every set it
 * returns can be placed in full on the board it was dealt for. Deals are seeded by
 * the game seed and the deal number, so a game replays the same way.
 */
object Dealer {
    const val TRAY = 3
    private const val RANDOM_TRIES = 24
    private const val SMALL_TRIES = 24
    private const val SMALL = 3

    private val dot = Piece.byId("dot")

    fun deal(board: Long, seed: Long, dealIndex: Int): List<Piece> {
        val random = Random(seed * 1_000_003 + dealIndex)
        repeat(RANDOM_TRIES) {
            val set = List(TRAY) { pick(random, Piece.all) }
            if (Solver.solvable(board, set)) return set
        }
        // A crowded board: lean on small pieces.
        val small = Piece.all.filter { it.size <= SMALL }
        repeat(SMALL_TRIES) {
            val set = List(TRAY) { pick(random, small) }
            if (Solver.solvable(board, set)) return set
        }
        // Always fits: after clearing, every row has an empty cell, so there are at least
        // eight empty cells, and placing single cells only ever adds space.
        return List(TRAY) { dot }
    }

    private fun pick(random: Random, from: List<Piece>): Piece {
        var roll = random.nextInt(from.sumOf { it.weight })
        for (piece in from) {
            roll -= piece.weight
            if (roll < 0) return piece
        }
        return from.last()
    }
}
