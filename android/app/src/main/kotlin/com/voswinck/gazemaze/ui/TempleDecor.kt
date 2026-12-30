package com.voswinck.gazemaze.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

val TempleStoneDark = Color(0xFF24232A)
val TempleStoneMid = Color(0xFF4B454D)
val TempleStoneLight = Color(0xFF81747A)
val TempleBronzeDark = Color(0xFF513918)
val TempleBronze = Color(0xFFB7792F)
val TempleGold = Color(0xFFF0C65A)
val TempleWine = Color(0xFFD6A09A)
val TemplePatina = Color(0xFF3DAA86)
val TempleInk = Color(0xFF100D12)

val GazeMazeTitle = buildAnnotatedString {
    withStyle(SpanStyle(color = TempleWine)) { append("GAZE") }
    withStyle(SpanStyle(color = TempleGold)) { append(" MAZE") }
}

/**
 * A full-screen, procedural temple-wall texture. It uses hard pixel steps and two-tone
 * masonry rather than photographs or game assets, so it remains crisp at every display size.
 */
@Composable
fun AncientBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(TempleInk)
        drawTempleFloor(tileSize = 31.dp.toPx(), alpha = 0.72f)

        // A warm vignette pushes the bright maze forward while keeping the screen readable.
        drawRect(TempleBronzeDark.copy(alpha = 0.08f))
        val edge = 11.dp.toPx()
        drawRect(TempleInk.copy(alpha = 0.65f), size = Size(edge, size.height))
        drawRect(TempleInk.copy(alpha = 0.65f), topLeft = Offset(size.width - edge, 0f),
            size = Size(edge, size.height))
        val seam = 2.dp.toPx()
        drawRect(TempleBronze, Offset(edge, 0f), Size(seam, size.height))
        drawRect(TemplePatina, Offset(edge + seam, 0f), Size(seam, size.height))
        drawRect(TempleBronze, Offset(size.width - edge - seam, 0f), Size(seam, size.height))
        drawRect(
            TemplePatina,
            Offset(size.width - edge - seam * 2, 0f),
            Size(seam, size.height)
        )
    }
}

/**
 * A reusable carved-stone panel with a gold bevel and small repeating inlay marks.
 * [content] is inset from the decorative border.
 */
@Composable
fun AncientSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            drawCarvedPanel()
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 11.dp),
            content = content
        )
    }
}

/** Draws a repeatable masonry pattern inside the current canvas. */
fun DrawScope.drawTempleFloor(
    tileSize: Float,
    alpha: Float = 1f,
    origin: Offset = Offset.Zero
) {
    val tile = tileSize.coerceAtLeast(8f)
    val half = tile / 2f
    val highlight = TempleStoneLight.copy(alpha = 0.14f * alpha)
    val shadow = TempleInk.copy(alpha = 0.42f * alpha)
    val seam = 1.5f.coerceAtMost(tile * 0.06f)
    val rows = (size.height / tile).roundToInt() + 1
    val columns = (size.width / tile).roundToInt() + 2

    for (row in -1..rows) {
        val y = origin.y + row * tile
        val stagger = if (row % 2 == 0) 0f else -half
        for (column in -1..columns) {
            val x = origin.x + stagger + column * tile
            val variant = positiveMod(row * 17 + column * 7, 5)
            val fill = when (variant) {
                0 -> TempleStoneDark
                1 -> TempleStoneMid
                2 -> Color(0xFF574B52)
                3 -> Color(0xFF37323A)
                else -> Color(0xFF64575B)
            }.copy(alpha = alpha)
            drawRect(fill, Offset(x, y), Size(tile - seam, tile - seam))
            drawRect(
                highlight,
                Offset(x + seam, y + seam),
                Size(tile - seam * 3, seam.coerceAtLeast(1f))
            )
            drawRect(
                shadow,
                Offset(x, y + tile - seam * 2),
                Size(tile - seam, seam * 2)
            )
            if (positiveMod(column * 3 + row, 7) == 0) {
                val chip = tile * 0.18f
                drawRect(
                    TemplePatina.copy(alpha = 0.16f * alpha),
                    Offset(x + tile * 0.3f, y + tile * 0.45f),
                    Size(chip, chip)
                )
            }
            if (variant == 1 || variant == 4) {
                val crack = tile * 0.28f
                drawRect(
                    TempleInk.copy(alpha = 0.34f * alpha),
                    Offset(x + tile * 0.63f, y + tile * 0.18f),
                    Size(seam.coerceAtLeast(1f), crack)
                )
                drawRect(
                    TempleInk.copy(alpha = 0.34f * alpha),
                    Offset(x + tile * 0.49f, y + tile * 0.18f + crack),
                    Size(tile * 0.15f, seam.coerceAtLeast(1f))
                )
            }
        }
    }
}

/** Draws short square-toothed edging and a double bronze bevel around the current canvas. */
fun DrawScope.drawCarvedPanel() {
    val pixel = 2.dp.toPx()
    val border = 9.dp.toPx()
    val inner = border + pixel

    drawRect(TempleInk)
    drawRect(TempleStoneDark, Offset(border, border), Size(
        (size.width - border * 2).coerceAtLeast(0f),
        (size.height - border * 2).coerceAtLeast(0f)
    ))
    drawTempleFrame(Offset(border, border), size = Size(
        (size.width - border * 2).coerceAtLeast(0f),
        (size.height - border * 2).coerceAtLeast(0f)
    ))

    // Alternating bronze teeth evoke hand-cut, low-resolution ornament.
    val tooth = 12.dp.toPx()
    var x = inner + tooth
    while (x < size.width - inner - tooth) {
        drawDiamond(Offset(x, border * 0.55f), pixel * 2.5f, TempleGold, TempleBronze)
        drawDiamond(Offset(x, size.height - border * 0.55f), pixel * 2.5f, TempleGold, TempleBronze)
        x += tooth * 2
    }
    var y = inner + tooth
    while (y < size.height - inner - tooth) {
        drawDiamond(Offset(border * 0.55f, y), pixel * 2.5f, TempleGold, TempleBronze)
        drawDiamond(
            Offset(size.width - border * 0.55f, y),
            pixel * 2.5f,
            TempleGold,
            TempleBronze
        )
        y += tooth * 2
    }

    drawCornerOrnament(Offset.Zero)
    drawCornerOrnament(Offset(size.width, 0f), mirrorX = true)
    drawCornerOrnament(Offset(0f, size.height), mirrorY = true)
    drawCornerOrnament(Offset(size.width, size.height), mirrorX = true, mirrorY = true)
}

private fun DrawScope.drawTempleFrame(origin: Offset, size: Size) {
    val line = 2.dp.toPx()
    drawRect(
        TempleBronzeDark,
        origin,
        size,
        style = androidx.compose.ui.graphics.drawscope.Stroke(line * 2)
    )
    drawRect(
        TempleBronze,
        origin + Offset(line, line),
        Size((size.width - line * 2).coerceAtLeast(0f), (size.height - line * 2).coerceAtLeast(0f)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(line)
    )
    drawRect(
        TempleStoneLight.copy(alpha = 0.5f),
        origin + Offset(line * 2, line * 2),
        Size((size.width - line * 4).coerceAtLeast(0f), (size.height - line * 4).coerceAtLeast(0f)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(line.coerceAtLeast(1f))
    )
}

private fun DrawScope.drawCornerOrnament(
    corner: Offset,
    mirrorX: Boolean = false,
    mirrorY: Boolean = false
) {
    val direction = Offset(if (mirrorX) -1f else 1f, if (mirrorY) -1f else 1f)
    val unit = 3.dp.toPx()
    fun block(dx: Float, dy: Float, width: Float, height: Float, color: Color) {
        val left = corner.x + direction.x * dx * unit - if (mirrorX) width * unit else 0f
        val top = corner.y + direction.y * dy * unit - if (mirrorY) height * unit else 0f
        drawRect(color, Offset(left, top), Size(width * unit, height * unit))
    }
    block(0f, 0f, 7f, 2f, TempleBronzeDark)
    block(0f, 0f, 2f, 7f, TempleBronzeDark)
    block(1f, 1f, 5f, 1f, TempleGold)
    block(1f, 1f, 1f, 5f, TempleGold)
    block(3f, 3f, 2f, 2f, TemplePatina)
}

private fun DrawScope.drawDiamond(
    centre: Offset,
    radius: Float,
    front: Color,
    shadow: Color
) {
    val r = radius.coerceAtLeast(2f)
    val square = r * 0.7f
    drawRect(shadow, Offset(centre.x - square, centre.y - square / 2f), Size(square * 2, square * 2))
    drawRect(front, Offset(centre.x - square / 2f, centre.y - square),
        Size(square, square * 2))
}

private fun positiveMod(value: Int, divisor: Int): Int = ((value % divisor) + divisor) % divisor
