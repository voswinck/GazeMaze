package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2
import kotlin.math.ceil
import kotlin.math.exp

data class BallState(val position: Vec2, val velocity: Vec2 = Vec2.Zero)

/** Rolls the ball across a tilted board. All lengths are in cell units. */
object BallPhysics {
    const val BALL_RADIUS = 0.26f
    const val WALL_HALF_THICKNESS = 0.06f
    const val GOAL_RADIUS = 0.34f

    private const val GOAL_CAPTURE_DISTANCE = 0.25f
    private const val FULL_TILT_ACCELERATION = 5f
    private const val ROLLING_FRICTION = 1.6f
    private const val RESTITUTION = 0.3f
    private const val MAX_FRAME_SECONDS = 0.05f

    // Small enough that the ball can never pass through a wall within one step.
    private const val MAX_STEP_SECONDS = 1f / 120f

    /**
     * Advances the ball by [seconds]. [tilt] is the board tilt with a length of at most 1,
     * where +x rolls right and +y rolls down.
     */
    fun step(maze: Maze, state: BallState, tilt: Vec2, seconds: Float): BallState {
        val frame = seconds.coerceIn(0f, MAX_FRAME_SECONDS)
        if (frame == 0f) {
            return state
        }
        val steps = ceil(frame / MAX_STEP_SECONDS).toInt()
        val stepSeconds = frame / steps
        val acceleration = tilt.clampLength(1f) * FULL_TILT_ACCELERATION
        val damping = exp(-ROLLING_FRICTION * stepSeconds)

        var position = state.position
        var velocity = state.velocity
        repeat(steps) {
            velocity = (velocity + acceleration * stepSeconds) * damping
            position += velocity * stepSeconds
            // A second pass settles the ball when it touches two walls in a corner.
            repeat(2) {
                for (wall in maze.walls) {
                    val contact = closestPointOn(wall, position)
                    val offset = position - contact
                    val distance = offset.length
                    val minimum = BALL_RADIUS + WALL_HALF_THICKNESS
                    if (distance >= minimum) {
                        continue
                    }
                    val normal = if (distance > 1e-6f) offset / distance else Vec2(0f, -1f)
                    position = contact + normal * minimum
                    val approach = velocity dot normal
                    if (approach < 0f) {
                        velocity -= normal * ((1f + RESTITUTION) * approach)
                    }
                }
            }
        }
        return BallState(position, velocity)
    }

    fun isAtGoal(maze: Maze, position: Vec2): Boolean =
        (position - maze.goal).length < GOAL_CAPTURE_DISTANCE

    private fun closestPointOn(wall: Wall, point: Vec2): Vec2 {
        val along = wall.end - wall.start
        val lengthSquared = along dot along
        if (lengthSquared == 0f) {
            return wall.start
        }
        val t = (((point - wall.start) dot along) / lengthSquared).coerceIn(0f, 1f)
        return wall.start + along * t
    }
}
