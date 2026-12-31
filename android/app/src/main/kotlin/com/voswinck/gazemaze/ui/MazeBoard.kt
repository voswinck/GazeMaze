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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.voswinck.gazemaze.BoardFrame
import com.voswinck.gazemaze.Vec2
import com.voswinck.gazemaze.game.BallPhysics
import com.voswinck.gazemaze.game.Maze
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.ceil
import kotlin.math.sin

// Space around the grid, in cells, so the outer wall is not cut off at the board's edge.
private const val BOARD_MARGIN = 0.14f
private const val DOUBLE_TAP_MILLIS = 350L
private val DoubleTapTolerance = 32.dp
private val TapMovementTolerance = 12.dp

private val FullTiltDrag = 72.dp
private val BallColors = listOf(Color(0xFFFFF4BF), Color(0xFFF0C65A), Color(0xFF8F561C))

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
    onBlink: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Read inside the draw scope only, so a moving ball redraws without recomposing.
    val boardFrame = frame.collectAsState()
    var stick by remember { mutableStateOf<TouchStick?>(null) }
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
                .clipToBounds()
                .drawWithCache {
                    val stone = obtainGraphicsLayer()
                    stone.compositingStrategy = CompositingStrategy.Offscreen
                    stone.record {
                        drawBoardSurface(size.width / (maze.columns + 2 * BOARD_MARGIN))
                    }
                    onDrawBehind { drawLayer(stone) }
                }
                .pointerInput(onTouchTilt, onBlink) {
                    val fullTilt = FullTiltDrag.toPx()
                    val tapTolerance = TapMovementTolerance.toPx()
                    val doubleTapTolerance = DoubleTapTolerance.toPx()
                    var lastTapTimeMillis = 0L
                    var lastTapPosition = Offset.Zero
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
                            val isTap = (stick?.finger?.minus(down.position)?.getDistance()
                                ?: 0f) <= tapTolerance
                            val now = System.currentTimeMillis()
                            if (isTap) {
                                if (now - lastTapTimeMillis <= DOUBLE_TAP_MILLIS &&
                                    (down.position - lastTapPosition).getDistance() <=
                                    doubleTapTolerance
                                ) {
                                    onBlink()
                                    lastTapTimeMillis = 0L
                                } else {
                                    lastTapPosition = down.position
                                    lastTapTimeMillis = now
                                }
                            } else {
                                lastTapTimeMillis = 0L
                            }
                            stick = null
                            onTouchTilt(null)
                        }
                    }
                }
        ) {
            val cellPx = size.width / (maze.columns + 2 * BOARD_MARGIN)
            fun onBoard(point: Vec2) =
                Offset((point.x + BOARD_MARGIN) * cellPx, (point.y + BOARD_MARGIN) * cellPx)

            val goal = onBoard(maze.goal)
            val goalRadius = BallPhysics.GOAL_RADIUS * cellPx
            drawGoalMedallion(goal, goalRadius, goalColor)

            val current = boardFrame.value
            for (wall in maze.walls) {
                if (wall.isWeak) {
                    drawWeakWall(
                        onBoard(wall.start), onBoard(wall.end), cellPx,
                        current.jumpReadyWall == wall
                    )
                } else {
                    drawStoneWall(onBoard(wall.start), onBoard(wall.end), cellPx)
                }
            }

            val ground = onBoard(current.ball)
            val lift = current.jumpProgress?.let { sin(it * Math.PI).toFloat() } ?: 0f
            val baseRadius = BallPhysics.BALL_RADIUS * cellPx
            val rise = minOf(
                cellPx * 0.55f,
                (ground.y - baseRadius * 1.18f - 1.dp.toPx()).coerceAtLeast(0f)
            )
            val ball = ground - Offset(0f, rise * lift)
            val ballRadius = baseRadius * (1f + 0.18f * lift)
            if (current.tilt != Vec2.Zero) {
                // Shows which way the board is tilted right where the player is looking.
                drawLine(
                    color = TempleGold.copy(alpha = 0.6f),
                    start = ball,
                    end = ball + Offset(current.tilt.x, current.tilt.y) * (cellPx * 0.75f),
                    strokeWidth = cellPx * 0.07f,
                    cap = StrokeCap.Round
                )
            }
            if (current.jumpProgress != null) {
                val shadow = Size(baseRadius * (2f + lift), baseRadius * 0.85f)
                drawOval(
                    TempleInk.copy(alpha = 0.55f - lift * 0.2f),
                    ground - Offset(shadow.width / 2f, shadow.height / 2f), shadow
                )
            } else {
                drawCircle(
                    color = TempleInk.copy(alpha = 0.55f),
                    radius = ballRadius * 1.08f,
                    center = ball + Offset(ballRadius * 0.18f, ballRadius * 0.3f)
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
            drawCircle(
                TempleBronzeDark,
                ballRadius,
                ball,
                style = Stroke(cellPx * 0.045f)
            )
            drawCircle(
                TempleGold.copy(alpha = 0.85f),
                ballRadius * 0.76f,
                ball,
                style = Stroke(cellPx * 0.018f)
            )
            drawCircle(
                Color.White.copy(alpha = 0.75f),
                ballRadius * 0.1f,
                ball - Offset(ballRadius * 0.34f, ballRadius * 0.34f)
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

private fun DrawScope.drawWeakWall(
    start: Offset,
    end: Offset,
    cellSize: Float,
    ready: Boolean
) {
    val vector = end - start
    val length = vector.getDistance()
    if (length <= 0f) return
    val axis = vector / length
    val normal = Offset(-axis.y, axis.x)
    val width = cellSize * 0.16f
    if (ready) drawLine(TempleGold.copy(alpha = 0.28f), start, end, width * 2.8f)
    drawLine(TempleBronzeDark, start, end, width * 1.2f)
    val pieces = ceil(length / (cellSize * 0.2f)).toInt()
    for (index in 0 until pieces) {
        val from = start + axis * (length * (index + 0.08f) / pieces)
        val to = start + axis * (length * (index + 0.8f) / pieces)
        drawLine(TempleStoneMid, from, to, width)
        drawLine(
            if (ready) TempleGold else TempleGold.copy(alpha = 0.55f),
            from - normal * width * 0.35f,
            to - normal * width * 0.1f,
            width * 0.18f
        )
        val crack = from + (to - from) * 0.55f
        drawLine(TempleInk, crack - normal * width * 0.5f, to, width * 0.2f)
    }
}

private fun DrawScope.drawBoardSurface(cellSize: Float) {
    val border = cellSize * BOARD_MARGIN
    drawRoundRect(
        color = TempleInk,
        topLeft = Offset(border * 0.15f, border * 0.25f),
        size = Size(size.width - border * 0.1f, size.height),
        cornerRadius = CornerRadius(border * 0.55f)
    )
    drawRoundRect(
        color = TempleBronzeDark,
        topLeft = Offset.Zero,
        size = Size(size.width - border * 0.1f, size.height - border * 0.1f),
        cornerRadius = CornerRadius(border * 0.55f)
    )
    drawTempleFloor(tileSize = cellSize * 0.52f, alpha = 0.95f)
    val rim = cellSize * 0.075f
    drawRect(
        color = TempleBronzeDark,
        topLeft = Offset(rim * 0.45f, rim * 0.45f),
        size = Size(size.width - rim * 0.9f, size.height - rim * 0.9f),
        style = Stroke(rim * 1.4f)
    )
    drawRect(
        color = TempleGold.copy(alpha = 0.9f),
        topLeft = Offset(rim * 1.2f, rim * 1.2f),
        size = Size(size.width - rim * 2.4f, size.height - rim * 2.4f),
        style = Stroke(rim * 0.32f)
    )
}

private fun DrawScope.drawStoneWall(start: Offset, end: Offset, cellSize: Float) {
            val width = cellSize * 0.17f
            val bevel = width * 0.42f

            drawLine(
                TempleInk.copy(alpha = 0.7f),
                start + Offset(bevel, bevel * 1.5f),
                end + Offset(bevel, bevel * 1.5f),
                width * 1.9f,
                StrokeCap.Butt
            )
            drawLine(TempleBronzeDark, start, end, width * 1.75f, StrokeCap.Butt)
            drawLine(TempleStoneMid, start, end, width * 1.28f, StrokeCap.Butt)
            drawLine(TempleStoneDark, start, end, width * 0.72f, StrokeCap.Butt)
            drawLine(TempleStoneMid, start, end, width * 0.48f, StrokeCap.Butt)
            drawLine(TempleStoneLight, start - Offset(bevel, bevel), end - Offset(bevel, bevel),
                width * 0.28f, StrokeCap.Butt)

            // The seam marks turn plain collision lines into dressed blocks.
            val vector = end - start
            val length = vector.getDistance()
            if (length <= 0f) return
            val direction = vector / length
            val perpendicular = Offset(-direction.y, direction.x)
            val spacing = (cellSize * 0.48f).coerceAtLeast(8f)
            var distance = spacing
            while (distance < length) {
                val seam = start + direction * distance
                drawLine(
                    TempleInk.copy(alpha = 0.7f),
                    seam - perpendicular * width * 0.52f,
                    seam + perpendicular * width * 0.52f,
                    2f.coerceAtMost(width * 0.14f),
                    StrokeCap.Butt
                )
                drawLine(
                    if ((distance / spacing).toInt() % 3 == 0) TemplePatina else TempleBronze,
                    seam - perpendicular * width * 0.08f + direction * width * 0.03f,
                    seam + perpendicular * width * 0.08f + direction * width * 0.03f,
                    width * 0.045f,
                    StrokeCap.Butt
                )
                distance += spacing
            }
}

private fun DrawScope.drawGoalMedallion(centre: Offset, radius: Float, color: Color) {
            drawCircle(TempleBronzeDark, radius * 1.28f, centre)
            drawCircle(
                color.copy(alpha = 0.18f),
                radius * 1.05f,
                centre
            )
            drawCircle(TempleGold, radius * 1.08f, centre, style = Stroke(radius * 0.12f))
            drawCircle(color, radius * 0.78f, centre, style = Stroke(radius * 0.1f))
            drawCircle(TempleInk.copy(alpha = 0.5f), radius * 0.5f, centre)

            val dot = (radius * 0.12f).coerceAtLeast(2f)
            for (index in 0 until 8) {
                val angle = Math.PI.toFloat() * 2f * index / 8f
                drawCircle(
                    if (index % 2 == 0) TempleGold else color,
                    dot,
                    centre + Offset(
                        kotlin.math.cos(angle) * radius,
                        kotlin.math.sin(angle) * radius
                    )
                )
    }
}
