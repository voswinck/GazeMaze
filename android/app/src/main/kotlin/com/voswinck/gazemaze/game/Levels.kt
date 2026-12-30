package com.voswinck.gazemaze.game

/** Levels in play order. Eye tracking is coarse, so the first maze is deliberately trivial. */
object Levels {
    val all: List<Maze> = listOf(
        Maze.parse(
            "Warm-up",
            """
            +---+---+---+
            | S |     G |
            +   +   +   +
            |   |       |
            +   +   +   +
            |           |
            +---+---+---+
            """
        ),
        Maze.parse(
            "Zigzag",
            """
            +---+---+---+---+
            | S             |
            +~~~+---+---+   +
            |               |
            +   +---+---+---+
            |               |
            +---+---+~~~+   +
            |               |
            +   +---+---+---+
            | G             |
            +---+---+---+---+
            """
        ),
        Maze.parse(
            "Labyrinth",
            """
            +---+---+---+---+---+
            | S     :           |
            +---+   +   +---+   +
            |       |   |       |
            +   +---+   +   +---+
            |           |       |
            +   +---+~~~+---+   +
            |   |           |   |
            +   +   +---+   +   +
            |   |   |       |   |
            +   +---+   +---+   +
            |           |     G |
            +---+---+---+---+---+
            """
        ),
        Maze.parse(
            "First Leap",
            """
            +---+---+---+
            | S         |
            +~~~+---+---+
            |           |
            +   +   +   +
            |           |
            +---+---+~~~+
            |         G |
            +---+---+---+
            """,
            requiresBlink = true
        ),
        Maze.parse(
            "Broken Seals",
            """
            +---+---+---+---+
            | S :           |
            +---+---+~~~+---+
            |       |       |
            +   +   +   +   +
            |       :       |
            +   +   +   +   +
            |       |       |
            +   +   +   +   +
            | G     |       |
            +---+---+---+---+
            """,
            requiresBlink = true
        ),
        Maze.parse(
            "Sunken Sanctum",
            """
            +---+---+---+---+---+
            | S         |       |
            +   +   +   +   +   +
            |           :       |
            +---+---+---+---+~~~+
            |           |       |
            +   +   +   +   +   +
            |           :       |
            +---+~~~+---+---+---+
            |           |       |
            +   +   +   +   +   +
            |           :     G |
            +---+---+---+---+---+
            """,
            requiresBlink = true
        )
    )
}
