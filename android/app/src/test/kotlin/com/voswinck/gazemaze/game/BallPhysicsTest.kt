package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BallPhysicsTest {
    private val warmUp = Levels.all.first()
    private val frame = 1f / 60f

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
}
