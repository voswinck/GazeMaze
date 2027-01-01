package com.voswinck.gazemaze.game

import com.voswinck.gazemaze.Vec2
import kotlin.math.ceil
import kotlin.math.exp

data class BallJump(
    val from: Vec2,
    val to: Vec2,
    val wall: Wall,
    val elapsedSeconds: Float = 0f
) {
    val progress: Float get() = (elapsedSeconds / BallPhysics.JUMP_SECONDS).coerceIn(0f, 1f)
}

data class BallState(
    val position: Vec2,
    val velocity: Vec2 = Vec2.Zero,
    val jump: BallJump? = null
)

/** Rolls the ball across a tilted board. All lengths are in cell units. */
object BallPhysics {
    const val BALL_RADIUS = 0.26f
    const val WALL_HALF_THICKNESS = 0.06f
    const val GOAL_RADIUS = 0.34f
    const val JUMP_SECONDS = 0.5f

    private const val GOAL_CAPTURE_DISTANCE = 0.25f
    private const val FULL_TILT_ACCELERATION = 5f
    private const val ROLLING_FRICTION = 1.6f
    private const val RESTITUTION = 0.3f
    private const val MAX_FRAME_SECONDS = 0.05f
    private const val JUMP_APPROACH_DISTANCE = 0.85f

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
        state.jump?.let { jump ->
            val flight = jump.copy(elapsedSeconds = jump.elapsedSeconds + frame)
            return BallState(
                position = flight.from + (flight.to - flight.from) * flight.progress,
                jump = flight.takeIf { it.progress < 1f }
            )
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

    /** A short, perpendicular crossing of just one weak section, with a clear landing. */
    fun findJump(maze: Maze, state: BallState, direction: Vec2): BallJump? {
        if (state.jump != null || direction.length < 0.2f) return null
        val minimum = BALL_RADIUS + WALL_HALF_THICKNESS
        return maze.walls.asSequence().filter { it.isWeak }.mapNotNull { wall ->
            val along = wall.end - wall.start
            val length = along.length
            if (length <= minimum * 2f) return@mapNotNull null
            val axis = along / length
            val projection = (state.position - wall.start) dot axis
            if (projection !in minimum..(length - minimum)) return@mapNotNull null
            val contact = wall.start + axis * projection
            val offset = state.position - contact
            val distance = offset.length
            if (distance !in (minimum - 0.001f)..JUMP_APPROACH_DISTANCE) return@mapNotNull null
            val toward = offset * (-1f / distance)
            if ((direction / direction.length dot toward) < 0.65f) return@mapNotNull null
            val landing = state.position + toward * (distance + minimum + 0.1f)
            if (landing.x !in minimum..(maze.columns - minimum) ||
                landing.y !in minimum..(maze.rows - minimum)
            ) return@mapNotNull null
            // Both the sweep and landing must clear every wall except this weak section.
            if (maze.walls.any {
                it != wall && sweepDistance(state.position, landing, it) < minimum - 0.001f
            }) return@mapNotNull null
            BallJump(state.position, landing, wall)
        }.minByOrNull { (it.to - it.from).length }
    }

    fun startJump(maze: Maze, state: BallState, direction: Vec2): BallState? =
        findJump(maze, state, direction)?.let { state.copy(velocity = Vec2.Zero, jump = it) }

    // The jump and maze segments are axis-aligned, so bounding-interval separation is exact.
    private fun sweepDistance(from: Vec2, to: Vec2, wall: Wall): Float {
        val dx = maxOf(
            minOf(from.x, to.x) - maxOf(wall.start.x, wall.end.x),
            minOf(wall.start.x, wall.end.x) - maxOf(from.x, to.x), 0f
        )
        val dy = maxOf(
            minOf(from.y, to.y) - maxOf(wall.start.y, wall.end.y),
            minOf(wall.start.y, wall.end.y) - maxOf(from.y, to.y), 0f
        )
        return Vec2(dx, dy).length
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
