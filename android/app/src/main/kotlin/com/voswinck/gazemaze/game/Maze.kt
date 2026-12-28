package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2

/** A wall segment in cell units; the ball collides with it as a capsule. */
data class Wall(val start: Vec2, val end: Vec2)

/**
 * A grid maze with thin walls between cells. Coordinates are in cell units with the origin at
 * the top-left corner, so cell (column, row) is centred on (column + 0.5, row + 0.5).
 */
class Maze private constructor(
    val name: String,
    val columns: Int,
    val rows: Int,
    val start: Vec2,
    val goal: Vec2,
    val walls: List<Wall>
) {
    companion object {
        private const val CELL_WIDTH = 4
        private const val CELL_HEIGHT = 2

        /**
         * Builds a maze from a drawing in which every cell is four characters wide and two
         * lines tall:
         *
         * ```
         * +---+---+
         * | S     |
         * +---+   +
         * |     G |
         * +---+---+
         * ```
         *
         * `S` marks the start cell and `G` the goal cell.
         */
        fun parse(name: String, drawing: String): Maze {
            val rawLines = drawing.trimIndent().lines()
            val width = rawLines.maxOf { it.trimEnd().length }
            val lines = rawLines.map { it.trimEnd().padEnd(width) }
            require(lines.size >= 3 && lines.size % CELL_HEIGHT == 1) {
                "Maze '$name' needs one wall line plus two lines per row."
            }
            require(width >= 5 && width % CELL_WIDTH == 1) {
                "Maze '$name' needs one wall character plus four characters per column."
            }
            val rows = lines.size / CELL_HEIGHT
            val columns = width / CELL_WIDTH

            val wallAbove = Array(rows + 1) { line ->
                BooleanArray(columns) { column ->
                    lines[line * CELL_HEIGHT][column * CELL_WIDTH + 2] == '-'
                }
            }
            val wallLeftOf = Array(rows) { row ->
                BooleanArray(columns + 1) { line ->
                    lines[row * CELL_HEIGHT + 1][line * CELL_WIDTH] == '|'
                }
            }
            val enclosed = wallAbove.first().all { it } && wallAbove.last().all { it } &&
                wallLeftOf.all { it.first() && it.last() }
            require(enclosed) { "Maze '$name' must be fully enclosed by its outer wall." }

            var start: Vec2? = null
            var goal: Vec2? = null
            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    val centre = Vec2(column + 0.5f, row + 0.5f)
                    when (lines[row * CELL_HEIGHT + 1][column * CELL_WIDTH + 2]) {
                        'S' -> start = centre
                        'G' -> goal = centre
                    }
                }
            }
            return Maze(
                name = name,
                columns = columns,
                rows = rows,
                start = requireNotNull(start) { "Maze '$name' has no start cell (S)." },
                goal = requireNotNull(goal) { "Maze '$name' has no goal cell (G)." },
                walls = horizontalWalls(wallAbove) + verticalWalls(wallLeftOf)
            )
        }

        private fun horizontalWalls(wallAbove: Array<BooleanArray>): List<Wall> =
            wallAbove.flatMapIndexed { line, pieces ->
                runs(pieces).map { (from, to) ->
                    Wall(Vec2(from.toFloat(), line.toFloat()), Vec2(to.toFloat(), line.toFloat()))
                }
            }

        private fun verticalWalls(wallLeftOf: Array<BooleanArray>): List<Wall> {
            val lineCount = wallLeftOf.first().size
            return (0 until lineCount).flatMap { line ->
                val pieces = BooleanArray(wallLeftOf.size) { row -> wallLeftOf[row][line] }
                runs(pieces).map { (from, to) ->
                    Wall(Vec2(line.toFloat(), from.toFloat()), Vec2(line.toFloat(), to.toFloat()))
                }
            }
        }

        /** Merges neighbouring wall pieces on one line into [from, to) runs. */
        private fun runs(pieces: BooleanArray): List<Pair<Int, Int>> {
            val result = mutableListOf<Pair<Int, Int>>()
            var runStart = -1
            for (index in 0..pieces.size) {
                val present = index < pieces.size && pieces[index]
                if (present && runStart < 0) {
                    runStart = index
                } else if (!present && runStart >= 0) {
                    result += runStart to index
                    runStart = -1
                }
            }
            return result
        }
    }
}
