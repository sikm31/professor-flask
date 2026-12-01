package com.professorflask.client.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Draws the 8x16 field. Colour is always paired with a shape (circle/triangle/square) for
 * colour-blind players. All scratch objects (Path, geometry) live in `remember`; the draw loop
 * only uses value-class geometry and primitives.
 *
 * [animation] (optional) adds clear/fall/flash transitions; [tick] is the current engine tick and
 * [fraction] (0..1) the share of that tick elapsed on the frame clock (render-only interpolation).
 */
@Composable
fun BoardCanvas(
    board: RenderBoard,
    modifier: Modifier = Modifier,
    animation: AnimationState? = null,
    tick: Int = 0,
    fraction: Float = 0f,
    showShapes: Boolean = true,
) {
    val geometry = remember(board.cols, board.rows) { BoardGeometry(board.cols, board.rows) }
    val path = remember { Path() }
    Canvas(modifier.aspectRatio(board.cols.toFloat() / board.rows)) {
        geometry.update(size.width, size.height)
        drawBoard(board, geometry, path, animation, tick, fraction, showShapes)
    }
}

/** Preview of the next capsule: two halves side by side. */
@Composable
fun NextCapsuleCanvas(next: RenderNext, modifier: Modifier = Modifier, showShapes: Boolean = true) {
    val geometry = remember { BoardGeometry(2, 1) }
    val path = remember { Path() }
    Canvas(modifier.aspectRatio(2f)) {
        geometry.update(size.width, size.height)
        drawHalf(geometry, 0f, 0f, next.left.ordinal, Link.RIGHT.ordinal, path, shapes = showShapes)
        drawHalf(geometry, 0f, 1f, next.right.ordinal, Link.LEFT.ordinal, path, shapes = showShapes)
    }
}

internal fun DrawScope.drawBoard(
    board: RenderBoard,
    g: BoardGeometry,
    path: Path,
    anim: AnimationState? = null,
    tick: Int = 0,
    fraction: Float = 0f,
    shapes: Boolean = true,
) {
    drawRect(BoardColors.background, Offset(g.originX, g.originY), Size(g.boardWidth, g.boardHeight))
    val cells = board.cells
    var i = 0
    for (row in 0 until board.rows) {
        for (col in 0 until board.cols) {
            val cell = cells[i++]
            if (anim != null && anim.isFalling(row, col, tick, fraction)) continue
            drawCell(g, row.toFloat(), col.toFloat(), cell, path, 1f, 1f, 0f, shapes)
        }
    }
    if (anim != null) drawTransitions(anim, g, path, tick, fraction, shapes)
    val a = board.active
    if (a != null) {
        val l1 = linkToward(a.row1, a.col1, a.row2, a.col2)
        val l2 = linkToward(a.row2, a.col2, a.row1, a.col1)
        if (anim != null && anim.hasActive) {
            anim.resolveActive(tick, fraction)
            drawHalf(g, anim.shownR1, anim.shownC1, a.color1.ordinal, l1, path, shapes = shapes)
            drawHalf(g, anim.shownR2, anim.shownC2, a.color2.ordinal, l2, path, shapes = shapes)
        } else {
            drawHalf(g, a.row1.toFloat(), a.col1.toFloat(), a.color1.ordinal, l1, path, shapes = shapes)
            drawHalf(g, a.row2.toFloat(), a.col2.toFloat(), a.color2.ordinal, l2, path, shapes = shapes)
        }
    }
    if (anim != null && anim.flashChain > 0) {
        val p = AnimationMath.progress(tick - anim.flashStart, fraction, anim.params.flashTicks)
        val alpha = AnimationMath.flashAlpha(p, anim.flashChain)
        if (alpha > 0f) {
            drawRect(
                BoardColors.flash.copy(alpha = alpha),
                Offset(g.originX, g.originY), Size(g.boardWidth, g.boardHeight),
            )
        }
    }
}

private fun DrawScope.drawTransitions(
    anim: AnimationState, g: BoardGeometry, path: Path, tick: Int, fraction: Float, shapes: Boolean,
) {
    val params = anim.params
    if (anim.clearCount > 0) {
        val p = AnimationMath.progress(tick - anim.clearStart, fraction, params.clearTicks)
        if (p < 1f) {
            val scale = AnimationMath.clearScale(p)
            val alpha = AnimationMath.clearAlpha(p)
            val glow = AnimationMath.clearGlow(p)
            for (k in 0 until anim.clearCount) {
                drawCell(g, anim.clearRow[k].toFloat(), anim.clearCol[k].toFloat(), anim.clearCell[k], path, scale, alpha, glow, shapes)
            }
        }
    }
    for (k in 0 until anim.fallCount) {
        val e = tick - anim.fallStart[k]
        val from = anim.fallFromRow[k]
        val to = anim.fallToRow[k]
        if (AnimationMath.progress(e, fraction, AnimationMath.fallDuration(from, to, params.fallTicksPerRow)) >= 1f) continue
        val row = AnimationMath.fallRow(from, to, e, fraction, params.fallTicksPerRow)
        drawCell(g, row, anim.fallCol[k].toFloat(), anim.fallCell[k], path, 1f, 1f, 0f, shapes)
    }
}

private fun DrawScope.drawCell(
    g: BoardGeometry, row: Float, col: Float, cell: Int, path: Path, scale: Float, alpha: Float, glow: Float,
    shapes: Boolean,
) {
    when (RenderCell.kind(cell)) {
        RenderCell.KIND_VIRUS -> drawVirus(g, row, col, RenderCell.colorIndex(cell), path, scale, alpha, glow, shapes)
        RenderCell.KIND_HALF ->
            drawHalf(g, row, col, RenderCell.colorIndex(cell), RenderCell.linkOrdinal(cell), path, scale, alpha, glow, shapes)
    }
}

/** Link ordinal of the half at (r,c) whose partner is at (pr,pc). */
internal fun linkToward(r: Int, c: Int, pr: Int, pc: Int): Int = when {
    pc < c -> Link.LEFT.ordinal
    pc > c -> Link.RIGHT.ordinal
    pr < r -> Link.UP.ordinal
    pr > r -> Link.DOWN.ordinal
    else -> Link.NONE.ordinal
}

private const val PAD = 0.08f

/** Inset of the body from the cell edge for a given scale (1 = normal). */
private fun inset(cs: Float, scale: Float): Float = cs * (1f - (1f - 2f * PAD) * scale) / 2f

private fun DrawScope.drawHalf(
    g: BoardGeometry, row: Float, col: Float, color: Int, link: Int, path: Path,
    scale: Float = 1f, alpha: Float = 1f, glow: Float = 0f, shapes: Boolean = true,
) {
    val cs = g.cellSize
    val pad = inset(cs, scale)
    val cellL = g.originX + col * cs
    val cellT = g.originY + row * cs
    var l = cellL + pad
    var t = cellT + pad
    var r = cellL + cs - pad
    var b = cellT + cs - pad
    val radius = CornerRadius((r - l) / 2f)
    // Extend the body through the cell edge on the linked side so the pair reads as one capsule.
    val ext = cs * PAD
    when (link) {
        Link.LEFT.ordinal -> l -= ext
        Link.RIGHT.ordinal -> r += ext
        Link.UP.ordinal -> t -= ext
        Link.DOWN.ordinal -> b += ext
    }
    val fill = BoardColors.fill[color].copy(alpha = alpha)
    drawRoundRect(fill, Offset(l, t), Size(r - l, b - t), radius)
    // Square off the rounded corners on the linked side.
    val w = r - l
    val h = b - t
    when (link) {
        Link.LEFT.ordinal -> drawRect(fill, Offset(l, t), Size(w / 2f, h))
        Link.RIGHT.ordinal -> drawRect(fill, Offset(l + w / 2f, t), Size(w / 2f, h))
        Link.UP.ordinal -> drawRect(fill, Offset(l, t), Size(w, h / 2f))
        Link.DOWN.ordinal -> drawRect(fill, Offset(l, t + h / 2f), Size(w, h / 2f))
    }
    if (glow > 0f) drawRoundRect(BoardColors.flash.copy(alpha = glow * alpha), Offset(l, t), Size(w, h), radius)
    if (shapes) drawMarker(cellL + cs / 2f, cellT + cs / 2f, cs * 0.17f * scale, color, path, alpha)
}

private fun DrawScope.drawVirus(
    g: BoardGeometry, row: Float, col: Float, color: Int, path: Path,
    scale: Float = 1f, alpha: Float = 1f, glow: Float = 0f, shapes: Boolean = true,
) {
    val cs = g.cellSize
    val pad = inset(cs, scale)
    val cellL = g.originX + col * cs
    val cellT = g.originY + row * cs
    val x = cellL + pad
    val y = cellT + pad
    val s = cs - 2 * pad
    val corner = CornerRadius(s * 0.3f)
    drawRoundRect(BoardColors.fill[color].copy(alpha = alpha), Offset(x, y), Size(s, s), corner)
    drawRoundRect(
        BoardColors.border[color].copy(alpha = alpha), Offset(x, y), Size(s, s), corner,
        style = Stroke(width = cs * 0.08f),
    )
    if (glow > 0f) drawRoundRect(BoardColors.flash.copy(alpha = glow * alpha), Offset(x, y), Size(s, s), corner)
    if (shapes) drawMarker(cellL + cs / 2f, cellT + cs / 2f, cs * 0.2f * scale, color, path, alpha)
}

/** Colour-blind marker: 0 = circle (red), 1 = triangle (yellow), 2 = square (blue). */
private fun DrawScope.drawMarker(cx: Float, cy: Float, r: Float, color: Int, path: Path, alpha: Float) {
    val c = BoardColors.marker.copy(alpha = BoardColors.marker.alpha * alpha)
    when (color) {
        0 -> drawCircle(c, r, Offset(cx, cy))
        1 -> {
            path.reset()
            path.moveTo(cx, cy - r)
            path.lineTo(cx + r, cy + r * 0.8f)
            path.lineTo(cx - r, cy + r * 0.8f)
            path.close()
            drawPath(path, c)
        }
        else -> drawRect(c, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
    }
}
