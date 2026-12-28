package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MazeTest {
    @Test
    fun drawingBecomesCellsAndMergedWalls() {
        val maze = Maze.parse(
            "Test",
            """
            +---+---+
            | S     |
            +---+   +
            |     G |
            +---+---+
            """
        )

        assertEquals(2, maze.columns)
        assertEquals(2, maze.rows)
        assertEquals(Vec2(0.5f, 0.5f), maze.start)
        assertEquals(Vec2(1.5f, 1.5f), maze.goal)
        assertEquals(
            setOf(
                Wall(Vec2(0f, 0f), Vec2(2f, 0f)),
                Wall(Vec2(0f, 1f), Vec2(1f, 1f)),
                Wall(Vec2(0f, 2f), Vec2(2f, 2f)),
                Wall(Vec2(0f, 0f), Vec2(0f, 2f)),
                Wall(Vec2(2f, 0f), Vec2(2f, 2f))
            ),
            maze.walls.toSet()
        )
    }

    @Test
    fun mazeWithGapInOuterWallIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Maze.parse(
                "Leaky",
                """
                +---+---+
                | S      
                +---+   +
                |     G |
                +---+---+
                """
            )
        }
    }

    @Test
    fun everyLevelHasARouteFromStartToGoal() {
        for (maze in Levels.all) {
            assertTrue("${maze.name} cannot be solved", maze.hasRoute(maze.start, maze.goal))
        }
    }

    private fun Maze.hasRoute(from: Vec2, to: Vec2): Boolean {
        val visited = mutableSetOf(from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            if (cell == to) {
                return true
            }
            val neighbours = listOf(Vec2(-1f, 0f), Vec2(1f, 0f), Vec2(0f, -1f), Vec2(0f, 1f))
                .map { cell + it }
                .filter { it.x in 0f..columns.toFloat() && it.y in 0f..rows.toFloat() }
            for (next in neighbours) {
                if (!isBlocked(cell, next) && visited.add(next)) {
                    queue += next
                }
            }
        }
        return false
    }

    private fun Maze.isBlocked(from: Vec2, to: Vec2): Boolean = walls.any { wall ->
        if (wall.start.x == wall.end.x) {
            val x = wall.start.x
            (from.x - x) * (to.x - x) < 0f && from.y > wall.start.y && from.y < wall.end.y
        } else {
            val y = wall.start.y
            (from.y - y) * (to.y - y) < 0f && from.x > wall.start.x && from.x < wall.end.x
        }
    }
}
