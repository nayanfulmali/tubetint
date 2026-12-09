package com.example.tubetint

/** Pure game logic (no Android classes). Tube = list of color ids, bottom to top. */
class GameState(initial: List<List<Int>>) {
    val capacity = LevelGenerator.CAPACITY
    val tubes: MutableList<MutableList<Int>> = initial.map { it.toMutableList() }.toMutableList()

    data class Move(val from: Int, val to: Int, val count: Int, val color: Int)

    private val history = ArrayDeque<Move>()

    var extraTubeUsed = false
        private set

    val canUndo: Boolean get() = history.isNotEmpty()

    fun topRun(i: Int): Int {
        val t = tubes[i]
        if (t.isEmpty()) return 0
        val c = t[t.size - 1]
        var n = 0
        while (n < t.size && t[t.size - 1 - n] == c) n++
        return n
    }

    private fun isUniform(i: Int): Boolean {
        val t = tubes[i]
        return t.isNotEmpty() && t.all { it == t[0] }
    }

    fun canPour(from: Int, to: Int): Boolean {
        if (from == to) return false
        val src = tubes[from]
        val dst = tubes[to]
        if (src.isEmpty() || dst.size >= capacity) return false
        return dst.isEmpty() || dst[dst.size - 1] == src[src.size - 1]
    }

    fun pour(from: Int, to: Int): Move? {
        if (!canPour(from, to)) return null
        val n = minOf(topRun(from), capacity - tubes[to].size)
        val color = tubes[from][tubes[from].size - 1]
        repeat(n) { tubes[to].add(tubes[from].removeAt(tubes[from].size - 1)) }
        val move = Move(from, to, n, color)
        history.addLast(move)
        return move
    }

    /** Wild move: ignores the colour rule. Needs only a non-empty source and a target with free space. */
    fun pourWild(from: Int, to: Int): Move? {
        if (from == to) return null
        val src = tubes[from]
        val dst = tubes[to]
        if (src.isEmpty() || dst.size >= capacity) return null
        val n = minOf(topRun(from), capacity - dst.size)
        val color = src[src.size - 1]
        repeat(n) { dst.add(src.removeAt(src.size - 1)) }
        val move = Move(from, to, n, color)
        history.addLast(move)
        return move
    }

    fun undo(): Move? {
        val m = history.removeLastOrNull() ?: return null
        repeat(m.count) { tubes[m.from].add(tubes[m.to].removeAt(tubes[m.to].size - 1)) }
        return m
    }

    fun addTube(): Boolean {
        if (extraTubeUsed) return false
        tubes.add(mutableListOf())
        extraTubeUsed = true
        return true
    }

    fun isWon(): Boolean =
        tubes.all { it.isEmpty() || (it.size == capacity && it.all { c -> c == it[0] }) }

    /** True if some move would actually change the puzzle (ignores "uniform tube -> empty tube"). */
    fun hasMoves(): Boolean {
        for (a in tubes.indices) for (b in tubes.indices) {
            if (canPour(a, b) && !(tubes[b].isEmpty() && isUniform(a))) return true
        }
        return false
    }
}
