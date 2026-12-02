package com.solhelper.app.engine

import java.util.PriorityQueue

enum class Suit(val red: Boolean) { CLUBS(false), DIAMONDS(true), HEARTS(true), SPADES(false) }

enum class Rank(val value: Int) {
    A(1), TWO(2), THREE(3), FOUR(4), FIVE(5), SIX(6), SEVEN(7),
    EIGHT(8), NINE(9), TEN(10), J(11), Q(12), K(13)
}

data class Card(val rank: Rank, val suit: Suit, val faceUp: Boolean = true) {
    val value: Int get() = rank.value
}

/**
 * Tableau columns are ordered bottom-to-top. Stock is next-card-first.
 * The waste top is the last element.
 */
data class KlondikeState(
    val tableau: List<List<Card>>,
    val foundations: Map<Suit, List<Card>>,
    val stock: List<Card>,
    val waste: List<Card>,
    val drawCount: Int = 1
) {
    fun validate(): String? {
        if (tableau.size != 7) return "يجب أن توجد سبعة أعمدة."
        if (Suit.entries.any { it !in foundations }) return "يجب توفير خانات الأساس الأربع."
        if (drawCount != 1 && drawCount != 3) return "عدد السحب يجب أن يكون 1 أو 3."
        val all = tableau.flatten() + foundations.values.flatten() + stock + waste
        if (all.size > 52 || all.map { it.rank to it.suit }.toSet().size != all.size) {
            return "توزيع الأوراق يحتوي على تكرار أو أكثر من 52 ورقة."
        }
        for (col in tableau) {
            var faceUpSeen = false
            for (c in col) {
                if (c.faceUp) faceUpSeen = true
                else if (faceUpSeen) return "ورقة مخفية فوق ورقة مكشوفة."
            }
        }
        for ((suit, pile) in foundations) {
            for ((i, c) in pile.withIndex()) {
                if (c.suit != suit || c.value != i + 1) return "تسلسل الأساس غير صالح."
            }
        }
        return null
    }

    fun key(): String {
        val t = tableau.joinToString("|") { col -> col.joinToString(",") { "${it.rank.ordinal}:${it.suit.ordinal}:${it.faceUp}" } }
        val f = Suit.entries.joinToString(",") { s -> (foundations[s]?.size ?: 0).toString() }
        val st = stock.joinToString(",") { "${it.rank.ordinal}:${it.suit.ordinal}" }
        val w = waste.joinToString(",") { "${it.rank.ordinal}:${it.suit.ordinal}" }
        return "$t#$f#$st#$w"
    }

    fun won(): Boolean = foundations.values.sumOf { it.size } == 52
}

data class Move(val type: String, val from: Int = -1, val to: Int = -1, val index: Int = -1, val count: Int = 1)

object KlondikeSolver {
    private fun fits(c: Card, col: List<Card>): Boolean {
        if (col.isEmpty()) return c.rank == Rank.K
        val top = col.last()
        return top.faceUp && top.value == c.value + 1 && top.suit.red != c.suit.red
    }

    private fun isSequence(cards: List<Card>): Boolean {
        for (k in 0 until cards.size - 1) {
            val a = cards[k]
            val b = cards[k + 1]
            if (a.value != b.value + 1 || a.suit.red == b.suit.red) return false
        }
        return true
    }

    private fun foundationReady(s: KlondikeState, c: Card): Boolean =
        c.value == (s.foundations[c.suit]?.size ?: 0) + 1

    fun legal(s: KlondikeState): List<Move> {
        val out = mutableListOf<Move>()
        for ((i, col) in s.tableau.withIndex()) {
            for ((j, c) in col.withIndex()) {
                if (!c.faceUp) continue
                val seq = col.subList(j, col.size)
                if (!isSequence(seq)) continue
                for ((k, dst) in s.tableau.withIndex()) {
                    if (i != k && fits(c, dst)) out.add(Move("tableau", i, k, j, col.size - j))
                }
            }
            val top = col.lastOrNull()
            if (top != null && top.faceUp && foundationReady(s, top)) out.add(Move("foundation", i))
        }
        val w = s.waste.lastOrNull()
        if (w != null) {
            for ((i, col) in s.tableau.withIndex()) {
                if (fits(w, col)) out.add(Move("waste-tableau", to = i))
            }
            if (foundationReady(s, w)) out.add(Move("waste-foundation"))
        }
        if (s.stock.isNotEmpty()) out.add(Move("draw", count = minOf(s.drawCount, s.stock.size)))
        else if (s.waste.isNotEmpty()) out.add(Move("recycle"))
        return out
    }

    private fun revealTop(col: MutableList<Card>) {
        val last = col.lastOrNull()
        if (last != null && !last.faceUp) col[col.lastIndex] = last.copy(faceUp = true)
    }

    fun apply(s: KlondikeState, m: Move): KlondikeState {
        val t = s.tableau.map { it.toMutableList() }
        val f = s.foundations.mapValues { it.value.toMutableList() }.toMutableMap()
        val stock = s.stock.toMutableList()
        val waste = s.waste.toMutableList()
        when (m.type) {
            "tableau" -> {
                val seq = t[m.from].subList(m.index, t[m.from].size).toList()
                repeat(m.count) { t[m.from].removeAt(t[m.from].lastIndex) }
                t[m.to].addAll(seq)
                revealTop(t[m.from])
            }
            "foundation" -> {
                val c = t[m.from].removeAt(t[m.from].lastIndex)
                f.getValue(c.suit).add(c)
                revealTop(t[m.from])
            }
            "waste-tableau" -> t[m.to].add(waste.removeAt(waste.lastIndex))
            "waste-foundation" -> {
                val c = waste.removeAt(waste.lastIndex)
                f.getValue(c.suit).add(c)
            }
            "draw" -> repeat(m.count) { waste.add(stock.removeAt(0)) }
            // Flipping the waste pile repeats the original draw order.
            "recycle" -> { stock.addAll(waste); waste.clear() }
        }
        return KlondikeState(t.map { it.toList() }, f.mapValues { it.value.toList() }, stock, waste, s.drawCount)
    }

    data class Result(val solved: Boolean, val moves: List<Move>, val explored: Int, val reason: String)

    private class Node(val state: KlondikeState, val path: List<Move>, val score: Int)

    fun solve(initial: KlondikeState, maxNodes: Int = 100_000): Result {
        initial.validate()?.let { return Result(false, emptyList(), 0, it) }
        if (initial.won()) return Result(true, emptyList(), 0, "تم نقل الأوراق الـ52 إلى الأساس.")
        val queue = PriorityQueue<Node>(compareBy<Node> { it.score })
        val seen = hashSetOf(initial.key())
        queue.add(Node(initial, emptyList(), 0))
        var explored = 0
        while (queue.isNotEmpty() && explored < maxNodes) {
            val n = queue.remove()
            explored++
            for (m in legal(n.state)) {
                val next = apply(n.state, m)
                if (!seen.add(next.key())) continue
                if (next.won()) return Result(true, n.path + m, explored, "تم الفوز.")
                val reveals = m.type == "tableau" && n.state.tableau[m.from].getOrNull(m.index - 1)?.faceUp == false
                val reveal = if (reveals) -30 else 0
                val foundation = -next.foundations.values.sumOf { it.size }
                queue.add(Node(next, n.path + m, n.path.size + 1 + reveal + foundation))
            }
        }
        val reason = if (queue.isEmpty()) "لم يُعثر على حل ضمن الحالات الممكنة." else "تجاوز البحث الحد المحدد؛ النتيجة غير حاسمة."
        return Result(false, emptyList(), explored, reason)
    }
}
