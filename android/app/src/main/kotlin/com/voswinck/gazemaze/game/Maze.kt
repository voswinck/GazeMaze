package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2

/** A wall segment in cell units; the ball collides with it as a capsule. */
data class Wall(val start: Vec2, val end: Vec2, val isWeak: Boolean = false)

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
    val walls: List<Wall>,
    val requiresBlink: Boolean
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
         * `S` marks the start cell and `G` the goal cell. Interior `~~~` and `:` sections
         * are weak walls: solid when rolling, but crossable with a blink jump.
         */
        fun parse(name: String, drawing: String, requiresBlink: Boolean = false): Maze {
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
                CharArray(columns) { column ->
                    val piece = lines[line * CELL_HEIGHT]
                        .substring(column * CELL_WIDTH + 1, column * CELL_WIDTH + CELL_WIDTH)
                    require(piece in listOf("---", "~~~", "   ")) {
                        "Maze '$name' has an invalid horizontal wall '$piece'."
                    }
                    piece[1]
                }
            }
            val wallLeftOf = Array(rows) { row ->
                CharArray(columns + 1) { line ->
                    when (val piece = lines[row * CELL_HEIGHT + 1][line * CELL_WIDTH]) {
                        '|' -> '-'
                        ':' -> '~'
                        ' ' -> ' '
                        else -> error("Maze '$name' has an invalid vertical wall '$piece'.")
                    }
                }
            }
            val enclosed = wallAbove.first().all { it == '-' } &&
                wallAbove.last().all { it == '-' } &&
                wallLeftOf.all { it.first() == '-' && it.last() == '-' }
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
                walls = horizontalWalls(wallAbove) + verticalWalls(wallLeftOf),
                requiresBlink = requiresBlink
            )
        }

        private fun horizontalWalls(wallAbove: Array<CharArray>): List<Wall> =
            wallAbove.flatMapIndexed { line, pieces ->
                runs(pieces).map { (from, to, kind) ->
                    Wall(
                        Vec2(from.toFloat(), line.toFloat()),
                        Vec2(to.toFloat(), line.toFloat()), kind == '~'
                    )
                }
            }

        private fun verticalWalls(wallLeftOf: Array<CharArray>): List<Wall> {
            val lineCount = wallLeftOf.first().size
            return (0 until lineCount).flatMap { line ->
                val pieces = CharArray(wallLeftOf.size) { row -> wallLeftOf[row][line] }
                runs(pieces).map { (from, to, kind) ->
                    Wall(
                        Vec2(line.toFloat(), from.toFloat()),
                        Vec2(line.toFloat(), to.toFloat()), kind == '~'
                    )
                }
            }
        }

        private fun runs(pieces: CharArray): List<Triple<Int, Int, Char>> {
            val result = mutableListOf<Triple<Int, Int, Char>>()
            var index = 0
            while (index < pieces.size) {
                val kind = pieces[index]
                val from = index++
                while (index < pieces.size && pieces[index] == kind) index++
                if (kind != ' ') result += Triple(from, index, kind)
            }
            return result
        }
    }
}
