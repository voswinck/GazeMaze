package com.voswinck.gazemaze.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.voswinck.gazemaze.BoardFrame
import com.voswinck.gazemaze.Vec2
import com.voswinck.gazemaze.game.BallPhysics
import com.voswinck.gazemaze.game.Maze
import kotlinx.coroutines.flow.StateFlow

// Space around the grid, in cells, so the outer wall is not cut off at the board's edge.
private const val BOARD_MARGIN = 0.14f

private val FullTiltDrag = 72.dp
private val WallColor = Color(0xFFB7C6CF)
private val BallColors = listOf(Color(0xFFFFF1C9), Color(0xFFFFC857), Color(0xFFB07A12))

private data class TouchStick(val origin: Offset, val finger: Offset)

/**
 * Draws the maze and the ball. Dragging a finger anywhere on the board tilts it like a
 * joystick; [onTouchTilt] receives the drag as a fraction of a full tilt, and null on release.
 */
@Composable
fun MazeBoard(
    maze: Maze,
    frame: StateFlow<BoardFrame>,
    onTouchTilt: (Vec2?) -> Unit,
    modifier: Modifier = Modifier
) {
    // Read inside the draw scope only, so a moving ball redraws without recomposing.
    val boardFrame = frame.collectAsState()
    var stick by remember { mutableStateOf<TouchStick?>(null) }
    val boardColor = MaterialTheme.colorScheme.surface
    val goalColor = MaterialTheme.colorScheme.primary

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val cell = minOf(
            maxWidth / (maze.columns + 2 * BOARD_MARGIN),
            maxHeight / (maze.rows + 2 * BOARD_MARGIN)
        )
        Canvas(
            Modifier
                .size(
                    width = cell * (maze.columns + 2 * BOARD_MARGIN),
                    height = cell * (maze.rows + 2 * BOARD_MARGIN)
                )
                .pointerInput(onTouchTilt) {
                    val fullTilt = FullTiltDrag.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        stick = TouchStick(down.position, down.position)
                        onTouchTilt(Vec2.Zero)
                        try {
                            drag(down.id) { change ->
                                val dragged = change.position - down.position
                                stick = TouchStick(down.position, change.position)
                                onTouchTilt(Vec2(dragged.x / fullTilt, dragged.y / fullTilt))
                                change.consume()
                            }
                        } finally {
                            stick = null
                            onTouchTilt(null)
                        }
                    }
                }
        ) {
            val cellPx = size.width / (maze.columns + 2 * BOARD_MARGIN)
            fun onBoard(point: Vec2) =
                Offset((point.x + BOARD_MARGIN) * cellPx, (point.y + BOARD_MARGIN) * cellPx)

            drawRoundRect(boardColor, cornerRadius = CornerRadius(cellPx * 0.18f))

            val goal = onBoard(maze.goal)
            val goalRadius = BallPhysics.GOAL_RADIUS * cellPx
            drawCircle(goalColor.copy(alpha = 0.16f), goalRadius, goal)
            drawCircle(goalColor, goalRadius, goal, style = Stroke(cellPx * 0.05f))

            for (wall in maze.walls) {
                drawLine(
                    color = WallColor,
                    start = onBoard(wall.start),
                    end = onBoard(wall.end),
                    strokeWidth = 2 * BallPhysics.WALL_HALF_THICKNESS * cellPx,
                    cap = StrokeCap.Round
                )
            }

            val current = boardFrame.value
            val ball = onBoard(current.ball)
            val ballRadius = BallPhysics.BALL_RADIUS * cellPx
            if (current.tilt != Vec2.Zero) {
                // Shows which way the board is tilted right where the player is looking.
                drawLine(
                    color = BallColors[1].copy(alpha = 0.55f),
                    start = ball,
                    end = ball + Offset(current.tilt.x, current.tilt.y) * (cellPx * 0.75f),
                    strokeWidth = cellPx * 0.07f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = BallColors,
                    center = ball - Offset(ballRadius * 0.3f, ballRadius * 0.3f),
                    radius = ballRadius * 1.3f
                ),
                radius = ballRadius,
                center = ball
            )

            stick?.let { touch ->
                val fullTilt = FullTiltDrag.toPx()
                val pull = touch.finger - touch.origin
                val distance = pull.getDistance()
                val knob = if (distance > fullTilt) pull * (fullTilt / distance) else pull
                drawCircle(
                    Color.White.copy(alpha = 0.22f),
                    fullTilt,
                    touch.origin,
                    style = Stroke(2.dp.toPx())
                )
                drawCircle(Color.White.copy(alpha = 0.45f), 12.dp.toPx(), touch.origin + knob)
            }
        }
    }
}
