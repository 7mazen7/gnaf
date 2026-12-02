package com.solhelper.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlondikeTest {
    private fun emptyFoundations() = Suit.entries.associateWith { emptyList<Card>() }
    private fun state(
        tableau: List<List<Card>> = List(7) { emptyList() },
        stock: List<Card> = emptyList(),
        waste: List<Card> = emptyList()
    ) = KlondikeState(tableau, emptyFoundations(), stock, waste)

    @Test fun rejectsWrongColumnCount() {
        assertNotNull(KlondikeState(List(6) { emptyList() }, emptyFoundations(), emptyList(), emptyList()).validate())
    }

    @Test fun rejectsDuplicateCards() {
        val cols = List(7) { if (it < 2) listOf(Card(Rank.A, Suit.CLUBS)) else emptyList() }
        assertNotNull(state(cols).validate())
    }

    @Test fun alternatingDescendingMoveIsLegal() {
        val cols = MutableList<List<Card>>(7) { emptyList() }
        cols[0] = listOf(Card(Rank.EIGHT, Suit.CLUBS), Card(Rank.SEVEN, Suit.HEARTS))
        cols[1] = listOf(Card(Rank.EIGHT, Suit.SPADES))
        assertTrue(KlondikeSolver.legal(state(cols)).contains(Move("tableau", 0, 1, 1, 1)))
    }

    @Test fun aceGoesToFoundation() {
        val cols = MutableList<List<Card>>(7) { emptyList() }
        cols[0] = listOf(Card(Rank.A, Suit.HEARTS))
        assertTrue(KlondikeSolver.legal(state(cols)).contains(Move("foundation", 0)))
    }

    @Test fun recycleRepeatsOriginalDrawOrder() {
        var s = state(stock = listOf(Card(Rank.A, Suit.CLUBS), Card(Rank.TWO, Suit.HEARTS), Card(Rank.THREE, Suit.SPADES)))
        repeat(3) { s = KlondikeSolver.apply(s, Move("draw", count = 1)) }
        s = KlondikeSolver.apply(s, Move("recycle"))
        assertEquals(listOf(Rank.A, Rank.TWO, Rank.THREE), s.stock.map { it.rank })
        assertTrue(s.waste.isEmpty())
    }

    @Test fun completedGameIsRecognized() {
        val full = Suit.entries.associateWith { suit -> Rank.entries.map { Card(it, suit) } }
        val s = KlondikeState(List(7) { emptyList() }, full, emptyList(), emptyList())
        assertTrue(KlondikeSolver.solve(s, 10).solved)
    }
}
