package com.dnewborn.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** Home wallpapers, drawn in the corps colors. "Plain" draws nothing extra. */
val WALLPAPERS = listOf("Plain", "Racer", "Flames")

@Composable
fun Wallpaper(style: String, t: LTheme, modifier: Modifier) {
    if (style == "Plain") return
    Canvas(modifier) {
        when (style) {
            "Racer" -> racer(t.accent)
            "Flames" -> flames(t.accent)
        }
    }
}

/** Faint diagonal speed stripes and a checkered-flag band along the bottom edge. */
private fun DrawScope.racer(c: Color) {
    val stripe = 22.dp.toPx()
    val gap = 70.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        val p = Path().apply {
            moveTo(x, size.height); lineTo(x + stripe, size.height)
            lineTo(x + stripe + size.height, 0f); lineTo(x + size.height, 0f); close()
        }
        drawPath(p, c.copy(alpha = 0.10f))
        x += stripe + gap
    }
    val sq = 10.dp.toPx()
    val top = size.height - 2 * sq
    var col = 0
    while (col * sq < size.width) {
        for (row in 0..1) if ((col + row) % 2 == 0) drawRect(c, Offset(col * sq, top + row * sq), Size(sq, sq))
        col++
    }
}

/** Flame tongues rising from the bottom, like the drum banners; kept low so app labels stay readable. */
private fun DrawScope.flames(c: Color) {
    val base = size.height
    val maxH = size.height * 0.20f
    val w = 38.dp.toPx()
    val n = (size.width / w).toInt() + 2
    val p = Path().apply {
        moveTo(0f, base)
        for (i in 0 until n) {
            val x0 = i * w
            // Deterministic uneven heights and a lean, so the row looks hand-drawn.
            val h = maxH * (0.45f + 0.55f * ((sin(i * 1.7f) + 1f) / 2f))
            val lean = w * 0.35f * sin(i * 2.3f)
            val tipX = x0 + w / 2 + lean
            quadraticTo(x0 + w * 0.05f, base - h * 0.55f, tipX, base - h)
            quadraticTo(x0 + w * 0.95f, base - h * 0.45f, x0 + w, base - h * 0.12f)
        }
        lineTo(size.width, base); close()
    }
    drawPath(p, c.copy(alpha = 0.92f))
}
