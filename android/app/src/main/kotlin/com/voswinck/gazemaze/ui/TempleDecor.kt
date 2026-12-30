package com.voswinck.gazemaze.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlin.random.Random

val TempleStoneDark = Color(0xFF202823)
val TempleStoneMid = Color(0xFF414B40)
val TempleStoneLight = Color(0xFF7C826B)
val TempleBronzeDark = Color(0xFF513918)
val TempleBronze = Color(0xFFB7792F)
val TempleGold = Color(0xFFF0C65A)
val TempleWine = Color(0xFFED3424)
val TemplePatina = Color(0xFF3DAA86)
val TempleInk = Color(0xFF100D12)

val GazeMazeTitle = buildAnnotatedString {
    withStyle(SpanStyle(color = TempleWine)) { append("GAZE") }
    withStyle(SpanStyle(color = TempleGold)) { append(" MAZE") }
}

/** Damp, crumbling masonry with the cold, overgrown atmosphere of the splash artwork. */
@Composable
fun AncientBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().drawWithCache {
        val masonry = obtainGraphicsLayer()
        // Keeps the rendered pixels. Replaying thousands of stone draws each frame stalls the game.
        masonry.compositingStrategy = CompositingStrategy.Offscreen
        masonry.record {
            drawRect(TempleInk)
            drawTempleFloor(tileSize = 40.dp.toPx(), alpha = 0.85f)
            drawRect(Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                center = Offset(size.width * 0.45f, size.height * 0.3f),
                radius = size.maxDimension * 0.72f
            ))
            drawRect(Brush.verticalGradient(
                0f to Color(0xFF07100D).copy(alpha = 0.32f),
                0.4f to Color.Transparent,
                1f to Color(0xFF030806).copy(alpha = 0.6f)
            ))
        }
        onDrawBehind { drawLayer(masonry) }
    })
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

/** Seeded weathering stays fixed as the ball moves and is clipped to the stone surface. */
fun DrawScope.drawTempleFloor(
    tileSize: Float,
    alpha: Float = 1f,
    origin: Offset = Offset.Zero
) {
    val tile = tileSize.coerceAtLeast(8f)
    clipRect {
        drawRect(Color(0xFF0D1510).copy(alpha = alpha))
        var row = -1
        var y = origin.y - tile
        while (y < size.height) {
            val course = Random(row * 7919)
            val height = tile * (0.65f + course.nextFloat() * 0.35f)
            var x = origin.x - tile * (0.5f + course.nextFloat())
            var column = 0
            while (x < size.width) {
                val random = Random(row * 73856093 xor column * 19349663)
                val width = tile * (1.05f + random.nextFloat() * 0.85f)
                drawWeatheredBlock(Offset(x, y), Size(width, height), random, alpha)
                x += width
                column++
            }
            y += height
            row++
        }
    }
}

private fun DrawScope.drawWeatheredBlock(
    origin: Offset,
    block: Size,
    random: Random,
    alpha: Float
) {
    val seam = (block.height * 0.035f).coerceAtLeast(1f)
    val left = origin.x + seam
    val top = origin.y + seam
    val width = block.width - seam * 2f
    val height = block.height - seam * 2f
    val chip = height * (0.04f + random.nextFloat() * 0.1f)
    val upperWear = chip * (0.3f + random.nextFloat())
    val lowerWear = chip * (0.2f + random.nextFloat())
    val stone = Path().apply {
        moveTo(left + chip, top)
        lineTo(left + width * 0.3f, top + upperWear)
        lineTo(left + width * 0.38f, top + upperWear * 0.2f)
        lineTo(left + width - upperWear, top + upperWear * 0.4f)
        lineTo(left + width, top + chip)
        lineTo(left + width - lowerWear, top + height * 0.65f)
        lineTo(left + width - chip, top + height - lowerWear)
        lineTo(left + width * 0.6f, top + height)
        lineTo(left + width * 0.3f, top + height - lowerWear)
        lineTo(left + chip * 0.5f, top + height - chip * 0.2f)
        lineTo(left, top + height - chip)
        lineTo(left + upperWear * 0.2f, top + chip)
        close()
    }
    val fill = lerp(TempleStoneDark, TempleStoneMid, 0.2f + random.nextFloat() * 0.8f)
    drawPath(stone, Brush.linearGradient(
        listOf(
            lerp(fill, TempleStoneLight, 0.12f).copy(alpha = alpha),
            fill.copy(alpha = alpha),
            lerp(fill, Color(0xFF0C1712), 0.55f).copy(alpha = alpha)
        ),
        start = Offset(left, top),
        end = Offset(left + width * 0.3f, top + height)
    ))
    clipPath(stone) {
        repeat(4) {
            val stain = Offset(
                left + width * random.nextFloat(),
                top + height * random.nextFloat()
            )
            val radius = height * (0.3f + random.nextFloat() * 0.65f)
            drawCircle(
                Brush.radialGradient(
                    listOf(
                        Color(0xFF061C12).copy(alpha = 0.3f * alpha),
                        Color.Transparent
                    ),
                    center = stain,
                    radius = radius
                ),
                radius, stain
            )
        }
    }

    repeat(5) {
        val x = left + width * (0.1f + random.nextFloat() * 0.8f)
        val streakWidth = width * (0.02f + random.nextFloat() * 0.06f)
        val start = Offset(x, top + chip)
        val end = Offset(x - streakWidth, top + height * (0.3f + random.nextFloat() * 0.55f))
        drawLine(
            Brush.linearGradient(
                listOf(Color(0xFF08150F).copy(alpha = 0.2f * alpha), Color.Transparent),
                start, end
            ),
            start,
            end,
            streakWidth
        )
    }
    repeat(64) {
        val point = Offset(
            left + width * (0.08f + random.nextFloat() * 0.84f),
            top + height * (0.12f + random.nextFloat() * 0.72f)
        )
        val grain = height * (0.01f + random.nextFloat() * 0.025f)
        drawRect(
            (if (it % 3 == 0) TempleStoneLight else Color.Black)
                .copy(alpha = (0.08f + random.nextFloat() * 0.12f) * alpha),
            point, Size(grain * (1f + random.nextFloat()), grain)
        )
    }
    if (random.nextFloat() < 0.65f) {
        val mossX = left + width * (0.15f + random.nextFloat() * 0.5f)
        val mossWidth = width * (0.12f + random.nextFloat() * 0.32f)
        repeat(32) {
            val fleck = height * (0.015f + random.nextFloat() * 0.035f)
            drawRect(
                lerp(Color(0xFF253B23), Color(0xFF626A3E), random.nextFloat())
                    .copy(alpha = (0.2f + random.nextFloat() * 0.4f) * alpha),
                Offset(
                    mossX + mossWidth * random.nextFloat(),
                    top + chip + height * random.nextFloat() * 0.16f
                ),
                Size(fleck, fleck * (0.5f + random.nextFloat()))
            )
        }
        drawLine(
            Color(0xFF526143).copy(alpha = 0.3f * alpha),
            Offset(mossX, top + chip),
            Offset(mossX + chip, top + height * 0.48f),
            seam * 0.7f
        )
    }
    if (random.nextFloat() < 0.55f) {
        val x = left + width * (0.3f + random.nextFloat() * 0.4f)
        val crack = Path().apply {
            moveTo(x, top + chip)
            lineTo(x - chip, top + height * 0.32f)
            lineTo(x + chip * 0.4f, top + height * 0.5f)
            lineTo(x - chip * 0.2f, top + height * 0.78f)
            moveTo(x - chip, top + height * 0.32f)
            lineTo(x - chip * 2.5f, top + height * 0.4f)
        }
        drawPath(crack, Color.Black.copy(alpha = 0.42f * alpha), style = Stroke(seam * 0.6f))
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
