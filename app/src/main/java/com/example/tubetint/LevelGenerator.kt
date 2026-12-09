package com.example.tubetint

/**
 * Turns the pre-generated, solver-verified level strings in LevelData.kt into tubes.
 * Each tube is a list of color ids, bottom -> top. Empty tubes are empty lists.
 * To change the levels, edit tools/gen_levels.py and re-run it.
 */
object LevelGenerator {
    const val CAPACITY = 4
    val MAX_LEVEL: Int get() = LevelData.LEVELS.size

    fun generate(level: Int): List<List<Int>> {
        val line = LevelData.LEVELS[(level - 1).coerceIn(0, LevelData.LEVELS.size - 1)]
        return line.split(' ').map { tube ->
            if (tube == ".") emptyList() else tube.map { it - 'a' }
        }
    }
}
