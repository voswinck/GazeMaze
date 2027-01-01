package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BallPhysicsTest {
    private val warmUp = Levels.all.first()
    private val frame = 1f / 60f
    private val gate = Maze.parse(
        "Gate",
        """
        +---+---+---+
        |     S     |
        +---+~~~+---+
        |           |
        +   +   +   +
        |     G     |
        +---+---+---+
        """
    )

    @Test
    fun ballRollsTheWayTheBoardIsTilted() {
        var ball = BallState(warmUp.start)

        repeat(30) { ball = BallPhysics.step(warmUp, ball, Vec2(0f, 1f), frame) }

        assertTrue(ball.position.y > warmUp.start.y + 0.3f)
        assertEquals(warmUp.start.x, ball.position.x, 1e-4f)
    }

    @Test
    fun ballPushedHardAgainstAWallStaysOnItsSide() {
        var ball = BallState(warmUp.start)
        val wallX = 1f

        repeat(600) {
            ball = BallPhysics.step(warmUp, ball, Vec2(1f, 0f), frame)
            assertTrue(
                ball.position.x <=
                    wallX - BallPhysics.BALL_RADIUS - BallPhysics.WALL_HALF_THICKNESS + 1e-3f
            )
        }
    }

    @Test
    fun ballCannotLeaveTheBoardThroughACorner() {
        var ball = BallState(warmUp.start)

        repeat(600) { ball = BallPhysics.step(warmUp, ball, Vec2(-0.7f, -0.7f), frame) }

        assertTrue(ball.position.x > BallPhysics.BALL_RADIUS)
        assertTrue(ball.position.y > BallPhysics.BALL_RADIUS)
    }

    @Test
    fun steeringAlongTheCorridorsReachesTheGoal() {
        val route = listOf(Vec2(0.5f, 2.5f), Vec2(1.5f, 2.5f), Vec2(1.5f, 0.5f), warmUp.goal)
        var ball = BallState(warmUp.start)
        var next = 0

        repeat(60 * 60) {
            if (BallPhysics.isAtGoal(warmUp, ball.position)) {
                return
            }
            val toWaypoint = route[next] - ball.position
            if (toWaypoint.length < 0.2f && next < route.lastIndex) {
                next++
            }
            ball = BallPhysics.step(warmUp, ball, (toWaypoint * 2f).clampLength(1f), frame)
        }

        throw AssertionError("Ball stopped at ${ball.position} instead of reaching the goal")
    }

    @Test
    fun weakWallStillBlocksOrdinaryRolling() {
        var ball = BallState(gate.start)
        repeat(300) { ball = BallPhysics.step(gate, ball, Vec2(0f, 1f), frame) }
        assertTrue(ball.position.y <= 1f - BallPhysics.BALL_RADIUS - BallPhysics.WALL_HALF_THICKNESS + 0.001f)
    }

    @Test
    fun jumpCrossesOneWeakWallOverMultipleFramesAndLandsSafely() {
        var ball = BallPhysics.startJump(gate, BallState(gate.start), Vec2(0f, 1f))!!
        assertEquals(gate.start, ball.position)
        repeat(15) { ball = BallPhysics.step(gate, ball, Vec2(0f, 1f), frame) }
        assertNotNull(ball.jump)
        assertEquals(0.5f, ball.jump!!.progress, 0.001f)
        assertTrue(ball.position.y in 0.5f..1.42f)
        assertNull(BallPhysics.startJump(gate, ball, Vec2(0f, 1f)))
        repeat(20) { ball = BallPhysics.step(gate, ball, Vec2.Zero, frame) }
        assertNull(ball.jump)
        assertEquals(1.42f, ball.position.y, 0.001f)
        assertEquals(gate.start.x, ball.position.x, 0.001f)
        assertNotNull(BallPhysics.startJump(gate, ball, Vec2(0f, -1f)))
    }

    @Test
    fun jumpRequiresNearbyWeakInteriorAndSteeringTowardsIt() {
        assertNull(BallPhysics.startJump(warmUp, BallState(warmUp.start), Vec2(1f, 0f)))
        assertNull(BallPhysics.startJump(gate, BallState(gate.start), Vec2(0f, -1f)))
        assertNull(BallPhysics.startJump(gate, BallState(gate.goal), Vec2(0f, -1f)))
        assertNull(BallPhysics.startJump(gate, BallState(Vec2(1.02f, 0.5f)), Vec2(0f, 1f)))
        assertNull(BallPhysics.startJump(gate, BallState(gate.start), Vec2.Zero))
    }

    @Test
    fun jumpIsAvailableFromAnExpandedVicinityOnBothSidesAndOrientations() {
        val horizontal = Maze.parse(
            "Horizontal",
            """
            +---+---+---+
            | S         |
            +   +   +   +
            |           |
            +   +~~~+   +
            |           |
            +   +   +   +
            |         G |
            +---+---+---+
            """
        )
        val vertical = Maze.parse(
            "Vertical",
            """
            +---+---+---+---+
            | S             |
            +   +   +   +   +
            |       :       |
            +   +   +   +   +
            |             G |
            +---+---+---+---+
            """
        )
        for (side in listOf(-1f, 1f)) {
            val horizontalAim = Vec2(0f, -side)
            val verticalAim = Vec2(-side, 0f)
            val horizontalNear = BallState(Vec2(1.5f, 2f + side * 0.99f))
            val verticalNear = BallState(Vec2(2f + side * 0.99f, 1.5f))
            assertNotNull(BallPhysics.findJump(horizontal, horizontalNear, horizontalAim))
            assertNotNull(BallPhysics.findJump(vertical, verticalNear, verticalAim))
            assertNull(BallPhysics.findJump(horizontal, horizontalNear, horizontalAim * -1f))
            assertNull(BallPhysics.findJump(vertical, verticalNear, verticalAim * -1f))
            assertNull(
                BallPhysics.findJump(
                    horizontal, BallState(Vec2(1.5f, 2f + side * 1.01f)), horizontalAim
                )
            )
            assertNull(
                BallPhysics.findJump(
                    vertical, BallState(Vec2(2f + side * 1.01f, 1.5f)), verticalAim
                )
            )
        }
    }

    @Test
    fun jumpIsAvailableDiagonallyNearTheEndOfAWeakWall() {
        val maze = Maze.parse(
            "End approach",
            """
            +---+---+---+
            | S         |
            +   +~~~+   +
            |           |
            +   +   +   +
            |         G |
            +---+---+---+
            """
        )

        assertNotNull(
            BallPhysics.findJump(
                maze,
                BallState(Vec2(2.2f, 0.75f)),
                Vec2(-1f, 1f)
            )
        )
        assertNotNull(
            BallPhysics.findJump(
                maze,
                BallState(Vec2(2.2f, 1.25f)),
                Vec2(-1f, -1f)
            )
        )
    }

    @Test
    fun crossingIsRejectedIfAnotherWallObstructsTheFlightOrLanding() {
        val obstructed = Maze.parse(
            "Obstructed",
            """
            +---+---+---+
            | S :       |
            +   +---+   +
            |   :     G |
            +---+---+---+
            """
        )
        assertNull(
            BallPhysics.startJump(obstructed, BallState(Vec2(0.5f, 1f)), Vec2(1f, 0f))
        )
        assertNotNull(
            BallPhysics.startJump(obstructed, BallState(Vec2(0.5f, 0.5f)), Vec2(1f, 0f))
        )
    }
}
